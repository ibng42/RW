package com.ibng.typemaster.ui.lessons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ibng.typemaster.data.repository.LessonRepository
import com.ibng.typemaster.domain.engine.TextSegmenter
import com.ibng.typemaster.domain.models.Language
import com.ibng.typemaster.domain.models.Lesson
import com.ibng.typemaster.domain.models.LessonCategory
import com.ibng.typemaster.domain.models.LessonLevel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LessonsScreen(onBack: () -> Unit, onStart: (Lesson) -> Unit) {
    val context = LocalContext.current
    var language by rememberSaveable { mutableStateOf(Language.ENGLISH) }
    var level by rememberSaveable { mutableStateOf<LessonLevel?>(null) }

    val all = remember(language) { LessonRepository.load(context, language) }
    val groups = remember(all, level) {
        val filtered = all.filter { level == null || it.level == level }
        LessonCategory.entries.mapNotNull { c ->
            filtered.filter { it.category == c }.takeIf { it.isNotEmpty() }?.let { c to it }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lessons") },
                navigationIcon = { TextButton(onClick = onBack) { Text("← Back") } }
            )
        }
    ) { inner ->
        Column(Modifier.padding(inner).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Language.entries.forEach { lang ->
                    FilterChip(selected = language == lang, onClick = { language = lang }, label = { Text(lang.label) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = level == null, onClick = { level = null }, label = { Text("All levels") })
                LessonLevel.entries.forEach { l ->
                    FilterChip(selected = level == l, onClick = { level = l }, label = { Text(l.label) })
                }
            }
            if (groups.isEmpty()) {
                Text("No lessons found.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(300.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groups.forEach { (category, lessons) ->
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                category.label,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(lessons, key = { it.id }) { lesson ->
                            LessonCard(lesson) { onStart(lesson) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonCard(lesson: Lesson, onClick: () -> Unit) {
    val units = remember(lesson) { TextSegmenter.units(lesson.text) }
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(lesson.title, style = MaterialTheme.typography.titleSmall)
            Text(
                "${lesson.level.label} · ${units.size} characters",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                units.take(40).joinToString("") + if (units.size > 40) "…" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
