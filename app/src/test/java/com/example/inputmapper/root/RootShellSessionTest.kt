package com.example.inputmapper.root

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assert.assertThrows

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

    @Test fun keyCodeBoundsMatchSupportedAndroidInputRange() {
        assertEquals(0, RootShellSession.MIN_KEY_CODE)
        assertEquals(288, RootShellSession.MAX_KEY_CODE)
    }

    @Test fun invalidKeyCodeIsRejectedBeforeStartingRootShell() {
        val session = RootShellSession(processFactory = { error("Root shell must not start") })
        try {
            assertThrows(IllegalArgumentException::class.java) { session.injectKeyTap(-1) }
            assertThrows(IllegalArgumentException::class.java) { session.injectKeyTap(289) }
        } finally {
            session.close()
        }
    }
}
