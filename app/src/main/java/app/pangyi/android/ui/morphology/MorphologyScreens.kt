package app.pangyi.android.ui.morphology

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.MorphologyDataset
import app.pangyi.android.core.MorphologyOptionShuffler
import app.pangyi.android.core.MorphologyQuizRoundStore
import app.pangyi.android.core.MorphologyParadigm
import app.pangyi.android.core.RussianStressAnnotator
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorphologyScreen(
    dataset: MorphologyDataset,
    annotator: RussianStressAnnotator,
    prefs: AppPreferences,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var tab by remember { mutableIntStateOf(0) } // 0=变格变位全表, 1=全文标重音, 2=30题专项练
    var selectedParadigm by remember { mutableStateOf<MorphologyParadigm?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var kindFilter by remember { mutableStateOf("全部") }
    var showStress by remember { mutableStateOf(true) }
    val context = LocalContext.current

    val kinds = remember(dataset.paradigms) {
        listOf("全部") + dataset.paradigms.map { it.kind }.distinct()
    }
    val filteredParadigms = remember(dataset.paradigms, searchQuery, kindFilter) {
        val q = searchQuery.trim().lowercase()
        dataset.paradigms.filter { p ->
            val matchKind = kindFilter == "全部" || p.kind == kindFilter
            val matchQuery = q.isEmpty() ||
                p.lemma.lowercase().contains(q) ||
                p.meaningZh.lowercase().contains(q) ||
                (p.stressPatternZh?.lowercase()?.contains(q) == true)
            matchKind && matchQuery
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("变格变位全表 & 全文重音标注", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        if (selectedParadigm != null) selectedParadigm = null else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (selectedParadigm == null) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { haptic.pangyiTap(prefs.hapticsEnabled); tab = 0 },
                        label = { Text("变格全表 (${dataset.paradigms.size})") }
                    )
                    FilterChip(
                        selected = tab == 1,
                        onClick = { haptic.pangyiTap(prefs.hapticsEnabled); tab = 1 },
                        label = { Text("全文标重音") }
                    )
                    FilterChip(
                        selected = tab == 2,
                        onClick = { haptic.pangyiTap(prefs.hapticsEnabled); tab = 2 },
                        label = { Text("变格测验 (${dataset.questions.size})") }
                    )
                }
            }

            when {
                selectedParadigm != null -> {
                    val p = selectedParadigm!!
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StressedRussianText(
                                            text = if (showStress) p.stressedLemma.ifBlank { p.lemma } else RussianTextProcessor.stripStress(p.lemma),
                                            prefs = prefs,
                                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        FilterChip(
                                            selected = showStress,
                                            onClick = {
                                                haptic.pangyiTap(prefs.hapticsEnabled)
                                                showStress = !showStress
                                            },
                                            label = { Text(if (showStress) "红标重音" else "无重音") }
                                        )
                                    }
                                    Text("${p.meaningZh} · ${p.animacyZh ?: p.aspectZh ?: p.kind}", style = MaterialTheme.typography.bodyLarge)
                                    p.stressPatternZh?.let {
                                        Text("重音规律：$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text("点按下方任意单数/复数变格形式即可跟读发音", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(onClick = {
                                            haptic.pangyiConfirm(prefs.hapticsEnabled)
                                            ExportUtils.copyText(context, p.lemma, ExportUtils.buildParadigmMarkdown(p))
                                        }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                            Text(" 复制 Markdown")
                                        }
                                        FilledTonalButton(onClick = {
                                            haptic.pangyiTap(prefs.hapticsEnabled)
                                            ExportUtils.sharePlainText(context, "${p.lemma} 变格变位全表", ExportUtils.buildParadigmMarkdown(p))
                                        }) {
                                            Icon(Icons.Rounded.Share, contentDescription = null)
                                            Text(" 导出分享")
                                        }
                                    }
                                }
                            }
                        }

                        items(p.groups) { group ->
                            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(group.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    HorizontalDivider()
                                    group.rows.forEach { row ->
                                        val primaryDisplay = if (showStress) row.primaryForm else RussianTextProcessor.stripStress(row.primaryForm)
                                        val secondaryDisplay = row.secondaryForm?.let {
                                            if (showStress) it else RussianTextProcessor.stripStress(it)
                                        } ?: "—"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(row.labelZh, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.1f))
                                            StressedRussianText(
                                                text = primaryDisplay,
                                                prefs = prefs,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                                        tts.speak(row.primaryForm, prefs.speechRate.toFloat(), false)
                                                    }
                                            )
                                            StressedRussianText(
                                                text = secondaryDisplay,
                                                prefs = prefs,
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable(enabled = !row.secondaryForm.isNullOrBlank()) {
                                                        row.secondaryForm?.let { form ->
                                                            haptic.pangyiTap(prefs.hapticsEnabled)
                                                            tts.speak(form, prefs.speechRate.toFloat(), false)
                                                        }
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }

                tab == 0 -> {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "清空")
                                }
                            }
                        },
                        placeholder = { Text("检索原型、释义或重音规律…") },
                        shape = RoundedCornerShape(14.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        kinds.forEach { k ->
                            FilterChip(
                                selected = kindFilter == k,
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    kindFilter = k
                                },
                                label = { Text(k) }
                            )
                        }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(filteredParadigms, key = { it.id }) { p ->
                            ElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        selectedParadigm = p
                                    },
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    StressedRussianText(
                                        text = p.stressedLemma.ifBlank { p.lemma },
                                        prefs = prefs,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text("${p.meaningZh} · ${p.kind}", style = MaterialTheme.typography.bodyMedium)
                                    p.stressPatternZh?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }

                tab == 1 -> {
                    StressAnnotatorPane(annotator, prefs, tts)
                }

                else -> {
                    MorphologyQuizPane(dataset, prefs, tts)
                }
            }
        }
    }
}

@Composable
private fun StressAnnotatorPane(
    annotator: RussianStressAnnotator,
    prefs: AppPreferences,
    tts: RussianTtsManager
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val samples = remember {
        listOf(
            "日常问候" to "Здравствуйте! Я учу русский язык в университете каждый день.",
            "托尔斯泰名句" to "Все счастливые семьи похожи друг на друга, каждая несчастливая семья несчастлива по-своему.",
            "出行对话" to "Скажите, пожалуйста, как пройти к Красной площади от станции метро?"
        )
    }
    var input by remember { mutableStateOf(samples.first().second) }
    var annotated by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(0) }
    var totalTokens by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            samples.forEach { (label, text) ->
                AssistChip(
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        input = text
                    },
                    label = { Text(label) }
                )
            }
        }
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            label = { Text("粘贴任意无重音俄语段落") },
            trailingIcon = {
                if (input.isNotEmpty()) {
                    IconButton(onClick = { input = ""; annotated = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "清空")
                    }
                }
            }
        )
        Button(
            onClick = {
                haptic.pangyiConfirm(prefs.hapticsEnabled)
                scope.launch {
                    val (res, c) = annotator.annotateParagraph(input)
                    annotated = res
                    count = c
                    totalTokens = Regex("[А-Яа-яЁё]+").findAll(input).count().coerceAtLeast(1)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("离线一键标红重音（21 万词库引擎）")
        }

        if (annotated.isNotBlank()) {
            val coverage = ((count.toFloat() / totalTokens.coerceAtLeast(1).toFloat()) * 100f).toInt().coerceIn(0, 100)
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "已标注 $count / $totalTokens 个俄语词（覆盖率 $coverage%）",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    StressedRussianText(text = annotated, prefs = prefs, style = MaterialTheme.typography.titleMedium)
                    RussianSpeakControls(
                        onSpeakNormal = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(annotated, prefs.speechRate.toFloat(), false)
                        },
                        onSpeakSlow = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(annotated, prefs.speechRate.toFloat(), true)
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                ExportUtils.copyText(context, "带重音俄语", annotated)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            Text(" 复制全文")
                        }
                        OutlinedButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                ExportUtils.sharePlainText(context, "旁译俄语重音标注", annotated)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                            Text(" 分享")
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MorphologyQuizPane(
    dataset: MorphologyDataset,
    prefs: AppPreferences,
    tts: RussianTtsManager
) {
    if (dataset.questions.isEmpty()) return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val roundStore = remember(dataset.questions) {
        MorphologyQuizRoundStore.fromContext(context, dataset.questions)
    }
    var roundSnapshot by remember(roundStore) { mutableStateOf(roundStore.snapshot) }
    var pickedOptionId by rememberSaveable(roundSnapshot.currentIndex, roundSnapshot.roundSeed, roundSnapshot.isWrongOnly) {
        mutableStateOf<String?>(null)
    }
    val activeQuestions = remember(roundStore, roundSnapshot) { roundStore.activeQuestions }
    if (activeQuestions.isEmpty()) return
    val safeIdx = roundSnapshot.currentIndex.coerceIn(0, activeQuestions.lastIndex)
    val q = activeQuestions[safeIdx]
    val displayOptions = remember(q.id, roundSnapshot.roundSeed) {
        MorphologyOptionShuffler.shuffleOptions(q, roundSnapshot.roundSeed)
    }
    val correctId = MorphologyOptionShuffler.correctOptionId(q)
    val progress = (safeIdx + 1).toFloat() / activeQuestions.size.toFloat()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (roundSnapshot.isWrongOnly) {
                    "错题专练 · 第 ${safeIdx + 1} / ${activeQuestions.size} 题"
                } else {
                    "第 ${safeIdx + 1} / ${activeQuestions.size} 题"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "答对 ${roundSnapshot.correctTotal} / ${roundSnapshot.answeredTotal} · 连胜 ${roundSnapshot.streak}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        if (roundSnapshot.wrongQuestionIds.isNotEmpty() || roundSnapshot.isWrongOnly) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!roundSnapshot.isWrongOnly && roundSnapshot.wrongQuestionIds.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            pickedOptionId = null
                            roundStore.startWrongOnlyRound()?.let { roundSnapshot = it }
                        }
                    ) {
                        Text("只练错题 (${roundSnapshot.wrongQuestionIds.size})")
                    }
                } else if (roundSnapshot.isWrongOnly) {
                    OutlinedButton(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            pickedOptionId = null
                            roundSnapshot = roundStore.startNormalRound()
                        }
                    ) {
                        Text("返回全量轮")
                    }
                }
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
        )
        ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (q.context.isNotBlank()) {
                    StressedRussianText(
                        text = q.context,
                        prefs = prefs,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    RussianSpeakControls(
                        onSpeakNormal = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(q.context, prefs.speechRate.toFloat(), false)
                        },
                        onSpeakSlow = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(q.context, prefs.speechRate.toFloat(), true)
                        }
                    )
                }
                Text(q.promptZh, style = MaterialTheme.typography.bodyLarge)
            }
        }
        displayOptions.forEach { opt ->
            val bg = when {
                pickedOptionId == null -> MaterialTheme.colorScheme.surfaceVariant
                opt.id == correctId -> MaterialTheme.colorScheme.primaryContainer
                opt.id == pickedOptionId -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
            Card(
                modifier = Modifier.fillMaxWidth().clickable(enabled = pickedOptionId == null) {
                    pickedOptionId = opt.id
                    val ok = roundStore.submitOption(opt.id)
                    roundSnapshot = roundStore.snapshot
                    if (ok) {
                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                    } else {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                    }
                    tts.speak(opt.text, prefs.speechRate.toFloat(), false)
                },
                colors = CardDefaults.cardColors(containerColor = bg)
            ) {
                StressedRussianText(text = opt.text, prefs = prefs, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (pickedOptionId != null) {
            val isCorrect = MorphologyOptionShuffler.isCorrectSelection(q, pickedOptionId!!)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!isCorrect) {
                        Text(
                            "正确答案：${MorphologyOptionShuffler.correctOptionText(q)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(q.whyZh, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        pickedOptionId = null
                        roundSnapshot = roundStore.advanceNext()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("下一题")
                }
                OutlinedButton(
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        pickedOptionId = null
                        roundSnapshot = if (roundSnapshot.isWrongOnly) {
                            roundStore.startWrongOnlyRound() ?: roundStore.startNormalRound()
                        } else {
                            roundStore.startNormalRound()
                        }
                    }
                ) {
                    Text("新一轮洗牌")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
