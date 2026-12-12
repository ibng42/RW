package com.example.inputmapper.root

import java.io.IOException
import java.util.concurrent.TimeUnit

/** Executes only validated Android input operations through an explicitly authorized su. */
class RootInputInjector(
    private val timeoutSeconds: Long = 3L,
    private val processFactory: (String) -> Process = { command ->
        ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
    }
) {
    data class InjectionResult(val command: String, val output: String, val exitCode: Int)

    fun keyEvent(keyCode: Int): InjectionResult {
        require(keyCode in MIN_KEY_CODE..MAX_KEY_CODE) { "Unsupported Android key code" }
        return execute("input keyevent $keyCode")
    }

    fun tap(x: Int, y: Int, screenWidth: Int, screenHeight: Int): InjectionResult {
        validatePoint(x, y, screenWidth, screenHeight)
        return execute("input tap $x $y")
    }

    /** Sends one touch lifecycle event. Callers own DOWN/MOVE/UP ordering. */
    fun motionEvent(
        action: TouchAction,
        x: Int,
        y: Int,
        screenWidth: Int,
        screenHeight: Int
    ): InjectionResult {
        validatePoint(x, y, screenWidth, screenHeight)
        return execute("input motionevent ${action.name} $x $y")
    }

    fun swipe(
        startX: Int, startY: Int, endX: Int, endY: Int,
        screenWidth: Int, screenHeight: Int, durationMs: Int = DEFAULT_SWIPE_DURATION_MS
    ): InjectionResult {
        validatePoint(startX, startY, screenWidth, screenHeight)
        validatePoint(endX, endY, screenWidth, screenHeight)
        require(durationMs in MIN_SWIPE_DURATION_MS..MAX_SWIPE_DURATION_MS) {
            "Swipe duration must be between $MIN_SWIPE_DURATION_MS and $MAX_SWIPE_DURATION_MS ms"
        }
        return execute("input swipe $startX $startY $endX $endY $durationMs")
    }

    private fun validatePoint(x: Int, y: Int, width: Int, height: Int) {
        require(width > 0 && height > 0) { "Screen dimensions must be positive" }
        require(x in 0 until width && y in 0 until height) { "Touch coordinates are outside the screen" }
    }

    private fun execute(command: String): InjectionResult {
        var process: Process? = null
        try {
            process = processFactory(command)
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                throw IllegalStateException("Root input command timed out")
            }
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val code = process.exitValue()
            if (code != 0) throw IllegalStateException(output.ifBlank { "Root input command failed ($code)" })
            return InjectionResult(command, output, code)
        } catch (error: IOException) {
            throw IllegalStateException(error.message ?: "Unable to start su", error)
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            process?.destroyForcibly()
            throw IllegalStateException("Root input command interrupted", error)
        } finally {
            if (process?.isAlive == true) process.destroyForcibly()
        }
    }

    enum class TouchAction { DOWN, MOVE, UP, CANCEL }

    companion object {
        const val MIN_KEY_CODE = 0
        const val MAX_KEY_CODE = 288
        const val MIN_SWIPE_DURATION_MS = 1
        const val MAX_SWIPE_DURATION_MS = 10_000
        const val DEFAULT_SWIPE_DURATION_MS = 300
    }
}
