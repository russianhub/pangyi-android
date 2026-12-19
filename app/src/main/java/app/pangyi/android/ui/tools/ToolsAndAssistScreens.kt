package app.pangyi.android.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsAndAssistScreen(
    lexiconExt: LexiconExtensionsDataset,
    assist: AssistDataset,
    resources: ResourcesDataset,
    prefs: AppPreferences,
    tts: RussianTtsManager,
    initialTab: Int = 0,
    onBack: () -> Unit
) {
    var tab by remember { mutableIntStateOf(initialTab) }
    val tabs = listOf("书写临摹", "花体签名", "词根/同形词", "智能辅学/斯拉夫", "影视与读物")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("俄语工具箱 & 智能辅学", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                    FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(title) })
                }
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
    val presets = listOf(
        "шиншилла" to "魔鬼手写词：龙猫",
        "лишишь" to "魔鬼手写词：剥夺",
        "дышишь" to "魔鬼手写词：呼吸",
        "привет" to "高频问候：你好",
        "Россия" to "专有名词：俄罗斯"
    )
    var target by remember { mutableStateOf(presets.first().first) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val strokeColor = MaterialTheme.colorScheme.primary

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("选择手写体魔鬼词 / 临摹底纹：", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { (word, _) ->
                AssistChip(onClick = { target = word; strokes.clear() }, label = { Text(word) })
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
            // Italic cursive ghost template
            Text(
                text = target,
                fontSize = 54.sp,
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
                            onDrag = { change, _ -> currentStroke = currentStroke + change.position },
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
                            style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                modifier = Modifier.weight(1f)
            ) { Text("撤销一笔") }
            OutlinedButton(
                onClick = { strokes.clear() },
                modifier = Modifier.weight(1f)
            ) { Text("清空画板") }
        }

        RussianSpeakControls(
            onSpeakNormal = { tts.speak(target, prefs.speechRate.toFloat(), false) },
            onSpeakSlow = { tts.speak(target, prefs.speechRate.toFloat(), true) }
        )
    }
}

@Composable
private fun RussianSignaturePane(prefs: AppPreferences, tts: RussianTtsManager) {
    val context = LocalContext.current
    var nameInput by remember { mutableStateOf("Li Ming") }
    val ruName = remember(nameInput) { ExportUtils.transliterateToRussian(nameInput) }
    val introRu = "Приве́т! Меня́ зову́т $ruName. О́чень прия́тно познако́миться!"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    onSpeakNormal = { tts.speak(introRu, prefs.speechRate.toFloat(), false) },
                    onSpeakSlow = { tts.speak(introRu, prefs.speechRate.toFloat(), true) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { ExportUtils.copyText(context, "俄语签名", "$ruName\n$introRu") }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Text(" 复制")
                    }
                    FilledTonalButton(onClick = { ExportUtils.sharePlainText(context, "我的俄语名片", "$ruName\n$introRu") }) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Text(" 分享名片")
                    }
                }
            }
        }
    }
}

@Composable
private fun RootsAndHomographsPane(
    dataset: LexiconExtensionsDataset,
    prefs: AppPreferences,
    tts: RussianTtsManager
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("重音同形异义词辨析（${dataset.homographs.size} 组）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(dataset.homographs, key = { it.id }) { h ->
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
                            onSpeakNormal = { tts.speak(s.stressed, prefs.speechRate.toFloat(), false) },
                            onSpeakSlow = { tts.speak(s.stressed, prefs.speechRate.toFloat(), true) }
                        )
                    }
                }
            }
        }

        item { Text("高频词根词族（${dataset.rootFamilies.size} 组）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(dataset.rootFamilies, key = { it.id }) { rf ->
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("词根 ${rf.root} · ${rf.meaningZh}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    rf.members.forEach { m ->
                        StressedRussianText(
                            text = "• ${m.stressed.ifBlank { m.word }} (${m.pos}) — ${m.zh}",
                            prefs = prefs,
                            style = MaterialTheme.typography.bodyMedium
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
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("俄语导师高频问答（${assist.tutorQA.size} 条）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(assist.tutorQA, key = { it.id }) { qa ->
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(qa.questionZh, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(qa.answerZh, style = MaterialTheme.typography.bodyMedium)
                    if (qa.exampleRu.isNotBlank()) {
                        StressedRussianText(text = qa.exampleRu, prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                        Text(qa.exampleZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        RussianSpeakControls(
                            onSpeakNormal = { tts.speak(qa.exampleRu, prefs.speechRate.toFloat(), false) },
                            onSpeakSlow = { tts.speak(qa.exampleRu, prefs.speechRate.toFloat(), true) }
                        )
                    }
                }
            }
        }

        item { Text("斯拉夫五国语对照（${assist.slavicPhrases.size} 组）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(assist.slavicPhrases, key = { it.id }) { p ->
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${p.category} · ${p.zh}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StressedRussianText(text = "🇷🇺 俄语：${p.ru}", prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                    Text("🇵🇱 波兰：${p.pl}  |  🇨🇿 捷克：${p.cs}", style = MaterialTheme.typography.bodySmall)
                    Text("🇷🇸 塞尔维亚：${p.sr}  |  🇧🇬 保加利亚：${p.bg}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RussianSpeakControls(
                            onSpeakNormal = { tts.speak(p.ru, prefs.speechRate.toFloat(), false) },
                            onSpeakSlow = { tts.speak(p.ru, prefs.speechRate.toFloat(), true) }
                        )
                        AssistChip(onClick = { ExportUtils.copyText(context, "俄语句子", p.ru) }, label = { Text("复制俄语") })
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
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("高频影视对白词（${resources.filmWords.size} 词）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(resources.filmWords, key = { it.id }) { fw ->
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StressedRussianText(text = "${fw.wordRu} — ${fw.meaningZh}", prefs = prefs, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    StressedRussianText(text = fw.sampleLineRu, prefs = prefs, style = MaterialTheme.typography.bodyMedium)
                    Text(fw.sampleLineZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    RussianSpeakControls(
                        onSpeakNormal = { tts.speak(fw.sampleLineRu.ifBlank { fw.wordRu }, prefs.speechRate.toFloat(), false) },
                        onSpeakSlow = { tts.speak(fw.sampleLineRu.ifBlank { fw.wordRu }, prefs.speechRate.toFloat(), true) }
                    )
                }
            }
        }

        item { Text("双语拓展读物（${resources.libraryTexts.size} 篇）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(resources.libraryTexts, key = { it.id }) { lt ->
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${lt.level} · ${lt.titleZh}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    lt.paragraphs.forEach { para ->
                        StressedRussianText(text = para.ru, prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                        Text(para.zh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
