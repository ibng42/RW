package com.example.inputmapper.data.backup

import com.example.inputmapper.data.database.entity.KeymapEntity
import com.example.inputmapper.mapping.KeymapJson
import org.json.JSONArray
import org.json.JSONObject

/** Portable, validated backup format for all saved keymap profiles. */
object KeymapBackupCodec {
    const val FORMAT = "input-mapper-backup"
    const val VERSION = 1
    const val MAX_KEYMAPS = 500
    const val MAX_BACKUP_CHARS = 20_000_000

    fun encode(keymaps: List<KeymapEntity>): String {
        require(keymaps.size <= MAX_KEYMAPS) { "Too many keymaps to back up" }
        val entries = JSONArray()
        keymaps.forEach { item ->
            val error = KeymapJson.validationError(item.jsonContent)
            require(error == null) { "Cannot back up '${item.name}': ${error ?: "invalid keymap"}" }
            val document = JSONObject(KeymapJson.toJson(KeymapJson.fromJson(item.jsonContent)))
            entries.put(JSONObject().apply {
                put("name", item.name)
                put("packageName", item.packageName ?: JSONObject.NULL)
                put("isDefault", item.isDefault)
                put("document", document)
            })
        }
        return JSONObject().apply {
            put("format", FORMAT)
            put("version", VERSION)
            put("createdAt", System.currentTimeMillis())
            put("keymaps", entries)
        }.toString(2)
    }

    fun decode(json: String): List<KeymapEntity> {
        require(json.isNotBlank()) { "Backup file is empty" }
        require(json.length <= MAX_BACKUP_CHARS) { "Backup file is too large" }
        val root = JSONObject(json)
        require(root.optString("format") == FORMAT) { "This is not an InputMapper backup" }
        val version = root.optInt("version", -1)
        require(version == VERSION) { "Unsupported backup version: $version" }
        val entries = root.optJSONArray("keymaps") ?: throw IllegalArgumentException("Backup has no keymap list")
        require(entries.length() <= MAX_KEYMAPS) { "Backup contains too many keymaps" }
        val now = System.currentTimeMillis()
        val restored = ArrayList<KeymapEntity>(entries.length())
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: throw IllegalArgumentException("Backup entry ${i + 1} is invalid")
            val name = entry.optString("name", "").trim()
            require(name.isNotEmpty() && name.length <= 100) { "Backup entry ${i + 1} has an invalid name" }
            val document = entry.optJSONObject("document") ?: throw IllegalArgumentException("Backup entry ${i + 1} has no document")
            val documentJson = document.toString()
            val error = KeymapJson.validationError(documentJson)
            require(error == null) { "Backup entry '${name}' is invalid: $error" }
            val packageName = if (entry.isNull("packageName")) null else entry.optString("packageName").takeIf { it.isNotBlank() }
            restored += KeymapEntity(
                id = 0,
                name = name,
                packageName = packageName,
                version = KeymapJson.CURRENT_VERSION,
                jsonContent = KeymapJson.toJson(KeymapJson.fromJson(documentJson)),
                createdAt = now,
                updatedAt = now,
                isDefault = entry.optBoolean("isDefault", false)
            )
        }
        return restored
    }
}
