package com.ibng.typemaster.ui.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibng.typemaster.data.local.LessonProgressEntity
import com.ibng.typemaster.data.local.TestSessionEntity
import com.ibng.typemaster.ui.typing.TypingViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(vm: TypingViewModel, onBack: () -> Unit) {
    val sessions by vm.recentSessions.collectAsStateWithLifecycle(initialValue = emptyList())
    val lessons by vm.lessonProgress.collectAsStateWithLifecycle(initialValue = emptyList())
    val now = System.currentTimeMillis()
    val todayStart = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis
    val today = sessions.filter { it.completedAt >= todayStart }
    val week = sessions.filter { it.completedAt >= now - 7L * 24 * 60 * 60 * 1000 }
    val month = sessions.filter { it.completedAt >= now - 30L * 24 * 60 * 60 * 1000 }
    val best = sessions.maxOfOrNull { it.wpm } ?: 0.0
    val average = sessions.takeIf { it.isNotEmpty() }?.map { it.wpm }?.average() ?: 0.0
    val accuracy = sessions.takeIf { it.isNotEmpty() }?.map { it.accuracy }?.average() ?: 0.0

    Scaffold(topBar = { TopAppBar(title = { Text("Statistics") }, navigationIcon = {
        TextButton(onClick = onBack) { Text("Back") }
    }) }) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Your typing overview", style = MaterialTheme.typography.titleLarge)
                    Text("Results are saved locally on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Total tests", sessions.size.toString(), Modifier.weight(1f))
                    StatCard("Personal best", "${best.oneDecimal()} WPM", Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Average WPM", average.oneDecimal(), Modifier.weight(1f))
                    StatCard("Average accuracy", "${accuracy.oneDecimal()}%", Modifier.weight(1f))
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Progress", style = MaterialTheme.typography.titleMedium)
                        Text("Today: ${today.size} tests · ${today.map { it.wpm }.averageOrZero().oneDecimal()} average WPM")
                        Text("Last 7 days: ${week.size} tests · ${week.map { it.wpm }.averageOrZero().oneDecimal()} average WPM")
                        Text("Last 30 days: ${month.size} tests · ${month.map { it.wpm }.averageOrZero().oneDecimal()} average WPM")
                    }
                }
            }
            item {
                ChartCard("WPM trend · recent tests", sessions.take(12).reversed().map { it.wpm })
            }
            item {
                ChartCard("Accuracy trend · recent tests", sessions.take(12).reversed().map { it.accuracy })
            }
            item {
                Text("Lesson progress", style = MaterialTheme.typography.titleLarge)
            }
            if (lessons.isEmpty()) {
                item { EmptyCard("No lessons completed yet. Start a lesson to track your progress here.") }
            } else {
                items(lessons, key = { it.lessonId }) { lesson -> LessonProgressCard(lesson) }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent test history", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (sessions.isNotEmpty()) TextButton(onClick = { vm.clearHistory() }) { Text("Clear history") }
                }
            }
            if (sessions.isEmpty()) {
                item { EmptyCard("No typing tests saved yet. Complete a test to see your history.") }
            } else {
                items(sessions, key = { it.id }) { session ->
                    HistoryCard(session, onDelete = { vm.deleteHistoryItem(session.id) })
                }
            }
            item { androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun ChartCard(title: String, values: List<Double>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (values.size < 2) {
                Text("Complete at least two tests to see a trend chart.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val min = values.minOrNull() ?: 0.0
                val max = values.maxOrNull() ?: 1.0
                Canvas(Modifier.fillMaxWidth().height(112.dp)) {
                    val range = (max - min).coerceAtLeast(1.0)
                    val points = values.mapIndexed { index, value ->
                        Offset(
                            x = size.width * index / (values.size - 1),
                            y = size.height - ((value - min) / range).toFloat() * (size.height - 12.dp.toPx()) - 6.dp.toPx()
                        )
                    }
                    val path = Path().apply {
                        points.forEachIndexed { index, point ->
                            if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                        }
                    }
                    drawPath(path, color = androidx.compose.ui.graphics.Color(0xFF2E7D32), style = Stroke(width = 3.dp.toPx()))
                    points.forEach { drawCircle(color = androidx.compose.ui.graphics.Color(0xFF2E7D32), radius = 4.dp.toPx(), center = it) }
                }
                Text("${min.oneDecimal()} – ${max.oneDecimal()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LessonProgressCard(progress: LessonProgressEntity) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(progress.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text(if (progress.completed) "Completed" else "In progress", color = MaterialTheme.colorScheme.primary)
            }
            Text("Attempts: ${progress.attempts} · Best: ${progress.bestWpm.oneDecimal()} WPM · Accuracy: ${progress.bestAccuracy.oneDecimal()}%")
        }
    }
}

@Composable
private fun HistoryCard(session: TestSessionEntity, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(session.title, style = MaterialTheme.typography.titleSmall)
                Text("${session.wpm.oneDecimal()} WPM · ${session.accuracy.oneDecimal()}% · ${session.cpm.oneDecimal()} CPM")
                Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(session.completedAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onDelete) { Text("Delete") }
        }
    }
}

@Composable
private fun EmptyCard(message: String) {
    Card(Modifier.fillMaxWidth()) {
        Text(message, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun List<Double>.averageOrZero(): Double = if (isEmpty()) 0.0 else average()
private fun Double.oneDecimal(): String = String.format(Locale.getDefault(), "%.1f", this)
