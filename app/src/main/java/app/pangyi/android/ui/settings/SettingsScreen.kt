package app.pangyi.android.ui.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppFontScalePreference
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.EbbinghausIntensity
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.LexiconStatus
import app.pangyi.android.core.PangyiBackupCodec
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    lexiconStatus: LexiconStatus,
    tts: RussianTtsManager,
    onOpenAccountRanking: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showImportBox by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }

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
            // Cloud Account & Cross-Platform Leaderboard Card
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (prefs.isCloudLoggedIn) {
                            "旁译云账号：${prefs.cloudDisplayName.ifBlank { prefs.cloudUsername }}"
                        } else {
                            "旁译云账号 · 双端数据互通（iOS / Android）"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (prefs.isCloudLoggedIn) {
                            "@${prefs.cloudUsername} 已连接 · 与苹果版实时共享排行榜积分与云端快照"
                        } else {
                            "注册或登录后可与 🍎 苹果版实时共享全服排行榜排名，并支持学习进度云端同步"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            onOpenAccountRanking()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null)
                        Text(if (prefs.isCloudLoggedIn) " 打开云账号与双端排行榜" else " 登录 / 注册并查看双端排行榜")
                    }
                }
            }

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

            // Learning Data Backup & Restore (Android Power Feature)
            ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("学习数据全景 · 一键备份与恢复", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "生词本 ${prefs.savedVocab.size} 词 · 打卡 ${prefs.studyHeatmap.size} 天 · 错题本 ${prefs.examWrongIds.size} 题 · 搜索历史 ${prefs.recentSearches.size} 条",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                val backup = PangyiBackupCodec.encode(prefs)
                                ExportUtils.copyText(context, "旁译俄语数据备份", backup)
                                Toast.makeText(context, "已复制全量学习数据 JSON 备份", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            Text(" 复制备份")
                        }
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                val backup = PangyiBackupCodec.encode(prefs)
                                ExportUtils.sharePlainText(context, "旁译俄语学习数据备份 JSON", backup)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                            Text(" 导出分享")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            showImportBox = !showImportBox
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Text(if (showImportBox) " 收起恢复面板" else " 从 JSON 备份恢复学习数据")
                    }
                    AnimatedVisibility(visible = showImportBox) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = importJsonText,
                                onValueChange = { importJsonText = it },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                                maxLines = 6,
                                placeholder = { Text("粘贴此前导出的旁译俄语 JSON 备份文本…") }
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        val res = prefsRepo.importBackupJson(importJsonText)
                                        if (res.isSuccess) {
                                            val payload = res.getOrNull()!!
                                            haptic.pangyiConfirm(prefs.hapticsEnabled)
                                            importJsonText = ""
                                            showImportBox = false
                                            Toast.makeText(
                                                context,
                                                "恢复成功：${payload.savedVocab.size} 生词 / ${payload.studyHeatmap.size} 天打卡",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        } else {
                                            haptic.pangyiTap(prefs.hapticsEnabled)
                                            Toast.makeText(context, "JSON 格式校验失败，请检查备份内容", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                enabled = importJsonText.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("校验并恢复数据")
                            }
                        }
                    }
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
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch { prefsRepo.updateTheme(mode) }
                                },
                                label = { Text(mode.titleZh) }
                            )
                        }
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        SettingSwitchRow(
                            title = "Material You 动态壁纸取色（安卓专属）",
                            checked = prefs.dynamicColor,
                            onCheckedChange = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                scope.launch { prefsRepo.updateDynamicColor(it) }
                            }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppFontScalePreference.entries.forEach { scale ->
                            FilterChip(
                                selected = prefs.fontScale == scale,
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch { prefsRepo.updateFontScale(scale) }
                                },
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
                        onCheckedChange = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            scope.launch { prefsRepo.updateShowStress(it) }
                        }
                    )
                    StressedRussianText(
                        text = "效果预览：университе́т · здра́вствуйте · хорошо́",
                        prefs = prefs,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    SettingSwitchRow(
                        title = "翻卡自动朗读",
                        checked = prefs.autoSpeakOnFlip,
                        onCheckedChange = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            scope.launch { prefsRepo.updateAutoSpeak(it) }
                        }
                    )
                    SettingSwitchRow(
                        title = "交互触感反馈",
                        checked = prefs.hapticsEnabled,
                        onCheckedChange = {
                            haptic.pangyiTap(it)
                            scope.launch { prefsRepo.updateHaptics(it) }
                        }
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
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch { prefsRepo.updateEbbinghausIntensity(level) }
                                },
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

                    OutlinedButton(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            scope.launch {
                                prefsRepo.resetDisplayPreferences()
                                Toast.makeText(context, "已恢复默认显示与朗读设置（学习记录已保留）", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Text(" 恢复默认偏好（保留学习记录）")
                    }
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
