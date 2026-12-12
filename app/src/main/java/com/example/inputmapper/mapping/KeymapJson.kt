package com.example.inputmapper.mapping

import com.example.inputmapper.mapping.zones.KeyActionMode
import com.example.inputmapper.mapping.zones.KeymapDocument
import com.example.inputmapper.mapping.zones.MappingZone
import com.example.inputmapper.mapping.zones.NormRect
import com.example.inputmapper.mapping.zones.ZoneType
import org.json.JSONArray
import org.json.JSONObject

/** Versioned, portable JSON format for Input Mapper keymaps. */
object KeymapJson {
    const val CURRENT_VERSION = 1
    const val MAX_ZONES = 200
    const val MAX_JSON_CHARS = 1_000_000
    private const val MAX_ANDROID_KEY_CODE = 288

    fun toJson(doc: KeymapDocument): String {
        val root = JSONObject()
        root.put("format", "input-mapper-keymap")
        root.put("version", doc.version)
        root.put("name", doc.name)
        root.put("packageName", doc.packageName ?: JSONObject.NULL)
        root.put("mouseSensitivityX", doc.mouseSensitivityX.toDouble())
        root.put("mouseSensitivityY", doc.mouseSensitivityY.toDouble())
        root.put("lookZoneId", doc.lookZoneId ?: JSONObject.NULL)
        root.put("cursorVisible", doc.cursorVisible)
        val arr = JSONArray()
        doc.zones.forEach { arr.put(zoneToJson(it)) }
        root.put("zones", arr)
        return root.toString(2)
    }

    fun fromJson(json: String): KeymapDocument {
        require(json.length <= MAX_JSON_CHARS) { "Keymap file is too large" }
        val root = JSONObject(json)
        val version = root.optInt("version", CURRENT_VERSION)
        require(version == CURRENT_VERSION) { "Unsupported keymap version: $version" }
        val zonesArr = root.optJSONArray("zones") ?: JSONArray()
        require(zonesArr.length() <= MAX_ZONES) { "Too many zones (maximum $MAX_ZONES)" }
        val zones = mutableListOf<MappingZone>()
        for (i in 0 until zonesArr.length()) zones += zoneFromJson(zonesArr.getJSONObject(i))
        return KeymapDocument(
            version = version,
            name = root.optString("name", "Untitled"),
            packageName = if (root.isNull("packageName")) null else root.optString("packageName"),
            zones = zones,
            mouseSensitivityX = root.optDouble("mouseSensitivityX", 1.0).toFloat(),
            mouseSensitivityY = root.optDouble("mouseSensitivityY", 1.0).toFloat(),
            lookZoneId = if (root.isNull("lookZoneId")) null else root.optString("lookZoneId"),
            cursorVisible = root.optBoolean("cursorVisible", true)
        )
    }

    /** Returns null for valid documents, otherwise a human-readable validation error. */
    fun validationError(json: String): String? = try {
        require(json.isNotBlank()) { "File is empty" }
        require(json.length <= MAX_JSON_CHARS) { "File is too large" }
        val root = JSONObject(json)
        val format = root.optString("format", "input-mapper-keymap")
        require(format == "input-mapper-keymap") { "This is not an Input Mapper keymap" }
        val version = root.optInt("version", -1)
        require(version == CURRENT_VERSION) { "Unsupported keymap version: $version" }
        val name = root.optString("name", "").trim()
        require(name.isNotEmpty() && name.length <= 100) { "Keymap name must be 1–100 characters" }
        val sx = root.optDouble("mouseSensitivityX", 1.0)
        val sy = root.optDouble("mouseSensitivityY", 1.0)
        require(sx.isFinite() && sx in 0.1..10.0 && sy.isFinite() && sy in 0.1..10.0) {
            "Mouse sensitivity must be between 0.1 and 10"
        }
        val zones = root.optJSONArray("zones") ?: JSONArray()
        require(zones.length() <= MAX_ZONES) { "Too many zones (maximum $MAX_ZONES)" }
        val ids = HashSet<String>()
        for (i in 0 until zones.length()) {
            val z = zones.optJSONObject(i) ?: throw IllegalArgumentException("Zone ${i + 1} is invalid")
            val id = z.optString("id", "").trim()
            require(id.isNotEmpty() && ids.add(id)) { "Zone IDs must be present and unique" }
            require(z.optString("name", "Zone").length <= 80) { "Zone ${i + 1} name is too long" }
            try { ZoneType.valueOf(z.optString("type", "KEY")) }
            catch (_: Exception) { throw IllegalArgumentException("Zone ${i + 1} has an unknown type") }
            try { KeyActionMode.valueOf(z.optString("actionMode", "HOLD")) }
            catch (_: Exception) { throw IllegalArgumentException("Zone ${i + 1} has an unknown action mode") }
            val x = z.optDouble("x", Double.NaN)
            val y = z.optDouble("y", Double.NaN)
            val w = z.optDouble("w", Double.NaN)
            val h = z.optDouble("h", Double.NaN)
            require(listOf(x, y, w, h).all { it.isFinite() } && x >= 0.0 && y >= 0.0 && w > 0.0 && h > 0.0 && x + w <= 1.0 && y + h <= 1.0) {
                "Zone ${i + 1} is outside the screen bounds"
            }
            val dead = z.optDouble("deadZone", 0.05)
            val radius = z.optDouble("analogRadius", 0.1)
            val zx = z.optDouble("sensitivityX", 1.0)
            val zy = z.optDouble("sensitivityY", 1.0)
            require(dead.isFinite() && dead in 0.0..0.95 && radius.isFinite() && radius in 0.001..1.0 &&
                zx.isFinite() && zx in 0.1..10.0 && zy.isFinite() && zy in 0.1..10.0) {
                "Zone ${i + 1} has invalid sensitivity or radius values"
            }
            val keys = z.optJSONArray("keyCodes") ?: JSONArray()
            for (k in 0 until keys.length()) {
                val code = keys.optInt(k, -1)
                require(code in 0..MAX_ANDROID_KEY_CODE) { "Zone ${i + 1} has an invalid key code" }
            }
            val meta = z.optInt("requiredMetaState", 0)
            require(meta >= 0) { "Zone ${i + 1} has invalid modifier flags" }
            val buttons = z.optJSONArray("mouseButtons") ?: JSONArray()
            for (b in 0 until buttons.length()) {
                require(buttons.optInt(b, -1) in listOf(1, 2, 4, 8, 16)) { "Zone ${i + 1} has an invalid mouse button" }
            }
        }
        null
    } catch (e: Exception) {
        e.message ?: "Invalid keymap JSON"
    }

    fun validate(json: String): Boolean = validationError(json) == null

    private fun zoneToJson(z: MappingZone): JSONObject = JSONObject().apply {
        put("id", z.id); put("type", z.type.name); put("name", z.name); put("enabled", z.enabled)
        put("x", z.rect.x.toDouble()); put("y", z.rect.y.toDouble())
        put("w", z.rect.w.toDouble()); put("h", z.rect.h.toDouble())
        put("actionMode", z.actionMode.name); put("sensitivityX", z.sensitivityX.toDouble())
        put("sensitivityY", z.sensitivityY.toDouble()); put("deadZone", z.deadZone.toDouble())
        put("analogRadius", z.analogRadius.toDouble()); put("macroId", z.macroId ?: JSONObject.NULL)
        put("notes", z.notes); put("keyCodes", JSONArray(z.keyCodes)); put("mouseButtons", JSONArray(z.mouseButtons))
        put("requiredMetaState", z.requiredMetaState)
    }

    private fun zoneFromJson(o: JSONObject): MappingZone {
        val type = ZoneType.valueOf(o.optString("type", "KEY"))
        val mode = KeyActionMode.valueOf(o.optString("actionMode", "HOLD"))
        val keysArr = o.optJSONArray("keyCodes") ?: JSONArray()
        val keys = (0 until keysArr.length()).map { keysArr.getInt(it) }
        val buttonsArr = o.optJSONArray("mouseButtons") ?: JSONArray()
        val buttons = (0 until buttonsArr.length()).map { buttonsArr.getInt(it) }
        return MappingZone(
            id = o.optString("id"), type = type, name = o.optString("name", "Zone"),
            enabled = o.optBoolean("enabled", true),
            rect = NormRect(o.optDouble("x", 0.4).toFloat(), o.optDouble("y", 0.4).toFloat(),
                o.optDouble("w", 0.12).toFloat(), o.optDouble("h", 0.12).toFloat()),
            keyCodes = keys, mouseButtons = buttons, requiredMetaState = o.optInt("requiredMetaState", 0), actionMode = mode,
            sensitivityX = o.optDouble("sensitivityX", 1.0).toFloat(),
            sensitivityY = o.optDouble("sensitivityY", 1.0).toFloat(),
            deadZone = o.optDouble("deadZone", 0.05).toFloat(),
            analogRadius = o.optDouble("analogRadius", 0.1).toFloat(),
            macroId = if (o.isNull("macroId")) null else o.optString("macroId"),
            notes = o.optString("notes", "")
        )
    }
}
