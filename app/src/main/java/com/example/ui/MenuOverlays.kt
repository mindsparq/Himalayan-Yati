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
import com.example.game.AppLanguage
import com.example.game.AppScreen
import com.example.game.Difficulty
import com.example.game.EndingType
import com.example.game.GameSettings
import com.example.game.GameUiState
import com.example.game.GraphicsQuality
import com.example.game.LocalizedText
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
    lang: AppLanguage,
    onResume: () -> Unit,
    onRestartCheckpoint: () -> Unit,
    onOpenSaveLoad: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHowToPlay: () -> Unit,
    onMainMenu: () -> Unit
) {
    OverlayBackdrop(title = LocalizedText.pauseTitle(lang), onClose = onResume) {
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
                Text(LocalizedText.pauseResume(lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            PauseItemButton(LocalizedText.pauseSaveLoad(lang), "pause_save_load_button", onOpenSaveLoad)
            PauseItemButton(LocalizedText.pauseRestart(lang), "pause_checkpoint_button", onRestartCheckpoint)
            PauseItemButton(LocalizedText.pauseSettings(lang), "pause_settings_button", onOpenSettings)
            PauseItemButton(LocalizedText.pauseHowToPlay(lang), "pause_controls_button", onOpenHowToPlay)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onMainMenu,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pause_main_menu_button"),
                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f))
            ) {
                Text(LocalizedText.pauseMainMenu(lang), color = DangerRed)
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
    val lang = uiState.settings.language
    val canSave = uiState.screen == AppScreen.PLAYING
    val fmt = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())

    OverlayBackdrop(title = LocalizedText.saveLoadTitle(lang), onClose = onClose) {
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
                            Text(LocalizedText.slotLabel(slot.slotId, lang), style = MaterialTheme.typography.labelLarge, color = IceAccent)
                            if (!slot.isEmpty) {
                                Text(fmt.format(Date(slot.timestampMillis)), style = MaterialTheme.typography.labelSmall, color = MutedSteel)
                            }
                        }
                        Text(
                            text = if (slot.isEmpty) LocalizedText.emptySlotLabel(lang) else slot.areaTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = SnowWhite
                        )
                        Text(
                            text = if (slot.isEmpty) {
                                if (lang == AppLanguage.NEPALI) "कुनै सेभ डेटा छैन" else "No saved progress"
                            } else {
                                "${slot.missionTitle} • HP ${slot.health}%"
                            },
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
                                    Text(LocalizedText.saveBtn(lang))
                                }
                            }
                            if (!slot.isEmpty) {
                                Button(
                                    onClick = { onLoadSlot(slot.slotId) },
                                    modifier = Modifier.height(48.dp).testTag("load_slot_${slot.slotId}"),
                                    colors = ButtonDefaults.buttonColors(containerColor = IceAccent, contentColor = ObsidianNight)
                                ) {
                                    Text(LocalizedText.loadBtn(lang))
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
    val lang = settings.language
    OverlayBackdrop(title = LocalizedText.settingsTitle(lang), onClose = onClose) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(LocalizedText.settingsLanguageSection(lang))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { option ->
                    FilterChip(
                        selected = settings.language == option,
                        onClick = { onUpdate { it.copy(language = option) } },
                        label = { Text(option.label) },
                        modifier = Modifier.height(48.dp).testTag("settings_lang_${option.name.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IceAccent.copy(alpha = 0.25f),
                            selectedLabelColor = IceAccent
                        )
                    )
                }
            }

            SectionHeader(LocalizedText.settingsGameplaySection(lang))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.forEach { diff ->
                    FilterChip(
                        selected = settings.difficulty == diff,
                        onClick = { onUpdate { it.copy(difficulty = diff) } },
                        label = { Text(LocalizedText.difficultyLabel(diff, lang)) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmberOrange.copy(alpha = 0.25f),
                            selectedLabelColor = EmberOrange
                        )
                    )
                }
            }

            SectionHeader(LocalizedText.settingsGraphicsSection(lang))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GraphicsQuality.entries.forEach { q ->
                    FilterChip(
                        selected = settings.graphicsQuality == q,
                        onClick = { onUpdate { it.copy(graphicsQuality = q) } },
                        label = { Text(LocalizedText.graphicsQualityLabel(q, lang)) },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IceAccent.copy(alpha = 0.25f),
                            selectedLabelColor = IceAccent
                        )
                    )
                }
            }
            SettingSlider(
                if (lang == AppLanguage.NEPALI) "रिजोल्युसन स्केल" else "Resolution Scale",
                settings.resolutionScale, 0.65f..1.0f, "${(settings.resolutionScale * 100).toInt()}%"
            ) { v -> onUpdate { it.copy(resolutionScale = v) } }
            SettingSlider(
                if (lang == AppLanguage.NEPALI) "दृश्य चौडाइ (FOV)" else "Field of View (FOV)",
                settings.fieldOfView, 55f..88f, "${settings.fieldOfView.toInt()}°"
            ) { v -> onUpdate { it.copy(fieldOfView = v) } }
            SettingSlider(
                LocalizedText.settingsBrightness(lang),
                settings.brightness, 0.6f..1.5f, "${(settings.brightness * 100).toInt()}%"
            ) { v -> onUpdate { it.copy(brightness = v) } }
            SettingToggle(LocalizedText.settingsShadows(lang), settings.shadowsEnabled) { v -> onUpdate { it.copy(shadowsEnabled = v) } }
            SettingToggle(
                if (lang == AppLanguage.NEPALI) "उच्च सतह विवरण" else "High Procedural Surface Detail",
                settings.textureDetailHigh
            ) { v -> onUpdate { it.copy(textureDetailHigh = v) } }
            SettingToggle(
                if (lang == AppLanguage.NEPALI) "एन्टी-एलायजिङ स्मूथिङ" else "Anti-Aliasing Smoothing",
                settings.antiAliasing
            ) { v -> onUpdate { it.copy(antiAliasing = v) } }

            SectionHeader(LocalizedText.settingsControlsSection(lang))
            SettingSlider(
                LocalizedText.settingsSensitivity(lang),
                settings.lookSensitivity, 0.4f..2.2f, "${"%.1f".format(settings.lookSensitivity)}x"
            ) { v -> onUpdate { it.copy(lookSensitivity = v) } }
            SettingToggle(LocalizedText.settingsAutoFollow(lang), settings.autoFollowCamera) { v ->
                onUpdate { it.copy(autoFollowCamera = v) }
            }
            SettingToggle(
                if (lang == AppLanguage.NEPALI) "क्यामेरा कम्पन (डर र गर्जन)" else "Camera Shake (Fear & Roars)",
                settings.cameraShakeEnabled
            ) { v -> onUpdate { it.copy(cameraShakeEnabled = v) } }
            SettingToggle(
                if (lang == AppLanguage.NEPALI) "हिँडाइको हल्का चाल" else "First-Person Head Bob",
                settings.headBobEnabled
            ) { v -> onUpdate { it.copy(headBobEnabled = v) } }
            SettingToggle(LocalizedText.settingsSubtitles(lang), settings.subtitlesEnabled) { v -> onUpdate { it.copy(subtitlesEnabled = v) } }

            SectionHeader(LocalizedText.settingsAudioSection(lang))
            SettingToggle(LocalizedText.settingsMenuMusic(lang), settings.menuMusicEnabled) { v ->
                onUpdate { it.copy(menuMusicEnabled = v) }
            }
            SettingToggle(LocalizedText.settingsVoiceGuide(lang), settings.voiceGuideEnabled) { v ->
                onUpdate { it.copy(voiceGuideEnabled = v) }
            }
            SettingSlider(LocalizedText.settingsMasterVol(lang), settings.masterVolume, 0f..1f, "${(settings.masterVolume * 100).toInt()}%") { v ->
                onUpdate { it.copy(masterVolume = v) }
            }
            SettingSlider(LocalizedText.settingsMusicVol(lang), settings.musicVolume, 0f..1f, "${(settings.musicVolume * 100).toInt()}%") { v ->
                onUpdate { it.copy(musicVolume = v) }
            }
            SettingSlider(LocalizedText.settingsSfxVol(lang), settings.sfxVolume, 0f..1f, "${(settings.sfxVolume * 100).toInt()}%") { v ->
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
fun HowToPlayOverlay(lang: AppLanguage, onClose: () -> Unit) {
    OverlayBackdrop(title = LocalizedText.guideTitle(lang), onClose = onClose) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LocalizedText.guideCards(lang).forEach { (title, body) ->
                GuideCard(title, body)
            }
        }
    }
}

@Composable
fun EndingsArchiveOverlay(
    unlockedEndings: Set<EndingType>,
    lang: AppLanguage,
    onClose: () -> Unit
) {
    OverlayBackdrop(
        title = "${LocalizedText.endingsArchiveTitle(lang)} (${unlockedEndings.size}/4)",
        onClose = onClose
    ) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = LocalizedText.endingsUnlockedCount(unlockedEndings.size, lang),
                style = MaterialTheme.typography.labelMedium,
                color = IceAccent
            )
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
                            text = if (unlocked) LocalizedText.endingTitle(ending, lang) else LocalizedText.endingLockedLabel(lang),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (unlocked) VitalEmerald else MutedSteel
                        )
                        Text(
                            text = if (unlocked) {
                                LocalizedText.endingSummary(ending, lang)
                            } else if (lang == AppLanguage.NEPALI) {
                                "निषेधित हिमालय अन्वेषण जारी राख्नुहोस्, अभियान नोटहरू संकलन गर्नुहोस् र गोप्य कोठा पत्ता लगाउनुहोस्।"
                            } else {
                                "Continue exploring the Forbidden Himalayas, collecting expedition records, and uncovering hidden chambers to unlock this ending."
                            },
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
fun CreditsOverlay(lang: AppLanguage, onClose: () -> Unit) {
    OverlayBackdrop(title = LocalizedText.creditsTitle(lang), onClose = onClose) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GuideCard(
                if (lang == AppLanguage.NEPALI) "येती — निषेधित हिमालय" else "YETI — THE FORBIDDEN HIMALAYAS",
                "${LocalizedText.creditsTagline(lang)}\n\n${LocalizedText.creditsBody(lang)}"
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
