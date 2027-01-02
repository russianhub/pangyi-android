package app.pangyi.android.ui.dictionary

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.MorphemeKind
import app.pangyi.android.core.QuickLookupEngineStore
import app.pangyi.android.core.QuickLookupTool
import app.pangyi.android.core.QuickLookupToolKind
import app.pangyi.android.core.RussianMnemonicEngine
import app.pangyi.android.core.RussianMorphologySynthesizer
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SynthesizedLexemeGuide
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight

@Composable
fun QuickLookupDockGrid(
    tools: List<QuickLookupTool>,
    ru: Boolean,
    isDark: Boolean,
    onToolClick: (QuickLookupTool) -> Unit
) {
    val dock = remember(tools) { QuickLookupEngineStore.dockTools(tools) }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight
    val rows = remember(dock) { dock.chunked(3) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { tool ->
                    val tint = Color(tool.palette.colorHex)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onToolClick(tool) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tint.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tool.badgeSymbol,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = tint
                                )
                            }
                            Text(
                                text = if (ru) tool.titleRu else tool.titleZh,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MnemonicCardSheet(
    word: String,
    gloss: String,
    ru: Boolean,
    tts: RussianTtsManager,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val card = remember(word, gloss) { RussianMnemonicEngine.analyze(word, gloss) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (ru) "Мнемоника и разбор слова" else "💡 AI 离线构词记忆法",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD97706)
                    )
                    Text(
                        text = card.word,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (card.gloss.isNotBlank()) {
                        Text(
                            text = card.gloss,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = { tts.speak(card.word) }) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                    }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val ok = cm != null && runCatching {
                            cm.setPrimaryClip(ClipData.newPlainText("pangyi_mnemonic", card.copyableSummary))
                        }.isSuccess
                        if (ok) {
                            Toast.makeText(context, if (ru) "Скопировано" else "已复制记忆卡", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                    }
                }
            }

            if (card.pieces.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    card.pieces.forEach { piece ->
                        val chipTint = when (piece.kind) {
                            MorphemeKind.PREFIX -> Color(0xFF0284C7)
                            MorphemeKind.ROOT -> Color(0xFFD97706)
                            MorphemeKind.SUFFIX -> Color(0xFF7C3AED)
                            MorphemeKind.ENDING -> Color(0xFF059669)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = chipTint.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, chipTint.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(piece.kind.label(ru), fontSize = 10.sp, color = chipTint, fontWeight = FontWeight.Bold)
                                Text(piece.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(piece.meaningZh, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            MnemonicInfoCard(title = if (ru) "🧠 Приём запоминания" else "🧠 核心记忆法", body = card.memoryHook)
            MnemonicInfoCard(title = if (ru) "📐 Грамматика и употребление" else "📐 语法搭配提示", body = card.grammarCue)
            MnemonicInfoCard(title = if (ru) "⏱️ Закрепление за 30 сек" else "⏱️ 30 秒速记动作", body = card.practiceTip)
        }
    }
}

@Composable
private fun MnemonicInfoCard(title: String, body: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(body, fontSize = 13.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun MorphologyGuideCard(
    guide: SynthesizedLexemeGuide,
    isDark: Boolean,
    tts: RussianTtsManager,
    ru: Boolean = false
) {
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight
    val grammar = guide.grammar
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
                Text(if (ru) "🧩 Склонение и спряжение" else "🧩 离线变格 / 变位表", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (grammar != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    ) {
                        Text(
                            text = grammar.summaryTag,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (grammar != null && grammar.nounCases.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(if (ru) "Падеж" else "格", modifier = Modifier.weight(1.1f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (ru) "Ед. ч." else "单数", modifier = Modifier.weight(1.4f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (ru) "Мн. ч." else "复数", modifier = Modifier.weight(1.1f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                grammar.nounCases.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .clickable { tts.speak(row.singular.substringBefore("/").trim()) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(row.caseName, modifier = Modifier.weight(1.1f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(row.singular, modifier = Modifier.weight(1.4f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(row.plural, modifier = Modifier.weight(1.1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (grammar != null && grammar.verbConjugation.isNotEmpty()) {
                grammar.verbConjugation.forEach { form ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .clickable { tts.speak(form.surface) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(form.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(form.surface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            grammar?.pastForms?.let { past ->
                Text(if (ru) "Прошедшее время: $past" else "过去时：$past", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            grammar?.imperative?.let { imp ->
                Text(if (ru) "Повелительное: $imp" else "命令式：$imp", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            grammar?.usageRule?.let { rule ->
                Text(if (ru) "Пояснение: $rule" else "说明：$rule", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            guide.usagePoints.forEach { tip ->
                Text("• $tip", fontSize = 12.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalMorphologySheet(
    lexeme: Lexeme,
    prefs: AppPreferences,
    isDark: Boolean,
    tts: RussianTtsManager,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ru = prefs.usesRussianUi
    val guide = remember(lexeme) { RussianMorphologySynthesizer.synthesize(lexeme) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    StressedRussianText(
                        text = lexeme.stress.ifBlank { lexeme.lemma },
                        prefs = prefs,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold)
                    )
                    if (lexeme.gloss.isNotBlank()) {
                        Text(lexeme.gloss, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = { tts.speak(lexeme.lemma) }) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                }
            }

            if (guide != null) {
                MorphologyGuideCard(guide = guide, isDark = isDark, tts = tts, ru = ru)
            } else {
                Text(
                    if (ru) "Введите русское слово (напр. книга, читать, политический), чтобы увидеть таблицу форм офлайн."
                    else "请输入单个俄语词（如 книга、читать、политический）查看完整离线变格与变位。",
                    fontSize = 13.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickLookupEngineManagerSheet(
    tools: List<QuickLookupTool>,
    prefs: AppPreferences,
    onSaveTools: (List<QuickLookupTool>) -> Unit,
    onOpenProMembership: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val ru = prefs.usesRussianUi
    var workingTools by remember(tools) { mutableStateOf(tools) }
    var newTitle by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }
    var gateError by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val activeCount = remember(workingTools) {
        workingTools.count { it.kind != QuickLookupToolKind.SETTINGS && it.isEnabled }
    }
    val customCount = remember(workingTools) { QuickLookupEngineStore.customEngineCount(workingTools) }
    val canAddMore = prefs.proEntitlement.canAddCustomEngine(customCount)

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = {
                Text(
                    if (ru) "Сбросить настройки панели поиска?" else "确认恢复默认 6 格配置？",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    if (ru) "Все пользовательские сайты и порядок кнопок будут сброшены к стандартным."
                    else "将清空已添加的自定义查词网址，并恢复默认的 6 格工具坞排序。"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        val reset = QuickLookupEngineStore.defaultTools
                        workingTools = reset
                        onSaveTools(reset)
                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                    }
                ) {
                    Text(if (ru) "Сбросить" else "确认恢复默认")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(if (ru) "Отмена" else "取消")
                }
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (ru) "Настройка 6 слотов поиска" else "⚙️ 自定义 6 格快捷查词工具坞",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (ru) "Первые 5 включённых инструментов отображаются на главной (активно: $activeCount)."
                else "前 5 个已开启的工具将固定在首页搜索栏下方，第 6 格固定为设置入口（当前已启用 $activeCount 个）。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Add custom web engine card (Free limit: 2, Pro: unlimited)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (ru) "Добавить свой сайт" else "添加自定义词典 / AI 网址", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            text = if (prefs.isProActive) {
                                if (ru) "Pro безлимит" else "Pro 无限"
                            } else {
                                if (ru) "Бесплатно $customCount/2" else "免费 $customCount/2"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it; gateError = null },
                        label = { Text(if (ru) "Название (напр. Ruscorpora)" else "名称（如：俄语语料库）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it; gateError = null },
                        label = { Text(if (ru) "URL-шаблон (с {word} вместо слова)" else "URL 模板（用 {word} 代表查询词）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    gateError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                    if (!canAddMore) {
                        FilledTonalButton(
                            onClick = {
                                onDismiss()
                                onOpenProMembership()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (ru) "Открыть Pangyi Pro для безлимитных движков" else "免费版最多 2 个自定义引擎 · 升级 Pro 解锁无上限")
                        }
                    } else {
                        Button(
                            onClick = {
                                if (newTitle.isBlank() || newUrl.isBlank()) {
                                    gateError = if (ru) "Заполните название и URL-шаблон" else "请填写名称与网址模板"
                                    return@Button
                                }
                                if (!QuickLookupEngineStore.isValidCustomUrlTemplate(newUrl)) {
                                    gateError = if (ru) {
                                        "Введите корректный http/https URL (напр. ruscorpora.ru/search?q={word})"
                                    } else {
                                        "请输入有效的 http/https 网址模板（如 ruscorpora.ru/search?q={word}）"
                                    }
                                    return@Button
                                }
                                gateError = null
                                val created = QuickLookupEngineStore.makeCustomWebTool(newTitle, newUrl)
                                val updated = QuickLookupEngineStore.prependCustomTool(workingTools, created)
                                workingTools = updated
                                onSaveTools(updated)
                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                Toast.makeText(
                                    context,
                                    if (ru) "Добавлено и закреплено вверху панели" else "已添加并置顶到 6 格工具坞",
                                    Toast.LENGTH_SHORT
                                ).show()
                                newTitle = ""
                                newUrl = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Text(if (ru) "Добавить и закрепить вверху" else "添加并置顶到 6 格工具坞")
                        }
                    }
                }
            }

            // Toggle list
            workingTools.filter { it.kind != QuickLookupToolKind.SETTINGS }.forEach { tool ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(tool.badgeSymbol, fontSize = 18.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (ru) tool.titleRu else tool.titleZh, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(tool.subtitle(ru), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!tool.isBuiltIn) {
                            IconButton(onClick = {
                                val updated = workingTools.filterNot { it.id == tool.id }
                                workingTools = updated
                                onSaveTools(updated)
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Switch(
                            checked = tool.isEnabled,
                            onCheckedChange = { checked ->
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                val updated = workingTools.map {
                                    if (it.id == tool.id) it.copy(isEnabled = checked) else it
                                }
                                workingTools = updated
                                onSaveTools(updated)
                            }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showResetConfirm = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (ru) "Сбросить по умолчанию" else "恢复默认 6 格配置")
            }
        }
    }
}

fun launchQuickLookupWebUrl(context: Context, tool: QuickLookupTool, query: String, ru: Boolean = false) {
    val target = QuickLookupEngineStore.resolveUrl(tool, query)
    if (target == null) {
        Toast.makeText(
            context,
            if (ru) "Недопустимый URL движка" else "查词网址格式无效，请在引擎设置中检查",
            Toast.LENGTH_SHORT
        ).show()
        return
    }
    val opened = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
    }.isSuccess
    if (!opened) {
        Toast.makeText(
            context,
            if (ru) "Не удалось открыть браузер" else "未检测到可用浏览器，无法打开外部网址",
            Toast.LENGTH_SHORT
        ).show()
    }
}
