package com.example.inputmapper

import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun serviceState_defaults() {
        // Basic sanity – domain model loads
        val stopped = com.example.inputmapper.domain.model.ServiceState.STOPPED
        assertEquals("STOPPED", stopped.name)
    }
}
