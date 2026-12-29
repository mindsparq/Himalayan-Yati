package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.game.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Collections

sealed interface VoicePlaybackState {
    data object Idle : VoicePlaybackState
    data class Generating(val text: String, val messageId: Long? = null) : VoicePlaybackState
    data class Playing(val text: String, val messageId: Long? = null) : VoicePlaybackState
    data class Error(val message: String) : VoicePlaybackState
}

private data class CachedAudioClip(
    val pcmBytes: ByteArray,
    val sampleRateHz: Int
)

/**
 * Studio-quality neural voice engine powered by Firebase AI Logic (`gemini-3.1-flash-tts-preview`).
 * Completely replaces robotic Android TextToSpeech with natural bilingual (Nepali & English) audio.
 */
@OptIn(PublicPreviewAPI::class)
class VoiceGuideEngine {

    companion object {
        private const val TAG = "VoiceGuideEngine"
        private const val TTS_MODEL = "gemini-3.1-flash-tts-preview"
        private const val TTS_VOICE_NAME = "Kore"
        private const val TTS_TIMEOUT_MS = 24_000L
        private const val DEFAULT_SAMPLE_RATE = 24_000
        private const val MAX_CACHE_CLIPS = 24
        private val RATE_REGEX = Regex("rate=(\\d+)", RegexOption.IGNORE_CASE)
    }

    @Volatile var enabled: Boolean = true
    @Volatile var volume: Float = 0.92f
    @Volatile private var currentLanguage: AppLanguage = AppLanguage.ENGLISH

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    @Volatile private var activeTrack: AudioTrack? = null

    private val _playbackState = MutableStateFlow<VoicePlaybackState>(VoicePlaybackState.Idle)
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    // LRU clip cache so repeated briefings and radio lines replay instantaneously
    private val clipCache: MutableMap<String, CachedAudioClip> = Collections.synchronizedMap(
        object : LinkedHashMap<String, CachedAudioClip>(MAX_CACHE_CLIPS, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedAudioClip>?): Boolean {
                return size > MAX_CACHE_CLIPS
            }
        }
    )

    // Lazily initialized per Firebase AI Logic guidelines (never eager at construction time)
    private val ttsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = TTS_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(TTS_VOICE_NAME))
            }
        )
    }

    fun setLanguage(language: AppLanguage) {
        currentLanguage = language
    }

    /**
     * Generates and plays natural studio-quality speech via Gemini Neural TTS.
     * Never falls back to robotic Android TextToSpeech.
     */
    fun speak(
        text: String,
        language: AppLanguage = currentLanguage,
        force: Boolean = false,
        messageId: Long? = null,
        bypassEnabledCheck: Boolean = false
    ) {
        val cleaned = sanitizeForSpeech(text)
        if (cleaned.isEmpty()) return
        if (!bypassEnabledCheck && !enabled) return

        // If the exact same message is already playing or generating and force is true, toggle stop
        val cur = _playbackState.value
        if (!force && (cur is VoicePlaybackState.Generating || cur is VoicePlaybackState.Playing)) {
            return
        }

        stopSpeaking()

        val cacheKey = "${language.name}|$cleaned"
        activeJob = engineScope.launch {
            try {
                val clip = clipCache[cacheKey] ?: run {
                    _playbackState.value = VoicePlaybackState.Generating(cleaned, messageId)
                    val prompt = buildTtsPrompt(cleaned, language)
                    val response = withTimeout(TTS_TIMEOUT_MS) {
                        ttsModel.generateContent(prompt)
                    }
                    val audioPart = response.inlineDataParts.firstOrNull { part ->
                        part.mimeType.startsWith("audio/", ignoreCase = true) || part.inlineData.isNotEmpty()
                    } ?: response.candidates
                        .flatMap { it.content.parts }
                        .filterIsInstance<com.google.firebase.ai.type.InlineDataPart>()
                        .firstOrNull { it.inlineData.isNotEmpty() }

                    if (audioPart == null || audioPart.inlineData.isEmpty()) {
                        throw IllegalStateException(
                            if (language == AppLanguage.NEPALI) {
                                "भ्वाइस अडियो प्राप्त हुन सकेन। फेरि प्रयास गर्नुहोस्।"
                            } else {
                                "Neural voice returned empty audio. Please try again."
                            }
                        )
                    }

                    val parsed = extractPcmClip(audioPart.inlineData, audioPart.mimeType)
                    clipCache[cacheKey] = parsed
                    parsed
                }

                if (!isActive) return@launch
                _playbackState.value = VoicePlaybackState.Playing(cleaned, messageId)
                playPcmBlocking(clip.pcmBytes, clip.sampleRateHz)
                if (isActive) {
                    _playbackState.value = VoicePlaybackState.Idle
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini Neural TTS timed out", e)
                _playbackState.value = VoicePlaybackState.Error(
                    if (language == AppLanguage.NEPALI) {
                        "रेडियो भ्वाइस समय सीमा नाघ्यो। फेरि प्रयास गर्नुहोस्।"
                    } else {
                        "Voice radio timed out. Please try again."
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Neural TTS failed", e)
                _playbackState.value = VoicePlaybackState.Error(
                    e.localizedMessage ?: if (language == AppLanguage.NEPALI) {
                        "भ्वाइस प्रसारणमा समस्या आयो।"
                    } else {
                        "Voice transmission unavailable."
                    }
                )
            }
        }
    }

    fun dismissError() {
        if (_playbackState.value is VoicePlaybackState.Error) {
            _playbackState.value = VoicePlaybackState.Idle
        }
    }

    fun stopSpeaking() {
        activeJob?.cancel()
        activeJob = null
        val track = activeTrack
        activeTrack = null
        if (track != null) {
            try {
                track.pause()
                track.flush()
                track.stop()
            } catch (_: Exception) {
            } finally {
                try {
                    track.release()
                } catch (_: Exception) {}
            }
        }
        if (_playbackState.value !is VoicePlaybackState.Idle) {
            _playbackState.value = VoicePlaybackState.Idle
        }
    }

    fun shutdown() {
        stopSpeaking()
        clipCache.clear()
        engineScope.cancel()
    }

    private fun buildTtsPrompt(text: String, language: AppLanguage): String {
        return if (language == AppLanguage.NEPALI) {
            "Read the following Himalayan expedition radio message aloud in warm, clear, natural, studio-quality Nepali with steady reassuring pacing and authentic Nepali pronunciation. Read ONLY the message text verbatim without adding anything extra:\n\n$text"
        } else {
            "Read the following Himalayan expedition radio message aloud in a calm, warm, crystal-clear, studio-quality voice with natural alpine radio pacing. Read ONLY the message text verbatim without adding anything extra:\n\n$text"
        }
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(Regex("[*#_`~>|]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(520)
    }

    private fun extractPcmClip(rawBytes: ByteArray, mimeType: String): CachedAudioClip {
        // Detect standard WAV RIFF header and extract sample rate + data chunk cleanly
        if (rawBytes.size > 44 &&
            rawBytes[0] == 'R'.code.toByte() &&
            rawBytes[1] == 'I'.code.toByte() &&
            rawBytes[2] == 'F'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte()
        ) {
            val wavRate = readLittleEndianInt(rawBytes, 24).takeIf { it in 8000..48000 } ?: DEFAULT_SAMPLE_RATE
            // Locate 'data' chunk dynamically in case extra metadata chunks exist
            var offset = 12
            while (offset + 8 <= rawBytes.size) {
                val chunkId = String(rawBytes, offset, 4, Charsets.US_ASCII)
                val chunkSize = readLittleEndianInt(rawBytes, offset + 4).coerceAtLeast(0)
                if (chunkId == "data") {
                    val dataStart = offset + 8
                    val dataEnd = (dataStart + chunkSize).coerceAtMost(rawBytes.size)
                    val pcm = rawBytes.copyOfRange(dataStart, dataEnd)
                    return CachedAudioClip(applySoftEnvelope(pcm), wavRate)
                }
                offset += 8 + chunkSize + (chunkSize % 2)
            }
            return CachedAudioClip(applySoftEnvelope(rawBytes.copyOfRange(44, rawBytes.size)), wavRate)
        }

        // Raw L16 PCM (default from Gemini TTS: audio/L16;codec=pcm;rate=24000)
        val parsedRate = RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { it in 8000..48000 } ?: DEFAULT_SAMPLE_RATE
        // Ensure even byte count for 16-bit PCM samples
        val evenLen = rawBytes.size and 1.inv()
        val pcm = if (evenLen == rawBytes.size) rawBytes.copyOf() else rawBytes.copyOf(evenLen)
        return CachedAudioClip(applySoftEnvelope(pcm), parsedRate)
    }

    private fun readLittleEndianInt(bytes: ByteArray, offset: Int): Int {
        if (offset + 3 >= bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    /**
     * Applies a subtle 12ms fade-in and fade-out ramp to prevent any speaker pop or click.
     */
    private fun applySoftEnvelope(pcm: ByteArray): ByteArray {
        val sampleCount = pcm.size / 2
        if (sampleCount < 64) return pcm
        val rampSamples = minOf(288, sampleCount / 6) // ~12ms at 24kHz
        for (i in 0 until rampSamples) {
            val gain = i.toFloat() / rampSamples.toFloat()
            scaleSample(pcm, i, gain)
            scaleSample(pcm, sampleCount - 1 - i, gain)
        }
        return pcm
    }

    private fun scaleSample(pcm: ByteArray, sampleIndex: Int, gain: Float) {
        val bIdx = sampleIndex * 2
        val lo = pcm[bIdx].toInt() and 0xFF
        val hi = pcm[bIdx + 1].toInt()
        val sample = (hi shl 8) or lo
        val scaled = (sample * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        pcm[bIdx] = (scaled and 0xFF).toByte()
        pcm[bIdx + 1] = ((scaled shr 8) and 0xFF).toByte()
    }

    private suspend fun playPcmBlocking(pcmBytes: ByteArray, sampleRateHz: Int) = withContext(Dispatchers.IO) {
        if (pcmBytes.size < 4) return@withContext
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRateHz)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf * 2, 8192))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeTrack = track
        try {
            track.setVolume(volume.coerceIn(0.05f, 1.0f))
            track.play()

            var offset = 0
            val chunkSize = 4096
            while (isActive && offset < pcmBytes.size) {
                val toWrite = minOf(chunkSize, pcmBytes.size - offset)
                val written = track.write(pcmBytes, offset, toWrite)
                if (written <= 0) break
                offset += written
            }
            // Brief tail drain so the last syllable completes cleanly
            if (isActive) {
                try {
                    track.stop()
                } catch (_: Exception) {}
            }
        } finally {
            if (activeTrack === track) {
                activeTrack = null
            }
            try {
                track.release()
            } catch (_: Exception) {}
        }
    }
}
