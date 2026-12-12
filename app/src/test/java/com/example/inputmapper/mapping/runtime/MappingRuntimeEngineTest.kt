package com.example.inputmapper.mapping.runtime

import com.example.inputmapper.domain.model.MappedInputEvent
import com.example.inputmapper.mapping.zones.KeyActionMode
import com.example.inputmapper.mapping.zones.KeymapDocument
import com.example.inputmapper.mapping.zones.MappingZone
import com.example.inputmapper.mapping.zones.NormRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MappingRuntimeEngineTest {
    private fun key(down: Boolean) = MappedInputEvent.Key(29, 0, down, 0, 1, 100L)
    private fun document(mode: KeyActionMode = KeyActionMode.TAP) = KeymapDocument(
        zones = listOf(MappingZone(keyCodes = listOf(29), rect = NormRect(0.4f, 0.4f, 0.2f, 0.2f), actionMode = mode))
    )

    @Test fun keyDownMapsToZoneCenter() {
        val actions = MappingRuntimeEngine().process(key(true), document(), 1000, 2000)
        assertEquals(listOf(MappingRuntimeEngine.Action.Tap(500, 1000)), actions)
    }

    @Test fun repeatedKeyDownIsIgnoredUntilKeyUp() {
        val engine = MappingRuntimeEngine()
        assertEquals(1, engine.process(key(true), document(), 100, 100).size)
        assertTrue(engine.process(key(true), document(), 100, 100).isEmpty())
        engine.process(key(false), document(), 100, 100)
        assertEquals(1, engine.process(key(true), document(), 100, 100).size)
    }

    @Test fun disabledZoneDoesNotMap() {
        val doc = document().copy(zones = document().zones.map { it.copy(enabled = false) })
        assertTrue(MappingRuntimeEngine().process(key(true), doc, 100, 100).isEmpty())
    }

    @Test fun unsupportedHoldModeIsNotFakedAsTap() {
        assertTrue(MappingRuntimeEngine().process(key(true), document(KeyActionMode.HOLD), 100, 100).isEmpty())
    }

    @Test fun invalidScreenSizeProducesNoAction() {
        assertTrue(MappingRuntimeEngine().process(key(true), document(), 0, 100).isEmpty())
    }
}
