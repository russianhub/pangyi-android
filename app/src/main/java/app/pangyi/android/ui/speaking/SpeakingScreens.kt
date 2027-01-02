package app.pangyi.android.ui.speaking

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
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
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SpeakingScenario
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeakingScreen(
    scenarios: List<SpeakingScenario>,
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
        haptic.pangyiTap(prefs.hapticsEnabled)
        scope.launch {
            val hits = lexiconStore.search(rawWord, maxResults = 1)
            tappedLexeme = hits.firstOrNull() ?: Lexeme(
                id = "speaking_$rawWord",
                lemma = rawWord,
                stress = rawWord,
                gloss = "暂未在离线词库中找到该变形的独立词条，可点击下方朗读或前往离线词典检索原形。",
                source = "口语点词"
            )
        }
    }
    var selected by remember { mutableStateOf<SpeakingScenario?>(null) }
    var playingAll by remember { mutableStateOf(false) }
    var activeTurnIdx by remember { mutableIntStateOf(-1) }
    var hideChinese by remember { mutableStateOf(false) }
    var showStress by remember { mutableStateOf(true) }
    val pickedOptions = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(playingAll, selected) {
        val scn = selected
        if (playingAll && scn != null) {
            for ((index, turn) in scn.turns.withIndex()) {
                if (!playingAll) break
                activeTurnIdx = index
                tts.speak(turn.partnerRu, prefs.speechRate.toFloat(), false)
                delay(3200L)
                val best = turn.options.firstOrNull { it.isCorrect }
                if (best != null && playingAll) {
                    tts.speak(best.ruText, prefs.speechRate.toFloat(), false)
                    delay(3200L)
                }
            }
            activeTurnIdx = -1
            playingAll = false
        } else {
            activeTurnIdx = -1
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text(selected?.titleZh ?: "口语情景对话（${scenarios.size} 场景）", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        playingAll = false
                        activeTurnIdx = -1
                        tts.stop()
                        if (selected != null) selected = null else onBack()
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
                                if (!playingAll) {
                                    activeTurnIdx = -1
                                    tts.stop()
                                }
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(if (playingAll) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null)
                            Text(if (playingAll) " 停止连播" else " 全文连播")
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
                itemsIndexed(scenarios, key = { _, it -> it.id }) { _, scn ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth().clickable {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            selected = scn
                            playingAll = false
                            activeTurnIdx = -1
                        },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("${scn.level} · ${scn.turns.size} 轮对话", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(scn.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(scn.titleRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(scn.summaryZh, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            val scn = selected ?: return@Scaffold
            val answeredCount = scn.turns.count { pickedOptions.containsKey(it.id) }
            val correctCount = scn.turns.count { turn ->
                val chosenId = pickedOptions[turn.id]
                chosenId != null && turn.options.any { it.id == chosenId && it.isCorrect }
            }
            val progress = if (scn.turns.isEmpty()) 0f else answeredCount.toFloat() / scn.turns.size.toFloat()

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "已完成 $answeredCount / ${scn.turns.size} 轮 · 答对 $correctCount 轮",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = hideChinese,
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    hideChinese = !hideChinese
                                },
                                label = { Text(if (hideChinese) "盲练模式：开" else "中文提示：开") }
                            )
                            FilterChip(
                                selected = showStress,
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    showStress = !showStress
                                },
                                label = { Text(if (showStress) "红标重音：开" else "原汁无重音") }
                            )
                        }
                    }
                }

                itemsIndexed(scn.turns, key = { _, it -> it.id }) { idx, turn ->
                    val chosenId = pickedOptions[turn.id]
                    val isPlayingThis = idx == activeTurnIdx
                    val partnerDisplay = if (showStress) {
                        turn.partnerStressedRu.ifBlank { turn.partnerRu }
                    } else {
                        RussianTextProcessor.stripStress(turn.partnerRu.ifBlank { turn.partnerStressedRu })
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = if (isPlayingThis) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "第 ${idx + 1} 轮 · 对方（${turn.partnerRoleZh}）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (isPlayingThis) {
                                    Text(
                                        "正在朗读…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            InteractiveRussianText(
                                text = partnerDisplay,
                                prefs = prefs,
                                onWordTap = ::lookupWord,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            if (!hideChinese || chosenId != null) {
                                Text(turn.partnerZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            RussianSpeakControls(
                                onSpeakNormal = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    tts.speak(turn.partnerRu, prefs.speechRate.toFloat(), false)
                                },
                                onSpeakSlow = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    tts.speak(turn.partnerRu, prefs.speechRate.toFloat(), true)
                                }
                            )

                            Text("选择你的地道回应：", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            turn.options.forEach { opt ->
                                val bg = when {
                                    chosenId == null -> MaterialTheme.colorScheme.surfaceVariant
                                    opt.isCorrect -> MaterialTheme.colorScheme.primaryContainer
                                    opt.id == chosenId -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                }
                                val optDisplay = if (showStress) {
                                    opt.stressedRu.ifBlank { opt.ruText }
                                } else {
                                    RussianTextProcessor.stripStress(opt.ruText.ifBlank { opt.stressedRu })
                                }
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        if (opt.isCorrect) haptic.pangyiConfirm(prefs.hapticsEnabled) else haptic.pangyiTap(prefs.hapticsEnabled)
                                        pickedOptions[turn.id] = opt.id
                                        tts.speak(opt.ruText, prefs.speechRate.toFloat(), false)
                                    },
                                    colors = CardDefaults.cardColors(containerColor = bg)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        StressedRussianText(text = optDisplay, prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                                        if (!hideChinese || chosenId != null) {
                                            Text(opt.zhText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (chosenId != null && (opt.id == chosenId || opt.isCorrect)) {
                                            Text(opt.explanationZh, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            scn.turns.forEach { pickedOptions.remove(it.id) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Text(" 重练本场景")
                    }
                    Spacer(Modifier.height(16.dp))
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
