package com.ibng.typemaster.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibng.typemaster.data.local.TypeMasterDatabase
import com.ibng.typemaster.data.preferences.AppPreferences
import com.ibng.typemaster.data.preferences.AppSettings
import com.ibng.typemaster.data.repository.TypeMasterRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context.applicationContext) }
    val settings by prefs.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val db = remember { TypeMasterDatabase.getInstance(context) }
    val repo = remember { TypeMasterRepository(db.typeMasterDao(), db) }
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { repo.exportBackup() }.onSuccess { json ->
                runCatching { context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) } ?: error("Cannot write file") }
                    .onSuccess { message = "Backup exported successfully." }
                    .onFailure { message = "Export failed: ${it.message}" }
            }.onFailure { message = "Export failed: ${it.message}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Cannot read file") }
                .onSuccess { json -> runCatching { repo.importBackup(json) }
                    .onSuccess { message = "Backup imported. Existing history and lesson progress were replaced." }
                    .onFailure { message = "Import failed: ${it.message}" } }
                .onFailure { message = "Import failed: ${it.message}" }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Settings & Backup") }, navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }) }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Appearance", style = MaterialTheme.typography.titleLarge)
            Text("Theme")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (key, label) ->
                    FilterChip(selected = settings.theme == key, onClick = { scope.launch { prefs.update { it.copy(theme = key) } } }, label = { Text(label) })
                }
            }
            Text("Typing font size · ${(settings.fontScale * 100).toInt()}%")
            Slider(value = settings.fontScale, onValueChange = { v -> scope.launch { prefs.update { it.copy(fontScale = v) } } }, valueRange = .8f..1.5f)
            Text("Typing area width · ${settings.typingWidth}%")
            Slider(value = settings.typingWidth.toFloat(), onValueChange = { v -> scope.launch { prefs.update { it.copy(typingWidth = v.toInt()) } } }, valueRange = 60f..100f, steps = 7)
            HorizontalDivider()
            Text("Typing preferences", style = MaterialTheme.typography.titleLarge)
            SettingSwitch("Show timer", settings.showTimer) { v -> scope.launch { prefs.update { it.copy(showTimer = v) } } }
            SettingSwitch("Show on-screen keyboard", settings.showKeyboard) { v -> scope.launch { prefs.update { it.copy(showKeyboard = v) } } }
            SettingSwitch("Keyboard sound preference", settings.keyboardSound) { v -> scope.launch { prefs.update { it.copy(keyboardSound = v) } } }
            Text("Sound toggle is saved; audible key playback is not yet connected to the typing engine.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider()
            Text("Daily goal", style = MaterialTheme.typography.titleLarge)
            Text("Target completed tests per day: ${settings.dailyGoal}")
            Slider(value = settings.dailyGoal.toFloat(), onValueChange = { v -> scope.launch { prefs.update { it.copy(dailyGoal = v.toInt()) } } }, valueRange = 1f..20f, steps = 18)
            HorizontalDivider()
            Text("Backup & restore", style = MaterialTheme.typography.titleLarge)
            Text("JSON backup includes test history and lesson progress. Import replaces current records.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = { exportLauncher.launch("typemaster-backup.json") }, modifier = Modifier.fillMaxWidth()) { Text("Export JSON backup") }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Import JSON backup") }
            OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) { Text("Reset all progress") }
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary)
        }
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false }, title = { Text("Reset all progress?") },
        text = { Text("This permanently deletes all test history and lesson progress, and restores default settings.") },
        confirmButton = { TextButton(onClick = { confirmReset = false; scope.launch { repo.resetAllProgress(); prefs.reset(); message = "All progress and settings have been reset." } }) { Text("Reset") } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
    )
}

@Composable
private fun SettingSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
