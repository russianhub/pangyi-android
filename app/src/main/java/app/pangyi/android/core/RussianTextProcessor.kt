package app.pangyi.android.core

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Russian text processing, search-key normalization, and red-stress highlight rendering.
 * 1:1 compatible with pangyi-ios RussianTextProcessor & SQLiteLexiconStore norm keys.
 */
object RussianTextProcessor {
    const val COMBINING_ACUTE: Char = '\u0301'

    private val CYRILLIC_RANGE = '\u0400'..'\u04FF'

    fun containsCyrillic(text: String): Boolean =
        text.any { it in CYRILLIC_RANGE }

    fun stripStress(text: String): String =
        text.replace(COMBINING_ACUTE.toString(), "")

    /**
     * Normalizes Russian text for O(1) SQLite index lookup:
     * trims whitespace, lowercases, strips U+0301 combining acute accent, and folds 'ё' -> 'е'.
     */
    fun normalizedSearchKey(text: String): String =
        stripStress(text)
            .trim()
            .lowercase()
            .replace('ё', 'е')

    /**
     * Renders stressed Russian text with red-highlighted stressed vowels (base vowel + U+0301)
     * when [highlightStress] is enabled, or strips the accent cleanly if [showAccentMark] is false.
     */
    fun buildStressedAnnotatedString(
        text: String,
        highlightStress: Boolean,
        stressColor: Color,
        showAccentMark: Boolean = true
    ): AnnotatedString {
        if (!showAccentMark) {
            return AnnotatedString(stripStress(text))
        }
        if (!highlightStress) {
            return AnnotatedString(text)
        }
        return buildAnnotatedString {
            var i = 0
            while (i < text.length) {
                val ch = text[i]
                val nextIsAcute = (i + 1 < text.length && text[i + 1] == COMBINING_ACUTE)
                if (nextIsAcute) {
                    withStyle(
                        SpanStyle(
                            color = stressColor,
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append(ch)
                        append(COMBINING_ACUTE)
                    }
                    i += 2
                } else {
                    append(ch)
                    i += 1
                }
            }
        }
    }
}
