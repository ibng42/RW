package com.ibng.typemaster.ui.typing

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibng.typemaster.domain.models.Language
import com.ibng.typemaster.ui.keyboard.VirtualKeyboard

/** Isolated so per-keystroke updates only recompose the keyboard, not the whole typing screen. */
@Composable
fun KeyboardSection(vm: TypingViewModel, language: Language, landscape: Boolean) {
    val prefs by vm.keyboardPrefs.collectAsStateWithLifecycle()
    val passage by vm.passage.collectAsStateWithLifecycle()
    val pressed by vm.pressed.collectAsStateWithLifecycle()

    if (prefs.show) {
        if (language == Language.ENGLISH) {
            VirtualKeyboard(
                next = passage.next,
                pressed = pressed?.unit,
                showFingerZones = prefs.fingerZones,
                showHomeRow = prefs.homeRow,
                keyHeight = if (landscape) 24.dp else 34.dp
            )
        } else {
            Text(
                "The on-screen keyboard shows English QWERTY only. Bengali typing uses the Bengali keyboard installed on your device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
