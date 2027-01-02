package app.pangyi.android.core

/**
 * Pure Kotlin translation privacy DLP guard (mirrors backend r2_backup_and_privacy_guard.mjs).
 * Blocks emails, phone numbers, Luhn bank cards, Russian gov IDs, tokens, and contracts
 * from entering any public translation cache.
 */
object PangyiPrivacyDlpGuard {
    data class DlpResult(val allowPublicCache: Boolean, val reasons: List<String>)

    private val emailRegex = Regex("""\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}\b""", RegexOption.IGNORE_CASE)
    private val phoneRegex = Regex("""\b\+?\d[\d\s\-()]{7,15}\d\b""")
    private val cardCandidateRegex = Regex("""(?:\d[\s-]?){13,19}""")
    private val ruGovIdRegex = Regex("""(?:ИНН|СНИЛС|ОГРН|паспорт)\s*[:№]?\s*\d{6,}""", RegexOption.IGNORE_CASE)
    private val secretRegex = Regex("""(?:eyJ[A-Za-z0-9_-]{10,}\.|sk-[A-Za-z0-9]{16,}|ghp_[A-Za-z0-9]{20,}|Bearer\s+\S{12,})""")
    private val privateDocRegex = Regex("""(?:с\s+НДС|без\s+НДС|договор|инвойс|сч[её]т|коммерческое\s+предложение|报价单|合同|发票|身份证|护照)""", RegexOption.IGNORE_CASE)

    fun luhnCheck(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        if (digits.length !in 13..19) return false
        var sum = 0
        var alt = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (alt) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alt = !alt
        }
        return sum % 10 == 0
    }

    fun classify(text: String?): DlpResult {
        val s = text?.trim().orEmpty()
        if (s.isEmpty()) return DlpResult(false, listOf("EMPTY"))
        val reasons = mutableListOf<String>()
        if (emailRegex.containsMatchIn(s)) reasons.add("EMAIL")
        if (phoneRegex.containsMatchIn(s)) reasons.add("PHONE_OR_ID_NUMBER")
        if (cardCandidateRegex.findAll(s).any { luhnCheck(it.value) }) reasons.add("BANK_CARD_LUHN")
        if (ruGovIdRegex.containsMatchIn(s)) reasons.add("RU_GOV_ID")
        if (secretRegex.containsMatchIn(s)) reasons.add("SECRET_OR_TOKEN")
        if (privateDocRegex.containsMatchIn(s)) reasons.add("PRIVATE_BUSINESS_OR_DOC")
        if (s.codePointCount(0, s.length) > 120) reasons.add("OVER_PUBLIC_CACHE_LENGTH")
        return DlpResult(reasons.isEmpty(), reasons)
    }
}
