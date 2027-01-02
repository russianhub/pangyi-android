package app.pangyi.android.ui.dictionary

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.ExportUtils
import app.pangyi.android.core.Lexeme
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.components.RussianSpeakControls
import app.pangyi.android.ui.components.StressedRussianText
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.components.pangyiTap
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
import app.pangyi.android.ui.theme.PangyiPosAdj
import app.pangyi.android.ui.theme.PangyiPosAdv
import app.pangyi.android.ui.theme.PangyiPosInterj
import app.pangyi.android.ui.theme.PangyiPosNoun
import app.pangyi.android.ui.theme.PangyiPosOther
import app.pangyi.android.ui.theme.PangyiPosVerb

fun parsePosBadge(gloss: String): Pair<String, Color>? {
    val g = gloss.trim()
    return when {
        g.startsWith("名词") -> "名词" to PangyiPosNoun
        g.startsWith("动词") -> "动词" to PangyiPosVerb
        g.startsWith("形容词") -> "形容词" to PangyiPosAdj
        g.startsWith("副词") -> "副词" to PangyiPosAdv
        g.startsWith("感叹词") -> "感叹词" to PangyiPosInterj
        g.startsWith("代词") -> "代词" to PangyiPosOther
        g.startsWith("前置词") || g.startsWith("介词") -> "前置词" to PangyiPosOther
        g.startsWith("连词") -> "连词" to PangyiPosOther
        else -> null
    }
}

fun splitGlossSenses(rawGloss: String): List<String> {
    val cleaned = SQLiteLexiconStore.cleanGloss(rawGloss)
    val parts = cleaned
        .split(Regex("""[;；]+|\s+(?=\d+\))"""))
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    return if (parts.isEmpty()) listOf(cleaned) else parts
}

/**
 * 1:1 Android counterpart of iOS `ProDictionaryDetailView` (StudyHome.swift):
 * crisp modal sheet with Hero Stressed Header, Numbered Senses, Interactive Examples & Study Actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProDictionaryDetailSheet(
    lexeme: Lexeme,
    prefs: AppPreferences,
    isSaved: Boolean,
    tts: RussianTtsManager,
    onToggleSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val ru = prefs.usesRussianUi
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight
    val stressed = lexeme.stress.ifBlank { lexeme.lemma }
    val posBadge = remember(lexeme.gloss) { parsePosBadge(lexeme.gloss) }
    val senses = remember(lexeme.gloss) { splitGlossSenses(lexeme.gloss) }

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
            // Hero Header Card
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (posBadge != null) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = posBadge.second.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = posBadge.first,
                                        color = posBadge.second,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = lexeme.source,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = if (ru) "Закрыть" else "关闭")
                        }
                    }

                    StressedRussianText(
                        text = stressed,
                        prefs = prefs,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    RussianSpeakControls(
                        onSpeakNormal = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(lexeme.lemma, prefs.speechRate.toFloat(), false)
                        },
                        onSpeakSlow = {
                            haptic.pangyiTap(prefs.hapticsEnabled)
                            tts.speak(lexeme.lemma, prefs.speechRate.toFloat(), true)
                        }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiConfirm(prefs.hapticsEnabled)
                                onToggleSave()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                if (isSaved) {
                                    if (ru) " В словаре" else " 已收藏生词"
                                } else {
                                    if (ru) " В словарь" else " 收藏到生词本"
                                }
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                ExportUtils.copyText(
                                    context,
                                    lexeme.lemma,
                                    "$stressed — ${lexeme.gloss}",
                                    ru = ru,
                                    showToast = false
                                )
                                Toast.makeText(
                                    context,
                                    if (ru) "Слово с ударением скопировано" else "已复制带重音词条",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = if (ru) "Копировать" else "复制", modifier = Modifier.size(18.dp))
                        }
                        FilledTonalButton(
                            onClick = {
                                haptic.pangyiTap(prefs.hapticsEnabled)
                                ExportUtils.sharePlainText(
                                    context,
                                    if (ru) "Карточка слова Pangyi: $stressed" else "旁译俄语词卡：$stressed",
                                    "$stressed\n${lexeme.gloss}",
                                    ru = ru
                                )
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = if (ru) "Поделиться" else "分享", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Numbered Senses Card (释义精讲)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (ru) "Значения и оттенки" else "释义精讲",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    senses.forEachIndexed { idx, sense ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = sense,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Examples Card (地道例句)
            if (lexeme.examples.isNotEmpty()) {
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
                        Text(
                            text = if (ru) "Примеры (нажмите для озвучки)" else "地道例句（点击朗读）",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        lexeme.examples.forEach { ex ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.pangyiTap(prefs.hapticsEnabled)
                                        tts.speak(ex.ru, prefs.speechRate.toFloat(), false)
                                    },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.background
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        StressedRussianText(
                                            text = ex.ru,
                                            prefs = prefs,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                        )
                                        if (ex.zh.isNotBlank()) {
                                            Text(
                                                text = ex.zh,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.VolumeUp,
                                        contentDescription = if (ru) "Озвучить пример" else "朗读例句",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val morphologyGuide = remember(lexeme) {
                app.pangyi.android.core.RussianMorphologySynthesizer.synthesize(lexeme)
            }
            if (morphologyGuide != null) {
                MorphologyGuideCard(
                    guide = morphologyGuide,
                    isDark = isDark,
                    tts = tts,
                    ru = prefs.usesRussianUi
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
