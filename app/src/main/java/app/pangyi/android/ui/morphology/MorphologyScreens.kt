package app.pangyi.android.ui.morphology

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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.MorphologyDataset
import app.pangyi.android.core.MorphologyParadigm
import app.pangyi.android.core.RussianStressAnnotator
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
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
    var tab by remember { mutableIntStateOf(0) } // 0=变格变位全表, 1=全文标重音, 2=30题专项练
    var selectedParadigm by remember { mutableStateOf<MorphologyParadigm?>(null) }
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("变格变位全表 & 全文重音标注", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("变格全表 (${dataset.paradigms.size})") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("全文标重音") })
                    FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("变格测验 (${dataset.questions.size})") })
                }
            }

            when {
                selectedParadigm != null -> {
                    val p = selectedParadigm!!
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StressedRussianText(
                                        text = p.stressedLemma.ifBlank { p.lemma },
                                        prefs = prefs,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text("${p.meaningZh} · ${p.animacyZh ?: p.aspectZh ?: p.kind}", style = MaterialTheme.typography.bodyLarge)
                                    p.stressPatternZh?.let {
                                        Text("重音规律：$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilledTonalButton(onClick = {
                                            ExportUtils.copyText(context, p.lemma, ExportUtils.buildParadigmMarkdown(p))
                                        }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                            Text(" 复制 Markdown")
                                        }
                                        FilledTonalButton(onClick = {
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
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { tts.speak(row.primaryForm, prefs.speechRate.toFloat(), false) }
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(row.labelZh, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.1f))
                                            StressedRussianText(
                                                text = row.primaryForm,
                                                prefs = prefs,
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                modifier = Modifier.weight(1f)
                                            )
                                            StressedRussianText(
                                                text = row.secondaryForm ?: "—",
                                                prefs = prefs,
                                                style = MaterialTheme.typography.bodyLarge,
                                                modifier = Modifier.weight(1f)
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
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(dataset.paradigms, key = { it.id }) { p ->
                            ElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedParadigm = p },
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
                    MorphologyQuizPane(dataset, prefs)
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
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("Здравствуйте! Я учу русский язык в университете каждый день.") }
    var annotated by remember { mutableStateOf("") }
    var count by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4,
            label = { Text("粘贴任意无重音俄语段落") }
        )
        Button(
            onClick = {
                scope.launch {
                    val (res, c) = annotator.annotateParagraph(input)
                    annotated = res
                    count = c
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("离线一键标红重音（21 万词库引擎）")
        }

        if (annotated.isNotBlank()) {
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("已自动标注 $count 个俄语词重音：", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    StressedRussianText(text = annotated, prefs = prefs, style = MaterialTheme.typography.titleMedium)
                    RussianSpeakControls(
                        onSpeakNormal = { tts.speak(annotated, prefs.speechRate.toFloat(), false) },
                        onSpeakSlow = { tts.speak(annotated, prefs.speechRate.toFloat(), true) }
                    )
                    FilledTonalButton(onClick = { ExportUtils.copyText(context, "带重音俄语", annotated) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Text(" 复制带重音全文")
                    }
                }
            }
        }
    }
}

@Composable
private fun MorphologyQuizPane(dataset: MorphologyDataset, prefs: AppPreferences) {
    if (dataset.questions.isEmpty()) return
    var idx by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<Int?>(null) }
    val q = dataset.questions[idx % dataset.questions.size]

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("第 ${(idx % dataset.questions.size) + 1} / ${dataset.questions.size} 题", style = MaterialTheme.typography.labelLarge)
        ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (q.context.isNotBlank()) {
                    StressedRussianText(text = q.context, prefs = prefs, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                Text(q.promptZh, style = MaterialTheme.typography.bodyLarge)
            }
        }
        q.options.forEachIndexed { oIdx, opt ->
            val bg = when {
                picked == null -> MaterialTheme.colorScheme.surfaceVariant
                oIdx == q.answerIndex -> MaterialTheme.colorScheme.primaryContainer
                oIdx == picked -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
            Card(
                modifier = Modifier.fillMaxWidth().clickable(enabled = picked == null) { picked = oIdx },
                colors = CardDefaults.cardColors(containerColor = bg)
            ) {
                Text(opt, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (picked != null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(q.whyZh, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
            }
            Button(onClick = { picked = null; idx++ }, modifier = Modifier.fillMaxWidth()) {
                Text("下一题")
            }
        }
    }
}
