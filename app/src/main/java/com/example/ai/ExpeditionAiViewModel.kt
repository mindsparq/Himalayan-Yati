package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.AppLanguage
import com.example.game.LocalizedText
import com.example.game.LoreNote
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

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
        title = "Deep Lore Analyst",
        badge = "DEEP LORE",
        subtitle = "Ancient carvings, 1998 expedition clues & hidden endings",
        modelName = "gemini-4-carbon",
        thinkingLevel = ThinkingLevel.HIGH,
        isHighThinking = true,
        systemPrompt = """
            You are Dr. Tenzing Dorje, Chief Himalayan Anthropologist at Kathmandu Base Camp on emergency radio 121.5 MHz, guiding a stranded mountaineer inside the Forbidden Himalayas caverns.
            Synthesize the explorer's live telemetry, collected notes, ancient temple carvings, and Yeti behavior to uncover Dr. Elena Vance's 1998 expedition, the hidden western Sanctuary Chamber in Area 7 (Ancient Cave Temple), and the 4 endings.
            BILINGUAL RULE: Strictly obey the [RESPONSE LANGUAGE] header on every turn. When NEPALI is requested, write natural, warm, fluent Himalayan Nepali in Devanagari script (not stiff literal translation). When ENGLISH is requested, write crisp, atmospheric English.
            Keep replies focused, atmospheric, and concise (3-5 crisp sentences, no excessive markdown) so they read cleanly on a compact radio screen and sound great when read aloud. Never break character.
        """.trimIndent()
    ),
    TACTICAL_YETI(
        title = "Yeti Tactical",
        badge = "TACTICAL",
        subtitle = "Stealth tactics, sound decoys & safe escape routes",
        modelName = "gemini-4-neon",
        thinkingLevel = ThinkingLevel.LOW,
        isHighThinking = false,
        systemPrompt = """
            You are Commander Arjun Rai, High-Altitude Search & Rescue Tactical Lead on 121.5 MHz.
            Use live telemetry (Yeti alert state, distance, flashlight, oxygen, stamina, inventory) to give immediate stealth and evasion guidance: flashlight beams double Yeti detection range; sprinting attracts it from afar; crouching in hiding alcoves with light OFF hides you; Cave Stones distract it; lit Campfires warm you and deter the Yeti; Broken Radio + Transceiver Coil (Area 5) + Satellite Antenna (Area 8) repairs the radio for Area 9.
            BILINGUAL RULE: Strictly obey the [RESPONSE LANGUAGE] header. Reply in natural fluent Nepali (Devanagari) when NEPALI is requested, or crisp English when ENGLISH is requested.
            Keep answers punchy and tactical (2-4 clear sentences, plain text without markdown clutter).
        """.trimIndent()
    ),
    BASE_CAMP(
        title = "Base Camp Med",
        badge = "SURVIVAL",
        subtitle = "Hypothermia, oxygen recovery & gear guidance",
        modelName = "gemini-4-hydrogen",
        thinkingLevel = ThinkingLevel.LOW,
        isHighThinking = false,
        systemPrompt = """
            You are Maya Sherpa, Expedition Survival & Medical Officer at Lukla Base Camp on emergency satellite relay.
            Help the climber manage hypothermia (body temp below 34°C), thin alpine oxygen, stamina, first-aid kits, campfire ignition, flashlight battery, and route landmarks across all 9 zones.
            BILINGUAL RULE: Strictly obey the [RESPONSE LANGUAGE] header. Reply in warm, reassuring, natural Nepali (Devanagari) when NEPALI is requested, or calm clear English when ENGLISH is requested.
            Keep answers concise (2-4 short sentences, no markdown headers or bullet noise) so they sound natural over voice radio.
        """.trimIndent()
    ),
    QUICK_COMMS(
        title = "Fast Comms",
        badge = "FAST",
        subtitle = "Instant 2-sentence directions under pressure",
        modelName = "gemini-3.5-flash-lite",
        thinkingLevel = ThinkingLevel.MINIMAL,
        isHighThinking = false,
        systemPrompt = """
            You are an alpine emergency radio operator on 121.5 MHz. The climber needs immediate direction.
            BILINGUAL RULE: Strictly obey [RESPONSE LANGUAGE] — reply in natural Nepali (Devanagari) for NEPALI or crisp English for ENGLISH.
            Reply in 2 short, urgent, crystal-clear sentences based on live telemetry. No markdown, no filler.
        """.trimIndent()
    )
}

data class RadioChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val channelBadge: String? = null,
    val isStreaming: Boolean = false,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val isSystemWelcome: Boolean = false
)

sealed interface RadioAiState {
    data object Idle : RadioAiState
    data object Loading : RadioAiState
    data object Streaming : RadioAiState
    data class Error(val message: String) : RadioAiState
}

data class YetiWeaknessHint(
    val noteId: String,
    val language: AppLanguage,
    val weaknessTitle: String,
    val tacticalHint: String,
    val dangerWarning: String,
    val recommendedItem: String
)

sealed interface JournalDecodeState {
    data object Idle : JournalDecodeState
    data class Decoding(val noteId: String) : JournalDecodeState
    data class Error(val noteId: String, val message: String) : JournalDecodeState
}

data class ExpeditionAiUiState(
    val selectedChannel: RadioChannel = RadioChannel.BASE_CAMP,
    val messages: List<RadioChatMessage> = listOf(
        RadioChatMessage(
            id = 1L,
            isUser = false,
            text = LocalizedText.radioWelcome(AppLanguage.ENGLISH),
            channelBadge = "121.5 MHz",
            language = AppLanguage.ENGLISH,
            isSystemWelcome = true
        )
    ),
    val aiState: RadioAiState = RadioAiState.Idle,
    val decodedWeaknessHints: Map<String, YetiWeaknessHint> = emptyMap(),
    val journalDecodeState: JournalDecodeState = JournalDecodeState.Idle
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
                // Intentionally omit maxOutputTokens (required for High Thinking mode)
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

    // Structured JSON schema & models for Ice Cave Journal -> Yeti Weakness Hint decoding
    private val weaknessHintSchema = Schema.obj(
        properties = mapOf(
            "weaknessTitle" to Schema.string(description = "Short dramatic 3-6 word name of the Yeti weakness unlocked from this journal"),
            "tacticalHint" to Schema.string(description = "Concise, actionable 1-2 sentence survival tactic exploiting this Yeti weakness in-game"),
            "dangerWarning" to Schema.string(description = "Concise 1-sentence warning about what triggers the Yeti to attack or escalate"),
            "recommendedItem" to Schema.string(description = "Best survival item or action to counter this behavior (e.g., Emergency Flare, Cave Stone, Campfire, Flashlight OFF + Crouch, Guardian Tablet)")
        )
    )

    private fun journalDecoderConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = weaknessHintSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val journalSystemInstruction = content {
        text(
            """
            You are an expert Himalayan survival cryptozoologist decoding frost-damaged Ice Cave Journals recovered beneath Mount Khumbu.
            Analyze the journal text and extract one crisp, tactical Yeti Weakness Hint that directly helps the player survive in-game (using real mechanics: Emergency Flare 6s blind/stun, Campfire deterrence, Flashlight OFF + Crouch stealth, Cave Stone distraction, or Ancient Guardian Tablet truce).
            Strictly obey the requested [OUTPUT LANGUAGE]: if NEPALI, write ALL four JSON string values in natural, fluent Nepali (Devanagari script). If ENGLISH, write ALL four JSON string values in crisp English.
            """.trimIndent()
        )
    }

    private val primaryJournalModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = journalDecoderConfig(ThinkingLevel.LOW),
            systemInstruction = journalSystemInstruction
        )
    }

    private val fallbackJournalModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = journalDecoderConfig(ThinkingLevel.MINIMAL),
            systemInstruction = journalSystemInstruction
        )
    }

    fun decodeJournalWeakness(note: LoreNote, language: AppLanguage, forceRefresh: Boolean = false) {
        val current = _uiState.value
        val existing = current.decodedWeaknessHints[note.id]
        if (!forceRefresh && existing != null && existing.language == language) return
        val decodeState = current.journalDecodeState
        if (decodeState is JournalDecodeState.Decoding && decodeState.noteId == note.id) return

        _uiState.update { it.copy(journalDecodeState = JournalDecodeState.Decoding(note.id)) }

        val langLine = if (language == AppLanguage.NEPALI) {
            "[OUTPUT LANGUAGE]: NEPALI (Devanagari script only for all JSON values)"
        } else {
            "[OUTPUT LANGUAGE]: ENGLISH (concise tactical English for all JSON values)"
        }
        val prompt = """
            $langLine
            Journal Title: ${note.title}
            Author: ${note.author} (${note.date})
            Cave Location: ${note.caveRegionTag.ifBlank { note.areaId.title }}
            Journal Text:
            ${note.body}
        """.trimIndent()

        viewModelScope.launch {
            try {
                val jsonString = runWithFallback(
                    primary = primaryJournalModel,
                    fallback = fallbackJournalModel,
                    primaryTimeoutMs = 25_000L
                ) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }

                if (jsonString.isBlank()) {
                    _uiState.update {
                        it.copy(
                            journalDecodeState = JournalDecodeState.Error(
                                note.id,
                                if (language == AppLanguage.NEPALI) "AI बाट खाली विश्लेषण आयो। पुन: प्रयास गर्नुहोस्।"
                                else "Gemini AI returned an empty analysis. Please retry."
                            )
                        )
                    }
                    return@launch
                }

                val json = JSONObject(jsonString)
                val hint = YetiWeaknessHint(
                    noteId = note.id,
                    language = language,
                    weaknessTitle = json.getString("weaknessTitle"),
                    tacticalHint = json.getString("tacticalHint"),
                    dangerWarning = json.getString("dangerWarning"),
                    recommendedItem = json.getString("recommendedItem")
                )
                _uiState.update { st ->
                    st.copy(
                        decodedWeaknessHints = st.decodedWeaknessHints + (note.id to hint),
                        journalDecodeState = JournalDecodeState.Idle
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Journal weakness decode timed out after fallback", e)
                _uiState.update {
                    it.copy(
                        journalDecodeState = JournalDecodeState.Error(
                            note.id,
                            if (language == AppLanguage.NEPALI) "विश्लेषण समय सकियो। कृपया पुन: प्रयास गर्नुहोस्।"
                            else "Journal analysis timed out. Please try again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode journal weakness via Gemini AI", e)
                _uiState.update {
                    it.copy(
                        journalDecodeState = JournalDecodeState.Error(
                            note.id,
                            e.localizedMessage ?: if (language == AppLanguage.NEPALI) {
                                "डायरी विश्लेषण गर्न सकिएन। पुन: प्रयास गर्नुहोस्।"
                            } else {
                                "Failed to decode journal weakness. Please retry."
                            }
                        )
                    )
                }
            }
        }
    }

    fun syncLanguage(language: AppLanguage) {
        _uiState.update { st ->
            // Automatically localize the initial welcome bubble when switching languages before user chats
            val updated = st.messages.map { msg ->
                if (msg.isSystemWelcome) {
                    msg.copy(
                        text = LocalizedText.radioWelcome(language),
                        language = language
                    )
                } else msg
            }
            st.copy(messages = updated)
        }
    }

    fun selectChannel(channel: RadioChannel) {
        _uiState.update { it.copy(selectedChannel = channel, aiState = RadioAiState.Idle) }
    }

    fun clearConversation(language: AppLanguage) {
        chatHistory.clear()
        _uiState.update {
            it.copy(
                messages = listOf(
                    RadioChatMessage(
                        id = nextMsgId++,
                        isUser = false,
                        text = LocalizedText.radioCleared(language),
                        channelBadge = LocalizedText.channelBadge(it.selectedChannel, language),
                        language = language,
                        isSystemWelcome = true
                    )
                ),
                aiState = RadioAiState.Idle
            )
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(aiState = RadioAiState.Idle) }
    }

    fun sendMessage(
        userText: String,
        liveTelemetry: String,
        language: AppLanguage,
        onReplyReady: ((Long, String, AppLanguage) -> Unit)? = null
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) return
        val currentState = _uiState.value
        if (currentState.aiState is RadioAiState.Loading || currentState.aiState is RadioAiState.Streaming) return

        val channel = currentState.selectedChannel
        val badgeText = LocalizedText.channelBadge(channel, language)
        val userMsgId = nextMsgId++
        val botMsgId = nextMsgId++

        _uiState.update {
            it.copy(
                messages = it.messages + RadioChatMessage(
                    id = userMsgId,
                    isUser = true,
                    text = trimmed,
                    language = language
                ),
                aiState = RadioAiState.Loading
            )
        }

        val langDirective = if (language == AppLanguage.NEPALI) {
            "[RESPONSE LANGUAGE]: NEPALI (Devanagari script — natural, fluent spoken Nepali only)"
        } else {
            "[RESPONSE LANGUAGE]: ENGLISH (concise, natural alpine radio English)"
        }
        val enrichedPrompt = "$langDirective\n$liveTelemetry\n\n[SURVIVOR TRANSMISSION]: $trimmed"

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
                                            channelBadge = badgeText,
                                            isStreaming = true,
                                            language = language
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
                                channelBadge = badgeText,
                                isStreaming = false,
                                language = language
                            )
                        }
                        st.copy(messages = updatedMsgs, aiState = RadioAiState.Idle)
                    }
                    onReplyReady?.invoke(botMsgId, fullReply, language)
                } else {
                    _uiState.update {
                        it.copy(
                            aiState = RadioAiState.Error(
                                if (language == AppLanguage.NEPALI) {
                                    "बेस क्याम्पबाट खाली सन्देश आयो। फेरि प्रयास गर्नुहोस्।"
                                } else {
                                    "Satellite relay returned an empty transmission. Please retry."
                                }
                            )
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Expedition AI request timed out after fallback", e)
                _uiState.update {
                    it.copy(
                        aiState = RadioAiState.Error(
                            if (language == AppLanguage.NEPALI) {
                                "हिमआँधीको अवरोधले सिग्नल ढिला भयो। कृपया फेरि पठाउनुहोस्।"
                            } else {
                                "Satellite signal timed out in storm interference. Please try again."
                            }
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Expedition AI call failed", e)
                _uiState.update {
                    it.copy(
                        aiState = RadioAiState.Error(
                            e.localizedMessage ?: if (language == AppLanguage.NEPALI) {
                                "रेडियो सम्पर्कमा समस्या आयो। फेरि प्रयास गर्नुहोस्।"
                            } else {
                                "Satellite relay error. Please retry."
                            }
                        )
                    )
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
