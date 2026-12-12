package com.example.inputmapper.mapping

import com.example.inputmapper.mapping.zones.KeyActionMode
import com.example.inputmapper.mapping.zones.KeymapDocument
import com.example.inputmapper.mapping.zones.MappingZone
import com.example.inputmapper.mapping.zones.NormRect
import com.example.inputmapper.mapping.zones.ZoneType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeymapJsonTest {
    @Test fun roundTrip_preservesZones() {
        val doc = KeymapDocument(
            name = "Test", packageName = "com.game.demo",
            zones = listOf(
                MappingZone(id = "z1", type = ZoneType.KEY, name = "Fire",
                    rect = NormRect(0.8f, 0.7f, 0.1f, 0.1f), keyCodes = listOf(66, 62), mouseButtons = listOf(1, 2), actionMode = KeyActionMode.TAP),
                MappingZone(id = "z2", type = ZoneType.LOOK, name = "Camera",
                    rect = NormRect(0.5f, 0.2f, 0.4f, 0.5f), sensitivityX = 1.2f, sensitivityY = 0.9f)
            ), mouseSensitivityX = 1.5f
        )
        val json = KeymapJson.toJson(doc)
        assertTrue(KeymapJson.validate(json))
        val back = KeymapJson.fromJson(json)
        assertEquals("Test", back.name)
        assertEquals("com.game.demo", back.packageName)
        assertEquals(2, back.zones.size)
        assertEquals(listOf(66, 62), back.zones[0].keyCodes)
        assertEquals(listOf(1, 2), back.zones[0].mouseButtons)
        assertEquals(ZoneType.LOOK, back.zones[1].type)
        assertEquals(1.5f, back.mouseSensitivityX, 0.001f)
    }

    @Test fun validate_rejectsEmptyObject() { assertFalse(KeymapJson.validate("{}")) }
    @Test fun validate_rejectsFutureVersion() {
        val json = KeymapJson.toJson(KeymapDocument()).replace("\"version\": 1", "\"version\": 99")
        assertNotNull(KeymapJson.validationError(json))
    }
    @Test fun validate_rejectsOutOfBoundsZone() {
        val json = KeymapJson.toJson(KeymapDocument(zones = listOf(
            MappingZone(id = "bad", rect = NormRect(0.9f, 0.2f, 0.2f, 0.2f))
        )))
        assertFalse(KeymapJson.validate(json))
    }
    @Test fun validate_rejectsDuplicateZoneIds() {
        val json = KeymapJson.toJson(KeymapDocument(zones = listOf(
            MappingZone(id = "same"), MappingZone(id = "same")
        )))
        assertNotNull(KeymapJson.validationError(json))
    }
    @Test fun validate_acceptsValidEmptyKeymap() {
        val json = KeymapJson.toJson(KeymapDocument(name = "Empty profile"))
        assertNull(KeymapJson.validationError(json))
    }

    @Test fun modifierFlagsRoundTripAndMissingFieldDefaultsToZero() {
        val zone = com.example.inputmapper.mapping.zones.MappingZone(
            id = "combo", keyCodes = listOf(31), requiredMetaState = 0x1000
        )
        val document = com.example.inputmapper.mapping.zones.KeymapDocument(zones = listOf(zone))
        assertEquals(0x1000, KeymapJson.fromJson(KeymapJson.toJson(document)).zones.single().requiredMetaState)
        val legacy = KeymapJson.toJson(document).replace("\"requiredMetaState\": 4096,", "")
        assertEquals(0, KeymapJson.fromJson(legacy).zones.single().requiredMetaState)
    }
}
