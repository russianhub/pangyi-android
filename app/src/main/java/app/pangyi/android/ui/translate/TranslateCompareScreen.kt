package app.pangyi.android.ui.translate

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.CloudAccountClient
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.RussianStressAnnotator
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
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
    ),
    LiteralIdiomaticPair(
        sceneZh = "交通问路",
        sourceZh = "请问地铁站怎么走？",
        literalRu = "Спра́шиваю, как идти́ ста́нция метро́?",
        idiomaticRu = "Подскажи́те, пожа́луйста, как пройти́ к метро́?",
        noteZh = "问路时用「Подскажите, пожалуйста（请指点一下）」比「Скажите」更柔和礼貌。"
    ),
    LiteralIdiomaticPair(
        sceneZh = "表达感谢",
        sourceZh = "太谢谢你帮大忙了！",
        literalRu = "О́чень спаси́бо ты помо́г больша́я по́мощь!",
        idiomaticRu = "Огро́мное спаси́бо, вы меня́ о́чень выру́чили!",
        noteZh = "「выручить」意为「解围、帮了大忙」，是俄语中极高频的感谢表达。"
    ),
    LiteralIdiomaticPair(
        sceneZh = "道歉缓和",
        sourceZh = "真不好意思，我迟到了。",
        literalRu = "Пло́хое чу́вство, я опозда́л.",
        idiomaticRu = "Прости́те за опозда́ние, я задержáлся.",
        noteZh = "用「Простите за опоздание」或「Извините, что заставил ждать」更符合俄语礼仪。"
    ),
    LiteralIdiomaticPair(
        sceneZh = "天气闲聊",
        sourceZh = "今天外面冷得要命。",
        literalRu = "Сего́дня на у́лице хо́лодно до сме́рти.",
        idiomaticRu = "Сего́дня на у́лице ужа́сный моро́з!",
        noteZh = "形容刺骨严寒时，俄语常用「ужасный мороз / собачий холод」。"
    ),
    LiteralIdiomaticPair(
        sceneZh = "告别祝福",
        sourceZh = "一路平安，到了发个消息。",
        literalRu = "Всю доро́гу мир, прие́хал — напиши́.",
        idiomaticRu = "Счастли́вого пути́! Напиши́, как доберёшься.",
        noteZh = "「Счастливого пути!」是一路顺风的标准祝福，「как доберёшься」意为「等你平安抵达」。"
    )
)

/**
 * Mirrors pangyi-ios PR #36 and expands it with 10 curated idiom pairs, scene filters,
 * quick samples, token-level TTS, share export, and global haptics.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranslateCompareScreen(
    prefs: AppPreferences,
    lexiconStore: SQLiteLexiconStore,
    annotator: RussianStressAnnotator,
    tts: RussianTtsManager,
    onOpenProMembership: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) } // 0=智能离线辅译, 1=直译 vs 意译对照
    var inputText by remember { mutableStateOf("Я изучаю русский язык и хочу говорить свободно.") }
    var showStressInResult by remember { mutableStateOf(true) }
    var annotatedResult by remember { mutableStateOf("") }
    var tokenMatches by remember { mutableStateOf<List<Pair<String, Lexeme?>>>(emptyList()) }
    var selectedScene by remember { mutableStateOf("全部") }
    var onlineTranslation by remember { mutableStateOf("") }
    var onlineStatus by remember { mutableStateOf<String?>(null) }
    var onlineQuotaExceeded by remember { mutableStateOf(false) }
    var latestRemaining by remember { mutableStateOf<Int?>(null) }
    var latestLimit by remember { mutableStateOf<Int?>(null) }
    var onlineBusy by remember { mutableStateOf(false) }
    val ru = prefs.usesRussianUi
    val cloudClient = remember(prefs.cloudApiBaseUrl, ru) { CloudAccountClient(prefs.cloudApiBaseUrl, ru = ru) }

    val quickSamples = remember(ru) {
        listOf(
            (if (ru) "Учу русский" else "学习俄语") to "Я изучаю русский язык и хочу говорить свободно.",
            (if (ru) "Как пройти" else "旅行问路") to "Подскажите, пожалуйста, где находится ближайшая станция метро?",
            (if (ru) "Китайский → RU" else "中文查俄") to "图书馆"
        )
    }
    val scenes = remember { listOf("全部") + curatedPairs.map { it.sceneZh }.distinct() }
    val filteredPairs = remember(selectedScene) {
        if (selectedScene == "全部") curatedPairs else curatedPairs.filter { it.sceneZh == selectedScene }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text(if (ru) "Помощник перевода · Дословно и идиоматично" else "智能辅译 · 直译与意译对照", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (ru) "Назад" else "返回")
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
                FilterChip(
                    selected = tab == 0,
                    onClick = { haptic.pangyiTap(prefs.hapticsEnabled); tab = 0 },
                    label = { Text(if (ru) "Офлайн-разбор" else "智能离线辅译") }
                )
                FilterChip(
                    selected = tab == 1,
                    onClick = { haptic.pangyiTap(prefs.hapticsEnabled); tab = 1 },
                    label = { Text(if (ru) "Дословно vs Идиома (${curatedPairs.size})" else "直译 vs 意译 (${curatedPairs.size})") }
                )
            }

            if (tab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickSamples.forEach { (label, text) ->
                        AssistChip(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                inputText = text
                            },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    label = { Text(if (ru) "Введите фразу на русском или китайском" else "输入俄语或中文短句进行离线拆解与标重音") },
                    trailingIcon = {
                        if (inputText.isNotEmpty()) {
                            IconButton(onClick = { inputText = ""; annotatedResult = ""; tokenMatches = emptyList() }) {
                                Icon(Icons.Rounded.Close, contentDescription = if (ru) "Очистить" else "清空")
                            }
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (ru) "Красная подсветка ударений в результате" else "结果开启离线红色重音标注（复制同步带重音）",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = showStressInResult,
                        onCheckedChange = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            showStressInResult = it
                        }
                    )
                }

                Button(
                    onClick = {
                        haptic.pangyiConfirm(prefs.hapticsEnabled)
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
                    Text(if (ru) "Расставить ударения и разобрать слова" else "离线标红重音并逐词解析")
                }

                val displayLimit = latestLimit ?: prefs.proEntitlement.quota.translateLimit
                val displayRemaining = latestRemaining ?: prefs.proEntitlement.quota.translateRemaining
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            onOpenProMembership()
                        },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (prefs.isProActive) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (prefs.isProActive) {
                                if (ru) "👑 Pro · Осталось $displayRemaining/$displayLimit переводов сегодня"
                                else "👑 Pro 会员 · 今日剩余 $displayRemaining/$displayLimit 次在线翻译"
                            } else {
                                if (ru) "✨ Бесплатно $displayRemaining/$displayLimit · Pro → 100/день"
                                else "✨ 今日免费在线额度 $displayRemaining/$displayLimit · 升级 Pro 享 100 次/天"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (prefs.isProActive) {
                                if (ru) "Детали ›" else "详情 ›"
                            } else {
                                if (ru) "Pro ›" else "升级 ›"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        val clean = inputText.trim()
                        if (clean.isEmpty()) return@OutlinedButton
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        scope.launch {
                            onlineBusy = true
                            onlineStatus = null
                            onlineQuotaExceeded = false
                            val hasCyrillic = clean.any { it in '\u0400'..'\u04FF' }
                            val src = if (hasCyrillic) "ru" else "zh-Hans"
                            val dst = if (hasCyrillic) "zh-Hans" else "ru"
                            val res = cloudClient.translateOnline(
                                text = clean,
                                source = src,
                                target = dst,
                                bearerToken = prefs.cloudAuthToken.takeIf { prefs.isCloudLoggedIn }
                            )
                            res.onSuccess { resp ->
                                onlineTranslation = resp.translation
                                resp.quota?.let { q ->
                                    latestRemaining = q.remaining
                                    latestLimit = q.limit
                                }
                                val remText = resp.quota?.let {
                                    if (ru) " · ост. ${it.remaining}/${it.limit}" else " · 今日剩余 ${it.remaining}/${it.limit}"
                                } ?: ""
                                onlineStatus = if (ru) "Перевод готов (PY-HMAC-V1$remText)" else "在线翻译完成（PY-HMAC-V1$remText）"
                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                            }.onFailure { err ->
                                val msg = err.message ?: if (ru) {
                                    "Онлайн-перевод недоступен; доступен оффлайн-разбор выше."
                                } else {
                                    "在线翻译暂不可用，可使用上方离线拆解。"
                                }
                                onlineStatus = msg
                                val lower = msg.lowercase()
                                onlineQuotaExceeded = msg.contains("上限") ||
                                    msg.contains("用完") ||
                                    lower.contains("pro") ||
                                    lower.contains("429") ||
                                    lower.contains("лимит") ||
                                    lower.contains("quota")
                            }
                            onlineBusy = false
                        }
                    },
                    enabled = !onlineBusy && inputText.trim().isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (onlineBusy) {
                            if (ru) "Перевод…" else "在线翻译中…"
                        } else {
                            if (ru) "Онлайн нейроперевод (/v1/translate)" else "在线神经翻译（/v1/translate · 限额保护）"
                        }
                    )
                }

                if (onlineTranslation.isNotBlank() || !onlineStatus.isNullOrBlank()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onlineTranslation.isNotBlank()) {
                                Text(
                                    text = if (ru) "Результат онлайн-перевода" else "在线翻译结果",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(onlineTranslation, style = MaterialTheme.typography.bodyLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptic.pangyiConfirm(prefs.hapticsEnabled)
                                            ExportUtils.copyText(
                                                context,
                                                if (ru) "Онлайн-перевод Pangyi" else "旁译在线翻译",
                                                onlineTranslation,
                                                ru = ru
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                        Text(if (ru) " Копировать" else " 复制译文")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            haptic.pangyiTap(prefs.hapticsEnabled)
                                            ExportUtils.sharePlainText(
                                                context,
                                                if (ru) "Онлайн-перевод Pangyi" else "旁译俄语在线翻译",
                                                "$inputText\n\n$onlineTranslation"
                                            )
                                        },
                                        modifier = Modifier.weight(0.8f)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null)
                                        Text(if (ru) " Поделиться" else " 分享")
                                    }
                                }
                            }
                            onlineStatus?.takeIf { it.isNotBlank() }?.let { status ->
                                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (onlineQuotaExceeded && !prefs.isProActive) {
                                Button(
                                    onClick = {
                                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                                        onOpenProMembership()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        if (ru) "👑 Открыть Pro · 100 переводов/день"
                                        else "👑 升级旁译 Pro · 立即解锁每日 100 次翻译"
                                    )
                                }
                            }
                        }
                    }
                }

                if (annotatedResult.isNotBlank()) {
                    val displayed = if (showStressInResult) annotatedResult else RussianTextProcessor.stripStress(annotatedResult)
                    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                if (ru) "Результат с ударениями" else "辅译与重音结果",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            StressedRussianText(
                                text = displayed,
                                prefs = prefs.copy(showStressHighlights = showStressInResult),
                                style = MaterialTheme.typography.titleLarge
                            )
                            RussianSpeakControls(
                                onSpeakNormal = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    tts.speak(displayed, prefs.speechRate.toFloat(), false)
                                },
                                onSpeakSlow = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    tts.speak(displayed, prefs.speechRate.toFloat(), true)
                                }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                                        ExportUtils.copyText(
                                            context,
                                            if (ru) "Результат Pangyi" else "旁译结果",
                                            displayed,
                                            ru = ru,
                                            showToast = false
                                        )
                                        Toast.makeText(
                                            context,
                                            if (ru) "Скопировано в буфер обмена" else "已复制到剪贴板",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                    Text(
                                        if (showStressInResult) {
                                            if (ru) " С ударениями" else " 复制带重音"
                                        } else {
                                            if (ru) " Обычный текст" else " 复制纯文本"
                                        }
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        ExportUtils.sharePlainText(
                                            context,
                                            if (ru) "Перевод Pangyi" else "旁译俄语辅译结果",
                                            displayed
                                        )
                                    },
                                    modifier = Modifier.weight(0.8f)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null)
                                    Text(if (ru) " Поделиться" else " 分享")
                                }
                            }
                        }
                    }
                }

                if (tokenMatches.isNotEmpty()) {
                    Text(
                        if (ru) "Пословный разбор из офлайн-словаря (нажмите для озвучки)" else "21 万离线词库逐词释义（点按卡片可跟读）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    tokenMatches.forEach { (tok, lex) ->
                        val wordToSpeak = lex?.lemma ?: tok
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(wordToSpeak, prefs.speechRate.toFloat(), false)
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    StressedRussianText(
                                        text = lex?.stress?.ifBlank { lex.lemma } ?: tok,
                                        prefs = prefs,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        lex?.gloss ?: if (ru) "Не найдено или имя собственное" else "未收录或专有名词",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                Icon(Icons.Rounded.VolumeUp, contentDescription = if (ru) "Озвучить" else "朗读", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    scenes.forEach { scene ->
                        FilterChip(
                            selected = selectedScene == scene,
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                selectedScene = scene
                            },
                            label = { Text(scene) }
                        )
                    }
                }

                filteredPairs.forEach { pair ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${pair.sceneZh} · ${if (ru) "Оригинал" else "中文原意"}：${pair.sourceZh}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (ru) "Буквальный перевод (неестественно):" else "中式直译（容易生硬）：",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StressedRussianText(text = pair.literalRu, prefs = prefs, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (ru) "Естественный русский вариант (рекомендуется):" else "地道俄语意译（推荐）：",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            StressedRussianText(
                                text = pair.idiomaticRu,
                                prefs = prefs,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(pair.noteZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            RussianSpeakControls(
                                onSpeakNormal = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    tts.speak(pair.idiomaticRu, prefs.speechRate.toFloat(), false)
                                },
                                onSpeakSlow = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    tts.speak(pair.idiomaticRu, prefs.speechRate.toFloat(), true)
                                }
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                                        ExportUtils.copyText(
                                            context,
                                            if (ru) "Естественный перевод" else "地道意译",
                                            pair.idiomaticRu,
                                            ru = ru,
                                            showToast = false
                                        )
                                        Toast.makeText(
                                            context,
                                            if (ru) "Перевод скопирован" else "已复制地道意译",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                    Text(if (ru) " Копировать" else " 复制意译")
                                }
                                OutlinedButton(
                                    onClick = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        ExportUtils.sharePlainText(
                                            context,
                                            if (ru) "Выражение Pangyi: ${pair.sourceZh}" else "地道俄语：${pair.sourceZh}",
                                            "${pair.sourceZh}\n${pair.idiomaticRu}\n${pair.noteZh}"
                                        )
                                    },
                                    modifier = Modifier.weight(0.8f)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null)
                                    Text(if (ru) " Поделиться" else " 分享")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
