package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight on-device Android TextToSpeech manager providing clear voice cues
 * for optimization start/stop, speed tests, One Tap Boost, gaming diagnostics,
 * and Settings User Manual narration.
 */
class VoiceAssistantManager(context: Context) {

    private val appContext = context.applicationContext
    private val ready = AtomicBoolean(false)
    private val released = AtomicBoolean(false)
    private var pendingUtterance: Pair<String, Locale>? = null

    @Volatile
    private var tts: TextToSpeech? = null

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS && !released.get()) {
                    ready.set(true)
                    pendingUtterance?.let { (text, locale) ->
                        pendingUtterance = null
                        speakInternal(text, locale)
                    }
                }
            }
        } catch (_: Exception) {
            ready.set(false)
        }
    }

    fun speak(text: String, locale: Locale = Locale.US, enabled: Boolean = true) {
        if (!enabled || released.get() || text.isBlank()) return
        if (!ready.get()) {
            pendingUtterance = text to locale
            return
        }
        speakInternal(text, locale)
    }

    fun stop() {
        pendingUtterance = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        if (released.compareAndSet(false, true)) {
            ready.set(false)
            pendingUtterance = null
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Exception) {
            } finally {
                tts = null
            }
        }
    }

    private fun speakInternal(text: String, locale: Locale) {
        val engine = tts ?: return
        try {
            val langResult = engine.setLanguage(locale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
            engine.setSpeechRate(1.0f)
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nf_${System.currentTimeMillis()}")
        } catch (_: Exception) {
        }
    }
}
