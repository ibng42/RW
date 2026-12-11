package com.example.inputmapper

import com.example.inputmapper.domain.model.AppSection
import org.junit.Assert.assertEquals
import org.junit.Test

class Stage1FoundationTest {

    @Test
    fun `stage 1 navigation has seven sections`() {
        assertEquals(7, AppSection.entries.size)
        assertEquals("Home", AppSection.HOME.label)
        assertEquals("Mapping Editor", AppSection.EDITOR.label)
        assertEquals("Settings", AppSection.SETTINGS.label)
    }
}
