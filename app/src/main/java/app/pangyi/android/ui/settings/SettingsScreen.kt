package app.pangyi.android.ui.settings

import android.widget.Toast
import app.pangyi.android.BuildConfig
import app.pangyi.android.core.AppUpdateCheckOutcome
import app.pangyi.android.core.AppUpdateChecker
import app.pangyi.android.core.ProLegalLinks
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
import app.pangyi.android.core.StudyArenaClient
import app.pangyi.android.core.PangyiStudyGoal
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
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
    onOpenAccountRanking: () -> Unit = {},
    onOpenProMembership: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showImportBox by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    val ru = prefs.usesRussianUi
    val arenaClient = remember(prefs.cloudApiBaseUrl, ru) { StudyArenaClient(prefs.cloudApiBaseUrl, ru = ru) }
    var privacyBusy by remember { mutableStateOf(false) }
    var privacyStatusText by remember { mutableStateOf<String?>(null) }
    var privacyErrorText by remember { mutableStateOf<String?>(null) }
    var showPublicConfirmDialog by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateOutcome by remember { mutableStateOf<AppUpdateCheckOutcome?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }

    fun openExternalUrl(url: String) {
        ExportUtils.openExternalHttpsUrl(context, url, ru = ru)
    }

    val ttsAvailability by tts.availability.collectAsState()
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight
    val station = remember(prefs.focusTotalSeconds) {
        TransSiberianStation.forTotalSeconds(prefs.focusTotalSeconds)
    }

    LaunchedEffect(prefs.cloudAuthToken, prefs.cloudApiBaseUrl) {
        if (prefs.isCloudLoggedIn) {
            arenaClient.getLeaderboardPrivacy(prefs.cloudAuthToken).onSuccess { resp ->
                prefsRepo.updateCloudLeaderboardPublic(resp.leaderboardPublic)
                privacyErrorText = null
            }.onFailure {
                // Fail-closed: keep local default (hidden) without fabricating success
                privacyErrorText = if (ru) {
                    "Не удалось получить настройки приватности с сервера (по умолчанию скрыто)."
                } else {
                    "暂未能从云端读取隐私配置，当前默认按隐藏处理。"
                }
            }
        }
    }

    fun applyLeaderboardPrivacy(enablePublic: Boolean) {
        if (!prefs.isCloudLoggedIn) {
            privacyErrorText = if (ru) {
                "Сначала войдите в облачный аккаунт, чтобы изменить участие в рейтингах."
            } else {
                "请先登录旁译账号后再修改排行榜公开设置。"
            }
            return
        }
        scope.launch {
            privacyBusy = true
            privacyErrorText = null
            privacyStatusText = null
            val res = arenaClient.setLeaderboardPrivacy(prefs.cloudAuthToken, enablePublic)
            privacyBusy = false
            res.onSuccess { resp ->
                prefsRepo.updateCloudLeaderboardPublic(resp.leaderboardPublic)
                haptic.pangyiConfirm(prefs.hapticsEnabled)
                privacyStatusText = if (resp.leaderboardPublic) {
                    if (ru) "Публичное участие включено и синхронизировано." else "已开启公开参与学习排行榜，跨端设置已同步。"
                } else {
                    if (ru) "Вы скрыты из всех открытых рейтингов. Личный прогресс сохранён." else "已关闭公开参与，你将立即从所有公开排行榜中隐藏，个人学习记录不受影响。"
                }
            }.onFailure { err ->
                // Never fake success on network/server failure
                privacyErrorText = if (ru) {
                    "Не удалось сохранить настройку: ${err.message ?: "проверьте сеть"}"
                } else {
                    "保存失败，设置未生效：${err.message ?: "请检查网络连接后重试"}"
                }
            }
        }
    }

    if (showPublicConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showPublicConfirmDialog = false },
            title = {
                Text(
                    text = if (ru) "Включить публичное участие?" else "确认公开参与学习排行榜？",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (ru) {
                        "Если включить эту настройку, ваше публичное имя, аватар и учебные результаты будут отображаться в рейтингах. После отключения вы скроетесь из всех открытых рейтингов, а личный прогресс обучения сохранится."
                    } else {
                        "开启后，你的公开昵称、头像及相关学习成绩将显示在排行榜中。关闭后，你将从所有公开排行榜中隐藏，个人学习记录不受影响。"
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    showPublicConfirmDialog = false
                    applyLeaderboardPrivacy(true)
                }) {
                    Text(if (ru) "Подтвердить" else "确认公开")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPublicConfirmDialog = false }) {
                    Text(if (ru) "Отмена" else "暂不公开")
                }
            }
        )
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
                            text = if (ru) {
                                "${station.emoji} ${station.nameRu} · Сегодня ${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds, ru = true)}"
                            } else {
                                "${station.emoji} ${station.nameZh} · 今日专注 ${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds)}"
                            },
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

            // MARK: - Pangyi Pro Membership Center
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenProMembership()
                    },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (prefs.isProActive) 1.5.dp else 1.dp,
                    color = if (prefs.isProActive) Color(0xFFD97706) else cardBorder
                )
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
                            .size(46.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    if (prefs.isProActive) listOf(Color(0xFFF59E0B), Color(0xFFEC4899))
                                    else listOf(Color(0xFF1D4ED8), Color(0xFF0D9488))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (prefs.isProActive) "👑" else "✨", fontSize = 22.sp)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (prefs.isProActive) {
                                if (ru) "Pangyi Pro активен" else "旁译 Pro 尊享会员生效中"
                            } else {
                                if (ru) "Pangyi Pro · Активация кода" else "旁译 Pro 会员中心 · 兑换码激活"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (prefs.isProActive) {
                                prefs.proEntitlement.formattedExpiry(ru)
                            } else {
                                if (ru) "100 переводов/день · iOS ⇄ Android синхронизация"
                                else "每日 100 次在线翻译 · 无限查词引擎 · iOS ⇄ Android 互通"
                            },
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

            // MARK: - Privacy Settings (我的 → 隐私设置 → 公开参与学习排行榜)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (ru) "Конфиденциальность" else "隐私设置",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (ru) "Публичное участие в рейтингах" else "公开参与学习排行榜",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (ru) {
                                    "Если включить эту настройку, ваше публичное имя, аватар и учебные результаты будут отображаться в рейтингах. После отключения вы скроетесь из всех открытых рейтингов, а личный прогресс обучения сохранится."
                                } else {
                                    "开启后，你的公开昵称、头像及相关学习成绩将显示在排行榜中。关闭后，你将从所有公开排行榜中隐藏，个人学习记录不受影响。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (privacyBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        } else {
                            Switch(
                                checked = prefs.cloudLeaderboardPublic,
                                enabled = !privacyBusy,
                                onCheckedChange = { wantPublic ->
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    if (wantPublic) {
                                        if (!prefs.isCloudLoggedIn) {
                                            applyLeaderboardPrivacy(true)
                                        } else {
                                            showPublicConfirmDialog = true
                                        }
                                    } else {
                                        applyLeaderboardPrivacy(false)
                                    }
                                }
                            )
                        }
                    }

                    // Public Profile Preview (strictly public fields only — no email/phone/username/deviceId)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (ru) "Предпросмотр публичного профиля" else "公开资料预览",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = PangyiAvatar.resolved(prefs.cloudAvatarId).emoji,
                                    fontSize = 24.sp
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = prefs.cloudDisplayName.ifBlank {
                                            if (ru) "Публичное имя не задано" else "未设置公开昵称"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${station.emoji} ${if (ru) station.nameRu else station.nameZh} · ${PangyiStudyGoal.resolved(prefs.cloudStudyGoal).titleZh} · ${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = if (ru) {
                                    "Почта, телефон, логин и идентификаторы устройства никогда не публикуются."
                                } else {
                                    "邮箱、手机号、登录账号及设备标识绝不会在排行榜中公开。"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    privacyStatusText?.let { status ->
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    privacyErrorText?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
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
                    Text(
                        if (ru) {
                            "Русско-китайский SQLite: ${if (lexiconStatus.ruZhReady) "${lexiconStatus.ruZhEntryCount} слов (встроен)" else "базовый резерв"}"
                        } else {
                            "俄汉 SQLite 词库：${if (lexiconStatus.ruZhReady) "${lexiconStatus.ruZhEntryCount} 词（已预置）" else "使用核心兜底词库"}"
                        }
                    )
                    Text(
                        if (ru) {
                            "Китайско-русский SQLite: ${if (lexiconStatus.zhRuReady) "${lexiconStatus.zhRuEntryCount} слов (встроен)" else "базовый резерв"}"
                        } else {
                            "汉俄 SQLite 词库：${if (lexiconStatus.zhRuReady) "${lexiconStatus.zhRuEntryCount} 词（已预置）" else "使用核心兜底词库"}"
                        }
                    )
                    Text(
                        if (ru) {
                            "Базовый резервный словарь: ${lexiconStatus.coreFallbackCount} слов · 12 учебных пакетов готовы"
                        } else {
                            "核心内置兜底词库：${lexiconStatus.coreFallbackCount} 词 · 12 份全科学习语料已就绪"
                        },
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
                        text = if (ru) "Пример: университе́т · здра́вствуйте · хорошо́" else "效果预览：университе́т · здра́вствуйте · хорошо́",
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

                    Text(
                        if (ru) "Скорость озвучки: ${"%.2f".format(prefs.speechRate)}×" else "默认朗读语速：${"%.2f".format(prefs.speechRate)}×",
                        style = MaterialTheme.typography.bodyMedium
                    )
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

                    Text(
                        if (ru) "Интенсивность повторений Эббингауза" else "艾宾浩斯复习强度",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EbbinghausIntensity.entries.forEach { level ->
                            FilterChip(
                                selected = prefs.ebbinghausIntensity == level,
                                onClick = {
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch { prefsRepo.updateEbbinghausIntensity(level) }
                                },
                                label = { Text(if (ru) level.titleRu else level.titleZh) }
                            )
                        }
                    }

                    Text(
                        if (ru) "Ежедневная цель повторений: ${prefs.dailyReviewGoal} слов" else "每日复习目标：${prefs.dailyReviewGoal} 词",
                        style = MaterialTheme.typography.bodyMedium
                    )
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
                                Toast.makeText(
                                    context,
                                    if (ru) "Настройки отображения и речи сброшены (прогресс сохранён)" else "已恢复默认显示与朗读设置（学习记录已保留）",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Text(if (ru) " Сбросить настройки (прогресс сохранится)" else " 恢复默认偏好（保留学习记录）")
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
                        if (ru) {
                            "Словарь: ${prefs.savedVocab.size} · Дни: ${prefs.studyHeatmap.size} · Ошибки: ${prefs.examWrongIds.size} · Поиск: ${prefs.recentSearches.size}"
                        } else {
                            "生词本 ${prefs.savedVocab.size} 词 · 打卡 ${prefs.studyHeatmap.size} 天 · 错题本 ${prefs.examWrongIds.size} 题 · 搜索历史 ${prefs.recentSearches.size} 条"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                val backup = PangyiBackupCodec.encode(prefs)
                                ExportUtils.copyText(
                                    context,
                                    if (ru) "Резервная копия Pangyi" else "旁译俄语数据备份",
                                    backup,
                                    ru = ru,
                                    showToast = false
                                )
                                Toast.makeText(
                                    context,
                                    if (ru) "JSON-копия данных обучения скопирована" else "已复制全量学习数据 JSON 备份",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            Text(if (ru) " Копировать" else " 复制备份")
                        }
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                val backup = PangyiBackupCodec.encode(prefs)
                                ExportUtils.sharePlainText(
                                    context,
                                    if (ru) "Резервная копия данных Pangyi (JSON)" else "旁译俄语学习数据备份 JSON",
                                    backup,
                                    ru = ru
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                            Text(if (ru) " Поделиться" else " 导出分享")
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
                        Text(
                            if (showImportBox) {
                                if (ru) " Скрыть панель восстановления" else " 收起恢复面板"
                            } else {
                                if (ru) " Восстановить данные из JSON" else " 从 JSON 备份恢复学习数据"
                            }
                        )
                    }
                    AnimatedVisibility(visible = showImportBox) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = importJsonText,
                                onValueChange = { importJsonText = it },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                                maxLines = 6,
                                placeholder = {
                                    Text(
                                        if (ru) {
                                            "Вставьте ранее экспортированный JSON резервной копии Pangyi…"
                                        } else {
                                            "粘贴此前导出的旁译俄语 JSON 备份文本…"
                                        }
                                    )
                                }
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        prefsRepo.importBackupJson(importJsonText).onSuccess { payload ->
                                            haptic.pangyiConfirm(prefs.hapticsEnabled)
                                            importJsonText = ""
                                            showImportBox = false
                                            Toast.makeText(
                                                context,
                                                if (ru) {
                                                    "Восстановлено: ${payload.savedVocab.size} слов / ${payload.studyHeatmap.size} дн."
                                                } else {
                                                    "恢复成功：${payload.savedVocab.size} 生词 / ${payload.studyHeatmap.size} 天打卡"
                                                },
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }.onFailure { err ->
                                            haptic.pangyiTap(prefs.hapticsEnabled)
                                            val msg = when {
                                                err.message?.contains("2 MiB", ignoreCase = true) == true ->
                                                    if (ru) "Резервная копия превышает лимит 2 МБ" else "备份体积超过 2 MiB 安全上限，已拒绝导入"
                                                err.message?.contains("schemaVersion", ignoreCase = true) == true ->
                                                    if (ru) "Неподдерживаемая версия формата резервной копии" else "备份版本不受支持，请升级应用后重试"
                                                else ->
                                                    if (ru) "Ошибка проверки формата JSON, проверьте копию" else "JSON 格式校验失败，请检查备份内容"
                                            }
                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                enabled = importJsonText.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (ru) "Проверить и восстановить" else "校验并恢复数据")
                            }
                        }
                    }
                }
            }

            // MARK: - About Pangyi, OTA Update Checker & Official Legal Links
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (ru) "О приложении и обновления" else "关于旁译与版本更新",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = if (ru) {
                            "Официальная сборка Pangyi APK · проверка новых версий без ограничений через официальный сайт."
                        } else {
                            "旁译俄语官方旗舰版 APK · 支持一键检查官网最新发版与 SHA-256 校验更新。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FilledTonalButton(
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            scope.launch {
                                checkingUpdate = true
                                updateError = null
                                AppUpdateChecker.checkForUpdate(
                                    currentVersionCode = BuildConfig.VERSION_CODE,
                                    currentVersionName = BuildConfig.VERSION_NAME
                                ).onSuccess { outcome ->
                                    updateOutcome = outcome
                                    if (outcome is AppUpdateCheckOutcome.UpToDate) {
                                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                                    }
                                }.onFailure { err ->
                                    updateError = if (ru) {
                                        "Не удалось проверить обновления: ${err.message ?: "проверьте сеть"}"
                                    } else {
                                        "检查更新失败：${err.message ?: "请检查网络连接后重试"}"
                                    }
                                }
                                checkingUpdate = false
                            }
                        },
                        enabled = !checkingUpdate,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (checkingUpdate) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(if (ru) "  Проверка…" else "  正在检查官方新版本…")
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Text(if (ru) " Проверить обновления" else " 检查官方新版本")
                        }
                    }

                    when (val outcome = updateOutcome) {
                        is AppUpdateCheckOutcome.UpToDate -> {
                            Text(
                                text = if (ru) {
                                    "✓ У вас установлена актуальная версия (v${outcome.currentVersionName})."
                                } else {
                                    "✓ 当前已是最新官方版本（v${outcome.currentVersionName}）。"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF16A34A)
                            )
                        }
                        is AppUpdateCheckOutcome.UpdateAvailable -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (ru) {
                                                "Доступна новая версия v${outcome.release.versionName}"
                                            } else {
                                                "发现新版本 v${outcome.release.versionName}（Build ${outcome.release.versionCode}）"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (outcome.release.publishedDateLabel.isNotEmpty()) {
                                            Text(
                                                text = outcome.release.publishedDateLabel,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    val notes = if (ru) outcome.release.highlightsRu else outcome.release.highlightsZh
                                    notes.take(3).forEach { line ->
                                        Text(
                                            text = "• $line",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (outcome.release.hasValidSha256) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "SHA-256: ${outcome.release.shortSha256}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(
                                                onClick = {
                                                    haptic.pangyiConfirm(prefs.hapticsEnabled)
                                                    ExportUtils.copyText(
                                                        context,
                                                        "Pangyi APK SHA-256",
                                                        outcome.release.normalizedSha256,
                                                        ru = ru,
                                                        showToast = false
                                                    )
                                                    Toast.makeText(
                                                        context,
                                                        if (ru) "SHA-256 скопирован" else "已复制完整 SHA-256 校验值",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = if (ru) " Копировать" else " 复制校验值",
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { openExternalUrl(outcome.release.safeDownloadUrl) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null)
                                            Text(if (ru) " Скачать APK" else " 下载新版 APK")
                                        }
                                        outcome.release.safeReleasePageUrl?.let { notesUrl ->
                                            OutlinedButton(
                                                onClick = { openExternalUrl(notesUrl) }
                                            ) {
                                                Text(if (ru) "Детали" else "发版说明", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        null -> Unit
                    }

                    updateError?.let { err ->
                        Text(err, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { openExternalUrl(ProLegalLinks.WEBSITE) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (ru) "Офиц. сайт" else "官网首页", fontSize = 12.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl(ProLegalLinks.SUPPORT) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (ru) "Поддержка" else "帮助与兑换", fontSize = 12.sp, maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { openExternalUrl(ProLegalLinks.PRIVACY_POLICY) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (ru) "Приватность" else "隐私政策", fontSize = 12.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl(ProLegalLinks.TERMS_OF_SERVICE) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (ru) "Условия" else "服务条款", fontSize = 12.sp, maxLines = 1)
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
