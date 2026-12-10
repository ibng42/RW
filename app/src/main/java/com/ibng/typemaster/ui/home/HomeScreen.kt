package com.ibng.typemaster.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibng.typemaster.domain.models.Language
import com.ibng.typemaster.domain.models.TestConfig
import com.ibng.typemaster.domain.models.TestMode
import com.ibng.typemaster.ui.typing.KeyboardPrefs
import com.ibng.typemaster.ui.typing.TypingViewModel

private val durations = listOf(15 to "15s", 30 to "30s", 60 to "60s", 120 to "2m", 300 to "5m", 600 to "10m")
private val wordCounts = listOf(10, 25, 50, 100)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: TypingViewModel, onStart: () -> Unit, onLessons: () -> Unit, onStatistics: () -> Unit, onSettings: () -> Unit, onProgress: () -> Unit) {
    val config by vm.config.collectAsStateWithLifecycle()
    val kb by vm.keyboardPrefs.collectAsStateWithLifecycle()
    var customDuration by rememberSaveable { mutableStateOf(false) }
    var customSeconds by rememberSaveable { mutableStateOf("") }
    val wide = LocalConfiguration.current.screenWidthDp >= 720

    val durationOk = !customDuration || (customSeconds.toIntOrNull() ?: 0) in 5..3600
    val canStart = when (config.mode) {
        TestMode.TIME -> durationOk
        TestMode.CUSTOM -> config.customText.isNotBlank()
        else -> true
    }
    val change: ((TestConfig) -> TestConfig) -> Unit = { vm.setConfig(it) }

    Scaffold(topBar = { TopAppBar(title = { Text("TypeMaster") }) }) { inner ->
        Column(
            Modifier.padding(inner).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        LanguageCard(config, change)
                        ModeCard(config, change)
                    }
                    Box(Modifier.weight(1f)) {
                        OptionsCard(config, change, customDuration, customSeconds,
                            { customDuration = it }, { customSeconds = it })
                    }
                }
            } else {
                LanguageCard(config, change)
                ModeCard(config, change)
                OptionsCard(config, change, customDuration, customSeconds,
                    { customDuration = it }, { customSeconds = it })
            }
            KeyboardCard(kb) { t -> vm.setKeyboardPrefs(t) }
            Button(
                onClick = onStart,
                enabled = canStart,
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) { Text("Start test") }
            OutlinedButton(
                onClick = onLessons,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Lessons") }
            OutlinedButton(onClick = onProgress, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Goals & Achievements") }
            OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Settings & Backup") }
            OutlinedButton(
                onClick = onStatistics,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("Statistics & History") }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageCard(config: TestConfig, change: ((TestConfig) -> TestConfig) -> Unit) {
    SectionCard("Language") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Language.entries.forEach { lang ->
                FilterChip(
                    selected = config.language == lang,
                    onClick = { change { it.copy(language = lang) } },
                    label = { Text(lang.label) }
                )
            }
        }
        if (config.language == Language.BENGALI) {
            Text(
                "Type with any Bengali keyboard installed on your device (e.g. Gboard Bangla, an Avro or Bijoy-style IME). " +
                    "TypeMaster does not include its own Avro/Bijoy engine.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModeCard(config: TestConfig, change: ((TestConfig) -> TestConfig) -> Unit) {
    SectionCard("Mode") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TestMode.entries.forEach { mode ->
                FilterChip(
                    selected = config.mode == mode,
                    onClick = { change { it.copy(mode = mode) } },
                    label = { Text(mode.label) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionsCard(
    config: TestConfig,
    change: ((TestConfig) -> TestConfig) -> Unit,
    customDuration: Boolean,
    customSeconds: String,
    setCustomDuration: (Boolean) -> Unit,
    setCustomSeconds: (String) -> Unit
) {
    SectionCard("Options") {
        when (config.mode) {
            TestMode.TIME -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    durations.forEach { (sec, label) ->
                        FilterChip(
                            selected = !customDuration && config.durationSeconds == sec,
                            onClick = {
                                setCustomDuration(false)
                                change { it.copy(durationSeconds = sec) }
                            },
                            label = { Text(label) }
                        )
                    }
                    FilterChip(
                        selected = customDuration,
                        onClick = { setCustomDuration(true) },
                        label = { Text("Custom") }
                    )
                }
                if (customDuration) {
                    val valid = (customSeconds.toIntOrNull() ?: 0) in 5..3600
                    OutlinedTextField(
                        value = customSeconds,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(4)
                            setCustomSeconds(digits)
                            digits.toIntOrNull()?.let { n ->
                                if (n in 5..3600) change { it.copy(durationSeconds = n) }
                            }
                        },
                        label = { Text("Seconds (5–3600)") },
                        isError = !valid,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            TestMode.WORDS -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wordCounts.forEach { n ->
                        FilterChip(
                            selected = config.wordCount == n,
                            onClick = { change { it.copy(wordCount = n) } },
                            label = { Text("$n words") }
                        )
                    }
                }
            }
            TestMode.CUSTOM -> {
                OutlinedTextField(
                    value = config.customText,
                    onValueChange = { t -> change { it.copy(customText = t) } },
                    label = { Text("Your practice text") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            TestMode.QUOTE -> Text("A random short quote in the selected language.", style = MaterialTheme.typography.bodyMedium)
            TestMode.PARAGRAPH -> Text("A random paragraph in the selected language.", style = MaterialTheme.typography.bodyMedium)
            TestMode.ZEN -> Text(
                "Free typing with no target text and no time limit. Press Finish when you are done.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun KeyboardCard(prefs: KeyboardPrefs, change: ((KeyboardPrefs) -> KeyboardPrefs) -> Unit) {
    SectionCard("On-screen keyboard (English)") {
        SwitchRow("Show keyboard", prefs.show) { v -> change { it.copy(show = v) } }
        SwitchRow("Finger zones", prefs.fingerZones) { v -> change { it.copy(fingerZones = v) } }
        SwitchRow("Home-row markers", prefs.homeRow) { v -> change { it.copy(homeRow = v) } }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
