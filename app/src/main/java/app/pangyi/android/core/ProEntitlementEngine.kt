package app.pangyi.android.core

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Serializable
data class ProDailyQuota(
    val dayUtc: String = "",
    val translateUsed: Int = 0,
    val translateLimit: Int = 10,
    val translateRemaining: Int = 10,
    val customEngineLimit: Int = 2
)

@Serializable
data class ProEntitlementSnapshot(
    val userId: String? = null,
    val tier: String = "free",
    val isPro: Boolean = false,
    val planId: String = "free",
    val source: String = "free",
    val status: String = "inactive",
    val isLifetime: Boolean = false,
    val expiresAt: String? = null,
    val updatedAt: String = "",
    val quota: ProDailyQuota = ProDailyQuota()
) {
    fun isActive(now: Instant = Instant.now()): Boolean {
        if (!isPro || status == "revoked") return false
        if (isLifetime) return true
        val rawExp = expiresAt?.takeIf { it.isNotBlank() } ?: return true
        val exp = runCatching { Instant.parse(rawExp) }.getOrNull() ?: return true
        return exp.isAfter(now)
    }

    fun canAddCustomEngine(currentCustomCount: Int, now: Instant = Instant.now()): Boolean {
        if (isActive(now)) return true
        val limit = if (quota.customEngineLimit > 0) quota.customEngineLimit else 2
        return currentCustomCount < limit
    }

    fun formattedExpiry(ru: Boolean): String {
        if (!isPro) return if (ru) "Бесплатный тариф" else "当前为免费版"
        if (isLifetime) return if (ru) "Пожизненный доступ" else "永久有效（终身买断）"
        val rawExp = expiresAt?.takeIf { it.isNotBlank() }
            ?: return if (ru) "Подписка активна" else "Pro 会员生效中"
        val formatted = runCatching {
            val instant = Instant.parse(rawExp)
            DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC).format(instant)
        }.getOrDefault(rawExp.take(10))
        return if (ru) "Действует до $formatted" else "有效期至 $formatted"
    }

    companion object {
        val FREE = ProEntitlementSnapshot()
    }
}

@Serializable
data class ProRedeemRequest(
    val code: String,
    val platform: String = "android"
)

@Serializable
data class ProRedeemResponse(
    val ok: Boolean = false,
    val redeemedPlanId: String = "",
    val durationDays: Int = 0,
    val isLifetime: Boolean = false,
    val entitlement: ProEntitlementSnapshot = ProEntitlementSnapshot.FREE
)

data class ProRedeemPlanOption(
    val planId: String,
    val titleZh: String,
    val titleRu: String,
    val priceZh: String,
    val subtitleZh: String,
    val subtitleRu: String,
    val badgeZh: String? = null,
    val badgeRu: String? = null,
    val isRecommended: Boolean = false
)

data class ProFeatureItem(
    val id: String,
    val emoji: String,
    val titleZh: String,
    val titleRu: String,
    val detailZh: String,
    val detailRu: String
)

object ProLegalLinks {
    const val WEBSITE = "https://russianhub.github.io/pangyi-ios/"
    const val PRIVACY_POLICY = "https://russianhub.github.io/pangyi-ios/privacy.html"
    const val TERMS_OF_SERVICE = "https://russianhub.github.io/pangyi-ios/terms.html"
    const val SUPPORT = "https://russianhub.github.io/pangyi-ios/support.html"
}

object ProEntitlementHelper {
    val androidRedeemPlans: List<ProRedeemPlanOption> = listOf(
        ProRedeemPlanOption(
            planId = "pro_365d",
            titleZh = "365 天年度卡",
            titleRu = "Pro на 1 год",
            priceZh = "¥68 / 年",
            subtitleZh = "折合 ¥0.19/天 · 立省 53% · 最受欢迎",
            subtitleRu = "Экономия 53% · самый популярный выбор",
            badgeZh = "最划算 · 省53%",
            badgeRu = "Выгодно −53%",
            isRecommended = true
        ),
        ProRedeemPlanOption(
            planId = "pro_lifetime",
            titleZh = "终身永久买断卡",
            titleRu = "Pro навсегда",
            priceZh = "¥148 永久",
            subtitleZh = "一次买断永久有效 · 考研/专四/留俄首选",
            subtitleRu = "Разовая покупка навсегда (iOS + Android)",
            badgeZh = "一次买断",
            badgeRu = "Навсегда"
        ),
        ProRedeemPlanOption(
            planId = "pro_90d",
            titleZh = "90 天考前冲刺季卡",
            titleRu = "Pro на 90 дней",
            priceZh = "¥28 / 季",
            subtitleZh = "适合专四/四六级/ТРКИ 考前集中冲刺",
            subtitleRu = "Для интенсивной подготовки к экзамену"
        ),
        ProRedeemPlanOption(
            planId = "pro_30d",
            titleZh = "30 天灵活月卡",
            titleRu = "Pro на 30 дней",
            priceZh = "¥12 / 月",
            subtitleZh = "低门槛深度体验全部 Pro 权益",
            subtitleRu = "Гибкий тариф на 1 месяц"
        )
    )

    val proFeatures: List<ProFeatureItem> = listOf(
        ProFeatureItem(
            id = "translate_quota",
            emoji = "⚡",
            titleZh = "每日在线翻译额度提升至 100 次",
            titleRu = "До 100 онлайн-переводов в день",
            detailZh = "免费版每日 10 次，Pro 享 10 倍高配额优先通道",
            detailRu = "Бесплатно 10/день, с Pro — 100/день"
        ),
        ProFeatureItem(
            id = "cross_platform_sync",
            emoji = "🔄",
            titleZh = "iOS ⇄ Android 跨端会员互通与 8 域云同步",
            titleRu = "Единый Pro и синхронизация iOS ⇄ Android",
            detailZh = "同一旁译账号登录双端，会员权益、生词本与复习进度全自动互通",
            detailRu = "Один аккаунт открывает Pro и синхронизирует прогресс на всех устройствах"
        ),
        ProFeatureItem(
            id = "unlimited_engines",
            emoji = "🧭",
            titleZh = "无限自定义快捷查词与 AI 助记引擎",
            titleRu = "Безлимитные словарные и AI-движки",
            detailZh = "突破免费版 2 个自定义引擎限制，自由管理 6 格工具坞",
            detailRu = "Добавляйте любые словари и AI-помощники без ограничений"
        ),
        ProFeatureItem(
            id = "advanced_wordbooks",
            emoji = "📚",
            titleZh = "全量进阶词书与考级专题（专四/考研/ТРКИ）",
            titleRu = "Все словари A2–B2 и экзамены ТРКИ",
            detailZh = "持续解锁留学生活、商务外贸与俄语考级精选语料",
            detailRu = "Полный доступ к материалам для учёбы и экзаменов"
        ),
        ProFeatureItem(
            id = "unlimited_export",
            emoji = "📦",
            titleZh = "生词本与错题本无上限导出（CSV / Anki / JSON）",
            titleRu = "Полный экспорт словаря и ошибок",
            detailZh = "随时备份与导出至 Anki 卡片或表格",
            detailRu = "Экспорт в Anki, CSV и локальные резервные копии"
        ),
        ProFeatureItem(
            id = "pro_arena_badge",
            emoji = "👑",
            titleZh = "西伯利亚自习风云榜 Pro 专属特快铭牌",
            titleRu = "Значок Pro в Транссибирском рейтинге",
            detailZh = "公开参与自习榜时展示专属金色列车标识",
            detailRu = "Выделяйтесь в рейтинге при открытом профиле"
        )
    )

    private val redeemRegex = Regex("""PY[\s\-_]?[A-Z0-9]{4}[\s\-_]?[A-Z0-9]{4}[\s\-_]?[A-Z0-9]{4}""")

    fun normalizeRedeemCode(raw: String): String =
        raw.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

    fun formatRedeemCodeInput(raw: String): String {
        val source = if (raw.length > 20) extractRedeemCode(raw) else raw
        val clean = normalizeRedeemCode(source).take(14)
        if (clean.length <= 2) return clean
        val prefix = clean.substring(0, 2)
        val rest = clean.substring(2)
        val chunks = rest.chunked(4)
        return (listOf(prefix) + chunks).joinToString("-")
    }

    /**
     * Extracts a `PY-XXXX-XXXX-XXXX` code even when the buyer copies an entire
     * Taobao/Weidian/WeChat auto-delivery message.
     */
    fun extractRedeemCode(raw: String): String {
        val upper = raw.uppercase()
        val match = redeemRegex.find(upper)
        val candidate = match?.value ?: upper
        val clean = normalizeRedeemCode(candidate).take(14)
        if (clean.length <= 2) return clean
        val prefix = clean.substring(0, 2)
        val rest = clean.substring(2)
        return (listOf(prefix) + rest.chunked(4)).joinToString("-")
    }
}
