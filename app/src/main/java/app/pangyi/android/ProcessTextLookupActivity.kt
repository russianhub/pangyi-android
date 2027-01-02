package app.pangyi.android

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.OfflineDataRepository
import app.pangyi.android.core.RussianStressAnnotator
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.theme.PangyiTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Android-exclusive system-wide text lookup & sentence stress annotator.
 * Supports BOTH:
 * 1) ACTION_PROCESS_TEXT (highlight word/sentence in any app -> "旁译查词")
 * 2) ACTION_SEND text/plain (share text from WeChat/Telegram/Chrome -> instant offline lookup + stress mark)
 */
class ProcessTextLookupActivity : ComponentActivity() {
    companion object {
        private const val MAX_LOOKUP_CHARS = 600
    }

    private lateinit var prefsRepo: AppPreferencesRepository
    private lateinit var offlineRepo: OfflineDataRepository
    private lateinit var lexiconStore: SQLiteLexiconStore
    private lateinit var stressAnnotator: RussianStressAnnotator
    private lateinit var tts: RussianTtsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val incomingText = when (intent?.action) {
            Intent.ACTION_PROCESS_TEXT -> intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            Intent.ACTION_SEND -> intent?.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        }?.trim().orEmpty()
        val wasTruncated = incomingText.length > MAX_LOOKUP_CHARS
        val rawText = incomingText.take(MAX_LOOKUP_CHARS).trim()

        prefsRepo = AppPreferencesRepository(applicationContext)
        offlineRepo = OfflineDataRepository(applicationContext)
        lexiconStore = SQLiteLexiconStore(applicationContext) { offlineRepo.coreLexicon.entries }
        stressAnnotator = RussianStressAnnotator(lexiconStore, offlineRepo)
        tts = RussianTtsManager(applicationContext)

        val isMultiWordRussian = RussianTextProcessor.containsCyrillic(rawText) &&
            rawText.split(Regex("\\s+")).count { it.isNotBlank() } >= 2

        setContent {
            val context = LocalContext.current
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = AppPreferences())
            val ru = prefs.usesRussianUi
            var results by remember { mutableStateOf<List<Lexeme>>(emptyList()) }
            var annotatedSentence by remember { mutableStateOf("") }
            var annotatedCount by remember { mutableStateOf(0) }
            var loading by remember { mutableStateOf(rawText.isNotBlank()) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(rawText) {
                if (rawText.isBlank()) {
                    loading = false
                    return@LaunchedEffect
                }
                loading = true
                if (isMultiWordRussian) {
                    val (res, cnt) = stressAnnotator.annotateParagraph(rawText)
                    annotatedSentence = res
                    annotatedCount = cnt
                    val words = Regex("[А-Яа-яЁё]+").findAll(rawText).map { it.value }.distinct().take(6).toList()
                    results = words.mapNotNull { w -> lexiconStore.search(w, 1).firstOrNull() }
                } else {
                    results = lexiconStore.search(rawText, maxResults = 8)
                }
                loading = false
            }

            PangyiTheme(prefs = prefs) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.background,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    rawText.isBlank() -> if (ru) "Быстрый поиск Pangyi" else "旁译划词查词"
                                    isMultiWordRussian -> if (ru) "Pangyi · Ударения в предложении" else "旁译划词 · 整句标重音"
                                    else -> if (ru) "Pangyi · $rawText" else "旁译划词 · $rawText"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.Rounded.Close, contentDescription = if (ru) "Закрыть" else "关闭")
                            }
                        }

                        HorizontalDivider()
                        Spacer(Modifier.height(10.dp))

                        if (rawText.isBlank()) {
                            Text(
                                if (ru) "Выделите русское или китайское слово для офлайн-поиска."
                                else "请选中俄语或中文词句后使用「旁译划词」。",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else if (loading) {
                            Text(
                                if (ru) "Офлайн-поиск по базе 210K+ слов…" else "正在离线检索 21 万+ 词库…",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (wasTruncated) {
                                    item {
                                        Text(
                                            text = if (ru) "Текст сокращён до первых $MAX_LOOKUP_CHARS символов для быстрого разбора."
                                            else "选段较长，已自动截取前 $MAX_LOOKUP_CHARS 字进行极速离线标音与检索。",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (isMultiWordRussian && annotatedSentence.isNotBlank()) {
                                    item {
                                        Card(
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                            )
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = if (ru) "Отмечено ударений: $annotatedCount" else "自动标红 $annotatedCount 处重音",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                StressedRussianText(
                                                    text = annotatedSentence,
                                                    prefs = prefs,
                                                    style = MaterialTheme.typography.titleMedium
                                                )
                                                RussianSpeakControls(
                                                    onSpeakNormal = { tts.speak(annotatedSentence, prefs.speechRate.toFloat(), false) },
                                                    onSpeakSlow = { tts.speak(annotatedSentence, prefs.speechRate.toFloat(), true) }
                                                )
                                                FilledTonalButton(onClick = {
                                                    ExportUtils.copyText(
                                                        context,
                                                        if (ru) "Русский с ударениями" else "带重音俄语",
                                                        annotatedSentence,
                                                        ru = ru
                                                    )
                                                }) {
                                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                                    Text(if (ru) " Копировать с ударениями" else " 复制带重音")
                                                }
                                            }
                                        }
                                    }
                                }

                                if (results.isEmpty() && !isMultiWordRussian) {
                                    item {
                                        Text(
                                            if (ru) "В офлайн-словаре не найдено «$rawText»" else "未在离线词库中找到「$rawText」",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                } else {
                                    items(results) { item ->
                                        val isSaved = prefs.savedVocab.any { it.lemma.equals(item.lemma, ignoreCase = true) }
                                        Card(
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surface
                                            )
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        StressedRussianText(
                                                            text = item.stress.ifBlank { item.lemma },
                                                            prefs = prefs,
                                                            style = MaterialTheme.typography.titleLarge
                                                        )
                                                    }
                                                    IconButton(onClick = {
                                                        val willSave = !isSaved
                                                        scope.launch {
                                                            prefsRepo.toggleSaveVocab(item, LocalDate.now().toEpochDay())
                                                        }
                                                        Toast.makeText(
                                                            context,
                                                            when {
                                                                willSave && ru -> "Добавлено в избранное"
                                                                willSave -> "已加入生词本"
                                                                ru -> "Удалено из избранного"
                                                                else -> "已移出生词本"
                                                            },
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }) {
                                                        Icon(
                                                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkAdd,
                                                            contentDescription = if (ru) "Избранное" else "加入生词本",
                                                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Text(item.gloss, style = MaterialTheme.typography.bodyMedium)
                                                Spacer(Modifier.height(6.dp))
                                                RussianSpeakControls(
                                                    onSpeakNormal = { tts.speak(item.lemma, prefs.speechRate.toFloat(), false) },
                                                    onSpeakSlow = { tts.speak(item.lemma, prefs.speechRate.toFloat(), true) }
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
    }

    override fun onDestroy() {
        tts.shutdown()
        lexiconStore.close()
        super.onDestroy()
    }
}
