package com.example.inputmapper.root

import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** A single authorized su shell kept alive while the bound root service is in use.
 * Diagnostics are allow-listed and input operations accept validated numeric arguments only.
 */
class RootShellSession(
    private val timeoutSeconds: Long = 5L,
    private val processFactory: () -> Process = { ProcessBuilder("su", "-c", "sh").redirectErrorStream(true).start() }
) : AutoCloseable {
    private val lock = Any()
    private val readerExecutor = Executors.newSingleThreadExecutor()
    private var process: Process? = null
    private var input: BufferedWriter? = null
    private var output: BufferedReader? = null

    enum class Diagnostic(val shellCommand: String, val label: String) {
        IDENTITY("id", "Root identity"),
        ANDROID_VERSION("getprop ro.build.version.release", "Android version"),
        SDK_VERSION("getprop ro.build.version.sdk", "Android SDK"),
        DEVICE("getprop ro.product.device", "Device codename"),
        SELINUX("getenforce", "SELinux mode"),
        SU_PATH("command -v su", "su binary")
    }

    data class CommandResult(val label: String, val output: String, val exitCode: Int)

    fun isAlive(): Boolean = synchronized(lock) { process?.isAlive == true }

    fun runDiagnostics(): List<CommandResult> = Diagnostic.values().map { run(it) }

    fun run(diagnostic: Diagnostic): CommandResult =
        runAllowlisted(diagnostic.shellCommand, diagnostic.label)

    /** Executes a validated key tap through the already-authorized persistent shell. */
    fun injectKeyTap(keyCode: Int): CommandResult {
        require(keyCode in MIN_KEY_CODE..MAX_KEY_CODE) { "Unsupported Android key code" }
        return runAllowlisted("input keyevent $keyCode", "Key tap $keyCode")
    }

    private fun runAllowlisted(command: String, label: String): CommandResult = synchronized(lock) {
        ensureStarted()
        process ?: error("Root shell is not available")
        val marker = "__INPUTMAPPER_${UUID.randomUUID().toString().replace("-", "")}__"
        val writer = input ?: error("Root shell input is unavailable")
        val reader = output ?: error("Root shell output is unavailable")
        writer.write("$command; rc=${'$'}?; printf '\\n${marker}:%s\\n' \"${'$'}rc\"\n")
        writer.flush()
        val future = readerExecutor.submit<List<String>> {
            val lines = mutableListOf<String>()
            while (true) {
                val line = reader.readLine() ?: throw IllegalStateException("Root shell closed its output")
                if (line.startsWith("$marker:")) {
                    lines += line.substringAfter(':')
                    break
                }
                lines += line
            }
            lines
        }
        try {
            val lines = future.get(timeoutSeconds, TimeUnit.SECONDS)
            val exit = lines.lastOrNull()?.toIntOrNull() ?: -1
            CommandResult(label, lines.dropLast(1).joinToString("\n").trim(), exit)
        } catch (timeout: TimeoutException) {
            future.cancel(true)
            closeProcess()
            throw IllegalStateException("$label timed out")
        } catch (error: Exception) {
            closeProcess()
            throw IllegalStateException(error.cause?.message ?: error.message ?: "Root command failed", error)
        }
    }

    private fun ensureStarted() {
        if (process?.isAlive == true) return
        closeProcess()
        val started = processFactory()
        process = started
        input = BufferedWriter(OutputStreamWriter(started.outputStream))
        output = BufferedReader(InputStreamReader(started.inputStream))
    }

    private fun closeProcess() {
        try { input?.write("exit\n"); input?.flush() } catch (_: Exception) { }
        try { input?.close() } catch (_: Exception) { }
        try { output?.close() } catch (_: Exception) { }
        process?.destroy()
        if (process?.isAlive == true) process?.destroyForcibly()
        input = null
        output = null
        process = null
    }

    companion object {
        const val MIN_KEY_CODE = 0
        const val MAX_KEY_CODE = 288
    }

    override fun close() {
        synchronized(lock) {
            closeProcess()
            readerExecutor.shutdownNow()
        }
    }
}
