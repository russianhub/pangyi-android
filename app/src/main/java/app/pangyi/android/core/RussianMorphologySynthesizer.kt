package app.pangyi.android.core

/**
 * 1:1 Kotlin port of iOS PR #45 `RussianMorphologySynthesizer.swift`.
 * Synthesizes full Russian declension/conjugation tables & usage tips for any word in the 210K+ dictionary,
 * preferring real SQLite UniMorph forms when available and falling back to accurate Russian morphological rules.
 */

data class LexemeCaseRow(
    val caseName: String,
    val singular: String,
    val plural: String
)

data class LexemeGrammar(
    val summaryTag: String,
    val gender: String? = null,
    val animacy: String? = null,
    val reflexive: Boolean = false,
    val nounCases: List<LexemeCaseRow> = emptyList(),
    val irregularNote: String? = null,
    val verbConjugation: List<WordForm> = emptyList(),
    val pastForms: String? = null,
    val imperative: String? = null,
    val adjectiveForms: List<WordForm> = emptyList(),
    val usageRule: String? = null
)

data class SynthesizedLexemeGuide(
    val grammar: LexemeGrammar?,
    val usagePoints: List<String>,
    val suggestedBaseLemma: String? = null
)

enum class InferredRussianPOS {
    NOUN, ADJECTIVE, VERB, ADVERB, PREPOSITION, OTHER
}

object RussianMorphologySynthesizer {
    private val sevenLetterChars = setOf('г', 'к', 'х', 'ж', 'ш', 'ч', 'щ')
    private val fiveLetterChars = setOf('ж', 'ш', 'ч', 'щ', 'ц')
    private val sibilants = setOf('ж', 'ш', 'ч', 'щ')
    private val russianVowels = setOf('а', 'е', 'ё', 'и', 'о', 'у', 'ы', 'э', 'ю', 'я')

    fun synthesize(entry: Lexeme): SynthesizedLexemeGuide? {
        val cleanLemma = RussianTextProcessor.stripStress(entry.lemma).trim().lowercase()
        if (cleanLemma.isEmpty() || !RussianTextProcessor.containsCyrillic(cleanLemma) || cleanLemma.contains(' ')) {
            return null
        }

        val pos = inferPOS(cleanLemma, entry.gloss, entry.forms)
        val suggestedBase = detectSuggestedBaseLemma(cleanLemma, entry.gloss, pos)

        // 1. Prefer real UniMorph / Wiktionary SQLite forms when hydrated
        if (entry.forms.isNotEmpty()) {
            val fromReal = buildGrammarFromUniMorph(cleanLemma, pos, entry.forms)
            if (fromReal != null) {
                val tips = buildUsagePoints(cleanLemma, entry.stress, pos, fromReal, isRuleSynthesized = false)
                return SynthesizedLexemeGuide(fromReal, tips, suggestedBase)
            }
        }

        // 2. Fallback to rule-based Russian morphology synthesizer
        val synthesized: LexemeGrammar? = when (pos) {
            InferredRussianPOS.ADJECTIVE -> synthesizeAdjective(cleanLemma)
            InferredRussianPOS.VERB -> synthesizeVerb(cleanLemma)
            InferredRussianPOS.NOUN -> {
                if (suggestedBase != null && (cleanLemma.endsWith("ская") || cleanLemma.endsWith("цкая"))) {
                    synthesizeAdjective(suggestedBase)
                } else {
                    synthesizeNoun(cleanLemma)
                }
            }
            InferredRussianPOS.ADVERB -> LexemeGrammar(
                summaryTag = "副词 · 无词形变化",
                usageRule = "俄语副词没有性、数、格和人称变化，通常修饰动词、形容词或整个句子；由性质形容词派生的 -о/-е 副词常可构成比较级。"
            )
            InferredRussianPOS.PREPOSITION -> LexemeGrammar(
                summaryTag = "前置词 · 支配名词格",
                usageRule = "俄语前置词本身不变化，需根据语义支配后续名词/代词的特定格（如二格、三格、四格、五格或六格）。"
            )
            InferredRussianPOS.OTHER -> null
        }

        val tips = buildUsagePoints(cleanLemma, entry.stress, pos, synthesized, isRuleSynthesized = true)
        if (synthesized == null && tips.isEmpty() && suggestedBase == null) return null
        return SynthesizedLexemeGuide(synthesized, tips, suggestedBase)
    }

    fun localizeFormLabel(raw: String): String {
        val upper = raw.uppercase()
        if (!upper.contains(';')) return raw
        val tags = upper.split(';').toSet()
        val parts = mutableListOf<String>()

        when {
            "MASC" in tags -> parts.add("阳性")
            "FEM" in tags -> parts.add("阴性")
            "NEUT" in tags -> parts.add("中性")
        }
        when {
            "SG" in tags -> parts.add("单数")
            "PL" in tags -> parts.add("复数")
        }
        when {
            "PRS" in tags -> parts.add("现在时")
            "FUT" in tags -> parts.add("将来时")
            "PST" in tags -> parts.add("过去时")
            "IMP" in tags -> parts.add("命令式")
        }
        when {
            "1" in tags -> parts.add("第一人称")
            "2" in tags -> parts.add("第二人称")
            "3" in tags -> parts.add("第三人称")
        }
        when {
            "NOM" in tags -> parts.add("一格（主格）")
            "GEN" in tags -> parts.add("二格（属格）")
            "DAT" in tags -> parts.add("三格（与格）")
            "ACC" in tags -> parts.add("四格（宾格）")
            "INS" in tags -> parts.add("五格（工具格）")
            "ESS" in tags || "LOC" in tags || "PRP" in tags -> parts.add("六格（前置格）")
        }
        return if (parts.isEmpty()) raw else parts.joinToString(" · ")
    }

    fun inferPOS(lemma: String, gloss: String, forms: List<WordForm> = emptyList()): InferredRussianPOS {
        val firstTag = forms.firstOrNull()?.label?.uppercase().orEmpty()
        if (firstTag.startsWith("V;")) return InferredRussianPOS.VERB
        if (firstTag.startsWith("ADJ;")) return InferredRussianPOS.ADJECTIVE
        if (firstTag.startsWith("N;")) return InferredRussianPOS.NOUN

        val headGloss = gloss.take(24).lowercase()
        if (headGloss.contains("[动]") || headGloss.contains("【动】") || headGloss.startsWith("动.") || headGloss.startsWith("v.") || headGloss.contains("动词")) {
            return InferredRussianPOS.VERB
        }
        if (headGloss.contains("[形]") || headGloss.contains("【形】") || headGloss.startsWith("形.") || headGloss.startsWith("adj.") || headGloss.contains("形容词")) {
            return InferredRussianPOS.ADJECTIVE
        }
        if (headGloss.contains("[副]") || headGloss.contains("【副】") || headGloss.startsWith("副.") || headGloss.startsWith("adv.") || headGloss.contains("副词")) {
            return InferredRussianPOS.ADVERB
        }
        if (headGloss.contains("[前]") || headGloss.contains("【前】") || headGloss.contains("[介]") || headGloss.startsWith("前.") || headGloss.startsWith("prep.") || headGloss.contains("前置词")) {
            return InferredRussianPOS.PREPOSITION
        }
        if (headGloss.contains("[名]") || headGloss.contains("【名】") || headGloss.startsWith("名.") || headGloss.startsWith("n.") || headGloss.contains("名词")) {
            return InferredRussianPOS.NOUN
        }

        val verbEndings = listOf("ться", "тись", "чься", "ать", "ять", "ить", "еть", "овать", "евать", "нуть", "ти")
        if (verbEndings.any { lemma.endsWith(it) }) return InferredRussianPOS.VERB

        if (lemma.length >= 4 && listOf("ский", "цкий", "ный", "ной", "ый", "ий", "ой").any { lemma.endsWith(it) }) {
            return InferredRussianPOS.ADJECTIVE
        }
        if (lemma.length >= 4 && (lemma.endsWith("о") || lemma.endsWith("е")) && gloss.contains("地")) {
            return InferredRussianPOS.ADVERB
        }
        return InferredRussianPOS.NOUN
    }

    fun detectSuggestedBaseLemma(lemma: String, gloss: String, pos: InferredRussianPOS): String? {
        if (lemma.length < 5) return null
        if (lemma.endsWith("ская") || lemma.endsWith("ское") || lemma.endsWith("ские") ||
            lemma.endsWith("цкая") || lemma.endsWith("цкое") || lemma.endsWith("цкие")
        ) {
            return lemma.dropLast(2) + "ий"
        }
        if (gloss.startsWith("俄解：")) {
            if (lemma.endsWith("ая")) {
                val stem = lemma.dropLast(2)
                return if (stem.lastOrNull() in sevenLetterChars) stem + "ий" else stem + "ый"
            }
            if (lemma.endsWith("яя")) return lemma.dropLast(2) + "ий"
        }
        return null
    }

    private fun buildGrammarFromUniMorph(lemma: String, pos: InferredRussianPOS, forms: List<WordForm>): LexemeGrammar? {
        val tagged = forms.map { it.surface to it.label.uppercase().split(';').toSet() }
        fun find(req: List<String>): String? =
            tagged.firstOrNull { (_, tags) -> req.all { it in tags } }?.first

        if (pos == InferredRussianPOS.VERB || tagged.any { "V" in it.second }) {
            val tenseTag = if (tagged.any { "PRS" in it.second }) "PRS" else "FUT"
            val tenseTitle = if (tenseTag == "PRS") "现在时" else "将来时"
            val personSpecs = listOf(
                "я（我）" to listOf(tenseTag, "1", "SG"),
                "ты（你）" to listOf(tenseTag, "2", "SG"),
                "он/она（他/她）" to listOf(tenseTag, "3", "SG"),
                "мы（我们）" to listOf(tenseTag, "1", "PL"),
                "вы（你们/您）" to listOf(tenseTag, "2", "PL"),
                "они（他们）" to listOf(tenseTag, "3", "PL")
            )
            val conj = personSpecs.mapNotNull { (label, req) ->
                find(req)?.let { WordForm(it, "$tenseTitle · $label") }
            }
            val pastParts = listOfNotNull(
                find(listOf("PST", "MASC", "SG"))?.let { "阳 $it" },
                find(listOf("PST", "FEM", "SG"))?.let { "阴 $it" },
                find(listOf("PST", "NEUT", "SG"))?.let { "中 $it" },
                find(listOf("PST", "PL"))?.let { "复 $it" }
            )
            val impParts = listOfNotNull(
                find(listOf("IMP", "2", "SG"))?.let { "单 $it" },
                find(listOf("IMP", "2", "PL"))?.let { "复 $it" }
            )
            if (conj.isNotEmpty() || pastParts.isNotEmpty()) {
                val isRefl = lemma.endsWith("ся") || lemma.endsWith("сь")
                return LexemeGrammar(
                    summaryTag = if (isRefl) "反身动词 · 词库实测变位" else "动词 · 词库实测变位",
                    reflexive = isRefl,
                    verbConjugation = conj,
                    pastForms = pastParts.takeIf { it.isNotEmpty() }?.joinToString(" / "),
                    imperative = impParts.takeIf { it.isNotEmpty() }?.joinToString(" / ")
                )
            }
        }

        if (pos == InferredRussianPOS.ADJECTIVE || tagged.any { "ADJ" in it.second }) {
            val adjForms = listOfNotNull(
                find(listOf("MASC", "SG", "NOM"))?.let { WordForm(it, "阳性单数（一格）") },
                find(listOf("FEM", "SG", "NOM"))?.let { WordForm(it, "阴性单数（一格）") },
                find(listOf("NEUT", "SG", "NOM"))?.let { WordForm(it, "中性单数（一格）") },
                find(listOf("PL", "NOM"))?.let { WordForm(it, "复数（一格）") },
                find(listOf("MASC", "SG", "GEN"))?.let { WordForm(it, "阳性二格（属格）") },
                find(listOf("FEM", "SG", "GEN"))?.let { WordForm(it, "阴性二格（属格）") },
                find(listOf("MASC", "SG", "DAT"))?.let { WordForm(it, "阳性三格（与格）") },
                find(listOf("FEM", "SG", "ACC"))?.let { WordForm(it, "阴性四格（宾格）") },
                find(listOf("MASC", "SG", "INS"))?.let { WordForm(it, "阳性五格（工具格）") },
                find(listOf("MASC", "SG", "ESS"))?.let { WordForm(it, "阳性六格（前置格）") }
            )
            if (adjForms.size >= 3) {
                return LexemeGrammar(
                    summaryTag = "形容词 · 词库实测变格",
                    adjectiveForms = adjForms,
                    usageRule = "形容词须与所修饰名词保持性、数、格完全一致。"
                )
            }
        }

        fun findCase(num: String, caseTags: List<String>): String? =
            tagged.firstOrNull { (_, tags) -> num in tags && caseTags.any { it in tags } }?.first

        val caseSpecs = listOf(
            "一格（主格）" to listOf("NOM"),
            "二格（属格）" to listOf("GEN"),
            "三格（与格）" to listOf("DAT"),
            "四格（宾格）" to listOf("ACC"),
            "五格（工具格）" to listOf("INS"),
            "六格（前置格）" to listOf("ESS", "LOC", "PRP")
        )
        val rows = caseSpecs.mapNotNull { (label, cTags) ->
            val sg = findCase("SG", cTags)
            val pl = findCase("PL", cTags)
            if (sg != null || pl != null) LexemeCaseRow(label, sg ?: "—", pl ?: "—") else null
        }
        if (rows.size >= 3) {
            val gender = when {
                tagged.any { "MASC" in it.second } -> "阳性"
                tagged.any { "FEM" in it.second } -> "阴性"
                tagged.any { "NEUT" in it.second } -> "中性"
                else -> null
            }
            val animacy = when {
                tagged.any { "ANIM" in it.second } -> "动物"
                tagged.any { "INAN" in it.second } -> "非动物"
                else -> null
            }
            val tag = listOfNotNull(gender, animacy, "词库实测六格").joinToString(" · ")
            return LexemeGrammar(summaryTag = tag, gender = gender, animacy = animacy, nounCases = rows)
        }
        return null
    }

    fun synthesizeAdjective(lemma: String): LexemeGrammar? {
        if (lemma.length < 4) return null
        val ending2 = lemma.takeLast(2)
        if (ending2 !in listOf("ый", "ий", "ой")) return null
        val stem = lemma.dropLast(2)
        val last = stem.lastOrNull() ?: return null

        val isSoft = ending2 == "ий" && last !in sevenLetterChars
        val isSeven = last in sevenLetterChars
        val isFive = last in fiveLetterChars

        val mascNom = lemma
        val femNom = stem + if (isSoft) "яя" else "ая"
        val neutNom = stem + if (isSoft || isFive) "ее" else "ое"
        val plNom = stem + if (isSoft || isSeven) "ие" else "ые"
        val mascGen = stem + if (isSoft) "его" else "ого"
        val mascDat = stem + if (isSoft) "ему" else "ому"
        val mascIns = stem + if (isSoft || isSeven) "им" else "ым"
        val mascPrep = stem + if (isSoft) "ем" else "ом"
        val femOblique = stem + if (isSoft || isFive) "ей" else "ой"
        val femAcc = stem + if (isSoft) "юю" else "ую"
        val plGenPrep = stem + if (isSoft || isSeven) "их" else "ых"
        val plDat = stem + if (isSoft || isSeven) "им" else "ым"
        val plIns = stem + if (isSoft || isSeven) "ими" else "ыми"

        val rows = listOf(
            LexemeCaseRow("一格（主格）", "$mascNom / $femNom / $neutNom", plNom),
            LexemeCaseRow("二格（属格）", "$mascGen / $femOblique", plGenPrep),
            LexemeCaseRow("三格（与格）", "$mascDat / $femOblique", plDat),
            LexemeCaseRow("四格（宾格）", "$mascNom / $femAcc / $neutNom", plNom),
            LexemeCaseRow("五格（工具格）", "$mascIns / $femOblique", plIns),
            LexemeCaseRow("六格（前置格）", "$mascPrep / $femOblique", plGenPrep)
        )
        val adjForms = listOf(
            WordForm(mascNom, "阳性单数"),
            WordForm(femNom, "阴性单数"),
            WordForm(neutNom, "中性单数"),
            WordForm(plNom, "复数形式")
        )
        val ruleNote = when {
            isSeven -> "词干以「$last」结尾，适用俄语七字母拼写规则（г/к/х/ж/ш/ч/щ 后写 и 不写 ы）。"
            isSoft -> "软变化形容词，词尾以 я/е/ю/и 为主。"
            else -> "标准硬变化形容词，须与所修饰名词保持性、数、格一致。"
        }
        return LexemeGrammar(
            summaryTag = when {
                isSoft -> "形容词 · 软变化"
                isSeven -> "形容词 · 混合变化"
                else -> "形容词 · 硬变化"
            },
            nounCases = rows,
            irregularNote = "单数列按「阳 / 阴（/ 中）」排列；修饰动物名词时四格同二格。",
            adjectiveForms = adjForms,
            usageRule = ruleNote
        )
    }

    fun synthesizeNoun(lemma: String): LexemeGrammar? {
        if (lemma.length < 2) return null
        val last = lemma.last()

        if (lemma.endsWith("ие")) {
            val stem = lemma.dropLast(2)
            return LexemeGrammar(
                summaryTag = "中性 · -ие 特殊变格",
                gender = "中性",
                nounCases = listOf(
                    LexemeCaseRow("一格（主格）", lemma, "${stem}ия"),
                    LexemeCaseRow("二格（属格）", "${stem}ия", "${stem}ий"),
                    LexemeCaseRow("三格（与格）", "${stem}ию", "${stem}иям"),
                    LexemeCaseRow("四格（宾格）", lemma, "${stem}ия"),
                    LexemeCaseRow("五格（工具格）", "${stem}ием", "${stem}иями"),
                    LexemeCaseRow("六格（前置格）", "${stem}ии", "${stem}иях")
                ),
                usageRule = "以 -ие 结尾的中性名词单数六格以 -ии 结尾（而非 -ие）。"
            )
        }

        if (lemma.endsWith("ия")) {
            val stem = lemma.dropLast(2)
            return LexemeGrammar(
                summaryTag = "阴性 · -ия 特殊变格",
                gender = "阴性",
                nounCases = listOf(
                    LexemeCaseRow("一格（主格）", lemma, "${stem}ии"),
                    LexemeCaseRow("二格（属格）", "${stem}ии", "${stem}ий"),
                    LexemeCaseRow("三格（与格）", "${stem}ии", "${stem}иям"),
                    LexemeCaseRow("四格（宾格）", "${stem}ию", "${stem}ии"),
                    LexemeCaseRow("五格（工具格）", "${stem}ией", "${stem}иями"),
                    LexemeCaseRow("六格（前置格）", "${stem}ии", "${stem}иях")
                ),
                usageRule = "以 -ия 结尾的阴性名词，单数二、三、六格均为 -ии。"
            )
        }

        if (last == 'а' || last == 'я') {
            val stem = lemma.dropLast(1)
            val stemLast = stem.lastOrNull()
            val soft = last == 'я'
            val seven = stemLast in sevenLetterChars
            val five = stemLast in fiveLetterChars
            val sgGen = stem + if (soft || seven) "и" else "ы"
            val sgIns = stem + if (soft || five) "ей" else "ой"
            val plGen = if (soft) "${stem}ь" else stem
            return LexemeGrammar(
                summaryTag = if (soft) "阴性 · 软变化名词" else "阴性 · 第一变格法",
                gender = "阴性",
                nounCases = listOf(
                    LexemeCaseRow("一格（主格）", lemma, sgGen),
                    LexemeCaseRow("二格（属格）", sgGen, plGen),
                    LexemeCaseRow("三格（与格）", "${stem}е", stem + if (soft) "ям" else "ам"),
                    LexemeCaseRow("四格（宾格）", stem + if (soft) "ю" else "у", sgGen),
                    LexemeCaseRow("五格（工具格）", sgIns, stem + if (soft) "ями" else "ами"),
                    LexemeCaseRow("六格（前置格）", "${stem}е", stem + if (soft) "ях" else "ах")
                )
            )
        }

        if (last == 'о' || last == 'е') {
            val stem = lemma.dropLast(1)
            val soft = last == 'е'
            return LexemeGrammar(
                summaryTag = if (soft) "中性 · 软变化名词" else "中性 · 第二变格法",
                gender = "中性",
                nounCases = listOf(
                    LexemeCaseRow("一格（主格）", lemma, stem + if (soft) "я" else "а"),
                    LexemeCaseRow("二格（属格）", stem + if (soft) "я" else "а", if (soft) "${stem}ей" else stem),
                    LexemeCaseRow("三格（与格）", stem + if (soft) "ю" else "у", stem + if (soft) "ям" else "ам"),
                    LexemeCaseRow("四格（宾格）", lemma, stem + if (soft) "я" else "а"),
                    LexemeCaseRow("五格（工具格）", stem + if (soft) "ем" else "ом", stem + if (soft) "ями" else "ами"),
                    LexemeCaseRow("六格（前置格）", "${stem}е", stem + if (soft) "ях" else "ах")
                )
            )
        }

        if (last == 'ь') {
            val stem = lemma.dropLast(1)
            val likelyFem = lemma.endsWith("ость") || lemma.endsWith("есть") || lemma.endsWith("знь") || stem.lastOrNull() in sibilants
            return if (likelyFem) {
                LexemeGrammar(
                    summaryTag = "阴性 · 第三变格法 (-ь)",
                    gender = "阴性",
                    nounCases = listOf(
                        LexemeCaseRow("一格（主格）", lemma, "${stem}и"),
                        LexemeCaseRow("二格（属格）", "${stem}и", "${stem}ей"),
                        LexemeCaseRow("三格（与格）", "${stem}и", "${stem}ям"),
                        LexemeCaseRow("四格（宾格）", lemma, "${stem}и"),
                        LexemeCaseRow("五格（工具格）", "${stem}ью", "${stem}ями"),
                        LexemeCaseRow("六格（前置格）", "${stem}и", "${stem}ях")
                    )
                )
            } else {
                LexemeGrammar(
                    summaryTag = "阳性 · 软变化名词 (-ь)",
                    gender = "阳性",
                    nounCases = listOf(
                        LexemeCaseRow("一格（主格）", lemma, "${stem}и"),
                        LexemeCaseRow("二格（属格）", "${stem}я", "${stem}ей"),
                        LexemeCaseRow("三格（与格）", "${stem}ю", "${stem}ям"),
                        LexemeCaseRow("四格（宾格）", lemma, "${stem}и"),
                        LexemeCaseRow("五格（工具格）", "${stem}ем", "${stem}ями"),
                        LexemeCaseRow("六格（前置格）", "${stem}е", "${stem}ях")
                    )
                )
            }
        }

        if (last == 'й') {
            val stem = lemma.dropLast(1)
            return LexemeGrammar(
                summaryTag = "阳性 · -й 软变化名词",
                gender = "阳性",
                nounCases = listOf(
                    LexemeCaseRow("一格（主格）", lemma, "${stem}и"),
                    LexemeCaseRow("二格（属格）", "${stem}я", "${stem}ев"),
                    LexemeCaseRow("三格（与格）", "${stem}ю", "${stem}ям"),
                    LexemeCaseRow("四格（宾格）", lemma, "${stem}и"),
                    LexemeCaseRow("五格（工具格）", "${stem}ем", "${stem}ями"),
                    LexemeCaseRow("六格（前置格）", "${stem}е", "${stem}ях")
                )
            )
        }

        if (last !in russianVowels) {
            val seven = last in sevenLetterChars
            val sib = last in sibilants
            return LexemeGrammar(
                summaryTag = "阳性 · 第二变格法",
                gender = "阳性",
                nounCases = listOf(
                    LexemeCaseRow("一格（主格）", lemma, lemma + if (seven) "и" else "ы"),
                    LexemeCaseRow("二格（属格）", "${lemma}а", lemma + if (sib) "ей" else "ов"),
                    LexemeCaseRow("三格（与格）", "${lemma}у", "${lemma}ам"),
                    LexemeCaseRow("四格（宾格）", lemma, lemma + if (seven) "и" else "ы"),
                    LexemeCaseRow("五格（工具格）", lemma + if (sib) "ем" else "ом", "${lemma}ами"),
                    LexemeCaseRow("六格（前置格）", "${lemma}е", "${lemma}ах")
                )
            )
        }
        return null
    }

    fun synthesizeVerb(lemma: String): LexemeGrammar? {
        val isRefl = lemma.endsWith("ся") || lemma.endsWith("сь")
        val base = if (isRefl) lemma.dropLast(2) else lemma
        if (base.length < 3) return null

        val sufV = if (isRefl) "сь" else ""
        val sufC = if (isRefl) "ся" else ""
        val pastStem = if (base.endsWith("ть")) base.dropLast(2) else base
        val pastForms = "阳 ${pastStem}л$sufC / 阴 ${pastStem}ла$sufV / 中 ${pastStem}ло$sufV / 复 ${pastStem}ли$sufV"

        var summary = if (isRefl) "反身动词" else "动词"
        val conj: List<WordForm>
        val imp: String

        when {
            base.endsWith("овать") -> {
                val stem = base.dropLast(5)
                conj = listOf(
                    WordForm("${stem}ую$sufV", "я（我）"),
                    WordForm("${stem}уешь$sufC", "ты（你）"),
                    WordForm("${stem}ует$sufC", "он/она（他/她）"),
                    WordForm("${stem}уем$sufC", "мы（我们）"),
                    WordForm("${stem}уете$sufV", "вы（你们/您）"),
                    WordForm("${stem}уют$sufC", "они（他们）")
                )
                imp = "单 ${stem}уй$sufC / 复 ${stem}уйте$sufV"
                summary += " · 第一变位法 (-овать)"
            }
            base.endsWith("евать") -> {
                val stem = base.dropLast(5)
                conj = listOf(
                    WordForm("${stem}юю$sufV", "я（我）"),
                    WordForm("${stem}юешь$sufC", "ты（你）"),
                    WordForm("${stem}юет$sufC", "он/она（他/她）"),
                    WordForm("${stem}юем$sufC", "мы（我们）"),
                    WordForm("${stem}юете$sufV", "вы（你们/您）"),
                    WordForm("${stem}юют$sufC", "они（他们）")
                )
                imp = "单 ${stem}юй$sufC / 复 ${stem}юйте$sufV"
                summary += " · 第一变位法 (-евать)"
            }
            base.endsWith("ить") -> {
                val stem = base.dropLast(3)
                val sib = stem.lastOrNull() in sibilants
                conj = listOf(
                    WordForm(stem + (if (sib) "у" else "ю") + sufV, "я（我）"),
                    WordForm("${stem}ишь$sufC", "ты（你）"),
                    WordForm("${stem}ит$sufC", "он/она（他/她）"),
                    WordForm("${stem}им$sufC", "мы（我们）"),
                    WordForm("${stem}ите$sufV", "вы（你们/您）"),
                    WordForm(stem + (if (sib) "ат" else "ят") + sufC, "они（他们）")
                )
                imp = "单 ${stem}и$sufV / 复 ${stem}ите$sufV"
                summary += " · 第二变位法 (-ить)"
            }
            base.endsWith("ать") || base.endsWith("ять") || base.endsWith("еть") -> {
                val stem = base.dropLast(2)
                conj = listOf(
                    WordForm("${stem}ю$sufV", "я（我）"),
                    WordForm("${stem}ешь$sufC", "ты（你）"),
                    WordForm("${stem}ет$sufC", "он/она（他/她）"),
                    WordForm("${stem}ем$sufC", "мы（我们）"),
                    WordForm("${stem}ете$sufV", "вы（你们/您）"),
                    WordForm("${stem}ют$sufC", "они（他们）")
                )
                imp = "单 ${stem}й$sufC / 复 ${stem}йте$sufV"
                summary += " · 第一变位法"
            }
            else -> return LexemeGrammar(summaryTag = summary, reflexive = isRefl, pastForms = pastForms)
        }

        return LexemeGrammar(
            summaryTag = summary,
            reflexive = isRefl,
            verbConjugation = conj,
            pastForms = pastForms,
            imperative = imp,
            usageRule = if (isRefl) "带 -ся/-сь 的反身动词通常为不及物动词，元音后接 -сь、辅音后接 -ся。" else "规则变位参考：少数不规则词干或重音移动请结合例句核对。"
        )
    }

    private fun buildUsagePoints(
        lemma: String,
        stress: String,
        pos: InferredRussianPOS,
        grammar: LexemeGrammar?,
        isRuleSynthesized: Boolean
    ): List<String> {
        val lines = mutableListOf<String>()
        if (stress.isNotBlank() && stress != lemma) {
            lines.add("重音标注：$stress（俄语非重读元音 о 常弱化为接近 а 的音，朗读时请突出重读音节）。")
        }
        when (pos) {
            InferredRussianPOS.ADJECTIVE -> {
                lines.add("句法用法：俄语形容词通常置于名词之前作定语，必须与所修饰名词保持性、数、格完全一致。")
                if (lemma.endsWith("ский") || lemma.endsWith("цкий")) {
                    lines.add("构词规律：-ский/-цкий 结尾多为关系形容词，通常没有短尾形式与比较级。")
                }
            }
            InferredRussianPOS.VERB -> {
                lines.add("句法用法：俄语动词分未完成体（过程/重复）与完成体（结果/一次性），过去时按主语性、数变化。")
                if (lemma.endsWith("ся") || lemma.endsWith("сь")) {
                    lines.add("反身后缀：元音字母后写作 -сь，辅音或软音符号后写作 -ся。")
                }
            }
            InferredRussianPOS.NOUN -> {
                grammar?.gender?.let { g ->
                    lines.add("性属与搭配：该词判定为「${g}名词」，修饰它的形容词与动词过去时须与「$g」保持一致。")
                }
                lines.add("格的用法：一格作主语，二格表所属/否定，三格表对象，四格作直接宾语，五格表工具/职业，六格与 в/на/о 连用表地点或话题。")
            }
            InferredRussianPOS.ADVERB -> lines.add("句法用法：副词无词尾变化，直接修饰动词、形容词或全句。")
            InferredRussianPOS.PREPOSITION -> lines.add("句法用法：前置词须与特定格的名词或代词连用，建议结合固定短语整体记忆。")
            InferredRussianPOS.OTHER -> Unit
        }
        if (isRuleSynthesized && grammar != null) {
            lines.add("智能变格/变位引擎：基于俄语标准构形规则离线即时生成。")
        }
        return lines
    }
}
