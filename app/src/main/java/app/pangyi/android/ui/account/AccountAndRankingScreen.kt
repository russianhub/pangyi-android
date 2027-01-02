package app.pangyi.android.ui.account

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.ArenaLeaderboardEntry
import app.pangyi.android.core.ArenaLeaderboardResponse
import app.pangyi.android.core.ArenaLeaderboardScope
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.PangyiAvatar
import app.pangyi.android.core.PangyiRussianMottos
import app.pangyi.android.core.PangyiStudyGoal
import androidx.compose.material3.Switch
import app.pangyi.android.core.CloudAccountClient
import app.pangyi.android.core.CloudScoreCalculator
import app.pangyi.android.core.CloudSyncConflictException
import app.pangyi.android.core.CrossPlatformSyncBridge
import app.pangyi.android.core.StudyArenaClient
import java.util.UUID
import app.pangyi.android.core.StudyArenaFallbackBuilder
import app.pangyi.android.core.StudyCheerType
import app.pangyi.android.core.TransSiberianStation
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.theme.PangyiArenaEnd
import app.pangyi.android.ui.theme.PangyiArenaStart
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
import kotlinx.coroutines.launch

/**
 * 1:1 mirror of iOS `StudyArenaViews.swift` + `AuthAccountViews.swift` (西伯利亚自习风云榜 & 旁译统一账号).
 * Connects to the exact same `/v1/arena/...` endpoints as iOS and seamlessly falls back to the
 * identical Trans-Siberian companion board when offline (never showing raw HTTP 404/405 errors).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountAndRankingScreen(
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight
    val ru = prefs.usesRussianUi
    val client = remember(prefs.cloudApiBaseUrl, ru) { StudyArenaClient(prefs.cloudApiBaseUrl, ru = ru) }
    val cloudClient = remember(prefs.cloudApiBaseUrl, ru) { CloudAccountClient(prefs.cloudApiBaseUrl, ru = ru) }
    var syncBusy by remember { mutableStateOf(false) }
    var syncStatusText by remember { mutableStateOf<String?>(null) }

    var selectedScope by remember { mutableStateOf(ArenaLeaderboardScope.TODAY) }
    var selectedGoal by remember { mutableStateOf(PangyiStudyGoal.ALL) }
    var board by remember { mutableStateOf<ArenaLeaderboardResponse?>(null) }
    var cheeredIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loadingBoard by remember { mutableStateOf(false) }

    // Auth form state
    var showAuthPanel by remember { mutableStateOf(!prefs.isCloudLoggedIn) }
    var isRegisterMode by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf(prefs.cloudUsername) }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf(prefs.cloudDisplayName) }
    var selectedAvatarId by remember { mutableStateOf(prefs.cloudAvatarId) }
    var selectedStudyGoal by remember { mutableStateOf(prefs.cloudStudyGoal) }
    var selectedMottoRu by remember { mutableStateOf(prefs.cloudMottoRu) }
    var authBusy by remember { mutableStateOf(false) }
    var authHint by remember { mutableStateOf<String?>(null) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deleteBusy by remember { mutableStateOf(false) }

    val myStation = remember(prefs.focusTotalSeconds) {
        TransSiberianStation.forTotalSeconds(prefs.focusTotalSeconds)
    }

    fun buildFallbackBoard(): ArenaLeaderboardResponse {
        return StudyArenaFallbackBuilder.build(
            scope = selectedScope,
            goal = selectedGoal,
            displayName = prefs.cloudDisplayName.ifBlank { prefs.cloudUsername },
            avatarId = prefs.cloudAvatarId,
            studyGoal = prefs.cloudStudyGoal,
            mottoRu = prefs.cloudMottoRu,
            myTodaySeconds = prefs.effectiveTodayFocusSeconds,
            myWeekSeconds = prefs.effectiveTodayFocusSeconds,
            myTotalSeconds = prefs.focusTotalSeconds,
            cheeredIds = cheeredIds
        )
    }

    fun loadLeaderboard() {
        scope.launch {
            loadingBoard = true
            val res = client.fetchLeaderboard(
                scope = selectedScope,
                goal = selectedGoal,
                token = prefs.cloudAuthToken.ifBlank { null }
            )
            board = res.getOrElse { buildFallbackBoard() }
            loadingBoard = false
        }
    }

    LaunchedEffect(selectedScope, selectedGoal, prefs.cloudAuthToken, prefs.cloudLeaderboardPublic, prefs.focusTotalSeconds) {
        loadLeaderboard()
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { if (!deleteBusy) showDeleteAccountDialog = false },
            title = { Text(if (ru) "Удалить аккаунт навсегда?" else "确认永久注销账号？", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (ru) "Будут безвозвратно удалены облачный профиль, все записи в рейтинге и синхронизированные данные."
                    else "注销后将删除云端账号、所有排行榜公开记录与同步数据，且不可恢复。"
                )
            },
            confirmButton = {
                Button(
                    enabled = !deleteBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        scope.launch {
                            deleteBusy = true
                            val tok = prefs.cloudAuthToken
                            val delRes = if (tok.isNotBlank()) client.deleteAccount(tok) else Result.success(Unit)
                            deleteBusy = false
                            delRes.onSuccess {
                                showDeleteAccountDialog = false
                                board = null
                                cheeredIds = emptySet()
                                prefsRepo.clearCloudSession()
                                Toast.makeText(
                                    context,
                                    if (ru) "Аккаунт удалён и скрыт из рейтинга" else "账号已注销并从所有公开排行榜移除",
                                    Toast.LENGTH_SHORT
                                ).show()
                                loadLeaderboard()
                            }.onFailure { err ->
                                showDeleteAccountDialog = false
                                Toast.makeText(
                                    context,
                                    if (ru) "Ошибка удаления: ${err.message ?: "проверьте сеть"}" else "注销失败：${err.message ?: "请检查网络"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(
                        if (deleteBusy) {
                            if (ru) "Удаление…" else "注销中…"
                        } else {
                            if (ru) "Удалить" else "确认注销"
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(enabled = !deleteBusy, onClick = { showDeleteAccountDialog = false }) {
                    Text(if (ru) "Отмена" else "取消")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (ru) "Транссибирский рейтинг" else "西伯利亚自习风云榜", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (ru) "Назад" else "返回")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        loadLeaderboard()
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = if (ru) "Обновить" else "刷新榜单")
                    }
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        val rankText = board?.myEntry?.rank?.let { if (ru) "#$it" else "第 #$it 名" } ?: if (ru) "В пути" else "启程中"
                        val share = if (ru) {
                            "🚂 Pangyi · Транссибирский рейтинг\n" +
                                "Станция: ${myStation.emoji} ${myStation.nameRu}\n" +
                                "Сегодня: ${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds, ru = true)} · Место: $rankText\n" +
                                "Девиз: ${prefs.cloudMottoRu}"
                        } else {
                            "🚂 旁译俄语 · 西伯利亚自习风云榜\n" +
                                "当前站点：${myStation.emoji} ${myStation.nameZh}\n" +
                                "今日专注：${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds)} · 当前排名：$rankText\n" +
                                "俄语座右铭：${prefs.cloudMottoRu}"
                        }
                        ExportUtils.sharePlainText(
                            context,
                            if (ru) "Отчёт о занятиях Pangyi" else "旁译俄语自习战报",
                            share
                        )
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = if (ru) "Поделиться" else "分享战报")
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
            // MARK: - Dark-Navy Trans-Siberian Station Hero Card (1:1 iOS)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(PangyiArenaStart, PangyiArenaEnd)))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.size(50.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = PangyiAvatar.resolved(prefs.cloudAvatarId).emoji,
                                        fontSize = 26.sp
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = if (prefs.isCloudLoggedIn) {
                                        prefs.cloudDisplayName.ifBlank { prefs.cloudUsername }
                                    } else {
                                        "游客伴学模式 · 点右侧登录互通"
                                    },
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${myStation.emoji} ${myStation.nameZh}",
                                    color = Color(0xFFFFD580),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.clickable {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                showAuthPanel = !showAuthPanel
                            }
                        ) {
                            Text(
                                text = if (prefs.isCloudLoggedIn) (if (ru) "Профиль" else "资料") else (if (ru) "Войти" else "登录"),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Railway progress bar to next Trans-Siberian station
                    val nextSt = myStation.nextStation
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { myStation.progressToNext(prefs.focusTotalSeconds) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color(0xFFFF9C66),
                            trackColor = Color.White.copy(alpha = 0.2f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (ru) {
                                    "Сегодня ${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds, ru = true)}"
                                } else {
                                    "今日专注 ${StudyArenaFallbackBuilder.formatDuration(prefs.effectiveTodayFocusSeconds)}"
                                },
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp
                            )
                            Text(
                                text = if (nextSt != null) {
                                    if (ru) {
                                        "До ${nextSt.emoji}${nextSt.nameRu}: ${myStation.minutesToNext(prefs.focusTotalSeconds)} мин"
                                    } else {
                                        "距 ${nextSt.emoji}${nextSt.nameZh.substringBefore(" ·")} 还差 ${myStation.minutesToNext(prefs.focusTotalSeconds)} 分钟"
                                    }
                                } else {
                                    if (ru) "Конечная станция 🌌" else "已抵达终点站 🌌"
                                },
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // MARK: - Collapsible Auth / Profile Card (iOS AuthAccountViews)
            if (showAuthPanel) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!prefs.isCloudLoggedIn) {
                            Text(
                                text = if (ru) "Единый аккаунт Pangyi (iOS / Android)" else "旁译双端统一账号（iOS / Android 互通）",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !isRegisterMode,
                                    onClick = { isRegisterMode = false; authHint = null },
                                    label = { Text(if (ru) "Вход" else "账号登录") }
                                )
                                FilterChip(
                                    selected = isRegisterMode,
                                    onClick = { isRegisterMode = true; authHint = null },
                                    label = { Text(if (ru) "Регистрация" else "注册新账号") }
                                )
                            }
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text(if (ru) "Логин (3–32 латиница/цифры/_)" else "用户名（3-32位字母/数字/下划线）") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text(if (ru) "Пароль (от 6 символов)" else "密码（至少6位）") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (isRegisterMode) {
                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    label = { Text(if (ru) "Имя в рейтинге (необяз.)" else "排行榜昵称（选填）") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (ru) "Вход выполнен: @${prefs.cloudUsername}" else "已登录 @${prefs.cloudUsername}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (ru) "Синхронизация профиля, цели и времени с iOS" else "与苹果版实时同步头像、目标与自习学时",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            val tok = prefs.cloudAuthToken
                                            if (tok.isNotBlank()) {
                                                client.logout(tok)
                                                cloudClient.logout(tok)
                                            }
                                            board = null
                                            cheeredIds = emptySet()
                                            prefsRepo.clearCloudSession()
                                            Toast.makeText(
                                                context,
                                                if (ru) "Вы вышли из облачного аккаунта" else "已安全退出云账号",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            loadLeaderboard()
                                        }
                                    }) {
                                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(if (ru) " Выйти" else " 退出")
                                    }
                                    TextButton(
                                        enabled = !deleteBusy,
                                        onClick = { showDeleteAccountDialog = true }
                                    ) {
                                        Text(if (ru) "Удалить" else "注销", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        // 12 Russian Avatars (exact iOS PangyiAvatar set)
                        Text(
                            text = if (ru) "Выберите аватар" else "选择俄式专属头像",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PangyiAvatar.entries.forEach { av ->
                                val selected = selectedAvatarId == av.id
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.background,
                                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                    else BorderStroke(1.dp, cardBorder),
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.pangyiTap(prefs.hapticsEnabled)
                                            selectedAvatarId = av.id
                                            scope.launch {
                                                prefsRepo.updateArenaProfile(
                                                    displayName.ifBlank { prefs.cloudDisplayName },
                                                    av.id,
                                                    selectedStudyGoal,
                                                    selectedMottoRu
                                                )
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(av.emoji, fontSize = 22.sp)
                                    }
                                }
                            }
                        }

                        // Study goal chips
                        Text(
                            text = if (ru) "Цель обучения" else "学习目标",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PangyiStudyGoal.selectable.forEach { g ->
                                FilterChip(
                                    selected = selectedStudyGoal == g.id,
                                    onClick = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        selectedStudyGoal = g.id
                                        scope.launch {
                                            prefsRepo.updateArenaProfile(
                                                displayName.ifBlank { prefs.cloudDisplayName },
                                                selectedAvatarId,
                                                g.id,
                                                selectedMottoRu
                                            )
                                        }
                                    },
                                    label = { Text(g.titleZh) }
                                )
                            }
                        }

                        // 8 Russian Mottos (exact iOS PangyiRussianMottos)
                        Text(
                            text = if (ru) "Девиз на русском" else "俄语学习座右铭",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PangyiRussianMottos.all.forEach { motto ->
                                FilterChip(
                                    selected = selectedMottoRu == motto.ruStressed,
                                    onClick = {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        selectedMottoRu = motto.ruStressed
                                        scope.launch {
                                            prefsRepo.updateArenaProfile(
                                                displayName.ifBlank { prefs.cloudDisplayName },
                                                selectedAvatarId,
                                                selectedStudyGoal,
                                                motto.ruStressed
                                            )
                                            if (prefs.isCloudLoggedIn) {
                                                client.updateProfile(
                                                    token = prefs.cloudAuthToken,
                                                    displayName = displayName.ifBlank { prefs.cloudDisplayName },
                                                    avatarId = selectedAvatarId,
                                                    studyGoal = selectedStudyGoal,
                                                    mottoRu = motto.ruStressed
                                                )
                                            }
                                        }
                                    },
                                    label = { Text(motto.zh) }
                                )
                            }
                        }

                        authHint?.let { hint ->
                            Text(
                                text = hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (!prefs.isCloudLoggedIn) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        authBusy = true
                                        authHint = null
                                        val res = if (isRegisterMode) {
                                            client.register(
                                                username = username,
                                                password = password,
                                                displayName = displayName.ifBlank { username },
                                                avatarId = selectedAvatarId,
                                                studyGoal = selectedStudyGoal,
                                                mottoRu = selectedMottoRu
                                            )
                                        } else {
                                            client.login(account = username, password = password)
                                        }
                                        authBusy = false
                                        res.onSuccess { resp ->
                                            if (resp.token.isNotBlank()) {
                                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                                prefsRepo.updateCloudSession(
                                                    token = resp.token,
                                                    username = resp.user.username.ifBlank { username.trim() },
                                                    displayName = resp.user.displayName.ifBlank { displayName.ifBlank { username.trim() } },
                                                    avatarId = resp.user.avatarId,
                                                    studyGoal = resp.user.studyGoal,
                                                    mottoRu = resp.user.mottoRu,
                                                    userId = resp.user.id,
                                                    leaderboardPublic = resp.user.isLeaderboardPublic
                                                )
                                                password = ""
                                                showAuthPanel = false
                                                Toast.makeText(
                                                    context,
                                                    if (ru) "Вход выполнен, синхронизация с iOS активна!" else "登录成功，已与苹果版互通！",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                                loadLeaderboard()
                                            } else {
                                                authHint = resp.message ?: if (ru) "Проверьте логин и пароль" else "请检查用户名和密码"
                                            }
                                        }.onFailure { err ->
                                            authHint = err.message ?: if (ru) {
                                                "Нет связи с сервером, включён локальный Транссибирский рейтинг."
                                            } else {
                                                "无法连接云端服务，当前已自动启用本地西伯利亚伴学榜。"
                                            }
                                        }
                                    }
                                },
                                enabled = !authBusy && username.trim().length >= 3 && password.length >= 6,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (authBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Text(
                                        if (isRegisterMode) {
                                            if (ru) "Создать аккаунт и войти в рейтинг" else "注册并加入西伯利亚风云榜"
                                        } else {
                                            if (ru) "Войти в аккаунт Pangyi" else "登录旁译账号"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // MARK: - Cross-Platform Cloud Sync v2 Card (iOS <-> Android, Explicit Authorization)
            if (prefs.isCloudLoggedIn) {
                val switchedAccount = prefs.cloudLastSyncedUserId.isNotBlank() &&
                    prefs.cloudUserId.isNotBlank() &&
                    prefs.cloudLastSyncedUserId != prefs.cloudUserId

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (ru) "Облачная синхронизация (iOS ↔ Android · v2)" else "双端云同步（iOS ↔ Android · 协议 v2）",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (prefs.cloudLastSyncAt.isNotBlank()) {
                                        if (ru) {
                                            "Последняя: ${prefs.cloudLastSyncAt.take(19).replace('T', ' ')} · rev #${prefs.cloudSyncRevision}"
                                        } else {
                                            "上次同步：${prefs.cloudLastSyncAt.take(19).replace('T', ' ')} · rev #${prefs.cloudSyncRevision}"
                                        }
                                    } else {
                                        if (ru) {
                                            "Словарь, повторение, книги, тесты, заметки и календарь между устройствами"
                                        } else {
                                            "支持生词本、复习进度、词书、错题成绩、阅读笔记与打卡跨端互通"
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.cloudSyncAuthorized,
                                onCheckedChange = { granted ->
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch {
                                        prefsRepo.updateCloudSyncAuthorized(granted)
                                        syncStatusText = if (granted) {
                                            if (ru) "Синхронизация разрешена. Нажмите кнопку ниже для обмена данными."
                                            else "已授权跨端云同步，点击下方按钮立即执行双向同步。"
                                        } else {
                                            if (ru) "Синхронизация приостановлена; данные хранятся только на устройстве."
                                            else "已暂停云同步，数据仅保存在本机。"
                                        }
                                    }
                                }
                            )
                        }

                        if (switchedAccount) {
                            Text(
                                text = if (ru) {
                                    "Обнаружена смена аккаунта: сначала нажмите «Только скачать», чтобы локальные записи прошлого аккаунта не перезаписали новый."
                                } else {
                                    "检测到切换了云账号：建议先「仅拉取合并」拉取当前账号的云端数据，避免旧账号本地记录覆盖新账号。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        if (prefs.cloudSyncAuthorized) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        syncBusy = true
                                        syncStatusText = if (ru) "Загрузка снимка и объединение v2…" else "正在拉取云端快照并执行 v2 增量合并…"
                                        val token = prefs.cloudAuthToken
                                        var workingPrefs = prefs
                                        var baseRev = prefs.cloudSyncRevision

                                        val pullRes = cloudClient.pullSyncSnapshot(token)
                                        pullRes.onSuccess { pulled ->
                                            if (pulled.found && !pulled.payloadJson.isNullOrBlank()) {
                                                val merged = prefsRepo.mergeCloudSnapshotJson(
                                                    rawJson = pulled.payloadJson,
                                                    currentPrefs = workingPrefs,
                                                    remoteRevision = pulled.revision,
                                                    syncedAtISO = pulled.updatedAt
                                                )
                                                merged.onSuccess { out ->
                                                    baseRev = pulled.revision
                                                    workingPrefs = workingPrefs.copy(
                                                        savedVocab = out.mergedVocab,
                                                        studyHeatmap = out.mergedHeatmap,
                                                        recentSearches = out.mergedRecentSearches,
                                                        examWrongIds = out.mergedExamWrongIds,
                                                        favoriteSentences = out.mergedSentences,
                                                        wordbookProgress = out.mergedWordbookProgress,
                                                        examScores = out.mergedExamScores,
                                                        readingProgress = out.mergedReadingProgress,
                                                        readingNotes = out.mergedReadingNotes,
                                                        focusTotalSeconds = out.mergedFocusTotalSeconds,
                                                        unlockedAchievements = out.mergedAchievements,
                                                        syncTombstones = out.mergedTombstones
                                                    )
                                                }
                                            }
                                        }

                                        val payloadJson = CrossPlatformSyncBridge.encodeV2(workingPrefs)
                                        val idemKey = UUID.randomUUID().toString()
                                        var pushRes = cloudClient.pushSyncSnapshot(
                                            token = token,
                                            payloadJson = payloadJson,
                                            schemaVersion = 2,
                                            baseRevision = baseRev,
                                            idempotencyKey = idemKey
                                        )

                                        // Automatic 1x conflict merge & retry on HTTP 409 sync_conflict
                                        val err = pushRes.exceptionOrNull()
                                        if (err is CloudSyncConflictException && !err.conflict.payloadJson.isNullOrBlank()) {
                                            val reMerged = prefsRepo.mergeCloudSnapshotJson(
                                                rawJson = err.conflict.payloadJson,
                                                currentPrefs = workingPrefs,
                                                remoteRevision = err.conflict.serverRevision,
                                                syncedAtISO = err.conflict.updatedAt
                                            )
                                            if (reMerged.isSuccess) {
                                                val out = reMerged.getOrThrow()
                                                val retryPrefs = workingPrefs.copy(
                                                    savedVocab = out.mergedVocab,
                                                    studyHeatmap = out.mergedHeatmap,
                                                    recentSearches = out.mergedRecentSearches,
                                                    examWrongIds = out.mergedExamWrongIds,
                                                    favoriteSentences = out.mergedSentences,
                                                    wordbookProgress = out.mergedWordbookProgress,
                                                    examScores = out.mergedExamScores,
                                                    readingProgress = out.mergedReadingProgress,
                                                    readingNotes = out.mergedReadingNotes,
                                                    focusTotalSeconds = out.mergedFocusTotalSeconds,
                                                    unlockedAchievements = out.mergedAchievements,
                                                    syncTombstones = out.mergedTombstones
                                                )
                                                pushRes = cloudClient.pushSyncSnapshot(
                                                    token = token,
                                                    payloadJson = CrossPlatformSyncBridge.encodeV2(retryPrefs),
                                                    schemaVersion = 2,
                                                    baseRevision = err.conflict.serverRevision,
                                                    idempotencyKey = UUID.randomUUID().toString()
                                                )
                                            }
                                        }

                                        pushRes.onSuccess { pushed ->
                                            prefsRepo.recordCloudSyncState(
                                                revision = pushed.revision,
                                                syncedAtISO = pushed.updatedAt,
                                                userId = prefs.cloudUserId.ifBlank { prefs.cloudUsername }
                                            )
                                            val summary = CloudScoreCalculator.compute(workingPrefs)
                                            cloudClient.submitLeaderboard(
                                                token = token,
                                                summary = summary,
                                                displayName = prefs.cloudDisplayName.ifBlank { prefs.cloudUsername }
                                            )
                                            haptic.pangyiConfirm(prefs.hapticsEnabled)
                                            syncStatusText = if (ru) {
                                                "Синхронизировано (rev #${pushed.revision}, iOS ↔ Android)"
                                            } else {
                                                "双向同步成功（rev #${pushed.revision}，已与 iOS 端互通）"
                                            }
                                        }.onFailure { pushErr ->
                                            syncStatusText = if (ru) "Ошибка синхронизации: ${pushErr.message}" else "同步未完成：${pushErr.message}"
                                        }
                                        syncBusy = false
                                    }
                                },
                                enabled = !syncBusy,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    if (syncBusy) {
                                        if (ru) "Синхронизация…" else "同步中…"
                                    } else {
                                        if (ru) "Двусторонняя синхронизация (iOS ↔ Android)" else "一键智能双向同步（iOS ↔ Android）"
                                    }
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            syncBusy = true
                                            val res = cloudClient.pullSyncSnapshot(prefs.cloudAuthToken)
                                            res.onSuccess { pulled ->
                                                if (!pulled.found || pulled.payloadJson.isNullOrBlank()) {
                                                    syncStatusText = if (ru) "В облаке пока нет снимка для этого аккаунта." else "云端暂无该账号的同步快照。"
                                                } else {
                                                    val merged = prefsRepo.mergeCloudSnapshotJson(
                                                        rawJson = pulled.payloadJson,
                                                        currentPrefs = prefs,
                                                        remoteRevision = pulled.revision,
                                                        syncedAtISO = pulled.updatedAt
                                                    )
                                                    merged.onSuccess { out ->
                                                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                                                        syncStatusText = if (ru) {
                                                            "Объединено (${out.detectedFormat}): +${out.addedVocabCount} слов, +${out.addedCheckInDays} дн., удалено ${out.deletedVocabCount}"
                                                        } else {
                                                            "拉取合并完成（${out.detectedFormat}）：+${out.addedVocabCount} 生词，+${out.addedCheckInDays} 打卡日，删除同步 ${out.deletedVocabCount} 条"
                                                        }
                                                    }.onFailure { e ->
                                                        syncStatusText = if (ru) "Ошибка разбора снимка: ${e.message}" else "快照解析失败：${e.message}"
                                                    }
                                                }
                                            }.onFailure { e ->
                                                syncStatusText = if (ru) "Ошибка загрузки: ${e.message}" else "拉取失败：${e.message}"
                                            }
                                            syncBusy = false
                                        }
                                    },
                                    enabled = !syncBusy,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(if (ru) "Только скачать" else "仅拉取合并")
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            syncBusy = true
                                            val payload = CrossPlatformSyncBridge.encodeV2(prefs)
                                            val res = cloudClient.pushSyncSnapshot(
                                                token = prefs.cloudAuthToken,
                                                payloadJson = payload,
                                                schemaVersion = 2,
                                                baseRevision = if (switchedAccount) null else prefs.cloudSyncRevision
                                            )
                                            res.onSuccess { pushed ->
                                                prefsRepo.recordCloudSyncState(
                                                    revision = pushed.revision,
                                                    syncedAtISO = pushed.updatedAt,
                                                    userId = prefs.cloudUserId.ifBlank { prefs.cloudUsername }
                                                )
                                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                                syncStatusText = if (ru) "Загружено в облако (rev #${pushed.revision})" else "上传成功（rev #${pushed.revision}）"
                                            }.onFailure { e ->
                                                syncStatusText = if (ru) "Ошибка загрузки: ${e.message}" else "上传失败：${e.message}"
                                            }
                                            syncBusy = false
                                        }
                                    },
                                    enabled = !syncBusy,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(if (ru) "Только загрузить" else "仅上传备份")
                                }
                            }
                        } else {
                            Text(
                                text = if (ru) "Включите переключатель выше, чтобы разрешить облачную синхронизацию." else "打开右上角开关以明确授权将本机学习记录加密同步到旁译云端。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        syncStatusText?.takeIf { it.isNotBlank() }?.let { status ->
                            Text(
                                text = status,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // MARK: - Scope & Goal Filters (exact iOS StudyArenaViews)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArenaLeaderboardScope.entries.forEach { sc ->
                    FilterChip(
                        selected = selectedScope == sc,
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            selectedScope = sc
                        },
                        label = { Text(sc.titleZh) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PangyiStudyGoal.entries.forEach { g ->
                    FilterChip(
                        selected = selectedGoal == g,
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            selectedGoal = g
                        },
                        label = { Text(g.titleZh) }
                    )
                }
            }

            // MARK: - Ranked Leaderboard List
            val currentBoard = board
            if (loadingBoard && currentBoard == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (currentBoard != null) {
                if (currentBoard.isOfflineFallback) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = if (ru) {
                                "🚂 Офлайн-режим Транссиба (онлайн-рейтинг откроется после синхронизации)"
                            } else {
                                "🚂 当前为西伯利亚伴学模式（云端同步就绪后自动切换全服实时榜单）"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (currentBoard.nextTargetName != null && currentBoard.nextTargetGapSeconds > 0) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = if (ru) {
                                "🔥 Ещё ${StudyArenaFallbackBuilder.formatDuration(currentBoard.nextTargetGapSeconds, ru = true)}, чтобы обогнать ${currentBoard.nextTargetName}"
                            } else {
                                "🔥 再专注 ${StudyArenaFallbackBuilder.formatDuration(currentBoard.nextTargetGapSeconds)} 即可超越 ${currentBoard.nextTargetName}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                if (currentBoard.entries.size >= 3) {
                    val top3 = currentBoard.entries.take(3)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        listOf(top3[1], top3[0], top3[2]).forEachIndexed { colIdx, item ->
                            val isCrown = colIdx == 1
                            val medal = when (item.rank) {
                                1 -> "🥇"
                                2 -> "🥈"
                                else -> "🥉"
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    if (isCrown) 1.5.dp else 1.dp,
                                    if (isCrown) Color(0xFFF59E0B) else cardBorder
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = if (isCrown) 14.dp else 10.dp, horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(medal, fontSize = if (isCrown) 22.sp else 18.sp)
                                    Text(PangyiAvatar.resolved(item.avatarId).emoji, fontSize = if (isCrown) 28.sp else 24.sp)
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = StudyArenaFallbackBuilder.formatDuration(item.focusSeconds, ru = ru),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                currentBoard.entries.forEach { entry ->
                    ArenaLearnerRowCard(
                        entry = entry,
                        isSelfPro = prefs.isProActive,
                        ru = ru,
                        border = cardBorder,
                        cheered = entry.cheeredByMeToday || entry.userId in cheeredIds,
                        onCheer = {
                            haptic.pangyiConfirm(prefs.hapticsEnabled)
                            cheeredIds = cheeredIds + entry.userId
                            Toast.makeText(
                                context,
                                if (ru) "🍵 Вы угостили чаем ${entry.displayName}!" else StudyCheerType.TEA.toastZh(entry.displayName),
                                Toast.LENGTH_SHORT
                            ).show()
                            if (prefs.isCloudLoggedIn && !currentBoard.isOfflineFallback) {
                                scope.launch {
                                    client.cheer(prefs.cloudAuthToken, entry.userId, StudyCheerType.TEA)
                                }
                            } else {
                                board = buildFallbackBoard()
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ArenaLearnerRowCard(
    entry: ArenaLeaderboardEntry,
    isSelfPro: Boolean = false,
    ru: Boolean = false,
    border: Color,
    cheered: Boolean,
    onCheer: () -> Unit
) {
    val rankBadge = when (entry.rank) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> "#${entry.rank}"
    }
    val station = TransSiberianStation.resolved(entry.station.id)
    val avatar = PangyiAvatar.resolved(entry.avatarId)
    val showProBadge = entry.isPro || "pro_express" in entry.badges || (entry.isMe && isSelfPro)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (entry.isMe) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (entry.isMe) 1.5.dp else 1.dp,
            color = if (entry.isMe) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = rankBadge,
                fontSize = if (entry.rank <= 3) 20.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(width = 30.dp, height = 26.dp)
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(avatar.emoji, fontSize = 20.sp)
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (showProBadge) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFD97706)
                        ) {
                            Text(
                                text = "PRO",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (entry.isLiveNow) {
                        Text(
                            text = "🟢 ${StudyArenaFallbackBuilder.activityLabelZh(entry.currentActivity)}",
                            fontSize = 11.sp,
                            color = Color(0xFF15803D),
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = if (ru) {
                        "${station.emoji} ${station.nameRu} · ${StudyArenaFallbackBuilder.formatDuration(entry.focusSeconds, ru = true)}"
                    } else {
                        "${station.emoji} ${station.nameZh.substringBefore(" ·")} · ${StudyArenaFallbackBuilder.formatDuration(entry.focusSeconds)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!entry.isMe) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (cheered) MaterialTheme.colorScheme.surfaceVariant
                    else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.clickable(enabled = !cheered, onClick = onCheer)
                ) {
                    Text(
                        text = if (cheered) "🍵 ${entry.cheersReceived}" else if (ru) "🍵 Чай" else "🍵 递红茶",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (cheered) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
