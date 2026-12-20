package app.pangyi.android.ui.wordbooks

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.WordBook
import app.pangyi.android.core.WordBookItem
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class WordStudyMode(val titleZh: String) {
    FLASHCARD("闪卡背词"),
    QUIZ("四选一测验"),
    WALKMAN("🎧 随身听"),
    SPELLING("⌨ 拼写默写")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordBooksHomeScreen(
    books: List<WordBook>,
    onBack: () -> Unit,
    onOpenBook: (String, WordStudyMode) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("词书中心 · 四模式背词", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(books, key = { it.id }) { book ->
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(book.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(book.titleRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${book.level} · ${book.words.size} 词",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(onClick = { onOpenBook(book.id, WordStudyMode.FLASHCARD) }) {
                                Icon(Icons.Rounded.Style, contentDescription = null)
                                Text(" 闪卡")
                            }
                            FilledTonalButton(onClick = { onOpenBook(book.id, WordStudyMode.QUIZ) }) {
                                Icon(Icons.Rounded.Quiz, contentDescription = null)
                                Text(" 测验")
                            }
                            FilledTonalButton(onClick = { onOpenBook(book.id, WordStudyMode.WALKMAN) }) {
                                Icon(Icons.Rounded.Headphones, contentDescription = null)
                                Text(" 随身听")
                            }
                            FilledTonalButton(onClick = { onOpenBook(book.id, WordStudyMode.SPELLING) }) {
                                Icon(Icons.Rounded.Keyboard, contentDescription = null)
                                Text(" 默写")
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordBookStudyScreen(
    book: WordBook,
    initialMode: WordStudyMode,
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    var mode by remember { mutableStateOf(initialMode) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("${book.titleZh} · ${mode.titleZh}", fontWeight = FontWeight.Bold) },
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WordStudyMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = {
                            tts.stop()
                            mode = m
                        },
                        label = { Text(m.titleZh) }
                    )
                }
            }

            when (mode) {
                WordStudyMode.FLASHCARD -> FlashcardPane(book.words, prefs, prefsRepo, tts)
                WordStudyMode.QUIZ -> WordQuizPane(book.words, prefs, prefsRepo, tts)
                WordStudyMode.WALKMAN -> WalkmanPane(book.words, prefs, tts)
                WordStudyMode.SPELLING -> SpellingPane(book.words, prefs, prefsRepo, tts)
            }
        }
    }
}

@Composable
private fun FlashcardPane(
    words: List<WordBookItem>,
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    tts: RussianTtsManager
) {
    if (words.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    var index by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val word = words[index % words.size]
    val savedLemmas = remember(prefs.savedVocab) { prefs.savedVocab.map { it.lemma }.toSet() }
    val isSaved = word.lemma in savedLemmas

    val cardScale by animateFloatAsState(
        targetValue = if (revealed) 1.01f else 0.985f,
        animationSpec = tween(durationMillis = 180),
        label = "flashcardScale"
    )

    LaunchedEffect(index) {
        if (prefs.autoSpeakOnFlip) {
            tts.speak(word.lemma, prefs.speechRate.toFloat(), false)
        }
    }

    LinearProgressIndicator(
        progress = { ((index % words.size) + 1f) / words.size },
        modifier = Modifier.fillMaxWidth()
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("进度：${(index % words.size) + 1} / ${words.size}", style = MaterialTheme.typography.labelLarge)
        IconButton(onClick = {
            haptic.pangyiConfirm(prefs.hapticsEnabled)
            scope.launch {
                prefsRepo.toggleSaveVocab(
                    Lexeme(word.id, word.lemma, word.stressed, word.meaningZh),
                    LocalDate.now().toEpochDay()
                )
            }
        }) {
            Icon(
                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = "收藏生词",
                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clickable {
                haptic.pangyiTap(prefs.hapticsEnabled)
                revealed = !revealed
            },
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(word.posZh, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            StressedRussianText(
                text = word.stressed.ifBlank { word.lemma },
                prefs = prefs,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
            )
            RussianSpeakControls(
                onSpeakNormal = {
                    haptic.pangyiTap(prefs.hapticsEnabled)
                    tts.speak(word.lemma, prefs.speechRate.toFloat(), false)
                },
                onSpeakSlow = {
                    haptic.pangyiTap(prefs.hapticsEnabled)
                    tts.speak(word.lemma, prefs.speechRate.toFloat(), true)
                }
            )

            if (revealed) {
                Text(word.meaningZh, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                if (word.exampleRu.isNotBlank()) {
                    StressedRussianText(text = word.exampleRu, prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                    Text(word.exampleZh, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text("点击卡片翻面查看释义与例句", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = {
                haptic.pangyiTap(prefs.hapticsEnabled)
                scope.launch {
                    val today = LocalDate.now().toEpochDay()
                    if (!isSaved) {
                        prefsRepo.toggleSaveVocab(
                            Lexeme(word.id, word.lemma, word.stressed, word.meaningZh),
                            today
                        )
                    }
                    prefsRepo.recordStudyActivity(today, 1)
                }
                revealed = false
                index++
            },
            modifier = Modifier.weight(1f)
        ) { Text("不认识·入生词本") }

        Button(
            onClick = {
                haptic.pangyiConfirm(prefs.hapticsEnabled)
                scope.launch { prefsRepo.recordStudyActivity(LocalDate.now().toEpochDay(), 1) }
                revealed = false
                index++
            },
            modifier = Modifier.weight(1f)
        ) { Text("认识 · 下一个") }
    }
}

@Composable
private fun WordQuizPane(
    words: List<WordBookItem>,
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    tts: RussianTtsManager
) {
    if (words.size < 4) return
    val haptic = LocalHapticFeedback.current
    var pool by remember { mutableStateOf(words.shuffled()) }
    var wrongPool by remember { mutableStateOf<List<WordBookItem>>(emptyList()) }
    var idx by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    if (idx >= pool.size) {
        ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("本轮词书测验完成", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("答对 $score / ${pool.size} · 错词 ${wrongPool.size} 个", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (wrongPool.isNotEmpty()) {
                        Button(onClick = {
                            pool = wrongPool.distinctBy { it.id }
                            wrongPool = emptyList()
                            idx = 0
                            score = 0
                            selected = null
                        }) { Text("只练错词 (${wrongPool.size})") }
                    }
                    OutlinedButton(onClick = {
                        pool = words.shuffled()
                        wrongPool = emptyList()
                        idx = 0
                        score = 0
                        selected = null
                    }) { Text("重测整本") }
                }
            }
        }
        return
    }

    val target = pool[idx]
    val options = remember(idx, pool) {
        val distractors = words.filter { it.id != target.id }.shuffled().take(3)
        (listOf(target) + distractors).shuffled()
    }
    val correctIdx = options.indexOfFirst { it.id == target.id }

    LinearProgressIndicator(progress = { (idx + 1f) / pool.size }, modifier = Modifier.fillMaxWidth())
    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StressedRussianText(
                text = target.stressed.ifBlank { target.lemma },
                prefs = prefs,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
            RussianSpeakControls(
                onSpeakNormal = { tts.speak(target.lemma, prefs.speechRate.toFloat(), false) },
                onSpeakSlow = { tts.speak(target.lemma, prefs.speechRate.toFloat(), true) }
            )
        }
    }

    options.forEachIndexed { oIdx, opt ->
        val answered = selected != null
        val bg = when {
            !answered -> MaterialTheme.colorScheme.surfaceVariant
            oIdx == correctIdx -> MaterialTheme.colorScheme.primaryContainer
            oIdx == selected -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        }
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !answered) {
                    selected = oIdx
                    if (oIdx == correctIdx) {
                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                        score++
                    } else {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        wrongPool = wrongPool + target
                    }
                    scope.launch { prefsRepo.recordStudyActivity(LocalDate.now().toEpochDay(), 1) }
                },
            colors = CardDefaults.cardColors(containerColor = bg),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(opt.meaningZh, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
        }
    }

    if (selected != null) {
        Button(onClick = { selected = null; idx++ }, modifier = Modifier.fillMaxWidth()) {
            Text(if (idx + 1 < pool.size) "下一题" else "查看结果")
        }
    }
}

@Composable
private fun WalkmanPane(
    words: List<WordBookItem>,
    prefs: AppPreferences,
    tts: RussianTtsManager
) {
    if (words.isEmpty()) return
    var playing by remember { mutableStateOf(false) }
    var slowMode by remember { mutableStateOf(false) }
    var idx by remember { mutableIntStateOf(0) }
    val word = words[idx % words.size]

    LaunchedEffect(playing, idx, slowMode) {
        if (playing) {
            tts.speak(word.lemma, prefs.speechRate.toFloat(), slowMode)
            delay(if (slowMode) 3200L else 2400L)
            if (playing) idx = (idx + 1) % words.size
        }
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("🎧 随身听磨耳朵 · ${idx + 1}/${words.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            StressedRussianText(
                text = word.stressed.ifBlank { word.lemma },
                prefs = prefs,
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(word.meaningZh, style = MaterialTheme.typography.titleLarge)
            if (word.exampleRu.isNotBlank()) {
                StressedRussianText(text = word.exampleRu, prefs = prefs, style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = {
                    playing = !playing
                    if (!playing) tts.stop()
                }) {
                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                    Text(if (playing) " 暂停连播" else " 开始连播")
                }
                FilterChip(
                    selected = slowMode,
                    onClick = { slowMode = !slowMode },
                    label = { Text("0.7× 慢速") }
                )
            }
        }
    }
}

@Composable
private fun SpellingPane(
    words: List<WordBookItem>,
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    tts: RussianTtsManager
) {
    if (words.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    var idx by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    val word = words[idx % words.size]
    val quickKeys = listOf("ё", "й", "ь", "ъ", "щ", "ч", "ш", "ж", "ы", "э", "ю", "я")

    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("听发音并根据中文释义拼写俄语单词", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(word.meaningZh, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            RussianSpeakControls(
                onSpeakNormal = { tts.speak(word.lemma, prefs.speechRate.toFloat(), false) },
                onSpeakSlow = { tts.speak(word.lemma, prefs.speechRate.toFloat(), true) }
            )
            OutlinedTextField(
                value = input,
                onValueChange = { input = it; checked = null },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("输入俄语拼写…") },
                singleLine = true
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickKeys.forEach { key ->
                    AssistChip(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        input += key
                    }, label = { Text(key, fontWeight = FontWeight.Bold) })
                }
            }

            checked?.let { ok ->
                Text(
                    text = if (ok) "拼写完全正确！标准重音：${word.stressed}" else "正确拼写：${word.stressed}",
                    color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val expected = RussianTextProcessor.normalizedSearchKey(word.lemma)
                        val actual = RussianTextProcessor.normalizedSearchKey(input)
                        val ok = expected == actual
                        checked = ok
                        if (ok) haptic.pangyiConfirm(prefs.hapticsEnabled) else haptic.pangyiTap(prefs.hapticsEnabled)
                        scope.launch { prefsRepo.recordStudyActivity(LocalDate.now().toEpochDay(), 1) }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("校验拼写") }

                OutlinedButton(
                    onClick = {
                        idx = (idx + 1) % words.size
                        input = ""
                        checked = null
                        tts.speak(words[idx].lemma, prefs.speechRate.toFloat(), false)
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("下一个词") }
            }
        }
    }
}
