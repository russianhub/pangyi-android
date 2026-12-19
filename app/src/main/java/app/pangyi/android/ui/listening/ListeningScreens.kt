package app.pangyi.android.ui.listening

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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.ListeningDialogue
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeningScreen(
    dialogues: List<ListeningDialogue>,
    prefs: AppPreferences,
    tts: RussianTtsManager,
    onBack: () -> Unit
) {
    var selected by remember { mutableStateOf<ListeningDialogue?>(null) }
    var lineIdx by remember { mutableIntStateOf(0) }
    var dictationInput by remember { mutableStateOf("") }
    var revealed by remember { mutableStateOf(false) }
    val quickKeys = listOf("ё", "й", "ь", "ъ", "щ", "ч", "ш", "ж", "ы", "э", "ю", "я")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selected?.titleZh ?: "俄语听力与精听听写（${dialogues.size} 组）", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selected != null) {
                            selected = null
                            lineIdx = 0
                            dictationInput = ""
                            revealed = false
                        } else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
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
                items(dialogues, key = { it.id }) { dlg ->
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth().clickable { selected = dlg; lineIdx = 0; dictationInput = ""; revealed = false },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("${dlg.level} · ${dlg.topicZh} · ${dlg.lines.size} 句对话", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(dlg.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(dlg.titleRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            val dlg = selected!!
            val line = dlg.lines[lineIdx % dlg.lines.size]
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("第 ${(lineIdx % dlg.lines.size) + 1} / ${dlg.lines.size} 句 · 说话人：${line.speakerZh}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("先盲听原句，再在下方听写俄语：", style = MaterialTheme.typography.bodyMedium)
                        RussianSpeakControls(
                            onSpeakNormal = { tts.speak(line.ruText, prefs.speechRate.toFloat(), false) },
                            onSpeakSlow = { tts.speak(line.ruText, prefs.speechRate.toFloat(), true) }
                        )
                    }
                }

                OutlinedTextField(
                    value = dictationInput,
                    onValueChange = { dictationInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    placeholder = { Text("输入听到的俄语句子或关键词…") }
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickKeys.forEach { ch ->
                        AssistChip(onClick = { dictationInput += ch }, label = { Text(ch, fontWeight = FontWeight.Bold) })
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { revealed = true }, modifier = Modifier.weight(1f)) { Text("核对原文与译文") }
                    OutlinedButton(
                        onClick = {
                            lineIdx = (lineIdx + 1) % dlg.lines.size
                            dictationInput = ""
                            revealed = false
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("下一句") }
                }

                if (revealed) {
                    val expectedClean = RussianTextProcessor.normalizedSearchKey(line.ruText).filter { it.isLetter() || it == ' ' }
                    val actualClean = RussianTextProcessor.normalizedSearchKey(dictationInput).filter { it.isLetter() || it == ' ' }
                    val matchedWords = actualClean.split(" ").filter { it.isNotBlank() && it in expectedClean.split(" ") }.size
                    val totalWords = expectedClean.split(" ").count { it.isNotBlank() }.coerceAtLeast(1)

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("听写命中率：$matchedWords / $totalWords 词", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            StressedRussianText(
                                text = line.stressedRu.ifBlank { line.ruText },
                                prefs = prefs,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(line.zhText, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
