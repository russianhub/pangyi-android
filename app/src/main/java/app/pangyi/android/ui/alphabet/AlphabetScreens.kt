package app.pangyi.android.ui.alphabet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AlphabetQuizEngine
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.RussianLetter
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import kotlinx.coroutines.delay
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
    val haptic = LocalHapticFeedback.current
    var filter by remember { mutableStateOf("all") }
    var autoReading by remember { mutableStateOf(false) }
    var activeIdx by remember { mutableIntStateOf(-1) }
    val filtered = remember(letters, filter) {
        if (filter == "all") letters else letters.filter { it.category == filter }
    }

    LaunchedEffect(autoReading, filtered) {
        if (autoReading && filtered.isNotEmpty()) {
            for ((idx, letter) in filtered.withIndex()) {
                if (!autoReading) break
                activeIdx = idx
                tts.speak(letter.audioText, prefs.speechRate.toFloat(), false)
                delay(1150L)
            }
            activeIdx = -1
            autoReading = false
        } else {
            activeIdx = -1
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("俄语 33 字母系统", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        autoReading = false
                        tts.stop()
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        autoReading = !autoReading
                        if (!autoReading) {
                            activeIdx = -1
                            tts.stop()
                        }
                    }) {
                        Icon(
                            if (autoReading) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = if (autoReading) "停止领读" else "字母连读"
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            autoReading = false
                            tts.stop()
                            onStartQuiz()
                        },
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
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                autoReading = false
                                activeIdx = -1
                                filter = key
                            },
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
                itemsIndexed(filtered, key = { _, it -> it.id }) { idx, letter ->
                    val isActive = idx == activeIdx
                    Card(
                        modifier = Modifier.clickable {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            autoReading = false
                            tts.speak(letter.audioText, prefs.speechRate.toFloat(), false)
                            onOpenLetter(letter.id)
                        },
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.elevatedCardElevation(),
                        border = if (isActive) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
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
    val haptic = LocalHapticFeedback.current
    val strokes = remember(letter.id) { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember(letter.id) { mutableStateOf<List<Offset>>(emptyList()) }
    val strokeColor = MaterialTheme.colorScheme.primary

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("${letter.uppercase} ${letter.lowercase} · ${letter.nameZh}", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onBack()
                    }) {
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
                        onSpeakNormal = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(letter.audioText, prefs.speechRate.toFloat(), false)
                        },
                        onSpeakSlow = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(letter.audioText, prefs.speechRate.toFloat(), true)
                        }
                    )
                }
            }

            // Inline Interactive Cursive Tracing Pad
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("即时手写临摹描红", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                strokes.clear()
                                currentStroke = emptyList()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Text(" 重写")
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${letter.uppercase} ${letter.lowercase}",
                            fontSize = 92.sp,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(letter.id) {
                                    detectDragGestures(
                                        onDragStart = { offset -> currentStroke = listOf(offset) },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            currentStroke = currentStroke + change.position
                                        },
                                        onDragEnd = {
                                            if (currentStroke.size > 1) strokes.add(currentStroke)
                                            currentStroke = emptyList()
                                        }
                                    )
                                }
                        ) {
                            val drawLineList: (List<Offset>) -> Unit = { pts ->
                                if (pts.size > 1) {
                                    val path = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                                    }
                                    drawPath(
                                        path = path,
                                        color = strokeColor,
                                        style = Stroke(width = 8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                            strokes.forEach(drawLineList)
                            drawLineList(currentStroke)
                        }
                    }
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                            onSpeakNormal = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(ex.word, prefs.speechRate.toFloat(), false)
                            },
                            onSpeakSlow = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(ex.word, prefs.speechRate.toFloat(), true)
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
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
    val haptic = LocalHapticFeedback.current
    var quiz by remember { mutableStateOf(AlphabetQuizEngine.generateQuiz(letters, 10)) }
    var index by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text("33 字母趣味测验", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onBack()
                    }) {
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
                                haptic.pangyiConfirm(prefs.hapticsEnabled)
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
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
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
                        onSpeakNormal = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(q.promptAudioText, prefs.speechRate.toFloat(), false)
                        },
                        onSpeakSlow = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(q.promptAudioText, prefs.speechRate.toFloat(), true)
                        }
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
                            if (isCorrect) {
                                score++
                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                            } else {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                            }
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
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        selectedOption = null
                        index++
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (index + 1 < quiz.size) "下一题" else "查看结算")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
