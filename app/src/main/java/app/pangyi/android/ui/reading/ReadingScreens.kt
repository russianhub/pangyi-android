package app.pangyi.android.ui.reading

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.NewsArticle
import app.pangyi.android.core.ReadingArticle
import app.pangyi.android.core.ReadingDataset
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.components.InteractiveRussianText
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.dictionary.ProDictionaryDetailSheet
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingScreen(
    dataset: ReadingDataset,
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    lexiconStore: SQLiteLexiconStore,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val ru = prefs.usesRussianUi
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight

    var tab by remember { mutableIntStateOf(0) } // 0=精读, 1=时事
    var selectedArticle by remember { mutableStateOf<ReadingArticle?>(null) }
    var selectedNews by remember { mutableStateOf<NewsArticle?>(null) }
    var blindListen by remember { mutableStateOf(false) }
    var showChinese by remember { mutableStateOf(true) }
    var showStress by remember { mutableStateOf(true) }
    val answers = remember { mutableStateMapOf<String, Int>() }

    // 1:1 iOS WordLookupSheet state when tapping any Russian word in an article
    var tappedLexeme by remember { mutableStateOf<Lexeme?>(null) }
    val savedLemmas = remember(prefs.savedVocab) { prefs.savedVocab.map { it.lemma }.toSet() }

    fun lookupWord(rawWord: String) {
        haptic.pangyiTap(prefs.hapticsEnabled)
        scope.launch {
            val hits = lexiconStore.search(rawWord, maxResults = 1)
            tappedLexeme = hits.firstOrNull() ?: Lexeme(
                id = "reading_$rawWord",
                lemma = rawWord,
                stress = rawWord,
                gloss = "暂未在离线词库中找到该变形的独立词条，可点击下方朗读或前往离线词典检索原形。",
                source = "阅读点词"
            )
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = {
                    Text(
                        selectedArticle?.titleZh
                            ?: selectedNews?.titleZh
                            ?: if (ru) "Чтение и новости" else "离线双语精读 & 时事阅读",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        when {
                            selectedArticle != null -> selectedArticle = null
                            selectedNews != null -> selectedNews = null
                            else -> onBack()
                        }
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activeArticle = selectedArticle
            val activeNews = selectedNews
            when {
                activeArticle != null -> {
                    val art = activeArticle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = blindListen, onClick = { blindListen = !blindListen }, label = { Text(if (ru) "Скрыть текст" else "盲听隐藏俄文") })
                        FilterChip(selected = showStress, onClick = { showStress = !showStress }, label = { Text(if (showStress) (if (ru) "Ударения: вкл" else "红标重音：开") else (if (ru) "Без ударений" else "原汁无重音")) })
                        FilterChip(selected = showChinese, onClick = { showChinese = !showChinese }, label = { Text(if (ru) "Перевод" else "显示中文译文") })
                    }
                    Text(
                        text = if (ru) "Нажмите на любое русское слово для мгновенного перевода" else "轻点文中任意俄语单词即可离线查词、听读并一键收藏",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val allSentences = art.paragraphs.flatMap { it.sentences }
                        items(allSentences, key = { it.id }) { s ->
                            val textToRender = if (showStress) {
                                s.stressedRu.ifBlank { s.ruText }
                            } else {
                                RussianTextProcessor.stripStress(s.ruText.ifBlank { s.stressedRu })
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, cardBorder)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (!blindListen) {
                                        InteractiveRussianText(
                                            text = textToRender,
                                            prefs = prefs.copy(showStressHighlights = prefs.showStressHighlights && showStress),
                                            onWordTap = ::lookupWord,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    } else {
                                        Text(
                                            if (ru) "🎧 Режим аудирования (нажмите озвучку ниже)" else "🎧 盲听模式中（点击下方朗读听句子）",
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (showChinese) {
                                        Text(s.zhText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    RussianSpeakControls(
                                        onSpeakNormal = { tts.speak(s.ruText, prefs.speechRate.toFloat(), false) },
                                        onSpeakSlow = { tts.speak(s.ruText, prefs.speechRate.toFloat(), true) }
                                    )
                                }
                            }
                        }

                        if (art.questions.isNotEmpty()) {
                            item { Text(if (ru) "Проверка понимания" else "阅读理解自测", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                            items(art.questions, key = { it.id }) { q ->
                                val picked = answers[q.id]
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, cardBorder)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(q.promptZh, fontWeight = FontWeight.Bold)
                                        q.optionsZh.forEachIndexed { oIdx, opt ->
                                            val bg = when {
                                                picked == null -> MaterialTheme.colorScheme.background
                                                oIdx == q.correctIndex -> MaterialTheme.colorScheme.primaryContainer
                                                oIdx == picked -> MaterialTheme.colorScheme.errorContainer
                                                else -> MaterialTheme.colorScheme.background.copy(alpha = 0.6f)
                                            }
                                            Surface(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(enabled = picked == null) { answers[q.id] = oIdx },
                                                shape = RoundedCornerShape(12.dp),
                                                color = bg,
                                                border = BorderStroke(1.dp, cardBorder)
                                            ) {
                                                Text(opt, modifier = Modifier.padding(10.dp))
                                            }
                                        }
                                        if (picked != null) {
                                            Text(q.explanationZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }

                activeNews != null -> {
                    val news = activeNews
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = blindListen, onClick = { blindListen = !blindListen }, label = { Text(if (ru) "Аудирование" else "盲听模式") })
                        FilterChip(selected = showStress, onClick = { showStress = !showStress }, label = { Text(if (showStress) (if (ru) "Ударения: вкл" else "红标重音：开") else (if (ru) "Без ударений" else "原汁无重音")) })
                        FilterChip(selected = showChinese, onClick = { showChinese = !showChinese }, label = { Text(if (ru) "Перевод" else "显示译文") })
                    }
                    Text(
                        text = if (ru) "Нажмите на любое русское слово для мгновенного перевода" else "轻点新闻中任意俄语单词即可离线查词并一键收藏",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(news.sentences, key = { it.id }) { s ->
                            val textToRender = if (showStress) {
                                s.stressedRu.ifBlank { s.ruText }
                            } else {
                                RussianTextProcessor.stripStress(s.ruText.ifBlank { s.stressedRu })
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, cardBorder)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (!blindListen) {
                                        InteractiveRussianText(
                                            text = textToRender,
                                            prefs = prefs.copy(showStressHighlights = prefs.showStressHighlights && showStress),
                                            onWordTap = ::lookupWord,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    } else {
                                        Text(if (ru) "🎧 Режим аудирования" else "🎧 盲听模式中", color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (showChinese) {
                                        Text(s.zhText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    RussianSpeakControls(
                                        onSpeakNormal = { tts.speak(s.ruText, prefs.speechRate.toFloat(), false) },
                                        onSpeakSlow = { tts.speak(s.ruText, prefs.speechRate.toFloat(), true) }
                                    )
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }

                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text(if (ru) "Тексты (${dataset.articles.size})" else "分级精读 (${dataset.articles.size})") })
                        FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text(if (ru) "Новости (${dataset.newsItems.size})" else "俄语时事 (${dataset.newsItems.size})") })
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (tab == 0) {
                            items(dataset.articles, key = { it.id }) { art ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedArticle = art },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, cardBorder)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            if (ru) "${art.level} · ~${art.estimatedMinutes} мин" else "${art.level} · ${art.topicZh} · 约 ${art.estimatedMinutes} 分钟",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(art.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(art.titleRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(4.dp))
                                        Text(art.summaryZh, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        } else {
                            items(dataset.newsItems, key = { it.id }) { news ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedNews = news },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, cardBorder)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("${news.publishedDate} · ${news.topicZh}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(news.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(news.titleRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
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
