package com.example.ui

import android.opengl.GLSurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Cabin
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.VoicePlaybackState
import com.example.engine.YetiGlRenderer
import com.example.game.ActiveOverlay
import com.example.game.AppLanguage
import com.example.game.BlizzardPhase
import com.example.game.CameraMode
import com.example.game.GameUiState
import com.example.game.GameViewModel
import com.example.game.InteractableKind
import com.example.game.ItemType
import com.example.game.LocalizedText
import com.example.game.TrailTutorialStep
import com.example.game.WorldData
import com.example.game.YetiState
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.ColdMist
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepGlacier
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.FearViolet
import com.example.ui.theme.HypothermiaBlue
import com.example.ui.theme.IceAccent
import com.example.ui.theme.MutedSteel
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.SnowWhite
import com.example.ui.theme.VitalEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun GameplayScreen(
    uiState: GameUiState,
    gameViewModel: GameViewModel
) {
    val lang = uiState.settings.language
    val voiceState by gameViewModel.voicePlaybackState.collectAsStateWithLifecycle()
    val glViewHolder = remember { arrayOfNulls<GLSurfaceView>(1) }

    // Smoothly draggable Top Guidance Pill & Expandable Weather Radar Popover state
    var guidanceExpanded by remember { mutableStateOf(false) }
    var weatherRadarExpanded by remember { mutableStateOf(false) }
    var guideTargetX by remember { mutableFloatStateOf(0f) }
    var guideTargetY by remember { mutableFloatStateOf(0f) }
    val guideOffsetX by animateFloatAsState(
        targetValue = guideTargetX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "guideDragX"
    )
    val guideOffsetY by animateFloatAsState(
        targetValue = guideTargetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "guideDragY"
    )

    // Smoothly draggable Survival Vitals Overlay state
    var vitalsTargetX by remember { mutableFloatStateOf(0f) }
    var vitalsTargetY by remember { mutableFloatStateOf(0f) }
    val vitalsOffsetX by animateFloatAsState(
        targetValue = vitalsTargetX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "vitalsDragX"
    )
    val vitalsOffsetY by animateFloatAsState(
        targetValue = vitalsTargetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "vitalsDragY"
    )

    DisposableEffect(Unit) {
        onDispose {
            glViewHolder[0]?.onPause()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .onPreviewKeyEvent { event ->
                val pressed = event.type == KeyEventType.KeyDown
                val released = event.type == KeyEventType.KeyUp
                when (event.key) {
                    Key.W, Key.DirectionUp -> {
                        if (pressed) gameViewModel.moveForwardInput = 1f
                        else if (released && gameViewModel.moveForwardInput > 0f) gameViewModel.moveForwardInput = 0f
                        true
                    }
                    Key.S, Key.DirectionDown -> {
                        if (pressed) gameViewModel.moveForwardInput = -1f
                        else if (released && gameViewModel.moveForwardInput < 0f) gameViewModel.moveForwardInput = 0f
                        true
                    }
                    Key.A, Key.DirectionLeft -> {
                        if (pressed) gameViewModel.moveStrafeInput = -1f
                        else if (released && gameViewModel.moveStrafeInput < 0f) gameViewModel.moveStrafeInput = 0f
                        true
                    }
                    Key.D, Key.DirectionRight -> {
                        if (pressed) gameViewModel.moveStrafeInput = 1f
                        else if (released && gameViewModel.moveStrafeInput > 0f) gameViewModel.moveStrafeInput = 0f
                        true
                    }
                    Key.ShiftLeft, Key.ShiftRight -> {
                        if (pressed) gameViewModel.sprintHeld = true
                        else if (released) gameViewModel.sprintHeld = false
                        true
                    }
                    Key.CtrlLeft, Key.CtrlRight -> {
                        if (pressed) gameViewModel.toggleCrouch()
                        true
                    }
                    Key.Spacebar -> {
                        if (pressed) gameViewModel.requestJump()
                        true
                    }
                    Key.E -> {
                        if (pressed) gameViewModel.interactWithNearby()
                        true
                    }
                    Key.F -> {
                        if (pressed) gameViewModel.toggleFlashlight()
                        true
                    }
                    Key.V -> {
                        if (pressed) gameViewModel.cycleCameraMode()
                        true
                    }
                    Key.G -> {
                        if (pressed) gameViewModel.speakCurrentGuidance(force = true)
                        true
                    }
                    Key.R -> {
                        if (pressed) gameViewModel.rechargeFlashlightQuick()
                        true
                    }
                    Key.Q -> {
                        if (pressed) gameViewModel.igniteEmergencyFlare()
                        true
                    }
                    Key.X -> {
                        if (pressed) gameViewModel.useIceAxe()
                        true
                    }
                    Key.Tab, Key.I -> {
                        if (pressed) gameViewModel.openOverlay(ActiveOverlay.INVENTORY)
                        true
                    }
                    Key.M -> {
                        if (pressed) gameViewModel.openOverlay(ActiveOverlay.MAP)
                        true
                    }
                    Key.Escape -> {
                        if (pressed) gameViewModel.openOverlay(ActiveOverlay.PAUSE)
                        true
                    }
                    else -> false
                }
            }
    ) {
        val density = LocalDensity.current
        val maxGuideDragX = with(density) { (maxWidth * 0.34f).toPx().coerceAtLeast(40f) }
        val maxGuideDragUp = with(density) { 44.dp.toPx() }
        val maxGuideDragDown = with(density) { (maxHeight * 0.62f).toPx().coerceAtLeast(180f) }
        val maxVitalsDragRight = with(density) { (maxWidth - 170.dp).toPx().coerceAtLeast(60f) }
        val maxVitalsDragDown = with(density) { (maxHeight - 160.dp).toPx().coerceAtLeast(120f) }

        // 1. FULL-BLEED REAL-TIME 3D WORLD SURFACE
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(YetiGlRenderer(gameViewModel.renderStateRef))
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewHolder[0] = this
                }
            },
            update = { view ->
                view.renderMode = if (uiState.isPaused) {
                    GLSurfaceView.RENDERMODE_WHEN_DIRTY
                } else {
                    GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. RIGHT-SIDE DRAG-TO-LOOK CAMERA SURFACE
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.64f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        gameViewModel.applyLookDelta(dragAmount.x, dragAmount.y)
                    }
                }
        )

        // 3. SUBTLE SURVIVAL SCREEN VIGNETTES, DYNAMIC ICE FROST, COLD BREATH, FLARE FLASH & AMBUSH CUE
        val fearAlpha = ((uiState.fearLevel - 28f) / 72f).coerceIn(0f, 0.55f)
        val coldSeverity = ((36.4f - uiState.bodyTempC) / 3.8f).coerceIn(0f, 1f)
        val blizzardChill = if (uiState.currentArea.isOutdoor) {
            val phaseBoost = when (uiState.weatherPhase) {
                BlizzardPhase.WHITEOUT -> 0.28f
                BlizzardPhase.WARNING -> 0.14f
                BlizzardPhase.APPROACHING -> 0.07f
                BlizzardPhase.SUBSIDING -> 0.08f
                BlizzardPhase.CLEAR -> 0f
            }
            (uiState.whiteoutIntensity * 0.52f + phaseBoost).coerceIn(0f, 0.78f)
        } else {
            0f
        }
        val rawFrostCreep = (coldSeverity * (1f + blizzardChill * 0.55f) + blizzardChill * 0.42f).coerceIn(0f, 1f)
        val teaFrostMult = if (uiState.warmTeaBuffSec > 0f) 0.55f else 1.0f
        val targetFrostCreep = when {
            uiState.insideTent -> rawFrostCreep * 0.14f
            uiState.isNearFire -> rawFrostCreep * 0.28f
            else -> rawFrostCreep * teaFrostMult
        }
        val hypoxiaAlpha = ((28f - uiState.oxygen) / 28f).coerceIn(0f, 0.40f)
        if (fearAlpha > 0.02f || hypoxiaAlpha > 0.02f || uiState.damageFlashAlpha > 0.02f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val edgeColor = when {
                    uiState.damageFlashAlpha > 0.05f -> BloodCrimson.copy(alpha = uiState.damageFlashAlpha * 0.60f)
                    fearAlpha >= hypoxiaAlpha -> FearViolet.copy(alpha = fearAlpha * 0.45f)
                    else -> DeepGlacier.copy(alpha = hypoxiaAlpha * 0.65f)
                }
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, edgeColor),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = maxOf(size.width, size.height) * 0.72f
                    )
                )
            }
        }
        if ((targetFrostCreep > 0.03f || hypoxiaAlpha > 0.10f) && !uiState.isInCollapseCinematic) {
            DynamicFrostAndBreathOverlay(
                frostCreep = targetFrostCreep,
                coldSeverity = coldSeverity,
                blizzardIntensity = if (uiState.currentArea.isOutdoor && !uiState.insideTent) uiState.whiteoutIntensity else 0f,
                hypoxiaSeverity = hypoxiaAlpha,
                isNearFire = uiState.isNearFire || uiState.insideTent
            )
        }
        if (uiState.flareFlashAlpha > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFD8C8).copy(alpha = uiState.flareFlashAlpha * 0.65f),
                            BloodCrimson.copy(alpha = uiState.flareFlashAlpha * 0.38f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.52f),
                        radius = maxOf(size.width, size.height) * 0.78f
                    )
                )
            }
        }
        if (uiState.iceAxeSwingFlashAlpha > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE0FAFF).copy(alpha = uiState.iceAxeSwingFlashAlpha * 0.42f),
                            IceAccent.copy(alpha = uiState.iceAxeSwingFlashAlpha * 0.24f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.48f),
                        radius = maxOf(size.width, size.height) * 0.70f
                    )
                )
            }
        }
        if (uiState.currentArea.isOutdoor && uiState.whiteoutIntensity > 0.22f && !uiState.isInCollapseCinematic) {
            val hazeAlpha = ((uiState.whiteoutIntensity - 0.22f) / 0.78f).coerceIn(0f, 1f) * 0.32f
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFE8F4FF).copy(alpha = hazeAlpha * 1.15f),
                            Color(0xFFD6E9FA).copy(alpha = hazeAlpha * 0.55f),
                            Color(0xFFEAF6FF).copy(alpha = hazeAlpha * 0.90f)
                        )
                    )
                )
            }
        }
        if (uiState.ambushWarningLevel > 0.12f && !uiState.isInCollapseCinematic) {
            DirectionalAmbushCueOverlay(
                relativeAngleDeg = uiState.yetiRelativeAngleDeg,
                intensity = uiState.ambushWarningLevel,
                isChasing = uiState.yetiState == YetiState.CHASING || uiState.yetiState == YetiState.ATTACKING
            )
        }
        if (uiState.blackoutAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianNight.copy(alpha = uiState.blackoutAlpha))
            )
        }

        // 4. MINIMAL CENTER DOT RETICLE (hidden in Face View)
        if (uiState.cameraMode != CameraMode.THIRD_PERSON_FACE) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(if (uiState.nearbyPrompt != null) 7.dp else 4.dp)
                    .clip(CircleShape)
                    .background(
                        if (uiState.nearbyPrompt != null) EmberOrange else SnowWhite.copy(alpha = 0.50f)
                    )
            )
        }

        // 5. CLEAN, COMPACT SEMI-TRANSPARENT PERIMETER HUD
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            // --- TOP-CENTER: Minimal Compass Waypoint Pill ---
            val dirLabel = LocalizedText.directionChip(uiState.waypointRelativeAngleDeg, lang)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .height(48.dp)
                    .clickable {
                        if (voiceState is VoicePlaybackState.Playing || voiceState is VoicePlaybackState.Generating) {
                            gameViewModel.stopVoicePlayback()
                        } else {
                            gameViewModel.speakCurrentGuidance(force = true)
                        }
                    }
                    .testTag("hud_compass_waypoint"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = ObsidianNight.copy(alpha = 0.56f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.75.dp, IceAccent.copy(alpha = 0.32f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = "Direction $dirLabel",
                            tint = EmberOrange,
                            modifier = Modifier
                                .size(13.dp)
                                .rotate(uiState.waypointRelativeAngleDeg)
                        )
                        Text(
                            text = "$dirLabel • ${uiState.waypointDistanceM}m",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = SnowWhite,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            // --- TOP-RIGHT: Bilingual Toggle (EN / ने) + Pause ---
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MinimalGlassTextButton(
                    text = lang.shortLabel,
                    contentDescription = "Switch Language English / Nepali",
                    tint = IceAccent,
                    tag = "hud_language_button",
                    onClick = { gameViewModel.toggleLanguage() }
                )
                MinimalGlassIconButton(
                    icon = Icons.Default.Pause,
                    contentDescription = "Pause",
                    tint = SnowWhite,
                    tag = "hud_pause_button",
                    onClick = { gameViewModel.openOverlay(ActiveOverlay.PAUSE) }
                )
            }

            // --- TOP-LEFT UNDER VITALS: Sleek 68dp Corner Mini-Map Radar + Urgent Chip ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 56.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MiniMapRadar(
                    uiState = uiState,
                    onClick = { gameViewModel.openOverlay(ActiveOverlay.MAP) }
                )
                if (uiState.yetiState == YetiState.STUNNED) {
                    MiniStatusChip(
                        icon = Icons.Default.Flare,
                        text = LocalizedText.ambushBadge(YetiState.STUNNED, lang),
                        bg = EmberOrange.copy(alpha = 0.88f),
                        fg = ObsidianNight
                    )
                } else if (uiState.yetiTrackingFootprints && uiState.yetiState == YetiState.STALKING) {
                    MiniStatusChip(
                        icon = Icons.Default.Warning,
                        text = LocalizedText.yetiTrackingChip(lang),
                        bg = FearViolet.copy(alpha = 0.90f),
                        fg = SnowWhite
                    )
                } else if (uiState.yetiState == YetiState.CHASING || uiState.yetiState == YetiState.ATTACKING || uiState.yetiDistance < 24f) {
                    MiniStatusChip(
                        icon = Icons.Default.Warning,
                        text = LocalizedText.ambushBadge(uiState.yetiState, lang),
                        bg = BloodCrimson.copy(alpha = 0.88f),
                        fg = SnowWhite
                    )
                } else if (uiState.insideTent) {
                    MiniStatusChip(
                        icon = Icons.Default.Cabin,
                        text = LocalizedText.insideTentChip(lang),
                        bg = EmberOrange.copy(alpha = 0.88f),
                        fg = ObsidianNight
                    )
                } else if (uiState.warmTeaBuffSec > 1f) {
                    MiniStatusChip(
                        icon = Icons.Default.LocalCafe,
                        text = LocalizedText.warmTeaChip(uiState.warmTeaBuffSec.roundToInt(), lang),
                        bg = ObsidianNight.copy(alpha = 0.78f),
                        fg = EmberOrange
                    )
                } else if (uiState.isHiding) {
                    MiniStatusChip(
                        icon = Icons.Default.VisibilityOff,
                        text = if (!uiState.flashlightOn) {
                            if (lang == AppLanguage.NEPALI) "सुरक्षित" else "HIDDEN"
                        } else {
                            if (lang == AppLanguage.NEPALI) "टर्च बन्द!" else "LIGHT OFF"
                        },
                        bg = ObsidianNight.copy(alpha = 0.72f),
                        fg = if (!uiState.flashlightOn) VitalEmerald else EmberOrange
                    )
                } else if (uiState.isNearFire) {
                    MiniStatusChip(
                        icon = Icons.Default.LocalFireDepartment,
                        text = if (lang == AppLanguage.NEPALI) "न्यानो" else "WARM",
                        bg = ObsidianNight.copy(alpha = 0.72f),
                        fg = EmberOrange
                    )
                } else if (uiState.bodyTempC < 34.4f) {
                    MiniStatusChip(
                        icon = Icons.Default.Thermostat,
                        text = LocalizedText.freezingChip(lang),
                        bg = HypothermiaBlue.copy(alpha = 0.84f),
                        fg = ObsidianNight
                    )
                } else if (uiState.weatherPhase == BlizzardPhase.WHITEOUT && uiState.currentArea.isOutdoor) {
                    MiniStatusChip(
                        icon = Icons.Default.AcUnit,
                        text = LocalizedText.whiteoutChip(lang),
                        bg = Color(0xFFE2F4FF).copy(alpha = 0.90f),
                        fg = ObsidianNight
                    )
                } else if (uiState.weatherPhase == BlizzardPhase.WARNING) {
                    MiniStatusChip(
                        icon = Icons.Default.AcUnit,
                        text = LocalizedText.stormWarnChip(uiState.blizzardEtaSec, lang),
                        bg = EmberOrange.copy(alpha = 0.88f),
                        fg = ObsidianNight
                    )
                }
            }

            // --- TOP-CENTER HAZARD ALERTS (Avalanche / Thin Cracking Ice) & GUIDED TRAIL TUTORIAL ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 54.dp)
                    .widthIn(max = 310.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if ((uiState.avalancheWarningSec > 0.1f || uiState.avalancheActiveIntensity > 0.2f) && !uiState.isInCollapseCinematic) {
                    val isActiveAv = uiState.avalancheActiveIntensity > 0.22f
                    Surface(
                        color = if (isActiveAv) BloodCrimson.copy(alpha = 0.90f) else EmberOrange.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SnowWhite.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("hazard_avalanche_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = "Avalanche Hazard",
                                tint = if (isActiveAv) SnowWhite else ObsidianNight,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isActiveAv) {
                                    LocalizedText.avalancheActiveBanner(lang)
                                } else {
                                    LocalizedText.avalancheWarnBanner(uiState.avalancheWarningSec.roundToInt().coerceAtLeast(1), lang)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isActiveAv) SnowWhite else ObsidianNight,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else if (uiState.thinIceStress > 0.14f && !uiState.isInCollapseCinematic) {
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.84f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (uiState.thinIceStress > 0.65f) DangerRed else IceAccent
                        ),
                        modifier = Modifier.testTag("hazard_thin_ice_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = LocalizedText.thinIceWarnBanner(lang),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.thinIceStress > 0.65f) DangerRed else IceAccent,
                                textAlign = TextAlign.Center
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .background(Color.White.copy(alpha = 0.15f), RoundedCornerShape(3.dp))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(uiState.thinIceStress.coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .background(
                                            if (uiState.thinIceStress > 0.65f) DangerRed else IceAccent,
                                            RoundedCornerShape(3.dp)
                                        )
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = !uiState.tutorialDismissed &&
                        uiState.tutorialStep != TrailTutorialStep.COMPLETED &&
                        !uiState.isInCollapseCinematic &&
                        uiState.avalancheWarningSec <= 0.1f &&
                        uiState.avalancheActiveIntensity <= 0.2f,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    GuidedTrailTutorialCard(
                        step = uiState.tutorialStep,
                        lang = lang,
                        onSkip = { gameViewModel.dismissTutorial() }
                    )
                }
            }

            // --- RIGHT-EDGE UTILITY RAIL: Studio Voice Briefing, Backpack, Expedition Radio AI ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 50.dp),
                horizontalAlignment = Alignment.End
            ) {
                val isVoiceActive = voiceState is VoicePlaybackState.Playing || voiceState is VoicePlaybackState.Generating
                IconButton(
                    onClick = {
                        if (isVoiceActive) {
                            gameViewModel.stopVoicePlayback()
                        } else {
                            gameViewModel.speakCurrentGuidance(force = true)
                        }
                    },
                    modifier = Modifier.testTag("hud_voice_guide_button")
                ) {
                    Surface(
                        color = if (isVoiceActive) VitalEmerald.copy(alpha = 0.25f) else ObsidianNight.copy(alpha = 0.56f),
                        shape = CircleShape,
                        border = BorderStroke(
                            0.75.dp,
                            if (isVoiceActive) VitalEmerald else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when (voiceState) {
                                is VoicePlaybackState.Generating -> CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 1.8.dp,
                                    color = IceAccent
                                )
                                is VoicePlaybackState.Playing -> Icon(
                                    imageVector = Icons.Default.StopCircle,
                                    contentDescription = "Stop Voice Briefing",
                                    tint = VitalEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                else -> Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = "Play Studio Voice Guidance",
                                    tint = VitalEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                MinimalGlassIconButton(
                    icon = Icons.Default.Backpack,
                    contentDescription = "Inventory",
                    tint = SnowWhite,
                    tag = "hud_inventory_button",
                    onClick = { gameViewModel.openOverlay(ActiveOverlay.INVENTORY) }
                )
                MinimalGlassIconButton(
                    icon = Icons.Default.Psychology,
                    contentDescription = "Expedition Radio AI",
                    tint = EmberOrange,
                    tag = "hud_radio_ai_button",
                    onClick = { gameViewModel.openOverlay(ActiveOverlay.RADIO_AI) }
                )
            }

            // --- BOTTOM-LEFT: Sleek Minimal Analog Joystick ---
            if (!uiState.isInCollapseCinematic) {
                VirtualJoystick(
                    onVectorChange = { x, y ->
                        gameViewModel.moveStrafeInput = x
                        gameViewModel.moveForwardInput = y
                    },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 6.dp)
                        .testTag("hud_joystick")
                )
            }

            // --- BOTTOM-CENTER: Toast, Contextual Interact & Adaptive Quick-Use Survival Belt ---
            val isWideBeltSpace = this@BoxWithConstraints.maxWidth >= 540.dp
            val interactBottomPad = if (isWideBeltSpace) 74.dp else 170.dp
            val beltBottomPad = if (isWideBeltSpace) 8.dp else 116.dp

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = interactBottomPad),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(visible = uiState.toastMessage != null, enter = fadeIn(), exit = fadeOut()) {
                    uiState.toastMessage?.let { msg ->
                        Surface(
                            color = ObsidianNight.copy(alpha = 0.78f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.75.dp, EmberOrange.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmberOrange,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = weatherRadarExpanded && !uiState.isInCollapseCinematic,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    WeatherForecastDetailCard(
                        uiState = uiState,
                        lang = lang,
                        onDismiss = { weatherRadarExpanded = false }
                    )
                }

                if (uiState.canBrewTea && !uiState.isInCollapseCinematic) {
                    Button(
                        onClick = { gameViewModel.brewSherpaTea() },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("brew_tea_button"),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFFB74D),
                            contentColor = ObsidianNight
                        )
                    ) {
                        Icon(Icons.Default.LocalCafe, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = LocalizedText.brewTeaAction(lang),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (uiState.nearbyPrompt != null && !uiState.isInCollapseCinematic) {
                    Button(
                        onClick = { gameViewModel.interactWithNearby() },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hud_interact_button"),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmberOrange,
                            contentColor = ObsidianNight
                        )
                    ) {
                        Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = uiState.nearbyPrompt,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!uiState.isInCollapseCinematic) {
                QuickUseSurvivalBelt(
                    uiState = uiState,
                    lang = lang,
                    radarExpanded = weatherRadarExpanded,
                    onToggleWeatherRadar = {
                        weatherRadarExpanded = !weatherRadarExpanded
                        gameViewModel.markTutorialRadarInspected()
                    },
                    onToggleTent = { gameViewModel.toggleBivouacTent() },
                    onDrinkOrBrewTea = { gameViewModel.drinkWarmTea() },
                    onUseIceAxe = { gameViewModel.useIceAxe() },
                    onIgniteFlare = { gameViewModel.igniteEmergencyFlare() },
                    onUseOxygen = { gameViewModel.useOxygenQuick() },
                    onUseMedkit = { gameViewModel.useBestMedkitQuick() },
                    onUseBattery = { gameViewModel.rechargeFlashlightQuick() },
                    onThrowStone = { gameViewModel.throwDistractionStone() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = beltBottomPad)
                )
            }

            // --- BOTTOM-RIGHT: Sleek Minimal Circular Movement & Camera Cluster ---
            if (!uiState.isInCollapseCinematic) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 2.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        MinimalActionButton(
                            label = LocalizedText.cameraShort(uiState.cameraMode, lang),
                            icon = cameraModeIcon(uiState.cameraMode),
                            active = uiState.cameraMode != CameraMode.FIRST_PERSON,
                            activeColor = IceAccent,
                            tag = "hud_camera_mode_button",
                            onClick = { gameViewModel.cycleCameraMode() }
                        )
                        MinimalActionButton(
                            label = LocalizedText.hudLight(lang),
                            icon = if (uiState.flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            active = uiState.flashlightOn,
                            activeColor = EmberOrange,
                            tag = "hud_flashlight_button",
                            onClick = { gameViewModel.toggleFlashlight() }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        MinimalActionButton(
                            label = LocalizedText.hudSprint(lang),
                            icon = Icons.Default.DirectionsRun,
                            active = uiState.isSprinting || gameViewModel.sprintHeld,
                            activeColor = IceAccent,
                            tag = "hud_sprint_button",
                            onClick = { gameViewModel.sprintHeld = !gameViewModel.sprintHeld }
                        )
                        MinimalActionButton(
                            label = LocalizedText.hudCrouch(lang),
                            icon = Icons.Default.KeyboardArrowDown,
                            active = uiState.isCrouching,
                            activeColor = VitalEmerald,
                            tag = "hud_crouch_button",
                            onClick = { gameViewModel.toggleCrouch() }
                        )
                        MinimalActionButton(
                            label = LocalizedText.hudJump(lang),
                            icon = Icons.Default.KeyboardArrowUp,
                            active = false,
                            activeColor = IceAccent,
                            tag = "hud_jump_button",
                            onClick = { gameViewModel.requestJump() }
                        )
                    }
                }
            }

            // --- DRAGGABLE SURVIVAL VITALS OVERLAY (Top-Left default, drag smoothly anywhere!) ---
            Surface(
                color = ObsidianNight.copy(alpha = 0.56f),
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(
                    0.75.dp,
                    Brush.horizontalGradient(
                        listOf(IceAccent.copy(alpha = 0.28f), Color.White.copy(alpha = 0.10f))
                    )
                ),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .width(152.dp)
                    .offset { IntOffset(vitalsOffsetX.roundToInt(), vitalsOffsetY.roundToInt()) }
                    .pointerInput(maxVitalsDragRight, maxVitalsDragDown) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            vitalsTargetX = (vitalsTargetX + dragAmount.x).coerceIn(0f, maxVitalsDragRight)
                            vitalsTargetY = (vitalsTargetY + dragAmount.y).coerceIn(0f, maxVitalsDragDown)
                        }
                    }
                    .testTag("hud_vitals_panel")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DragIndicator,
                        contentDescription = "Drag survival vitals panel",
                        tint = MutedSteel.copy(alpha = 0.7f),
                        modifier = Modifier.size(12.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            MicroBar("HP", uiState.health / 100f, if (uiState.health < 35f) DangerRed else VitalEmerald, Modifier.weight(1f))
                            MicroBar("O₂", uiState.oxygen / 100f, if (uiState.oxygen < 30f) DangerRed else ColdMist, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MicroBar("ST", uiState.stamina / 100f, IceAccent, Modifier.weight(1f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Thermostat,
                                    contentDescription = "Body Temperature",
                                    tint = if (uiState.isNearFire) EmberOrange else if (uiState.bodyTempC < 34.4f) HypothermiaBlue else ColdMist,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "${"%.0f".format(uiState.bodyTempC)}°",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = if (uiState.isNearFire) EmberOrange else if (uiState.bodyTempC < 34.4f) HypothermiaBlue else ColdMist
                                )
                            }
                            Text(
                                text = if (uiState.hasFlashlight) "${uiState.flashlightBattery.toInt()}%" else "--",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = if (uiState.flashlightBattery < 20f) DangerRed else EmberOrange
                            )
                        }
                    }
                }
            }
        }

        // 6. RAZOR-SLIM DRAGGABLE TOP GUIDANCE & LIVE STUDIO VOICE PILL
        val banner = uiState.cinematicBanner
        val subtitle = if (uiState.settings.subtitlesEnabled) uiState.subtitleText else null
        val compactHeadline = banner?.title ?: LocalizedText.areaTitle(uiState.currentArea, lang)
        val detailBody = banner?.subtitle ?: subtitle ?: LocalizedText.missionObjective(uiState.currentMission, lang)
        val voicePillActive = voiceState is VoicePlaybackState.Playing || voiceState is VoicePlaybackState.Generating

        Surface(
            color = ObsidianNight.copy(alpha = 0.60f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                0.75.dp,
                when {
                    voiceState is VoicePlaybackState.Playing -> VitalEmerald.copy(alpha = 0.65f)
                    banner != null -> EmberOrange.copy(alpha = 0.65f)
                    else -> IceAccent.copy(alpha = 0.28f)
                }
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 52.dp)
                .widthIn(min = 176.dp, max = 244.dp)
                .offset { IntOffset(guideOffsetX.roundToInt(), guideOffsetY.roundToInt()) }
                .pointerInput(maxGuideDragX, maxGuideDragUp, maxGuideDragDown) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        guideTargetX = (guideTargetX + dragAmount.x).coerceIn(-maxGuideDragX, maxGuideDragX)
                        guideTargetY = (guideTargetY + dragAmount.y).coerceIn(-maxGuideDragUp, maxGuideDragDown)
                    }
                }
                .testTag("hud_draggable_guidance_card")
        ) {
            Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = voicePillActive) { gameViewModel.stopVoicePlayback() }
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragIndicator,
                            contentDescription = "Drag guidance pill",
                            tint = MutedSteel,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        if (voiceState is VoicePlaybackState.Generating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                strokeWidth = 1.6.dp,
                                color = IceAccent
                            )
                            Spacer(Modifier.width(5.dp))
                        } else if (voiceState is VoicePlaybackState.Playing) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Base Camp speaking",
                                tint = VitalEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = when (voiceState) {
                                is VoicePlaybackState.Generating -> LocalizedText.voiceGeneratingLabel(lang)
                                is VoicePlaybackState.Playing -> LocalizedText.voicePlayingLabel(lang)
                                else -> if (guidanceExpanded) compactHeadline else (subtitle ?: compactHeadline)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = when {
                                voiceState is VoicePlaybackState.Playing -> VitalEmerald
                                voiceState is VoicePlaybackState.Generating -> IceAccent
                                banner != null -> EmberOrange
                                else -> SnowWhite.copy(alpha = 0.92f)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { guidanceExpanded = !guidanceExpanded },
                        modifier = Modifier.testTag("hud_card_expand_toggle")
                    ) {
                        Icon(
                            imageVector = if (guidanceExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (guidanceExpanded) "Collapse" else "Expand",
                            tint = IceAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (guidanceExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 2.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = detailBody,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                            color = ColdMist,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { gameViewModel.toggleVoiceGuide() },
                            modifier = Modifier.testTag("hud_card_voice_toggle")
                        ) {
                            Icon(
                                imageVector = if (uiState.settings.voiceGuideEnabled) {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                },
                                contentDescription = "Toggle studio voice guidance",
                                tint = if (uiState.settings.voiceGuideEnabled) VitalEmerald else MutedSteel,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMapRadar(
    uiState: GameUiState,
    onClick: () -> Unit
) {
    Surface(
        color = ObsidianNight.copy(alpha = 0.56f),
        shape = CircleShape,
        border = BorderStroke(0.9.dp, IceAccent.copy(alpha = 0.34f)),
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("hud_minimap_radar")
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = size.minDimension / 2f
            val radarRangeMeters = 42f
            val scale = radius / radarRangeMeters
            val yawRad = uiState.playerYawDeg * PI.toFloat() / 180f

            drawCircle(IceAccent.copy(alpha = 0.14f), radius * 0.55f, Offset(cx, cy), style = Stroke(1f))
            drawLine(Color.White.copy(alpha = 0.10f), Offset(cx, 2f), Offset(cx, size.height - 2f), 1f)
            drawLine(Color.White.copy(alpha = 0.10f), Offset(2f, cy), Offset(size.width - 2f, cy), 1f)

            fun worldToRadar(wx: Float, wz: Float): Offset {
                val dx = wx - uiState.playerX
                val dz = wz - uiState.playerZ
                val right = dx * cos(yawRad) + dz * sin(yawRad)
                val forward = dx * sin(yawRad) - dz * cos(yawRad)
                val rx = right * scale
                val ry = -forward * scale
                val dist = sqrt(rx * rx + ry * ry)
                val maxR = radius - 4f
                return if (dist > maxR) {
                    Offset(cx + rx / dist * maxR, cy + ry / dist * maxR)
                } else {
                    Offset(cx + rx, cy + ry)
                }
            }

            for (obj in WorldData.interactables) {
                if (obj.id in uiState.collectedInteractables) continue
                if (obj.kind == InteractableKind.PICKUP_ITEM || obj.kind == InteractableKind.CAMPFIRE) {
                    val d = WorldData.dist2D(uiState.playerX, uiState.playerZ, obj.x, obj.z)
                    if (d <= radarRangeMeters) {
                        val pt = worldToRadar(obj.x, obj.z)
                        val c = if (obj.kind == InteractableKind.CAMPFIRE) EmberOrange else IceAccent
                        drawCircle(c.copy(alpha = 0.85f), 2.6f, pt)
                    }
                }
            }

            val wpAngleRad = uiState.waypointRelativeAngleDeg * PI.toFloat() / 180f
            val wpDistPx = (uiState.waypointDistanceM * scale).coerceAtMost(radius - 4f)
            val wpPos = Offset(
                cx + sin(wpAngleRad) * wpDistPx,
                cy - cos(wpAngleRad) * wpDistPx
            )
            drawCircle(EmberOrange, 4.0f, wpPos)
            drawCircle(SnowWhite, 1.7f, wpPos)

            if (uiState.yetiDistance < 46f) {
                val yetiPos = worldToRadar(uiState.yetiX, uiState.yetiZ)
                drawCircle(DangerRed.copy(alpha = 0.35f), 7f, yetiPos)
                drawCircle(DangerRed, 3.8f, yetiPos)
            }

            val arrow = Path().apply {
                moveTo(cx, cy - 6f)
                lineTo(cx - 4.2f, cy + 4.5f)
                lineTo(cx, cy + 2f)
                lineTo(cx + 4.2f, cy + 4.5f)
                close()
            }
            drawPath(arrow, color = SnowWhite)
        }
    }
}

@Composable
private fun MicroBar(
    label: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = MutedSteel
        )
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = color,
            trackColor = Color.White.copy(alpha = 0.14f)
        )
    }
}

@Composable
private fun MiniStatusChip(
    icon: ImageVector,
    text: String,
    bg: Color,
    fg: Color
) {
    Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(11.dp))
            Text(text, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = fg, fontWeight = FontWeight.Bold)
        }
    }
}

private fun cameraModeIcon(mode: CameraMode): ImageVector = when (mode) {
    CameraMode.FIRST_PERSON -> Icons.Default.Videocam
    CameraMode.THIRD_PERSON_BACK -> Icons.Default.Person
    CameraMode.THIRD_PERSON_FACE -> Icons.Default.Face
}

@Composable
private fun MinimalGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Surface(
            color = ObsidianNight.copy(alpha = 0.56f),
            shape = CircleShape,
            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun MinimalGlassTextButton(
    text: String,
    contentDescription: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Surface(
            color = ObsidianNight.copy(alpha = 0.56f),
            shape = CircleShape,
            border = BorderStroke(0.75.dp, tint.copy(alpha = 0.45f)),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
            }
        }
    }
}

@Composable
private fun MinimalActionButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = if (active) activeColor.copy(alpha = 0.28f) else ObsidianNight.copy(alpha = 0.56f),
            shape = CircleShape,
            border = BorderStroke(1.dp, if (active) activeColor else Color.White.copy(alpha = 0.18f)),
            modifier = Modifier.size(42.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) activeColor else SnowWhite,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = if (active) activeColor else ColdMist,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    onVectorChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadiusPx = 96f

    Box(
        modifier = modifier
            .size(108.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onVectorChange(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onVectorChange(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knobOffset + dragAmount
                        val len = sqrt(raw.x * raw.x + raw.y * raw.y)
                        val clamped = if (len > maxRadiusPx) {
                            Offset(raw.x / len * maxRadiusPx, raw.y / len * maxRadiusPx)
                        } else raw
                        knobOffset = clamped
                        onVectorChange(clamped.x / maxRadiusPx, -clamped.y / maxRadiusPx)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.44f
            drawCircle(color = ObsidianNight.copy(alpha = 0.34f), radius = radius, center = center)
            drawCircle(color = Color.White.copy(alpha = 0.22f), radius = radius, center = center, style = Stroke(width = 2.5f))
            val knobCenter = Offset(
                center.x + (knobOffset.x / maxRadiusPx) * (radius * 0.65f),
                center.y + (knobOffset.y / maxRadiusPx) * (radius * 0.65f)
            )
            drawCircle(color = IceAccent.copy(alpha = 0.72f), radius = radius * 0.36f, center = knobCenter)
            drawCircle(color = SnowWhite.copy(alpha = 0.88f), radius = radius * 0.14f, center = knobCenter)
        }
    }
}

@Composable
private fun DirectionalAmbushCueOverlay(
    relativeAngleDeg: Float,
    intensity: Float,
    isChasing: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val arcRadius = minOf(size.width, size.height) * 0.38f
        val sweep = if (isChasing) 74f else 56f
        val centerDeg = relativeAngleDeg - 90f
        val startDeg = centerDeg - sweep / 2f
        val cueColor = if (isChasing) DangerRed else EmberOrange

        // Soft directional edge glow toward the approaching Yeti
        val rad = relativeAngleDeg * PI.toFloat() / 180f
        val edgePt = Offset(
            (cx + sin(rad) * size.width * 0.48f).coerceIn(0f, size.width),
            (cy - cos(rad) * size.height * 0.48f).coerceIn(0f, size.height)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cueColor.copy(alpha = (intensity * 0.46f).coerceIn(0f, 0.52f)), Color.Transparent),
                center = edgePt,
                radius = minOf(size.width, size.height) * 0.42f
            ),
            radius = minOf(size.width, size.height) * 0.42f,
            center = edgePt
        )

        // Crisp tactical directional threat arc around center reticle
        val topLeft = Offset(cx - arcRadius, cy - arcRadius)
        val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
        drawArc(
            color = cueColor.copy(alpha = (intensity * 0.78f).coerceIn(0.18f, 0.88f)),
            startAngle = startDeg,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = if (isChasing) 6.5f else 4.5f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun GuidedTrailTutorialCard(
    step: TrailTutorialStep,
    lang: AppLanguage,
    onSkip: () -> Unit
) {
    Surface(
        color = ObsidianNight.copy(alpha = 0.78f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.45f)),
        modifier = Modifier.testTag("guided_trail_tutorial_card")
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = LocalizedText.tutorialBadge(step, lang),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = IceAccent,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = LocalizedText.tutorialTitle(step, lang),
                    style = MaterialTheme.typography.labelSmall,
                    color = SnowWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = LocalizedText.tutorialHint(step, lang),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                    color = ColdMist
                )
            }
            IconButton(
                onClick = onSkip,
                modifier = Modifier.testTag("tutorial_skip_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = LocalizedText.tutorialSkip(lang),
                    tint = MutedSteel,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickUseSurvivalBelt(
    uiState: GameUiState,
    lang: AppLanguage,
    radarExpanded: Boolean,
    onToggleWeatherRadar: () -> Unit,
    onToggleTent: () -> Unit,
    onDrinkOrBrewTea: () -> Unit,
    onUseIceAxe: () -> Unit,
    onIgniteFlare: () -> Unit,
    onUseOxygen: () -> Unit,
    onUseMedkit: () -> Unit,
    onUseBattery: () -> Unit,
    onThrowStone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasTent = uiState.tentPitched || uiState.inventory.any { it.type == ItemType.BIVOUAC_TENT }
    val teaQty = uiState.inventory.firstOrNull { it.type == ItemType.WARM_TEA }?.quantity ?: 0
    val hasIceAxe = uiState.hasIceAxe || uiState.inventory.any { it.type == ItemType.ICE_AXE }
    val flareQty = uiState.inventory.firstOrNull { it.type == ItemType.EMERGENCY_FLARE }?.quantity ?: 0
    val o2Qty = uiState.inventory.firstOrNull { it.type == ItemType.OXYGEN_CANISTER }?.quantity ?: 0
    val medQty = uiState.inventory
        .filter { it.type == ItemType.MED_SUPPLIES || it.type == ItemType.FIRST_AID || it.type == ItemType.RATION_FOOD }
        .sumOf { it.quantity }
    val batQty = uiState.inventory.firstOrNull { it.type == ItemType.BATTERY }?.quantity ?: 0
    val stoneQty = uiState.inventory.firstOrNull { it.type == ItemType.DISTRACTION_STONE }?.quantity ?: 0

    val tentUrgent = hasTent && (
        uiState.avalancheWarningSec > 0.1f ||
            uiState.avalancheActiveIntensity > 0.2f ||
            (uiState.currentArea.isOutdoor && uiState.weatherPhase == BlizzardPhase.WHITEOUT && !uiState.insideTent)
        )
    val teaUrgent = (teaQty > 0 && uiState.bodyTempC < 34.8f && uiState.warmTeaBuffSec <= 0f) || uiState.canBrewTea
    val nearClimbWall = uiState.nearbyInteractableId?.startsWith("ice_wall_") == true ||
        uiState.nearbyInteractableId == "exit_ice_cliff"
    val axeUrgent = hasIceAxe && (
        nearClimbWall ||
            (uiState.yetiDistance < 7.5f && uiState.yetiState != YetiState.STUNNED && uiState.yetiState != YetiState.SLEEPING)
        )
    val flareUrgent = (uiState.yetiState == YetiState.CHASING || uiState.yetiState == YetiState.ATTACKING || uiState.yetiDistance < 22f) && flareQty > 0
    val o2Urgent = uiState.oxygen < 35f && o2Qty > 0
    val medUrgent = uiState.health < 52f && medQty > 0
    val batUrgent = uiState.flashlightBattery < 25f && batQty > 0

    Surface(
        color = ObsidianNight.copy(alpha = 0.62f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (uiState.weatherPhase == BlizzardPhase.WARNING || uiState.weatherPhase == BlizzardPhase.WHITEOUT || uiState.avalancheWarningSec > 0.1f) 1.dp else 0.75.dp,
            color = when {
                uiState.avalancheWarningSec > 0.1f || uiState.avalancheActiveIntensity > 0.2f -> DangerRed.copy(alpha = 0.85f)
                uiState.weatherPhase == BlizzardPhase.WHITEOUT -> Color(0xFFE0F4FF).copy(alpha = 0.72f)
                uiState.weatherPhase == BlizzardPhase.WARNING -> DangerRed.copy(alpha = 0.65f)
                else -> IceAccent.copy(alpha = 0.28f)
            }
        ),
        modifier = modifier.testTag("hud_quick_survival_belt")
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            WeatherRadarBeltWidget(
                uiState = uiState,
                lang = lang,
                expanded = radarExpanded,
                onClick = onToggleWeatherRadar
            )
            QuickBeltSlot(
                icon = Icons.Default.Cabin,
                label = LocalizedText.hudTent(uiState.tentPitched, lang),
                count = if (hasTent) 1 else 0,
                accentColor = if (uiState.insideTent) VitalEmerald else EmberOrange,
                urgent = tentUrgent,
                showCountBadge = false,
                tag = "belt_tent_button",
                onClick = onToggleTent
            )
            QuickBeltSlot(
                icon = Icons.Default.LocalCafe,
                label = LocalizedText.hudTea(lang),
                count = teaQty,
                accentColor = Color(0xFFFFB74D),
                urgent = teaUrgent,
                tag = "belt_tea_button",
                onClick = onDrinkOrBrewTea
            )
            QuickBeltSlot(
                icon = Icons.Default.Construction,
                label = if (uiState.iceAxeCooldownSec > 0.1f) {
                    "${uiState.iceAxeCooldownSec.roundToInt()}s"
                } else {
                    LocalizedText.hudAxe(lang)
                },
                count = if (hasIceAxe) 1 else 0,
                accentColor = if (axeUrgent) DangerRed else IceAccent,
                urgent = axeUrgent,
                showCountBadge = false,
                tag = "belt_ice_axe_button",
                onClick = onUseIceAxe
            )
            QuickBeltSlot(
                icon = Icons.Default.Flare,
                label = if (uiState.flareActiveRemainingSec > 0.1f) "${uiState.flareActiveRemainingSec.roundToInt()}s" else LocalizedText.hudFlare(lang),
                count = flareQty,
                accentColor = if (uiState.flareActiveRemainingSec > 0.1f) EmberOrange else DangerRed,
                urgent = flareUrgent || uiState.flareActiveRemainingSec > 0.1f,
                tag = "belt_flare_button",
                onClick = onIgniteFlare
            )
            QuickBeltSlot(
                icon = Icons.Default.Air,
                label = "O₂",
                count = o2Qty,
                accentColor = ColdMist,
                urgent = o2Urgent,
                tag = "belt_o2_button",
                onClick = onUseOxygen
            )
            QuickBeltSlot(
                icon = Icons.Default.MedicalServices,
                label = LocalizedText.hudMed(lang),
                count = medQty,
                accentColor = VitalEmerald,
                urgent = medUrgent,
                tag = "belt_med_button",
                onClick = onUseMedkit
            )
            QuickBeltSlot(
                icon = Icons.Default.BatteryChargingFull,
                label = LocalizedText.hudBat(lang),
                count = batQty,
                accentColor = EmberOrange,
                urgent = batUrgent,
                tag = "belt_bat_button",
                onClick = onUseBattery
            )
            QuickBeltSlot(
                icon = Icons.Default.Warning,
                label = LocalizedText.hudRock(lang),
                count = stoneQty,
                accentColor = IceAccent,
                urgent = false,
                tag = "belt_rock_button",
                onClick = onThrowStone
            )
        }
    }
}

@Composable
private fun WeatherRadarBeltWidget(
    uiState: GameUiState,
    lang: AppLanguage,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "weatherRadarSweep")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (uiState.weatherPhase == BlizzardPhase.WARNING || uiState.weatherPhase == BlizzardPhase.WHITEOUT) 1350 else 2800,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarSweepDeg"
    )

    val phaseColor = when (uiState.weatherPhase) {
        BlizzardPhase.CLEAR -> VitalEmerald
        BlizzardPhase.APPROACHING -> EmberOrange
        BlizzardPhase.WARNING -> DangerRed
        BlizzardPhase.WHITEOUT -> Color(0xFFE2F5FF)
        BlizzardPhase.SUBSIDING -> IceAccent
    }
    val urgent = uiState.weatherPhase == BlizzardPhase.WARNING || uiState.weatherPhase == BlizzardPhase.WHITEOUT
    val etaShort = LocalizedText.hudRadarShort(uiState.weatherPhase, uiState.blizzardEtaSec, lang)

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag("belt_weather_radar"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = if (expanded || urgent) phaseColor.copy(alpha = 0.20f) else DeepGlacier.copy(alpha = 0.62f),
            shape = RoundedCornerShape(11.dp),
            border = BorderStroke(
                width = if (expanded || urgent) 1.25.dp else 0.75.dp,
                color = if (expanded || urgent) phaseColor else IceAccent.copy(alpha = 0.36f)
            ),
            modifier = Modifier.size(42.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                ) {
                    val cx = size.width / 2f
                    val cy = size.height * 0.42f
                    val r = size.minDimension * 0.36f

                    // Concentric Doppler weather rings
                    drawCircle(phaseColor.copy(alpha = 0.28f), r, Offset(cx, cy), style = Stroke(1.0f))
                    drawCircle(phaseColor.copy(alpha = 0.18f), r * 0.55f, Offset(cx, cy), style = Stroke(0.8f))

                    // Approaching Himalayan blizzard front cell moving toward center as ETA drops
                    val approachFrac = when (uiState.weatherPhase) {
                        BlizzardPhase.WHITEOUT -> 0.08f
                        BlizzardPhase.WARNING -> (uiState.blizzardEtaSec / 12f).coerceIn(0.15f, 0.45f)
                        BlizzardPhase.APPROACHING -> 0.45f + ((uiState.blizzardEtaSec - 12f) / 18f).coerceIn(0f, 1f) * 0.35f
                        BlizzardPhase.SUBSIDING -> 0.72f
                        BlizzardPhase.CLEAR -> 0.88f
                    }
                    val bearingRad = uiState.stormBearingDeg * PI.toFloat() / 180f
                    val stormPt = Offset(
                        cx + sin(bearingRad) * r * approachFrac,
                        cy - cos(bearingRad) * r * approachFrac
                    )
                    val cloudRadius = if (uiState.weatherPhase == BlizzardPhase.WHITEOUT) r * 0.92f else r * 0.46f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                phaseColor.copy(alpha = if (urgent) 0.88f else 0.62f),
                                Color.Transparent
                            ),
                            center = stormPt,
                            radius = cloudRadius
                        ),
                        radius = cloudRadius,
                        center = stormPt
                    )

                    // Live rotating Doppler radar sweep line
                    val sweepRad = sweepAngle * PI.toFloat() / 180f
                    drawLine(
                        color = phaseColor.copy(alpha = 0.92f),
                        start = Offset(cx, cy),
                        end = Offset(cx + sin(sweepRad) * r, cy - cos(sweepRad) * r),
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                    // Climber position center dot
                    drawCircle(SnowWhite, 1.8f, Offset(cx, cy))
                }
                Text(
                    text = etaShort,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = if (urgent) phaseColor else SnowWhite.copy(alpha = 0.92f),
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun WeatherForecastDetailCard(
    uiState: GameUiState,
    lang: AppLanguage,
    onDismiss: () -> Unit
) {
    val phaseColor = when (uiState.weatherPhase) {
        BlizzardPhase.CLEAR -> VitalEmerald
        BlizzardPhase.APPROACHING -> EmberOrange
        BlizzardPhase.WARNING -> DangerRed
        BlizzardPhase.WHITEOUT -> Color(0xFFE2F5FF)
        BlizzardPhase.SUBSIDING -> IceAccent
    }
    Surface(
        color = ObsidianNight.copy(alpha = 0.86f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.65f)),
        modifier = Modifier
            .widthIn(min = 210.dp, max = 300.dp)
            .clickable(onClick = onDismiss)
            .testTag("hud_weather_forecast_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AcUnit,
                        contentDescription = "Weather Radar Status",
                        tint = phaseColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = LocalizedText.weatherPhaseTitle(uiState.weatherPhase, lang),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = phaseColor
                    )
                }
                Text(
                    text = "${uiState.windSpeedKmh} km/h",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = ColdMist
                )
            }
            Text(
                text = LocalizedText.weatherEtaLabel(uiState.weatherPhase, uiState.blizzardEtaSec, lang),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = SnowWhite
            )
            Text(
                text = LocalizedText.weatherAdvisory(uiState.weatherPhase, uiState.currentArea.isOutdoor, lang),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = ColdMist
            )
        }
    }
}

@Composable
private fun QuickBeltSlot(
    icon: ImageVector,
    label: String,
    count: Int,
    accentColor: Color,
    urgent: Boolean,
    tag: String,
    showCountBadge: Boolean = true,
    onClick: () -> Unit
) {
    val hasStock = count > 0
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = when {
                urgent -> accentColor.copy(alpha = 0.24f)
                hasStock -> Color.White.copy(alpha = 0.06f)
                else -> Color.Transparent
            },
            shape = RoundedCornerShape(11.dp),
            border = BorderStroke(
                width = if (urgent) 1.25.dp else 0.7.dp,
                color = when {
                    urgent -> accentColor
                    hasStock -> Color.White.copy(alpha = 0.16f)
                    else -> Color.White.copy(alpha = 0.07f)
                }
            ),
            modifier = Modifier.size(42.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (hasStock || urgent) accentColor else MutedSteel.copy(alpha = 0.45f),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                        color = if (hasStock || urgent) SnowWhite.copy(alpha = 0.92f) else MutedSteel.copy(alpha = 0.45f),
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
                if (showCountBadge && count > 0) {
                    Surface(
                        color = if (urgent) accentColor else ObsidianNight.copy(alpha = 0.85f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                    ) {
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (urgent) ObsidianNight else SnowWhite,
                            modifier = Modifier.padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicFrostAndBreathOverlay(
    frostCreep: Float,
    coldSeverity: Float,
    blizzardIntensity: Float,
    hypoxiaSeverity: Float,
    isNearFire: Boolean
) {
    val animatedCreep by animateFloatAsState(
        targetValue = frostCreep.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "frostCreepAnim"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "frostBreathLoop")
    val breathCycle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breathCycle"
    )
    val shiverWave by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shiverWave"
    )
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "frostShimmer"
    )

    val effectiveCold = if (isNearFire) coldSeverity * 0.45f else coldSeverity
    val breathIntensity = maxOf(effectiveCold, animatedCreep * 0.65f, hypoxiaSeverity * 1.15f).coerceIn(0f, 1f)

    Canvas(modifier = Modifier.fillMaxSize().testTag("frost_vignette_overlay")) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)
        val creep = animatedCreep
        val shiverPx = if (effectiveCold > 0.42f) sin(shiverWave) * effectiveCold * 3.2f else 0f

        if (creep > 0.02f) {
            // 1. Four-Edge Creeping Frosted Glass Perimeter (physically closes inward as temperature drops)
            val edgeDepthX = w * (0.045f + creep * 0.22f)
            val edgeDepthY = h * (0.045f + creep * 0.21f)
            val rimIceWhite = Color(0xFFE7F9FF).copy(alpha = (0.14f + creep * 0.46f).coerceAtMost(0.62f))
            val midIceBlue = HypothermiaBlue.copy(alpha = (0.08f + creep * 0.28f).coerceAtMost(0.38f))

            // Top creeping frost border
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(rimIceWhite, midIceBlue, Color.Transparent),
                    startY = 0f,
                    endY = edgeDepthY
                ),
                topLeft = Offset.Zero,
                size = Size(w, edgeDepthY)
            )
            // Bottom creeping frost border
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, midIceBlue, rimIceWhite),
                    startY = h - edgeDepthY,
                    endY = h
                ),
                topLeft = Offset(0f, h - edgeDepthY),
                size = Size(w, edgeDepthY)
            )
            // Left creeping frost border
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(rimIceWhite, midIceBlue, Color.Transparent),
                    startX = 0f,
                    endX = edgeDepthX
                ),
                topLeft = Offset.Zero,
                size = Size(edgeDepthX, h)
            )
            // Right creeping frost border
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, midIceBlue, rimIceWhite),
                    startX = w - edgeDepthX,
                    endX = w
                ),
                topLeft = Offset(w - edgeDepthX, 0f),
                size = Size(edgeDepthX, h)
            )

            // 2. Deep Glacial Radial Vignette framing the center viewport
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        HypothermiaBlue.copy(alpha = creep * 0.24f),
                        Color(0xFFD8F4FF).copy(alpha = creep * 0.50f)
                    ),
                    center = Offset(w * 0.5f + shiverPx, h * 0.5f),
                    radius = maxOf(w, h) * (0.92f - creep * 0.24f)
                )
            )

            // 3. Corner Crystalline Ice Dendrites growing progressively inward
            val crystalReach = minDim * (0.06f + creep * 0.27f)
            val crystalAlpha = (0.10f + creep * 0.72f).coerceIn(0.10f, 0.84f)
            val shimmerBoost = 0.84f + 0.16f * sin(shimmerPhase)
            val frostWhite = Color(0xFFF0FBFF).copy(alpha = (crystalAlpha * shimmerBoost).coerceAtMost(0.92f))
            val frostCyan = HypothermiaBlue.copy(alpha = crystalAlpha * 0.82f)

            val corners = listOf(
                Triple(0f, 0f, 0.78f),
                Triple(w, 0f, 2.36f),
                Triple(0f, h, -0.78f),
                Triple(w, h, -2.36f)
            )

            for ((cIdx, corner) in corners.withIndex()) {
                val (cx, cy, baseAngle) = corner
                for (b in -3..3) {
                    val branchThreshold = kotlin.math.abs(b) * 0.11f
                    val branchGrowth = ((creep - branchThreshold) / (1f - branchThreshold)).coerceIn(0f, 1f)
                    if (branchGrowth <= 0.02f) continue

                    val angle = baseAngle + b * 0.22f + sin((cIdx * 7 + b) * 1.9f) * 0.05f
                    val len = crystalReach * (1.05f - kotlin.math.abs(b) * 0.13f) * (0.35f + 0.65f * branchGrowth)
                    val endX = cx + cos(angle) * len + shiverPx * 0.35f
                    val endY = cy + sin(angle) * len

                    drawLine(
                        color = frostCyan.copy(alpha = crystalAlpha * 0.75f * branchGrowth),
                        start = Offset(cx, cy),
                        end = Offset(endX, endY),
                        strokeWidth = 2.8f * (0.65f + creep * 0.55f),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = frostWhite.copy(alpha = crystalAlpha * branchGrowth),
                        start = Offset(cx, cy),
                        end = Offset(cx + cos(angle) * len * 0.82f, cy + sin(angle) * len * 0.82f),
                        strokeWidth = 1.25f,
                        cap = StrokeCap.Round
                    )
                    // Secondary fern-frost barbs along each ice spine
                    val segCount = if (creep > 0.45f) 4 else 2
                    for (seg in 1..segCount) {
                        val frac = seg * (0.82f / (segCount + 0.4f))
                        val bx = cx + cos(angle) * len * frac
                        val by = cy + sin(angle) * len * frac
                        val barbLen = len * (0.30f - seg * 0.045f) * branchGrowth
                        for (side in listOf(-0.62f, 0.62f)) {
                            val ba = angle + side
                            val tipX = bx + cos(ba) * barbLen
                            val tipY = by + sin(ba) * barbLen
                            drawLine(
                                color = frostWhite.copy(alpha = crystalAlpha * 0.78f * branchGrowth),
                                start = Offset(bx, by),
                                end = Offset(tipX, tipY),
                                strokeWidth = 1.15f,
                                cap = StrokeCap.Round
                            )
                            // Tertiary micro-needles during severe hypothermia/whiteout
                            if (creep > 0.56f && seg <= 2) {
                                val midX = (bx + tipX) * 0.55f
                                val midY = (by + tipY) * 0.55f
                                val microAngle = ba + side * 0.55f
                                val microLen = barbLen * 0.45f
                                drawLine(
                                    color = frostWhite.copy(alpha = crystalAlpha * 0.55f),
                                    start = Offset(midX, midY),
                                    end = Offset(midX + cos(microAngle) * microLen, midY + sin(microAngle) * microLen),
                                    strokeWidth = 0.85f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }

            // 4. Organic Perimeter Rime-Ice Teeth creeping inward from all 4 screen edges
            if (creep > 0.14f) {
                val edgeBaseLen = minDim * (0.025f + creep * 0.12f)
                val edgeTeeth = 7
                for (i in 1..edgeTeeth) {
                    val t = i / (edgeTeeth + 1f)
                    val seed = sin(i * 4.37f)
                    val localThreshold = 0.12f + kotlin.math.abs(seed) * 0.34f
                    val toothGrow = ((creep - localThreshold) / (1f - localThreshold)).coerceIn(0f, 1f)
                    if (toothGrow <= 0.02f) continue

                    val toothLen = edgeBaseLen * (0.65f + 0.55f * kotlin.math.abs(cos(i * 2.7f))) * toothGrow
                    val toothAlpha = (toothGrow * 0.68f).coerceIn(0.06f, 0.72f)
                    val toothColor = Color(0xFFEAF9FF).copy(alpha = toothAlpha)
                    val toothGlow = HypothermiaBlue.copy(alpha = toothAlpha * 0.65f)
                    val skew = seed * 16f

                    // Top edge crystal tooth
                    val topStart = Offset(w * t, 0f)
                    val topEnd = Offset(w * t + skew, toothLen)
                    drawLine(toothGlow, topStart, topEnd, strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(toothColor, topStart, topEnd, strokeWidth = 1.1f, cap = StrokeCap.Round)

                    // Bottom edge crystal tooth
                    val botStart = Offset(w * t, h)
                    val botEnd = Offset(w * t - skew, h - toothLen)
                    drawLine(toothGlow, botStart, botEnd, strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(toothColor, botStart, botEnd, strokeWidth = 1.1f, cap = StrokeCap.Round)

                    // Left edge crystal tooth
                    val leftStart = Offset(0f, h * t)
                    val leftEnd = Offset(toothLen * 1.15f, h * t + skew * 0.8f)
                    drawLine(toothGlow, leftStart, leftEnd, strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(toothColor, leftStart, leftEnd, strokeWidth = 1.1f, cap = StrokeCap.Round)

                    // Right edge crystal tooth
                    val rightStart = Offset(w, h * t)
                    val rightEnd = Offset(w - toothLen * 1.15f, h * t - skew * 0.8f)
                    drawLine(toothGlow, rightStart, rightEnd, strokeWidth = 2.4f, cap = StrokeCap.Round)
                    drawLine(toothColor, rightStart, rightEnd, strokeWidth = 1.1f, cap = StrokeCap.Round)
                }
            }

            // 5. Blizzard Wind-Driven Rim Glint Streaks along outer edges during storms
            if (blizzardIntensity > 0.18f) {
                val stormAlpha = ((blizzardIntensity - 0.18f) / 0.82f).coerceIn(0f, 1f) * 0.30f
                val drift = (shimmerPhase / (2f * PI.toFloat()))
                for (s in 0 until 8) {
                    val normY = ((s * 0.137f + drift * 0.45f) % 1f)
                    val onLeft = s % 2 == 0
                    val sx = if (onLeft) w * (0.02f + (s % 3) * 0.03f) else w * (0.98f - (s % 3) * 0.03f)
                    val sy = h * normY
                    val dx = (if (onLeft) 1f else -1f) * minDim * (0.05f + blizzardIntensity * 0.06f)
                    val dy = minDim * 0.025f
                    drawLine(
                        color = Color(0xFFF2FCFF).copy(alpha = stormAlpha),
                        start = Offset(sx, sy),
                        end = Offset(sx + dx, sy + dy),
                        strokeWidth = 1.4f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 6. Heavy Cold-Breath Vapor Condensation Plume (exhale burst rising from bottom center)
        if (breathIntensity > 0.16f && breathCycle < 0.68f) {
            val phase = (breathCycle / 0.68f).coerceIn(0f, 1f)
            val puffAlpha = sin(phase * PI.toFloat()).let { it * it } * breathIntensity * 0.36f
            if (puffAlpha > 0.01f) {
                val riseY = h * (0.98f - phase * 0.30f)
                val spreadX = w * (0.04f + phase * 0.14f)
                val puffRadius = minDim * (0.18f + phase * 0.24f)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFF0FAFF).copy(alpha = puffAlpha),
                            HypothermiaBlue.copy(alpha = puffAlpha * 0.45f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.50f + shiverPx, riseY),
                        radius = puffRadius
                    ),
                    radius = puffRadius,
                    center = Offset(w * 0.50f + shiverPx, riseY)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE6F6FF).copy(alpha = puffAlpha * 0.72f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.50f - spreadX, riseY - puffRadius * 0.22f),
                        radius = puffRadius * 0.78f
                    ),
                    radius = puffRadius * 0.78f,
                    center = Offset(w * 0.50f - spreadX, riseY - puffRadius * 0.22f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE6F6FF).copy(alpha = puffAlpha * 0.72f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.50f + spreadX, riseY - puffRadius * 0.16f),
                        radius = puffRadius * 0.76f
                    ),
                    radius = puffRadius * 0.76f,
                    center = Offset(w * 0.50f + spreadX, riseY - puffRadius * 0.16f)
                )
            }
        }
    }
}

