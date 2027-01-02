package app.pangyi.android.ui.listening

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.core.ListeningDialogue
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.InteractiveRussianText
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.dictionary.ProDictionaryDetailSheet
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ListeningScreen(
    dialogues: List<ListeningDialogue>,
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    lexiconStore: SQLiteLexiconStore,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight
    var tappedLexeme by remember { mutableStateOf<Lexeme?>(null) }
    val savedLemmas = remember(prefs.savedVocab) { prefs.savedVocab.map { it.lemma }.toSet() }

    fun lookupWord(rawWord: String) {
        val clean = RussianTextProcessor.stripStress(rawWord).trim('«', '»', '"', ',', '.', '!', '?', ';', ':', '—', '(', ')')
        if (clean.isBlank()) return
        haptic.pangyiTap(prefs.hapticsEnabled)
        scope.launch {
            val hits = lexiconStore.search(clean, maxResults = 1)
            tappedLexeme = hits.firstOrNull() ?: Lexeme(
                id = "listening_$clean",
                lemma = clean,
                stress = clean,
                gloss = "暂未在离线词库中找到该变形的独立词条，可点击下方朗读或前往离线词典检索原形。",
                source = "听力点词"
            )
        }
    }
    var selected by remember { mutableStateOf<ListeningDialogue?>(null) }
    var lineIdx by remember { mutableIntStateOf(0) }
    var dictationInput by remember { mutableStateOf("") }
    var revealed by remember { mutableStateOf(false) }
    var playingAll by remember { mutableStateOf(false) }
    var showStress by remember { mutableStateOf(true) }
    var hintStep by remember { mutableIntStateOf(0) }
    val hitScores = remember { mutableStateMapOf<Int, Int>() }
    val quickKeys = listOf("ё", "й", "ь", "ъ", "щ", "ч", "ш", "ж", "ы", "э", "ю", "я")

    LaunchedEffect(playingAll, selected) {
        val dlg = selected
        if (playingAll && dlg != null && dlg.lines.isNotEmpty()) {
            for (i in lineIdx until dlg.lines.size) {
                if (!playingAll) break
                lineIdx = i
                tts.speak(dlg.lines[i].ruText, prefs.speechRate.toFloat(), false)
                delay(3200L)
            }
            playingAll = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text(selected?.titleZh ?: "俄语听力与精听听写（${dialogues.size} 组）", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        playingAll = false
                        tts.stop()
                        if (selected != null) {
                            selected = null
                            lineIdx = 0
                            dictationInput = ""
                            revealed = false
                            hintStep = 0
                            hitScores.clear()
                        } else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (selected != null) {
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                playingAll = !playingAll
                                if (!playingAll) tts.stop()
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(if (playingAll) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null)
                            Text(if (playingAll) " 停止" else " 连播")
                        }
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
                items(dialogues, key = { it.id }) { dlg ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth().clickable {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            selected = dlg
                            lineIdx = 0
                            dictationInput = ""
                            revealed = false
                            hintStep = 0
                            hitScores.clear()
                        },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${dlg.level} · ${dlg.topicZh} · ${dlg.lines.size} 句对话",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(dlg.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(dlg.titleRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            val dlg = selected ?: return@Scaffold
            val safeIdx = lineIdx.coerceIn(0, (dlg.lines.size - 1).coerceAtLeast(0))
            val line = dlg.lines.getOrNull(safeIdx) ?: return@Scaffold
            val progress = if (dlg.lines.isEmpty()) 0f else (safeIdx + 1).toFloat() / dlg.lines.size.toFloat()
            val expectedRawWords = line.ruText
                .split(Regex("\\s+"))
                .map { it.trim('«', '»', '"', ',', '.', '!', '?', ';', ':', '—', '(', ')') }
                .filter { it.isNotBlank() }
            val avgScore = if (hitScores.isEmpty()) null else hitScores.values.average().toInt()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "第 ${safeIdx + 1} / ${dlg.lines.size} 句 · ${line.speakerZh}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (avgScore != null) {
                        Text(
                            "本组均分 $avgScore%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                )

                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, cardBorder)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("先盲听原句，再在下方听写俄语：", style = MaterialTheme.typography.bodyMedium)
                        RussianSpeakControls(
                            onSpeakNormal = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(line.ruText, prefs.speechRate.toFloat(), false)
                            },
                            onSpeakSlow = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(line.ruText, prefs.speechRate.toFloat(), true)
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = dictationInput,
                    onValueChange = { dictationInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    placeholder = { Text("输入听到的俄语句子或关键词…") }
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AssistChip(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            if (expectedRawWords.isNotEmpty()) {
                                val nextWord = expectedRawWords[hintStep % expectedRawWords.size]
                                val prefix = if (dictationInput.isBlank() || dictationInput.endsWith(" ")) "" else " "
                                dictationInput += prefix + nextWord
                                hintStep++
                            }
                        },
                        leadingIcon = { Icon(Icons.Rounded.Lightbulb, contentDescription = null) },
                        label = { Text("填提示词") }
                    )
                    quickKeys.forEach { ch ->
                        AssistChip(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                dictationInput += ch
                            },
                            label = { Text(ch, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            playingAll = false
                            lineIdx = if (safeIdx > 0) safeIdx - 1 else dlg.lines.lastIndex
                            dictationInput = ""
                            revealed = false
                            hintStep = 0
                        },
                        modifier = Modifier.weight(0.8f)
                    ) { Text("上一句") }
                    Button(
                        onClick = {
                            val expectedSet = RussianTextProcessor.normalizedSearchKey(line.ruText)
                                .filter { it.isLetter() || it == ' ' }
                                .split(" ")
                                .filter { it.isNotBlank() }
                                .toSet()
                            val actualSet = RussianTextProcessor.normalizedSearchKey(dictationInput)
                                .filter { it.isLetter() || it == ' ' }
                                .split(" ")
                                .filter { it.isNotBlank() }
                                .toSet()
                            val matched = actualSet.count { it in expectedSet }
                            val total = expectedSet.size.coerceAtLeast(1)
                            val pct = ((matched.toFloat() / total.toFloat()) * 100f).toInt()
                            hitScores[safeIdx] = pct
                            revealed = true
                            if (pct >= 80) haptic.pangyiConfirm(prefs.hapticsEnabled) else haptic.pangyiTap(prefs.hapticsEnabled)
                        },
                        modifier = Modifier.weight(1.2f)
                    ) { Text("核对原文") }
                    OutlinedButton(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            playingAll = false
                            lineIdx = (safeIdx + 1) % dlg.lines.size
                            dictationInput = ""
                            revealed = false
                            hintStep = 0
                        },
                        modifier = Modifier.weight(0.8f)
                    ) { Text("下一句") }
                }

                AnimatedVisibility(visible = revealed) {
                    val expectedWordsClean = RussianTextProcessor.normalizedSearchKey(line.ruText)
                        .filter { it.isLetter() || it == ' ' }
                        .split(" ")
                        .filter { it.isNotBlank() }
                    val actualWordsSet = RussianTextProcessor.normalizedSearchKey(dictationInput)
                        .filter { it.isLetter() || it == ' ' }
                        .split(" ")
                        .filter { it.isNotBlank() }
                        .toSet()
                    val matchedWords = expectedWordsClean.count { it in actualWordsSet }
                    val totalWords = expectedWordsClean.size.coerceAtLeast(1)
                    val pct = ((matchedWords.toFloat() / totalWords.toFloat()) * 100f).toInt()
                    val displayRu = if (showStress) {
                        line.stressedRu.ifBlank { line.ruText }
                    } else {
                        RussianTextProcessor.stripStress(line.ruText.ifBlank { line.stressedRu })
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, cardBorder),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "命中率：$matchedWords / $totalWords 词（$pct%）",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                FilterChip(
                                    selected = showStress,
                                    onClick = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        showStress = !showStress
                                    },
                                    label = { Text(if (showStress) "红标重音" else "原汁无重音") }
                                )
                            }
                            InteractiveRussianText(
                                text = displayRu,
                                prefs = prefs,
                                onWordTap = ::lookupWord,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(line.zhText, style = MaterialTheme.typography.bodyMedium)

                            if (expectedRawWords.isNotEmpty()) {
                                Text("逐词核对（点击任意词条可查词收藏）：", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    expectedRawWords.forEach { w ->
                                        val cleanW = RussianTextProcessor.normalizedSearchKey(w).filter { it.isLetter() }
                                        val hit = cleanW.isNotBlank() && cleanW in actualWordsSet
                                        Surface(
                                            modifier = Modifier.clickable { lookupWord(w) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (hit) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                                        ) {
                                            Text(
                                                text = w,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (hit) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    tappedLexeme?.let { lex ->
        ProDictionaryDetailSheet(
            lexeme = lex,
            prefs = prefs,
            isSaved = lex.lemma in savedLemmas,
            tts = tts,
            onToggleSave = {
                scope.launch {
                    prefsRepo.toggleSaveVocab(lex, LocalDate.now().toEpochDay())
                }
            },
            onDismiss = { tappedLexeme = null }
        )
    }
}
