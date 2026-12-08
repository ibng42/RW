package com.example.vidgrab

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class HlsDownloader(private val ctx: Context) {
    private val pool = Executors.newFixedThreadPool(6)

    fun run(t: Task, ua: String, onChange: () -> Unit) {
        t.state = 0
        try {
            val name = t.name + "_" + (System.currentTimeMillis() % 100000)
            val prog = { p: String -> t.progress = p; onChange() }
            val isHls = URL(t.url).path.lowercase().endsWith(".m3u8")
            t.path = if (isHls) hls(t.url, t.ref, ua, name, prog, t) else direct(t.url, t.ref, ua, name, prog, t)
            t.state = 1
            t.progress = "Done"
        } catch (e: Exception) {
            if (t.cancelled) { t.state = 3; t.progress = "Cancelled" }
            else { t.state = 2; t.progress = "Error: ${e.message}" }
        } finally {
            pool.shutdown()
            onChange()
        }
    }

    fun variants(url: String, ref: String, ua: String): List<Pair<String, String>> {
        if (!URL(url).path.lowercase().endsWith(".m3u8")) return emptyList()
        val text = String(getBytes(url, ref, ua))
        if (!text.contains("#EXT-X-STREAM-INF")) return emptyList()
        val lines = text.lines()
        val out = ArrayList<Triple<Long, String, String>>()
        for (i in lines.indices) {
            if (!lines[i].startsWith("#EXT-X-STREAM-INF")) continue
            val uri = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") } ?: continue
            val bw = (attr(lines[i], "BANDWIDTH")?.toLongOrNull() ?: 0L) / 1000
            val res = attr(lines[i], "RESOLUTION") ?: "?"
            out.add(Triple(bw, "$res  ·  $bw kbps", resolve(url, uri.trim())))
        }
        return out.sortedByDescending { it.first }.map { it.second to it.third }
    }

    // ---------- HTTP ----------
    private fun open(u: String, ref: String, ua: String): HttpURLConnection {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", ua)
        if (ref.isNotEmpty()) {
            c.setRequestProperty("Referer", ref)
            try {
                val o = URL(ref)
                c.setRequestProperty("Origin", "${o.protocol}://${o.host}")
            } catch (_: Exception) {
            }
        }
        return c
    }

    private fun getBytes(u: String, ref: String, ua: String): ByteArray {
        var last: Exception? = null
        for (i in 0 until 3) {
            try {
                val c = open(u, ref, ua)
                if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
                return c.inputStream.use { it.readBytes() }
            } catch (e: Exception) {
                last = e
            }
        }
        throw last ?: IOException("Download failed")
    }

    private fun resolve(base: String, ref: String): String = URL(URL(base), ref).toString()

    private fun attr(line: String, name: String): String? =
        Regex("$name=(\"[^\"]*\"|[^,]*)").find(line)?.groupValues?.get(1)?.trim()?.trim('"')

    private fun hex(s: String): ByteArray {
        var h = s.removePrefix("0x").removePrefix("0X")
        h = h.padStart(32, '0')
        return ByteArray(16) { i -> h.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }

    private fun ivFromSeq(seq: Long): ByteArray {
        val iv = ByteArray(16)
        for (i in 0 until 8) iv[15 - i] = ((seq shr (8 * i)) and 0xFF).toByte()
        return iv
    }

    // ---------- Output ----------
    private fun openOut(name: String, mime: String): Pair<OutputStream, String> {
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/VidGrab")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
                ?: throw IOException("Cannot create file")
            val os = ctx.contentResolver.openOutputStream(uri) ?: throw IOException("Cannot open file")
            return os to "Downloads/VidGrab/$name"
        }
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "VidGrab")
        dir.mkdirs()
        val f = File(dir, name)
        return FileOutputStream(f) as OutputStream to f.path
    }

    // ---------- Direct file (mp4 etc.) ----------
    private fun direct(url: String, ref: String, ua: String, name: String, prog: (String) -> Unit, t: Task): String {
        val ext = URL(url).path.substringAfterLast('.', "mp4").lowercase().take(4)
        val c = open(url, ref, ua)
        if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
        val total = c.contentLengthLong
        val (out, shown) = openOut("$name.$ext", if (ext == "webm") "video/webm" else "video/mp4")
        out.use { o ->
            c.inputStream.use { ins ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                var lastTick = 0L
                while (true) {
                    if (t.cancelled) throw IOException("Cancelled")
                    val n = ins.read(buf)
                    if (n < 0) break
                    o.write(buf, 0, n)
                    done += n
                    val now = System.currentTimeMillis()
                    if (now - lastTick > 500) {
                        lastTick = now
                        prog(if (total > 0) "${done * 100 / total}%" else "${done / 1048576} MB")
                    }
                }
            }
        }
        return shown
    }

    // ---------- HLS ----------
    private class Seg(val url: String, val key: ByteArray?, val iv: ByteArray)

    private fun hls(url: String, ref: String, ua: String, name: String, prog: (String) -> Unit, t: Task): String {
        var playlistUrl = url
        var text = String(getBytes(url, ref, ua))

        // Master playlist -> pick highest bandwidth
        if (text.contains("#EXT-X-STREAM-INF")) {
            val lines = text.lines()
            var best = -1L
            var bestUri: String? = null
            for (i in lines.indices) {
                if (lines[i].startsWith("#EXT-X-STREAM-INF")) {
                    val bw = Regex("BANDWIDTH=(\\d+)").find(lines[i])?.groupValues?.get(1)?.toLong() ?: 0L
                    val uri = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                    if (uri != null && bw > best) {
                        best = bw
                        bestUri = uri.trim()
                    }
                }
            }
            if (bestUri == null) throw IOException("No video variant found")
            playlistUrl = resolve(url, bestUri)
            text = String(getBytes(playlistUrl, ref, ua))
        }

        val segs = ArrayList<Seg>()
        var seq = Regex("#EXT-X-MEDIA-SEQUENCE:(\\d+)").find(text)?.groupValues?.get(1)?.toLong() ?: 0L
        var key: ByteArray? = null
        var ivAttr: ByteArray? = null
        var initUrl: String? = null

        for (raw in text.lines()) {
            val l = raw.trim()
            when {
                l.startsWith("#EXT-X-KEY") -> {
                    when (val m = attr(l, "METHOD")) {
                        "AES-128" -> {
                            val ku = attr(l, "URI") ?: throw IOException("Key URI missing")
                            key = getBytes(resolve(playlistUrl, ku), ref, ua)
                            ivAttr = attr(l, "IV")?.let { hex(it) }
                        }
                        "NONE" -> {
                            key = null
                            ivAttr = null
                        }
                        else -> throw IOException("Unsupported encryption: $m")
                    }
                }
                l.startsWith("#EXT-X-MAP") ->
                    initUrl = attr(l, "URI")?.let { resolve(playlistUrl, it) }
                l.isNotEmpty() && !l.startsWith("#") -> {
                    segs.add(Seg(resolve(playlistUrl, l), key, ivAttr ?: ivFromSeq(seq)))
                    seq++
                }
            }
        }
        if (segs.isEmpty()) throw IOException("No segments found")

        val fmp4 = initUrl != null
        val (out, shown) = openOut(
            if (fmp4) "$name.mp4" else "$name.ts",
            if (fmp4) "video/mp4" else "video/mp2t"
        )
        out.use { o ->
            if (initUrl != null) o.write(getBytes(initUrl, ref, ua))
            var i = 0
            while (i < segs.size) {
                if (t.cancelled) throw IOException("Cancelled")
                val batch = segs.subList(i, minOf(i + 8, segs.size))
                val futures = batch.map { s -> pool.submit(Callable { fetchSeg(s, ref, ua) }) }
                try {
                    futures.forEach { o.write(it.get()) }
                } catch (e: ExecutionException) {
                    throw IOException(e.cause?.message ?: "Segment failed")
                }
                i += batch.size
                prog("$i/${segs.size}")
            }
        }
        return shown
    }

    private fun fetchSeg(s: Seg, ref: String, ua: String): ByteArray {
        val data = getBytes(s.url, ref, ua)
        if (s.key == null) return data
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(s.key, "AES"), IvParameterSpec(s.iv))
        return c.doFinal(data)
    }
}
