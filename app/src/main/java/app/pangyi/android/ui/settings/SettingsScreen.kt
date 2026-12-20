package app.pangyi.android.ui.settings

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppFontScalePreference
import app.pangyi.android.core.AppInterfaceLanguage
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.EbbinghausIntensity
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.LexiconStatus
import app.pangyi.android.core.PangyiAvatar
import app.pangyi.android.core.PangyiBackupCodec
import app.pangyi.android.core.RussianTtsAvailability
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.StudyArenaFallbackBuilder
import app.pangyi.android.core.TransSiberianStation
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
import app.pangyi.android.ui.theme.PangyiHeroEndLight
import app.pangyi.android.ui.theme.PangyiHeroStartLight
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

    val ttsAvailability by tts.availability.collectAsState()
    val ru = prefs.usesRussianUi
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight
    val station = remember(prefs.focusTotalSeconds) {
        TransSiberianStation.forTotalSeconds(prefs.focusTotalSeconds)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (ru) "Профиль" else "我的", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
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
            // MARK: - iOS-style Top Profile & Study Arena Header Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenAccountRanking()
                    },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(PangyiHeroStartLight, PangyiHeroEndLight))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = PangyiAvatar.resolved(prefs.cloudAvatarId).emoji,
                            fontSize = 28.sp
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (prefs.isCloudLoggedIn) {
                                prefs.cloudDisplayName.ifBlank { prefs.cloudUsername }
                            } else {
                                if (ru) "Войти в аккаунт · Арена" else "登录旁译账号 · 西伯利亚风云榜"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${station.emoji} ${station.nameZh} · 今日专注 ${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

                        // MARK: - Interface Language (1:1 iOS PangyiApp.swift:280)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (ru) "Язык интерфейса" else "界面语言",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppInterfaceLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = prefs.interfaceLanguage == lang,
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch { prefsRepo.updateInterfaceLanguage(lang) }
                                },
                                label = { Text(lang.label) }
                            )
                        }
                    }
                }
            }

            // MARK: - Offline Lexicon Status Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (ru) "Оффлайн-словари" else "离线词库状态", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("俄汉 SQLite 词库：${if (lexiconStatus.ruZhReady) "${lexiconStatus.ruZhEntryCount} 词（已预置）" else "使用核心兜底词库"}")
                    Text("汉俄 SQLite 词库：${if (lexiconStatus.zhRuReady) "${lexiconStatus.zhRuEntryCount} 词（已预置）" else "使用核心兜底词库"}")
                    Text(
                        "核心内置兜底词库：${lexiconStatus.coreFallbackCount} 词 · 12 份全科学习语料已就绪",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // MARK: - Appearance & Typography (iOS-consistent)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (ru) "Оформление и шрифт" else "外观与字号", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemePreference.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.theme == mode,
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch { prefsRepo.updateTheme(mode) }
                                },
                                label = { Text(if (ru) mode.titleRu else mode.titleZh) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppFontScalePreference.entries.forEach { scale ->
                            FilterChip(
                                selected = prefs.fontScale == scale,
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch { prefsRepo.updateFontScale(scale) }
                                },
                                label = { Text(if (ru) scale.titleRu else scale.titleZh) }
                            )
                        }
                    }
                }
            }

            // MARK: - Russian Learning Preferences
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (ru) "Настройки обучения" else "俄语学习偏好", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    SettingSwitchRow(
                        title = if (ru) "Подсветка ударений красным" else "全局红色重音高亮",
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
                        title = if (ru) "Автоозвучка карточек" else "翻卡自动朗读",
                        checked = prefs.autoSpeakOnFlip,
                        onCheckedChange = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            scope.launch { prefsRepo.updateAutoSpeak(it) }
                        }
                    )
                    SettingSwitchRow(
                        title = if (ru) "Тактильный отклик" else "交互触感反馈",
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

                    val ttsStatusLabel = when (ttsAvailability) {
                        RussianTtsAvailability.READY ->
                            if (ru) "Русский голос TTS: готов (оффлайн доступен)" else "系统俄语语音包：已就绪（离线可用）"
                        RussianTtsAvailability.MISSING_DATA ->
                            if (ru) "Русский голос TTS: не загружен — нажмите для установки" else "系统俄语语音包：未下载，建议一键安装离线俄语语音"
                        RussianTtsAvailability.NOT_SUPPORTED ->
                            if (ru) "Текущий движок TTS не поддерживает русский — откройте настройки" else "当前系统 TTS 引擎不支持俄语，请切换引擎或下载语音包"
                        RussianTtsAvailability.CHECKING ->
                            if (ru) "Проверка русского голоса TTS…" else "正在检测系统俄语离线语音包…"
                    }
                    Text(
                        text = ttsStatusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ttsAvailability == RussianTtsAvailability.READY) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.refreshAvailability()
                                tts.speak("Здравствуйте, добро пожаловать в Панъи", prefs.speechRate.toFloat(), false)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                            Text(if (ru) " Тест речи" else " 试听俄语")
                        }
                        OutlinedButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                val launched = runCatching {
                                    context.startActivity(tts.buildInstallVoiceIntent())
                                }.isSuccess || runCatching {
                                    context.startActivity(tts.buildSystemTtsSettingsIntent())
                                }.isSuccess
                                if (!launched) {
                                    Toast.makeText(
                                        context,
                                        if (ru) "Откройте Настройки → Синтез речи на устройстве" else "请在系统设置中搜索「文字转语音 / TTS」下载俄语语音包",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Text(if (ru) " Голос ru-RU" else " 语音包设置")
                        }
                    }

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
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Text(" 恢复默认偏好（保留学习记录）")
                    }
                }
            }

            // MARK: - Learning Data Backup & Restore
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (ru) "Резервное копирование" else "学习数据备份与恢复", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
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
