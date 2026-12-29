package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.ActiveOverlay
import com.example.game.AppLanguage
import com.example.game.Difficulty
import com.example.game.EndingType
import com.example.game.GameUiState
import com.example.game.LocalizedText
import com.example.ui.theme.ColdMist
import com.example.ui.theme.DeepGlacier
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.IceAccent
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SnowWhite
import kotlin.math.sin
import kotlin.random.Random

private data class SnowFlake(val xFrac: Float, val yOffset: Float, val speed: Float, val radius: Float, val alpha: Float)

@Composable
fun MainMenuScreen(
    uiState: GameUiState,
    onNewGame: () -> Unit,
    onContinue: () -> Unit,
    onSelectDifficulty: (Difficulty) -> Unit,
    onToggleMenuMusic: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenOverlay: (ActiveOverlay) -> Unit,
    onExitApp: () -> Unit
) {
    val lang = uiState.settings.language
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_himalayan_menu_1798458551441)
    } else null

    val flakes = remember {
        val rng = Random(99)
        List(75) {
            SnowFlake(
                xFrac = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speed = 0.25f + rng.nextFloat() * 0.75f,
                radius = 1.6f + rng.nextFloat() * 3.2f,
                alpha = 0.25f + rng.nextFloat() * 0.55f
            )
        }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "blizzard")
    val snowTick by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "snowTick"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
    ) {
        // Full-bleed cinematic Himalayan blizzard backdrop
        AsyncImage(
            model = R.drawable.img_himalayan_menu_1798458551441,
            contentDescription = "Snowy Himalayan mountain storm with distant Yeti silhouette",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Cinematic dark vignette gradient for legible atmospheric typography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ObsidianNight.copy(alpha = 0.72f),
                            0.35f to ObsidianNight.copy(alpha = 0.38f),
                            0.68f to ObsidianNight.copy(alpha = 0.80f),
                            1.0f to ObsidianNight.copy(alpha = 0.96f)
                        )
                    )
                )
        )

        // Live drifting blizzard snow particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (flake in flakes) {
                val y = ((flake.yOffset + snowTick * flake.speed) % 1f) * size.height
                val drift = sin((snowTick * 6.28f + flake.yOffset * 12f).toDouble()).toFloat() * 24f
                val x = ((flake.xFrac * size.width + drift + size.width) % size.width)
                drawCircle(
                    color = SnowWhite.copy(alpha = flake.alpha),
                    radius = flake.radius,
                    center = Offset(x, y)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top expedition telemetry badge + Atmospheric Himalayan Music Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = DeepGlacier.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.28f))
                ) {
                    Text(
                        text = "KHUMBU • 4,820M",
                        style = MaterialTheme.typography.labelMedium,
                        color = IceAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Instant Nepali / English Toggle
                    OutlinedButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("menu_language_toggle"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DeepGlacier.copy(alpha = 0.82f),
                            contentColor = SnowWhite
                        ),
                        border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = if (lang == AppLanguage.NEPALI) "नेपाली" else "EN / ने",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val musicOn = uiState.settings.menuMusicEnabled
                    OutlinedButton(
                        onClick = onToggleMenuMusic,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("menu_music_toggle"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (musicOn) IceAccent.copy(alpha = 0.22f) else DeepGlacier.copy(alpha = 0.80f),
                            contentColor = if (musicOn) IceAccent else MutedSteel
                        ),
                        border = BorderStroke(1.dp, if (musicOn) IceAccent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = if (musicOn) Icons.Default.MusicNote else Icons.Default.MusicOff,
                            contentDescription = if (musicOn) "Disable Himalayan menu music" else "Enable Himalayan menu music",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (musicOn) "ON" else "OFF",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Hero Title Block
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 560.dp)
            ) {
                Text(
                    text = "3D FIRST-PERSON SURVIVAL HORROR",
                    style = MaterialTheme.typography.labelLarge,
                    color = IceAccent.copy(alpha = 0.9f),
                    letterSpacing = 3.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "YETI",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 56.sp, letterSpacing = 12.sp),
                    color = SnowWhite,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "THE FORBIDDEN HIMALAYAS",
                    style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 4.sp),
                    color = ColdMist,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = LocalizedText.menuSubtitle(lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSteel,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Action Menu Stack
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Expedition Difficulty Selector (Story / Survival / Nightmare)
                Surface(
                    color = DeepGlacier.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth().testTag("menu_difficulty_selector")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = LocalizedText.difficultyHeader(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = IceAccent,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Difficulty.entries.forEach { diff ->
                                val selected = uiState.settings.difficulty == diff
                                val activeColor = when (diff) {
                                    Difficulty.STORY -> IceAccent
                                    Difficulty.NORMAL -> EmberOrange
                                    Difficulty.NIGHTMARE -> Color(0xFFFF5252)
                                }
                                OutlinedButton(
                                    onClick = { onSelectDifficulty(diff) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("difficulty_${diff.name.lowercase()}"),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (selected) activeColor.copy(alpha = 0.24f) else ObsidianNight.copy(alpha = 0.55f),
                                        contentColor = if (selected) activeColor else ColdMist
                                    ),
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 0.75.dp,
                                        if (selected) activeColor else Color.White.copy(alpha = 0.16f)
                                    )
                                ) {
                                    Text(
                                        text = LocalizedText.difficultyLabel(diff, lang),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Text(
                            text = LocalizedText.difficultyDesc(uiState.settings.difficulty, lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSteel,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (uiState.hasContinueSave) {
                    Button(
                        onClick = onContinue,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("menu_continue_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IceAccent,
                            contentColor = ObsidianNight
                        )
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(LocalizedText.menuStartLabel(true, lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = onNewGame,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("menu_new_game_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.hasContinueSave) DeepGlacier.copy(alpha = 0.9f) else IceAccent,
                        contentColor = if (uiState.hasContinueSave) SnowWhite else ObsidianNight
                    ),
                    border = if (uiState.hasContinueSave) BorderStroke(1.dp, IceAccent.copy(alpha = 0.45f)) else null
                ) {
                    Icon(
                        if (uiState.hasContinueSave) Icons.Default.RestartAlt else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (uiState.hasContinueSave) LocalizedText.menuNewGameLabel(lang) else LocalizedText.menuStartLabel(false, lang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Gemini AI Expedition Radio Direct Access
                OutlinedButton(
                    onClick = { onOpenOverlay(ActiveOverlay.RADIO_AI) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("menu_radio_ai_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DeepGlacier.copy(alpha = 0.82f),
                        contentColor = EmberOrange
                    ),
                    border = BorderStroke(1.dp, EmberOrange.copy(alpha = 0.65f))
                ) {
                    Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (lang == AppLanguage.NEPALI) "रेडियो एआई सहायक (HIGH THINKING)" else "EXPEDITION RADIO AI",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MenuSecondaryButton(
                        text = LocalizedText.menuLoadLabel(lang),
                        icon = Icons.Default.FolderOpen,
                        modifier = Modifier.weight(1f).testTag("menu_load_button"),
                        onClick = { onOpenOverlay(ActiveOverlay.SAVE_LOAD) }
                    )
                    MenuSecondaryButton(
                        text = LocalizedText.menuSettingsLabel(lang),
                        icon = Icons.Default.Settings,
                        modifier = Modifier.weight(1f).testTag("menu_settings_button"),
                        onClick = { onOpenOverlay(ActiveOverlay.SETTINGS) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MenuSecondaryButton(
                        text = LocalizedText.menuHelpLabel(lang),
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        modifier = Modifier.weight(1f).testTag("menu_help_button"),
                        onClick = { onOpenOverlay(ActiveOverlay.HOW_TO_PLAY) }
                    )
                    MenuSecondaryButton(
                        text = "${LocalizedText.menuEndingsLabel(lang)} (${uiState.unlockedEndings.size}/4)",
                        icon = Icons.Default.Bookmark,
                        modifier = Modifier.weight(1f).testTag("menu_endings_button"),
                        onClick = { onOpenOverlay(ActiveOverlay.ENDINGS_ARCHIVE) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MenuSecondaryButton(
                        text = LocalizedText.menuCreditsLabel(lang),
                        icon = Icons.Default.Info,
                        modifier = Modifier.weight(1f).testTag("menu_credits_button"),
                        onClick = { onOpenOverlay(ActiveOverlay.CREDITS) }
                    )
                    MenuSecondaryButton(
                        text = LocalizedText.menuExitLabel(lang),
                        icon = Icons.Default.Close,
                        modifier = Modifier.weight(1f).testTag("menu_exit_button"),
                        onClick = onExitApp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MenuSecondaryButton(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 10.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = DeepGlacier.copy(alpha = 0.78f),
            contentColor = ColdMist
        ),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}
