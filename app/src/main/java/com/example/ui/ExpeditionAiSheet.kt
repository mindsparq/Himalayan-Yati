package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ExpeditionAiUiState
import com.example.ai.RadioAiState
import com.example.ai.RadioChannel
import com.example.ai.RadioChatMessage
import com.example.engine.VoicePlaybackState
import com.example.game.AppLanguage
import com.example.game.GameUiState
import com.example.game.LocalizedText
import com.example.ui.theme.ColdMist
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepGlacier
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.FearViolet
import com.example.ui.theme.IceAccent
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateCavern
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.VitalEmerald
import kotlin.math.roundToInt

@Composable
fun ExpeditionAiOverlay(
    aiUiState: ExpeditionAiUiState,
    gameState: GameUiState,
    voiceState: VoicePlaybackState,
    onToggleLanguage: () -> Unit,
    onSelectChannel: (RadioChannel) -> Unit,
    onSendMessage: (String) -> Unit,
    onSpeakMessage: (Long, String, AppLanguage) -> Unit,
    onStopVoice: () -> Unit,
    onDismissVoiceError: () -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    onClose: () -> Unit
) {
    val lang = gameState.settings.language
    var inputText by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var targetOffsetX by remember { mutableFloatStateOf(0f) }
    var targetOffsetY by remember { mutableFloatStateOf(0f) }
    val smoothOffsetX by animateFloatAsState(
        targetValue = targetOffsetX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "radioDragX"
    )
    val smoothOffsetY by animateFloatAsState(
        targetValue = targetOffsetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "radioDragY"
    )
    val listState = rememberLazyListState()

    LaunchedEffect(aiUiState.messages.size, aiUiState.messages.lastOrNull()?.text?.length) {
        if (aiUiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(aiUiState.messages.lastIndex)
        }
    }

    val quickPrompts = remember(lang) { LocalizedText.radioQuickPrompts(lang) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight.copy(alpha = 0.28f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val panelMaxWidth = if (expanded) (maxWidth - 16.dp).coerceAtMost(560.dp) else (maxWidth - 20.dp).coerceAtMost(388.dp)
        val panelMaxHeight = if (expanded) (maxHeight - 24.dp).coerceAtMost(640.dp) else (maxHeight * 0.72f).coerceIn(360.dp, 490.dp)
        val maxDragX = with(density) { ((maxWidth - panelMaxWidth) * 0.5f + 24.dp).toPx().coerceAtLeast(16f) }
        val maxDragY = with(density) { ((maxHeight - panelMaxHeight) * 0.5f + 24.dp).toPx().coerceAtLeast(16f) }

        Surface(
            color = ObsidianNight.copy(alpha = 0.78f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        IceAccent.copy(alpha = 0.42f),
                        Color.White.copy(alpha = 0.10f)
                    )
                )
            ),
            shadowElevation = 10.dp,
            modifier = Modifier
                .widthIn(max = panelMaxWidth)
                .heightIn(max = panelMaxHeight)
                .fillMaxWidth()
                .offset { IntOffset(smoothOffsetX.roundToInt(), smoothOffsetY.roundToInt()) }
                .testTag("radio_ai_floating_panel")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // --- DRAGGABLE HEADER BAR ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(maxDragX, maxDragY) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                targetOffsetX = (targetOffsetX + dragAmount.x).coerceIn(-maxDragX, maxDragX)
                                targetOffsetY = (targetOffsetY + dragAmount.y).coerceIn(-maxDragY, maxDragY)
                            }
                        }
                        .testTag("radio_ai_drag_handle")
                ) {
                    // Subtle top drag pill indicator
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = 4.dp)
                            .width(34.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragIndicator,
                                contentDescription = "Drag radio panel",
                                tint = MutedSteel,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Radio,
                                contentDescription = null,
                                tint = EmberOrange,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = LocalizedText.radioTitle(lang),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SnowWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "121.5 MHz • ${LocalizedText.areaTitle(gameState.currentArea, lang)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = IceAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Compact Action Row: EN/ने Toggle, Expand/Shrink, Clear, Close (all 48dp accessible targets)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onToggleLanguage,
                                modifier = Modifier.testTag("ai_language_toggle")
                            ) {
                                Surface(
                                    color = IceAccent.copy(alpha = 0.16f),
                                    shape = CircleShape,
                                    border = BorderStroke(0.75.dp, IceAccent.copy(alpha = 0.50f)),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = lang.shortLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = IceAccent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { expanded = !expanded },
                                modifier = Modifier.testTag("ai_resize_button")
                            ) {
                                Icon(
                                    imageVector = if (expanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                                    contentDescription = if (expanded) "Compact Radio" else "Expand Radio",
                                    tint = ColdMist,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = onClearChat,
                                modifier = Modifier.testTag("ai_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "Clear Radio Log",
                                    tint = MutedSteel,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    onStopVoice()
                                    onClose()
                                },
                                modifier = Modifier.testTag("ai_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close Radio AI",
                                    tint = SnowWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // --- COMPACT CHANNEL CHIPS ---
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RadioChannel.entries.forEach { channel ->
                        val selected = channel == aiUiState.selectedChannel
                        val accent = when {
                            channel.isHighThinking -> FearViolet
                            channel == RadioChannel.TACTICAL_YETI -> EmberOrange
                            channel == RadioChannel.QUICK_COMMS -> VitalEmerald
                            else -> IceAccent
                        }
                        Surface(
                            color = if (selected) accent.copy(alpha = 0.22f) else DeepGlacier.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                if (selected) 1.dp else 0.75.dp,
                                if (selected) accent else Color.White.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectChannel(channel) }
                                .testTag("ai_channel_${channel.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (channel.isHighThinking) {
                                    Icon(
                                        imageVector = Icons.Default.Psychology,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = LocalizedText.channelTitle(channel, lang),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = if (selected) SnowWhite else ColdMist,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // --- MICRO TELEMETRY + VOICE STATUS STRIP ---
                Surface(
                    color = SlateCavern.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.10f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HP ${gameState.health.toInt()}% • O₂ ${gameState.oxygen.toInt()}% • ${"%.1f".format(gameState.bodyTempC)}°C",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = ColdMist
                        )
                        Text(
                            text = "YETI: ${gameState.yetiState.label.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (gameState.yetiState.threatLevel >= 0.7f) DangerRed else IceAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Live Neural Voice Status Bar (shown only when speaking / generating / voice error)
                AnimatedVisibility(
                    visible = voiceState !is VoicePlaybackState.Idle,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    when (voiceState) {
                        is VoicePlaybackState.Generating -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 5.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(IceAccent.copy(alpha = 0.14f))
                                    .clickable { onStopVoice() }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 1.8.dp,
                                    color = IceAccent
                                )
                                Text(
                                    text = LocalizedText.voiceGeneratingLabel(lang),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = IceAccent
                                )
                            }
                        }
                        is VoicePlaybackState.Playing -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 5.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VitalEmerald.copy(alpha = 0.16f))
                                    .clickable { onStopVoice() }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = VitalEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = LocalizedText.voicePlayingLabel(lang),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        color = VitalEmerald,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.StopCircle,
                                    contentDescription = "Stop Voice",
                                    tint = VitalEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        is VoicePlaybackState.Error -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 5.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DangerRed.copy(alpha = 0.16f))
                                    .clickable { onDismissVoiceError() }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = voiceState.message,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = SnowWhite,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss voice error",
                                    tint = ColdMist,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        VoicePlaybackState.Idle -> Unit
                    }
                }

                Spacer(Modifier.height(6.dp))

                // --- CONVERSATION THREAD ---
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(aiUiState.messages, key = { it.id }) { msg ->
                        val isThisGenerating = voiceState is VoicePlaybackState.Generating && voiceState.messageId == msg.id
                        val isThisPlaying = voiceState is VoicePlaybackState.Playing && voiceState.messageId == msg.id
                        CompactChatBubble(
                            message = msg,
                            isVoiceGenerating = isThisGenerating,
                            isVoicePlaying = isThisPlaying,
                            onSpeakClick = { onSpeakMessage(msg.id, msg.text, msg.language) }
                        )
                    }

                    if (aiUiState.aiState is RadioAiState.Loading) {
                        item {
                            Surface(
                                color = DeepGlacier.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.75.dp, IceAccent.copy(alpha = 0.26f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = if (aiUiState.selectedChannel.isHighThinking) FearViolet else IceAccent
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = LocalizedText.radioLoading(aiUiState.selectedChannel.isHighThinking, lang),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ColdMist
                                    )
                                }
                            }
                        }
                    }
                }

                // --- TRANSPARENT AI ERROR BANNER ---
                if (aiUiState.aiState is RadioAiState.Error) {
                    Surface(
                        color = DangerRed.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.75.dp, DangerRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = aiUiState.aiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SnowWhite
                                )
                            }
                            TextButton(onClick = onDismissError) {
                                Text("OK", color = SnowWhite, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // --- BILINGUAL QUICK PROMPTS ---
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val busy = aiUiState.aiState is RadioAiState.Loading || aiUiState.aiState is RadioAiState.Streaming
                    quickPrompts.forEach { prompt ->
                        Surface(
                            color = DeepGlacier.copy(alpha = 0.70f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.75.dp, IceAccent.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !busy) { onSendMessage(prompt) }
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = ColdMist,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // --- COMPACT INPUT ROW ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_message_input"),
                        placeholder = {
                            Text(
                                text = LocalizedText.radioPlaceholder(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSteel
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = SnowWhite),
                        singleLine = false,
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = IceAccent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                            focusedContainerColor = DeepGlacier.copy(alpha = 0.72f),
                            unfocusedContainerColor = DeepGlacier.copy(alpha = 0.62f),
                            focusedTextColor = SnowWhite,
                            unfocusedTextColor = SnowWhite
                        )
                    )
                    val busy = aiUiState.aiState is RadioAiState.Loading || aiUiState.aiState is RadioAiState.Streaming
                    Surface(
                        color = if (!busy && inputText.isNotBlank()) IceAccent else SlateCavern.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        IconButton(
                            enabled = !busy && inputText.isNotBlank(),
                            onClick = {
                                val toSend = inputText
                                inputText = ""
                                onSendMessage(toSend)
                            },
                            modifier = Modifier.testTag("ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send Transmission",
                                tint = if (!busy && inputText.isNotBlank()) ObsidianNight else MutedSteel,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactChatBubble(
    message: RadioChatMessage,
    isVoiceGenerating: Boolean,
    isVoicePlaying: Boolean,
    onSpeakClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (message.isUser) IceAccent.copy(alpha = 0.18f) else DeepGlacier.copy(alpha = 0.72f),
            shape = RoundedCornerShape(
                topStart = 12.dp,
                topEnd = 12.dp,
                bottomStart = if (message.isUser) 12.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 12.dp
            ),
            border = BorderStroke(
                0.75.dp,
                if (message.isUser) IceAccent.copy(alpha = 0.42f)
                else if (isVoicePlaying) VitalEmerald.copy(alpha = 0.65f)
                else Color.White.copy(alpha = 0.10f)
            ),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                if (!message.isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = message.channelBadge ?: "121.5 MHz",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = EmberOrange,
                            fontWeight = FontWeight.Bold
                        )
                        if (!message.isStreaming && message.text.isNotBlank()) {
                            IconButton(
                                onClick = onSpeakClick,
                                modifier = Modifier.testTag("ai_speak_msg_${message.id}")
                            ) {
                                when {
                                    isVoiceGenerating -> CircularProgressIndicator(
                                        modifier = Modifier.size(15.dp),
                                        strokeWidth = 1.8.dp,
                                        color = IceAccent
                                    )
                                    isVoicePlaying -> Icon(
                                        imageVector = Icons.Default.StopCircle,
                                        contentDescription = "Stop Studio Voice",
                                        tint = VitalEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    else -> Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Play Studio Voice",
                                        tint = IceAccent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = message.text + if (message.isStreaming) " ▍" else "",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = SnowWhite
                )
            }
        }
    }
}
