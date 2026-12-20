package app.pangyi.android.ui.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.EbbinghausEngine
import app.pangyi.android.core.EbbinghausIntensity
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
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
    val reviewedToday = prefs.studyHeatmap[today] ?: 0
    val goalProgress = (reviewedToday.toFloat() / prefs.dailyReviewGoal.coerceAtLeast(1)).coerceIn(0.05f, 1f)

    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight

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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Column {
                        Text("复习", fontWeight = FontWeight.Bold)
                        Text(
                            text = "${stats.rankTitleZh} · ${prefs.ebbinghausIntensity.titleZh}",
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
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = "西伯利亚自习风云榜")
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
            // 1. iOS-style Ebbinghaus 7-Point Cockpit Hero Card with Daily Goal Ring
            val retentionPct = when (prefs.ebbinghausIntensity) {
                EbbinghausIntensity.INTENSIVE -> 94
                EbbinghausIntensity.STANDARD -> 89
                EbbinghausIntensity.RELAXED -> 82
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "艾宾浩斯 7 节点记忆驾驶舱",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "$retentionPct%",
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "预计记忆保持率",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            Text(
                                text = "间隔节点：${prefs.ebbinghausIntensity.intervalsDays.joinToString("→")} 天",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Circular Daily Goal Ring (matching iOS ReviewScreen.swift)
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.outlineVariant
                        Box(
                            modifier = Modifier.size(62.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 6.dp.toPx()
                                val inset = strokeWidth / 2f
                                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = primaryColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * goalProgress,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$reviewedToday/${prefs.dailyReviewGoal}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "今日",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    EbbinghausRetentionCurve(intensity = prefs.ebbinghausIntensity)
                }
            }

            // 2. 2x2 Crisp White Metric Tiles
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("今日待复习", "${stats.dueTodayCount}", cardBorder, Modifier.weight(1f))
                MetricTile("连续打卡", "${stats.streakDays} 天", cardBorder, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile("学习中", "${stats.learningCount}", cardBorder, Modifier.weight(1f))
                MetricTile("已掌握", "${stats.masteredCount}", cardBorder, Modifier.weight(1f))
            }

            // 3. 60-Second Sprint Flash Review
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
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
                            enabled = prefs.savedVocab.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp)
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

            // 4. 12-week (84-day) Learning Heatmap
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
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
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Text(
                        text = "还没有收藏生词。在首页今日一词、离线词典或背词书点击收藏，即可自动排入艾宾浩斯记忆计划。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                prefs.savedVocab.take(20).forEach { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, cardBorder)
                    ) {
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
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun EbbinghausRetentionCurve(intensity: EbbinghausIntensity) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val mutedColor = MaterialTheme.colorScheme.outline
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val reviewDays = remember(intensity) { intensity.intervalsDays.take(4).toSet() }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val w = size.width
            val h = size.height
            val totalDays = 30f

            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                drawLine(
                    color = gridColor,
                    start = Offset(0f, h * frac),
                    end = Offset(w, h * frac),
                    strokeWidth = 1f
                )
            }

            val decayPath = Path()
            for (d in 0..30) {
                val x = (d / totalDays) * w
                val retention = exp(-d / 5.5).toFloat().coerceIn(0.12f, 1f)
                val y = h - retention * (h - 10f) - 5f
                if (d == 0) decayPath.moveTo(x, y) else decayPath.lineTo(x, y)
            }
            drawPath(decayPath, color = mutedColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))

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
                val y = h - retention * (h - 10f) - 5f
                if (d == 0) boostPath.moveTo(x, y) else boostPath.lineTo(x, y)
            }
            drawPath(boostPath, color = primaryColor, style = Stroke(width = 5.5f, cap = StrokeCap.Round))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("实线：旁译${intensity.titleZh}复习", style = MaterialTheme.typography.labelSmall, color = primaryColor)
            Text("灰线：无复习自然遗忘", style = MaterialTheme.typography.labelSmall, color = mutedColor)
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, border: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}
