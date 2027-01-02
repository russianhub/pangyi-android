package app.pangyi.android.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.OfflineDataRepository
import app.pangyi.android.core.RussianStressAnnotator
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.core.StudyArenaClient
import app.pangyi.android.ui.account.AccountAndRankingScreen
import app.pangyi.android.ui.alphabet.AlphabetDetailScreen
import app.pangyi.android.ui.alphabet.AlphabetHomeScreen
import app.pangyi.android.ui.alphabet.AlphabetQuizScreen
import app.pangyi.android.ui.dictionary.DictionaryScreen
import app.pangyi.android.ui.exams.ExamsScreen
import app.pangyi.android.ui.grammar.GrammarScreen
import app.pangyi.android.ui.home.StudyHomeScreen
import app.pangyi.android.ui.learn.LearningHubScreen
import app.pangyi.android.ui.listening.ListeningScreen
import app.pangyi.android.ui.morphology.MorphologyScreen
import app.pangyi.android.ui.reading.ReadingScreen
import app.pangyi.android.ui.review.ReviewScreen
import app.pangyi.android.ui.settings.SettingsScreen
import app.pangyi.android.ui.speaking.SpeakingScreen
import app.pangyi.android.ui.tools.ToolsAndAssistScreen
import app.pangyi.android.ui.tools.TradeWorkbenchScreen
import app.pangyi.android.ui.tools.MuseumGuideScreen
import app.pangyi.android.ui.translate.TranslateCompareScreen
import app.pangyi.android.ui.wordbooks.WordBookStudyScreen
import app.pangyi.android.ui.wordbooks.WordBooksHomeScreen
import app.pangyi.android.ui.wordbooks.WordStudyMode
import kotlinx.coroutines.delay

enum class TopTab(val route: String, val labelZh: String, val labelRu: String, val icon: ImageVector) {
    HOME("tab_home", "首页", "Главная", Icons.Rounded.Home),
    LEARN("tab_learn", "学习", "Учёба", Icons.Rounded.AutoStories),
    REVIEW("tab_review", "复习", "Повтор", Icons.Rounded.CalendarMonth),
    SETTINGS("tab_settings", "我的", "Профиль", Icons.Rounded.Person)
}

@Composable
fun PangyiAppRoot(
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    offlineRepo: OfflineDataRepository,
    lexiconStore: SQLiteLexiconStore,
    tts: RussianTtsManager,
    shortcutRoute: String? = null,
    onShortcutHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    var lexiconStatus by remember { mutableStateOf(lexiconStore.status()) }
    val stressAnnotator = remember(lexiconStore, offlineRepo) {
        RussianStressAnnotator(lexiconStore, offlineRepo)
    }

    LaunchedEffect(Unit) {
        lexiconStatus = lexiconStore.initialize()
    }

    LaunchedEffect(prefs.isCloudLoggedIn, prefs.cloudAuthToken, prefs.cloudApiBaseUrl) {
        if (prefs.isCloudLoggedIn) {
            app.pangyi.android.core.CloudAccountClient(prefs.cloudApiBaseUrl)
                .fetchEntitlement(prefs.cloudAuthToken)
                .onSuccess { prefsRepo.updateProEntitlement(it) }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopTab.entries.any { it.route == currentRoute }

    // 1:1 with iOS StudyFocusTracker: accumulate 60s study focus ticks & report `/v1/study/heartbeat`
    LaunchedEffect(prefs.isCloudLoggedIn, prefs.cloudAuthToken, prefs.cloudApiBaseUrl) {
        while (true) {
            delay(60_000L)
            prefsRepo.addFocusSeconds(60)
            if (prefs.isCloudLoggedIn) {
                val activity = when {
                    currentRoute?.startsWith("dictionary") == true -> "lookup"
                    currentRoute?.startsWith("wordbooks") == true -> "flashcard"
                    currentRoute == TopTab.REVIEW.route -> "review"
                    currentRoute == "listening" -> "listening"
                    currentRoute == "reading" -> "reading"
                    currentRoute == "speaking" -> "speaking"
                    currentRoute == "grammar" || currentRoute == "morphology" -> "grammar"
                    currentRoute == "exams" -> "exam"
                    else -> "general"
                }
                StudyArenaClient(prefs.cloudApiBaseUrl)
                    .sendHeartbeat(prefs.cloudAuthToken, 60, activity)
            }
        }
    }

    LaunchedEffect(shortcutRoute) {
        if (!shortcutRoute.isNullOrBlank()) {
            navController.navigate(shortcutRoute) {
                launchSingleTop = true
            }
            onShortcutHandled()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    TopTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                if (currentRoute != tab.route) {
                                    navController.navigate(tab.route) {
                                        popUpTo(TopTab.HOME.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            icon = { Icon(tab.icon, contentDescription = if (prefs.usesRussianUi) tab.labelRu else tab.labelZh) },
                            label = { Text(if (prefs.usesRussianUi) tab.labelRu else tab.labelZh) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
        NavHost(
            navController = navController,
            startDestination = TopTab.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
        ) {
            composable(TopTab.HOME.route) {
                StudyHomeScreen(
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    offlineRepo = offlineRepo,
                    lexiconStore = lexiconStore,
                    lexiconStatus = lexiconStatus,
                    tts = tts,
                    onOpenDictionary = { query ->
                        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
                        navController.navigate("dictionary?q=$encoded")
                    },
                    onOpenTranslate = { navController.navigate("translate") },
                    onOpenListening = { navController.navigate("listening") },
                    onOpenReading = { navController.navigate("reading") },
                    onOpenAlphabet = { navController.navigate("alphabet") },
                    onOpenWordBooks = { navController.navigate("wordbooks") },
                    onOpenExams = { navController.navigate("exams") },
                    onOpenLearnTab = { navController.navigate(TopTab.LEARN.route) },
                    onOpenReviewTab = { navController.navigate(TopTab.REVIEW.route) },
                    onOpenAccountRanking = { navController.navigate("account_ranking") },
                    onOpenProMembership = { navController.navigate("pro_membership") }
                )
            }

            composable(TopTab.LEARN.route) {
                LearningHubScreen(
                    prefs = prefs,
                    offlineRepo = offlineRepo,
                    lexiconStatus = lexiconStatus,
                    onOpenAlphabet = { navController.navigate("alphabet") },
                    onOpenDictionary = { navController.navigate("dictionary?q=") },
                    onOpenTranslateCompare = { navController.navigate("translate") },
                    onOpenWordBooks = { navController.navigate("wordbooks") },
                    onOpenMorphology = { navController.navigate("morphology") },
                    onOpenGrammar = { navController.navigate("grammar") },
                    onOpenReading = { navController.navigate("reading") },
                    onOpenListening = { navController.navigate("listening") },
                    onOpenSpeaking = { navController.navigate("speaking") },
                    onOpenExams = { navController.navigate("exams") },
                    onOpenTools = { tabIdx -> navController.navigate("tools?tab=$tabIdx") },
                    onOpenTradeWorkbench = { navController.navigate("trade_workbench") },
                    onOpenAccountRanking = { navController.navigate("account_ranking") }
                )
            }

            composable(TopTab.REVIEW.route) {
                ReviewScreen(
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    tts = tts,
                    onOpenAccountRanking = { navController.navigate("account_ranking") },
                    onOpenProMembership = { navController.navigate("pro_membership") }
                )
            }

            composable(TopTab.SETTINGS.route) {
                SettingsScreen(
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    lexiconStatus = lexiconStatus,
                    tts = tts,
                    onOpenAccountRanking = { navController.navigate("account_ranking") },
                    onOpenProMembership = { navController.navigate("pro_membership") }
                )
            }

            composable("pro_membership") {
                app.pangyi.android.ui.commercial.ProMembershipScreen(
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    onOpenAccountLogin = { navController.navigate("account_ranking") },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("account_ranking") {
                AccountAndRankingScreen(
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("translate") {
                TranslateCompareScreen(
                    prefs = prefs,
                    lexiconStore = lexiconStore,
                    annotator = stressAnnotator,
                    tts = tts,
                    onOpenProMembership = { navController.navigate("pro_membership") },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "dictionary?q={q}",
                arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" })
            ) { entry ->
                val rawQ = entry.arguments?.getString("q").orEmpty()
                val decoded = runCatching { java.net.URLDecoder.decode(rawQ, "UTF-8") }.getOrDefault(rawQ)
                DictionaryScreen(
                    initialQuery = decoded,
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    lexiconStore = lexiconStore,
                    lexiconStatus = lexiconStatus,
                    tts = tts,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("alphabet") {
                AlphabetHomeScreen(
                    letters = offlineRepo.alphabet.letters,
                    prefs = prefs,
                    tts = tts,
                    onBack = { navController.popBackStack() },
                    onOpenLetter = { letterId -> navController.navigate("alphabet/detail/$letterId") },
                    onStartQuiz = { navController.navigate("alphabet/quiz") }
                )
            }

            composable(
                route = "alphabet/detail/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val letterId = entry.arguments?.getString("id").orEmpty()
                val letter = offlineRepo.alphabet.letters.find { it.id == letterId }
                if (letter != null) {
                    AlphabetDetailScreen(letter = letter, prefs = prefs, tts = tts, onBack = { navController.popBackStack() })
                }
            }

            composable("alphabet/quiz") {
                AlphabetQuizScreen(
                    letters = offlineRepo.alphabet.letters,
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    tts = tts,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("wordbooks") {
                WordBooksHomeScreen(
                    books = offlineRepo.wordBooks.books,
                    onBack = { navController.popBackStack() },
                    onOpenBook = { bookId, mode -> navController.navigate("wordbooks/study/$bookId/${mode.name}") }
                )
            }

            composable(
                route = "wordbooks/study/{bookId}/{mode}",
                arguments = listOf(
                    navArgument("bookId") { type = NavType.StringType },
                    navArgument("mode") { type = NavType.StringType }
                )
            ) { entry ->
                val bookId = entry.arguments?.getString("bookId").orEmpty()
                val modeName = entry.arguments?.getString("mode").orEmpty()
                val book = offlineRepo.wordBooks.books.find { it.id == bookId }
                val mode = runCatching { WordStudyMode.valueOf(modeName) }.getOrDefault(WordStudyMode.FLASHCARD)
                if (book != null) {
                    WordBookStudyScreen(
                        book = book,
                        initialMode = mode,
                        prefs = prefs,
                        prefsRepo = prefsRepo,
                        tts = tts,
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable("morphology") {
                MorphologyScreen(
                    dataset = offlineRepo.morphology,
                    annotator = stressAnnotator,
                    prefs = prefs,
                    tts = tts,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("grammar") {
                GrammarScreen(
                    lessons = offlineRepo.grammar.lessons,
                    prefs = prefs,
                    tts = tts,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("reading") {
                ReadingScreen(
                    dataset = offlineRepo.reading,
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    lexiconStore = lexiconStore,
                    tts = tts,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("listening") {
                ListeningScreen(
                    dialogues = offlineRepo.listening.dialogues,
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    lexiconStore = lexiconStore,
                    tts = tts,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("speaking") {
                SpeakingScreen(
                    scenarios = offlineRepo.speaking.scenarios,
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    lexiconStore = lexiconStore,
                    tts = tts,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("exams") {
                ExamsScreen(
                    questions = offlineRepo.exams.questions,
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "tools?tab={tab}",
                arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
            ) { entry ->
                val initialTab = entry.arguments?.getInt("tab") ?: 0
                ToolsAndAssistScreen(
                    lexiconExt = offlineRepo.lexiconExtensions,
                    assist = offlineRepo.assist,
                    resources = offlineRepo.resources,
                    prefs = prefs,
                    tts = tts,
                    initialTab = initialTab,
                    onOpenTradeWorkbench = { navController.navigate("trade_workbench") },
                    onOpenMuseumGuide = { navController.navigate("museum_guide") },
                    onBack = { navController.popBackStack() }
                )
            }

            composable("trade_workbench") {
                TradeWorkbenchScreen(
                    ttsManager = tts,
                    onBack = { navController.popBackStack() },
                    onLookupWord = { word ->
                        val encoded = java.net.URLEncoder.encode(word, "UTF-8")
                        navController.navigate("dictionary?q=$encoded")
                    },
                    onOpenPrivateTranslate = { _ ->
                        navController.navigate("translate")
                    }
                )
            }

            composable("museum_guide") {
                MuseumGuideScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }
        }
    }
}
