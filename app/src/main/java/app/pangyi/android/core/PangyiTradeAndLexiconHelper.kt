package app.pangyi.android.core

/**
 * Pure Kotlin offline helper for Russian false-friend alerts, Incoterms 2020,
 * customs checklists, and Russian 6-digit postal validation (mirrors backend & iOS).
 */
object PangyiTradeAndLexiconHelper {
    data class FalseFriend(val ru: String, val wrongZh: String, val rightZh: String, val note: String)
    data class IncotermInfo(
        val code: String,
        val sellerRiskEnd: String,
        val buyerHandlesExport: Boolean,
        val freightBy: String,
        val insuranceBy: String
    )

    val falseFriends: List<FalseFriend> = listOf(
        FalseFriend("магази\u0301н", "杂志", "商店", "英语 magazine 在俄语是 журна\u0301л"),
        FalseFriend("фами\u0301лия", "家庭", "姓氏", "家庭是 семья\u0301"),
        FalseFriend("бискви\u0301т", "饼干", "海绵蛋糕", "硬饼干是 пече\u0301нье"),
        FalseFriend("арти\u0301ст", "艺术家/画家", "演员/艺人", "画家是 худо\u0301жник"),
        FalseFriend("бато\u0301н", "棍子", "长条白面包", "面包店常用词"),
        FalseFriend("кабине\u0301т", "橱柜", "办公室/诊室/书房", "橱柜是 шкаф"),
        FalseFriend("проду\u0301кты", "工业产品", "食品/副食品", "工业产品是 проду\u0301кция"),
        FalseFriend("интеллиге\u0301нт", "聪明人", "知识分子", "侧重文化与社会属性")
    )

    private val incotermsMap: Map<String, IncotermInfo> = mapOf(
        "EXW" to IncotermInfo("EXW", "卖方工厂交货", true, "buyer", "buyer"),
        "FCA" to IncotermInfo("FCA", "交至指定承运人", false, "buyer", "buyer"),
        "FOB" to IncotermInfo("FOB", "起运港装船越过船舷", false, "buyer", "buyer"),
        "CIF" to IncotermInfo("CIF", "起运港装船完成", false, "seller", "seller"),
        "DAP" to IncotermInfo("DAP", "目的港/地指定地点卸载前", false, "seller", "optional_seller"),
        "DDP" to IncotermInfo("DDP", "目的国完税交货", false, "seller", "optional_seller")
    )

    fun lookupFalseFriend(query: String): FalseFriend? {
        val key = normalizeRu(query)
        return falseFriends.firstOrNull { normalizeRu(it.ru) == key }
    }

    fun lookupIncoterm(code: String): IncotermInfo? = incotermsMap[code.trim().uppercase()]

    fun customsChecklist(incoterm: String): List<String> {
        val term = incoterm.trim().uppercase()
        val docs = mutableListOf("商业发票 (Commercial Invoice)", "装箱单 (Packing List)", "合同 (Contract)")
        if (term in setOf("CIF", "FOB", "CFR")) docs.add("海运提单 (Bill of Lading)")
        if (term == "CIF") docs.add("货运保险单 (Insurance Policy)")
        if (term == "DDP") docs.add("目的国完税清关凭证 (Import Duty Receipt)")
        return docs
    }

    fun isValidRussianPostalCode(code: String): Boolean {
        val clean = code.trim()
        return clean.length == 6 && clean.all { it in '0'..'9' }
    }

    private fun normalizeRu(s: String): String =
        s.trim().lowercase().replace("\u0301", "").replace('ё', 'е')
}
