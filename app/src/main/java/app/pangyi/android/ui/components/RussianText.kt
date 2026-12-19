package app.pangyi.android.ui.components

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
