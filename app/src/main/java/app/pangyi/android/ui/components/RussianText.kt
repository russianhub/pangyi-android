package app.pangyi.android.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.RussianTextProcessor
import app.pangyi.android.ui.theme.PangyiStressRedDark
import app.pangyi.android.ui.theme.PangyiStressRedLight

fun HapticFeedback.pangyiTap(enabled: Boolean) {
    if (enabled) {
        performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}

fun HapticFeedback.pangyiConfirm(enabled: Boolean) {
    if (enabled) {
        performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

private fun isRussianWordChar(ch: Char): Boolean {
    return (ch in '\u0400'..'\u04FF') || ch == '\u0301' || ch == '-'
}

/**
 * Extracts the Russian word at [offset] in [text], stripping combining stress marks
 * and trimming leading/trailing hyphens. Returns null if the tap was not on a Cyrillic word.
 */
fun extractCyrillicWordAt(text: String, offset: Int): String? {
    if (text.isEmpty() || offset < 0 || offset >= text.length) return null
    var idx = offset
    if (!isRussianWordChar(text[idx])) {
        if (idx > 0 && isRussianWordChar(text[idx - 1])) {
            idx -= 1
        } else {
            return null
        }
    }
    var start = idx
    while (start > 0 && isRussianWordChar(text[start - 1])) {
        start--
    }
    var end = idx
    while (end < text.length - 1 && isRussianWordChar(text[end + 1])) {
        end++
    }
    val raw = text.substring(start, end + 1)
    val clean = RussianTextProcessor.stripStress(raw).trim('-')
    return clean.takeIf { it.any { ch -> ch in '\u0400'..'\u04FF' } }
}

@Composable
fun StressedRussianText(
    text: String,
    prefs: AppPreferences,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current
) {
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val stressColor = if (isDark) PangyiStressRedDark else PangyiStressRedLight
    val annotated = RussianTextProcessor.buildStressedAnnotatedString(
        text = text,
        highlightStress = prefs.showStressHighlights,
        stressColor = stressColor,
        showAccentMark = true
    )
    Text(text = annotated, style = style, modifier = modifier)
}

/**
 * 1:1 Android counterpart of iOS `RussianInteractiveText`:
 * renders stressed Russian text where tapping any Russian word invokes [onWordTap]
 * with the clean Cyrillic token for instant offline dictionary lookup.
 */
@Composable
fun InteractiveRussianText(
    text: String,
    prefs: AppPreferences,
    onWordTap: (String) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current
) {
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val stressColor = if (isDark) PangyiStressRedDark else PangyiStressRedLight
    val annotated = remember(text, prefs.showStressHighlights, stressColor) {
        RussianTextProcessor.buildStressedAnnotatedString(
            text = text,
            highlightStress = prefs.showStressHighlights,
            stressColor = stressColor,
            showAccentMark = true
        )
    }
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    Text(
        text = annotated,
        style = style,
        onTextLayout = { layoutResult = it },
        modifier = modifier.pointerInput(annotated) {
            detectTapGestures { position ->
                val layout = layoutResult ?: return@detectTapGestures
                val offset = layout.getOffsetForPosition(position)
                val word = extractCyrillicWordAt(annotated.text, offset)
                if (!word.isNullOrBlank()) {
                    onWordTap(word)
                }
            }
        }
    )
}

@Composable
fun RussianSpeakControls(
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AssistChip(
            onClick = onSpeakNormal,
            label = { Text("原速朗读") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = "原速朗读",
                    modifier = Modifier.size(18.dp)
                )
            }
        )
        AssistChip(
            onClick = onSpeakSlow,
            label = { Text("0.7× 慢读") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.SlowMotionVideo,
                    contentDescription = "0.7x 慢读",
                    modifier = Modifier.size(18.dp)
                )
            }
        )
    }
}
