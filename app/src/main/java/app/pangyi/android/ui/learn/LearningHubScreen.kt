package app.pangyi.android.ui.learn

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.LexiconStatus
import app.pangyi.android.core.OfflineDataRepository

private data class LearningModuleEntry(
    val title: String,
    val subtitle: String,
    val badge: String,
    val ready: Boolean,
    val onClick: (() -> Unit)? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningHubScreen(
    offlineRepo: OfflineDataRepository,
    lexiconStatus: LexiconStatus,
    onOpenAlphabet: () -> Unit,
    onOpenDictionary: () -> Unit
) {
    val modules = listOf(
        LearningModuleEntry(
            title = "俄语 33 字母系统",
            subtitle = "印刷/手写斜体同屏对照 · 99 例词 · 10 题趣味测验",
            badge = "已就绪",
            ready = true,
            onClick = onOpenAlphabet
        ),
        LearningModuleEntry(
            title = "离线双语专业词典",
            subtitle = "SQLite FTS5 + 词形反查 · 当前可用 ${lexiconStatus.totalOfflineEntries} 词",
            badge = "已就绪",
            ready = true,
            onClick = onOpenDictionary
        ),
        LearningModuleEntry(
            title = "四模式背词 & 词书中心",
            subtitle = "${offlineRepo.wordBooks.books.size} 套词书已内置 · 闪卡 / 测验 / 随身听 / 拼写默写",
            badge = "Phase 2",
            ready = false
        ),
        LearningModuleEntry(
            title = "变格变位全表 & 全文重音标注",
            subtitle = "18 组核心变位表 + 离线全文标红重音 + Markdown 导出",
            badge = "Phase 3",
            ready = false
        ),
        LearningModuleEntry(
            title = "语法速查 · 双语精读 · 听写与口语",
            subtitle = "17 节语法 / 9 篇精读 / 6 组情景对话（全部离线语料已就位）",
            badge = "Phase 3",
            ready = false
        ),
        LearningModuleEntry(
            title = "高考俄语 2010–2026 专区",
            subtitle = "144 道重音校验真题 + 错题本复盘 + 原生 A4 PDF 导出",
            badge = "Phase 4",
            ready = false
        ),
        LearningModuleEntry(
            title = "智能辅助翻译 & 书写临摹 / 花体签名",
            subtitle = "直译意译对照、斯拉夫语对比、手写体魔鬼词与花体签名名片",
            badge = "Phase 4",
            ready = false
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("学习中心 · 15+ 核心模块", fontWeight = FontWeight.Bold) })
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(modules) { m ->
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (m.onClick != null) Modifier.clickable(onClick = m.onClick) else Modifier),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                m.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (m.ready) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = m.badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (m.ready) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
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
