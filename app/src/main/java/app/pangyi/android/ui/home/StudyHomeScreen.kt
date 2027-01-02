package app.pangyi.android.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.DailyStudySpotlight
import app.pangyi.android.core.EbbinghausEngine
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.LexiconStatus
import app.pangyi.android.core.OfflineDataRepository
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.dictionary.ProDictionaryDetailSheet
import app.pangyi.android.ui.dictionary.parsePosBadge
import kotlinx.coroutines.delay
import app.pangyi.android.core.StudyArenaFallbackBuilder
import app.pangyi.android.core.TransSiberianStation
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.theme.PangyiArenaEnd
import app.pangyi.android.ui.theme.PangyiArenaStart
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
import app.pangyi.android.ui.theme.PangyiHeroEndDark
import app.pangyi.android.ui.theme.PangyiHeroEndLight
import app.pangyi.android.ui.theme.PangyiHeroStartDark
import app.pangyi.android.ui.theme.PangyiHeroStartLight
import app.pangyi.android.ui.theme.PangyiPosNoun
import app.pangyi.android.ui.theme.PangyiPosVerb
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 1:1 visual & structural parity with iOS `App/StudyHome.swift`:
 * - Blue-teal brand hero gradient header (`#2459E0` -> `#0594A3`)
 * - Crisp white pinned search capsule (`查单词，输入俄语、变格或中文` + `RU ⇄ ZH` badge)
 * - 4 white hero shortcuts (`翻译`, `听读`, `阅读`, `全部功能`)
 * - Clean curated `今日一词 · 离线精讲` (`DailyStudySpotlight`)
 * - Dark-navy `西伯利亚自习风云榜` railway banner
 * - Clean iOS grouped white cards on `#F2F2F7` canvas
 */
@Composable
fun StudyHomeScreen(
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    offlineRepo: OfflineDataRepository,
    lexiconStore: SQLiteLexiconStore,
    lexiconStatus: LexiconStatus,
    tts: RussianTtsManager,
    onOpenDictionary: (String) -> Unit,
    onOpenTranslate: () -> Unit,
    onOpenListening: () -> Unit,
    onOpenReading: () -> Unit,
    onOpenAlphabet: () -> Unit,
    onOpenWordBooks: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenLearnTab: () -> Unit,
    onOpenReviewTab: () -> Unit,
    onOpenAccountRanking: () -> Unit = {},
    onOpenProMembership: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var inlineResults by remember { mutableStateOf<List<Lexeme>>(emptyList()) }
    var selectedInlineLexeme by remember { mutableStateOf<Lexeme?>(null) }
    var spotlightOffset by remember { mutableIntStateOf(0) }
    var showMnemonicSheet by remember { mutableStateOf(false) }
    var morphologyTarget by remember { mutableStateOf<Lexeme?>(null) }
    var showEngineManager by remember { mutableStateOf(false) }
    val quickTools = remember(prefs.quickLookupToolsJson) {
        app.pangyi.android.core.QuickLookupEngineStore.decode(prefs.quickLookupToolsJson)
    }
    val savedLemmas = remember(prefs.savedVocab) { prefs.savedVocab.map { it.lemma }.toSet() }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            inlineResults = emptyList()
            return@LaunchedEffect
        }
        delay(120)
        inlineResults = lexiconStore.search(q, maxResults = 12)
    }

    LaunchedEffect(selectedInlineLexeme?.id) {
        val current = selectedInlineLexeme ?: return@LaunchedEffect
        if (current.forms.isEmpty()) {
            val hydrated = lexiconStore.hydrateForms(current)
            if (hydrated.forms.isNotEmpty() && selectedInlineLexeme?.id == current.id) {
                selectedInlineLexeme = hydrated
            }
        }
    }

    val ru = prefs.usesRussianUi
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight

    val dailyWord = remember(spotlightOffset) {
        DailyStudySpotlight.wordOfDay(LocalDate.now(), offset = spotlightOffset)
    }
    val isDailySaved = remember(prefs.savedVocab, dailyWord.id) {
        prefs.savedVocab.any { it.id == dailyWord.id || it.lemma == dailyWord.plainRussian }
    }
    val stats = remember(prefs.savedVocab, prefs.studyHeatmap) {
        EbbinghausEngine.computeDashboardStats(prefs.savedVocab, prefs.studyHeatmap)
    }
    val currentStation = remember(prefs.focusTotalSeconds) {
        TransSiberianStation.forTotalSeconds(prefs.focusTotalSeconds)
    }

    val heroGradient = Brush.linearGradient(
        colors = if (isDark) listOf(PangyiHeroStartDark, PangyiHeroEndDark)
        else listOf(PangyiHeroStartLight, PangyiHeroEndLight)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        // MARK: - iOS Signature Blue-Teal Hero Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroGradient)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (ru) "Pangyi Русский" else "旁译俄语",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (lexiconStatus.ruZhReady) {
                                "离线词库就绪 · ${lexiconStatus.totalOfflineEntries} 词"
                            } else {
                                "离线精编词库就绪 · ${lexiconStatus.coreFallbackCount} 词"
                            },
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.clickable {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            onOpenAccountRanking()
                        }
                    ) {
                        Text(
                            text = "${currentStation.emoji} ${if (prefs.isCloudLoggedIn) prefs.cloudDisplayName.ifBlank { prefs.cloudUsername } else if (ru) "Войти" else "登录"}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Crisp White Rounded Search Capsule (matches iOS StudyHome search bar)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) Color(0xFF1C1C1E) else Color.White,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = if (ru) "Поиск слов (RU / ZH)..." else "查单词，输入俄语、变格或中文",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 15.sp
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    onOpenDictionary(query.trim())
                                }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (query.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.clickable {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                onOpenDictionary(query.trim())
                            }
                        ) {
                            Text(
                                text = if (query.isNotBlank()) (if (ru) "Поиск" else "查词") else "RU ⇄ ZH",
                                color = if (query.isNotBlank()) Color.White else MaterialTheme.colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // 4 White Hero Shortcuts (matching iOS StudyHome: 翻译 / 听读 / 阅读 / 全部功能)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    HeroShortcutItem(
                        icon = Icons.Rounded.Translate,
                        label = if (ru) "Перевод" else "翻译",
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            onOpenTranslate()
                        }
                    )
                    HeroShortcutItem(
                        icon = Icons.Rounded.Headphones,
                        label = if (ru) "Аудио" else "听读",
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            onOpenListening()
                        }
                    )
                    HeroShortcutItem(
                        icon = Icons.Rounded.MenuBook,
                        label = if (ru) "Чтение" else "阅读",
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            onOpenReading()
                        }
                    )
                    HeroShortcutItem(
                        icon = Icons.Rounded.GridView,
                        label = if (ru) "Модули" else "全部功能",
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            onOpenLearnTab()
                        }
                    )
                }
            }
        }

        // MARK: - Grouped Content Body
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1:1 iOS PR #46 6-Card Quick Lookup Dock
            app.pangyi.android.ui.dictionary.QuickLookupDockGrid(
                tools = quickTools,
                ru = ru,
                isDark = isDark,
                onToolClick = { tool ->
                    haptic.pangyiTap(prefs.hapticsEnabled)
                    val activeWord = query.trim().ifEmpty { dailyWord.plainRussian }
                    when (tool.kind) {
                        app.pangyi.android.core.QuickLookupToolKind.MNEMONIC -> {
                            showMnemonicSheet = true
                        }
                        app.pangyi.android.core.QuickLookupToolKind.MORPHOLOGY -> {
                            scope.launch {
                                val baseLex = inlineResults.firstOrNull()
                                    ?: Lexeme(
                                        id = dailyWord.id,
                                        lemma = activeWord,
                                        stress = if (query.trim().isEmpty()) dailyWord.russianStressed else activeWord,
                                        gloss = if (query.trim().isEmpty()) dailyWord.meaningZh else ""
                                    )
                                morphologyTarget = lexiconStore.hydrateForms(baseLex)
                            }
                        }
                        app.pangyi.android.core.QuickLookupToolKind.WEB -> {
                            app.pangyi.android.ui.dictionary.launchQuickLookupWebUrl(context, tool, activeWord, ru = ru)
                        }
                        app.pangyi.android.core.QuickLookupToolKind.SETTINGS -> {
                            showEngineManager = true
                        }
                    }
                }
            )

            // iOS Zero-Jump Inline Search Results right on StudyHome
            if (query.trim().isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (inlineResults.isEmpty()) {
                            if (ru) "Не найдено: «${query.trim()}»" else "未找到与「${query.trim()}」匹配的词条"
                        } else {
                            if (ru) "Офлайн-результаты (${inlineResults.size})" else "即时离线结果（${inlineResults.size} 条）"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (ru) "Полный словарь ›" else "进入完整词典 ›",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            onOpenDictionary(query.trim())
                        }
                    )
                }
                inlineResults.forEach { lex ->
                    val posBadge = remember(lex.gloss) { parsePosBadge(lex.gloss) }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                selectedInlineLexeme = lex
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StressedRussianText(
                                        text = lex.stress.ifBlank { lex.lemma },
                                        prefs = prefs,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    if (posBadge != null) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = posBadge.second.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = posBadge.first,
                                                color = posBadge.second,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = lex.gloss,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                            IconButton(onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(lex.lemma, prefs.speechRate.toFloat(), false)
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = if (ru) "Озвучить" else "朗读",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            if (prefs.recentSearches.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    prefs.recentSearches.take(6).forEach { recent ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.clickable {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                onOpenDictionary(recent)
                            }
                        ) {
                            Text(
                                text = recent,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // MARK: - Curated Daily Word Card (`今日一词 · 离线精讲`, matching iOS DailyStudySpotlight)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (ru) "Слово дня · Офлайн-разбор" else "今日一词 · 离线精讲",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PangyiPosNoun.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = dailyWord.level,
                                    color = PangyiPosNoun,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PangyiPosVerb.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = dailyWord.posTag,
                                    color = PangyiPosVerb,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch {
                                        prefsRepo.toggleSaveVocab(
                                            Lexeme(
                                                id = dailyWord.id,
                                                lemma = dailyWord.plainRussian,
                                                stress = dailyWord.russianStressed,
                                                gloss = dailyWord.meaningZh,
                                                source = "今日一词"
                                            ),
                                            LocalDate.now().toEpochDay()
                                        )
                                    }
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (isDailySaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = if (ru) "В избранное" else "收藏生词",
                                    tint = if (isDailySaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    spotlightOffset++
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = if (ru) "Другое слово" else "换一词",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StressedRussianText(
                                text = dailyWord.russianStressed,
                                prefs = prefs,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = dailyWord.meaningZh,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .clickable {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    tts.speak(dailyWord.plainRussian, prefs.speechRate.toFloat(), false)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = if (ru) "Озвучить" else "朗读",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Example box
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(dailyWord.plainExample, prefs.speechRate.toFloat(), false)
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StressedRussianText(
                                text = dailyWord.exampleRuStressed,
                                prefs = prefs,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = dailyWord.exampleZh,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "💡 ${dailyWord.memoryTipZh}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // MARK: - Dark-Navy Trans-Siberian Study Arena Banner (exact iOS StudyHome style)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(PangyiArenaStart, PangyiArenaEnd)))
                    .clickable {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenAccountRanking()
                    }
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(currentStation.emoji, fontSize = 22.sp)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (ru) "Транссиб · Рейтинг учёбы" else "西伯利亚自习风云榜",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (ru) {
                                    "${currentStation.nameRu} · Сегодня ${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds, ru = true)}"
                                } else {
                                    "${currentStation.nameZh} · 今日专注 ${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds)}"
                                },
                                color = Color.White.copy(alpha = 0.82f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f)
                    )
                }
            }

            // MARK: - Core Learning Entries (Clean White iOS Grouped Cards)
            Text(
                text = if (ru) "Основные разделы" else "核心学习",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeModuleCard(
                    title = if (ru) "Алфавит (33)" else "俄语 33 字母",
                    subtitle = if (ru) "Печатный/пропись · прописи" else "印刷/手写对照 · 描红",
                    icon = Icons.Rounded.Spellcheck,
                    tint = Color(0xFF2459E0),
                    border = cardBorder,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenAlphabet()
                    }
                )
                HomeModuleCard(
                    title = if (ru) "Повторение SRS" else "艾宾浩斯复习",
                    subtitle = if (ru) "К повтору: ${stats.dueTodayCount} · Серия ${stats.streakDays} дн." else "待复习 ${stats.dueTodayCount} 词 · 连续 ${stats.streakDays} 天",
                    icon = Icons.Rounded.AutoStories,
                    tint = MaterialTheme.colorScheme.primary,
                    border = cardBorder,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenReviewTab()
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HomeModuleCard(
                    title = if (ru) "Словари (4 режима)" else "四模式背词书",
                    subtitle = if (ru) "${offlineRepo.wordBooks.books.size} наборов · Аудио / Диктант" else "${offlineRepo.wordBooks.books.size} 套词书 · 随身听/拼写",
                    icon = Icons.Rounded.MenuBook,
                    tint = Color(0xFF0594A3),
                    border = cardBorder,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenWordBooks()
                    }
                )
                HomeModuleCard(
                    title = if (ru) "Экзамены / ТРКИ" else "高考 / 专四真题",
                    subtitle = if (ru) "${offlineRepo.exams.questions.size} заданий · Ошибки" else "${offlineRepo.exams.questions.size} 道真题 · 错题本",
                    icon = Icons.Rounded.GridView,
                    tint = Color(0xFF7D47DB),
                    border = cardBorder,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenExams()
                    }
                )
            }

            Spacer(Modifier.height(14.dp))
        }
    }

    selectedInlineLexeme?.let { lex ->
        ProDictionaryDetailSheet(
            lexeme = lex,
            prefs = prefs,
            isSaved = lex.lemma in savedLemmas,
            tts = tts,
            onToggleSave = {
                scope.launch {
                    val today = LocalDate.now().toEpochDay()
                    prefsRepo.toggleSaveVocab(lex, today)
                    prefsRepo.recordStudyActivity(today, 1)
                }
            },
            onDismiss = { selectedInlineLexeme = null }
        )
    }

    if (showMnemonicSheet) {
        val activeWord = query.trim().ifEmpty { dailyWord.plainRussian }
        val activeGloss = inlineResults.firstOrNull()?.gloss
            ?: if (query.trim().isEmpty()) dailyWord.meaningZh else ""
        app.pangyi.android.ui.dictionary.MnemonicCardSheet(
            word = activeWord,
            gloss = activeGloss,
            ru = ru,
            tts = tts,
            onDismiss = { showMnemonicSheet = false }
        )
    }

    morphologyTarget?.let { target ->
        app.pangyi.android.ui.dictionary.UniversalMorphologySheet(
            lexeme = target,
            prefs = prefs,
            isDark = isDark,
            tts = tts,
            onDismiss = { morphologyTarget = null }
        )
    }

    if (showEngineManager) {
        app.pangyi.android.ui.dictionary.QuickLookupEngineManagerSheet(
            tools = quickTools,
            prefs = prefs,
            onSaveTools = { updated ->
                scope.launch {
                    prefsRepo.updateQuickLookupToolsJson(
                        app.pangyi.android.core.QuickLookupEngineStore.encode(updated)
                    )
                }
            },
            onOpenProMembership = onOpenProMembership,
            onDismiss = { showEngineManager = false }
        )
    }
}

@Composable
private fun HeroShortcutItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.2f),
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun HomeModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    border: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = tint.copy(alpha = 0.12f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
