package app.pangyi.android.ui.review

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.EbbinghausEngine
import app.pangyi.android.core.EbbinghausIntensity
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.exp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    tts: RussianTtsManager,
    onOpenAccountRanking: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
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
                },
                actions = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenAccountRanking()
                    }) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = "查看双端排行榜")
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

            // Real Compose Canvas Dual Ebbinghaus Forgetting vs Retention Curve
            EbbinghausRetentionChart(intensity = prefs.ebbinghausIntensity)

            // 60-Second Sprint Flash Review with real Ebbinghaus scheduling + haptics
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
                            onClick = {
                                if (prefs.savedVocab.isNotEmpty()) {
                                    haptic.pangyiConfirm(prefs.hapticsEnabled)
                                    sprintActive = true
                                }
                            },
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
                                    haptic.pangyiTap(prefs.hapticsEnabled)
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
                                    haptic.pangyiConfirm(prefs.hapticsEnabled)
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
private fun EbbinghausRetentionChart(intensity: EbbinghausIntensity) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val mutedColor = MaterialTheme.colorScheme.outline
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val reviewDays = remember(intensity) { intensity.intervalsDays.take(4).toSet() }
    val finalBoost = when (intensity) {
        EbbinghausIntensity.INTENSIVE -> "94%"
        EbbinghausIntensity.STANDARD -> "89%"
        EbbinghausIntensity.RELAXED -> "82%"
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("遗忘曲线 vs 间隔复习双曲线", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("30天留存 ≈ $finalBoost", style = MaterialTheme.typography.labelSmall, color = primaryColor)
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val w = size.width
                val h = size.height
                val totalDays = 30f

                // Baseline horizontal grid lines
                listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, h * frac),
                        end = Offset(w, h * frac),
                        strokeWidth = 1f
                    )
                }

                // Natural forgetting curve (no review)
                val decayPath = Path()
                for (d in 0..30) {
                    val x = (d / totalDays) * w
                    val retention = exp(-d / 5.5).toFloat().coerceIn(0.12f, 1f)
                    val y = h - retention * (h - 12f) - 6f
                    if (d == 0) decayPath.moveTo(x, y) else decayPath.lineTo(x, y)
                }
                drawPath(decayPath, color = mutedColor, style = Stroke(width = 4f, cap = StrokeCap.Round))

                // Spaced repetition curve (resets & flattens decay at each review interval)
                val boostPath = Path()
                var lastResetDay = 0f
                var stability = 4.5f
                for (d in 0..30) {
                    if (d in reviewDays) {
                        lastResetDay = d.toFloat()
                        stability *= 1.85f
                    }
                    val x = (d / totalDays) * w
                    val retention = exp(-(d - lastResetDay) / stability).toFloat().coerceIn(0.2f, 1f)
                    val y = h - retention * (h - 12f) - 6f
                    if (d == 0) boostPath.moveTo(x, y) else boostPath.lineTo(x, y)
                }
                drawPath(boostPath, color = primaryColor, style = Stroke(width = 6f, cap = StrokeCap.Round))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("红线：旁译${intensity.titleZh}复习", style = MaterialTheme.typography.labelSmall, color = primaryColor)
                Text("灰线：无复习自然遗忘", style = MaterialTheme.typography.labelSmall, color = mutedColor)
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
