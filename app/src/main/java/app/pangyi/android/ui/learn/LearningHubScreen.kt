package app.pangyi.android.ui.learn

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.LexiconStatus
import app.pangyi.android.core.OfflineDataRepository
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight

private data class LearningModuleEntry(
    val title: String,
    val subtitle: String,
    val badge: String,
    val group: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningHubScreen(
    prefs: AppPreferences,
    offlineRepo: OfflineDataRepository,
    lexiconStatus: LexiconStatus,
    onOpenAlphabet: () -> Unit,
    onOpenDictionary: () -> Unit,
    onOpenTranslateCompare: () -> Unit,
    onOpenWordBooks: () -> Unit,
    onOpenMorphology: () -> Unit,
    onOpenGrammar: () -> Unit,
    onOpenReading: () -> Unit,
    onOpenListening: () -> Unit,
    onOpenSpeaking: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenTools: (Int) -> Unit,
    onOpenTradeWorkbench: () -> Unit = {},
    onOpenAccountRanking: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("全部") }
    val groups = listOf("全部", "核心词法", "听说读写", "考级与工具")
    val ru = prefs.usesRussianUi
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight

    val modules = listOf(
        LearningModuleEntry(
            title = "西伯利亚自习风云榜",
            subtitle = "双端统一账号 · 铁路 7 站进阶 · 与苹果版实时共享专注排行",
            badge = "风云榜",
            group = "考级与工具",
            onClick = onOpenAccountRanking
        ),
        LearningModuleEntry(
            title = "俄语 33 字母系统",
            subtitle = "印刷/手写斜体同屏对照 · 连读领读 · 内置手写描红 · 10 题测验",
            badge = "33 字母",
            group = "核心词法",
            onClick = onOpenAlphabet
        ),
        LearningModuleEntry(
            title = "离线双语专业词典",
            subtitle = "SQLite 词形反查 · 当前可用 ${lexiconStatus.totalOfflineEntries} 词",
            badge = "21万+",
            group = "核心词法",
            onClick = onOpenDictionary
        ),
        LearningModuleEntry(
            title = "智能离线辅译 · 直译 vs 意译",
            subtitle = "红标重音开关 · 复制同步带重音 · 10 组地道意译场景库",
            badge = "直译/意译",
            group = "核心词法",
            onClick = onOpenTranslateCompare
        ),
        LearningModuleEntry(
            title = "四模式背词 & 词书中心",
            subtitle = "${offlineRepo.wordBooks.books.size} 套词书 · 闪卡 / 测验 / 随身听 / 拼写默写",
            badge = "4 模式",
            group = "核心词法",
            onClick = onOpenWordBooks
        ),
        LearningModuleEntry(
            title = "变格变位全表 & 全文重音标注",
            subtitle = "${offlineRepo.morphology.paradigms.size} 组变格全表 · 离线全文标红重音 · 30 题测验",
            badge = "全表+标注",
            group = "核心词法",
            onClick = onOpenMorphology
        ),
        LearningModuleEntry(
            title = "俄语语法速查宝典",
            subtitle = "${offlineRepo.grammar.lessons.size} 讲核心语法 · 即时检索 · 中俄规则详解 · 随堂自测",
            badge = "${offlineRepo.grammar.lessons.size} 讲",
            group = "核心词法",
            onClick = onOpenGrammar
        ),
        LearningModuleEntry(
            title = "离线双语精读 & 俄语时事",
            subtitle = "${offlineRepo.reading.articles.size} 篇精读 + ${offlineRepo.reading.newsItems.size} 篇时事 · 盲听偷看",
            badge = "双语精读",
            group = "听说读写",
            onClick = onOpenReading
        ),
        LearningModuleEntry(
            title = "俄语精听与听写训练",
            subtitle = "${offlineRepo.listening.dialogues.size} 组对话 · 逐词红绿核对 · ё/й/ь/ъ/щ 快捷键盘",
            badge = "听写纠错",
            group = "听说读写",
            onClick = onOpenListening
        ),
        LearningModuleEntry(
            title = "口语情景对话（全文连播）",
            subtitle = "${offlineRepo.speaking.scenarios.size} 大真实场景 · 盲练模式 · 连播高亮 · 0.7× 跟读",
            badge = "情景口语",
            group = "听说读写",
            onClick = onOpenSpeaking
        ),
        LearningModuleEntry(
            title = "高考 / 专四俄语真题专区",
            subtitle = "${offlineRepo.exams.questions.size} 道真题 · 考场计时/乱序 · 错题本 · A4 PDF",
            badge = "A4 PDF",
            group = "考级与工具",
            onClick = onOpenExams
        ),
        LearningModuleEntry(
            title = "中俄经贸工作台",
            subtitle = "离线外贸术语 · 双语询盘合同模板 · 风险条款本地自检",
            badge = "离线外贸",
            group = "考级与工具",
            onClick = { onOpenTradeWorkbench() }
        ),
        LearningModuleEntry(
            title = "手写临摹画板 & 魔鬼手写词",
            subtitle = "俄语四线三格底纹 · 自定义词临摹 · 笔触粗细切换",
            badge = "四线三格",
            group = "考级与工具",
            onClick = { onOpenTools(0) }
        ),
        LearningModuleEntry(
            title = "专属俄语花体签名名片",
            subtitle = "拼音自动俄语音译 · 花体签名 · 自我介绍整句试听分享",
            badge = "花体签名",
            group = "考级与工具",
            onClick = { onOpenTools(1) }
        ),
        LearningModuleEntry(
            title = "词根词族 & 重音同形异义词",
            subtitle = "${offlineRepo.lexiconExtensions.homographs.size} 组同形词（за́мок/замо́к）+ ${offlineRepo.lexiconExtensions.rootFamilies.size} 组词根",
            badge = "深度词汇",
            group = "考级与工具",
            onClick = { onOpenTools(2) }
        ),
        LearningModuleEntry(
            title = "智能辅学 · 斯拉夫五国语对照",
            subtitle = "${offlineRepo.assist.tutorQA.size} 条导师问答 + ${offlineRepo.assist.slavicPhrases.size} 组俄/波/捷/塞/保对照",
            badge = "辅学工具",
            group = "考级与工具",
            onClick = { onOpenTools(3) }
        ),
        LearningModuleEntry(
            title = "影视对白词 & 分级拓展读物",
            subtitle = "${offlineRepo.resources.filmWords.size} 个高频影视词 + ${offlineRepo.resources.libraryTexts.size} 篇双语读物",
            badge = "拓展资源",
            group = "听说读写",
            onClick = { onOpenTools(4) }
        )
    )

    val filteredModules = remember(modules, query, selectedGroup) {
        val q = query.trim().lowercase()
        modules.filter { m ->
            val matchGroup = selectedGroup == "全部" || m.group == selectedGroup
            val matchQuery = q.isEmpty() ||
                m.title.lowercase().contains(q) ||
                m.subtitle.lowercase().contains(q) ||
                m.badge.lowercase().contains(q)
            matchGroup && matchQuery
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (ru) "Учёба" else "学习", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "清空")
                            }
                        }
                    },
                    placeholder = { Text("搜索学习板块（风云榜、PDF、变格、听写…）") },
                    shape = RoundedCornerShape(14.dp)
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groups.forEach { g ->
                        FilterChip(
                            selected = selectedGroup == g,
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                selectedGroup = g
                            },
                            label = { Text(g) }
                        )
                    }
                }
            }
            items(filteredModules) { m ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            m.onClick()
                        },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = m.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = m.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = m.badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
