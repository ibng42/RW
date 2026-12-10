package com.ibng.typemaster.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun fingerColor(f: Finger): Color = when (f) {
    Finger.L_PINKY -> Color(0xFFE57373)
    Finger.L_RING -> Color(0xFFFFB74D)
    Finger.L_MIDDLE -> Color(0xFFFFF176)
    Finger.L_INDEX -> Color(0xFF81C784)
    Finger.R_INDEX -> Color(0xFF4DD0E1)
    Finger.R_MIDDLE -> Color(0xFF64B5F6)
    Finger.R_RING -> Color(0xFFBA68C8)
    Finger.R_PINKY -> Color(0xFFF06292)
    Finger.THUMB -> Color(0xFFB0BEC5)
}

@Composable
fun VirtualKeyboard(
    next: String?,
    pressed: String?,
    showFingerZones: Boolean,
    showHomeRow: Boolean,
    keyHeight: Dp,
    modifier: Modifier = Modifier
) {
    val nextHit = remember(next) { next?.let { KeyboardLayout.locate(it) } }
    val pressedHit = remember(pressed) { pressed?.let { KeyboardLayout.locate(it) } }
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(5.dp)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        KeyboardLayout.rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { key ->
                    if (key.id == KeyboardLayout.SPACER) {
                        Spacer(Modifier.weight(key.weight).height(keyHeight))
                    } else {
                        val isNext = nextHit != null && (nextHit.keyId == key.id || nextHit.shiftId == key.id)
                        val isPressed = pressedHit != null && (pressedHit.keyId == key.id || pressedHit.shiftId == key.id)
                        val bg = when {
                            isPressed -> scheme.primary
                            isNext -> scheme.primary.copy(alpha = 0.35f)
                            showFingerZones -> fingerColor(key.finger).copy(alpha = 0.35f)
                            else -> scheme.surfaceVariant
                        }
                        Box(
                            Modifier
                                .weight(key.weight)
                                .height(keyHeight)
                                .clip(shape)
                                .background(bg)
                                .then(if (isNext && !isPressed) Modifier.border(2.dp, scheme.primary, shape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                key.label,
                                fontSize = 11.sp,
                                maxLines = 1,
                                color = if (isPressed) scheme.onPrimary else scheme.onSurface
                            )
                            if (showHomeRow && key.isHome) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 3.dp)
                                        .size(width = 10.dp, height = 2.dp)
                                        .background(scheme.onSurface.copy(alpha = 0.7f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
