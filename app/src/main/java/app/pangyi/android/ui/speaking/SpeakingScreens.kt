package app.pangyi.android.ui.speaking

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SpeakingScenario
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeakingScreen(
    scenarios: List<SpeakingScenario>,
    prefs: AppPreferences,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    var selected by remember { mutableStateOf<SpeakingScenario?>(null) }
    var playingAll by remember { mutableStateOf(false) }
    val pickedOptions = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(playingAll, selected) {
        val scn = selected
        if (playingAll && scn != null) {
            for (turn in scn.turns) {
                if (!playingAll) break
                tts.speak(turn.partnerRu, prefs.speechRate.toFloat(), false)
                delay(3200L)
                val best = turn.options.firstOrNull { it.isCorrect }
                if (best != null && playingAll) {
                    tts.speak(best.ruText, prefs.speechRate.toFloat(), false)
                    delay(3200L)
                }
            }
            playingAll = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selected?.titleZh ?: "口语情景对话（${scenarios.size} 场景）", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        playingAll = false
                        tts.stop()
                        if (selected != null) selected = null else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (selected != null) {
                        FilledTonalButton(
                            onClick = {
                                playingAll = !playingAll
                                if (!playingAll) tts.stop()
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(if (playingAll) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null)
                            Text(if (playingAll) " 停止连播" else " 全文连播")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (selected == null) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(scenarios, key = { it.id }) { scn ->
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth().clickable { selected = scn },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("${scn.level} · ${scn.turns.size} 轮对话", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(scn.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(scn.titleRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(scn.summaryZh, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            val scn = selected!!
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(scn.turns, key = { it.id }) { turn ->
                    val chosenId = pickedOptions[turn.id]
                    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("对方（${turn.partnerRoleZh}）：", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            StressedRussianText(
                                text = turn.partnerStressedRu.ifBlank { turn.partnerRu },
                                prefs = prefs,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(turn.partnerZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            RussianSpeakControls(
                                onSpeakNormal = { tts.speak(turn.partnerRu, prefs.speechRate.toFloat(), false) },
                                onSpeakSlow = { tts.speak(turn.partnerRu, prefs.speechRate.toFloat(), true) }
                            )

                            Text("选择你的地道回应：", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            turn.options.forEach { opt ->
                                val bg = when {
                                    chosenId == null -> MaterialTheme.colorScheme.surfaceVariant
                                    opt.isCorrect -> MaterialTheme.colorScheme.primaryContainer
                                    opt.id == chosenId -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                }
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        pickedOptions[turn.id] = opt.id
                                        tts.speak(opt.ruText, prefs.speechRate.toFloat(), false)
                                    },
                                    colors = CardDefaults.cardColors(containerColor = bg)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        StressedRussianText(text = opt.stressedRu.ifBlank { opt.ruText }, prefs = prefs, style = MaterialTheme.typography.bodyLarge)
                                        Text(opt.zhText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (chosenId != null && (opt.id == chosenId || opt.isCorrect)) {
                                            Text(opt.explanationZh, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
