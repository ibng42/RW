package com.example.inputmapper.root

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RootShellSessionTest {
    @Test fun diagnosticsAreReadOnlyAndAllowListed() {
        val commands = RootShellSession.Diagnostic.values()
        assertEquals(6, commands.size)
        assertTrue(commands.all { command ->
            command.shellCommand.startsWith("id") ||
                command.shellCommand.startsWith("getprop ") ||
                command.shellCommand == "getenforce" ||
                command.shellCommand == "command -v su"
        })
        assertTrue(commands.none { it.shellCommand.contains(";", ignoreCase = false) })
    }
}
