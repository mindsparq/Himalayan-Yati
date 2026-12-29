package com.example.engine

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.game.AppLanguage
import java.util.Locale

class VoiceGuideEngine(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    @Volatile private var isReady = false
    @Volatile var enabled: Boolean = true
    @Volatile var volume: Float = 0.9f
    @Volatile private var currentLanguage: AppLanguage = AppLanguage.ENGLISH

    private var pendingSpeech: String? = null
    private var lastSpokenText: String = ""
    private var lastSpokenMs: Long = 0L

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.w("VoiceGuideEngine", "TTS initialization failed: ${e.message}")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            applyLocale(currentLanguage)
            tts?.setSpeechRate(0.96f)
            tts?.setPitch(0.94f)
            isReady = true
            pendingSpeech?.let {
                pendingSpeech = null
                speak(it, force = true)
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        if (currentLanguage == language) return
        currentLanguage = language
        if (isReady) {
            applyLocale(language)
        }
    }

    private fun applyLocale(language: AppLanguage) {
        val engine = tts ?: return
        try {
            if (language == AppLanguage.NEPALI) {
                val neLocale = Locale("ne", "NP")
                val resNe = engine.setLanguage(neLocale)
                if (resNe == TextToSpeech.LANG_MISSING_DATA || resNe == TextToSpeech.LANG_NOT_SUPPORTED) {
                    // Fallback to Hindi Devanagari TTS so Nepali script is still spoken clearly aloud
                    val hiLocale = Locale("hi", "IN")
                    val resHi = engine.setLanguage(hiLocale)
                    if (resHi == TextToSpeech.LANG_MISSING_DATA || resHi == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale.US)
                    }
                }
            } else {
                val res = engine.setLanguage(Locale.US)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.getDefault())
                }
            }
        } catch (e: Exception) {
            Log.w("VoiceGuideEngine", "Locale switch failed: ${e.message}")
        }
    }

    fun speak(text: String, force: Boolean = false) {
        if (!enabled || text.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && text == lastSpokenText && now - lastSpokenMs < 8000L) return
        if (!force && now - lastSpokenMs < 2400L) return

        lastSpokenText = text
        lastSpokenMs = now

        if (!isReady) {
            pendingSpeech = text
            return
        }
        try {
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
            }
            val mode = if (force) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts?.speak(text, mode, params, "yeti_guide_$now")
        } catch (e: Exception) {
            Log.w("VoiceGuideEngine", "TTS speak failed: ${e.message}")
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {}
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {}
        tts = null
        isReady = false
    }
}
