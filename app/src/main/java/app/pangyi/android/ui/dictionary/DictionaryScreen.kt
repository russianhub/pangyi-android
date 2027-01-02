package app.pangyi.android.ui.dictionary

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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.LexiconStatus
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
import app.pangyi.android.ui.theme.PangyiPosAdj
import app.pangyi.android.ui.theme.PangyiPosAdv
import app.pangyi.android.ui.theme.PangyiPosInterj
import app.pangyi.android.ui.theme.PangyiPosNoun
import app.pangyi.android.ui.theme.PangyiPosOther
import app.pangyi.android.ui.theme.PangyiPosVerb
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private fun extractPosTagAndTint(gloss: String): Pair<String, Color>? {
    val g = gloss.trim()
    return when {
        g.startsWith("名词") -> "名词" to PangyiPosNoun
        g.startsWith("动词") -> "动词" to PangyiPosVerb
        g.startsWith("形容词") -> "形容词" to PangyiPosAdj
        g.startsWith("副词") -> "副词" to PangyiPosAdv
        g.startsWith("感叹词") -> "感叹词" to PangyiPosInterj
        g.startsWith("代词") -> "代词" to PangyiPosOther
        g.startsWith("前置词") || g.startsWith("介词") -> "前置词" to PangyiPosOther
        g.startsWith("连词") -> "连词" to PangyiPosOther
        else -> null
    }
}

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
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf<List<Lexeme>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var selectedLexeme by remember { mutableStateOf<Lexeme?>(null) }
    val scope = rememberCoroutineScope()
    val savedIds = remember(prefs.savedVocab) { prefs.savedVocab.map { it.lemma }.toSet() }

    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(120)
        searching = true
        results = lexiconStore.search(q, maxResults = 40)
        searching = false
        if (results.isNotEmpty()) {
            prefsRepo.addRecentSearch(q)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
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
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                placeholder = { Text("查单词，输入俄语、变格或中文") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            query = ""
                        }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "清空")
                        }
                    }
                },
                singleLine = true
            )

            Spacer(Modifier.height(10.dp))

            if (query.isBlank()) {
                if (prefs.recentSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "最近查询",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            scope.launch { prefsRepo.clearRecentSearches() }
                        }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                            Text(" 清空")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        prefs.recentSearches.forEach { item ->
                            SuggestionChip(
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    query = item
                                },
                                label = { Text(item) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Text(
                    text = "热搜示例",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("привет", "замок", "университет", "шиншилла", "你好", "自由").forEach { sample ->
                        SuggestionChip(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                query = sample
                            },
                            label = { Text(sample) }
                        )
                    }
                }
            } else if (searching) {
                Text("检索中…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (results.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Text(
                        text = "未找到与「$query」匹配的词条",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Text(
                    text = "共命中 ${results.size} 条离线结果",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results, key = { it.id }) { item ->
                        val isSaved = item.lemma in savedIds
                        val stressed = item.stress.ifBlank { item.lemma }
                        val posBadge = remember(item.gloss) { extractPosTagAndTint(item.gloss) }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    selectedLexeme = item
                                },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(15.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StressedRussianText(
                                            text = stressed,
                                            prefs = prefs,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        if (posBadge != null) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = posBadge.second.copy(alpha = 0.12f)
                                            ) {
                                                Text(
                                                    text = posBadge.first,
                                                    color = posBadge.second,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        ExportUtils.copyText(
                                            context,
                                            item.lemma,
                                            "$stressed — ${item.gloss}",
                                            ru = prefs.usesRussianUi
                                        )
                                    }) {
                                        Icon(
                                            Icons.Rounded.ContentCopy,
                                            contentDescription = if (prefs.usesRussianUi) "Копировать слово" else "复制带重音词条"
                                        )
                                    }
                                    IconButton(onClick = {
                                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                                        scope.launch {
                                            val today = LocalDate.now().toEpochDay()
                                            prefsRepo.toggleSaveVocab(item, today)
                                            prefsRepo.recordStudyActivity(today, 1)
                                        }
                                    }) {
                                        Icon(
                                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = if (prefs.usesRussianUi) "В словарь" else "收藏生词",
                                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(
                                    text = item.gloss,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = item.source,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (item.examples.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.background
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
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
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                RussianSpeakControls(
                                    onSpeakNormal = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        tts.speak(item.lemma, prefs.speechRate.toFloat(), false)
                                    },
                                    onSpeakSlow = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        tts.speak(item.lemma, prefs.speechRate.toFloat(), true)
                                    }
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    selectedLexeme?.let { lex ->
        ProDictionaryDetailSheet(
            lexeme = lex,
            prefs = prefs,
            isSaved = lex.lemma in savedIds,
            tts = tts,
            onToggleSave = {
                scope.launch {
                    val today = LocalDate.now().toEpochDay()
                    prefsRepo.toggleSaveVocab(lex, today)
                    prefsRepo.recordStudyActivity(today, 1)
                }
            },
            onDismiss = { selectedLexeme = null }
        )
    }
}
