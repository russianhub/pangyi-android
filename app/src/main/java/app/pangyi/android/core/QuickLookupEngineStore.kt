package app.pangyi.android.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.URLEncoder
import java.util.UUID

/**
 * 1:1 Kotlin port of iOS PR #46 `QuickLookupEngineStore.swift` & `RussianMnemonicEngine`.
 * Powers the 6-card Quick Lookup Dock (AI Mnemonic, Morphology Sheet, BKRS, Qianyi, DeepL, Custom Engines).
 */

@Serializable
enum class QuickLookupToolKind {
    MNEMONIC,
    MORPHOLOGY,
    WEB,
    SETTINGS
}

@Serializable
enum class QuickLookupPalette(val labelZh: String, val colorHex: Long) {
    AMBER("琥珀金", 0xFFD97706),
    PURPLE("曜石紫", 0xFF7C3AED),
    CRIMSON("朱砂红", 0xFFDC2626),
    OCEAN("蔚海蓝", 0xFF0284C7),
    INDIGO("深靛蓝", 0xFF4338CA),
    TEAL("青瓷绿", 0xFF0D9488),
    EMERALD("翡翠绿", 0xFF059669),
    ROSE("绯樱粉", 0xFFE11D48)
}

@Serializable
data class QuickLookupTool(
    val id: String,
    val titleZh: String,
    val titleRu: String,
    val subtitleZh: String = "",
    val badgeSymbol: String = "🔍",
    val palette: QuickLookupPalette = QuickLookupPalette.OCEAN,
    val kind: QuickLookupToolKind = QuickLookupToolKind.WEB,
    val urlTemplate: String? = null,
    val reverseUrlTemplate: String? = null,
    val homeURL: String? = null,
    val isEnabled: Boolean = true,
    val isBuiltIn: Boolean = true
) {
    fun subtitle(ru: Boolean): String {
        if (!ru) return subtitleZh
        return when (id) {
            "builtin.mnemonic" -> "Разбор по составу, корни и подсказки (офлайн)"
            "builtin.morphology" -> "Склонение, спряжение и озвучка"
            "builtin.bkrs" -> "Большой китайско-русский словарь (быстрый поиск)"
            "builtin.qianyi" -> "Онлайн-словарь и примеры употребления"
            "builtin.deepl" -> "Умный перевод RU⇄ZH в одно касание"
            "builtin.reverso" -> "Примеры перевода в живом контексте"
            "builtin.yandex" -> "Популярный русско-китайский переводчик"
            "builtin.gramota" -> "Справочный портал: орфография и ударения"
            "builtin.wiktionary" -> "Этимология, склонение и родственные слова"
            "builtin.forvo" -> "Живое произношение от носителей языка"
            "builtin.settings" -> "Настройка 6 кнопок и своих сайтов"
            else -> subtitleZh
        }
    }
}

object QuickLookupEngineStore {
    const val MAX_ACTIVE_ACTION_SLOTS = 5
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val defaultTools: List<QuickLookupTool> = listOf(
        QuickLookupTool(
            id = "builtin.mnemonic",
            titleZh = "AI 记忆法",
            titleRu = "Мнемоника",
            subtitleZh = "构词拆解 + 词根助记 + 记忆口诀（秒开离线）",
            badgeSymbol = "💡",
            palette = QuickLookupPalette.AMBER,
            kind = QuickLookupToolKind.MNEMONIC,
            isEnabled = true,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.morphology",
            titleZh = "变格变位",
            titleRu = "Формы",
            subtitleZh = "全形态六格/六人称表 + 点击朗读",
            badgeSymbol = "🧩",
            palette = QuickLookupPalette.PURPLE,
            kind = QuickLookupToolKind.MORPHOLOGY,
            isEnabled = true,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.bkrs",
            titleZh = "大BKRS",
            titleRu = "БКРС",
            subtitleZh = "权威俄汉大词典（极速直达）",
            badgeSymbol = "大",
            palette = QuickLookupPalette.CRIMSON,
            kind = QuickLookupToolKind.WEB,
            urlTemplate = "https://bkrs.info/slovo.php?ch={word}",
            reverseUrlTemplate = "https://bkrs.info/slovo.php?ch={word}",
            homeURL = "https://bkrs.info/",
            isEnabled = true,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.qianyi",
            titleZh = "千亿词霸",
            titleRu = "Qianyi",
            subtitleZh = "老牌俄语词霸在线查词与例句",
            badgeSymbol = "📚",
            palette = QuickLookupPalette.OCEAN,
            kind = QuickLookupToolKind.WEB,
            urlTemplate = "https://www.qianyiciba.com/search?word={word}",
            reverseUrlTemplate = "https://www.qianyiciba.com/search?word={word}",
            homeURL = "https://www.qianyiciba.com/",
            isEnabled = true,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.deepl",
            titleZh = "DeepL",
            titleRu = "DeepL",
            subtitleZh = "智能识别俄⇄中方向，一键直译",
            badgeSymbol = "🌐",
            palette = QuickLookupPalette.INDIGO,
            kind = QuickLookupToolKind.WEB,
            urlTemplate = "https://www.deepl.com/translator#ru/zh-hans/{word}",
            reverseUrlTemplate = "https://www.deepl.com/translator#zh/ru/{word}",
            homeURL = "https://www.deepl.com/translator",
            isEnabled = true,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.reverso",
            titleZh = "Reverso",
            titleRu = "Reverso",
            subtitleZh = "地道双语语境例句库",
            badgeSymbol = "💬",
            palette = QuickLookupPalette.EMERALD,
            kind = QuickLookupToolKind.WEB,
            urlTemplate = "https://context.reverso.net/translation/russian-chinese/{word}",
            reverseUrlTemplate = "https://context.reverso.net/translation/chinese-russian/{word}",
            homeURL = "https://context.reverso.net/translation/",
            isEnabled = false,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.yandex",
            titleZh = "Yandex",
            titleRu = "Яндекс",
            subtitleZh = "俄罗斯本土国民级词典与翻译",
            badgeSymbol = "Я",
            palette = QuickLookupPalette.ROSE,
            kind = QuickLookupToolKind.WEB,
            urlTemplate = "https://translate.yandex.com/?source_lang=ru&target_lang=zh&text={word}",
            reverseUrlTemplate = "https://translate.yandex.com/?source_lang=zh&target_lang=ru&text={word}",
            homeURL = "https://translate.yandex.com/",
            isEnabled = false,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.gramota",
            titleZh = "Gramota",
            titleRu = "Грамота",
            subtitleZh = "俄罗斯官方正字法与重音权威查证",
            badgeSymbol = "✓",
            palette = QuickLookupPalette.TEAL,
            kind = QuickLookupToolKind.WEB,
            urlTemplate = "https://gramota.ru/poisk?query={word}&mode=slovari",
            reverseUrlTemplate = "https://gramota.ru/poisk?query={word}&mode=slovari",
            homeURL = "https://gramota.ru/",
            isEnabled = false,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.wiktionary",
            titleZh = "俄语维基",
            titleRu = "Викисловарь",
            subtitleZh = "俄语维基词典（词源、完整变格与同源词）",
            badgeSymbol = "W",
            palette = QuickLookupPalette.OCEAN,
            kind = QuickLookupToolKind.WEB,
            urlTemplate = "https://ru.wiktionary.org/wiki/{word}",
            reverseUrlTemplate = "https://zh.wiktionary.org/wiki/{word}",
            homeURL = "https://ru.wiktionary.org/",
            isEnabled = false,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.forvo",
            titleZh = "Forvo发音",
            titleRu = "Forvo",
            subtitleZh = "俄罗斯母语者真人实录发音",
            badgeSymbol = "🎙️",
            palette = QuickLookupPalette.EMERALD,
            kind = QuickLookupToolKind.WEB,
            urlTemplate = "https://forvo.com/word/{word}/#ru",
            reverseUrlTemplate = "https://forvo.com/search/{word}/ru/",
            homeURL = "https://forvo.com/languages/ru/",
            isEnabled = false,
            isBuiltIn = true
        ),
        QuickLookupTool(
            id = "builtin.settings",
            titleZh = "引擎设置",
            titleRu = "Сайты",
            subtitleZh = "自定义 6 格工具坞、排序与添加任意网址",
            badgeSymbol = "⚙️",
            palette = QuickLookupPalette.TEAL,
            kind = QuickLookupToolKind.SETTINGS,
            isEnabled = true,
            isBuiltIn = true
        )
    )

    fun decode(rawJson: String): List<QuickLookupTool> {
        if (rawJson.isBlank()) return defaultTools
        val parsed = runCatching { json.decodeFromString<List<QuickLookupTool>>(rawJson) }.getOrNull()
        if (parsed.isNullOrEmpty()) return defaultTools
        return if (parsed.any { it.kind == QuickLookupToolKind.SETTINGS }) parsed
        else parsed + defaultTools.filter { it.kind == QuickLookupToolKind.SETTINGS }
    }

    fun encode(tools: List<QuickLookupTool>): String = json.encodeToString(tools)

    fun dockTools(all: List<QuickLookupTool>): List<QuickLookupTool> {
        val enabledActions = all.filter { it.kind != QuickLookupToolKind.SETTINGS && it.isEnabled }
            .take(MAX_ACTIVE_ACTION_SLOTS)
        val settingsTile = all.firstOrNull { it.kind == QuickLookupToolKind.SETTINGS }
            ?: defaultTools.last()
        return enabledActions + settingsTile
    }

    fun customEngineCount(all: List<QuickLookupTool>): Int =
        all.count { !it.isBuiltIn }

    fun prependCustomTool(
        existing: List<QuickLookupTool>,
        custom: QuickLookupTool
    ): List<QuickLookupTool> {
        val nonSettings = existing.filterNot { it.kind == QuickLookupToolKind.SETTINGS || it.id == custom.id }
        val settings = existing.filter { it.kind == QuickLookupToolKind.SETTINGS }
            .ifEmpty { defaultTools.filter { it.kind == QuickLookupToolKind.SETTINGS } }
        return listOf(custom) + nonSettings + settings
    }

    fun normalizedCustomUrlTemplate(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        val lower = trimmed.lowercase()
        val candidate = when {
            lower.startsWith("http://") || lower.startsWith("https://") -> trimmed
            trimmed.contains("://") -> return null
            trimmed.contains(':') -> {
                val idx = trimmed.indexOf(':')
                val before = trimmed.substring(0, idx)
                val after = trimmed.substring(idx + 1)
                val portPrefix = after.takeWhile { it.isDigit() }
                if (!before.contains('.') || portPrefix.isEmpty()) return null
                "https://$trimmed"
            }
            else -> "https://$trimmed"
        }
        val probe = candidate.replace("{word}", "test")
        val uri = runCatching { URI(probe) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (uri.userInfo != null) return null
        if (!host.contains('.') || host.startsWith('.') || host.endsWith('.')) return null
        return candidate
    }

    fun isValidCustomUrlTemplate(raw: String): Boolean =
        normalizedCustomUrlTemplate(raw) != null

    private fun isSafeHttpUrl(raw: String): Boolean {
        val uri = runCatching { URI(raw) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        return (scheme == "http" || scheme == "https") && uri.userInfo == null && !uri.host.isNullOrBlank()
    }

    fun makeCustomWebTool(
        title: String,
        urlTemplate: String,
        palette: QuickLookupPalette = QuickLookupPalette.OCEAN
    ): QuickLookupTool {
        val cleanTitle = title.trim().ifEmpty { "自定义词典" }
        val cleanTpl = normalizedCustomUrlTemplate(urlTemplate)
        val home = cleanTpl?.let { tpl ->
            runCatching {
                val uri = URI(tpl.replace("{word}", ""))
                val scheme = uri.scheme?.lowercase()
                if ((scheme == "http" || scheme == "https") && uri.userInfo == null && !uri.host.isNullOrBlank()) "$scheme://${uri.host}/" else null
            }.getOrNull()
        }
        return QuickLookupTool(
            id = "custom.${UUID.randomUUID().toString().lowercase()}",
            titleZh = cleanTitle,
            titleRu = cleanTitle,
            subtitleZh = cleanTpl.orEmpty(),
            badgeSymbol = cleanTitle.take(1).uppercase(),
            palette = palette,
            kind = QuickLookupToolKind.WEB,
            urlTemplate = cleanTpl,
            reverseUrlTemplate = cleanTpl,
            homeURL = home,
            isEnabled = cleanTpl != null,
            isBuiltIn = false
        )
    }

    fun resolveUrl(tool: QuickLookupTool, query: String): String? {
        if (tool.kind != QuickLookupToolKind.WEB) return null
        val trimmed = query.trim().replace("\u0301", "")
        if (trimmed.isEmpty()) {
            val fallback = tool.homeURL ?: tool.urlTemplate?.replace("{word}", "") ?: return null
            return fallback.takeIf { isSafeHttpUrl(it) }
        }
        val useReverse = isMostlyCJK(trimmed) && !RussianTextProcessor.containsCyrillic(trimmed)
        val tpl = (if (useReverse) tool.reverseUrlTemplate else tool.urlTemplate) ?: tool.urlTemplate ?: return null
        if (tpl.isBlank()) return null
        val encoded = URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
        val resolved = if (tpl.contains("{word}")) tpl.replace("{word}", encoded) else tpl + encoded
        return resolved.takeIf { isSafeHttpUrl(it) }
    }

    fun isMostlyCJK(text: String): Boolean =
        text.any { ch -> ch.code in 0x4E00..0x9FFF || ch.code in 0x3400..0x4DBF }
}

// MARK: - Universal Offline Russian Mnemonic Engine

enum class MorphemeKind(val labelZh: String, val labelRu: String) {
    PREFIX("前缀", "Приставка"),
    ROOT("词根", "Корень"),
    SUFFIX("后缀", "Суффикс"),
    ENDING("词尾", "Окончание");

    fun label(ru: Boolean): String = if (ru) labelRu else labelZh
}

data class MorphemePiece(
    val text: String,
    val kind: MorphemeKind,
    val meaningZh: String
)

data class RussianMnemonicCard(
    val word: String,
    val gloss: String,
    val pieces: List<MorphemePiece>,
    val formulaSummary: String,
    val memoryHook: String,
    val grammarCue: String,
    val practiceTip: String
) {
    val copyableSummary: String
        get() = buildString {
            appendLine("【旁译俄语 · 单词记忆卡】$word")
            if (gloss.isNotBlank()) appendLine("释义：$gloss")
            if (formulaSummary.isNotBlank()) appendLine("拆解：$formulaSummary")
            appendLine("记忆法：$memoryHook")
            append("用法提示：$grammarCue")
        }
}

object RussianMnemonicEngine {
    private val prefixes = listOf(
        "пере" to "重新 / 跨过 / 过度",
        "пред" to "预先 / 在……之前",
        "анти" to "反 / 对抗",
        "противо" to "反对 / 相对",
        "пра" to "曾 / 远祖 / 原始",
        "при" to "靠近 / 附带 / 稍微",
        "про" to "穿过 / 彻底 / 错过",
        "под" to "在下方 / 靠近 / 暗中",
        "над" to "在上方 / 超出",
        "раз" to "分开 / 展开 / 彻底",
        "рас" to "分开 / 展开（清辅音前）",
        "без" to "无 / 缺乏",
        "бес" to "无 / 缺乏（清辅音前）",
        "воз" to "向上 / 恢复",
        "вос" to "向上 / 恢复（清辅音前）",
        "вы" to "向外 / 彻底完成",
        "недо" to "不足 / 欠缺",
        "не" to "否定 / 非",
        "об" to "围绕 / 遍及",
        "от" to "离开 / 分离 / 回应",
        "до" to "到达 / 补足",
        "за" to "开始 / 在后 / 过度",
        "на" to "向上 / 表面 / 大量",
        "по" to "稍微 / 开始 / 沿……",
        "со" to "共同 / 一起",
        "у" to "离去 / 稳固 / 完成",
        "вз" to "猛然向上",
        "вс" to "猛然向上（清辅音前）"
    )

    private val suffixes = listOf(
        "ическ" to "「……的」关系形容词后缀",
        "тельн" to "表示性质或倾向的形容词后缀",
        "ованн" to "被动/完成特征形容词后缀",
        "овать" to "动词构词后缀（常由外来词/名词派生）",
        "евать" to "动词构词后缀",
        "тель" to "施动者（人或工具）",
        "ость" to "抽象性质名词（恒为阴性）",
        "есть" to "抽象性质名词（恒为阴性）",
        "ени" to "动作或结果名词（中性）",
        "ани" to "动作或结果名词（中性）",
        "ств" to "状态 / 群体 / 领域名词（中性）",
        "ник" to "从事者 / 容器 / 场所（阳性）",
        "ниц" to "女性从事者 / 容器（阴性）",
        "ист" to "专业人士 / 主义者",
        "изм" to "主义 / 学说 / 现象",
        "очк" to "爱称 / 指小后缀",
        "ечк" to "爱称 / 指小后缀",
        "ушк" to "亲昵 / 指小后缀",
        "юшк" to "亲昵 / 指小后缀",
        "ск" to "所属 / 关系形容词后缀",
        "ов" to "所属 / 材料形容词后缀",
        "ев" to "所属 / 材料形容词后缀",
        "н" to "高频形容词构词后缀",
        "к" to "指小 / 阴性名词常见后缀"
    )

    fun analyze(
        rawWord: String,
        rawGloss: String = "",
        explicitPOS: InferredRussianPOS? = null
    ): RussianMnemonicCard {
        val stripped = rawWord.trim().replace("\u0301", "")
        val lower = stripped.lowercase()
        val gloss = rawGloss.trim()
        val pos = explicitPOS ?: RussianMorphologySynthesizer.inferPOS(lower, gloss)

        var remainder = lower
        val endingCandidates = when (pos) {
            InferredRussianPOS.ADJECTIVE -> listOf(
                "ий" to "阳性形容词尾", "ый" to "阳性形容词尾", "ой" to "重读阳性形容词尾",
                "ая" to "阴性形容词尾", "яя" to "软阴性形容词尾",
                "ое" to "中性形容词尾", "ее" to "软中性形容词尾",
                "ые" to "复数形容词尾", "ие" to "复数形容词尾"
            )
            InferredRussianPOS.VERB -> listOf(
                "ться" to "反身动词不定式", "тись" to "反身动词不定式",
                "ть" to "动词不定式词尾", "ти" to "动词不定式词尾", "чь" to "动词不定式词尾"
            )
            InferredRussianPOS.NOUN -> listOf(
                "ия" to "阴性名词词尾（二/三/六格为 -ии）", "ие" to "中性名词词尾（六格为 -ии）",
                "а" to "阴性名词常见词尾", "я" to "软阴性名词词尾",
                "о" to "中性名词词尾", "е" to "中性名词词尾",
                "ь" to "软音符号词尾（需记阴阳性）", "й" to "阳性名词词尾"
            )
            InferredRussianPOS.ADVERB -> listOf("о" to "由形容词派生的副词尾", "е" to "副词尾", "и" to "方式副词尾")
            else -> emptyList()
        }

        var endingPiece: MorphemePiece? = null
        for ((end, desc) in endingCandidates) {
            if (remainder.length > end.length + 2 && remainder.endsWith(end)) {
                endingPiece = MorphemePiece("-$end", MorphemeKind.ENDING, desc)
                remainder = remainder.dropLast(end.length)
                break
            }
        }

        var prefixPiece: MorphemePiece? = null
        for ((pre, desc) in prefixes) {
            if (remainder.length >= pre.length + 3 && remainder.startsWith(pre)) {
                prefixPiece = MorphemePiece("$pre-", MorphemeKind.PREFIX, desc)
                remainder = remainder.drop(pre.length)
                break
            }
        }

        var suffixPiece: MorphemePiece? = null
        for ((suf, desc) in suffixes) {
            if (remainder.length >= suf.length + 2 && remainder.endsWith(suf)) {
                suffixPiece = MorphemePiece("-$suf-", MorphemeKind.SUFFIX, desc)
                remainder = remainder.dropLast(suf.length)
                break
            }
        }

        val pieces = mutableListOf<MorphemePiece>()
        prefixPiece?.let { pieces.add(it) }
        if (remainder.isNotEmpty()) {
            pieces.add(MorphemePiece(remainder, MorphemeKind.ROOT, "核心词根（承载本词核心语义）"))
        }
        suffixPiece?.let { pieces.add(it) }
        endingPiece?.let { pieces.add(it) }

        val formula = pieces.joinToString(" + ") { it.text }
        val memoryHook = when {
            prefixPiece != null && suffixPiece != null ->
                "拆解记忆：前缀「${prefixPiece.text}」（${prefixPiece.meaningZh}）+ 核心词根「$remainder」+ 后缀「${suffixPiece.text}」（${suffixPiece.meaningZh}），把长词切成 3 块记，比死背字母快 3 倍。"
            prefixPiece != null ->
                "前缀锚点：先抓住前缀「${prefixPiece.text}」表示「${prefixPiece.meaningZh}」，再叠加词根「$remainder」，顺着画面直接推导出「${gloss.ifEmpty { stripped }}」。"
            suffixPiece != null ->
                "后缀归类：词根「$remainder」+ 后缀「${suffixPiece.text}」（${suffixPiece.meaningZh}），以后遇到同后缀词可以批量串联记忆。"
            else ->
                "核心词根词：「$stripped」本身就是高频短词根，建议结合重音位置大声跟读 3 遍，再配一个短句直接锁进长期记忆。"
        }

        val grammarCue = when (pos) {
            InferredRussianPOS.NOUN -> when {
                lower.endsWith("а") || lower.endsWith("я") -> "阴性名词特征明显，修饰它时形容词统一用阴性（-ая/-яя），四格直接变 -у/-ю。"
                lower.endsWith("о") || lower.endsWith("е") -> "中性名词：单数一格与四格同形，复数一格常变 -а/-я。"
                else -> "记名词时务必同步记「性 + 单数二格 + 复数一格」，遇到介词搭配才不会卡壳。"
            }
            InferredRussianPOS.ADJECTIVE -> "形容词需随被修饰名词的性、数、格同步变化；先熟记「阳性 -ий/-ый、阴性 -ая、中性 -ое、复数 -ые/-ие」。"
            InferredRussianPOS.VERB -> "记动词必抓三件套：「体（未完成体/完成体）+ я / ты / они 变位 + 支配第几格」。"
            InferredRussianPOS.ADVERB -> "副词不发生变格变位，直接放动词前后修饰动作，属于最容易立刻造句拿分的词类。"
            else -> "建议搭配「变格变位」与「大BKRS」核对真实语境例句，优先记固定词组而非孤立单字。"
        }

        val practiceTip = "30 秒速记动作：① 点朗读跟读重音 2 遍 → ② 默念拆解公式「${formula.ifEmpty { stripped }}」→ ③ 用它口头造一个 3 词小短语。"

        return RussianMnemonicCard(
            word = stripped,
            gloss = gloss,
            pieces = pieces,
            formulaSummary = formula,
            memoryHook = memoryHook,
            grammarCue = grammarCue,
            practiceTip = practiceTip
        )
    }
}
