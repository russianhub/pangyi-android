package app.pangyi.android.core

/**
 * Pure Kotlin system share-intent intake sanitizer (H08 / R2-H05).
 * Enforces plain-text intake, blocks automatic URL fetching, reports truncation,
 * and optionally strips emails/phones before translation.
 */
object PangyiShareIntakeGuard {
    data class ShareIntakeResult(
        val accepted: Boolean,
        val displayText: String,
        val detectedUrls: List<String>,
        val autoFetchBlocked: Boolean,
        val originalLength: Int,
        val truncated: Boolean,
        val redactedCount: Int
    )

    private val urlRegex = Regex("""\bhttps?://[^\s<>()]+""", RegexOption.IGNORE_CASE)
    private val emailRegex = Regex("""\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}\b""", RegexOption.IGNORE_CASE)
    private val phoneRegex = Regex("""\b\+?\d[\d\s-]{7,15}\d\b""")

    fun sanitize(rawInput: String?, maxChars: Int = 300, redactPii: Boolean = true): ShareIntakeResult {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return ShareIntakeResult(false, "", emptyList(), false, 0, false, 0)
        }
        val urls = urlRegex.findAll(trimmed).map { it.value }.distinct().toList()
        var working = trimmed
        var redacted = 0
        if (redactPii) {
            working = emailRegex.replace(working) {
                redacted += 1
                "[REDACTED_EMAIL]"
            }
            working = phoneRegex.replace(working) {
                redacted += 1
                "[REDACTED_PHONE]"
            }
        }
        val origLen = trimmed.codePointCount(0, trimmed.length)
        val truncated = working.codePointCount(0, working.length) > maxChars
        val finalText = if (truncated) {
            val endIndex = working.offsetByCodePoints(0, maxChars)
            working.substring(0, endIndex)
        } else {
            working
        }
        return ShareIntakeResult(
            accepted = true,
            displayText = finalText,
            detectedUrls = urls,
            autoFetchBlocked = urls.isNotEmpty(),
            originalLength = origLen,
            truncated = truncated,
            redactedCount = redacted
        )
    }
}
