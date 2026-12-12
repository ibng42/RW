package com.example.inputmapper.root

import java.io.IOException

/** Performs an explicit, read-only root authorization check. */
object RootAccessManager {
    fun isRootUid(output: String): Boolean =
        Regex("(?:^|\\s)uid=0(?:\\(|\\s|$)").containsMatchIn(output)

    fun checkRootAccess(): RootCheckResult {
        return try {
            val process = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val exitCode = process.waitFor()
            when {
                exitCode == 0 && isRootUid(output) -> RootCheckResult.Granted(output)
                output.isNotBlank() -> RootCheckResult.Denied(output)
                else -> RootCheckResult.Unavailable("The su command did not return root identity.")
            }
        } catch (error: IOException) {
            RootCheckResult.Unavailable(error.message ?: " su command is unavailable.")
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            RootCheckResult.Unavailable("Root check was interrupted.")
        } catch (error: SecurityException) {
            RootCheckResult.Unavailable(error.message ?: "Root check was blocked.")
        }
    }
}

sealed class RootCheckResult {
    data class Granted(val identity: String) : RootCheckResult()
    data class Denied(val details: String) : RootCheckResult()
    data class Unavailable(val reason: String) : RootCheckResult()
}
