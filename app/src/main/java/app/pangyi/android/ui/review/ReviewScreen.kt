package app.pangyi.android.ui.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.EbbinghausEngine
import app.pangyi.android.core.EbbinghausIntensity
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SavedVocabItem
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.dictionary.ProDictionaryDetailSheet
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
import app.pangyi.android.ui.theme.PangyiPosAdj
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.exp

private enum class SavedVocabFilter(val labelZh: String, val labelRu: String) {
    ALL("全部", "Все"),
    DUE_TODAY("今日到期", "На сегодня"),
    MASTERED("已掌握", "Выучено")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    tts: RussianTtsManager,
    onOpenAccountRanking: () -> Unit = {},
    onOpenProMembership: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val ru = prefs.usesRussianUi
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

    // 1:1 iOS SavedWords Walkman + Filter + Detail Sheet state
    var vocabFilter by remember { mutableStateOf(SavedVocabFilter.ALL) }
    var vocabQuery by remember { mutableStateOf("") }
    var walkmanPlaying by remember { mutableStateOf(false) }
    var walkmanSlow by remember { mutableStateOf(false) }
    var walkmanIndex by remember { mutableIntStateOf(0) }
    var selectedDetailItem by remember { mutableStateOf<SavedVocabItem?>(null) }

    val visibleVocab = remember(prefs.savedVocab, vocabFilter, vocabQuery, today) {
        val q = vocabQuery.trim().lowercase()
        prefs.savedVocab.filter { item ->
            val filterMatch = when (vocabFilter) {
                SavedVocabFilter.ALL -> true
                SavedVocabFilter.DUE_TODAY -> item.nextReviewEpochDay <= today
                SavedVocabFilter.MASTERED -> item.stage >= 5
            }
            val queryMatch = q.isEmpty() ||
                item.lemma.lowercase().contains(q) ||
                item.stress.lowercase().contains(q) ||
                item.gloss.lowercase().contains(q)
            filterMatch && queryMatch
        }
    }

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

    // 1:1 iOS LearningHub.swift SavedWords Walkman continuous playback loop
    LaunchedEffect(walkmanPlaying, walkmanSlow, visibleVocab.size) {
        if (!walkmanPlaying || visibleVocab.isEmpty()) {
            walkmanPlaying = false
            return@LaunchedEffect
        }
        walkmanIndex = walkmanIndex.coerceIn(0, visibleVocab.lastIndex)
        while (walkmanPlaying && visibleVocab.isNotEmpty()) {
            val idx = walkmanIndex % visibleVocab.size
            walkmanIndex = idx
            val current = visibleVocab[idx]
            tts.speak(current.lemma, prefs.speechRate.toFloat(), walkmanSlow)
            delay(if (walkmanSlow) 2900L else 2300L)
            if (!walkmanPlaying) break
            walkmanIndex = (idx + 1) % visibleVocab.size
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            walkmanPlaying = false
            tts.stop()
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
                        Text(if (ru) "Повтор" else "复习", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (ru) {
                                "${stats.rankTitleZh} · ${prefs.ebbinghausIntensity.titleRu}"
                            } else {
                                "${stats.rankTitleZh} · ${prefs.ebbinghausIntensity.titleZh}"
                            },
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
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = if (ru) "Транссибирский рейтинг" else "西伯利亚自习风云榜"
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
                                text = if (ru) "Кривая памяти Эббингауза" else "艾宾浩斯 7 节点记忆驾驶舱",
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
                                    text = if (ru) "прогноз удержания" else "预计记忆保持率",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            Text(
                                text = if (ru) {
                                    "Интервалы: ${prefs.ebbinghausIntensity.intervalsDays.joinToString("→")} дн."
                                } else {
                                    "间隔节点：${prefs.ebbinghausIntensity.intervalsDays.joinToString("→")} 天"
                                },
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
                                    text = if (ru) "цель" else "今日",
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    EbbinghausRetentionCurve(intensity = prefs.ebbinghausIntensity, ru = ru)
                }
            }

            // 2. 2x2 Crisp White Metric Tiles
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(if (ru) "На сегодня" else "今日待复习", "${stats.dueTodayCount}", cardBorder, Modifier.weight(1f))
                MetricTile(if (ru) "Серия" else "连续打卡", "${stats.streakDays} ${if (ru) "дн." else "天"}", cardBorder, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(if (ru) "Изучаю" else "学习中", "${stats.learningCount}", cardBorder, Modifier.weight(1f))
                MetricTile(if (ru) "Выучено" else "已掌握", "${stats.masteredCount}", cardBorder, Modifier.weight(1f))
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
                        Text(
                            text = if (ru) "⚡ 60-сек блиц-повтор" else "⚡ 60 秒艾宾浩斯闪记",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (sprintActive) {
                            Text(
                                if (ru) "${sprintSeconds}с · $sprintReviewed сл." else "${sprintSeconds}s · 已刷 $sprintReviewed 词",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (!sprintActive) {
                        Button(
                            onClick = {
                                if (prefs.savedVocab.isNotEmpty()) {
                                    haptic.pangyiConfirm(prefs.hapticsEnabled)
                                    walkmanPlaying = false
                                    sprintActive = true
                                }
                            },
                            enabled = prefs.savedVocab.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null)
                            Text(
                                if (prefs.savedVocab.isNotEmpty()) {
                                    if (ru) " Начать 60-сек блиц" else " 开始 60 秒闪记"
                                } else {
                                    if (ru) " Сначала добавьте слова" else " 先收藏生词后开启"
                                }
                            )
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
                            ) { Text(if (ru) "Забыл" else "忘记了") }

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
                            ) { Text(if (ru) "Помню" else "记住了") }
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
                    Text(
                        text = if (ru) "Тепловая карта (84 дня)" else "12 周（84 天）俄语学习热力图",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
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

            // 5. Saved Vocab Header + Walkman Audio Player (1:1 iOS LearningHub.swift SavedWords)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (ru) "Избранное (${visibleVocab.size})" else "生词本（${visibleVocab.size} 词）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (prefs.savedVocab.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = {
                                val count = ExportUtils.sliceForTier(visibleVocab, prefs.isProActive).size
                                ExportUtils.sharePlainText(
                                    context,
                                    if (ru) "Экспорт Pangyi для Anki ($count сл., .tsv)" else "旁译 Anki 生词导出 ($count 词 .tsv)",
                                    ExportUtils.buildAnkiTsv(visibleVocab, isPro = prefs.isProActive)
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Text(" Anki", fontSize = 12.sp)
                        }
                        FilledTonalButton(
                            onClick = {
                                val count = ExportUtils.sliceForTier(visibleVocab, prefs.isProActive).size
                                ExportUtils.sharePlainText(
                                    context,
                                    if (ru) "Экспорт таблицы Pangyi ($count сл., .csv)" else "旁译表格导出 ($count 词 .csv)",
                                    ExportUtils.buildVocabCsv(visibleVocab, isPro = prefs.isProActive)
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("CSV", fontSize = 12.sp)
                        }
                        FilledTonalButton(
                            onClick = {
                                ExportUtils.sharePlainText(
                                    context,
                                    if (ru) "Словарь Pangyi в Markdown" else "旁译 Markdown 生词本",
                                    ExportUtils.buildVocabMarkdown(visibleVocab, isPro = prefs.isProActive)
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("MD", fontSize = 12.sp)
                        }
                    }
                }
            }

            if (!prefs.isProActive && visibleVocab.size > ExportUtils.FREE_EXPORT_LIMIT) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            onOpenProMembership()
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (ru) {
                                "Бесплатный экспорт: до ${ExportUtils.FREE_EXPORT_LIMIT} слов · Pro — без лимита (${visibleVocab.size})"
                            } else {
                                "免费版支持导出前 ${ExportUtils.FREE_EXPORT_LIMIT} 词 · 升级 Pro 解锁全部 ${visibleVocab.size} 词导出"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (ru) "Pro ›" else "升级 ›",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (visibleVocab.isNotEmpty()) {
                // 1:1 iOS SavedWords Walkman Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (walkmanPlaying) 1.5.dp else 1.dp,
                        if (walkmanPlaying) MaterialTheme.colorScheme.primary else cardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clickable {
                                    haptic.pangyiConfirm(prefs.hapticsEnabled)
                                    if (walkmanPlaying) {
                                        walkmanPlaying = false
                                        tts.stop()
                                    } else {
                                        sprintActive = false
                                        walkmanPlaying = true
                                    }
                                },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (walkmanPlaying) Icons.Rounded.PauseCircle else Icons.Rounded.Headphones,
                                    contentDescription = if (walkmanPlaying) {
                                        if (ru) "Пауза аудиоплеера" else "暂停随身听"
                                    } else {
                                        if (ru) "Запустить аудиоплеер" else "开启随身听磨耳朵"
                                    },
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (walkmanPlaying) {
                                    if (ru) "Плеер активен (${walkmanIndex + 1}/${visibleVocab.size})"
                                    else "正在磨耳朵循环播放（${walkmanIndex + 1}/${visibleVocab.size}）"
                                } else {
                                    if (ru) "Аудиоплеер избранного"
                                    else "🎧 生词本随身听 · 闭眼磨耳朵"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (walkmanPlaying && walkmanIndex < visibleVocab.size) {
                                    "${visibleVocab[walkmanIndex].stress} · ${visibleVocab[walkmanIndex].gloss}"
                                } else {
                                    if (ru) "Автоповтор всех слов в списке"
                                    else "自动顺序轮播当前列表全部俄语词句"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            modifier = Modifier.clickable {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                walkmanSlow = !walkmanSlow
                            },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (walkmanSlow) "0.7×" else "1.0×",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Filter Chips + Search Bar (matching iOS SavedWords)
            if (prefs.savedVocab.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SavedVocabFilter.entries.forEach { f ->
                        FilterChip(
                            selected = vocabFilter == f,
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                vocabFilter = f
                                walkmanIndex = 0
                            },
                            label = { Text(if (ru) f.labelRu else f.labelZh) }
                        )
                    }
                }

                OutlinedTextField(
                    value = vocabQuery,
                    onValueChange = { vocabQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text(if (ru) "Поиск в избранном..." else "筛选已收藏的俄语词条或释义...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (vocabQuery.isNotEmpty()) {
                            IconButton(onClick = { vocabQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = null)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }

            if (visibleVocab.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Text(
                        text = if (prefs.savedVocab.isEmpty()) {
                            if (ru) "Избранное пусто. Добавляйте слова из словаря или главной страницы."
                            else "还没有收藏生词。在首页今日一词、离线词典或背词书点击收藏，即可自动排入艾宾浩斯记忆计划。"
                        } else {
                            if (ru) "По текущему фильтру записей не найдено."
                            else "当前筛选条件下暂无词条，可切换「全部」或清空关键词查看。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                visibleVocab.take(40).forEachIndexed { idx, item ->
                    val isActiveAudio = walkmanPlaying && walkmanIndex == idx
                    val masteryDots = item.stage.coerceIn(0, 4)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                selectedDetailItem = item
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isActiveAudio) 1.5.dp else 1.dp,
                            if (isActiveAudio) MaterialTheme.colorScheme.primary else cardBorder
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StressedRussianText(
                                    text = item.stress,
                                    prefs = prefs,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (isActiveAudio) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                // 4-dot mastery progress (1:1 iOS SavedWords)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(4) { dot ->
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (dot < masteryDots) PangyiPosAdj
                                                    else MaterialTheme.colorScheme.outlineVariant
                                                )
                                        )
                                    }
                                    Spacer(Modifier.size(6.dp))
                                    Text(
                                        text = "0.7×",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .clickable {
                                                haptic.pangyiTap(prefs.hapticsEnabled)
                                                tts.speak(item.lemma, prefs.speechRate.toFloat(), true)
                                            }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            haptic.pangyiTap(prefs.hapticsEnabled)
                                            tts.speak(item.lemma, prefs.speechRate.toFloat(), false)
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VolumeUp,
                                            contentDescription = if (ru) "Озвучить" else "朗读",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = item.gloss,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    // Tap any saved word card -> open iOS-style ProDictionaryDetailSheet
    selectedDetailItem?.let { item ->
        val lexeme = remember(item) {
            Lexeme(
                id = item.id,
                lemma = item.lemma,
                stress = item.stress,
                gloss = item.gloss,
                source = "生词本 · Stage ${item.stage}"
            )
        }
        val stillSaved = prefs.savedVocab.any { it.id == item.id || it.lemma == item.lemma }
        ProDictionaryDetailSheet(
            lexeme = lexeme,
            prefs = prefs,
            isSaved = stillSaved,
            tts = tts,
            onToggleSave = {
                scope.launch {
                    prefsRepo.toggleSaveVocab(lexeme, today)
                }
            },
            onDismiss = { selectedDetailItem = null }
        )
    }
}

@Composable
private fun EbbinghausRetentionCurve(intensity: EbbinghausIntensity, ru: Boolean = false) {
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
            Text(
                if (ru) "Линия: режим «${intensity.titleRu}»" else "实线：旁译${intensity.titleZh}复习",
                style = MaterialTheme.typography.labelSmall,
                color = primaryColor
            )
            Text(
                if (ru) "Серая: забывание без повтора" else "灰线：无复习自然遗忘",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor
            )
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
