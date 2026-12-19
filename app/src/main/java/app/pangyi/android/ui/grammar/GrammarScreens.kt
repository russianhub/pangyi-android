package app.pangyi.android.ui.grammar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.GrammarLesson
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrammarScreen(
    lessons: List<GrammarLesson>,
    prefs: AppPreferences,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    var selected by remember { mutableStateOf<GrammarLesson?>(null) }
    val answers = remember { mutableStateMapOf<String, Int>() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selected?.titleZh ?: "俄语语法速查宝典（${lessons.size} 讲）", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selected != null) selected = null else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        if (selected == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(lessons, key = { it.id }) { lesson ->
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth().clickable { selected = lesson },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(lesson.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(lesson.titleRu, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                lesson.ruleZh.take(80) + "…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            val lesson = selected!!
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(lesson.titleRu, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            StressedRussianText(text = lesson.ruleZh, prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                if (lesson.examples.isNotEmpty()) {
                    item { Text("典型例句", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(lesson.examples) { ex ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StressedRussianText(text = ex.ru, prefs = prefs, style = MaterialTheme.typography.titleMedium)
                                Text(ex.zh, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                RussianSpeakControls(
                                    onSpeakNormal = { tts.speak(ex.ru, prefs.speechRate.toFloat(), false) },
                                    onSpeakSlow = { tts.speak(ex.ru, prefs.speechRate.toFloat(), true) }
                                )
                            }
                        }
                    }
                }

                if (lesson.questions.isNotEmpty()) {
                    item { Text("随堂自测", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(lesson.questions, key = { it.id }) { q ->
                        val picked = answers[q.id]
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(q.promptZh, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                q.options.forEachIndexed { oIdx, opt ->
                                    val bg = when {
                                        picked == null -> MaterialTheme.colorScheme.surfaceVariant
                                        oIdx == q.answerIndex -> MaterialTheme.colorScheme.primaryContainer
                                        oIdx == picked -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    }
                                    Card(
                                        modifier = Modifier.fillMaxWidth().clickable(enabled = picked == null) { answers[q.id] = oIdx },
                                        colors = CardDefaults.cardColors(containerColor = bg)
                                    ) {
                                        StressedRussianText(text = opt, prefs = prefs, modifier = Modifier.padding(12.dp))
                                    }
                                }
                                if (picked != null) {
                                    Text(q.whyZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
