package app.pangyi.android.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppFontScalePreference
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.EbbinghausIntensity
import app.pangyi.android.core.LexiconStatus
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.StressedRussianText
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    lexiconStatus: LexiconStatus,
    tts: RussianTtsManager
) {
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("设置中心 · 全局联动", fontWeight = FontWeight.Bold) })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Offline Lexicon Status Card
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("离线词库状态", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("俄汉 SQLite 词库：${if (lexiconStatus.ruZhReady) "${lexiconStatus.ruZhEntryCount} 词（已预置）" else "使用核心兜底词库"}")
                    Text("汉俄 SQLite 词库：${if (lexiconStatus.zhRuReady) "${lexiconStatus.zhRuEntryCount} 词（已预置）" else "使用核心兜底词库"}")
                    Text(
                        "核心内置兜底词库：${lexiconStatus.coreFallbackCount} 词 · 12 份全科学习语料已就绪",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Appearance & Dynamic Color
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("外观与字号", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemePreference.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.theme == mode,
                                onClick = { scope.launch { prefsRepo.updateTheme(mode) } },
                                label = { Text(mode.titleZh) }
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingSwitchRow(
                            title = "Material You 动态壁纸取色（安卓专属）",
                            checked = prefs.dynamicColor,
                            onCheckedChange = { scope.launch { prefsRepo.updateDynamicColor(it) } }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppFontScalePreference.entries.forEach { scale ->
                            FilterChip(
                                selected = prefs.fontScale == scale,
                                onClick = { scope.launch { prefsRepo.updateFontScale(scale) } },
                                label = { Text(scale.titleZh) }
                            )
                        }
                    }
                }
            }

            // Russian Learning Preferences
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("俄语学习全局偏好", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    SettingSwitchRow(
                        title = "全局红色重音高亮",
                        checked = prefs.showStressHighlights,
                        onCheckedChange = { scope.launch { prefsRepo.updateShowStress(it) } }
                    )
                    StressedRussianText(
                        text = "效果预览：университе́т · здра́вствуйте · хорошо́",
                        prefs = prefs,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    SettingSwitchRow(
                        title = "翻卡自动朗读",
                        checked = prefs.autoSpeakOnFlip,
                        onCheckedChange = { scope.launch { prefsRepo.updateAutoSpeak(it) } }
                    )
                    SettingSwitchRow(
                        title = "交互触感反馈",
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = { scope.launch { prefsRepo.updateHaptics(it) } }
                    )

                    Text("默认朗读语速：${"%.2f".format(prefs.speechRate)}×", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = prefs.speechRate.toFloat(),
                        onValueChange = { v -> scope.launch { prefsRepo.updateSpeechRate(v.toDouble()) } },
                        onValueChangeFinished = {
                            tts.speak("Здравствуйте", prefs.speechRate.toFloat(), false)
                        },
                        valueRange = 0.65f..1.15f
                    )

                    Text("艾宾浩斯复习强度", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EbbinghausIntensity.entries.forEach { level ->
                            FilterChip(
                                selected = prefs.ebbinghausIntensity == level,
                                onClick = { scope.launch { prefsRepo.updateEbbinghausIntensity(level) } },
                                label = { Text(level.titleZh) }
                            )
                        }
                    }

                    Text("每日复习目标：${prefs.dailyReviewGoal} 词", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = prefs.dailyReviewGoal.toFloat(),
                        onValueChange = { v ->
                            scope.launch { prefsRepo.updateDailyGoal((v / 5f).roundToInt() * 5) }
                        },
                        valueRange = 5f..100f
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
