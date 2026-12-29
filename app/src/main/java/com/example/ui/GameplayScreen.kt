package com.example.ui

import android.opengl.GLSurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.example.engine.YetiGlRenderer
import com.example.game.ActiveOverlay
import com.example.game.AppLanguage
import com.example.game.CameraMode
import com.example.game.GameUiState
import com.example.game.GameViewModel
import com.example.game.InteractableKind
import com.example.game.ItemType
import com.example.game.LocalizedText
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
    val glViewHolder = remember { arrayOfNulls<GLSurfaceView>(1) }
    // Starts sleek & collapsed at the top edge so the 3D world dominates the screen!
    var guidanceExpanded by remember { mutableStateOf(false) }
    var cardOffsetX by remember { mutableFloatStateOf(0f) }
    var cardOffsetY by remember { mutableFloatStateOf(0f) }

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
        val maxDragX = with(density) { (maxWidth * 0.36f).toPx().coerceAtLeast(40f) }
        val maxDragUp = with(density) { 48.dp.toPx() }
        val maxDragDown = with(density) { (maxHeight * 0.62f).toPx().coerceAtLeast(180f) }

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

        // 3. SUBTLE SURVIVAL SCREEN VIGNETTES (Fear / Hypothermia / Low O2 / Damage / Blackout)
        val fearAlpha = ((uiState.fearLevel - 28f) / 72f).coerceIn(0f, 0.55f)
        val frostAlpha = ((34.8f - uiState.bodyTempC) / 3.0f).coerceIn(0f, 0.44f)
        val hypoxiaAlpha = ((28f - uiState.oxygen) / 28f).coerceIn(0f, 0.40f)
        if (fearAlpha > 0.02f || frostAlpha > 0.02f || hypoxiaAlpha > 0.02f || uiState.damageFlashAlpha > 0.02f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val edgeColor = when {
                    uiState.damageFlashAlpha > 0.05f -> BloodCrimson.copy(alpha = uiState.damageFlashAlpha * 0.60f)
                    fearAlpha >= frostAlpha && fearAlpha >= hypoxiaAlpha -> FearViolet.copy(alpha = fearAlpha * 0.45f)
                    hypoxiaAlpha >= frostAlpha -> DeepGlacier.copy(alpha = hypoxiaAlpha * 0.65f)
                    else -> HypothermiaBlue.copy(alpha = frostAlpha * 0.38f)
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

        // 5. ULTRA-CLEAN MINIMAL PERIMETER HUD
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            // --- TOP BAR: Slim Vitals (Left) + Minimal Compass (Center) + EN/ने & Pause (Right) ---
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Ultra-Compact Survival Vitals Micro-Strip (HP, O2, STM, TMP, BAT)
                Surface(
                    color = ObsidianNight.copy(alpha = 0.56f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.width(146.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MicroBar("HP", uiState.health / 100f, if (uiState.health < 35f) DangerRed else VitalEmerald, Modifier.weight(1f))
                            MicroBar("O₂", uiState.oxygen / 100f, if (uiState.oxygen < 30f) DangerRed else ColdMist, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MicroBar("ST", uiState.stamina / 100f, IceAccent, Modifier.weight(1f))
                            Text(
                                text = "${"%.0f".format(uiState.bodyTempC)}°",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (uiState.isNearFire) EmberOrange else if (uiState.bodyTempC < 34.4f) HypothermiaBlue else ColdMist
                            )
                            Text(
                                text = if (uiState.hasFlashlight) "${uiState.flashlightBattery.toInt()}%" else "--",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (uiState.flashlightBattery < 20f) DangerRed else EmberOrange
                            )
                        }
                    }
                }

                // Sleek Minimal Compass Pill (tappable for spoken direction!)
                val dirLabel = LocalizedText.directionChip(uiState.waypointRelativeAngleDeg, lang)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { gameViewModel.speakCurrentGuidance(force = true) }
                        .testTag("hud_compass_waypoint"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.56f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.75.dp, IceAccent.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                                text = "$dirLabel ${uiState.waypointDistanceM}m",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = SnowWhite,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Minimal Top-Right Pair: Language Toggle + Pause
                Row(verticalAlignment = Alignment.CenterVertically) {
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
            }

            // --- CORNER MINI-MAP RADAR (Sleek 70dp glass disc tucked under Top-Left vitals) ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 52.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MiniMapRadar(
                    uiState = uiState,
                    onClick = { gameViewModel.openOverlay(ActiveOverlay.MAP) }
                )
                // Compact Contextual Status Pill only when urgent (Yeti / Hiding / Fire)
                if (uiState.yetiState == YetiState.CHASING || uiState.yetiState == YetiState.ATTACKING || uiState.yetiDistance < 22f) {
                    MiniStatusChip(
                        icon = Icons.Default.Warning,
                        text = if (lang == AppLanguage.NEPALI) "येती!" else "YETI",
                        bg = BloodCrimson.copy(alpha = 0.85f),
                        fg = SnowWhite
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
                }
            }

            // --- MINIMAL RIGHT-EDGE UTILITY RAIL (Voice Guide, Inventory, Radio AI) ---
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 50.dp),
                horizontalAlignment = Alignment.End
            ) {
                MinimalGlassIconButton(
                    icon = Icons.Default.RecordVoiceOver,
                    contentDescription = "Speak Audio Guidance",
                    tint = VitalEmerald,
                    tag = "hud_voice_guide_button",
                    onClick = { gameViewModel.speakCurrentGuidance(force = true) }
                )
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

            // --- BOTTOM-CENTER: Toast & Contextual Interact Button (Never blocks center!) ---
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 114.dp),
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

            // --- BOTTOM-RIGHT: Sleek Minimal Circular Action Buttons ---
            if (!uiState.isInCollapseCinematic) {
                val stoneCount = uiState.inventory.firstOrNull { it.type == ItemType.DISTRACTION_STONE }?.quantity ?: 0
                val batteryCount = uiState.inventory.firstOrNull { it.type == ItemType.BATTERY }?.quantity ?: 0
                val o2Count = uiState.inventory.firstOrNull { it.type == ItemType.OXYGEN_CANISTER }?.quantity ?: 0

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 2.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (stoneCount > 0) {
                            MinimalActionButton(
                                label = LocalizedText.hudRock(lang),
                                icon = Icons.Default.Warning,
                                active = false,
                                activeColor = EmberOrange,
                                tag = "hud_throw_stone_button",
                                onClick = { gameViewModel.throwDistractionStone() }
                            )
                        }
                        if (o2Count > 0 && uiState.oxygen < 75f) {
                            MinimalActionButton(
                                label = "O₂",
                                icon = Icons.Default.Air,
                                active = uiState.oxygen < 35f,
                                activeColor = ColdMist,
                                tag = "hud_oxygen_button",
                                onClick = { gameViewModel.useOxygenQuick() }
                            )
                        }
                        if (batteryCount > 0 && uiState.flashlightBattery < 70f) {
                            MinimalActionButton(
                                label = "CHG",
                                icon = Icons.Default.BatteryChargingFull,
                                active = false,
                                activeColor = VitalEmerald,
                                tag = "hud_recharge_button",
                                onClick = { gameViewModel.rechargeFlashlightQuick() }
                            )
                        }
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
        }

        // 6. RAZOR-SLIM DRAGGABLE TOP GUIDANCE PILL
        // Anchored cleanly right below the slim top bar (top = 54dp), starts collapsed so it NEVER obscures the 3D scene!
        val banner = uiState.cinematicBanner
        val subtitle = if (uiState.settings.subtitlesEnabled) uiState.subtitleText else null
        val compactHeadline = banner?.title ?: LocalizedText.areaTitle(uiState.currentArea, lang)
        val detailBody = banner?.subtitle ?: subtitle ?: LocalizedText.missionObjective(uiState.currentMission, lang)

        Surface(
            color = ObsidianNight.copy(alpha = 0.62f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                0.75.dp,
                if (banner != null) EmberOrange.copy(alpha = 0.65f) else IceAccent.copy(alpha = 0.26f)
            ),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 52.dp)
                .widthIn(min = 172.dp, max = 236.dp)
                .offset { IntOffset(cardOffsetX.roundToInt(), cardOffsetY.roundToInt()) }
                .pointerInput(maxDragX, maxDragUp, maxDragDown) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        cardOffsetX = (cardOffsetX + dragAmount.x).coerceIn(-maxDragX, maxDragX)
                        cardOffsetY = (cardOffsetY + dragAmount.y).coerceIn(-maxDragUp, maxDragDown)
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
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragIndicator,
                            contentDescription = "Drag to move guidance pill",
                            tint = MutedSteel,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (guidanceExpanded) compactHeadline else (subtitle ?: compactHeadline),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = if (banner != null) EmberOrange else SnowWhite.copy(alpha = 0.92f),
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
                                contentDescription = "Toggle voice guidance",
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
        color = ObsidianNight.copy(alpha = 0.58f),
        shape = CircleShape,
        border = BorderStroke(1.dp, IceAccent.copy(alpha = 0.35f)),
        modifier = Modifier
            .size(70.dp)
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

            // Subtle radar rings & crosshairs
            drawCircle(IceAccent.copy(alpha = 0.14f), radius * 0.55f, Offset(cx, cy), style = Stroke(1f))
            drawLine(Color.White.copy(alpha = 0.10f), Offset(cx, 2f), Offset(cx, size.height - 2f), 1f)
            drawLine(Color.White.copy(alpha = 0.10f), Offset(2f, cy), Offset(size.width - 2f, cy), 1f)

            // Helper converting world (wx, wz) into player-heading-up radar coordinates
            fun worldToRadar(wx: Float, wz: Float): Offset {
                val dx = wx - uiState.playerX
                val dz = wz - uiState.playerZ
                // Forward is (sin(yaw), -cos(yaw)); right is (cos(yaw), sin(yaw))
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

            // Nearby uncollected pickups (small cyan blips)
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

            // Active Waypoint Direction Marker (clamped to radar edge if distant)
            val wpAngleRad = uiState.waypointRelativeAngleDeg * PI.toFloat() / 180f
            val wpDistPx = (uiState.waypointDistanceM * scale).coerceAtMost(radius - 4f)
            val wpPos = Offset(
                cx + sin(wpAngleRad) * wpDistPx,
                cy - cos(wpAngleRad) * wpDistPx
            )
            drawCircle(EmberOrange, 4.2f, wpPos)
            drawCircle(SnowWhite, 1.8f, wpPos)

            // Yeti Radar Blip (bright crimson when within 46m!)
            if (uiState.yetiDistance < 46f) {
                val yetiPos = worldToRadar(uiState.yetiX, uiState.yetiZ)
                drawCircle(DangerRed.copy(alpha = 0.35f), 7f, yetiPos)
                drawCircle(DangerRed, 3.8f, yetiPos)
            }

            // Player directional arrow at center pointing straight up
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
    // Full 48dp accessible touch target with sleek 36dp visual frosted circle!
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
    // Full 48dp touch target wrapping a sleek 42dp translucent circular control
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
            drawCircle(
                color = ObsidianNight.copy(alpha = 0.34f),
                radius = size.minDimension / 2f - 4f,
                center = center
            )
            drawCircle(
                color = IceAccent.copy(alpha = 0.30f),
                radius = size.minDimension / 2f - 4f,
                center = center,
                style = Stroke(width = 2f)
            )
            drawCircle(
                color = IceAccent.copy(alpha = 0.78f),
                radius = 22f,
                center = center + knobOffset * 0.44f
            )
        }
    }
}
