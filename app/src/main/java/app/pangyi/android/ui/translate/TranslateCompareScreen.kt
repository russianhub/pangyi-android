package app.pangyi.android.ui.translate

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
import androidx.compose.material.icons.rounded.ContentCopy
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.RussianStressAnnotator
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import kotlinx.coroutines.launch

private data class LiteralIdiomaticPair(
    val sceneZh: String,
    val sourceZh: String,
    val literalRu: String,
    val idiomaticRu: String,
    val noteZh: String
)

private val curatedPairs = listOf(
    LiteralIdiomaticPair(
        sceneZh = "礼貌寒暄",
        sourceZh = "好久不见，最近怎么样？",
        literalRu = "До́лго не ви́делись, как после́днее вре́мя?",
        idiomaticRu = "Ско́лько лет, ско́лько зим! Как дела́?",
        noteZh = "「Сколько лет, сколько зим!」（多少年多少冬）是俄语母语者最地道的「好久不见」。"
    ),
    LiteralIdiomaticPair(
        sceneZh = "日常表达",
        sourceZh = "别客气，随便坐。",
        literalRu = "Не будь ве́жливым, сади́сь как хо́чешь.",
        idiomaticRu = "Чу́вствуйте себя́ как до́ма, приса́живайтесь.",
        noteZh = "直译「别客气」会让俄语母语者困惑，地道说法是「像在自己家一样（Чувствуйте себя как дома）」。"
    ),
    LiteralIdiomaticPair(
        sceneZh = "学习鼓励",
        sourceZh = "祝你考试顺利！",
        literalRu = "Жела́ю тебе́ гла́дкого экза́мена!",
        idiomaticRu = "Ни пу́ха ни пера́!",
        noteZh = "俄语考前最经典的祝福语是「Ни пуха ни пера!」，对方需回复「К чёрту!」。"
    ),
    LiteralIdiomaticPair(
        sceneZh = "餐厅点餐",
        sourceZh = "请帮我买单。",
        literalRu = "Помоги́те мне купи́ть счёт.",
        idiomaticRu = "Счёт, пожа́луйста!",
        noteZh = "俄语餐厅买单简洁礼貌，直接说「Счёт, пожалуйста!」或「Можно счёт?」。"
    ),
    LiteralIdiomaticPair(
        sceneZh = "商务沟通",
        sourceZh = "这件事交给我来处理。",
        literalRu = "Отда́й э́то де́ло мне для обрабо́тки.",
        idiomaticRu = "Я возьму́ э́то на себя́.",
        noteZh = "「взять на себя」意为「由我来承担/负责」，简洁干练。"
    )
)

/**
 * Mirrors pangyi-ios PR #36:
 * 1. Smart Assist Offline Translation with red-stress toggle, copy-with-stress, normal & 0.7x slow TTS.
 * 2. Literal vs Idiomatic (直译 vs 意译) comparison with normal/0.7x TTS & one-tap copy idiomatic.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateCompareScreen(
    prefs: AppPreferences,
    lexiconStore: SQLiteLexiconStore,
    annotator: RussianStressAnnotator,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) } // 0=智能离线辅译, 1=直译 vs 意译对照
    var inputText by remember { mutableStateOf("Я изучаю русский язык и хочу говорить свободно.") }
    var showStressInResult by remember { mutableStateOf(true) }
    var annotatedResult by remember { mutableStateOf("") }
    var tokenMatches by remember { mutableStateOf<List<Pair<String, Lexeme?>>>(emptyList()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("智能辅译 · 直译与意译对照", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("智能离线辅译") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("直译 vs 意译对照") })
            }

            if (tab == 0) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    label = { Text("输入俄语或中文短句进行离线拆解与标重音") }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("结果开启离线红色重音标注（复制同步带重音）", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showStressInResult, onCheckedChange = { showStressInResult = it })
                }

                Button(
                    onClick = {
                        scope.launch {
                            val isRu = RussianTextProcessor.containsCyrillic(inputText)
                            if (isRu) {
                                val (res, _) = annotator.annotateParagraph(inputText)
                                annotatedResult = res
                                val words = Regex("[А-Яа-яЁё]+").findAll(inputText).map { it.value }.distinct().take(12).toList()
                                tokenMatches = words.map { w -> w to lexiconStore.search(w, 1).firstOrNull() }
                            } else {
                                val hits = lexiconStore.search(inputText, 6)
                                annotatedResult = hits.firstOrNull()?.let { it.stress.ifBlank { it.lemma } } ?: ""
                                tokenMatches = hits.map { it.lemma to it }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("离线标红重音并逐词解析")
                }

                if (annotatedResult.isNotBlank()) {
                    val displayed = if (showStressInResult) annotatedResult else RussianTextProcessor.stripStress(annotatedResult)
                    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("辅译与重音结果", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            StressedRussianText(
                                text = displayed,
                                prefs = prefs.copy(showStressHighlights = showStressInResult),
                                style = MaterialTheme.typography.titleLarge
                            )
                            RussianSpeakControls(
                                onSpeakNormal = { tts.speak(displayed, prefs.speechRate.toFloat(), false) },
                                onSpeakSlow = { tts.speak(displayed, prefs.speechRate.toFloat(), true) }
                            )
                            FilledTonalButton(onClick = { ExportUtils.copyText(context, "旁译结果", displayed) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                Text(if (showStressInResult) " 复制（含重音符号）" else " 复制纯文本")
                            }
                        }
                    }
                }

                if (tokenMatches.isNotEmpty()) {
                    Text("21 万离线词库逐词释义", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    tokenMatches.forEach { (tok, lex) ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                StressedRussianText(
                                    text = lex?.stress?.ifBlank { lex.lemma } ?: tok,
                                    prefs = prefs,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(lex?.gloss ?: "未收录或专有名词", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            } else {
                curatedPairs.forEach { pair ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${pair.sceneZh} · 中文原意：${pair.sourceZh}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("中式直译（容易生硬）：", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            StressedRussianText(text = pair.literalRu, prefs = prefs, style = MaterialTheme.typography.bodyMedium)
                            Text("地道俄语意译（推荐）：", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            StressedRussianText(
                                text = pair.idiomaticRu,
                                prefs = prefs,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(pair.noteZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            RussianSpeakControls(
                                onSpeakNormal = { tts.speak(pair.idiomaticRu, prefs.speechRate.toFloat(), false) },
                                onSpeakSlow = { tts.speak(pair.idiomaticRu, prefs.speechRate.toFloat(), true) }
                            )
                            FilledTonalButton(onClick = { ExportUtils.copyText(context, "地道意译", pair.idiomaticRu) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                Text(" 一键复制意译")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
