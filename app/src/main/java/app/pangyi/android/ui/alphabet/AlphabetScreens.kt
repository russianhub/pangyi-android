package app.pangyi.android.ui.alphabet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AlphabetQuizEngine
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.RussianLetter
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlphabetHomeScreen(
    letters: List<RussianLetter>,
    prefs: AppPreferences,
    tts: RussianTtsManager,
    onBack: () -> Unit,
    onOpenLetter: (String) -> Unit,
    onStartQuiz: () -> Unit
) {
    var filter by remember { mutableStateOf("all") }
    val filtered = remember(letters, filter) {
        if (filter == "all") letters else letters.filter { it.category == filter }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("俄语 33 字母系统", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = onStartQuiz,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null)
                        Text(" 10题测验")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("all" to "全部 33", "vowel" to "元音 10", "consonant" to "辅音 21", "sign" to "符号 2")
                    .forEach { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label) }
                        )
                    }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { letter ->
                    ElevatedCard(
                        modifier = Modifier.clickable {
                            tts.speak(letter.audioText, prefs.speechRate.toFloat(), false)
                            onOpenLetter(letter.id)
                        },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${letter.uppercase} ${letter.lowercase}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            // Print vs Italic Cursive side-by-side preview (matching iOS PR #35)
                            Text(
                                text = "${letter.uppercase} ${letter.lowercase}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = letter.ipa,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlphabetDetailScreen(
    letter: RussianLetter,
    prefs: AppPreferences,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${letter.uppercase} ${letter.lowercase} · ${letter.nameZh}", fontWeight = FontWeight.Bold) },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Print vs Italic Cursive Comparison Card
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("印刷体", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${letter.uppercase} ${letter.lowercase}",
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("手写斜体对照", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "${letter.uppercase} ${letter.lowercase}",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("国际音标 ${letter.ipa}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    RussianSpeakControls(
                        onSpeakNormal = { tts.speak(letter.audioText, prefs.speechRate.toFloat(), false) },
                        onSpeakSlow = { tts.speak(letter.audioText, prefs.speechRate.toFloat(), true) }
                    )
                }
            }

            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("发音要点", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(letter.pronunciationZh, style = MaterialTheme.typography.bodyMedium)
                    Text("口型提示", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(letter.mouthTipZh, style = MaterialTheme.typography.bodyMedium)
                    if (letter.specialNoteZh.isNotBlank()) {
                        Text("特别注意", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(letter.specialNoteZh, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Text("精选例词（含红标重音与慢读）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            letter.examples.forEach { ex ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StressedRussianText(
                                text = ex.stressedWord,
                                prefs = prefs,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(ex.transcription, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(ex.meaningZh, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        RussianSpeakControls(
                            onSpeakNormal = { tts.speak(ex.word, prefs.speechRate.toFloat(), false) },
                            onSpeakSlow = { tts.speak(ex.word, prefs.speechRate.toFloat(), true) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlphabetQuizScreen(
    letters: List<RussianLetter>,
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    var quiz by remember { mutableStateOf(AlphabetQuizEngine.generateQuiz(letters, 10)) }
    var index by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("33 字母趣味测验", fontWeight = FontWeight.Bold) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (quiz.isEmpty()) {
                Text("字母语料加载中…")
                return@Column
            }

            if (index >= quiz.size) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("测验完成！", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "得分：$score / ${quiz.size}",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = {
                                quiz = AlphabetQuizEngine.generateQuiz(letters, 10)
                                index = 0
                                score = 0
                                selectedOption = null
                            }) {
                                Text("再来 10 题")
                            }
                            OutlinedButton(onClick = onBack) {
                                Text("返回字母表")
                            }
                        }
                    }
                }
                return@Column
            }

            val q = quiz[index]
            LinearProgressIndicator(
                progress = { (index + 1f) / quiz.size },
                modifier = Modifier.fillMaxWidth()
            )
            Text("第 ${index + 1} / ${quiz.size} 题 · 当前得分 $score", style = MaterialTheme.typography.labelLarge)

            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StressedRussianText(
                        text = q.promptZh,
                        prefs = prefs,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    RussianSpeakControls(
                        onSpeakNormal = { tts.speak(q.promptAudioText, prefs.speechRate.toFloat(), false) },
                        onSpeakSlow = { tts.speak(q.promptAudioText, prefs.speechRate.toFloat(), true) }
                    )
                }
            }

            q.options.forEachIndexed { optIdx, label ->
                val answered = selectedOption != null
                val isSelected = selectedOption == optIdx
                val isCorrect = optIdx == q.correctIndex
                val containerColor = when {
                    !answered -> MaterialTheme.colorScheme.surfaceVariant
                    isCorrect -> MaterialTheme.colorScheme.primaryContainer
                    isSelected -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !answered) {
                            selectedOption = optIdx
                            if (isCorrect) score++
                            scope.launch {
                                prefsRepo.recordStudyActivity(LocalDate.now().toEpochDay(), 1)
                            }
                        },
                    colors = CardDefaults.cardColors(containerColor = containerColor),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            if (selectedOption != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = q.explanationZh,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Button(
                    onClick = {
                        selectedOption = null
                        index++
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (index + 1 < quiz.size) "下一题" else "查看结算")
                }
            }
        }
    }
}
