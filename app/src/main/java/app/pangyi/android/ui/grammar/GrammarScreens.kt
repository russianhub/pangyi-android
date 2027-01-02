package app.pangyi.android.ui.grammar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.GrammarLesson
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrammarScreen(
    lessons: List<GrammarLesson>,
    prefs: AppPreferences,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var selected by remember { mutableStateOf<GrammarLesson?>(null) }
    var query by remember { mutableStateOf("") }
    var showStress by remember { mutableStateOf(true) }
    val answers = remember { mutableStateMapOf<String, Int>() }

    val filteredLessons = remember(lessons, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) lessons
        else lessons.filter {
            it.titleZh.lowercase().contains(q) ||
                it.titleRu.lowercase().contains(q) ||
                it.ruleZh.lowercase().contains(q)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text(selected?.titleZh ?: "俄语语法速查宝典（${lessons.size} 讲）", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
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
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "清空")
                                }
                            }
                        },
                        placeholder = { Text("检索语法讲义（如：六格、体、运动动词…）") },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
                items(filteredLessons, key = { it.id }) { lesson ->
                    val doneQ = lesson.questions.count { answers.containsKey(it.id) }
                    val okQ = lesson.questions.count { answers[it.id] == it.answerIndex }
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth().clickable {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            selected = lesson
                        },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    lesson.titleZh,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (lesson.questions.isNotEmpty()) {
                                    Text(
                                        if (doneQ > 0) "自测 $okQ/${lesson.questions.size}" else "${lesson.questions.size} 题",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (doneQ == lesson.questions.size && okQ == lesson.questions.size) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            Text(lesson.titleRu, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                lesson.ruleZh.take(80) + if (lesson.ruleZh.length > 80) "…" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            val lesson = selected ?: return@Scaffold
            val doneQ = lesson.questions.count { answers.containsKey(it.id) }
            val okQ = lesson.questions.count { answers[it.id] == it.answerIndex }
            val progress = if (lesson.questions.isEmpty()) 1f else doneQ.toFloat() / lesson.questions.size.toFloat()

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = showStress,
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                showStress = !showStress
                            },
                            label = { Text(if (showStress) "红标重音：开" else "原汁无重音") }
                        )
                        if (lesson.questions.isNotEmpty()) {
                            Text(
                                "随堂进度 $doneQ/${lesson.questions.size} · 答对 $okQ",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (lesson.questions.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }

                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(lesson.titleRu, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            StressedRussianText(
                                text = if (showStress) lesson.ruleZh else RussianTextProcessor.stripStress(lesson.ruleZh),
                                prefs = prefs,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }

                if (lesson.examples.isNotEmpty()) {
                    item { Text("典型例句（${lesson.examples.size}）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(lesson.examples) { ex ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StressedRussianText(
                                    text = if (showStress) ex.ru else RussianTextProcessor.stripStress(ex.ru),
                                    prefs = prefs,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(ex.zh, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                RussianSpeakControls(
                                    onSpeakNormal = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        tts.speak(ex.ru, prefs.speechRate.toFloat(), false)
                                    },
                                    onSpeakSlow = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        tts.speak(ex.ru, prefs.speechRate.toFloat(), true)
                                    }
                                )
                            }
                        }
                    }
                }

                if (lesson.questions.isNotEmpty()) {
                    item { Text("随堂自测（${lesson.questions.size} 题）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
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
                                        modifier = Modifier.fillMaxWidth().clickable(enabled = picked == null) {
                                            if (oIdx == q.answerIndex) {
                                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                            } else {
                                                haptic.pangyiTap(prefs.hapticsEnabled)
                                            }
                                            answers[q.id] = oIdx
                                            tts.speak(opt, prefs.speechRate.toFloat(), false)
                                        },
                                        colors = CardDefaults.cardColors(containerColor = bg)
                                    ) {
                                        StressedRussianText(
                                            text = if (showStress) opt else RussianTextProcessor.stripStress(opt),
                                            prefs = prefs,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                                if (picked != null) {
                                    Text(q.whyZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                lesson.questions.forEach { answers.remove(it.id) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Text(" 重做本讲随堂自测")
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
