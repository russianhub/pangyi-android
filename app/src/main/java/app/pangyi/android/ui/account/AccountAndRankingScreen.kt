package app.pangyi.android.ui.account

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.CloudAccountClient
import app.pangyi.android.core.CloudLeaderboardEntry
import app.pangyi.android.core.CloudScoreCalculator
import app.pangyi.android.core.DEFAULT_CLOUD_API_BASE_URL
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.LeaderboardPlatformFilter
import app.pangyi.android.core.PangyiBackupCodec
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import kotlinx.coroutines.launch

private data class OfflineMilestone(val title: String, val targetScore: Int, val badge: String)

private val OFFLINE_MILESTONES = listOf(
    OfflineMilestone("俄语启航者 · A1", 100, "🌱"),
    OfflineMilestone("稳步坚持者 · A2", 300, "📘"),
    OfflineMilestone("流利进阶者 · B1", 600, "🔥"),
    OfflineMilestone("高阶精进者 · B2", 1200, "⚡"),
    OfflineMilestone("旁译俄语大师 · C1", 2500, "👑")
)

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
    val client = remember(prefs.cloudApiBaseUrl) { CloudAccountClient(prefs.cloudApiBaseUrl) }
    val localSummary = remember(prefs.savedVocab, prefs.studyHeatmap) {
        CloudScoreCalculator.compute(prefs)
    }

    var isRegisterMode by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var showRenameBox by remember { mutableStateOf(false) }
    var renameDraft by remember(prefs.cloudDisplayName, prefs.cloudUsername) {
        mutableStateOf(prefs.cloudDisplayName.ifBlank { prefs.cloudUsername })
    }

    var isBusy by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isErrorBanner by remember { mutableStateOf(false) }

    var leaderboard by remember { mutableStateOf<List<CloudLeaderboardEntry>>(emptyList()) }
    var myRankEntry by remember { mutableStateOf<CloudLeaderboardEntry?>(null) }
    var platformFilter by remember { mutableStateOf(LeaderboardPlatformFilter.ALL) }
    var isLoadingBoard by remember { mutableStateOf(false) }
    var boardError by remember { mutableStateOf<String?>(null) }

    var showServerConfig by remember { mutableStateOf(false) }
    var serverUrlDraft by remember(prefs.cloudApiBaseUrl) { mutableStateOf(prefs.cloudApiBaseUrl) }

    val filteredLeaderboard = remember(leaderboard, platformFilter) {
        CloudScoreCalculator.filterLeaderboard(leaderboard, platformFilter)
    }
    val currentUserRankNumber = remember(myRankEntry, leaderboard) {
        myRankEntry?.rank ?: leaderboard.firstOrNull { it.isCurrentUser }?.rank
    }

    fun refreshLeaderboard() {
        scope.launch {
            isLoadingBoard = true
            boardError = null
            val res = client.fetchLeaderboardTop(prefs.cloudAuthToken.ifBlank { null }, limit = 50)
            res.onSuccess { data ->
                leaderboard = data.entries
                myRankEntry = data.myRank
                val rankNow = data.myRank?.rank ?: data.entries.firstOrNull { it.isCurrentUser }?.rank
                if (rankNow != null && rankNow > 0) prefsRepo.updateCloudLastRank(rankNow)
            }.onFailure { err ->
                boardError = err.message ?: "无法连接到云端排行榜"
            }
            isLoadingBoard = false
        }
    }

    LaunchedEffect(prefs.cloudApiBaseUrl, prefs.cloudAuthToken) {
        refreshLeaderboard()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("云账号与双端排行榜", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        val shareText = CloudScoreCalculator.buildShareAchievementText(
                            displayName = prefs.cloudDisplayName.ifBlank { prefs.cloudUsername },
                            summary = localSummary,
                            globalRank = currentUserRankNumber
                        )
                        ExportUtils.sharePlainText(context, "旁译俄语双端战绩", shareText)
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "分享双端战绩")
                    }
                    IconButton(onClick = {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        refreshLeaderboard()
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新排行榜")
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Local Score Banner (unified with iOS)
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("我的学习战力", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "${localSummary.score} 分",
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "生词本 ${localSummary.savedWords} 词 · 打卡 ${localSummary.checkInDays} 天 · 连续 ${localSummary.streakDays} 天 · 近7日练习 ${localSummary.weekActivities} 次",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "双端统一积分规则：生词×10 + 打卡天数×25 + 近7天练习×5（与苹果版完全一致）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Status / Error Banner
            if (statusBanner != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isErrorBanner) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    )
                ) {
                    Text(
                        text = statusBanner!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isErrorBanner) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Cloud Account Card (Login / Register OR Profile + Sync)
            if (!prefs.isCloudLoggedIn) {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("旁译双端云账号（iOS / Android 互通）", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !isRegisterMode,
                                onClick = { isRegisterMode = false; statusBanner = null },
                                label = { Text("账号登录") }
                            )
                            FilterChip(
                                selected = isRegisterMode,
                                onClick = { isRegisterMode = true; statusBanner = null },
                                label = { Text("注册新账号") }
                            )
                        }
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("用户名（3-32位字母/数字/下划线）") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) }
                        )
                        if (isRegisterMode) {
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("排行榜昵称（选填）") }
                            )
                        }
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("密码（至少6位）") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "切换密码可见性"
                                    )
                                }
                            }
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    statusBanner = null
                                    val result = if (isRegisterMode) {
                                        client.register(username, password, displayName)
                                    } else {
                                        client.login(username, password)
                                    }
                                    result.onSuccess { auth ->
                                        prefsRepo.updateCloudSession(
                                            token = auth.token,
                                            username = auth.user.username,
                                            displayName = auth.user.displayName
                                        )
                                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                                        statusBanner = if (isRegisterMode) {
                                            "注册并登录成功！欢迎 ${auth.user.displayName}（已自动上报当前积分）"
                                        } else {
                                            "欢迎回来，${auth.user.displayName}！"
                                        }
                                        isErrorBanner = false
                                        password = ""
                                        client.submitLeaderboard(auth.token, localSummary, auth.user.displayName)
                                        refreshLeaderboard()
                                    }.onFailure { err ->
                                        statusBanner = err.message ?: "操作失败，请检查网络连接"
                                        isErrorBanner = true
                                    }
                                    isBusy = false
                                }
                            },
                            enabled = !isBusy && username.trim().length >= 3 && password.length >= 6,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (isRegisterMode) "注册并接入双端排行榜" else "登录旁译云账号")
                        }
                    }
                }
            } else {
                ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = prefs.cloudDisplayName.ifBlank { prefs.cloudUsername },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "@${prefs.cloudUsername} · 🤖 Android 已连接（与 🍎 iOS 实时互通）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (prefs.cloudLastSyncAt.isNotBlank()) {
                                    Text(
                                        text = "最近云端同步：${prefs.cloudLastSyncAt.take(19).replace('T', ' ')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { showRenameBox = !showRenameBox }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "修改昵称")
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            isBusy = true
                                            client.logout(prefs.cloudAuthToken)
                                            prefsRepo.clearCloudSession()
                                            statusBanner = "已退出当前云账号（本地学习记录完整保留）"
                                            isErrorBanner = false
                                            isBusy = false
                                            refreshLeaderboard()
                                        }
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "退出登录")
                                }
                            }
                        }

                        AnimatedVisibility(visible = showRenameBox) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = renameDraft,
                                    onValueChange = { renameDraft = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text("修改榜单昵称") }
                                )
                                FilledTonalButton(
                                    onClick = {
                                        val clean = renameDraft.trim()
                                        if (clean.isEmpty()) return@FilledTonalButton
                                        scope.launch {
                                            isBusy = true
                                            prefsRepo.updateCloudDisplayName(clean)
                                            val res = client.submitLeaderboard(prefs.cloudAuthToken, localSummary, clean)
                                            res.onSuccess {
                                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                                statusBanner = "昵称已更新为「$clean」并同步至双端榜单"
                                                isErrorBanner = false
                                                showRenameBox = false
                                                refreshLeaderboard()
                                            }.onFailure { err ->
                                                statusBanner = err.message ?: "昵称同步失败"
                                                isErrorBanner = true
                                            }
                                            isBusy = false
                                        }
                                    },
                                    enabled = !isBusy && renameDraft.trim().isNotEmpty()
                                ) {
                                    Text("保存")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "学习后自动上报积分到双端榜",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = prefs.cloudAutoSyncEnabled,
                                onCheckedChange = { enabled ->
                                    haptic.pangyiTap(prefs.hapticsEnabled)
                                    scope.launch { prefsRepo.updateCloudAutoSync(enabled) }
                                }
                            )
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    statusBanner = null
                                    val display = prefs.cloudDisplayName.ifBlank { prefs.cloudUsername }
                                    var addedVocab = 0
                                    var addedDays = 0
                                    var effectivePrefs = prefs

                                    // Step 1: Pull & losslessly merge remote (iOS or Android) snapshot if present
                                    val pullRes = client.pullSyncSnapshot(prefs.cloudAuthToken)
                                    val pull = pullRes.getOrNull()
                                    if (pullRes.isFailure) {
                                        statusBanner = pullRes.exceptionOrNull()?.message ?: "智能双向同步失败：无法连接云端"
                                        isErrorBanner = true
                                        isBusy = false
                                        return@launch
                                    }
                                    if (pull != null && pull.found && !pull.payloadJson.isNullOrBlank()) {
                                        val mergeRes = prefsRepo.mergeCloudSnapshotJson(pull.payloadJson, prefs)
                                        mergeRes.onSuccess { outcome ->
                                            addedVocab = outcome.addedVocabCount
                                            addedDays = outcome.addedCheckInDays
                                            effectivePrefs = prefs.copy(
                                                savedVocab = outcome.mergedVocab,
                                                studyHeatmap = outcome.mergedHeatmap,
                                                recentSearches = outcome.mergedRecentSearches,
                                                examWrongIds = outcome.mergedExamWrongIds
                                            )
                                        }
                                    }

                                    // Step 2: Push combined superset back to cloud
                                    val mergedPayloadJson = PangyiBackupCodec.encode(effectivePrefs)
                                    val pushRes = client.pushSyncSnapshot(prefs.cloudAuthToken, mergedPayloadJson)
                                    pushRes.onSuccess { push ->
                                        prefsRepo.updateCloudLastSyncAt(push.updatedAt)
                                    }

                                    // Step 3: Submit recalculated score to dual-platform leaderboard
                                    val updatedSummary = CloudScoreCalculator.compute(effectivePrefs)
                                    val rankRes = client.submitLeaderboard(prefs.cloudAuthToken, updatedSummary, display)
                                    rankRes.onSuccess { sub ->
                                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                                        prefsRepo.updateCloudLastRank(sub.rank)
                                        statusBanner = "双向智能同步完成！合并新增 $addedVocab 生词 / $addedDays 天打卡，已回传云端 · 全服第 ${sub.rank} 名（${sub.score} 分）"
                                        isErrorBanner = false
                                        refreshLeaderboard()
                                    }.onFailure { err ->
                                        statusBanner = err.message ?: "双向同步部分完成，但积分上报失败"
                                        isErrorBanner = true
                                    }
                                    isBusy = false
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("一键智能双向同步（合并 + 备份 + 排行）")
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        statusBanner = null
                                        val payloadJson = PangyiBackupCodec.encode(prefs)
                                        val res = client.pushSyncSnapshot(prefs.cloudAuthToken, payloadJson)
                                        res.onSuccess { push ->
                                            prefsRepo.updateCloudLastSyncAt(push.updatedAt)
                                            haptic.pangyiConfirm(prefs.hapticsEnabled)
                                            statusBanner = "学习进度（生词本/打卡/错题本）已上传至云端！"
                                            isErrorBanner = false
                                        }.onFailure { err ->
                                            statusBanner = err.message ?: "云端备份上传失败"
                                            isErrorBanner = true
                                        }
                                        isBusy = false
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("云端备份")
                            }
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        isBusy = true
                                        statusBanner = null
                                        val res = client.pullSyncSnapshot(prefs.cloudAuthToken)
                                        res.onSuccess { pull ->
                                            if (!pull.found || pull.payloadJson.isNullOrBlank()) {
                                                statusBanner = "云端暂无该账号的备份快照，请先点击「云端备份」"
                                                isErrorBanner = false
                                            } else {
                                                val restored = prefsRepo.mergeCloudSnapshotJson(pull.payloadJson, prefs)
                                                restored.onSuccess { outcome ->
                                                    if (!pull.updatedAt.isNullOrBlank()) {
                                                        prefsRepo.updateCloudLastSyncAt(pull.updatedAt)
                                                    }
                                                    haptic.pangyiConfirm(prefs.hapticsEnabled)
                                                    val fromPlat = if (outcome.detectedFormat == "ios" || pull.platform == "ios") "🍎 iOS" else "🤖 Android"
                                                    statusBanner = "已从云端（$fromPlat）无损合并：新增 ${outcome.addedVocabCount} 生词 · 新增 ${outcome.addedCheckInDays} 天打卡（当前共 ${outcome.mergedVocab.size} 生词）"
                                                    isErrorBanner = false
                                                }.onFailure {
                                                    statusBanner = "云端快照解析失败，请稍后重试或重新上传备份"
                                                    isErrorBanner = true
                                                }
                                            }
                                        }.onFailure { err ->
                                            statusBanner = err.message ?: "云端拉取失败"
                                            isErrorBanner = true
                                        }
                                        isBusy = false
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("云端恢复")
                            }
                        }
                    }
                }
            }

            // Cross-platform Live Leaderboard + Platform Filter Chips
            Text(
                text = "🍎 iOS · 🤖 Android 双端实时总榜",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LeaderboardPlatformFilter.entries.forEach { f ->
                    val count = CloudScoreCalculator.filterLeaderboard(leaderboard, f).size
                    FilterChip(
                        selected = platformFilter == f,
                        onClick = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            platformFilter = f
                        },
                        label = { Text(if (leaderboard.isNotEmpty()) "${f.labelZh} ($count)" else f.labelZh) }
                    )
                }
            }

            if (myRankEntry != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    )
                ) {
                    LeaderboardRowContent(entry = myRankEntry!!, prefixLabel = "我的排名")
                }
            }

            if (isLoadingBoard) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("正在拉取双端实时排行榜…", style = MaterialTheme.typography.bodyMedium)
                }
            } else if (boardError != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("离线里程碑模式（云端暂未连通）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = boardError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        OFFLINE_MILESTONES.forEach { m ->
                            val reached = localSummary.score >= m.targetScore
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${m.badge} ${m.title}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = if (reached) "已达成 ✓" else "需 ${m.targetScore} 分",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (filteredLeaderboard.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("当前筛选暂无上榜记录", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "登录并点击「立即上报我的积分到双端榜」，成为第一位登榜的旁译俄语学习者！",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredLeaderboard.forEach { entry ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            border = if (entry.isCurrentUser) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            colors = CardDefaults.cardColors(
                                containerColor = if (entry.isCurrentUser) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            )
                        ) {
                            LeaderboardRowContent(entry = entry)
                        }
                    }
                }
            }

            // Collapsible Advanced Server Endpoint
            OutlinedButton(
                onClick = { showServerConfig = !showServerConfig },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(if (showServerConfig) "收起云端节点设置" else "高级：云端同步节点地址")
            }
            AnimatedVisibility(visible = showServerConfig) {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Cloudflare Workers 接口地址（与 iOS 端共享）", style = MaterialTheme.typography.labelMedium)
                        OutlinedTextField(
                            value = serverUrlDraft,
                            onValueChange = { serverUrlDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        prefsRepo.updateCloudApiBaseUrl(serverUrlDraft)
                                        Toast.makeText(context, "云端接口地址已保存", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) { Text("保存地址") }
                            TextButton(
                                onClick = {
                                    serverUrlDraft = DEFAULT_CLOUD_API_BASE_URL
                                    scope.launch { prefsRepo.updateCloudApiBaseUrl(DEFAULT_CLOUD_API_BASE_URL) }
                                }
                            ) { Text("恢复默认") }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LeaderboardRowContent(
    entry: CloudLeaderboardEntry,
    prefixLabel: String? = null
) {
    val rankBadge = when (entry.rank) {
        1 -> "🥇"
        2 -> "🥈"
        3 -> "🥉"
        else -> "#${entry.rank}"
    }
    val platformBadge = when (entry.platform.lowercase()) {
        "ios" -> "🍎 iOS"
        "android" -> "🤖 Android"
        else -> "🌐 ${entry.platform}"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = rankBadge,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(40.dp)
            )
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (prefixLabel != null) "$prefixLabel · ${entry.displayName}" else entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = platformBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "生词 ${entry.savedWords} · 打卡 ${entry.checkInDays} 天 · 连胜 ${entry.streakDays} 天",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = "${entry.score} 分",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
