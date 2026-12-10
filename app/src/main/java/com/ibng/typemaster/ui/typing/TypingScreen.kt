package com.ibng.typemaster.ui.typing

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibng.typemaster.components.MetricTile
import com.ibng.typemaster.components.formatClock
import com.ibng.typemaster.domain.engine.UnitState
import com.ibng.typemaster.domain.models.Language
import com.ibng.typemaster.domain.models.TestMode

@Composable
fun TypingScreen(vm: TypingViewModel, onExit: () -> Unit, onFinished: () -> Unit) {
    val phase by vm.phase.collectAsStateWithLifecycle()
    val passage by vm.passage.collectAsStateWithLifecycle()
    val live by vm.live.collectAsStateWithLifecycle()
    val config by vm.sessionConfig.collectAsStateWithLifecycle()
    val title by vm.sessionTitle.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val fontScale by vm.fontScale.collectAsStateWithLifecycle()
    val showTimer by vm.showTimer.collectAsStateWithLifecycle()
    val typingWidth by vm.typingWidth.collectAsStateWithLifecycle()

    BackHandler(onBack = onExit)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.pause() }
    LaunchedEffect(phase) { if (phase == Phase.FINISHED) onFinished() }

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    // Initialised from the ViewModel so a rotation keeps the field in sync with the engine.
    var field by remember(session) {
        mutableStateOf(TextFieldValue(vm.typedText, TextRange(vm.typedText.length)))
    }
    val scroll = rememberScrollState()
    val paused = phase == Phase.PAUSED

    LaunchedEffect(session, paused) {
        if (!paused && phase != Phase.FINISHED && phase != Phase.IDLE) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Scaffold { inner ->
        Column(
            Modifier.padding(inner).fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (landscape) 6.dp else 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onExit) { Text("← Back") }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { vm.setKeyboardPrefs { it.copy(show = !it.show) } }) { Text("Keys") }
                TextButton(onClick = { vm.adjustFont(-0.1f) }) { Text("A−") }
                TextButton(onClick = { vm.adjustFont(0.1f) }) { Text("A+") }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val timeText = if (live.timeLeftMs != null) formatClock((live.timeLeftMs!! + 999) / 1000)
                else formatClock(live.elapsedMs / 1000)
                if (showTimer) MetricTile("Time", timeText, Modifier.weight(1f))
                MetricTile("WPM", live.wpm.toInt().toString(), Modifier.weight(1f))
                MetricTile("CPM", live.cpm.toInt().toString(), Modifier.weight(1f))
                MetricTile("Accuracy", live.accuracy?.let { "${it.toInt()}%" } ?: "—", Modifier.weight(1f))
                MetricTile("Errors", live.errors.toString(), Modifier.weight(1f))
            }

            Card(
                Modifier.weight(1f).fillMaxWidth(typingWidth / 100f).clickable {
                    if (!paused) {
                        focusRequester.requestFocus()
                        keyboard?.show()
                    }
                }
            ) {
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll, enabled = false).padding(16.dp)) {
                        PassageView(passage, fontScale, config.language, scroll)
                    }
                    if (paused) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                "Paused — press Resume or Esc",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else if (!focused && phase == Phase.READY) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                            Text(
                                "Tap here, then start typing",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }

            KeyboardSection(vm, config.language, landscape)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { if (paused) vm.resume() else vm.pause() },
                    enabled = phase == Phase.RUNNING || paused,
                    modifier = Modifier.weight(1f)
                ) { Text(if (paused) "Resume" else "Pause") }
                OutlinedButton(onClick = { vm.restart() }, modifier = Modifier.weight(1f)) { Text("Restart") }
                if (config.mode == TestMode.ZEN) {
                    Button(
                        onClick = { vm.finishNow() },
                        enabled = phase == Phase.RUNNING || paused,
                        modifier = Modifier.weight(1f)
                    ) { Text("Finish") }
                }
            }

            // Invisible input sink: receives soft-keyboard, IME (Bengali) and physical-keyboard text.
            BasicTextField(
                value = field,
                onValueChange = { nv ->
                    if (nv.text == field.text) {
                        field = keepCursorAtEnd(nv)
                    } else {
                        val accepted = vm.onInput(nv.text)
                        field = if (accepted == nv.text) keepCursorAtEnd(nv)
                        else TextFieldValue(accepted, TextRange(accepted.length))
                    }
                },
                modifier = Modifier
                    .size(1.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) {
                            false
                        } else when {
                            e.key == Key.Escape -> {
                                if (phase == Phase.PAUSED) vm.resume() else vm.pause()
                                true
                            }
                            e.isCtrlPressed && e.key == Key.R -> {
                                vm.restart()
                                true
                            }
                            // Paste is not allowed during a test.
                            e.isCtrlPressed && e.key == Key.V -> true
                            else -> false
                        }
                    },
                singleLine = true,
                textStyle = TextStyle(color = Color.Transparent),
                cursorBrush = SolidColor(Color.Transparent),
                keyboardOptions = KeyboardOptions(
                    // English: password-type disables suggestions/autocorrect so every key commits directly.
                    // Bengali: normal text input so the installed Bengali IME can compose conjuncts.
                    keyboardType = if (config.language == Language.ENGLISH) KeyboardType.Password else KeyboardType.Text,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.None
                )
            )
        }
    }
}

private fun keepCursorAtEnd(v: TextFieldValue): TextFieldValue =
    if (v.composition == null && v.selection.start != v.text.length) v.copy(selection = TextRange(v.text.length)) else v

private class PassageStyles(
    val untyped: SpanStyle,
    val correct: SpanStyle,
    val incorrect: SpanStyle,
    val pending: SpanStyle,
    val cursor: SpanStyle
)

private class BuiltPassage(val text: AnnotatedString, val cursorOffset: Int)

private fun buildPassage(s: PassageState, st: PassageStyles): BuiltPassage {
    var cursorOffset = 0
    val text = buildAnnotatedString {
        var i = 0
        while (i < s.units.size) {
            if (i == s.cursor) {
                cursorOffset = length
                withStyle(st.cursor) { append(s.units[i]) }
                i++
                continue
            }
            val state = s.states[i]
            val run = StringBuilder()
            var j = i
            while (j < s.units.size && j != s.cursor && s.states[j] == state) {
                run.append(s.units[j])
                j++
            }
            val style = when (state) {
                UnitState.CORRECT -> st.correct
                UnitState.INCORRECT -> st.incorrect
                UnitState.PENDING -> st.pending
                UnitState.UNTYPED -> st.untyped
            }
            withStyle(style) { append(run.toString()) }
            i = j
        }
        if (s.cursor >= s.units.size) {
            cursorOffset = length
            withStyle(st.cursor) { append(" ") }
        }
    }
    return BuiltPassage(text, cursorOffset)
}

@Composable
private fun PassageView(state: PassageState, fontScale: Float, language: Language, scroll: ScrollState) {
    val scheme = MaterialTheme.colorScheme
    val onSurface = scheme.onSurface
    val error = scheme.error
    val errorContainer = scheme.errorContainer
    val primary = scheme.primary

    val styles = remember(onSurface, error, errorContainer, primary) {
        PassageStyles(
            untyped = SpanStyle(color = onSurface.copy(alpha = 0.45f)),
            correct = SpanStyle(color = onSurface),
            incorrect = SpanStyle(color = error, background = errorContainer),
            pending = SpanStyle(color = primary, background = primary.copy(alpha = 0.18f)),
            cursor = SpanStyle(color = onSurface, background = primary.copy(alpha = 0.30f), textDecoration = TextDecoration.Underline)
        )
    }
    val built = remember(state, styles) { buildPassage(state, styles) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val fontSize = (22f * fontScale).sp

    Text(
        text = built.text,
        onTextLayout = { layout = it },
        fontSize = fontSize,
        lineHeight = fontSize * 1.7f,
        fontFamily = if (language == Language.ENGLISH) FontFamily.Monospace else FontFamily.Default,
        modifier = Modifier.fillMaxWidth()
    )

    val line = layout?.getLineForOffset(built.cursorOffset.coerceIn(0, built.text.length)) ?: 0
    LaunchedEffect(line, fontScale) {
        val l = layout ?: return@LaunchedEffect
        val target = l.getLineTop((line - 1).coerceAtLeast(0)).toInt()
        scroll.animateScrollTo(target)
    }
}
