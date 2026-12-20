package app.pangyi.android.ui.home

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.CloudScoreCalculator
import app.pangyi.android.core.EbbinghausEngine
import app.pangyi.android.core.LexiconStatus
import app.pangyi.android.core.OfflineDataRepository
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiTap
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyHomeScreen(
    prefs: AppPreferences,
    offlineRepo: OfflineDataRepository,
    lexiconStatus: LexiconStatus,
    tts: RussianTtsManager,
    onOpenDictionary: (String) -> Unit,
    onOpenAlphabet: () -> Unit,
    onOpenLearnTab: () -> Unit,
    onOpenReviewTab: () -> Unit,
    onOpenAccountRanking: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var spotlightOffset by remember { mutableIntStateOf(0) }
    val spotlight = remember(offlineRepo.coreLexicon.entries, spotlightOffset) {
        EbbinghausEngine.dailySpotlight(
            offlineRepo.coreLexicon.entries,
            todayEpochDay = LocalDate.now().toEpochDay() + spotlightOffset
        )
    }
    val stats = remember(prefs.savedVocab, prefs.studyHeatmap) {
        EbbinghausEngine.computeDashboardStats(prefs.savedVocab, prefs.studyHeatmap)
    }
    val scoreSummary = remember(prefs.savedVocab, prefs.studyHeatmap) {
        CloudScoreCalculator.compute(prefs)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("旁译俄语 · Pangyi", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (lexiconStatus.ruZhReady) {
                                "离线词库就绪 · ${lexiconStatus.totalOfflineEntries} 词"
                            } else {
                                "核心离线词库就绪 · ${lexiconStatus.coreFallbackCount} 词"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("输入俄语（含变格变位）或中文秒查…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    onOpenDictionary(query.trim())
                }),
                trailingIcon = {
                    if (query.isNotBlank()) {
                        FilledTonalButton(
                            onClick = { onOpenDictionary(query.trim()) },
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Text("查词")
                        }
                    }
                }
            )

            if (prefs.recentSearches.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    prefs.recentSearches.take(6).forEach { recent ->
                        SuggestionChip(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                onOpenDictionary(recent)
                            },
                            label = { Text(recent) }
                        )
                    }
                }
            }

            // Cross-platform Cloud Account & Live Leaderboard Banner
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptic.pangyiTap(prefs.hapticsEnabled)
                        onOpenAccountRanking()
                    },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Column {
                            Text(
                                text = if (prefs.isCloudLoggedIn) {
                                    "云账号：${prefs.cloudDisplayName.ifBlank { prefs.cloudUsername }} · 双端排行榜"
                                } else {
                                    "登录旁译云账号 · 与苹果版实时排行互通"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (prefs.isCloudLoggedIn && prefs.cloudLastRank > 0) {
                                "全服第 #${prefs.cloudLastRank} 名 · 战力 ${scoreSummary.score} 分 · 🍎 iOS / 🤖 Android 互通"
                            } else {
                                "当前战力 ${scoreSummary.score} 分 · 支持 🍎 iOS / 🤖 Android 跨端同步"
                            },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiary
                    ) {
                        Text(
                            text = if (prefs.isCloudLoggedIn) "看榜单" else "去登录",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Daily Spotlight Card with Next-Word Flipper
            if (spotlight != null) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    )
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "今日一词 · Слово дня",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            TextButton(onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                spotlightOffset++
                            }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Text(" 换一词")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        StressedRussianText(
                            text = spotlight.stress.ifBlank { spotlight.lemma },
                            prefs = prefs,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${spotlight.pos} · ${spotlight.gloss}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(Modifier.height(12.dp))
                        RussianSpeakControls(
                            onSpeakNormal = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(spotlight.lemma, prefs.speechRate.toFloat(), false)
                            },
                            onSpeakSlow = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                tts.speak(spotlight.lemma, prefs.speechRate.toFloat(), true)
                            }
                        )
                    }
                }
            }

            Text(
                text = "快捷学习入口",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickEntryCard(
                    title = "33 俄语字母",
                    subtitle = "印刷/手写对照 · 10题测验",
                    icon = Icons.Rounded.Spellcheck,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAlphabet
                )
                QuickEntryCard(
                    title = "离线专业词典",
                    subtitle = "21万俄汉 · 9.8万汉俄",
                    icon = Icons.Rounded.Translate,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenDictionary("") }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickEntryCard(
                    title = "艾宾浩斯复习",
                    subtitle = "今日待复习 ${stats.dueTodayCount} 词 · 连续 ${stats.streakDays} 天",
                    icon = Icons.Rounded.CalendarMonth,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenReviewTab
                )
                QuickEntryCard(
                    title = "全能学习中心",
                    subtitle = "16 大核心板块全离线就绪",
                    icon = Icons.Rounded.AutoStories,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenLearnTab
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "安卓专属全家桶已激活",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "支持 ① 任意 App 划词/分享整句标红重音 ② 桌面「今日一词」可翻词小组件 ③ 长按图标快捷直达查词/复习/标重音。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun QuickEntryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
