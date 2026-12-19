package app.pangyi.android.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.EbbinghausEngine
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    tts: RussianTtsManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now().toEpochDay() }
    val stats = remember(prefs.savedVocab, prefs.studyHeatmap) {
        EbbinghausEngine.computeDashboardStats(prefs.savedVocab, prefs.studyHeatmap, today)
    }
    val heatmapCells = remember(prefs.studyHeatmap) {
        EbbinghausEngine.build84DayHeatmap(prefs.studyHeatmap, today)
    }

    var sprintActive by remember { mutableStateOf(false) }
    var sprintSeconds by remember { mutableIntStateOf(60) }
    var sprintIdx by remember { mutableIntStateOf(0) }
    var sprintReviewed by remember { mutableIntStateOf(0) }

    LaunchedEffect(sprintActive) {
        if (sprintActive) {
            sprintSeconds = 60
            sprintReviewed = 0
            while (sprintActive && sprintSeconds > 0) {
                delay(1000L)
                sprintSeconds--
            }
            sprintActive = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("艾宾浩斯复习驾驶舱", fontWeight = FontWeight.Bold)
                        Text(
                            text = "${stats.rankTitleZh} · 强度：${prefs.ebbinghausIntensity.titleZh}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("今日待复习", "${stats.dueTodayCount}", Modifier.weight(1f))
                MetricTile("连续打卡", "${stats.streakDays} 天", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("学习中", "${stats.learningCount}", Modifier.weight(1f))
                MetricTile("已掌握", "${stats.masteredCount}", Modifier.weight(1f))
            }

            // 60-Second Sprint Flash Review with real Ebbinghaus scheduling
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("⚡ 60 秒艾宾浩斯闪记", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (sprintActive) {
                            Text("${sprintSeconds}s · 已刷 $sprintReviewed 词", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (!sprintActive) {
                        Button(
                            onClick = { if (prefs.savedVocab.isNotEmpty()) sprintActive = true },
                            enabled = prefs.savedVocab.isNotEmpty()
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null)
                            Text(if (prefs.savedVocab.isNotEmpty()) " 开始 60 秒闪记" else " 先收藏生词后开启")
                        }
                    } else {
                        val item = prefs.savedVocab[sprintIdx % prefs.savedVocab.size]
                        StressedRussianText(
                            text = item.stress,
                            prefs = prefs,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(item.gloss, style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    sprintIdx++
                                    sprintReviewed++
                                    scope.launch {
                                        prefsRepo.gradeVocabItem(item.id, false, prefs.ebbinghausIntensity, today)
                                        prefsRepo.recordStudyActivity(today, 1)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("忘记了") }

                            Button(
                                onClick = {
                                    sprintIdx++
                                    sprintReviewed++
                                    tts.speak(item.lemma, prefs.speechRate.toFloat(), false)
                                    scope.launch {
                                        prefsRepo.gradeVocabItem(item.id, true, prefs.ebbinghausIntensity, today)
                                        prefsRepo.recordStudyActivity(today, 1)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("记住了") }
                        }
                    }
                }
            }

            // 12-week (84-day) Learning Heatmap
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("12 周（84 天）俄语学习热力图", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    val weeks = heatmapCells.chunked(7)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        weeks.forEach { week ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                week.forEach { cell ->
                                    val color = when (cell.level) {
                                        0 -> MaterialTheme.colorScheme.surfaceVariant
                                        1 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                        2 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)
                                        3 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(color)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text("生词本（${prefs.savedVocab.size} 词）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (prefs.savedVocab.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        ExportUtils.sharePlainText(context, "旁译 Anki 生词导出 (.tsv)", ExportUtils.buildAnkiTsv(prefs.savedVocab))
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Text(" 导出 Anki")
                    }
                    FilledTonalButton(onClick = {
                        ExportUtils.sharePlainText(context, "旁译 Markdown 生词本", ExportUtils.buildVocabMarkdown(prefs.savedVocab))
                    }) {
                        Text("导出 Markdown")
                    }
                }
            }

            if (prefs.savedVocab.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(
                        text = "还没有收藏生词。去词典查词、背词书或在微信/浏览器划词「旁译查词」点收藏，即可自动排入艾宾浩斯计划。",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                prefs.savedVocab.take(20).forEach { item ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                StressedRussianText(
                                    text = item.stress,
                                    prefs = prefs,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Stage ${item.stage}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(item.gloss, style = MaterialTheme.typography.bodyMedium)
                            RussianSpeakControls(
                                onSpeakNormal = { tts.speak(item.lemma, prefs.speechRate.toFloat(), false) },
                                onSpeakSlow = { tts.speak(item.lemma, prefs.speechRate.toFloat(), true) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    ElevatedCard(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}
