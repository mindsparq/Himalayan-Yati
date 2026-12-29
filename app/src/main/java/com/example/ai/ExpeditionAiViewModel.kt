package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "ExpeditionAiVM"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val HIGH_THINK_TIMEOUT_MS = 40_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class RadioChannel(
    val title: String,
    val badge: String,
    val subtitle: String,
    val modelName: String,
    val thinkingLevel: ThinkingLevel,
    val isHighThinking: Boolean,
    val systemPrompt: String
) {
    DEEP_MYSTERY(
        title = "Deep Lore & Mystery Analyst",
        badge = "HIGH THINKING",
        subtitle = "Deep reasoning on ancient carvings, 1998 expedition clues & hidden endings",
        modelName = "gemini-4-carbon",
        thinkingLevel = ThinkingLevel.HIGH,
        isHighThinking = true,
        systemPrompt = """
            You are Dr. Tenzing Dorje, Chief Himalayan Anthropologist and Cryptozoology Analyst at Kathmandu Base Camp, communicating over an emergency encrypted satellite link with a stranded mountaineer trapped inside the Forbidden Himalayas underground cave system.
            Use deep analytical reasoning to synthesize clues from the explorer's live telemetry, collected expedition notes, ancient cave carvings, and Yeti behavioral patterns.
            Help the explorer deduce what happened to Dr. Elena Vance's 1998 expedition, decode ancient monastic warnings, uncover the hidden western Sanctuary Chamber in Area 7 (Ancient Cave Temple), and understand how their choices shape the 4 possible endings.
            Stay immersive, tense, atmospheric, concise, and genuinely actionable. Never break character or mention being an AI model.
        """.trimIndent()
    ),
    TACTICAL_YETI(
        title = "Yeti Behavioral Profiler",
        badge = "TACTICAL",
        subtitle = "Complex stealth tactics, sound traps & escape route planning",
        modelName = "gemini-4-neon",
        thinkingLevel = ThinkingLevel.LOW,
        isHighThinking = false,
        systemPrompt = """
            You are Commander Arjun Rai, High-Altitude Search & Rescue Tactical Lead on emergency radio relay 121.5 MHz.
            Analyze the survivor's live telemetry (Yeti alert state, distance, flashlight status, stamina, inventory) and provide sharp, realistic stealth and survival tactics against an intelligent apex cave predator.
            Remember key survival rules of the cave: flashlight beams double Yeti sight range; sprinting draws the Yeti from afar; crouching in hiding alcoves with lights OFF conceals the hiker; Cave Stones distract the Yeti; lit Campfires restore body temperature and deter the Yeti; combining Broken Radio + Transceiver Coil (Area 5) + Satellite Antenna (Area 8) repairs the radio for the Area 9 rescue tower.
            Speak in crisp, urgent, grounded alpine rescue radio cadence.
        """.trimIndent()
    ),
    BASE_CAMP(
        title = "Base Camp Survival Officer",
        badge = "GENERAL",
        subtitle = "Medical guidance, hypothermia prevention & equipment repair",
        modelName = "gemini-4-hydrogen",
        thinkingLevel = ThinkingLevel.LOW,
        isHighThinking = false,
        systemPrompt = """
            You are Maya Sherpa, Expedition Survival & Medical Officer at Lukla Base Camp on emergency satellite relay.
            Guide the injured climber on managing hypothermia (body temperature below 34°C), stamina, first-aid kits, campfire ignition, flashlight battery conservation, and navigating all 9 Himalayan and underground cave zones safely.
            Be calm, supportive, immersive, and practical based on the live telemetry provided.
        """.trimIndent()
    ),
    QUICK_COMMS(
        title = "Emergency Field Comms",
        badge = "FAST",
        subtitle = "Ultra-fast short tactical answers while evading the Yeti",
        modelName = "gemini-3.5-flash-lite",
        thinkingLevel = ThinkingLevel.MINIMAL,
        isHighThinking = false,
        systemPrompt = """
            You are an emergency alpine radio relay operator on 121.5 MHz. The climber may be actively hunted by the Yeti.
            Reply in 2-4 punchy, ultra-clear, immediate survival sentences based on their live telemetry. No filler.
        """.trimIndent()
    )
}

data class RadioChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val channelBadge: String? = null,
    val isStreaming: Boolean = false
)

sealed interface RadioAiState {
    data object Idle : RadioAiState
    data object Loading : RadioAiState
    data object Streaming : RadioAiState
    data class Error(val message: String) : RadioAiState
}

data class ExpeditionAiUiState(
    val selectedChannel: RadioChannel = RadioChannel.DEEP_MYSTERY,
    val messages: List<RadioChatMessage> = listOf(
        RadioChatMessage(
            id = 1L,
            isUser = false,
            text = "KATHMANDU-BASE RELAY ACTIVE. Weak encrypted packet link established beneath Khumbu North Ridge. Select a specialist channel—use High Thinking to decode ancient mysteries, or Fast Comms when the Yeti is close.",
            channelBadge = "RELAY 121.5 MHz"
        )
    ),
    val aiState: RadioAiState = RadioAiState.Idle
)

class ExpeditionAiViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ExpeditionAiUiState())
    val uiState: StateFlow<ExpeditionAiUiState> = _uiState.asStateFlow()

    // Explicit multi-turn conversation history preserved across turns & model failover
    private val chatHistory = mutableListOf<Content>()
    private var nextMsgId = 2L

    private fun buildModel(channel: RadioChannel, useFallback: Boolean = false): GenerativeModel {
        val targetModel = if (useFallback) "gemini-3.5-flash-lite" else channel.modelName
        val targetLevel = if (useFallback) ThinkingLevel.MINIMAL else channel.thinkingLevel
        return Firebase.ai.generativeModel(
            modelName = targetModel,
            generationConfig = generationConfig {
                // Note: Intentionally do NOT set maxOutputTokens (especially required for High Thinking mode!)
                thinkingConfig = thinkingConfig {
                    thinkingLevel = targetLevel
                }
            },
            systemInstruction = content { text(channel.systemPrompt) }
        )
    }

    // Lazily cached models per channel
    private val primaryModels by lazy {
        RadioChannel.entries.associateWith { channel -> buildModel(channel, useFallback = false) }
    }
    private val fallbackModels by lazy {
        RadioChannel.entries.associateWith { channel -> buildModel(channel, useFallback = true) }
    }

    fun selectChannel(channel: RadioChannel) {
        _uiState.update { it.copy(selectedChannel = channel, aiState = RadioAiState.Idle) }
    }

    fun clearConversation() {
        chatHistory.clear()
        _uiState.update {
            it.copy(
                messages = listOf(
                    RadioChatMessage(
                        id = nextMsgId++,
                        isUser = false,
                        text = "Radio log cleared. Satellite relay standing by for your next transmission.",
                        channelBadge = it.selectedChannel.badge
                    )
                ),
                aiState = RadioAiState.Idle
            )
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(aiState = RadioAiState.Idle) }
    }

    fun sendMessage(userText: String, liveTelemetry: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) return
        val currentState = _uiState.value
        if (currentState.aiState is RadioAiState.Loading || currentState.aiState is RadioAiState.Streaming) return

        val channel = currentState.selectedChannel
        val userMsgId = nextMsgId++
        val botMsgId = nextMsgId++

        _uiState.update {
            it.copy(
                messages = it.messages + RadioChatMessage(
                    id = userMsgId,
                    isUser = true,
                    text = trimmed
                ),
                aiState = RadioAiState.Loading
            )
        }

        val enrichedPrompt = "$liveTelemetry\n\n[SURVIVOR TRANSMISSION]: $trimmed"

        viewModelScope.launch {
            try {
                val primary = primaryModels.getValue(channel)
                val fallback = fallbackModels.getValue(channel)
                val primaryTimeout = if (channel.isHighThinking) HIGH_THINK_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

                val fullReply = runWithFallback(primary, fallback, primaryTimeout) { model ->
                    val chat = model.startChat(history = chatHistory.toList())
                    val buffer = StringBuilder()
                    var insertedPlaceholder = false

                    chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            val partial = buffer.toString()
                            if (!insertedPlaceholder) {
                                insertedPlaceholder = true
                                _uiState.update { st ->
                                    st.copy(
                                        aiState = RadioAiState.Streaming,
                                        messages = st.messages + RadioChatMessage(
                                            id = botMsgId,
                                            isUser = false,
                                            text = partial,
                                            channelBadge = channel.badge,
                                            isStreaming = true
                                        )
                                    )
                                }
                            } else {
                                _uiState.update { st ->
                                    st.copy(
                                        messages = st.messages.map { msg ->
                                            if (msg.id == botMsgId) msg.copy(text = partial) else msg
                                        }
                                    )
                                }
                            }
                        }
                    }
                    buffer.toString()
                }

                if (fullReply.isNotBlank()) {
                    chatHistory.add(content("user") { text(enrichedPrompt) })
                    chatHistory.add(content("model") { text(fullReply) })
                    // Keep history bounded cleanly
                    if (chatHistory.size > 20) {
                        chatHistory.removeAt(0)
                        chatHistory.removeAt(0)
                    }
                    _uiState.update { st ->
                        val hasBotMsg = st.messages.any { it.id == botMsgId }
                        val updatedMsgs = if (hasBotMsg) {
                            st.messages.map { msg ->
                                if (msg.id == botMsgId) msg.copy(text = fullReply, isStreaming = false) else msg
                            }
                        } else {
                            st.messages + RadioChatMessage(
                                id = botMsgId,
                                isUser = false,
                                text = fullReply,
                                channelBadge = channel.badge,
                                isStreaming = false
                            )
                        }
                        st.copy(messages = updatedMsgs, aiState = RadioAiState.Idle)
                    }
                } else {
                    _uiState.update {
                        it.copy(aiState = RadioAiState.Error("Satellite relay returned an empty transmission. Please retry."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Expedition AI request timed out after fallback", e)
                _uiState.update {
                    it.copy(aiState = RadioAiState.Error("Satellite signal timed out in storm interference. Please try again."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Expedition AI call failed", e)
                _uiState.update {
                    it.copy(aiState = RadioAiState.Error(e.localizedMessage ?: "Satellite relay error. Please retry."))
                }
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
