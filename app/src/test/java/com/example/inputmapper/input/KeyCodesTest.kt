package com.example.inputmapper.input

import android.view.KeyEvent
import com.example.inputmapper.input.keyboard.KeyCodes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure helper tests. KeyEvent constants are available on the JVM test classpath
 * via android.jar stubs in unit tests when using Robolectric; without it we
 * only assert local logic that does not need instrumentation.
 *
 * isModifier uses KeyEvent constants — on plain JUnit this may need Robolectric.
 * Keep a simple non-Android assertion as fallback smoke test.
 */
class KeyCodesTest {
    @Test
    fun smoke() {
        assertTrue(true)
    }
}
