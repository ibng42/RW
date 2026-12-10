package com.ibng.typemaster.ui.results

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibng.typemaster.components.MetricTile
import com.ibng.typemaster.components.displayKey
import com.ibng.typemaster.components.formatClock
import com.ibng.typemaster.components.oneDecimal
import com.ibng.typemaster.ui.typing.TypingViewModel

@Composable
fun ResultScreen(vm: TypingViewModel, onRetry: () -> Unit, onHome: () -> Unit) {
    val result by vm.result.collectAsStateWithLifecycle()
    val r = result

    Scaffold { inner ->
        Column(
            Modifier.padding(inner).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (r == null) {
                Text("No result available.")
                Button(onClick = onHome) { Text("Home") }
            } else {
                Text("Result", style = MaterialTheme.typography.headlineSmall)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(r.wpm.oneDecimal(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                        Text("words per minute", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val big = MaterialTheme.typography.titleLarge
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("CPM", r.cpm.oneDecimal(), Modifier.weight(1f), big)
                    MetricTile("Accuracy", "${r.accuracy.oneDecimal()}%", Modifier.weight(1f), big)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Correct chars", r.correctChars.toString(), Modifier.weight(1f), big)
                    MetricTile("Incorrect chars", r.incorrectChars.toString(), Modifier.weight(1f), big)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Duration", formatClock(r.durationMs / 1000), Modifier.weight(1f), big)
                    MetricTile(
                        "Consistency",
                        r.consistency?.let { "${it.toInt()}%" } ?: "—",
                        Modifier.weight(1f),
                        big
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Correct keystrokes", r.correctKeystrokes.toString(), Modifier.weight(1f), big)
                    MetricTile("Mistakes made", r.errorKeystrokes.toString(), Modifier.weight(1f), big)
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Weak keys", style = MaterialTheme.typography.titleMedium)
                        if (r.weakKeys.isEmpty()) {
                            Text("No mistakes in this test.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            r.weakKeys.forEach { w ->
                                Text("${displayKey(w.key)} — missed ${w.misses}×")
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onHome, modifier = Modifier.weight(1f)) { Text("Home") }
                    Button(onClick = onRetry, modifier = Modifier.weight(1f)) { Text("Try again") }
                }
            }
        }
    }
}
