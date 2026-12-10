package com.ibng.typemaster.ui.progress

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibng.typemaster.data.preferences.AppPreferences
import com.ibng.typemaster.ui.typing.TypingViewModel
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(vm: TypingViewModel, onBack: () -> Unit) {
    val sessions by vm.recentSessions.collectAsStateWithLifecycle(initialValue = emptyList())
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = androidx.compose.runtime.remember { AppPreferences(context.applicationContext) }
    val settings by prefs.settings.collectAsStateWithLifecycle(initialValue = com.ibng.typemaster.data.preferences.AppSettings())
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val todayCount = sessions.count { it.completedAt >= todayStart }
    val daySet = sessions.map { java.time.Instant.ofEpochMilli(it.completedAt).atZone(zone).toLocalDate() }.toSet()
    var streak = 0
    var date = if (today in daySet) today else today.minusDays(1)
    while (date in daySet) { streak++; date = date.minusDays(1) }
    val best = sessions.maxOfOrNull { it.wpm } ?: 0.0
    val average = sessions.takeIf { it.isNotEmpty() }?.map { it.wpm }?.average() ?: 0.0
    val totalCorrect = sessions.sumOf { it.correctChars }
    val xp = sessions.sumOf { (it.correctChars / 10) + (it.accuracy / 10).toInt() }
    val level = xp / 100 + 1
    val challengeTarget = 1 + (today.dayOfMonth % 3)
    val challengeDone = todayCount >= challengeTarget

    Scaffold(topBar = { TopAppBar(title = { Text("Goals & Achievements") }, navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { ProgressCard("Daily goal", "$todayCount / ${settings.dailyGoal} tests completed", (todayCount.toFloat() / settings.dailyGoal).coerceIn(0f, 1f)) }
            item { ProgressCard("Daily challenge", "Complete $challengeTarget tests today · ${if (challengeDone) "Completed" else "In progress"}", (todayCount.toFloat() / challengeTarget).coerceIn(0f, 1f)) }
            item { InfoCard("Current streak", "$streak day${if (streak == 1) "" else "s"}", "A day counts when you complete at least one saved test.") }
            item { InfoCard("XP & Level", "$xp XP · Level $level", "XP is calculated from saved correct characters and accuracy. Level increases every 100 XP.") }
            item { InfoCard("Speed comparison", "Average ${"%.1f".format(average)} WPM vs best ${"%.1f".format(best)} WPM", if (best > 0) "Your average is ${"%.1f".format((average / best * 100).coerceIn(0.0, 100.0))}% of your personal best." else "Complete a test to establish your personal best.") }
            item { Text("Badges", style = MaterialTheme.typography.titleLarge) }
            item { BadgeCard("First Steps", sessions.isNotEmpty(), "Complete your first typing test") }
            item { BadgeCard("Practice Regular", sessions.size >= 10, "Complete 10 typing tests · ${sessions.size}/10") }
            item { BadgeCard("Century Club", sessions.size >= 100, "Complete 100 typing tests · ${sessions.size}/100") }
            item { BadgeCard("Speed Starter", best >= 30, "Reach 30 WPM · best ${"%.1f".format(best)}") }
            item { BadgeCard("Accuracy Ace", (sessions.maxOfOrNull { it.accuracy } ?: 0.0) >= 98.0, "Reach 98% accuracy in a test") }
            item { BadgeCard("Week Warrior", streak >= 7, "Build a 7-day streak · $streak/7") }
            item { InfoCard("Progress totals", "${sessions.size} tests · $totalCorrect correct characters", "All calculations use locally saved test sessions.") }
        }
    }
}

@Composable
private fun ProgressCard(title: String, detail: String, progress: Float) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium); Text(detail); LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
    } }
}

@Composable
private fun InfoCard(title: String, value: String, detail: String) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium); Text(value, style = MaterialTheme.typography.headlineSmall); Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } }
}

@Composable
private fun BadgeCard(title: String, unlocked: Boolean, detail: String) {
    Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (unlocked) "🏅" else "🔒", style = MaterialTheme.typography.headlineSmall)
        Column { Text(title, style = MaterialTheme.typography.titleSmall); Text(if (unlocked) "Unlocked" else "Locked", color = if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant); Text(detail, style = MaterialTheme.typography.bodySmall) }
    } }
}
