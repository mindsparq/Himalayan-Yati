package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Radio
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.ExpeditionAiUiState
import com.example.ai.RadioAiState
import com.example.ai.RadioChannel
import com.example.ai.RadioChatMessage
import com.example.game.GameUiState
import com.example.ui.theme.ColdMist
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepGlacier
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.FearViolet
import com.example.ui.theme.FrostCard
import com.example.ui.theme.IceAccent
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SlateCavern
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.VitalEmerald

@Composable
fun ExpeditionAiOverlay(
    aiUiState: ExpeditionAiUiState,
    gameState: GameUiState,
    onSelectChannel: (RadioChannel) -> Unit,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    onClose: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(aiUiState.messages.size, aiUiState.messages.lastOrNull()?.text?.length) {
        if (aiUiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(aiUiState.messages.lastIndex)
        }
    }

    val quickPrompts = remember(gameState.currentMission) {
        listOf(
            "Analyze the cave mystery & how to unlock the Secret Ending",
            "How do I evade or distract the Yeti right now?",
            "What should I combine in my inventory next?",
            "Deduce what happened to Dr. Vance's 1998 expedition"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight.copy(alpha = 0.94f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Radio, contentDescription = null, tint = EmberOrange, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("EXPEDITION RADIO AI", style = MaterialTheme.typography.titleLarge, color = SnowWhite)
                        Text(
                            text = "KATHMANDU-BASE 121.5 MHz • ${gameState.currentArea.title}",
                            style = MaterialTheme.typography.labelSmall,
                            color = IceAccent
                        )
                    }
                }
                Row {
                    IconButton(onClick = onClearChat, modifier = Modifier.testTag("ai_clear_button")) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Radio Log", tint = MutedSteel)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("ai_close_button")) {
                        Icon(Icons.Default.Close, contentDescription = "Close Radio AI", tint = SnowWhite)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Specialist Channel Selector (High Thinking / Tactical / General / Fast)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                        color = if (selected) accent.copy(alpha = 0.22f) else DeepGlacier,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, if (selected) accent else Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectChannel(channel) }
                            .testTag("ai_channel_${channel.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (channel.isHighThinking) {
                                    Icon(Icons.Default.Psychology, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(channel.badge, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
                            }
                            Text(channel.title, style = MaterialTheme.typography.labelMedium, color = SnowWhite)
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = aiUiState.selectedChannel.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSteel
            )

            Spacer(Modifier.height(8.dp))

            // Live Telemetry Banner synced to the active expedition
            Surface(
                color = SlateCavern.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "HP ${gameState.health.toInt()}% • ${"%.1f".format(gameState.bodyTempC)}°C • NOTES ${gameState.collectedNotes.size}/6",
                        style = MaterialTheme.typography.labelSmall,
                        color = ColdMist
                    )
                    Text(
                        text = "YETI: ${gameState.yetiState.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (gameState.yetiState.threatLevel >= 0.7f) DangerRed else IceAccent
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Scrollable Multi-Turn Conversation Thread
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(aiUiState.messages, key = { it.id }) { msg ->
                    ChatBubble(msg)
                }

                if (aiUiState.aiState is RadioAiState.Loading) {
                    item {
                        Surface(
                            color = DeepGlacier,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = if (aiUiState.selectedChannel.isHighThinking) FearViolet else IceAccent
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (aiUiState.selectedChannel.isHighThinking) {
                                        "Deep reasoning over expedition dossier & ancient glyphs..."
                                    } else {
                                        "Receiving encrypted transmission..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ColdMist
                                )
                            }
                        }
                    }
                }
            }

            // Transparent Error Banner
            if (aiUiState.aiState is RadioAiState.Error) {
                Surface(
                    color = DangerRed.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DangerRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(aiUiState.aiState.message, style = MaterialTheme.typography.bodyMedium, color = SnowWhite)
                        }
                        TextButton(onClick = onDismissError) {
                            Text("DISMISS", color = SnowWhite)
                        }
                    }
                }
            }

            // Context Quick Prompts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPrompts.forEach { prompt ->
                    Surface(
                        color = FrostCard,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(enabled = aiUiState.aiState !is RadioAiState.Loading && aiUiState.aiState !is RadioAiState.Streaming) {
                                onSendMessage(prompt)
                            }
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelSmall,
                            color = ColdMist,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Input Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_message_input"),
                    placeholder = { Text("Transmit question to Base Camp...", color = MutedSteel) },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = IceAccent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedContainerColor = DeepGlacier,
                        unfocusedContainerColor = DeepGlacier,
                        focusedTextColor = SnowWhite,
                        unfocusedTextColor = SnowWhite
                    )
                )
                val busy = aiUiState.aiState is RadioAiState.Loading || aiUiState.aiState is RadioAiState.Streaming
                Surface(
                    color = if (!busy && inputText.isNotBlank()) IceAccent else SlateCavern,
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
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Transmission",
                            tint = if (!busy && inputText.isNotBlank()) ObsidianNight else MutedSteel
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: RadioChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (message.isUser) IceAccent.copy(alpha = 0.18f) else DeepGlacier,
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (message.isUser) 14.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 14.dp
            ),
            border = BorderStroke(
                1.dp,
                if (message.isUser) IceAccent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f)
            ),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!message.isUser && message.channelBadge != null) {
                    Text(
                        text = message.channelBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.channelBadge == "HIGH THINKING") FearViolet else EmberOrange,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = message.text + if (message.isStreaming) " ▍" else "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SnowWhite
                )
            }
        }
    }
}
