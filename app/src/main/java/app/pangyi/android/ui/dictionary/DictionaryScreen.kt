package app.pangyi.android.ui.dictionary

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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.LexiconStatus
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictionaryScreen(
    initialQuery: String,
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    lexiconStore: SQLiteLexiconStore,
    lexiconStatus: LexiconStatus,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf<List<Lexeme>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val savedIds = remember(prefs.savedVocab) { prefs.savedVocab.map { it.lemma }.toSet() }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(120)
        searching = true
        results = lexiconStore.search(q, maxResults = 35)
        searching = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("离线专业词典", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (lexiconStatus.ruZhReady) {
                                "俄汉 ${lexiconStatus.ruZhEntryCount} · 汉俄 ${lexiconStatus.zhRuEntryCount}"
                            } else {
                                "内置核心词库 ${lexiconStatus.coreFallbackCount} 词"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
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
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("查俄语原形/变格变位，或查中文释义…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "清空")
                        }
                    }
                },
                singleLine = true
            )

            Spacer(Modifier.height(10.dp))

            if (query.isBlank()) {
                Text(
                    text = "热搜示例（点击即查）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("привет", "замок", "университет", "你好").forEach { sample ->
                        SuggestionChip(
                            onClick = { query = sample },
                            label = { Text(sample) }
                        )
                    }
                }
            } else if (searching) {
                Text("检索中…", style = MaterialTheme.typography.bodyMedium)
            } else if (results.isEmpty()) {
                Text("未找到与「$query」匹配的词条", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results, key = { it.id }) { item ->
                        val isSaved = item.lemma in savedIds
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StressedRussianText(
                                        text = item.stress.ifBlank { item.lemma },
                                        prefs = prefs,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    IconButton(onClick = {
                                        scope.launch {
                                            val today = LocalDate.now().toEpochDay()
                                            prefsRepo.toggleSaveVocab(item, today)
                                            prefsRepo.recordStudyActivity(today, 1)
                                        }
                                    }) {
                                        Icon(
                                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = "收藏生词",
                                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(item.gloss, style = MaterialTheme.typography.bodyLarge)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = item.source,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (item.examples.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    item.examples.take(2).forEach { ex ->
                                        StressedRussianText(
                                            text = "• ${ex.ru}",
                                            prefs = prefs,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        if (ex.zh.isNotBlank()) {
                                            Text(
                                                text = "  ${ex.zh}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))
                                RussianSpeakControls(
                                    onSpeakNormal = { tts.speak(item.lemma, prefs.speechRate.toFloat(), false) },
                                    onSpeakSlow = { tts.speak(item.lemma, prefs.speechRate.toFloat(), true) }
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}
