package com.example.vidgrab

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import java.io.ByteArrayInputStream
import java.net.URLEncoder

class Found(val url: String, val referer: String)

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var urlBar: EditText
    private lateinit var dlBtn: Button
    private lateinit var status: TextView
    private val found = LinkedHashMap<String, Found>()
    @Volatile private var currentPage = ""
    private var title = ""
    private var mobileUa = ""
    private var desktop = false
    @Volatile private var ua = ""
    private val desktopUa = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val perms = ArrayList<String>()
        if (Build.VERSION.SDK_INT < 29) perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        val need = perms.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (need.isNotEmpty()) requestPermissions(need.toTypedArray(), 1)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(8, 8, 8, 8) }
        urlBar = EditText(this).apply {
            hint = "Search or enter URL"; isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, _, _ -> go(text.toString()); true }
        }
        top.addView(urlBar, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(Button(this).apply { text = "Go"; setOnClickListener { go(urlBar.text.toString()) } })
        top.addView(Button(this).apply { text = "📥"; setOnClickListener { showTasks() } })
        top.addView(Button(this).apply { text = "🖥"; setOnClickListener { toggleDesktop() } })

        web = WebView(this)
        mobileUa = web.settings.userAgentString
        ua = mobileUa
        web.settings.apply {
            javaScriptEnabled = true; domStorageEnabled = true
            setSupportMultipleWindows(false); javaScriptCanOpenWindowsAutomatically = false
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(v: WebView, t: String) { title = t }
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                if (AdBlock.isAd(r.url.host ?: ""))
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                val path = r.url.path?.lowercase() ?: ""
                if (path.endsWith(".m3u8") || path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".mkv")) {
                    val ref = r.requestHeaders["Referer"] ?: currentPage
                    val u = r.url.toString()
                    runOnUiThread { if (!found.containsKey(u)) { found[u] = Found(u, ref); updateBtn() } }
                }
                return null
            }
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                val sc = r.url.scheme ?: ""
                return (sc != "http" && sc != "https") || AdBlock.isAd(r.url.host ?: "")
            }
            override fun onPageStarted(v: WebView, url: String, f: Bitmap?) {
                currentPage = url; found.clear(); updateBtn(); urlBar.setText(url)
            }
        }

        dlBtn = Button(this).apply { text = "⬇ Download (0)"; setOnClickListener { showList() } }
        status = TextView(this).apply { gravity = Gravity.CENTER; setPadding(8, 4, 8, 4) }
        root.addView(top)
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(status)
        root.addView(dlBtn)
        setContentView(root)

        Tasks.listener = {
            runOnUiThread {
                val a = Tasks.list.filter { it.state == 0 }
                status.text = if (a.isEmpty()) Tasks.list.lastOrNull()?.progress ?: "" else "⬇ ${a.size} active · ${a.last().progress}"
            }
        }
        go("https://www.google.com")
    }

    override fun onDestroy() { Tasks.listener = null; super.onDestroy() }

    private fun go(input: String) {
        val s = input.trim()
        if (s.isEmpty()) return
        web.loadUrl(
            if (s.startsWith("http://") || s.startsWith("https://")) s
            else if (s.contains(".") && !s.contains(" ")) "https://$s"
            else "https://www.google.com/search?q=" + URLEncoder.encode(s, "UTF-8")
        )
    }

    private fun toggleDesktop() {
        desktop = !desktop
        ua = if (desktop) desktopUa else mobileUa
        web.settings.userAgentString = ua
        web.settings.useWideViewPort = desktop
        web.settings.loadWithOverviewMode = desktop
        Toast.makeText(this, if (desktop) "Desktop mode ON" else "Desktop mode OFF", Toast.LENGTH_SHORT).show()
        web.reload()
    }

    private fun updateBtn() { dlBtn.text = "⬇ Download (${found.size})" }

    private fun label(f: Found): String {
        val p = android.net.Uri.parse(f.url)
        val type = if ((p.path ?: "").lowercase().endsWith(".m3u8")) "HLS" else "VIDEO"
        return "[$type] ${p.lastPathSegment ?: "stream"}\n${p.host}"
    }

    private fun showList() {
        if (found.isEmpty()) { Toast.makeText(this, "Kono video paoa jayni. Video play koro.", Toast.LENGTH_SHORT).show(); return }
        val items = found.values.toList()
        AlertDialog.Builder(this).setTitle("Detected videos")
            .setItems(items.map { label(it) }.toTypedArray()) { _, i -> pickQuality(items[i]) }.show()
    }

    private fun pickQuality(f: Found) {
        Toast.makeText(this, "Checking quality...", Toast.LENGTH_SHORT).show()
        Thread {
            val vs = try { HlsDownloader(applicationContext).variants(f.url, f.referer, ua) } catch (e: Exception) { emptyList() }
            runOnUiThread {
                if (vs.size <= 1) enqueue(vs.firstOrNull()?.second ?: f.url, f)
                else AlertDialog.Builder(this).setTitle("Select quality")
                    .setItems(vs.map { it.first }.toTypedArray()) { _, i -> enqueue(vs[i].second, f) }.show()
            }
        }.start()
    }

    private fun enqueue(url: String, f: Found) {
        val name = title.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').take(40).ifEmpty { "video" }
        val t = Tasks.add(url, f.referer, name)
        startForegroundService(Intent(this, DownloadService::class.java).putExtra("id", t.id).putExtra("ua", ua))
        Toast.makeText(this, "Download started", Toast.LENGTH_SHORT).show()
    }

    private fun showTasks() {
        val l = Tasks.list.toList().reversed()
        if (l.isEmpty()) { Toast.makeText(this, "Kono download nai", Toast.LENGTH_SHORT).show(); return }
        AlertDialog.Builder(this).setTitle("Downloads (tap: cancel / open folder)")
            .setItems(l.map { "${it.name}\n${it.progress}" }.toTypedArray()) { _, i ->
                val t = l[i]
                if (t.state == 0) { t.cancelled = true; Toast.makeText(this, "Cancelling...", Toast.LENGTH_SHORT).show() }
                else startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            }.setNegativeButton("Close", null).show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() else super.onBackPressed() }
}
