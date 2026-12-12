package com.example.inputmapper.data.backup

import com.example.inputmapper.data.database.entity.KeymapEntity
import com.example.inputmapper.mapping.KeymapJson
import com.example.inputmapper.mapping.zones.KeymapDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeymapBackupCodecTest {
    private fun item(name: String, packageName: String? = null, default: Boolean = false) =
        KeymapEntity(name = name, packageName = packageName, isDefault = default,
            jsonContent = KeymapJson.toJson(KeymapDocument(name = name, packageName = packageName)))

    @Test fun backupRoundTripsMultipleProfilesAndMetadata() {
        val restored = KeymapBackupCodec.decode(KeymapBackupCodec.encode(listOf(
            item("Global", default = true), item("Shooter", "com.example.game")
        )))
        assertEquals(2, restored.size)
        assertEquals("Global", restored[0].name)
        assertTrue(restored[0].isDefault)
        assertNull(restored[0].packageName)
        assertEquals("Shooter", restored[1].name)
        assertEquals("com.example.game", restored[1].packageName)
        assertEquals(0L, restored[0].id)
        assertTrue(KeymapJson.validate(restored[1].jsonContent))
    }

    @Test fun rejectsWrongBackupFormatAndUnsupportedVersion() {
        assertFalse(runCatching { KeymapBackupCodec.decode("{}") }.isSuccess)
        val unsupported = """{"format":"input-mapper-backup","version":99,"keymaps":[]}"""
        assertFalse(runCatching { KeymapBackupCodec.decode(unsupported) }.isSuccess)
    }

    @Test fun rejectsInvalidKeymapEntryBeforeRestore() {
        val invalid = """{"format":"input-mapper-backup","version":1,"keymaps":[{"name":"Broken","document":{"format":"input-mapper-keymap","version":1,"name":"Broken","zones":[{}]}}]}"""
        assertFalse(runCatching { KeymapBackupCodec.decode(invalid) }.isSuccess)
    }
}
