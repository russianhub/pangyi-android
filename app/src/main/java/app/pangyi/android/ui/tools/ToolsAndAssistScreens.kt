package app.pangyi.android.ui.tools

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AssistDataset
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.LexiconExtensionsDataset
import app.pangyi.android.core.ResourcesDataset
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsAndAssistScreen(
    lexiconExt: LexiconExtensionsDataset,
    assist: AssistDataset,
    resources: ResourcesDataset,
    prefs: AppPreferences,
    tts: RussianTtsManager,
    initialTab: Int = 0,
    onOpenTradeWorkbench: () -> Unit = {},
    onOpenMuseumGuide: () -> Unit = {},
    onBack: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var tab by remember { mutableIntStateOf(initialTab) }
    val tabs = listOf("书写临摹", "花体签名", "词根/同形词", "智能辅学/斯拉夫", "影视与读物")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("俄语工具箱 & 智能辅学", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { i, title ->
                    FilterChip(
                        selected = tab == i,
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tab = i
                        },
                        label = { Text(title) }
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenTradeWorkbench()
                    },
                    label = { Text("经贸工作台") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenMuseumGuide()
                    },
                    label = { Text("博物馆导览") }
                )
            }

            when (tab) {
                0 -> HandwritingTracingPane(prefs, tts)
                1 -> RussianSignaturePane(prefs, tts)
                2 -> RootsAndHomographsPane(lexiconExt, prefs, tts)
                3 -> AssistAndSlavicPane(assist, prefs, tts)
                else -> ResourcesLibraryPane(resources, prefs, tts)
            }
        }
    }
}

@Composable
private fun HandwritingTracingPane(prefs: AppPreferences, tts: RussianTtsManager) {
    val haptic = LocalHapticFeedback.current
    val presets = listOf(
        "шиншилла" to "魔鬼手写词：龙猫",
        "лишишь" to "魔鬼手写词：剥夺",
        "дышишь" to "魔鬼手写词：呼吸",
        "привет" to "高频问候：你好",
        "Россия" to "专有名词：俄罗斯",
        "спасибо" to "高频礼貌：谢谢"
    )
    var target by remember { mutableStateOf(presets.first().first) }
    var brushWidth by remember { mutableFloatStateOf(10f) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val strokeColor = MaterialTheme.colorScheme.primary
    val guideColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = target,
            onValueChange = { target = it; strokes.clear() },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("自定义临摹俄语词（或点选下方魔鬼手写词）") }
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (word, _) ->
                AssistChip(
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        target = word
                        strokes.clear()
                    },
                    label = { Text(word) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(6f to "细笔", 10f to "标准", 15f to "粗笔").forEach { (w, label) ->
                FilterChip(
                    selected = brushWidth == w,
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        brushWidth = w
                    },
                    label = { Text(label) }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            // Russian cursive propisi (四线三格) guide lines + ghost italic template
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                val ys = listOf(size.height * 0.25f, size.height * 0.44f, size.height * 0.64f, size.height * 0.82f)
                ys.forEachIndexed { idx, y ->
                    drawLine(
                        color = guideColor,
                        start = Offset(16f, y),
                        end = Offset(size.width - 16f, y),
                        strokeWidth = if (idx == 2) 2.5f else 1.5f,
                        pathEffect = if (idx == 2) null else dash
                    )
                }
            }
            Text(
                text = target,
                fontSize = 52.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
            )
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset -> currentStroke = listOf(offset) },
                            onDrag = { change, _ ->
                                change.consume()
                                currentStroke = currentStroke + change.position
                            },
                            onDragEnd = {
                                if (currentStroke.isNotEmpty()) strokes.add(currentStroke)
                                currentStroke = emptyList()
                            }
                        )
                    }
            ) {
                val all = strokes + listOf(currentStroke)
                all.forEach { pts ->
                    if (pts.size >= 2) {
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            pts.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        drawPath(
                            path = path,
                            color = strokeColor,
                            style = Stroke(width = brushWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    haptic.pangyiTap(prefs.hapticsEnabled)
                    if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                },
                modifier = Modifier.weight(1f)
            ) { Text("撤销一笔") }
            OutlinedButton(
                onClick = {
                    haptic.pangyiTap(prefs.hapticsEnabled)
                    strokes.clear()
                },
                modifier = Modifier.weight(1f)
            ) { Text("清空画板") }
        }

        RussianSpeakControls(
            onSpeakNormal = {
                haptic.pangyiTap(prefs.hapticsEnabled)
                tts.speak(target, prefs.speechRate.toFloat(), false)
            },
            onSpeakSlow = {
                haptic.pangyiTap(prefs.hapticsEnabled)
                tts.speak(target, prefs.speechRate.toFloat(), true)
            }
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun RussianSignaturePane(prefs: AppPreferences, tts: RussianTtsManager) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var nameInput by remember { mutableStateOf("Li Ming") }
    val ruName = remember(nameInput) { ExportUtils.transliterateToRussian(nameInput) }
    val introRu = "Приве́т! Меня́ зову́т $ruName. О́чень прия́тно познако́миться!"

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("输入拼音或俄语姓名") },
            singleLine = true
        )

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("专属俄语花体签名名片", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = ruName,
                    fontSize = 40.sp,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Bold
                )
                StressedRussianText(text = introRu, prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                RussianSpeakControls(
                    onSpeakNormal = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        tts.speak(introRu, prefs.speechRate.toFloat(), false)
                    },
                    onSpeakSlow = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        tts.speak(introRu, prefs.speechRate.toFloat(), true)
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                        ExportUtils.copyText(context, "俄语签名", "$ruName\n$introRu")
                        Toast.makeText(context, "已复制俄语花体名片", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Text(" 复制")
                    }
                    FilledTonalButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        ExportUtils.sharePlainText(context, "我的俄语名片", "$ruName\n$introRu")
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Text(" 分享名片")
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun RootsAndHomographsPane(
    dataset: LexiconExtensionsDataset,
    prefs: AppPreferences,
    tts: RussianTtsManager
) {
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val filteredHomographs = remember(dataset.homographs, q) {
        if (q.isEmpty()) dataset.homographs
        else dataset.homographs.filter { h ->
            h.baseWord.lowercase().contains(q) || h.senses.any { it.meaningZh.lowercase().contains(q) }
        }
    }
    val filteredRoots = remember(dataset.rootFamilies, q) {
        if (q.isEmpty()) dataset.rootFamilies
        else dataset.rootFamilies.filter { rf ->
            rf.root.lowercase().contains(q) ||
                rf.meaningZh.lowercase().contains(q) ||
                rf.members.any { it.word.lowercase().contains(q) || it.zh.lowercase().contains(q) }
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                placeholder = { Text("检索同形词或词根（如：замок、вод、пис…）") },
                shape = RoundedCornerShape(14.dp)
            )
        }
        item { Text("重音同形异义词辨析（${filteredHomographs.size} 组）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(filteredHomographs, key = { it.id }) { h ->
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("同形词：${h.baseWord}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    h.senses.forEach { s ->
                        StressedRussianText(text = "${s.stressed} — ${s.meaningZh}", prefs = prefs, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        if (s.exampleRu.isNotBlank()) {
                            StressedRussianText(text = s.exampleRu, prefs = prefs, style = MaterialTheme.typography.bodyMedium)
                            Text(s.exampleZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RussianSpeakControls(
                            onSpeakNormal = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(s.stressed, prefs.speechRate.toFloat(), false)
                            },
                            onSpeakSlow = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(s.stressed, prefs.speechRate.toFloat(), true)
                            }
                        )
                    }
                }
            }
        }

        item { Text("高频词根词族（${filteredRoots.size} 组 · 点按成员可跟读）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(filteredRoots, key = { it.id }) { rf ->
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("词根 ${rf.root} · ${rf.meaningZh}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    rf.members.forEach { m ->
                        StressedRussianText(
                            text = "• ${m.stressed.ifBlank { m.word }} (${m.pos}) — ${m.zh}",
                            prefs = prefs,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    tts.speak(m.word, prefs.speechRate.toFloat(), false)
                                }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AssistAndSlavicPane(
    assist: AssistDataset,
    prefs: AppPreferences,
    tts: RussianTtsManager
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val filteredQa = remember(assist.tutorQA, q) {
        if (q.isEmpty()) assist.tutorQA
        else assist.tutorQA.filter {
            it.questionZh.lowercase().contains(q) || it.answerZh.lowercase().contains(q) || it.exampleRu.lowercase().contains(q)
        }
    }
    val filteredSlavic = remember(assist.slavicPhrases, q) {
        if (q.isEmpty()) assist.slavicPhrases
        else assist.slavicPhrases.filter {
            it.zh.lowercase().contains(q) || it.ru.lowercase().contains(q) || it.category.lowercase().contains(q)
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                placeholder = { Text("检索导师答疑或斯拉夫五国语对照…") },
                shape = RoundedCornerShape(14.dp)
            )
        }
        item { Text("俄语导师高频问答（${filteredQa.size} 条）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(filteredQa, key = { it.id }) { qa ->
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(qa.questionZh, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(qa.answerZh, style = MaterialTheme.typography.bodyMedium)
                    if (qa.exampleRu.isNotBlank()) {
                        StressedRussianText(text = qa.exampleRu, prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                        Text(qa.exampleZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        RussianSpeakControls(
                            onSpeakNormal = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(qa.exampleRu, prefs.speechRate.toFloat(), false)
                            },
                            onSpeakSlow = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(qa.exampleRu, prefs.speechRate.toFloat(), true)
                            }
                        )
                    }
                }
            }
        }

        item { Text("斯拉夫五国语对照（${filteredSlavic.size} 组）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(filteredSlavic, key = { it.id }) { p ->
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${p.category} · ${p.zh}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StressedRussianText(text = "🇷🇺 俄语：${p.ru}", prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                    Text("🇵🇱 波兰：${p.pl}  |  🇨🇿 捷克：${p.cs}", style = MaterialTheme.typography.bodySmall)
                    Text("🇷🇸 塞尔维亚：${p.sr}  |  🇧🇬 保加利亚：${p.bg}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RussianSpeakControls(
                            onSpeakNormal = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(p.ru, prefs.speechRate.toFloat(), false)
                            },
                            onSpeakSlow = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(p.ru, prefs.speechRate.toFloat(), true)
                            }
                        )
                        AssistChip(
                            onClick = {
                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                ExportUtils.copyText(context, "俄语句子", p.ru)
                                Toast.makeText(context, "已复制俄语表达", Toast.LENGTH_SHORT).show()
                            },
                            label = { Text("复制俄语") }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ResourcesLibraryPane(
    resources: ResourcesDataset,
    prefs: AppPreferences,
    tts: RussianTtsManager
) {
    val haptic = LocalHapticFeedback.current
    var showStress by remember { mutableStateOf(true) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("高频影视对白词（${resources.filmWords.size} 词）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                FilterChip(
                    selected = showStress,
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        showStress = !showStress
                    },
                    label = { Text(if (showStress) "红标重音" else "原汁无重音") }
                )
            }
        }
        items(resources.filmWords, key = { it.id }) { fw ->
            val wordText = if (showStress) "${fw.wordRu} — ${fw.meaningZh}" else RussianTextProcessor.stripStress("${fw.wordRu} — ${fw.meaningZh}")
            val lineText = if (showStress) fw.sampleLineRu else RussianTextProcessor.stripStress(fw.sampleLineRu)
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StressedRussianText(text = wordText, prefs = prefs, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    StressedRussianText(text = lineText, prefs = prefs, style = MaterialTheme.typography.bodyMedium)
                    Text(fw.sampleLineZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    RussianSpeakControls(
                        onSpeakNormal = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(fw.sampleLineRu.ifBlank { fw.wordRu }, prefs.speechRate.toFloat(), false)
                        },
                        onSpeakSlow = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(fw.sampleLineRu.ifBlank { fw.wordRu }, prefs.speechRate.toFloat(), true)
                        }
                    )
                }
            }
        }

        item { Text("双语拓展读物（${resources.libraryTexts.size} 篇）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(resources.libraryTexts, key = { it.id }) { lt ->
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${lt.level} · ${lt.titleZh}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    lt.paragraphs.forEach { para ->
                        val paraRu = if (showStress) para.ru else RussianTextProcessor.stripStress(para.ru)
                        StressedRussianText(text = paraRu, prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                        Text(para.zh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        RussianSpeakControls(
                            onSpeakNormal = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(para.ru, prefs.speechRate.toFloat(), false)
                            },
                            onSpeakSlow = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(para.ru, prefs.speechRate.toFloat(), true)
                            }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
