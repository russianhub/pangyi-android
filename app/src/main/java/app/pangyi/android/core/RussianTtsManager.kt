package app.pangyi.android.core

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class RussianTtsAvailability {
    CHECKING,
    READY,
    MISSING_DATA,
    NOT_SUPPORTED
}

/**
 * Native Russian Text-to-Speech engine supporting normal rate, 0.7x slow study playback,
 * and system Russian offline voice-pack availability detection.
 */
class RussianTtsManager(context: Context) : TextToSpeech.OnInitListener {
    companion object {
        const val MAX_TTS_CHARS = 3_900

        /**
         * Strips combining Russian acute accent marks, normalizes whitespace,
         * and caps length safely below Android's 4,000-character TextToSpeech limit.
         */
        fun prepareSpokenText(raw: String, maxChars: Int = MAX_TTS_CHARS): String {
            val cleaned = RussianTextProcessor.stripStress(raw)
                .replace(Regex("\\s+"), " ")
                .trim()
            if (cleaned.isEmpty()) return ""
            val limit = maxChars.coerceAtLeast(1)
            return if (cleaned.length <= limit) cleaned else cleaned.take(limit).trimEnd()
        }
    }

    private var tts: TextToSpeech? = runCatching {
        TextToSpeech(context.applicationContext, this)
    }.getOrNull()
    private var isReady: Boolean = false
    private val ruLocale = Locale("ru", "RU")

    private val _availability = MutableStateFlow(
        if (tts != null) RussianTtsAvailability.CHECKING else RussianTtsAvailability.NOT_SUPPORTED
    )
    val availability: StateFlow<RussianTtsAvailability> = _availability.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            refreshAvailability()
        } else {
            isReady = false
            _availability.value = RussianTtsAvailability.NOT_SUPPORTED
        }
    }

    fun refreshAvailability(): RussianTtsAvailability {
        val engine = tts ?: run {
            isReady = false
            _availability.value = RussianTtsAvailability.NOT_SUPPORTED
            return RussianTtsAvailability.NOT_SUPPORTED
        }
        val result = runCatching { engine.setLanguage(ruLocale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        val nextState = when (result) {
            TextToSpeech.LANG_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_AVAILABLE,
            TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> {
                isReady = true
                RussianTtsAvailability.READY
            }
            TextToSpeech.LANG_MISSING_DATA -> {
                isReady = false
                RussianTtsAvailability.MISSING_DATA
            }
            else -> {
                isReady = false
                RussianTtsAvailability.NOT_SUPPORTED
            }
        }
        _availability.value = nextState
        return nextState
    }

    fun buildInstallVoiceIntent(): Intent =
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun buildSystemTtsSettingsIntent(): Intent =
        Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun speak(text: String, speechRate: Float = 0.90f, slow: Boolean = false) {
        val clean = prepareSpokenText(text)
        if (clean.isEmpty()) return
        val engine = tts ?: return
        if (!isReady) {
            refreshAvailability()
        }
        val effectiveRate = if (slow) 0.68f else speechRate.coerceIn(0.60f, 1.20f)
        runCatching {
            engine.setSpeechRate(effectiveRate)
            engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "pangyi_${System.currentTimeMillis()}")
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        isReady = false
        _availability.value = RussianTtsAvailability.NOT_SUPPORTED
    }
}
