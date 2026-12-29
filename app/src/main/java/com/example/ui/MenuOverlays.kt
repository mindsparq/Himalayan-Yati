package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.ActiveOverlay
import com.example.game.AppLanguage
import com.example.game.AppScreen
import com.example.game.Difficulty
import com.example.game.EndingType
import com.example.game.GameSettings
import com.example.game.GameUiState
import com.example.game.GraphicsQuality
import com.example.ui.theme.ColdMist
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepGlacier
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.FrostCard
import com.example.ui.theme.IceAccent
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.VitalEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PauseMenuOverlay(
    onResume: () -> Unit,
    onRestartCheckpoint: () -> Unit,
    onOpenSaveLoad: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHowToPlay: () -> Unit,
    onMainMenu: () -> Unit
) {
    OverlayBackdrop(title = "EXPEDITION PAUSED", onClose = onResume) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("pause_resume_button"),
                colors = ButtonDefaults.buttonColors(containerColor = IceAccent, contentColor = ObsidianNight)
            ) {
                Text("RESUME GAME", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            PauseItemButton("SAVE / LOAD GAME", "pause_save_load_button", onOpenSaveLoad)
            PauseItemButton("RESTART CHECKPOINT", "pause_checkpoint_button", onRestartCheckpoint)
            PauseItemButton("SETTINGS", "pause_settings_button", onOpenSettings)
            PauseItemButton("CONTROLS & SURVIVAL GUIDE", "pause_controls_button", onOpenHowToPlay)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onMainMenu,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_main_menu_button"),
                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f))
            ) {
                Text("EXIT TO MAIN MENU", color = DangerRed)
            }
        }
    }
}

@Composable
private fun PauseItemButton(text: String, tag: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag(tag),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = FrostCard, contentColor = SnowWhite),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SaveLoadOverlay(
    uiState: GameUiState,
    onSaveSlot: (Int) -> Unit,
    onLoadSlot: (Int) -> Unit,
    onClose: () -> Unit
) {
    val canSave = uiState.screen == AppScreen.PLAYING
    val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())

    OverlayBackdrop(title = if (canSave) "SAVE / LOAD EXPEDITION" else "LOAD EXPEDITION", onClose = onClose) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            uiState.saveSlots.forEach { slot ->
                Surface(
                    color = FrostCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (slot.isEmpty) Color.White.copy(alpha = 0.12f) else IceAccent.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(slot.slotLabel, style = MaterialTheme.typography.labelLarge, color = IceAccent)
                            if (!slot.isEmpty) {
                                Text(fmt.format(Date(slot.timestampMillis)), style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                            }
                        }
                        Text(slot.areaTitle, style = MaterialTheme.typography.titleMedium, color = SnowWhite)
                        Text(
                            text = if (slot.isEmpty) "No saved progress" else "${slot.missionTitle} • HP ${slot.health}%",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ColdMist
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (canSave && slot.slotId > 0) {
                                Button(
                                    onClick = { onSaveSlot(slot.slotId) },
                                    modifier = Modifier.height(48.dp).testTag("save_slot_${slot.slotId}"),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmberOrange, contentColor = ObsidianNight)
                                ) {
                                    Text("SAVE HERE")
                                }
                            }
                            if (!slot.isEmpty) {
                                Button(
                                    onClick = { onLoadSlot(slot.slotId) },
                                    modifier = Modifier.height(48.dp).testTag("load_slot_${slot.slotId}"),
                                    colors = ButtonDefaults.buttonColors(containerColor = IceAccent, contentColor = ObsidianNight)
                                ) {
                                    Text("LOAD")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsOverlay(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onClose: () -> Unit
) {
    OverlayBackdrop(title = "SETTINGS", onClose = onClose) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader("DIFFICULTY")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.forEach { diff ->
                    FilterChip(
                        selected = settings.difficulty == diff,
                        onClick = { onUpdate { it.copy(difficulty = diff) } },
                        label = { Text(diff.label) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmberOrange.copy(alpha = 0.25f),
                            selectedLabelColor = EmberOrange
                        )
                    )
                }
            }

            SectionHeader("GRAPHICS & PERFORMANCE")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GraphicsQuality.entries.forEach { q ->
                    FilterChip(
                        selected = settings.graphicsQuality == q,
                        onClick = { onUpdate { it.copy(graphicsQuality = q) } },
                        label = { Text(q.label) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IceAccent.copy(alpha = 0.25f),
                            selectedLabelColor = IceAccent
                        )
                    )
                }
            }
            SettingSlider("Resolution Scale", settings.resolutionScale, 0.65f..1.0f, "${(settings.resolutionScale * 100).toInt()}%") { v ->
                onUpdate { it.copy(resolutionScale = v) }
            }
            SettingSlider("Field of View (FOV)", settings.fieldOfView, 55f..88f, "${settings.fieldOfView.toInt()}°") { v ->
                onUpdate { it.copy(fieldOfView = v) }
            }
            SettingSlider("Brightness", settings.brightness, 0.6f..1.5f, "${(settings.brightness * 100).toInt()}%") { v ->
                onUpdate { it.copy(brightness = v) }
            }
            SettingToggle("Dynamic Lighting & Shadows", settings.shadowsEnabled) { v -> onUpdate { it.copy(shadowsEnabled = v) } }
            SettingToggle("High Procedural Surface Detail", settings.textureDetailHigh) { v -> onUpdate { it.copy(textureDetailHigh = v) } }
            SettingToggle("Anti-Aliasing Smoothing", settings.antiAliasing) { v -> onUpdate { it.copy(antiAliasing = v) } }

            SectionHeader("CONTROLS & COMFORT")
            SettingSlider("Look Sensitivity", settings.lookSensitivity, 0.4f..2.2f, "${"%.1f".format(settings.lookSensitivity)}x") { v ->
                onUpdate { it.copy(lookSensitivity = v) }
            }
            SettingToggle("Camera Shake (Fear & Roars)", settings.cameraShakeEnabled) { v -> onUpdate { it.copy(cameraShakeEnabled = v) } }
            SettingToggle("First-Person Head Bob", settings.headBobEnabled) { v -> onUpdate { it.copy(headBobEnabled = v) } }
            SettingToggle("Subtitles & Audio Captions", settings.subtitlesEnabled) { v -> onUpdate { it.copy(subtitlesEnabled = v) } }

            SectionHeader("LANGUAGE & VOICE GUIDE")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = settings.language == lang,
                        onClick = { onUpdate { it.copy(language = lang) } },
                        label = { Text(lang.label) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IceAccent.copy(alpha = 0.25f),
                            selectedLabelColor = IceAccent
                        )
                    )
                }
            }
            SettingToggle("Auto-Follow Trail Camera", settings.autoFollowCamera) { v ->
                onUpdate { it.copy(autoFollowCamera = v) }
            }
            SettingToggle("Atmospheric Himalayan Menu Music", settings.menuMusicEnabled) { v ->
                onUpdate { it.copy(menuMusicEnabled = v) }
            }
            SettingToggle("Spoken Audio Voice Guidance", settings.voiceGuideEnabled) { v ->
                onUpdate { it.copy(voiceGuideEnabled = v) }
            }
            SettingSlider("Master Volume", settings.masterVolume, 0f..1f, "${(settings.masterVolume * 100).toInt()}%") { v ->
                onUpdate { it.copy(masterVolume = v) }
            }
            SettingSlider("Ambience & Himalayan Music", settings.musicVolume, 0f..1f, "${(settings.musicVolume * 100).toInt()}%") { v ->
                onUpdate { it.copy(musicVolume = v) }
            }
            SettingSlider("Sound Effects & Yeti Roars", settings.sfxVolume, 0f..1f, "${(settings.sfxVolume * 100).toInt()}%") { v ->
                onUpdate { it.copy(sfxVolume = v) }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = IceAccent)
}

@Composable
private fun SettingSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit
) {
    Surface(color = FrostCard, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = SnowWhite)
                Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = IceAccent)
            }
            Slider(
                value = value,
                onValueChange = onChange,
                valueRange = range,
                colors = SliderDefaults.colors(thumbColor = IceAccent, activeTrackColor = IceAccent)
            )
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Surface(color = FrostCard, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = SnowWhite, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianNight, checkedTrackColor = IceAccent)
            )
        }
    }
}

@Composable
fun HowToPlayOverlay(onClose: () -> Unit) {
    OverlayBackdrop(title = "HOW TO SURVIVE", onClose = onClose) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuideCard(
                "CAMERA VIEWS, VOICE GUIDE & MOVABLE HUD",
                "• Tap the VIEW button anytime (or press V) to switch between First-Person View, Third-Person Back View, and Front Face View (see your walking explorer's face).\n• Tap the VOICE GUIDE button anytime to hear spoken step-by-step directions telling you where to go and what to do.\n• Drag the top Guidance Card by its grip handle to move it anywhere on screen, or collapse it for an unobstructed view."
            )
            GuideCard(
                "MOVEMENT & SURVIVAL CONTROLS",
                "Touch: Drag the left joystick to walk; drag the right side to look around. Monitor HP, Stamina, Oxygen (O₂), Body Temperature, and Flashlight Battery. Rest or use Alpine Oxygen Canisters when O₂ runs low.\nKeyboard: W/A/S/D move, Shift sprint, Ctrl crouch, Space jump, E interact, F flashlight, V camera view, G voice guide, R recharge battery, Tab inventory, M map, Esc pause."
            )
            GuideCard(
                "OUTSMARTING THE YETI AI",
                "The Yeti hunts by sight, flashlight beams, and sound—it does not magically know your position. Turn OFF your flashlight and crouch behind rocks or tents to hide. Throw Cave Stones to lure it away. Lit campfires warm you and deter the beast."
            )
            GuideCard(
                "REPAIRING THE RADIO & ESCAPING",
                "1. Survive the sinkhole fall and recover your Flashlight & Backpack.\n2. Light the Abandoned Campfire and collect the Transceiver Coil.\n3. Explore the Ancient Cave Temple for the Iron Gate Key (and search WEST for a hidden sanctuary!).\n4. Salvage the Satellite Antenna in Yeti Territory, COMBINE the parts in your Inventory, unlock the Exit Gate, climb the Ice Cliff, and broadcast your rescue signal!"
            )
            GuideCard(
                "EXPEDITION RADIO AI (HIGH THINKING)",
                "Tap the Brain/Radio button anytime to consult Kathmandu Base Camp via Gemini AI. Switch to High Thinking to decode ancient carvings and deduce how to unlock all 4 endings."
            )
        }
    }
}

@Composable
fun EndingsArchiveOverlay(unlockedEndings: Set<EndingType>, onClose: () -> Unit) {
    OverlayBackdrop(title = "ENDINGS ARCHIVE (${unlockedEndings.size}/4)", onClose = onClose) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EndingType.entries.forEach { ending ->
                val unlocked = ending in unlockedEndings
                Surface(
                    color = FrostCard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (unlocked) VitalEmerald.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (unlocked) ending.title else "ENDING ${ending.code}: UNDISCOVERED",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (unlocked) VitalEmerald else MutedSteel
                        )
                        Text(
                            text = if (unlocked) ending.epilogue else "Continue exploring the Forbidden Himalayas, collecting expedition records, and uncovering hidden chambers to unlock this ending.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (unlocked) ColdMist else MutedSteel
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CreditsOverlay(onClose: () -> Unit) {
    OverlayBackdrop(title = "CREDITS", onClose = onClose) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuideCard(
                "YETI — THE FORBIDDEN HIMALAYAS",
                "A native Android 3D First-Person Survival Horror experience built with OpenGL ES real-time rendering, procedural spatial audio synthesis, 10-state sensory Yeti AI, Room local save persistence, and Jetpack Compose."
            )
            GuideCard(
                "CORE SYSTEMS",
                "• 9 Interconnected Himalayan & Subterranean Cave Zones\n• Procedural 3D Yeti Skeletal Animation & Stealth Detection\n• Dynamic Flashlight Spotlight, Campfire Lighting & Blizzard Particles\n• 7 Sequential Missions, Combinable Inventory & 4 Distinct Endings\n• Expedition Radio AI with High Thinking Lore & Tactical Channels"
            )
        }
    }
}

@Composable
private fun GuideCard(title: String, body: String) {
    Surface(
        color = DeepGlacier,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = IceAccent)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = ColdMist)
        }
    }
}
