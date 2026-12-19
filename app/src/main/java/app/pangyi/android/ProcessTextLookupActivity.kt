package app.pangyi.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.OfflineDataRepository
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.theme.PangyiTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Android-exclusive system-wide text selection lookup (ACTION_PROCESS_TEXT).
 * Highlight any Russian or Chinese word in WeChat, Chrome, PDFs, etc., tap "旁译查词",
 * and get instant offline 210K dictionary lookup + red stress + 0.7x slow TTS!
 */
class ProcessTextLookupActivity : ComponentActivity() {
    private lateinit var prefsRepo: AppPreferencesRepository
    private lateinit var offlineRepo: OfflineDataRepository
    private lateinit var lexiconStore: SQLiteLexiconStore
    private lateinit var tts: RussianTtsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val selectedText = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim().orEmpty()

        prefsRepo = AppPreferencesRepository(applicationContext)
        offlineRepo = OfflineDataRepository(applicationContext)
        lexiconStore = SQLiteLexiconStore(applicationContext) { offlineRepo.coreLexicon.entries }
        tts = RussianTtsManager(applicationContext)

        setContent {
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = AppPreferences())
            var results by remember { mutableStateOf<List<Lexeme>>(emptyList()) }
            var loading by remember { mutableStateOf(true) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(selectedText) {
                loading = true
                results = lexiconStore.search(selectedText, maxResults = 8)
                loading = false
            }

            PangyiTheme(prefs = prefs) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 6.dp,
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
                                text = "旁译划词 · $selectedText",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "关闭")
                            }
                        }

                        HorizontalDivider()
                        Spacer(Modifier.height(10.dp))

                        if (loading) {
                            Text("正在离线检索 21 万+ 词库…", style = MaterialTheme.typography.bodyMedium)
                        } else if (results.isEmpty()) {
                            Text("未在离线词库中找到「$selectedText」", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(results) { item ->
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                StressedRussianText(
                                                    text = item.stress.ifBlank { item.lemma },
                                                    prefs = prefs,
                                                    style = MaterialTheme.typography.titleLarge
                                                )
                                                IconButton(onClick = {
                                                    scope.launch {
                                                        prefsRepo.toggleSaveVocab(item, LocalDate.now().toEpochDay())
                                                    }
                                                }) {
                                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "加入生词本")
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

    override fun onDestroy() {
        tts.shutdown()
        lexiconStore.close()
        super.onDestroy()
    }
}
