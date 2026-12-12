package com.example.inputmapper.domain.macro

import org.json.JSONArray
import org.json.JSONObject

/** A deliberately small, portable macro instruction set. */
enum class MacroAction { KEY_TAP, KEY_DOWN, KEY_UP, DELAY }

data class MacroStep(
    val action: MacroAction,
    val keyCode: Int = 0,
    val delayMs: Long = 0L
)

data class MacroSequence(
    val version: Int = 1,
    val name: String,
    val steps: List<MacroStep>,
    val enabled: Boolean = true
)

object MacroSequenceCodec {
    const val VERSION = 1
    const val MAX_STEPS = 100
    const val MAX_DELAY_MS = 10_000L
    const val MAX_TOTAL_DELAY_MS = 60_000L
    private const val MAX_KEY_CODE = 288

    fun encode(sequence: MacroSequence): String {
        validate(sequence)?.let { throw IllegalArgumentException(it) }
        val root = JSONObject().put("version", sequence.version)
            .put("name", sequence.name).put("enabled", sequence.enabled)
        val array = JSONArray()
        sequence.steps.forEach { step ->
            array.put(JSONObject().put("action", step.action.name)
                .put("keyCode", step.keyCode).put("delayMs", step.delayMs))
        }
        return root.put("steps", array).toString()
    }

    /** Decodes either one macro object or an exported array of macro objects. */
    fun decodeMany(json: String): List<MacroSequence> {
        require(json.length <= 1_000_000) { "Macro bundle is too large" }
        val trimmed = json.trim()
        if (trimmed.startsWith("[")) {
            val array = JSONArray(trimmed)
            require(array.length() in 1..100) { "Macro bundle must contain 1–100 macros" }
            return (0 until array.length()).map { index -> decode(array.getJSONObject(index).toString()) }
        }
        return listOf(decode(trimmed))
    }

    fun decode(json: String): MacroSequence {
        require(json.length <= 100_000) { "Macro data is too large" }
        val root = JSONObject(json)
        val array = root.optJSONArray("steps") ?: JSONArray()
        val steps = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            MacroStep(
                action = MacroAction.valueOf(item.getString("action")),
                keyCode = item.optInt("keyCode", 0),
                delayMs = item.optLong("delayMs", 0L)
            )
        }
        val result = MacroSequence(
            version = root.optInt("version", -1),
            name = root.optString("name", ""),
            steps = steps,
            enabled = root.optBoolean("enabled", true)
        )
        validate(result)?.let { throw IllegalArgumentException(it) }
        return result
    }

    fun validate(sequence: MacroSequence): String? = try {
        require(sequence.version == VERSION) { "Unsupported macro version" }
        require(sequence.name.trim().isNotEmpty() && sequence.name.length <= 60) {
            "Macro name must be 1–60 characters"
        }
        require(sequence.steps.isNotEmpty()) { "Add at least one step" }
        require(sequence.steps.size <= MAX_STEPS) { "Maximum $MAX_STEPS steps allowed" }
        var totalDelay = 0L
        sequence.steps.forEachIndexed { index, step ->
            when (step.action) {
                MacroAction.KEY_TAP, MacroAction.KEY_DOWN, MacroAction.KEY_UP ->
                    require(step.keyCode in 1..MAX_KEY_CODE) { "Step ${index + 1}: invalid Android key code" }
                MacroAction.DELAY -> {
                    require(step.delayMs in 1..MAX_DELAY_MS) {
                        "Step ${index + 1}: delay must be 1–$MAX_DELAY_MS ms"
                    }
                    totalDelay += step.delayMs
                }
            }
        }
        require(totalDelay <= MAX_TOTAL_DELAY_MS) { "Total delay cannot exceed 60 seconds" }
        null
    } catch (e: Exception) { e.message ?: "Invalid macro" }
}
