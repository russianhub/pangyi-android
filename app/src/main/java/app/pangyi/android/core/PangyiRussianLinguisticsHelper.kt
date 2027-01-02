package app.pangyi.android.core

/**
 * Pure Kotlin Russian linguistics helper: word-final consonant devoicing,
 * preposition case governance, common abbreviations, and essay orthography checks.
 */
object PangyiRussianLinguisticsHelper {
    private val finalDevoiceMap = mapOf('б' to "п", 'в' to "ф", 'г' to "к", 'д' to "т", 'ж' to "ш", 'з' to "с")

    private val prepositionCases = mapOf(
        "без" to listOf("genitive"), "для" to listOf("genitive"), "до" to listOf("genitive"),
        "из" to listOf("genitive"), "у" to listOf("genitive"), "к" to listOf("dative"),
        "по" to listOf("dative", "accusative", "prepositional"),
        "в" to listOf("accusative", "prepositional"), "на" to listOf("accusative", "prepositional"),
        "с" to listOf("genitive", "instrumental"), "о" to listOf("prepositional", "accusative"),
        "при" to listOf("prepositional"), "за" to listOf("accusative", "instrumental"),
        "под" to listOf("accusative", "instrumental")
    )

    private val abbreviations = mapOf(
        "т. д." to "так далее（等等）",
        "т. п." to "тому подобное（诸如此类）",
        "и др." to "и другие（以及其他）",
        "т. е." to "то есть（也就是说）",
        "напр." to "например（例如）",
        "г." to "город / год（城市/年份）",
        "ул." to "улица（街道）",
        "кв." to "квартира（公寓/房号）",
        "тел." to "телефон（电话）",
        "руб." to "рубль（卢布）"
    )

    private val mixedScriptRegex = Regex("""[а-яё][a-z]|[a-z][а-яё]""", RegexOption.IGNORE_CASE)
    private val spaceBeforeCommaRegex = Regex("""\s+,""")
    private val orthoZhyShyRegex = Regex("""(?:жы|шы)""", RegexOption.IGNORE_CASE)
    private val commaChtoRegex = Regex(""",\s*что(?=\s|$|[.,!?])""", RegexOption.IGNORE_CASE)
    private val missingCommaChtoRegex = Regex("""(?:^|\s)знаю\s+что(?=\s|$|[.,!?])""", RegexOption.IGNORE_CASE)

    fun wordFinalDevoicedConsonant(word: String): String? {
        val clean = word.trim().lowercase().replace("\u0301", "")
        return clean.lastOrNull()?.let { finalDevoiceMap[it] }
    }

    fun lookupPrepositionCases(prep: String): List<String> =
        prepositionCases[prep.trim().lowercase()].orEmpty()

    fun expandAbbreviation(abbr: String): String? =
        abbreviations[abbr.trim().lowercase()]

    fun annotateEssayOrthography(text: String): List<String> {
        val codes = mutableListOf<String>()
        if (mixedScriptRegex.containsMatchIn(text)) codes.add("MIXED_SCRIPT")
        if (spaceBeforeCommaRegex.containsMatchIn(text)) codes.add("SPACE_BEFORE_COMMA")
        if (orthoZhyShyRegex.containsMatchIn(text)) codes.add("ORTHO_ZHY_SHY")
        if (!commaChtoRegex.containsMatchIn(text) && missingCommaChtoRegex.containsMatchIn(text)) {
            codes.add("MISSING_COMMA_CHTO")
        }
        return codes
    }
}
