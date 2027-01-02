package app.pangyi.android.ui.exams

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.ExamQuestion
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsScreen(
    questions: List<ExamQuestion>,
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val examTypes = remember(questions) { listOf("全部") + questions.map { it.examType }.distinct() }
    var selectedType by remember { mutableStateOf("全部") }
    var wrongOnlyMode by remember { mutableStateOf(false) }
    var shuffleSeed by remember { mutableIntStateOf(0) }
    var showStress by remember { mutableStateOf(true) }
    var timedMode by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    var sessionAnswered by remember { mutableIntStateOf(0) }
    var sessionCorrect by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }

    val wrongIds = remember(prefs.examWrongIds) { prefs.examWrongIds.toSet() }

    val activePool = remember(questions, selectedType, wrongOnlyMode, wrongIds, shuffleSeed) {
        val base = if (selectedType == "全部") questions else questions.filter { it.examType == selectedType }
        val filtered = if (wrongOnlyMode) base.filter { it.id in wrongIds } else base
        if (shuffleSeed == 0) filtered else filtered.shuffled(kotlin.random.Random(shuffleSeed))
    }

    var idx by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(timedMode) {
        if (timedMode) {
            while (timedMode) {
                delay(1000L)
                elapsedSec++
            }
        }
    }

    val formattedTime = remember(elapsedSec) {
        val m = elapsedSec / 60
        val s = elapsedSec % 60
        "%02d:%02d".format(m, s)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = {
                    val ru = prefs.usesRussianUi
                    Text(
                        if (ru) "Экзамены ЕГЭ / ТРКИ (${questions.size})" else "高考 / 专四俄语专区（${questions.size} 题）",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    val ru = prefs.usesRussianUi
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (ru) "Назад" else "返回")
                    }
                },
                actions = {
                    val ru = prefs.usesRussianUi
                    IconButton(onClick = {
                        val subset = activePool.take(25)
                        if (subset.isNotEmpty()) {
                            haptic.pangyiConfirm(prefs.hapticsEnabled)
                            runCatching {
                                ExportUtils.exportExamPaperToA4Pdf(
                                    context,
                                    if (ru) "Pangyi · $selectedType (${subset.size})" else "旁译俄语 · $selectedType 精选试卷（${subset.size} 题）",
                                    subset
                                )
                            }.onSuccess { pdfFile ->
                                Toast.makeText(
                                    context,
                                    if (ru) "PDF создан: ${pdfFile.name}" else "已生成原生 A4 PDF：${pdfFile.name}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    if (ru) "Не удалось создать PDF" else "PDF 导出失败，请检查存储空间后重试",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = if (ru) "Экспорт A4 PDF" else "导出 A4 PDF")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                examTypes.forEach { t ->
                    FilterChip(
                        selected = selectedType == t && !wrongOnlyMode,
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            selectedType = t
                            wrongOnlyMode = false
                            idx = 0
                            picked = null
                        },
                        label = { Text(t) }
                    )
                }
                FilterChip(
                    selected = wrongOnlyMode,
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        wrongOnlyMode = !wrongOnlyMode
                        idx = 0
                        picked = null
                    },
                    label = { Text(if (ru) "Ошибки (${wrongIds.size})" else "错题本 (${wrongIds.size})") }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = timedMode,
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        timedMode = !timedMode
                        if (timedMode) elapsedSec = 0
                    },
                    leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                    label = { Text(if (timedMode) (if (ru) "Таймер $formattedTime" else "考场计时 $formattedTime") else (if (ru) "Таймер" else "考场计时")) }
                )
                FilterChip(
                    selected = shuffleSeed > 0,
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        shuffleSeed = if (shuffleSeed == 0) (System.currentTimeMillis() % 100000).toInt().coerceAtLeast(1) else 0
                        idx = 0
                        picked = null
                    },
                    leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null) },
                    label = { Text(if (shuffleSeed > 0) (if (ru) "Вперемешку: вкл" else "随机乱序：开") else (if (ru) "По порядку" else "顺序刷题")) }
                )
                FilterChip(
                    selected = !showStress,
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        showStress = !showStress
                    },
                    label = { Text(if (showStress) (if (ru) "С ударениями" else "红标重音") else (if (ru) "Без ударений" else "考场无重音")) }
                )
            }

            if (wrongIds.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        val md = buildString {
                            appendLine("# 旁译俄语 · 考试错题复盘（共 ${wrongIds.size} 题）\n")
                            questions.filter { it.id in wrongIds }.forEachIndexed { i, q ->
                                appendLine("## ${i + 1}. [${q.year} ${q.examType}] ${q.promptZh}")
                                appendLine("- 题干：${q.promptRu}")
                                appendLine("- 正解：${q.options.getOrElse(q.correctIndex) { "" }}")
                                appendLine("- 解析：${q.explanationZh}\n")
                            }
                        }
                        ExportUtils.sharePlainText(
                            context,
                            if (ru) "Разбор ошибок Pangyi" else "旁译俄语错题复盘",
                            md,
                            ru = ru
                        )
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Text(if (ru) " Экспорт ошибок" else " 导出错题本")
                    }

                    OutlinedButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        scope.launch { prefsRepo.clearExamWrong() }
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        Text(if (ru) " Очистить" else " 清空错题")
                    }
                }
            }

            if (activePool.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (wrongOnlyMode) {
                            if (ru) "Список ошибок пуст — отличная работа!" else "当前持久化错题本为空，太棒了！"
                        } else {
                            if (ru) "Нет доступных заданий" else "暂无题目"
                        },
                        modifier = Modifier.padding(18.dp)
                    )
                }
                return@Column
            }

            val safeIdx = ((idx % activePool.size) + activePool.size) % activePool.size
            val q = activePool[safeIdx]
            val accuracy = if (sessionAnswered == 0) 0 else ((sessionCorrect * 100f) / sessionAnswered).toInt()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (ru) "Вопрос ${safeIdx + 1} / ${activePool.size} · ${q.paperLabelZh}" else "第 ${safeIdx + 1} / ${activePool.size} 题 · ${q.paperLabelZh}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                if (sessionAnswered > 0) {
                    Text(
                        text = if (ru) "Точность $accuracy% · Серия $streak" else "正确率 $accuracy% · 连胜 $streak",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            LinearProgressIndicator(
                progress = { (safeIdx + 1f) / activePool.size },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
            )

            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${q.topicZh} · ${q.promptZh}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (q.promptRu.isNotBlank()) {
                        StressedRussianText(
                            text = if (showStress) q.promptRu else RussianTextProcessor.stripStress(q.promptRu),
                            prefs = prefs,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
            }

            q.options.forEachIndexed { oIdx, opt ->
                val bg = when {
                    picked == null -> MaterialTheme.colorScheme.surfaceVariant
                    oIdx == q.correctIndex -> MaterialTheme.colorScheme.primaryContainer
                    oIdx == picked -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                }
                val optText = if (showStress) opt else RussianTextProcessor.stripStress(opt)
                Card(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = picked == null) {
                        picked = oIdx
                        sessionAnswered++
                        val isCorrect = oIdx == q.correctIndex
                        if (isCorrect) {
                            sessionCorrect++
                            streak++
                            haptic.pangyiConfirm(prefs.hapticsEnabled)
                        } else {
                            streak = 0
                            haptic.pangyiTap(prefs.hapticsEnabled)
                        }
                        scope.launch {
                            if (!isCorrect) {
                                prefsRepo.recordExamWrong(q.id)
                            } else if (q.id in wrongIds) {
                                prefsRepo.removeExamWrong(q.id)
                            }
                            prefsRepo.recordStudyActivity(LocalDate.now().toEpochDay(), 1)
                        }
                    },
                    colors = CardDefaults.cardColors(containerColor = bg),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    StressedRussianText(
                        text = "${'A' + oIdx}. $optText",
                        prefs = prefs,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (picked != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Text(q.explanationZh, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        picked = null
                        idx = if (safeIdx > 0) safeIdx - 1 else activePool.lastIndex
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(if (ru) "Назад" else "上一题") }
                Button(
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        picked = null
                        idx = (safeIdx + 1) % activePool.size
                    },
                    modifier = Modifier.weight(1.4f)
                ) { Text(if (ru) "Далее" else "下一题") }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
