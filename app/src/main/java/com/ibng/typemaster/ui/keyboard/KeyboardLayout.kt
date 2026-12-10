package com.ibng.typemaster.ui.keyboard

enum class Finger(val left: Boolean) {
    L_PINKY(true), L_RING(true), L_MIDDLE(true), L_INDEX(true),
    R_INDEX(false), R_MIDDLE(false), R_RING(false), R_PINKY(false),
    THUMB(true)
}

data class KeyDef(
    val id: String,
    val label: String,
    val shifted: String?,
    val finger: Finger,
    val weight: Float = 1f,
    val isHome: Boolean = false
)

/** keyId = the physical key to press; shiftId = which Shift key is needed (null if none). */
data class KeyHit(val keyId: String, val shiftId: String?)

/** US QWERTY layout with standard touch-typing finger assignment. */
object KeyboardLayout {
    const val SPACER = "_spacer"

    private val fingers13 = listOf(
        Finger.L_PINKY, Finger.L_PINKY, Finger.L_RING, Finger.L_MIDDLE, Finger.L_INDEX, Finger.L_INDEX,
        Finger.R_INDEX, Finger.R_INDEX, Finger.R_MIDDLE, Finger.R_RING, Finger.R_PINKY, Finger.R_PINKY, Finger.R_PINKY
    )
    private val fingersTop = listOf(
        Finger.L_PINKY, Finger.L_RING, Finger.L_MIDDLE, Finger.L_INDEX, Finger.L_INDEX,
        Finger.R_INDEX, Finger.R_INDEX, Finger.R_MIDDLE, Finger.R_RING, Finger.R_PINKY,
        Finger.R_PINKY, Finger.R_PINKY, Finger.R_PINKY
    )
    private val fingersHome = listOf(
        Finger.L_PINKY, Finger.L_RING, Finger.L_MIDDLE, Finger.L_INDEX, Finger.L_INDEX,
        Finger.R_INDEX, Finger.R_INDEX, Finger.R_MIDDLE, Finger.R_RING, Finger.R_PINKY, Finger.R_PINKY
    )
    private val fingersBottom = listOf(
        Finger.L_PINKY, Finger.L_RING, Finger.L_MIDDLE, Finger.L_INDEX, Finger.L_INDEX,
        Finger.R_INDEX, Finger.R_INDEX, Finger.R_MIDDLE, Finger.R_RING, Finger.R_PINKY
    )

    private fun row(base: String, shifted: String, fingers: List<Finger>, home: String = ""): List<KeyDef> =
        base.indices.map { i ->
            val c = base[i]
            KeyDef(
                id = c.toString(),
                label = if (c.isLetter()) c.uppercaseChar().toString() else c.toString(),
                shifted = shifted[i].toString(),
                finger = fingers[i],
                isHome = home.indexOf(c) >= 0
            )
        }

    private fun special(id: String, label: String, weight: Float, finger: Finger) =
        KeyDef(id = id, label = label, shifted = null, finger = finger, weight = weight)

    val rows: List<List<KeyDef>> = listOf(
        row("`1234567890-=", "~!@#$%^&*()_+", fingers13) + special("backspace", "Back", 2f, Finger.R_PINKY),
        listOf(special("tab", "Tab", 1.5f, Finger.L_PINKY)) +
            row("qwertyuiop[]\\", "QWERTYUIOP{}|", fingersTop).let { r -> r.dropLast(1) + r.last().copy(weight = 1.5f) },
        listOf(special("caps", "Caps", 1.75f, Finger.L_PINKY)) +
            row("asdfghjkl;'", "ASDFGHJKL:\"", fingersHome, home = "asdfjkl;") +
            special("enter", "Enter", 2.25f, Finger.R_PINKY),
        listOf(special("shiftL", "Shift", 2.25f, Finger.L_PINKY)) +
            row("zxcvbnm,./", "ZXCVBNM<>?", fingersBottom) +
            special("shiftR", "Shift", 2.75f, Finger.R_PINKY),
        listOf(
            special(SPACER, "", 4.5f, Finger.THUMB),
            special("space", "Space", 6f, Finger.THUMB),
            special(SPACER, "", 4.5f, Finger.THUMB)
        )
    )

    private val index: Map<Char, KeyHit> by lazy {
        val m = HashMap<Char, KeyHit>()
        for (r in rows) for (key in r) {
            val sh = key.shifted ?: continue
            m[key.id[0]] = KeyHit(key.id, null)
            m[sh[0]] = KeyHit(key.id, if (key.finger.left) "shiftR" else "shiftL")
        }
        m[' '] = KeyHit("space", null)
        m
    }

    /** Returns the key (and Shift key) needed to type [unit], or null if it has no key on this layout. */
    fun locate(unit: String): KeyHit? = if (unit.length == 1) index[unit[0]] else null
}
