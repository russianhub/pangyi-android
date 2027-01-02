package app.pangyi.android.ui.tools

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.RussianTtsManager
import org.json.JSONObject

data class TradeCategory(val id: String, val titleZh: String)

data class TradeTerm(
    val id: String,
    val category: String,
    val ru: String,
    val zh: String,
    val exampleRu: String,
    val tipZh: String
)

data class TradeTemplate(
    val id: String,
    val category: String,
    val titleZh: String,
    val placeholders: List<String>,
    val ru: String,
    val zh: String
)

data class TradeRiskRule(
    val id: String,
    val severity: String,
    val labelZh: String,
    val pattern: String,
    val tipZh: String
)

data class TradeWorkbenchPack(
    val privacyNotice: String,
    val legalNotice: String,
    val categories: List<TradeCategory>,
    val templateCategories: List<TradeCategory>,
    val terms: List<TradeTerm>,
    val templates: List<TradeTemplate>,
    val riskRules: List<TradeRiskRule>
)

internal fun loadTradeWorkbenchPack(context: Context): TradeWorkbenchPack? {
    return runCatching {
        val raw = context.assets.open("offline_data/trade-workbench.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val json = JSONObject(raw)

        val categories = buildList {
            val arr = json.getJSONArray("categories")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(TradeCategory(o.getString("id"), o.getString("titleZh")))
            }
        }
        val tplCategories = buildList {
            val arr = json.getJSONArray("templateCategories")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(TradeCategory(o.getString("id"), o.getString("titleZh")))
            }
        }
        val terms = buildList {
            val arr = json.getJSONArray("terms")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    TradeTerm(
                        id = o.getString("id"),
                        category = o.getString("category"),
                        ru = o.getString("ru"),
                        zh = o.getString("zh"),
                        exampleRu = o.getString("exampleRu"),
                        tipZh = o.getString("tipZh")
                    )
                )
            }
        }
        val templates = buildList {
            val arr = json.getJSONArray("templates")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val phArr = o.getJSONArray("placeholders")
                val phs = (0 until phArr.length()).map { phArr.getString(it) }
                add(
                    TradeTemplate(
                        id = o.getString("id"),
                        category = o.getString("category"),
                        titleZh = o.getString("titleZh"),
                        placeholders = phs,
                        ru = o.getString("ru"),
                        zh = o.getString("zh")
                    )
                )
            }
        }
        val riskRules = buildList {
            val arr = json.getJSONArray("riskRules")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    TradeRiskRule(
                        id = o.getString("id"),
                        severity = o.getString("severity"),
                        labelZh = o.getString("labelZh"),
                        pattern = o.getString("pattern"),
                        tipZh = o.getString("tipZh")
                    )
                )
            }
        }
        TradeWorkbenchPack(
            privacyNotice = json.getString("privacyNotice"),
            legalNotice = json.getString("legalNotice"),
            categories = categories,
            templateCategories = tplCategories,
            terms = terms,
            templates = templates,
            riskRules = riskRules
        )
    }.getOrNull()
}

private fun stripStress(text: String): String = text.replace("\u0301", "")

private fun renderTemplate(text: String, values: Map<String, String>): String {
    var out = text
    for ((k, v) in values) {
        val clean = v.trim()
        if (clean.isNotEmpty()) {
            out = out.replace("{{$k}}", clean)
        }
    }
    return out
}

private fun detectTradeRisks(text: String, rules: List<TradeRiskRule>): List<TradeRiskRule> {
    val clean = text.trim()
    if (clean.isEmpty()) return emptyList()
    return rules.filter { rule ->
        runCatching { Regex(rule.pattern, RegexOption.IGNORE_CASE).containsMatchIn(clean) }.getOrDefault(false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeWorkbenchScreen(
    ttsManager: RussianTtsManager? = null,
    onBack: () -> Unit,
    onLookupWord: ((String) -> Unit)? = null,
    onOpenPrivateTranslate: ((String) -> Unit)? = null,
    packLoader: (Context) -> TradeWorkbenchPack? = ::loadTradeWorkbenchPack,
    onSpeakOverride: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var reloadNonce by remember { mutableIntStateOf(0) }
    val pack = remember(context, reloadNonce) { packLoader(context) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTermCat by remember { mutableStateOf("all") }
    var selectedTplCat by remember { mutableStateOf("all") }
    var selectedTplId by remember { mutableStateOf<String?>(null) }
    val placeholderValues = remember { mutableStateMapOf<String, String>() }
    var clauseInput by remember { mutableStateOf("") }
    var pendingPrivateTranslate by remember { mutableStateOf<String?>(null) }

    fun speakRu(text: String) {
        val clean = stripStress(text)
        if (onSpeakOverride != null) {
            onSpeakOverride(clean)
        } else {
            ttsManager?.speak(clean, slow = false)
        }
    }

    fun copyWithToast(text: String) {
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("外贸商务助手") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        if (pack == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("未找到离线外贸数据包", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("请确认 assets/offline_data/trade-workbench.json 已打包。", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { reloadNonce += 1 },
                    modifier = Modifier.testTag("trade.retryButton")
                ) {
                    Text("重试加载")
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Privacy guardrail banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trade.privacyBanner")
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFF2E7D32))
                Spacer(Modifier.width(8.dp))
                Text(pack.privacyNotice, style = MaterialTheme.typography.labelSmall)
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, modifier = Modifier.testTag("trade.tab.terms"), text = { Text("术语速查") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, modifier = Modifier.testTag("trade.tab.templates"), text = { Text("模板填空") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, modifier = Modifier.testTag("trade.tab.risk"), text = { Text("风险核对") })
            }

            when (selectedTab) {
                0 -> {
                    val q = searchQuery.trim().lowercase()
                    val filtered = pack.terms.filter { t ->
                        val catOk = selectedTermCat == "all" || t.category == selectedTermCat
                        catOk && (q.isEmpty()
                            || t.ru.lowercase().contains(q)
                            || stripStress(t.ru).lowercase().contains(q)
                            || t.zh.lowercase().contains(q)
                            || t.tipZh.lowercase().contains(q))
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.fillMaxWidth().testTag("trade.searchField"),
                                placeholder = { Text("搜索俄语/中文术语或缩略语") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedTermCat == "all",
                                    onClick = { selectedTermCat = "all" },
                                    modifier = Modifier.testTag("trade.termCategory.all"),
                                    label = { Text("全部") }
                                )
                                pack.categories.forEach { cat ->
                                    FilterChip(
                                        selected = selectedTermCat == cat.id,
                                        onClick = { selectedTermCat = cat.id },
                                        modifier = Modifier.testTag("trade.termCategory.${cat.id}"),
                                        label = { Text(cat.titleZh) }
                                    )
                                }
                            }
                            Text("共 ${filtered.size} 条", style = MaterialTheme.typography.labelSmall, modifier = Modifier.testTag("trade.termCount"))
                        }

                        items(filtered, key = { it.id }) { term ->
                            Card(
                                modifier = Modifier.fillMaxWidth().testTag("trade.term.${term.id}"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(term.ru, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                        IconButton(
                                            onClick = { speakRu(term.ru) },
                                            modifier = Modifier.testTag("trade.term.speak.${term.id}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "朗读")
                                        }
                                    }
                                    Text(term.zh, style = MaterialTheme.typography.bodyMedium)
                                    Text(term.exampleRu, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(term.tipZh, style = MaterialTheme.typography.labelSmall, color = Color(0xFFE65100))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { copyWithToast("${term.ru}\n${term.zh}\n${term.exampleRu}") },
                                            modifier = Modifier.testTag("trade.term.copy.${term.id}")
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text("复制")
                                        }
                                        if (onLookupWord != null) {
                                            OutlinedButton(
                                                onClick = { onLookupWord(stripStress(term.ru)) },
                                                modifier = Modifier.testTag("trade.term.lookup.${term.id}")
                                            ) {
                                                Icon(Icons.Rounded.Book, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("查词库")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }

                1 -> {
                    val filtered = pack.templates.filter { selectedTplCat == "all" || it.category == selectedTplCat }
                    val active = filtered.firstOrNull { it.id == selectedTplId } ?: filtered.firstOrNull()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(selected = selectedTplCat == "all", onClick = { selectedTplCat = "all" }, modifier = Modifier.testTag("trade.templateCategory.all"), label = { Text("全部") })
                            pack.templateCategories.forEach { cat ->
                                FilterChip(selected = selectedTplCat == cat.id, onClick = { selectedTplCat = cat.id }, modifier = Modifier.testTag("trade.templateCategory.${cat.id}"), label = { Text(cat.titleZh) })
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filtered.forEach { tpl ->
                                FilterChip(
                                    selected = active?.id == tpl.id,
                                    onClick = { selectedTplId = tpl.id },
                                    modifier = Modifier.testTag("trade.template.${tpl.id}"),
                                    label = { Text(tpl.titleZh) }
                                )
                            }
                        }

                        if (active != null) {
                            Text(active.titleZh, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            active.placeholders.forEach { key ->
                                OutlinedTextField(
                                    value = placeholderValues[key] ?: "",
                                    onValueChange = { placeholderValues[key] = it },
                                    modifier = Modifier.fillMaxWidth().testTag("trade.placeholder.$key"),
                                    label = { Text(key) },
                                    singleLine = true
                                )
                            }
                            val renderedRu = renderTemplate(active.ru, placeholderValues)
                            val renderedZh = renderTemplate(active.zh, placeholderValues)
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("本地预览（零网络上传）", style = MaterialTheme.typography.labelSmall)
                                    Text(renderedRu, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("trade.preview.ru"))
                                    HorizontalDivider()
                                    Text(renderedZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("trade.preview.zh"))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { speakRu(renderedRu) },
                                    modifier = Modifier.testTag("trade.template.speak")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("朗读")
                                }
                                Button(
                                    onClick = { copyWithToast("$renderedRu\n\n$renderedZh") },
                                    modifier = Modifier.testTag("trade.template.copy")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("复制双语")
                                }
                                if (onOpenPrivateTranslate != null) {
                                    IconButton(
                                        onClick = { pendingPrivateTranslate = stripStress(renderedRu) },
                                        modifier = Modifier.testTag("trade.template.privateTranslate")
                                    ) {
                                        Icon(Icons.Rounded.Translate, contentDescription = "隐私翻译")
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val hits = detectTradeRisks(clauseInput, pack.riskRules)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            pack.legalNotice,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE65100),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0x1AE65100), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        )
                        OutlinedTextField(
                            value = clauseInput,
                            onValueChange = { clauseInput = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .testTag("trade.risk.input"),
                            placeholder = { Text("粘贴合同/报价/邮件关键句式（仅本机离线匹配）") }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("本地命中风险提示：${hits.size} 项", style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("trade.risk.count"))
                            if (onOpenPrivateTranslate != null && clauseInput.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { pendingPrivateTranslate = clauseInput },
                                    modifier = Modifier.testTag("trade.risk.privateTranslate")
                                ) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("加密翻译")
                                }
                            }
                        }
                        if (hits.isEmpty() && clauseInput.isNotBlank()) {
                            Text("未命中基础高风险关键词，仍建议人工核对完整条款。", style = MaterialTheme.typography.bodySmall)
                        }
                        hits.forEach { rule ->
                            val badgeColor = when (rule.severity) {
                                "high" -> Color(0xFFC62828)
                                "medium" -> Color(0xFFE65100)
                                else -> Color(0xFF1565C0)
                            }
                            Card(modifier = Modifier.fillMaxWidth().testTag("trade.risk.hit.${rule.id}")) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            rule.severity.uppercase(),
                                            color = badgeColor,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(rule.labelZh, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(rule.tipZh, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        val pendingText = pendingPrivateTranslate
        if (pendingText != null) {
            AlertDialog(
                onDismissRequest = { pendingPrivateTranslate = null },
                title = { Text("发送至加密翻译（不落缓存）？") },
                text = { Text("文本将以隐私模式发送至翻译页，服务端默认关闭缓存（BYPASS-PRIVATE）。") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingPrivateTranslate = null
                            onOpenPrivateTranslate?.invoke(pendingText)
                        },
                        modifier = Modifier.testTag("trade.privateTranslateDialog.confirm")
                    ) {
                        Text("确认发送")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { pendingPrivateTranslate = null },
                        modifier = Modifier.testTag("trade.privateTranslateDialog.cancel")
                    ) {
                        Text("取消")
                    }
                }
            )
        }
    }
}
