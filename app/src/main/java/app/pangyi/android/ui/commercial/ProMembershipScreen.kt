package app.pangyi.android.ui.commercial

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.AppThemePreference
import app.pangyi.android.core.CloudAccountClient
import app.pangyi.android.core.ProEntitlementHelper
import app.pangyi.android.core.ProLegalLinks
import app.pangyi.android.ui.components.pangyiConfirm
import app.pangyi.android.ui.theme.PangyiCardBorderDark
import app.pangyi.android.ui.theme.PangyiCardBorderLight
import app.pangyi.android.ui.theme.PangyiHeroEndLight
import app.pangyi.android.ui.theme.PangyiHeroStartLight
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProMembershipScreen(
    prefs: AppPreferences,
    prefsRepo: AppPreferencesRepository,
    onOpenAccountLogin: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val ru = prefs.usesRussianUi
    val isDark = when (prefs.theme) {
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
    }
    val cardBorder = if (isDark) PangyiCardBorderDark else PangyiCardBorderLight
    val client = remember(prefs.cloudApiBaseUrl, ru) { CloudAccountClient(prefs.cloudApiBaseUrl, ru = ru) }

    var redeemCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val entitlement = prefs.proEntitlement
    val isProActive = entitlement.isActive()

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun refreshEntitlement() {
        if (!prefs.isCloudLoggedIn) return
        scope.launch {
            busy = true
            errorMessage = null
            client.fetchEntitlement(prefs.cloudAuthToken).onSuccess { snap ->
                prefsRepo.updateProEntitlement(snap)
                statusMessage = if (ru) "Статус подписки синхронизирован." else "云端会员权益已同步刷新。"
            }.onFailure { err ->
                errorMessage = err.message ?: if (ru) "Ошибка сети" else "网络异常，已保留本地缓存状态"
            }
            busy = false
        }
    }

    LaunchedEffect(prefs.cloudAuthToken, prefs.cloudApiBaseUrl) {
        if (prefs.isCloudLoggedIn) {
            client.fetchEntitlement(prefs.cloudAuthToken).onSuccess { snap ->
                prefsRepo.updateProEntitlement(snap)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (ru) "Pangyi Pro" else "旁译 Pro 会员中心",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (prefs.isCloudLoggedIn) {
                        IconButton(onClick = { refreshEntitlement() }, enabled = !busy) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            if (isProActive) listOf(Color(0xFF0F2B66), Color(0xFF0A6B78))
                            else listOf(PangyiHeroStartLight, PangyiHeroEndLight)
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(32.dp)
                        )
                        Column {
                            Text(
                                text = if (isProActive) {
                                    if (ru) "Pangyi Pro активен" else "旁译 Pro 尊享会员已生效"
                                } else {
                                    if (ru) "Откройте Pangyi Pro" else "升级旁译俄语 Pro 会员"
                                },
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = entitlement.formattedExpiry(ru),
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 13.sp
                            )
                        }
                    }
                    val remaining = entitlement.remainingDays()
                    if (isProActive && remaining != null && remaining <= 7) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0x33FFD54F),
                            border = BorderStroke(1.dp, Color(0x88FFD54F))
                        ) {
                            Text(
                                text = if (ru) {
                                    "Напоминание: срок Pro истекает через $remaining дн. — можно продлить с суммированием"
                                } else {
                                    "续费提醒：当前 Pro 剩余 $remaining 天，现在兑换可无缝顺延有效期"
                                },
                                color = Color(0xFFFFF8E1),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = if (ru) {
                            "210 000+ оффлайн-слов навсегда бесплатны. Pro открывает 100 переводов/день, безлимитные движки и единый аккаунт iOS ⇄ Android."
                        } else {
                            "21 万离线词典与基础学习永久免费无广告。Pro 会员解锁每日 100 次在线翻译、无限自定义词典/AI 引擎、进阶考级内容与 iOS ⇄ Android 跨端账号自动互通。"
                        },
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            // 1b. Trust Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val trustLabels = if (ru) {
                    listOf("🛡️ 0 рекламы", "⏱️ +Срок", "🔄 iOS ⇄ Android")
                } else {
                    listOf("🛡️ 纯净零广告", "⏱️ 时长自动叠加", "🔄 双端互通")
                }
                trustLabels.forEach { badge ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, cardBorder)
                    ) {
                        Text(
                            text = badge,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // 2. Daily Online Translation Quota Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                val q = entitlement.quota
                val progress = if (q.translateLimit > 0) {
                    (q.translateUsed.toFloat() / q.translateLimit.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (ru) "Онлайн-переводы сегодня" else "今日在线翻译配额",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "${q.translateUsed} / ${q.translateLimit}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        text = if (isProActive) {
                            if (ru) "Приоритетный лимит Pro: до ${q.translateLimit} переводов в день"
                            else "Pro 会员专享高配额通道（每日 ${q.translateLimit} 次）"
                        } else {
                            if (ru) "Бесплатный лимит: 10/день · Pro увеличивает до 100/день"
                            else "免费版每日 10 次 · 激活 Pro 立即提升至 100 次/天"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3. Redeem Code Activation Card (Primary Android CN monetization channel)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (ru) "Активация кода Pro" else "兑换码激活（国内安卓 / 活动卡密）",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (ru) {
                            "Введите код формата PY-XXXX-XXXX-XXXX. Если Pro уже активен, срок действия автоматически суммируется."
                        } else {
                            "输入或一键粘贴官方兑换码（如 PY-XXXX-XXXX-XXXX，支持直接整段粘贴自动发货消息）。已有月卡/年卡再次兑换将自动顺延有效期；同一账号登录 iOS 同样生效。"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )

                    if (!prefs.isCloudLoggedIn) {
                        FilledTonalButton(
                            onClick = onOpenAccountLogin,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (ru) "Войти в аккаунт Pangyi для активации" else "先登录旁译账号后再激活（支持跨端同步）")
                        }
                    } else {
                        val codeComplete = ProEntitlementHelper.isCompleteRedeemCode(redeemCode)
                        OutlinedTextField(
                            value = redeemCode,
                            onValueChange = {
                                redeemCode = ProEntitlementHelper.formatRedeemCodeInput(it)
                                errorMessage = null
                            },
                            label = { Text(if (ru) "Код активации" else "输入兑换码 PY-XXXX-XXXX-XXXX") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                autoCorrectEnabled = false,
                                imeAction = ImeAction.Done
                            ),
                            supportingText = if (codeComplete) {
                                {
                                    Text(
                                        text = if (ru) "✓ Формат кода корректен" else "✓ 兑换码格式完整，可立即激活",
                                        color = Color(0xFF16A34A),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            } else null,
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (redeemCode.isNotEmpty()) {
                                        IconButton(onClick = {
                                            redeemCode = ""
                                            errorMessage = null
                                        }) {
                                            Icon(
                                                Icons.Rounded.Clear,
                                                contentDescription = if (ru) "Очистить" else "清空",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            val clip = runCatching { cm?.primaryClip }.getOrNull()
                                            val clipText = if (clip != null && clip.itemCount > 0) {
                                                runCatching { clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty() }.getOrDefault("")
                                            } else {
                                                ""
                                            }
                                            if (clipText.isEmpty()) {
                                                Toast.makeText(
                                                    context,
                                                    if (ru) "Буфер обмена пуст" else "剪贴板为空",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } else {
                                                val found = ProEntitlementHelper.findRedeemCode(clipText)
                                                if (found != null) {
                                                    redeemCode = found
                                                    haptic.pangyiConfirm(prefs.hapticsEnabled)
                                                    errorMessage = null
                                                    Toast.makeText(
                                                        context,
                                                        if (ru) "Код распознан: $found" else "已自动提取兑换码：$found",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    errorMessage = if (ru) {
                                                        "В буфере не найден код формата PY-XXXX-XXXX-XXXX."
                                                    } else {
                                                        "剪贴板中未识别到 PY-XXXX-XXXX-XXXX 兑换码，请确认已复制卡密。"
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        Text(if (ru) "Вставить" else "智能粘贴", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val raw = redeemCode.trim()
                                if (ProEntitlementHelper.normalizeRedeemCode(raw).length < 8) {
                                    errorMessage = if (ru) "Неверный формат кода." else "兑换码格式不正确（示例：PY-XXXX-XXXX-XXXX）。"
                                    return@Button
                                }
                                scope.launch {
                                    busy = true
                                    errorMessage = null
                                    statusMessage = null
                                    client.redeemProCode(prefs.cloudAuthToken, raw).onSuccess { resp ->
                                        prefsRepo.updateProEntitlement(resp.entitlement)
                                        haptic.pangyiConfirm(prefs.hapticsEnabled)
                                        redeemCode = ""
                                        statusMessage = if (resp.isLifetime) {
                                            if (ru) "Пожизненный Pangyi Pro активирован!" else "恭喜！终身 Pro 会员已永久激活！"
                                        } else {
                                            if (ru) "Активировано +${resp.durationDays} дн. Pro!" else "激活成功！已为你叠加 ${resp.durationDays} 天 Pro 会员。"
                                        }
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: if (ru) "Не удалось активировать код." else "兑换失败，请核对兑换码。"
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy && redeemCode.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text(if (ru) "Активировать сейчас" else "立即验证并激活 Pro")
                            }
                        }
                    }

                    statusMessage?.let { msg ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(18.dp))
                            Text(msg, color = Color(0xFF16A34A), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    errorMessage?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // 4. Pricing Tiers Overview
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (ru) "Тарифы Pangyi Pro (iOS + Android)" else "官方 Pro 方案参考价（全端账号通用）",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    ProEntitlementHelper.androidRedeemPlans.forEach { plan ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (plan.isRecommended) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                            border = BorderStroke(
                                width = if (plan.isRecommended) 1.5.dp else 1.dp,
                                color = if (plan.isRecommended) MaterialTheme.colorScheme.primary else cardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (ru) plan.titleRu else plan.titleZh,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        val badge = if (ru) plan.badgeRu else plan.badgeZh
                                        if (badge != null) {
                                            Text(
                                                text = badge,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (ru) plan.subtitleRu else plan.subtitleZh,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (ru) plan.priceRu else plan.priceZh,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { openExternalUrl(ProLegalLinks.WEBSITE) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (ru) "Открыть официальный сайт и инструкцию" else "访问旁译官网查看获取与使用指南")
                    }
                }
            }

            // 5. Pro Benefits Matrix
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (ru) "Что входит в Pro" else "Pro 会员 6 大核心权益",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    ProEntitlementHelper.proFeatures.forEach { feat ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(feat.emoji, fontSize = 18.sp)
                            Column {
                                Text(
                                    text = if (ru) feat.titleRu else feat.titleZh,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = if (ru) feat.detailRu else feat.detailZh,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 6. Legal & Support Links
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val compactPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                OutlinedButton(
                    onClick = { openExternalUrl(ProLegalLinks.PRIVACY_POLICY) },
                    contentPadding = compactPadding,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (ru) "Приватность" else "隐私政策", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { openExternalUrl(ProLegalLinks.TERMS_OF_SERVICE) },
                    contentPadding = compactPadding,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (ru) "Условия" else "服务条款", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { openExternalUrl(ProLegalLinks.SUPPORT) },
                    contentPadding = compactPadding,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (ru) "Поддержка" else "官方支持", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
