package app.pangyi.android.core

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Native Russian Text-to-Speech engine supporting normal rate and 0.7x slow study playback.
 */
class RussianTtsManager(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady: Boolean = false
    private val ruLocale = Locale("ru", "RU")

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(ruLocale)
            isReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    fun speak(text: String, speechRate: Float = 0.90f, slow: Boolean = false) {
        val clean = RussianTextProcessor.stripStress(text).trim()
        if (clean.isEmpty()) return
        val engine = tts ?: return
        if (!isReady) {
            engine.setLanguage(ruLocale)
        }
        val effectiveRate = if (slow) 0.68f else speechRate.coerceIn(0.60f, 1.20f)
        engine.setSpeechRate(effectiveRate)
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "pangyi_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
