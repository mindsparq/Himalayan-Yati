package com.example.game

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PersistedGameSnapshot
import com.example.data.SaveRepository
import com.example.data.YetiDatabase
import com.example.engine.AudioParams
import com.example.engine.FootstepTerrain
import com.example.engine.ProceduralAudioEngine
import com.example.engine.RenderFrameState
import com.example.engine.VoiceGuideEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private data class WaypointTarget(
    val x: Float,
    val y: Float,
    val z: Float,
    val label: String,
    val spokenHint: String
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SaveRepository(YetiDatabase.getInstance(application).yetiDao())
    val audioEngine = ProceduralAudioEngine()
    val voiceGuide = VoiceGuideEngine()
    val voicePlaybackState = voiceGuide.playbackState
    val renderStateRef = AtomicReference(RenderFrameState())

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    // Simulation state (owned by 60Hz coroutine loop)
    private val yetiAI = YetiAI()
    private var simJob: Job? = null

    private var playerX = 0f
    private var playerY = 16f
    private var playerZ = 10f
    private var playerVy = 0f
    private var isGrounded = true
    private var yawRad = 0f
    private var pitchRad = 0f
    private var rollRad = 0f
    private var headBobPhase = 0f
    private var stepAccum = 0f
    private var simElapsed = 0f

    // Player inputs (updated from touch joystick/look pad or hardware keyboard)
    @Volatile var moveForwardInput = 0f
    @Volatile var moveStrafeInput = 0f
    @Volatile var sprintHeld = false
    @Volatile var crouchToggled = false
    @Volatile private var jumpRequested = false

    // Scripted events
    private var earlyTrailScareTriggered = false
    private var collapseTriggered = false
    private var collapseTimer = 0f
    private var firstEncounterTriggered = false
    private var flashlightFlickerTimer = 0f
    private var subtitleTimer = 0f
    private var toastTimer = 0f
    private var uiSyncAccum = 0f
    private var playTimeAccum = 0f
    private var playTimeSeconds = 0L
    private var lowO2VoiceCooldown = 0f
    private var lowTempVoiceCooldown = 0f
    private var lowBatVoiceCooldown = 0f
    private var yetiVoiceCooldown = 0f
    private var manualLookCooldown = 0f
    private var flareTimer = 0f
    private var flareX = 0f
    private var flareY = 0f
    private var flareZ = 0f
    private var flareFlashAlpha = 0f

    // Real-Time Snow Deformation Footprints (deep prints gradually covered by swirling snow)
    private val snowFootprints = ArrayList<SnowFootprint>(76)
    private var nextFootRight = true

    // Dynamic Himalayan Whiteout Blizzard Forecast Cycle
    private var weatherCycleSec = 0f
    private var lastAnnouncedWeatherPhase = BlizzardPhase.CLEAR
    private var currentWeatherPhase = BlizzardPhase.CLEAR
    private var currentBlizzardEtaSec = 36
    private var currentWhiteoutIntensity = 0f
    private var currentStormBearingDeg = -35f
    private var currentWindSpeedKmh = 28

    // Collectable Mountaineering Ice Axe swing & parry timers
    private var iceAxeSwingTimer = 0f
    private var iceAxeCooldown = 0f
    private var iceAxeParryWindow = 0f
    private var iceAxeFlashAlpha = 0f

    // Emergency Blizzard Tent, Warm Sherpa Tea, Avalanches, Thin Lake Ice & Trail Tutorial
    private var tentPitched = false
    private var tentX = 0f
    private var tentY = 0f
    private var tentZ = 0f
    private var tentYawRad = 0f
    private var warmTeaBuffSec = 0f
    private var teaBrewCooldown = 0f

    private var avalancheCooldownSec = 26f
    private var avalancheWarningSec = 0f
    private var avalancheActiveSec = 0f
    private var avalancheTotalActiveSec = 5.0f
    private var avalancheHitApplied = false

    private var thinIceStress = 0f
    private var thinIceCrackCooldown = 0f

    private var tutorialCameraOrLightUsed = false
    private var tutorialRadarOrTentUsed = false
    private var tutorialDismissed = false
    private var tutorialStep = TrailTutorialStep.MOVE_LOOK

    init {
        viewModelScope.launch {
            val loadedSettings = repository.loadSettings()
            voiceGuide.enabled = loadedSettings.voiceGuideEnabled
            voiceGuide.volume = loadedSettings.masterVolume
            voiceGuide.setLanguage(loadedSettings.language)
            _uiState.update { it.copy(settings = loadedSettings) }
            syncMenuAudio()
        }
        viewModelScope.launch {
            repository.saveSlotSummaries.collect { slots ->
                _uiState.update {
                    it.copy(
                        saveSlots = slots,
                        hasContinueSave = slots.any { s -> !s.isEmpty }
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.unlockedEndings.collect { endings ->
                _uiState.update { it.copy(unlockedEndings = endings) }
            }
        }
    }

    fun startNewGame() {
        resetWorldForNewGame()
        _uiState.update {
            it.copy(
                screen = AppScreen.PLAYING,
                overlay = ActiveOverlay.NONE,
                isPaused = false,
                activeEnding = null
            )
        }
        val lang = _uiState.value.settings.language
        showCinematicBanner(
            if (lang == AppLanguage.NEPALI) "येती — निषेधित हिमालय" else "YETI — THE FORBIDDEN HIMALAYAS",
            LocalizedText.missionObjective(MissionId.M1_EXPEDITION, lang),
            4.5f
        )
        showSubtitle(LocalizedText.missionObjective(MissionId.M1_EXPEDITION, lang), 5.0f)
        if (_uiState.value.settings.voiceGuideEnabled) {
            voiceGuide.speak(LocalizedText.introSpeech(lang), language = lang, force = true)
        }
        startLoop()
    }

    fun continueLatestGame() {
        viewModelScope.launch {
            val snap = repository.loadLatestGame()
            if (snap != null) {
                applySnapshot(snap)
                _uiState.update {
                    it.copy(
                        screen = AppScreen.PLAYING,
                        overlay = ActiveOverlay.NONE,
                        isPaused = false,
                        activeEnding = null
                    )
                }
                showToast("Expedition resumed")
                startLoop()
            } else {
                startNewGame()
            }
        }
    }

    fun loadFromSlot(slotId: Int) {
        viewModelScope.launch {
            val snap = repository.loadGame(slotId)
            if (snap != null) {
                applySnapshot(snap)
                _uiState.update {
                    it.copy(
                        screen = AppScreen.PLAYING,
                        overlay = ActiveOverlay.NONE,
                        isPaused = false,
                        activeEnding = null
                    )
                }
                showToast("Loaded ${if (slotId == 0) "Auto Checkpoint" else "Slot $slotId"}")
                startLoop()
            } else {
                showToast("Save data unavailable or empty")
            }
        }
    }

    fun saveToSlot(slotId: Int, silent: Boolean = false) {
        val snapshot = captureSnapshot()
        viewModelScope.launch {
            repository.saveGame(slotId, snapshot)
            if (!silent) {
                showToast(if (slotId == 0) "Checkpoint Saved" else "Saved to Slot $slotId")
            }
        }
    }

    fun restartCheckpoint() {
        viewModelScope.launch {
            val auto = repository.loadGame(0)
            if (auto != null) {
                applySnapshot(auto)
                _uiState.update {
                    it.copy(
                        screen = AppScreen.PLAYING,
                        overlay = ActiveOverlay.NONE,
                        isPaused = false,
                        activeEnding = null
                    )
                }
                showToast("Checkpoint restored")
                startLoop()
            } else {
                startNewGame()
            }
        }
    }

    fun returnToMainMenu() {
        stopLoop()
        voiceGuide.stopSpeaking()
        _uiState.update {
            it.copy(
                screen = AppScreen.MAIN_MENU,
                overlay = ActiveOverlay.NONE,
                isPaused = false
            )
        }
        syncMenuAudio()
    }

    fun openOverlay(overlay: ActiveOverlay) {
        val shouldPause = overlay != ActiveOverlay.NONE
        clearInputs()
        _uiState.update {
            it.copy(
                overlay = overlay,
                isPaused = if (it.screen == AppScreen.PLAYING) shouldPause else false
            )
        }
    }

    fun closeOverlay() {
        _uiState.update {
            it.copy(
                overlay = ActiveOverlay.NONE,
                activeNote = null,
                isPaused = false
            )
        }
    }

    fun openNote(note: LoreNote) {
        _uiState.update {
            it.copy(
                activeNote = note,
                overlay = ActiveOverlay.NOTE_READER,
                isPaused = it.screen == AppScreen.PLAYING
            )
        }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val updated = transform(_uiState.value.settings)
        voiceGuide.enabled = updated.voiceGuideEnabled
        voiceGuide.volume = updated.masterVolume
        voiceGuide.setLanguage(updated.language)
        _uiState.update { it.copy(settings = updated) }
        syncMenuAudio()
        viewModelScope.launch {
            repository.saveSettings(updated)
        }
    }

    fun toggleMenuMusic() {
        updateSettings { it.copy(menuMusicEnabled = !it.menuMusicEnabled) }
    }

    fun setDifficulty(difficulty: Difficulty) {
        updateSettings { it.copy(difficulty = difficulty) }
        audioEngine.triggerClick()
    }

    fun markTutorialRadarInspected() {
        tutorialRadarOrTentUsed = true
    }

    fun dismissTutorial() {
        tutorialDismissed = true
        tutorialStep = TrailTutorialStep.COMPLETED
        _uiState.update { it.copy(tutorialDismissed = true, tutorialStep = TrailTutorialStep.COMPLETED) }
        audioEngine.triggerClick()
    }

    fun toggleBivouacTent() {
        val st = _uiState.value
        val lang = st.settings.language
        if (st.isInCollapseCinematic) return
        val hasTent = st.inventory.any { it.type == ItemType.BIVOUAC_TENT } || tentPitched
        if (!hasTent) {
            showToast(if (lang == AppLanguage.NEPALI) "तपाईंसँग आकस्मिक टेन्ट छैन!" else "No Emergency Tent in pack!")
            return
        }
        tutorialRadarOrTentUsed = true
        if (tentPitched) {
            val dist = WorldData.dist2D(playerX, playerZ, tentX, tentZ)
            if (dist <= 5.5f) {
                tentPitched = false
                audioEngine.triggerPickup()
                showToast(if (lang == AppLanguage.NEPALI) "आकस्मिक टेन्ट झोलामा समेटियो।" else "Packed Emergency Blizzard Tent.")
                _uiState.update { it.copy(tentPitched = false, insideTent = false) }
                return
            }
        }
        // Pitch right around the climber so they immediately get blizzard & avalanche shelter
        val forwardX = sin(yawRad)
        val forwardZ = -cos(yawRad)
        val resolved = WorldData.resolveMovement(
            playerX, playerY, playerZ,
            playerX + forwardX * 0.65f, playerZ + forwardZ * 0.65f,
            st.caveGateUnlocked, st.cliffClimbed
        )
        tentX = resolved.x
        tentY = resolved.y
        tentZ = resolved.z
        tentYawRad = yawRad
        tentPitched = true
        audioEngine.triggerPickup()
        showToast(
            if (lang == AppLanguage.NEPALI) "हिमआँधी टेन्ट गाडियो! भित्र बस्नुहोस् — आँधी र हिमपहिरोबाट सुरक्षित!"
            else "Emergency Tent pitched! Stay inside to warm up & block whiteouts/avalanches."
        )
        _uiState.update { it.copy(tentPitched = true, insideTent = true) }
    }

    fun brewSherpaTea() {
        val st = _uiState.value
        val lang = st.settings.language
        if (!st.isNearFire) {
            showToast(if (lang == AppLanguage.NEPALI) "चिया पकाउन बलेको आगो नजिक जानुहोस्!" else "Stand near a lit campfire to brew Sherpa Tea!")
            return
        }
        if (teaBrewCooldown > 0f) {
            showToast(if (lang == AppLanguage.NEPALI) "चिया उम्लिँदैछ..." else "Brewing kettle cooling...")
            return
        }
        val currentTea = st.inventory.firstOrNull { it.type == ItemType.WARM_TEA }?.quantity ?: 0
        if (currentTea >= 3) {
            showToast(if (lang == AppLanguage.NEPALI) "तपाईंको थर्मस भरिइसकेको छ (३/३ चिया)!" else "Thermos full (3/3 Warm Sherpa Tea)!")
            return
        }
        teaBrewCooldown = 4.0f
        addItem(ItemType.WARM_TEA, 1)
        audioEngine.triggerTeaBrewOrSip()
        showToast(
            if (lang == AppLanguage.NEPALI) "तातो शेर्पा चिया तयार भयो (+१)! चिसोमा पिउन बेल्टमा थिच्नुहोस्।"
            else "Brewed steaming Sherpa Tea (+1)! Sip from your belt to restore warmth."
        )
    }

    fun drinkWarmTea() {
        val st = _uiState.value
        val lang = st.settings.language
        val qty = st.inventory.firstOrNull { it.type == ItemType.WARM_TEA }?.quantity ?: 0
        if (qty <= 0) {
            if (st.isNearFire) {
                brewSherpaTea()
            } else {
                showToast(if (lang == AppLanguage.NEPALI) "चिया सकियो! आगो नजिक गएर शेर्पा चिया पकाउनुहोस्।" else "No Sherpa Tea left! Brew more at a lit campfire.")
            }
            return
        }
        consumeItem(ItemType.WARM_TEA, 1)
        warmTeaBuffSec = 25f
        audioEngine.triggerTeaBrewOrSip()
        _uiState.update {
            it.copy(
                bodyTempC = (it.bodyTempC + 2.6f).coerceAtMost(37.2f),
                stamina = (it.stamina + 50f).coerceAtMost(100f),
                health = (it.health + 18f).coerceAtMost(100f),
                warmTeaBuffSec = warmTeaBuffSec
            )
        }
        showToast(
            if (lang == AppLanguage.NEPALI) "तातो शेर्पा चिया पियो (+२.६°C न्यानो, २५ से. चिसो सुरक्षा)!"
            else "Sipped Warm Sherpa Tea (+2.6°C Warmth, 25s Cold Shield)!"
        )
    }

    fun toggleLanguage() {
        val nextLang = _uiState.value.settings.language.toggle()
        voiceGuide.stopSpeaking()
        updateSettings { it.copy(language = nextLang) }
        audioEngine.triggerClick()
        if (nextLang == AppLanguage.NEPALI) {
            showToast("भाषा: नेपाली")
        } else {
            showToast("Language: English")
        }
    }

    fun toggleVoiceGuide() {
        val nextEnabled = !_uiState.value.settings.voiceGuideEnabled
        updateSettings { it.copy(voiceGuideEnabled = nextEnabled) }
        val lang = _uiState.value.settings.language
        if (!nextEnabled) {
            voiceGuide.stopSpeaking()
            showToast(if (lang == AppLanguage.NEPALI) "भ्वाइस निर्देशन बन्द" else "Voice Guide muted")
        } else {
            showToast(if (lang == AppLanguage.NEPALI) "स्टुडियो भ्वाइस चालु" else "Studio Voice ON")
        }
    }

    fun speakRadioMessage(messageId: Long, text: String, language: AppLanguage) {
        val cur = voiceGuide.playbackState.value
        val samePlaying = (cur is com.example.engine.VoicePlaybackState.Playing && cur.messageId == messageId) ||
            (cur is com.example.engine.VoicePlaybackState.Generating && cur.messageId == messageId)
        if (samePlaying) {
            voiceGuide.stopSpeaking()
        } else {
            voiceGuide.speak(
                text = text,
                language = language,
                force = true,
                messageId = messageId,
                bypassEnabledCheck = true
            )
        }
    }

    fun stopVoicePlayback() {
        voiceGuide.stopSpeaking()
    }

    fun cycleCameraMode() {
        setCameraMode(_uiState.value.cameraMode.next())
    }

    fun setCameraMode(mode: CameraMode) {
        tutorialCameraOrLightUsed = true
        val lang = _uiState.value.settings.language
        _uiState.update { it.copy(cameraMode = mode) }
        audioEngine.triggerClick()
        showToast(LocalizedText.cameraFull(mode, lang))
    }

    fun useOxygenQuick() {
        val hasO2 = _uiState.value.inventory.any { it.type == ItemType.OXYGEN_CANISTER && it.quantity > 0 }
        if (hasO2) {
            useInventoryItem(ItemType.OXYGEN_CANISTER)
        } else {
            val lang = _uiState.value.settings.language
            showToast(
                if (lang == AppLanguage.NEPALI) "अक्सिजन बोतल छैन — एकछिन रोकिनुहोस् वा आगो नजिक जानुहोस्"
                else "No Oxygen Canisters — rest briefly or warm by a fire to recover O₂"
            )
        }
    }

    fun speakCurrentGuidance(force: Boolean = true) {
        val st = _uiState.value
        val lang = st.settings.language
        if (force && !st.settings.voiceGuideEnabled) {
            updateSettings { it.copy(voiceGuideEnabled = true) }
        }
        val wp = computeActiveWaypoint(st)
        val distM = WorldData.dist2D(playerX, playerZ, wp.x, wp.z).roundToInt()
        val relDeg = computeRelativeAngleDeg(wp.x, wp.z)
        val dirPhrase = LocalizedText.directionSpoken(relDeg, lang)

        val spoken = if (lang == AppLanguage.NEPALI) {
            when {
                st.yetiState == YetiState.CHASING || st.yetiState == YetiState.ATTACKING ->
                    "खतरा! येती तपाईंको पछाडि दौडिरहेको छ! टर्च बन्द गर्नुहोस्, सुरक्षित ठाउँमा भाग्नुहोस् वा ढुङ्गा फ्याँकेर ध्यान मोड्नुहोस्!"
                st.yetiDistance < 24f ->
                    "सावधान! येती ${st.yetiDistance.roundToInt()} मिटर नजिक छ। टर्च बन्द गरेर झुकेर बिस्तारै हिँड्नुहोस्।"
                st.oxygen < 32f ->
                    "चेतावनी! अक्सिजन ${st.oxygen.toInt()} प्रतिशत मात्र बाँकी छ। एकछिन रोकिनुहोस् वा अक्सिजन बोतल प्रयोग गर्नुहोस्।"
                st.bodyTempC < 34.4f ->
                    "शरीर धेरै चिसो हुँदैछ! नजिकको आगोतिर जानुहोस्।"
                st.nearbyPrompt != null ->
                    "तपाईंको अगाडि ${st.nearbyPrompt} छ। अहिले तलको सुन्तला बटन थिच्नुहोस्।"
                else ->
                    "$dirPhrase $distM मिटर हिँड्नुहोस्। चम्किलो बाटो पछ्याएर ${wp.label} तर्फ जानुहोस्।"
            }
        } else {
            when {
                st.yetiState == YetiState.CHASING || st.yetiState == YetiState.ATTACKING ->
                    "Danger! The Yeti is chasing you! Turn off your flashlight, sprint to cover, or throw a cave stone to distract it."
                st.yetiDistance < 24f ->
                    "Careful, the Yeti is ${st.yetiDistance.roundToInt()} meters away. Turn off your flashlight, crouch, and move quietly."
                st.oxygen < 32f ->
                    "Warning, your oxygen is low at ${st.oxygen.toInt()} percent. Pause to breathe or use an Oxygen Canister."
                st.bodyTempC < 34.4f ->
                    "Your body temperature is dropping fast. Move toward a campfire to warm up."
                st.nearbyPrompt != null ->
                    "Right beside you is ${st.nearbyPrompt}. Tap the orange Interact button now."
                else ->
                    "Head $dirPhrase for $distM meters toward ${wp.label}. ${wp.spokenHint}"
            }
        }
        showSubtitle(spoken, 5.2f)
        voiceGuide.speak(spoken, language = lang, force = force, bypassEnabledCheck = force)
    }

    private fun syncMenuAudio() {
        val st = _uiState.value
        if (st.screen == AppScreen.MAIN_MENU) {
            if (st.settings.menuMusicEnabled) {
                audioEngine.start()
                audioEngine.updateParams(
                    AudioParams(
                        active = true,
                        isMenuMusic = true,
                        masterVolume = st.settings.masterVolume,
                        musicVolume = st.settings.musicVolume,
                        sfxVolume = st.settings.sfxVolume
                    )
                )
            } else {
                audioEngine.updateParams(AudioParams(active = false, isMenuMusic = false))
            }
        }
    }

    fun applyLookDelta(dxPixels: Float, dyPixels: Float) {
        if (_uiState.value.isPaused || collapseTimer > 0f) return
        manualLookCooldown = 2.4f
        val sens = 0.0042f * _uiState.value.settings.lookSensitivity
        yawRad += dxPixels * sens
        pitchRad = (pitchRad - dyPixels * sens).coerceIn(-1.22f, 1.22f)
    }

    fun toggleFlashlight() {
        val st = _uiState.value
        if (!st.hasFlashlight) {
            showToast("Find your dropped flashlight first!")
            return
        }
        tutorialCameraOrLightUsed = true
        if (st.flashlightBattery <= 0.5f && !st.flashlightOn) {
            showToast("Flashlight battery depleted — recharge in Inventory")
            return
        }
        audioEngine.triggerClick()
        _uiState.update { it.copy(flashlightOn = !it.flashlightOn) }
    }

    fun toggleCrouch() {
        crouchToggled = !crouchToggled
        _uiState.update { it.copy(isCrouching = crouchToggled) }
    }

    fun requestJump() {
        jumpRequested = true
    }

    fun rechargeFlashlightQuick() {
        val hasBattery = _uiState.value.inventory.any { it.type == ItemType.BATTERY && it.quantity > 0 }
        if (hasBattery) {
            useInventoryItem(ItemType.BATTERY)
        } else {
            showToast("No spare Lithium Batteries in backpack")
        }
    }

    fun throwDistractionStone() {
        val st = _uiState.value
        if (st.isPaused || st.screen != AppScreen.PLAYING) return
        val lang = st.settings.language
        val hasStone = st.inventory.any { it.type == ItemType.DISTRACTION_STONE && it.quantity > 0 }
        if (!hasStone) {
            showToast(if (lang == AppLanguage.NEPALI) "फ्याँक्ने गुफाको ढुङ्गा छैन" else "No Cave Stones to throw")
            return
        }
        consumeItem(ItemType.DISTRACTION_STONE, 1)
        val impactX = (playerX + sin(yawRad) * 11f).coerceIn(-16f, 16f)
        val impactZ = (playerZ - cos(yawRad) * 11f).coerceIn(-248f, -56f)
        audioEngine.triggerRockHit()
        yetiAI.notifySound(SoundStimulus(impactX, impactZ, loudnessRadius = 38f, priority = 2), st.settings.difficulty)
        showToast(if (lang == AppLanguage.NEPALI) "ढुङ्गा फ्याँकियो — येतीको ध्यान मोडियो!" else "Threw Cave Stone — Yeti distracted!")
        showSubtitle(
            if (lang == AppLanguage.NEPALI) "गुफाको भित्तामा तेज आवाज गुन्जियो..."
            else "A sharp echo bounces off the cavern wall...",
            3.0f
        )
    }

    fun igniteEmergencyFlare() {
        val st = _uiState.value
        if (st.isPaused || st.screen != AppScreen.PLAYING || collapseTimer > 0f) return
        val lang = st.settings.language
        val hasFlare = st.inventory.any { it.type == ItemType.EMERGENCY_FLARE && it.quantity > 0 }
        if (!hasFlare) {
            showToast(if (lang == AppLanguage.NEPALI) "आकस्मिक फ्लेयर बाँकी छैन" else "No Emergency Flares left")
            return
        }
        consumeItem(ItemType.EMERGENCY_FLARE, 1)
        val fx = playerX + sin(yawRad) * 1.8f
        val fz = playerZ - cos(yawRad) * 1.8f
        val resolved = WorldData.resolveMovement(playerX, playerY, playerZ, fx, fz, st.caveGateUnlocked, st.cliffClimbed)
        flareX = resolved.x
        flareY = resolved.y
        flareZ = resolved.z
        flareTimer = 7.5f
        flareFlashAlpha = 0.72f
        audioEngine.triggerFlare()
        vibrateHazard(140L)

        val stunned = yetiAI.stunByFlare(flareX, flareZ)
        _uiState.update {
            it.copy(
                bodyTempC = (it.bodyTempC + 0.8f).coerceAtMost(37.2f),
                fearLevel = (it.fearLevel - 35f).coerceAtLeast(0f),
                flareActiveRemainingSec = flareTimer,
                flareFlashAlpha = flareFlashAlpha
            )
        }
        if (stunned) {
            vibrateHazard(240L)
            showCinematicBanner(
                if (lang == AppLanguage.NEPALI) "येती फ्लेयरले अन्धो भयो!" else "YETI BLINDED BY FLARE!",
                if (lang == AppLanguage.NEPALI) "६ सेकेन्ड छ — तुरुन्तै सुरक्षित ठाउँमा भाग्नुहोस्!" else "6 seconds — sprint past or hide while it recoils!",
                3.4f
            )
            showToast(if (lang == AppLanguage.NEPALI) "फ्लेयरले येतीलाई अन्धो बनायो!" else "Yeti stunned for 6s — run!")
        } else {
            showToast(if (lang == AppLanguage.NEPALI) "रातो फ्लेयर बल्यो — बाटो उज्यालो भयो!" else "Emergency Flare ignited (+Warmth & Light)")
        }
    }

    fun useBestMedkitQuick() {
        val st = _uiState.value
        val lang = st.settings.language
        when {
            st.inventory.any { it.type == ItemType.MED_SUPPLIES && it.quantity > 0 } ->
                useInventoryItem(ItemType.MED_SUPPLIES)
            st.inventory.any { it.type == ItemType.FIRST_AID && it.quantity > 0 } ->
                useInventoryItem(ItemType.FIRST_AID)
            st.inventory.any { it.type == ItemType.RATION_FOOD && it.quantity > 0 } ->
                useInventoryItem(ItemType.RATION_FOOD)
            else ->
                showToast(if (lang == AppLanguage.NEPALI) "झोलामा औषधि वा खानेकुरा छैन" else "No Medkits or Rations in backpack")
        }
    }

    fun useIceAxe() {
        val st = _uiState.value
        val lang = st.settings.language
        if (!st.hasIceAxe && st.inventory.none { it.type == ItemType.ICE_AXE }) {
            showToast(
                if (lang == AppLanguage.NEPALI) "पहिले हिउँको बाटो वा बरफ सुरुङबाट आइस बन्चरो संकलन गर्नुहोस्"
                else "Find the Mountaineering Ice Axe on the Snowstorm ridge or Ice Tunnel first"
            )
            return
        }
        // If standing right beside a sheer ice wall or exit ice cliff, climb immediately!
        val nearbyObj = st.nearbyInteractableId?.let { id -> WorldData.interactables.firstOrNull { it.id == id } }
        if (nearbyObj != null && (nearbyObj.kind == InteractableKind.CLIMB_ICE_WALL || nearbyObj.kind == InteractableKind.CLIMB_CLIFF)) {
            interactWithNearby()
            return
        }
        if (iceAxeCooldown > 0.05f) return
        if (st.stamina < 10f) {
            showToast(if (lang == AppLanguage.NEPALI) "बन्चरो चलाउन शक्ति (Stamina) कम छ!" else "Too exhausted to swing Ice Axe!")
            return
        }

        iceAxeSwingTimer = 0.42f
        iceAxeCooldown = 1.45f
        iceAxeParryWindow = 0.48f
        _uiState.update { it.copy(stamina = (it.stamina - 10f).coerceAtLeast(0f)) }

        val parried = yetiAI.parryWithIceAxe(playerX, playerZ)
        if (parried) {
            iceAxeFlashAlpha = 0.85f
            audioEngine.triggerIceAxeStrike(hitSolid = true)
            audioEngine.triggerRoar()
            vibrateHazard(260L)
            _uiState.update {
                it.copy(
                    fearLevel = (it.fearLevel - 28f).coerceAtLeast(0f),
                    iceAxeSwingFlashAlpha = iceAxeFlashAlpha
                )
            }
            showCinematicBanner(
                if (lang == AppLanguage.NEPALI) "येतीको आक्रमण रोकियो!" else "YETI AMBUSH PARRIED!",
                if (lang == AppLanguage.NEPALI) "आइस बन्चरोले येतीलाई पछाडि धकेल्यो — ३.८ सेकेन्डमा भाग्नुहोस्!" else "Steel ice pick drove the Yeti back! Sprint away while it staggers!",
                3.2f
            )
            showToast(if (lang == AppLanguage.NEPALI) "आइस बन्चरोले येतीलाई चोट पुर्‍यायो!" else "Ice Axe parry staggered the Yeti!")
        } else {
            audioEngine.triggerIceAxeStrike(hitSolid = false)
            yetiAI.notifySound(SoundStimulus(playerX, playerZ, 9f), st.settings.difficulty)
            showToast(
                if (lang == AppLanguage.NEPALI) "बन्चरो तयार छ — येती नजिक आउँदा वा बरफ भित्तामा प्रयोग गर्नुहोस्"
                else "Ice Axe swung — use near sheer ice walls or to parry Yeti ambushes"
            )
        }
    }

    fun interactWithNearby() {
        val st = _uiState.value
        val lang = st.settings.language
        val id = st.nearbyInteractableId ?: return
        val obj = WorldData.interactables.firstOrNull { it.id == id } ?: return

        when (obj.kind) {
            InteractableKind.PICKUP_ITEM -> {
                val type = obj.itemType ?: return
                audioEngine.triggerPickup()
                if (type == ItemType.FLASHLIGHT) {
                    addItem(ItemType.FLASHLIGHT, 1)
                    _uiState.update {
                        it.copy(
                            hasFlashlight = true,
                            flashlightOn = true,
                            flashlightBattery = 48f,
                            collectedInteractables = it.collectedInteractables + obj.id
                        )
                    }
                    showToast("Recovered Damaged Flashlight (48% Battery)")
                    checkMission3Completion()
                } else if (type == ItemType.BACKPACK) {
                    addItem(ItemType.BACKPACK, 1)
                    addItem(ItemType.FIRST_AID, 1)
                    addItem(ItemType.CLIMBING_ROPE, 1)
                    addItem(ItemType.BROKEN_RADIO, 1)
                    _uiState.update { it.copy(collectedInteractables = it.collectedInteractables + obj.id) }
                    showToast("Recovered Backpack, Rope, Broken Radio & First-Aid Kit!")
                    checkMission3Completion()
                } else if (type == ItemType.ICE_AXE) {
                    addItem(ItemType.ICE_AXE, 1)
                    audioEngine.triggerIceAxeStrike(hitSolid = true)
                    _uiState.update {
                        it.copy(
                            hasIceAxe = true,
                            collectedInteractables = it.collectedInteractables + "item_ice_axe_ridge" + "item_ice_axe_tunnel"
                        )
                    }
                    showCinematicBanner(
                        if (lang == AppLanguage.NEPALI) "हिमाली आइस बन्चरो प्राप्त!" else "MOUNTAINEERING ICE AXE ACQUIRED",
                        if (lang == AppLanguage.NEPALI) "ठाडो बरफको भित्ता चढ्नुहोस् र येतीको आकस्मिक आक्रमण रोक्नुहोस्!" else "Scale sheer ice walls and parry sudden Yeti ambushes from your survival belt!",
                        4.2f
                    )
                    showToast(
                        if (lang == AppLanguage.NEPALI) "आइस बन्चरो झोला र बेल्टमा थपियो!"
                        else "Ice Axe equipped — ready for sheer ice walls & Yeti defense!"
                    )
                } else {
                    addItem(type, obj.itemQuantity)
                    _uiState.update { it.copy(collectedInteractables = it.collectedInteractables + obj.id) }
                    showToast("Collected ${type.displayName}${if (obj.itemQuantity > 1) " x${obj.itemQuantity}" else ""}")
                }
                yetiAI.notifySound(SoundStimulus(playerX, playerZ, 12f), st.settings.difficulty)
            }

            InteractableKind.READ_NOTE -> {
                val note = obj.noteId?.let { WorldData.getNoteById(it) } ?: return
                audioEngine.triggerPickup()
                val alreadyHas = st.collectedNotes.any { it.id == note.id }
                val updatedNotes = if (alreadyHas) st.collectedNotes else st.collectedNotes + note
                _uiState.update {
                    it.copy(
                        collectedNotes = updatedNotes,
                        collectedInteractables = it.collectedInteractables + obj.id,
                        activeNote = note,
                        overlay = ActiveOverlay.NOTE_READER,
                        isPaused = true
                    )
                }
                if (note.id == "note_5" && st.currentMission.number < 7) {
                    advanceMission(MissionId.M7_ESCAPE)
                }
            }

            InteractableKind.CAMPFIRE -> {
                if (obj.id in st.litCampfires) {
                    showToast("Campfire is burning warmly (+Body Temperature)")
                    return
                }
                val hasMatches = st.inventory.any { it.type == ItemType.MATCHES && it.quantity > 0 }
                if (!hasMatches) {
                    showToast("Requires Stormproof Matches (found in Snowstorm Zone or Camp)")
                    // Also allow emergency spark if player somehow missed matches in Snowstorm Zone so they're never soft-locked!
                    addItem(ItemType.MATCHES, 1)
                    showToast("Scavenged dry matches beside the fire ring — tap Interact again to light!")
                    return
                }
                audioEngine.triggerPickup()
                _uiState.update { it.copy(litCampfires = it.litCampfires + obj.id) }
                showToast("Campfire ignited! Stay close to recover warmth & O₂.")
                showSubtitle("Warmth radiates through the freezing cavern. The Yeti dislikes open flames.", 4.5f)
                saveToSlot(0, silent = true)
            }

            InteractableKind.EXAMINE_FOOTPRINTS -> {
                _uiState.update { it.copy(collectedInteractables = it.collectedInteractables + obj.id) }
                triggerFirstYetiEncounter()
            }

            InteractableKind.EXAMINE_CARVINGS -> {
                _uiState.update {
                    it.copy(
                        templeCarvingsExamined = true,
                        collectedInteractables = it.collectedInteractables + obj.id
                    )
                }
                audioEngine.triggerPickup()
                showCinematicBanner(
                    "ANCIENT GUARDIAN MURALS",
                    "The carvings show a towering white sentinel sealing a glowing mountain heart. Look WEST for a hidden arch.",
                    6.0f
                )
                showSubtitle("The Yeti isn't hunting for sport... it's guarding something ancient. There's a hidden passage to the West!", 6.0f)
                if (st.currentMission.number < 7) {
                    advanceMission(MissionId.M7_ESCAPE)
                }
                saveToSlot(0, silent = true)
            }

            InteractableKind.SECRET_ALTAR -> {
                val note = obj.noteId?.let { WorldData.getNoteById(it) }
                audioEngine.triggerPickup()
                addItem(ItemType.GUARDIAN_TABLET, 1)
                _uiState.update {
                    val notes = if (note != null && it.collectedNotes.none { n -> n.id == note.id }) it.collectedNotes + note else it.collectedNotes
                    it.copy(
                        secretChamberFound = true,
                        collectedNotes = notes,
                        collectedInteractables = it.collectedInteractables + obj.id,
                        activeNote = note,
                        overlay = if (note != null) ActiveOverlay.NOTE_READER else ActiveOverlay.NONE,
                        isPaused = note != null
                    )
                }
                showToast("Secret Chamber Discovered! Ancient Guardian Tablet acquired.")
                saveToSlot(0, silent = true)
            }

            InteractableKind.CAVE_GATE -> {
                if (st.caveGateUnlocked) return
                val hasKey = st.inventory.any { it.type == ItemType.CAVE_GATE_KEY }
                if (!hasKey) {
                    showToast("Locked! Find the Ancient Iron Key at the Cave Temple altar (Area 7).")
                    return
                }
                audioEngine.triggerImpact()
                _uiState.update {
                    it.copy(
                        caveGateUnlocked = true,
                        collectedInteractables = it.collectedInteractables + obj.id
                    )
                }
                showToast("Ancient Cave Gate unlocked!")
                showSubtitle("Cold Himalayan air rushes in! The mountain exit is just ahead!", 4.5f)
                yetiAI.triggerFinalChase(playerX, playerZ)
                audioEngine.triggerRoar()
                vibrateHazard(220L)
                saveToSlot(0, silent = true)
            }

            InteractableKind.CLIMB_ICE_WALL -> {
                val hasAxe = st.hasIceAxe || st.inventory.any { it.type == ItemType.ICE_AXE }
                if (!hasAxe) {
                    showToast(
                        if (lang == AppLanguage.NEPALI) "यो ठाडो बरफ भित्ता चढ्न हिमाली आइस बन्चरो चाहिन्छ!"
                        else "Requires Mountaineering Ice Axe to scale sheer glacial ice!"
                    )
                    return
                }
                iceAxeSwingTimer = 0.48f
                iceAxeFlashAlpha = 0.45f
                audioEngine.triggerIceAxeStrike(hitSolid = true)
                vibrateHazard(160L)
                when (obj.id) {
                    "ice_wall_lake_west" -> {
                        playerX = -12.2f
                        playerY = 0f
                        playerZ = -162.5f
                        showCinematicBanner(
                            if (lang == AppLanguage.NEPALI) "बरफको भित्ता पार गरियो!" else "SCALED GLACIAL ICE WALL",
                            if (lang == AppLanguage.NEPALI) "आइस बन्चरोले येतीको पुल छल्दै सुरक्षित पश्चिमी किनारामा पुगियो।" else "Ice Axe anchored cleanly — bypassed the exposed lake bridge!",
                            3.6f
                        )
                    }
                    "ice_wall_yeti_bypass" -> {
                        playerX = 12.2f
                        playerY = 0f
                        playerZ = -242.5f
                        showCinematicBanner(
                            if (lang == AppLanguage.NEPALI) "येतीको इलाका बाइपास!" else "SCALED EASTERN ICE RIDGE",
                            if (lang == AppLanguage.NEPALI) "आइस बन्चरोले ठाडो बरफ चढ्दै गुफाको निकास ढोका नजिक पुगियो।" else "Anchored up the sheer ice face toward the exit gate!",
                            3.6f
                        )
                    }
                }
                _uiState.update { it.copy(stamina = (it.stamina - 14f).coerceAtLeast(10f)) }
                saveToSlot(0, silent = true)
            }

            InteractableKind.CLIMB_CLIFF -> {
                val hasRope = st.inventory.any { it.type == ItemType.CLIMBING_ROPE }
                val hasAxe = st.hasIceAxe || st.inventory.any { it.type == ItemType.ICE_AXE }
                if (!hasRope && !hasAxe) {
                    showToast(
                        if (lang == AppLanguage.NEPALI) "चढ्नको लागि आइस बन्चरो वा पर्वतारोहण डोरी चाहिन्छ!"
                        else "Need Mountaineering Ice Axe or Climbing Rope to climb the sheer cliff!"
                    )
                    return
                }
                if (hasAxe) {
                    iceAxeSwingTimer = 0.50f
                    audioEngine.triggerIceAxeStrike(hitSolid = true)
                } else {
                    audioEngine.triggerPickup()
                }
                vibrateHazard(180L)
                playerX = 0f
                playerY = 6.6f
                playerZ = -265.5f
                _uiState.update {
                    it.copy(
                        cliffClimbed = true,
                        collectedInteractables = it.collectedInteractables + obj.id
                    )
                }
                showCinematicBanner(
                    if (lang == AppLanguage.NEPALI) "उद्धार शिखरमा पुगियो!" else "ASCENDED TO RESCUE OVERLOOK",
                    if (lang == AppLanguage.NEPALI) "रेडियो टावरमा पुगेर उद्धार संकेत पठाउनुहोस्!" else "Reach the Radio Relay Tower and transmit your rescue beacon!",
                    4.5f
                )
                showSubtitle("Made it up the sheer ice wall! Now reach the relay mast and signal Lukla Rescue!", 4.5f)
                saveToSlot(0, silent = true)
            }

            InteractableKind.RADIO_TOWER -> {
                if (st.rescueSignalSent) return
                val hasRestored = st.radioRestored || st.inventory.any { it.type == ItemType.RESTORED_RADIO }
                if (!hasRestored) {
                    // Check if player has both components and auto-combine for smooth UX!
                    val hasA = st.inventory.any { it.type == ItemType.RADIO_COMP_A }
                    val hasB = st.inventory.any { it.type == ItemType.RADIO_COMP_B }
                    if (hasA && hasB) {
                        combineItems(ItemType.RADIO_COMP_A, ItemType.RADIO_COMP_B)
                    } else {
                        showToast("Radio still broken! Collect Transceiver Coil (Camp) + Antenna (Yeti Territory) and Combine in Inventory.")
                        return
                    }
                }
                audioEngine.triggerPickup()
                _uiState.update {
                    it.copy(
                        rescueSignalSent = true,
                        collectedInteractables = it.collectedInteractables + obj.id
                    )
                }
                showCinematicBanner(
                    "RESCUE SIGNAL TRANSMITTED — 121.5 MHz",
                    "Chopper inbound! Run to the burning red Extraction Flare ahead!",
                    5.0f
                )
                showSubtitle("Lukla Rescue: 'We copy your beacon! Proceed to the ridge flare immediately!'", 5.5f)
                saveToSlot(0, silent = true)
            }

            InteractableKind.RESCUE_EXTRACTION -> {
                if (!st.rescueSignalSent) {
                    showToast("Transmit the Rescue Beacon at the Radio Tower right behind you first!")
                    return
                }
                val ending = when {
                    st.secretChamberFound && st.inventory.any { it.type == ItemType.GUARDIAN_TABLET } ->
                        EndingType.ENDING_D_SECRET
                    st.templeCarvingsExamined && st.collectedNotes.size >= 4 ->
                        EndingType.ENDING_C_DISCOVERY
                    else ->
                        EndingType.ENDING_A_SURVIVAL
                }
                triggerEnding(ending)
            }

            InteractableKind.SUPPLY_CRATE -> Unit
        }
    }

    fun useInventoryItem(type: ItemType) {
        val st = _uiState.value
        val entry = st.inventory.firstOrNull { it.type == type } ?: return
        if (entry.quantity <= 0) return

        when (type) {
            ItemType.FIRST_AID -> {
                consumeItem(type, 1)
                _uiState.update { it.copy(health = (it.health + 35f).coerceAtMost(100f)) }
                audioEngine.triggerPickup()
                showToast("Used Small First-Aid Kit (+35 Health)")
            }
            ItemType.MED_SUPPLIES -> {
                consumeItem(type, 1)
                _uiState.update {
                    it.copy(
                        health = (it.health + 55f).coerceAtMost(100f),
                        bodyTempC = (it.bodyTempC + 1.5f).coerceAtMost(37.2f)
                    )
                }
                audioEngine.triggerPickup()
                showToast("Used Expedition Medkit (+55 Health, +1.5°C Warmth)")
            }
            ItemType.WATER_BOTTLE -> {
                consumeItem(type, 1)
                _uiState.update { it.copy(stamina = (it.stamina + 65f).coerceAtMost(100f)) }
                audioEngine.triggerPickup()
                showToast("Drank Electrolyte Water (+65 Stamina)")
            }
            ItemType.RATION_FOOD -> {
                consumeItem(type, 1)
                _uiState.update {
                    it.copy(
                        health = (it.health + 20f).coerceAtMost(100f),
                        stamina = (it.stamina + 35f).coerceAtMost(100f),
                        bodyTempC = (it.bodyTempC + 1.0f).coerceAtMost(37.2f)
                    )
                }
                audioEngine.triggerPickup()
                showToast("Ate Alpine Ration Bar (+20 HP, +35 Stamina, +1°C)")
            }
            ItemType.BATTERY -> {
                consumeItem(type, 1)
                _uiState.update { it.copy(flashlightBattery = (it.flashlightBattery + 55f).coerceAtMost(100f)) }
                audioEngine.triggerClick()
                showToast("Recharged Flashlight (+55% Battery)")
            }
            ItemType.OXYGEN_CANISTER -> {
                consumeItem(type, 1)
                _uiState.update {
                    it.copy(
                        oxygen = (it.oxygen + 55f).coerceAtMost(100f),
                        stamina = (it.stamina + 20f).coerceAtMost(100f)
                    )
                }
                audioEngine.triggerPickup()
                showToast("Inhaled Alpine Oxygen (+55% O₂, +20 Stamina)")
            }
            ItemType.DISTRACTION_STONE -> {
                closeOverlay()
                throwDistractionStone()
            }
            ItemType.EMERGENCY_FLARE -> {
                closeOverlay()
                igniteEmergencyFlare()
            }
            ItemType.ICE_AXE -> {
                closeOverlay()
                useIceAxe()
            }
            ItemType.BIVOUAC_TENT -> {
                closeOverlay()
                toggleBivouacTent()
            }
            ItemType.WARM_TEA -> {
                closeOverlay()
                drinkWarmTea()
            }
            else -> showToast("${type.displayName} is equipped or used automatically when interacting.")
        }
    }

    fun combineItems(first: ItemType, second: ItemType): Boolean {
        val pair = setOf(first, second)
        val radioParts = setOf(ItemType.BROKEN_RADIO, ItemType.RADIO_COMP_A, ItemType.RADIO_COMP_B)
        if (pair.all { it in radioParts }) {
            val inv = _uiState.value.inventory
            val hasBroken = inv.any { it.type == ItemType.BROKEN_RADIO }
            val hasA = inv.any { it.type == ItemType.RADIO_COMP_A }
            val hasB = inv.any { it.type == ItemType.RADIO_COMP_B }
            if (hasBroken && hasA && hasB) {
                consumeItem(ItemType.BROKEN_RADIO, 1)
                consumeItem(ItemType.RADIO_COMP_A, 1)
                consumeItem(ItemType.RADIO_COMP_B, 1)
                addItem(ItemType.RESTORED_RADIO, 1)
                _uiState.update { it.copy(radioRestored = true) }
                audioEngine.triggerPickup()
                showToast("Combined! Emergency Radio restored to 121.5 MHz!")
                return true
            } else {
                showToast("Need Broken Radio + Transceiver Coil (Camp) + Satellite Antenna (Yeti Territory) to repair.")
                return false
            }
        }
        showToast("These items cannot be combined.")
        return false
    }

    fun dropInventoryItem(type: ItemType) {
        if (!type.droppable) {
            showToast("Cannot drop critical expedition equipment.")
            return
        }
        consumeItem(type, 1)
        showToast("Dropped ${type.displayName}")
    }

    fun buildLiveAiTelemetry(): String {
        val st = _uiState.value
        val invSummary = st.inventory.joinToString(", ") { "${it.type.displayName} x${it.quantity}" }
        val notesSummary = st.collectedNotes.joinToString(" | ") { "${it.title}: ${it.body.take(120)}..." }
        return """
            [LIVE EXPEDITION TELEMETRY]
            Location: ${st.currentArea.title} (${st.currentArea.subtitle})
            Current Mission: ${st.currentMission.title} — ${st.currentMission.objectiveText}
            Vitals: Health ${st.health.toInt()}%, Stamina ${st.stamina.toInt()}%, Oxygen ${st.oxygen.toInt()}%, Body Temp ${"%.1f".format(st.bodyTempC)}°C, Flashlight ${st.flashlightBattery.toInt()}% (${if (st.flashlightOn) "ON" else "OFF"}), Fear ${st.fearLevel.toInt()}%
            Stealth Status: ${if (st.isHiding) "Hiding in alcove" else if (st.isCrouching) "Crouching" else "Standing"} | Near Campfire: ${st.isNearFire}
            Yeti Threat Sensor: State=${st.yetiState.label}, Distance=${if (st.yetiDistance > 100f) "Out of range" else "${st.yetiDistance.toInt()}m"}
            Inventory: $invSummary
            Discovered Areas: ${st.discoveredAreas.size}/9 | Notes & Journals Collected: ${st.collectedNotes.size}/${WorldData.loreNotes.size} | Secret Chamber: ${st.secretChamberFound} | Radio Restored: ${st.radioRestored}
            Notes Excerpts: ${notesSummary.ifBlank { "None collected yet" }}
        """.trimIndent()
    }

    private fun checkMission3Completion() {
        val st = _uiState.value
        val gotFlash = "item_damaged_flashlight" in st.collectedInteractables
        val gotPack = "item_backpack_recovery" in st.collectedInteractables
        if (gotFlash && gotPack && st.currentMission.number < 4) {
            advanceMission(MissionId.M4_WATCHING)
            showSubtitle("Equipment recovered. Follow the ice tunnel north—there are fresh tracks ahead.", 4.5f)
            saveToSlot(0, silent = true)
        }
    }

    private fun triggerFirstYetiEncounter() {
        if (firstEncounterTriggered) return
        firstEncounterTriggered = true
        flashlightFlickerTimer = 4.2f
        yetiAI.triggerFirstSighting()
        audioEngine.triggerRoar()
        vibrateHazard(260L)
        showCinematicBanner(
            "SOMETHING IS WATCHING",
            "Enormous clawed footprints lead into the cavern. Turn OFF your flashlight and crouch behind cover!",
            5.5f
        )
        val lang = _uiState.value.settings.language
        showSubtitle("God... look down the tunnel! That silhouette—it's real! Keep your light OFF and crouch!", 6.0f)
        if (_uiState.value.settings.voiceGuideEnabled) {
            voiceGuide.speak(LocalizedText.firstYetiSpeech(lang), language = lang, force = true)
        }
        advanceMission(MissionId.M5_SURVIVE)
        saveToSlot(0, silent = true)
    }

    private fun advanceMission(mission: MissionId) {
        _uiState.update {
            if (mission.number > it.currentMission.number) it.copy(currentMission = mission) else it
        }
    }

    private fun triggerEnding(ending: EndingType) {
        stopLoop()
        viewModelScope.launch {
            repository.recordEnding(ending)
        }
        _uiState.update {
            it.copy(
                screen = AppScreen.ENDING,
                overlay = ActiveOverlay.NONE,
                isPaused = true,
                activeEnding = ending
            )
        }
    }

    private fun addItem(type: ItemType, qty: Int) {
        _uiState.update { st ->
            val list = st.inventory.toMutableList()
            val idx = list.indexOfFirst { it.type == type }
            if (idx >= 0) {
                list[idx] = list[idx].copy(quantity = list[idx].quantity + qty)
            } else {
                list.add(InventoryEntry(type, qty))
            }
            st.copy(inventory = list)
        }
    }

    private fun consumeItem(type: ItemType, qty: Int) {
        _uiState.update { st ->
            val list = st.inventory.toMutableList()
            val idx = list.indexOfFirst { it.type == type }
            if (idx >= 0) {
                val rem = list[idx].quantity - qty
                if (rem <= 0) list.removeAt(idx) else list[idx] = list[idx].copy(quantity = rem)
            }
            st.copy(inventory = list)
        }
    }

    private fun showSubtitle(text: String, durationSec: Float) {
        subtitleTimer = durationSec
        _uiState.update { it.copy(subtitleText = text) }
    }

    private fun showToast(text: String) {
        toastTimer = 3.2f
        _uiState.update { it.copy(toastMessage = text) }
    }

    private fun showCinematicBanner(title: String, subtitle: String, durationSec: Float) {
        _uiState.update { it.copy(cinematicBanner = CinematicBanner(title, subtitle, durationSec)) }
    }

    private fun vibrateHazard(millis: Long) {
        try {
            val ctx = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(millis)
            }
        } catch (_: Exception) {}
    }

    private fun clearInputs() {
        moveForwardInput = 0f
        moveStrafeInput = 0f
        sprintHeld = false
        jumpRequested = false
    }

    private fun resetWorldForNewGame() {
        playerX = 0f
        playerY = 16f
        playerZ = 10f
        playerVy = 0f
        isGrounded = true
        yawRad = 0f
        pitchRad = 0f
        rollRad = 0f
        headBobPhase = 0f
        stepAccum = 0f
        earlyTrailScareTriggered = false
        collapseTriggered = false
        collapseTimer = 0f
        firstEncounterTriggered = false
        flashlightFlickerTimer = 0f
        manualLookCooldown = 0f
        flareTimer = 0f
        flareFlashAlpha = 0f
        snowFootprints.clear()
        nextFootRight = true
        weatherCycleSec = 4f
        lastAnnouncedWeatherPhase = BlizzardPhase.CLEAR
        currentWeatherPhase = BlizzardPhase.CLEAR
        currentBlizzardEtaSec = 36
        currentWhiteoutIntensity = 0f
        currentStormBearingDeg = -35f
        currentWindSpeedKmh = 28
        iceAxeSwingTimer = 0f
        iceAxeCooldown = 0f
        iceAxeParryWindow = 0f
        iceAxeFlashAlpha = 0f
        tentPitched = false
        warmTeaBuffSec = 0f
        teaBrewCooldown = 0f
        avalancheCooldownSec = 26f
        avalancheWarningSec = 0f
        avalancheActiveSec = 0f
        avalancheHitApplied = false
        thinIceStress = 0f
        thinIceCrackCooldown = 0f
        tutorialCameraOrLightUsed = false
        tutorialRadarOrTentUsed = false
        tutorialDismissed = false
        tutorialStep = TrailTutorialStep.MOVE_LOOK
        crouchToggled = false
        playTimeSeconds = 0L
        clearInputs()
        yetiAI.reset()

        val startingInventory = listOf(
            InventoryEntry(ItemType.FLASHLIGHT, 1),
            InventoryEntry(ItemType.BROKEN_RADIO, 1),
            InventoryEntry(ItemType.BACKPACK, 1),
            InventoryEntry(ItemType.CLIMBING_ROPE, 1),
            InventoryEntry(ItemType.BIVOUAC_TENT, 1),
            InventoryEntry(ItemType.WARM_TEA, 1),
            InventoryEntry(ItemType.EMERGENCY_FLARE, 2),
            InventoryEntry(ItemType.FIRST_AID, 1),
            InventoryEntry(ItemType.WATER_BOTTLE, 1),
            InventoryEntry(ItemType.OXYGEN_CANISTER, 1),
            InventoryEntry(ItemType.EXPEDITION_MAP, 1)
        )

        _uiState.update {
            it.copy(
                health = 100f,
                stamina = 100f,
                oxygen = 100f,
                bodyTempC = 36.8f,
                flashlightBattery = 88f,
                flashlightOn = false,
                hasFlashlight = true,
                fearLevel = 4f,
                waypointLabel = "Cave Entrance Shelter",
                waypointDistanceM = 56,
                waypointRelativeAngleDeg = 0f,
                isCrouching = false,
                isSprinting = false,
                isHiding = false,
                isNearFire = false,
                currentArea = AreaId.HIMALAYAN_TRAIL,
                discoveredAreas = setOf(AreaId.HIMALAYAN_TRAIL),
                currentMission = MissionId.M1_EXPEDITION,
                playerX = playerX,
                playerY = playerY,
                playerZ = playerZ,
                playerYawDeg = 0f,
                yetiState = YetiState.SLEEPING,
                yetiDistance = 999f,
                yetiRelativeAngleDeg = 0f,
                ambushWarningLevel = 0f,
                flareActiveRemainingSec = 0f,
                flareFlashAlpha = 0f,
                weatherPhase = BlizzardPhase.CLEAR,
                blizzardEtaSec = 36,
                whiteoutIntensity = 0f,
                stormBearingDeg = -35f,
                windSpeedKmh = 28,
                hasIceAxe = false,
                iceAxeCooldownSec = 0f,
                iceAxeSwingFlashAlpha = 0f,
                avalancheWarningSec = 0f,
                avalancheActiveIntensity = 0f,
                thinIceStress = 0f,
                yetiTrackingFootprints = false,
                tentPitched = false,
                insideTent = false,
                warmTeaBuffSec = 0f,
                canBrewTea = false,
                tutorialStep = TrailTutorialStep.MOVE_LOOK,
                tutorialDismissed = false,
                nearbyPrompt = null,
                nearbyInteractableId = null,
                isInCollapseCinematic = false,
                damageFlashAlpha = 0f,
                blackoutAlpha = 0f,
                inventory = startingInventory,
                collectedNotes = emptyList(),
                activeNote = null,
                litCampfires = emptySet(),
                collectedInteractables = emptySet(),
                caveGateUnlocked = false,
                cliffClimbed = false,
                radioRestored = false,
                rescueSignalSent = false,
                secretChamberFound = false,
                templeCarvingsExamined = false,
                playTimeSeconds = 0L
            )
        }
    }

    private fun captureSnapshot(): PersistedGameSnapshot {
        val st = _uiState.value
        return PersistedGameSnapshot(
            playerX = playerX,
            playerY = playerY,
            playerZ = playerZ,
            playerYawRad = yawRad,
            health = st.health,
            stamina = st.stamina,
            oxygen = st.oxygen,
            bodyTempC = st.bodyTempC,
            flashlightBattery = st.flashlightBattery,
            flashlightOn = st.flashlightOn,
            hasFlashlight = st.hasFlashlight,
            fearLevel = st.fearLevel,
            areaIndex = st.currentArea.index,
            missionNumber = st.currentMission.number,
            discoveredAreaIndices = st.discoveredAreas.map { it.index }.toSet(),
            inventory = st.inventory,
            collectedNoteIds = st.collectedNotes.map { it.id },
            litCampfires = st.litCampfires,
            collectedInteractables = st.collectedInteractables,
            caveGateUnlocked = st.caveGateUnlocked,
            cliffClimbed = st.cliffClimbed,
            radioRestored = st.radioRestored,
            rescueSignalSent = st.rescueSignalSent,
            secretChamberFound = st.secretChamberFound,
            templeCarvingsExamined = st.templeCarvingsExamined,
            collapseTriggered = collapseTriggered,
            firstEncounterTriggered = firstEncounterTriggered,
            yetiX = yetiAI.x,
            yetiZ = yetiAI.z,
            yetiState = yetiAI.state,
            playTimeSeconds = playTimeSeconds
        )
    }

    private fun applySnapshot(snap: PersistedGameSnapshot) {
        playerX = snap.playerX
        playerY = snap.playerY
        playerZ = snap.playerZ
        playerVy = 0f
        isGrounded = true
        yawRad = snap.playerYawRad
        pitchRad = 0f
        rollRad = 0f
        collapseTriggered = snap.collapseTriggered
        collapseTimer = 0f
        flareTimer = 0f
        flareFlashAlpha = 0f
        snowFootprints.clear()
        iceAxeSwingTimer = 0f
        iceAxeCooldown = 0f
        iceAxeParryWindow = 0f
        iceAxeFlashAlpha = 0f
        tentPitched = false
        warmTeaBuffSec = 0f
        teaBrewCooldown = 0f
        avalancheWarningSec = 0f
        avalancheActiveSec = 0f
        thinIceStress = 0f
        tutorialDismissed = true
        tutorialStep = TrailTutorialStep.COMPLETED
        firstEncounterTriggered = snap.firstEncounterTriggered
        playTimeSeconds = snap.playTimeSeconds
        yetiAI.restore(snap.yetiX, snap.yetiZ, snap.yetiState)

        val notes = snap.collectedNoteIds.mapNotNull { WorldData.getNoteById(it) }
        val discovered = snap.discoveredAreaIndices.map { AreaId.fromIndex(it) }.toSet()
        val hasIceAxeRestored = snap.inventory.any { it.type == ItemType.ICE_AXE }
        _uiState.update {
            it.copy(
                health = snap.health,
                stamina = snap.stamina,
                oxygen = snap.oxygen,
                bodyTempC = snap.bodyTempC,
                flashlightBattery = snap.flashlightBattery,
                flashlightOn = snap.flashlightOn,
                hasFlashlight = snap.hasFlashlight,
                hasIceAxe = hasIceAxeRestored,
                iceAxeCooldownSec = 0f,
                iceAxeSwingFlashAlpha = 0f,
                fearLevel = snap.fearLevel,
                currentArea = AreaId.fromIndex(snap.areaIndex),
                discoveredAreas = discovered,
                currentMission = MissionId.fromNumber(snap.missionNumber),
                playerX = playerX,
                playerY = playerY,
                playerZ = playerZ,
                yetiState = snap.yetiState,
                inventory = snap.inventory,
                collectedNotes = notes,
                litCampfires = snap.litCampfires,
                collectedInteractables = snap.collectedInteractables,
                caveGateUnlocked = snap.caveGateUnlocked,
                cliffClimbed = snap.cliffClimbed,
                radioRestored = snap.radioRestored,
                rescueSignalSent = snap.rescueSignalSent,
                secretChamberFound = snap.secretChamberFound,
                templeCarvingsExamined = snap.templeCarvingsExamined,
                damageFlashAlpha = 0f,
                blackoutAlpha = 0f,
                isInCollapseCinematic = false,
                playTimeSeconds = snap.playTimeSeconds
            )
        }
    }

    private fun startLoop() {
        audioEngine.start()
        if (simJob?.isActive == true) return
        simJob = viewModelScope.launch {
            var lastMs = System.currentTimeMillis()
            while (isActive) {
                val nowMs = System.currentTimeMillis()
                val dt = ((nowMs - lastMs) / 1000f).coerceIn(0.005f, 0.05f)
                lastMs = nowMs
                stepSimulation(dt)
                delay(16L)
            }
        }
    }

    private fun stopLoop() {
        simJob?.cancel()
        simJob = null
        audioEngine.updateParams(AudioParams(active = false))
    }

    private fun stepSimulation(dt: Float) {
        val st = _uiState.value
        if (st.screen != AppScreen.PLAYING) return

        if (st.isPaused) {
            audioEngine.updateParams(AudioParams(active = false))
            return
        }

        simElapsed += dt
        playTimeAccum += dt
        if (playTimeAccum >= 1f) {
            playTimeAccum -= 1f
            playTimeSeconds += 1L
        }

        // Decay timers
        if (subtitleTimer > 0f) {
            subtitleTimer -= dt
            if (subtitleTimer <= 0f) _uiState.update { it.copy(subtitleText = null) }
        }
        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) _uiState.update { it.copy(toastMessage = null) }
        }
        st.cinematicBanner?.let { banner ->
            val rem = banner.remainingSec - dt
            if (rem <= 0f) {
                _uiState.update { it.copy(cinematicBanner = null) }
            } else if (uiSyncAccum >= 0.08f) {
                _uiState.update { it.copy(cinematicBanner = banner.copy(remainingSec = rem)) }
            }
        }

        // 1. Handle Scripted Ground Collapse Cinematic (Mission 2 -> Mission 3)
        if (collapseTimer > 0f) {
            stepCollapseCinematic(dt)
            return
        }

        // Early Trail Yeti Sighting & Storm Scare (triggers quickly ~5 seconds down the snow trail!)
        if (!earlyTrailScareTriggered && !collapseTriggered && playerY > 12f && playerZ <= -10f) {
            earlyTrailScareTriggered = true
            yetiAI.triggerEarlyTrailSighting()
            audioEngine.triggerRoar()
            vibrateHazard(260L)
            val lang = st.settings.language
            showCinematicBanner(
                LocalizedText.earlyTrailScareTitle(lang),
                LocalizedText.earlyTrailScareBody(lang),
                4.2f
            )
            showSubtitle(LocalizedText.earlyTrailScareBody(lang), 5.0f)
            if (st.settings.voiceGuideEnabled) {
                voiceGuide.speak(LocalizedText.earlyTrailScareSpeech(lang), language = lang, force = true)
            }
        }

        // Trigger ground collapse when player reaches snow-bridge inside Cave Entrance (Z <= -45.5)
        if (!collapseTriggered && playerY > 10f && playerZ <= -45.5f) {
            collapseTriggered = true
            collapseTimer = 4.2f
            audioEngine.triggerImpact()
            vibrateHazard(320L)
            showCinematicBanner("MISSION 2: THE FALL", "The snow-bridge collapses beneath your boots!", 3.8f)
            showSubtitle("The ice is giving way—NO!!", 3.2f)
            _uiState.update { it.copy(isInCollapseCinematic = true, currentMission = MissionId.M2_THE_FALL) }
            return
        }

        // 2. Player Movement, Auto-Follow Camera, Stamina, Gravity & Collision
        val forward = moveForwardInput.coerceIn(-1f, 1f)
        val strafe = moveStrafeInput.coerceIn(-1f, 1f)
        val moveLen = sqrt(forward * forward + strafe * strafe).coerceAtMost(1f)
        val normF = if (moveLen > 0.05f) forward / maxOf(1f, moveLen) else 0f
        val normS = if (moveLen > 0.05f) strafe / maxOf(1f, moveLen) else 0f

        if (manualLookCooldown > 0f) manualLookCooldown -= dt
        // Gentle Auto-Follow Camera steers smoothly toward trail/waypoint while walking forward
        if (st.settings.autoFollowCamera && manualLookCooldown <= 0f && forward > 0.3f && st.cameraMode != CameraMode.THIRD_PERSON_FACE) {
            val wp = computeActiveWaypoint(st)
            val targetYaw = atan2(wp.x - playerX, -(wp.z - playerZ))
            var diff = targetYaw - yawRad
            while (diff > PI.toFloat()) diff -= (2.0 * PI).toFloat()
            while (diff < -PI.toFloat()) diff += (2.0 * PI).toFloat()
            if (abs(diff) < 1.35f) {
                yawRad += diff * (dt * 0.65f).coerceAtMost(0.15f)
            }
            // Gently relax pitch back toward horizon while walking
            pitchRad += (0f - pitchRad) * (dt * 0.8f).coerceAtMost(0.12f)
        }

        var stamina = st.stamina
        var oxygen = st.oxygen
        var health = st.health
        var bodyTemp = st.bodyTempC
        var battery = st.flashlightBattery
        var flashOn = st.flashlightOn && st.hasFlashlight
        var fear = st.fearLevel
        var damageFlash = (st.damageFlashAlpha - dt * 1.4f).coerceAtLeast(0f)

        if (lowO2VoiceCooldown > 0f) lowO2VoiceCooldown -= dt
        if (lowTempVoiceCooldown > 0f) lowTempVoiceCooldown -= dt
        if (lowBatVoiceCooldown > 0f) lowBatVoiceCooldown -= dt
        if (yetiVoiceCooldown > 0f) yetiVoiceCooldown -= dt

        val wantSprint = sprintHeld && !crouchToggled && moveLen > 0.25f && stamina > 5f && oxygen > 8f && bodyTemp > 33.4f
        val baseSpeed = when {
            crouchToggled -> 2.35f
            wantSprint -> 6.45f
            else -> 4.15f
        }
        val coldSpeedPenalty = if (bodyTemp < 34.2f || oxygen < 20f) 0.78f else 1.0f
        val speed = baseSpeed * coldSpeedPenalty

        if (wantSprint) {
            stamina = (stamina - dt * 17.5f).coerceAtLeast(0f)
        } else {
            val regenRate = if (bodyTemp < 34.5f || oxygen < 25f) 7.5f else 14.5f
            stamina = (stamina + dt * regenRate).coerceAtMost(100f)
        }

        if (moveLen > 0.05f) {
            val sinY = sin(yawRad)
            val cosY = cos(yawRad)
            val vx = (sinY * normF + cosY * normS) * speed * dt
            val vz = (-cosY * normF + sinY * normS) * speed * dt
            val resolved = WorldData.resolveMovement(
                playerX, playerY, playerZ,
                playerX + vx, playerZ + vz,
                gateUnlocked = st.caveGateUnlocked,
                cliffClimbed = st.cliffClimbed
            )
            val actualDist = WorldData.dist2D(playerX, playerZ, resolved.x, resolved.z)
            playerX = resolved.x
            playerZ = resolved.z
            if (isGrounded) {
                playerY = resolved.y
            }

            // Head bob & terrain/speed-modulated footstep audio + Yeti sound stimulus
            headBobPhase += dt * (if (wantSprint) 14.5f else if (crouchToggled) 6.5f else 10.2f)
            stepAccum += actualDist
            val stepThreshold = when {
                wantSprint -> 1.48f
                crouchToggled -> 2.15f
                else -> 1.88f
            }
            if (stepAccum >= stepThreshold && isGrounded) {
                stepAccum = 0f
                val stepTerrain = terrainForArea(st.currentArea, playerY)
                val stepSpeedRatio = (if (wantSprint) 1.32f else if (crouchToggled) 0.45f else 0.85f) * (0.65f + 0.35f * moveLen)
                val stepIntensity = when {
                    wantSprint -> 1.24f
                    crouchToggled -> 0.42f
                    else -> 0.82f
                } * (0.70f + 0.30f * moveLen)
                audioEngine.triggerPlayerStep(
                    terrain = stepTerrain,
                    intensity = stepIntensity,
                    speedRatio = stepSpeedRatio
                )
                if (stepTerrain == FootstepTerrain.DEEP_SNOW || !st.currentArea.isOutdoor) {
                    val printDepth = when {
                        wantSprint -> 1.28f
                        crouchToggled -> 0.70f
                        else -> 1.0f
                    }
                    recordSnowFootprint(playerX, playerY, playerZ, yawRad, printDepth)
                }
                val noiseRadius = when {
                    wantSprint -> 26f
                    crouchToggled -> 3.5f
                    else -> 12.5f
                }
                yetiAI.notifySound(SoundStimulus(playerX, playerZ, noiseRadius), st.settings.difficulty)
            }
        }

        // Jump & Gravity
        if (jumpRequested && isGrounded && !crouchToggled && stamina >= 12f) {
            playerVy = 4.9f
            isGrounded = false
            stamina = (stamina - 10f).coerceAtLeast(0f)
        }
        jumpRequested = false
        if (!isGrounded) {
            playerVy -= 13.5f * dt
            playerY += playerVy * dt
            val groundY = WorldData.resolveMovement(playerX, playerY, playerZ, playerX, playerZ, st.caveGateUnlocked, st.cliffClimbed).y
            if (playerY <= groundY) {
                playerY = groundY
                playerVy = 0f
                isGrounded = true
                val landTerrain = terrainForArea(st.currentArea, playerY)
                audioEngine.triggerPlayerStep(
                    terrain = landTerrain,
                    intensity = 1.35f,
                    speedRatio = 1.25f
                )
                if (landTerrain == FootstepTerrain.DEEP_SNOW || st.currentArea == AreaId.ICE_TUNNEL) {
                    recordSnowFootprint(playerX, playerY, playerZ, yawRad, depth = 1.35f)
                }
            }
        }

        // 3. Area Detection, Progression & Auto-Checkpoints
        val area = WorldData.areaAt(playerX, playerZ, playerY)
        var discovered = st.discoveredAreas
        var mission = st.currentMission
        if (area !in discovered) {
            discovered = discovered + area
            val lang = st.settings.language
            showCinematicBanner(LocalizedText.areaTitle(area, lang).uppercase(), area.subtitle, 3.6f)
            if (area == AreaId.COLLAPSED_ENTRANCE && mission.number < 2) {
                mission = MissionId.M2_THE_FALL
                showSubtitle(LocalizedText.missionObjective(mission, lang), 4.2f)
            } else if (area == AreaId.ABANDONED_CAMP) {
                yetiAI.activateHunting()
                if (mission.number < 5) mission = MissionId.M5_SURVIVE
                showSubtitle(LocalizedText.missionObjective(mission, lang), 4.5f)
            } else if (area == AreaId.UNDERGROUND_LAKE && mission.number < 6) {
                mission = MissionId.M6_THE_SECRET
                showSubtitle(LocalizedText.missionObjective(mission, lang), 4.5f)
            }
            saveToSlot(0, silent = true)
        }

        // 3b. Update Himalayan Whiteout Blizzard Forecast Cycle & Snowfall Footprint Burial
        updateWeatherCycle(dt, area, st.settings.language)
        if (snowFootprints.isNotEmpty()) {
            val fillRate = (if (area.isOutdoor) 0.032f else 0.011f) * (1f + currentWhiteoutIntensity * 3.8f)
            val iter = snowFootprints.listIterator()
            while (iter.hasNext()) {
                val fp = iter.next()
                val nextFill = fp.snowFill + fillRate * dt
                if (nextFill >= 1f) {
                    iter.remove()
                } else {
                    iter.set(fp.copy(snowFill = nextFill))
                }
            }
        }

        // 3c. Ice Axe Swing, Cooldown & Parry Window Decay
        if (iceAxeSwingTimer > 0f) iceAxeSwingTimer = (iceAxeSwingTimer - dt).coerceAtLeast(0f)
        if (iceAxeCooldown > 0f) iceAxeCooldown = (iceAxeCooldown - dt).coerceAtLeast(0f)
        if (iceAxeParryWindow > 0f) iceAxeParryWindow = (iceAxeParryWindow - dt).coerceAtLeast(0f)
        if (iceAxeFlashAlpha > 0f) iceAxeFlashAlpha = (iceAxeFlashAlpha - dt * 2.2f).coerceAtLeast(0f)

        // 4. Survival Systems: Oxygen (O2), Body Temp, Flashlight Battery, Stealth Hiding, Fear
        val nearLitFire = WorldData.campfires.any { spot ->
            spot.id in st.litCampfires && WorldData.dist2D(playerX, playerZ, spot.x, spot.z) <= 5.8f
        }
        // High-altitude Himalayan Oxygen dynamics
        if (nearLitFire) {
            oxygen = (oxygen + dt * 6.5f).coerceAtMost(100f)
        } else if (moveLen <= 0.08f) {
            oxygen = (oxygen + dt * (if (area.isOutdoor) 2.6f else 4.0f)).coerceAtMost(100f)
        } else if (wantSprint) {
            oxygen = (oxygen - dt * (if (area.isOutdoor) 2.8f else 2.0f)).coerceAtLeast(0f)
        } else {
            oxygen = (oxygen - dt * (if (area.isOutdoor) 0.55f else 0.30f)).coerceAtLeast(0f)
        }
        if (oxygen < 14f) {
            health = (health - dt * 1.4f).coerceAtLeast(0f)
        }
        if (oxygen < 28f && lowO2VoiceCooldown <= 0f) {
            lowO2VoiceCooldown = 30f
            val lang = st.settings.language
            showToast(if (lang == AppLanguage.NEPALI) "अक्सिजन कम हुँदैछ — एकछिन रोकिनुहोस्" else "Low Oxygen — rest or use O₂ canister")
        }

        if (warmTeaBuffSec > 0f) warmTeaBuffSec = (warmTeaBuffSec - dt).coerceAtLeast(0f)
        if (teaBrewCooldown > 0f) teaBrewCooldown = (teaBrewCooldown - dt).coerceAtLeast(0f)
        val insideTent = tentPitched && WorldData.dist2D(playerX, playerZ, tentX, tentZ) <= 2.35f &&
            kotlin.math.abs(playerY - tentY) < 1.8f

        if (insideTent) {
            // Emergency Blizzard Tent shields completely from whiteout chill and rapidly restores warmth & stamina!
            bodyTemp = (bodyTemp + dt * 1.65f).coerceAtMost(37.2f)
            stamina = (stamina + dt * 18f).coerceAtMost(100f)
        } else if (nearLitFire) {
            bodyTemp = (bodyTemp + dt * 0.65f).coerceAtMost(37.2f)
        } else {
            val baseColdDrain = when (area) {
                AreaId.SNOWSTORM_ZONE, AreaId.COLLAPSED_ENTRANCE -> 0.085f
                AreaId.ICE_TUNNEL, AreaId.UNDERGROUND_LAKE -> 0.055f
                else -> 0.032f
            }
            val blizzardMult = if (area.isOutdoor) (1f + currentWhiteoutIntensity * 0.85f) else 1f
            val teaShieldMult = if (warmTeaBuffSec > 0f) 0.45f else 1.0f
            bodyTemp = (bodyTemp - dt * baseColdDrain * blizzardMult * teaShieldMult * st.settings.difficulty.coldDrainMult)
                .coerceAtLeast(32.0f)
        }
        // Hypothermia damages health slowly below 33.6°C
        if (bodyTemp < 33.6f && !insideTent) {
            health = (health - dt * 1.8f * st.settings.difficulty.hazardDamageMult).coerceAtLeast(0f)
        }
        if (bodyTemp < 34.2f && !insideTent && lowTempVoiceCooldown <= 0f) {
            lowTempVoiceCooldown = 34f
            val lang = st.settings.language
            showToast(if (lang == AppLanguage.NEPALI) "चिसो बढ्दैछ — टेन्ट गाड्नुहोस् वा आगोतिर जानुहोस्" else "Hypothermia risk — pitch Tent, sip Tea, or find Fire")
        }

        // Environmental Hazard 1: Himalayan Ridge Avalanches (Snowstorm Zone & Mountain Pass)
        if (area == AreaId.SNOWSTORM_ZONE || (area == AreaId.HIMALAYAN_TRAIL && playerZ < -6f)) {
            if (avalancheActiveSec > 0f) {
                avalancheActiveSec = (avalancheActiveSec - dt).coerceAtLeast(0f)
                val progress = 1f - (avalancheActiveSec / avalancheTotalActiveSec).coerceIn(0f, 1f)
                if (!avalancheHitApplied && progress > 0.42f) {
                    avalancheHitApplied = true
                    val lang = st.settings.language
                    if (insideTent) {
                        showToast(
                            if (lang == AppLanguage.NEPALI) "आकस्मिक टेन्टले हिमपहिरोबाट बचायो!"
                            else "Emergency Tent shielded you from the avalanche!"
                        )
                    } else {
                        val braceMult = if (crouchToggled) 0.50f else 1.0f
                        val avDmg = 20f * st.settings.difficulty.hazardDamageMult * braceMult
                        health = (health - avDmg).coerceAtLeast(6f)
                        bodyTemp = (bodyTemp - 1.1f * braceMult).coerceAtLeast(32.2f)
                        damageFlash = 0.85f
                        audioEngine.triggerImpact()
                        vibrateHazard(320L)
                        showToast(
                            if (lang == AppLanguage.NEPALI) "हिमपहिरोले ठक्कर दियो! (-${avDmg.toInt()} HP)"
                            else "Struck by avalanche snow wave! (-${avDmg.toInt()} HP)"
                        )
                    }
                }
            } else if (avalancheWarningSec > 0f) {
                avalancheWarningSec = (avalancheWarningSec - dt).coerceAtLeast(0f)
                if (avalancheWarningSec <= 0f) {
                    avalancheActiveSec = avalancheTotalActiveSec
                    avalancheHitApplied = false
                    audioEngine.triggerAvalancheRumble()
                    vibrateHazard(260L)
                }
            } else {
                avalancheCooldownSec -= dt * (1f + currentWhiteoutIntensity * 0.75f)
                if (avalancheCooldownSec <= 0f) {
                    avalancheWarningSec = 5.8f
                    avalancheCooldownSec = when (st.settings.difficulty) {
                        Difficulty.STORY -> 58f
                        Difficulty.NORMAL -> 42f
                        Difficulty.NIGHTMARE -> 30f
                    }
                    audioEngine.triggerAvalancheRumble()
                    vibrateHazard(140L)
                    val lang = st.settings.language
                    showToast(LocalizedText.avalancheWarnBanner(6, lang))
                }
            }
        } else {
            avalancheWarningSec = 0f
            avalancheActiveSec = 0f
        }

        // Environmental Hazard 2: Cracking Thin Ice across the Frozen Underground Lake
        if (thinIceCrackCooldown > 0f) thinIceCrackCooldown -= dt
        val onThinLakeIce = area == AreaId.UNDERGROUND_LAKE && playerZ in -170f..-136f && kotlin.math.abs(playerX) < 9.2f
        if (onThinLakeIce) {
            if (crouchToggled) {
                thinIceStress = (thinIceStress - dt * 0.44f).coerceAtLeast(0f)
            } else {
                val loadRate = when {
                    wantSprint && moveLen > 0.1f -> 0.54f
                    moveLen > 0.1f -> 0.28f
                    else -> 0.08f
                } * st.settings.difficulty.hazardDamageMult
                val prevStress = thinIceStress
                thinIceStress = (thinIceStress + dt * loadRate).coerceAtMost(1.0f)
                if (thinIceCrackCooldown <= 0f &&
                    ((prevStress < 0.35f && thinIceStress >= 0.35f) ||
                        (prevStress < 0.68f && thinIceStress >= 0.68f) ||
                        (prevStress < 0.90f && thinIceStress >= 0.90f))
                ) {
                    thinIceCrackCooldown = 1.15f
                    audioEngine.triggerIceCrack()
                    vibrateHazard(130L)
                    // Sharp ice fracture echoes through the cave and draws the Yeti's attention!
                    yetiAI.notifySound(SoundStimulus(playerX, playerZ, 24f, priority = 1), st.settings.difficulty)
                }
                if (thinIceStress >= 0.995f) {
                    thinIceStress = 0.22f
                    val plungeDmg = 18f * st.settings.difficulty.hazardDamageMult
                    health = (health - plungeDmg).coerceAtLeast(5f)
                    bodyTemp = (bodyTemp - 1.8f).coerceAtLeast(32.0f)
                    damageFlash = 0.90f
                    audioEngine.triggerIceCrack()
                    audioEngine.triggerImpact()
                    vibrateHazard(320L)
                    val lang = st.settings.language
                    showToast(
                        if (lang == AppLanguage.NEPALI) "बरफ फुट्यो! चिसो पानीको झट्का (-${plungeDmg.toInt()} HP) — निहुरिएर हिँड्नुहोस्!"
                        else "Ice fractured! Freezing shock (-${plungeDmg.toInt()} HP) — Crouch on thin ice!"
                    )
                }
            }
        } else {
            thinIceStress = (thinIceStress - dt * 0.55f).coerceAtLeast(0f)
        }

        // Guided First-Minute Interactive Trail Tutorial Auto-Progression
        if (!tutorialDismissed && tutorialStep != TrailTutorialStep.COMPLETED) {
            val trailDistFromStart = WorldData.dist2D(playerX, playerZ, 0f, 10f)
            tutorialStep = when (tutorialStep) {
                TrailTutorialStep.MOVE_LOOK -> if (trailDistFromStart >= 4.5f) TrailTutorialStep.CAMERA_LIGHT else TrailTutorialStep.MOVE_LOOK
                TrailTutorialStep.CAMERA_LIGHT -> if (tutorialCameraOrLightUsed || trailDistFromStart >= 15f) TrailTutorialStep.RADAR_TENT else TrailTutorialStep.CAMERA_LIGHT
                TrailTutorialStep.RADAR_TENT -> if (tutorialRadarOrTentUsed || trailDistFromStart >= 28f) TrailTutorialStep.AXE_SHELTER else TrailTutorialStep.RADAR_TENT
                TrailTutorialStep.AXE_SHELTER -> if (st.hasIceAxe || !area.isOutdoor || trailDistFromStart >= 52f) TrailTutorialStep.COMPLETED else TrailTutorialStep.AXE_SHELTER
                TrailTutorialStep.COMPLETED -> TrailTutorialStep.COMPLETED
            }
        }

        // Flashlight battery drain & realistic low-battery / Yeti-proximity flicker
        if (flashOn) {
            battery = (battery - dt * 0.52f).coerceAtLeast(0f)
            if (battery < 15f && lowBatVoiceCooldown <= 0f) {
                lowBatVoiceCooldown = 35f
                val lang = st.settings.language
                showToast(if (lang == AppLanguage.NEPALI) "टर्च ब्याट्री १५% भन्दा कम!" else "Flashlight battery below 15%")
            }
            if (battery <= 0f) {
                flashOn = false
                audioEngine.triggerClick()
                showToast("Flashlight battery dead!")
            }
        }
        if (flashlightFlickerTimer > 0f) flashlightFlickerTimer -= dt

        val isHiding = (crouchToggled && WorldData.isInHidingSpot(playerX, playerZ)) || insideTent
        val hasGuardianTablet = st.inventory.any { it.type == ItemType.GUARDIAN_TABLET }

        // 5. Yeti AI Tick (now tracks fresh footprints & stalks through dark mountain caves!)
        yetiAI.update(
            dt = dt,
            playerX = playerX,
            playerY = playerY,
            playerZ = playerZ,
            playerCrouching = crouchToggled,
            playerHiding = isHiding,
            playerFlashlightOn = flashOn,
            playerNearFire = nearLitFire,
            hasGuardianTablet = hasGuardianTablet,
            difficulty = st.settings.difficulty,
            playerFootprints = snowFootprints
        )

        if (yetiAI.justRoared) {
            audioEngine.triggerRoar()
            vibrateHazard(210L)
            flashlightFlickerTimer = 1.6f
            if (yetiVoiceCooldown <= 0f) {
                yetiVoiceCooldown = 20f
                val lang = st.settings.language
                showSubtitle(
                    if (lang == AppLanguage.NEPALI) "येतीले देख्यो! टर्च बन्द गर्नुहोस् र छिटो लुक्नुहोस्!"
                    else "The Yeti spotted you! Cut your light and take cover!",
                    3.8f
                )
            }
        }
        if (yetiAI.justGrowled) audioEngine.triggerGrowl()
        if (yetiAI.justStepped) audioEngine.triggerYetiStep()
        if (yetiAI.dealDamageAmount > 0f) {
            if (iceAxeParryWindow > 0f && (st.hasIceAxe || st.inventory.any { it.type == ItemType.ICE_AXE })) {
                // Perfect Ice Axe Deflect negates sudden Yeti ambush swipe!
                yetiAI.parryWithIceAxe(playerX, playerZ)
                iceAxeParryWindow = 0f
                iceAxeFlashAlpha = 0.90f
                audioEngine.triggerIceAxeStrike(hitSolid = true)
                vibrateHazard(220L)
                val lang = st.settings.language
                showToast(if (lang == AppLanguage.NEPALI) "आइस बन्चरोले आक्रमण रोकियो!" else "PERFECT ICE AXE DEFLECT!")
            } else {
                health = (health - yetiAI.dealDamageAmount).coerceAtLeast(0f)
                damageFlash = 0.85f
                audioEngine.triggerImpact()
                vibrateHazard(280L)
            }
        }

        val yetiDist = if (yetiAI.visible) WorldData.dist2D(playerX, playerZ, yetiAI.x, yetiAI.z) else 999f

        // Active Emergency Flare timer, warm glow & magnesium flash decay
        if (flareTimer > 0f) {
            flareTimer = (flareTimer - dt).coerceAtLeast(0f)
            if (WorldData.dist2D(playerX, playerZ, flareX, flareZ) <= 5.5f) {
                bodyTemp = (bodyTemp + dt * 0.35f).coerceAtMost(37.2f)
            }
        }
        if (flareFlashAlpha > 0f) {
            flareFlashAlpha = (flareFlashAlpha - dt * 1.9f).coerceAtLeast(0f)
        }
        val flareActive = flareTimer > 0f
        val flareIntensity = if (flareActive) {
            val fadeOut = (flareTimer / 1.4f).coerceIn(0f, 1f)
            (0.84f + 0.16f * sin(simElapsed * 29f)) * fadeOut
        } else 0f

        // Dynamic Chase Camera Intensity & Directional Ambush Warning Telemetry
        val yetiRelAngleDeg = computeRelativeAngleDeg(yetiAI.x, yetiAI.z)
        val isYetiChasing = yetiAI.state == YetiState.CHASING || yetiAI.state == YetiState.ATTACKING
        val chaseIntensity = when {
            isYetiChasing -> 1.0f
            yetiAI.visible && yetiAI.state == YetiState.STALKING && yetiDist < 22f -> 0.42f
            yetiAI.visible && yetiAI.state != YetiState.STUNNED && yetiDist < 13f -> 0.25f
            else -> 0f
        }
        val ambushWarningLevel = if (
            yetiAI.visible &&
            yetiAI.state != YetiState.SLEEPING &&
            yetiAI.state != YetiState.STUNNED &&
            yetiDist < 30f
        ) {
            val prox = (1f - yetiDist / 30f).coerceIn(0f, 1f)
            (prox * if (isYetiChasing) 1.0f else 0.72f).coerceIn(0f, 1f)
        } else 0f

        // Fear System
        var fearTarget = 0f
        if (!area.isOutdoor && !flashOn && !nearLitFire && !flareActive) fearTarget += 28f
        if (yetiDist < 26f && yetiAI.state != YetiState.STUNNED) fearTarget += ((1f - yetiDist / 26f) * 58f)
        if (isYetiChasing) fearTarget = 100f
        if (nearLitFire || flareActive) fearTarget = (fearTarget - 35f).coerceAtLeast(0f)
        fear += (fearTarget - fear) * (dt * 1.6f).coerceAtMost(1f)

        // Check Death -> Ending B: Lost in the Himalayas
        if (health <= 0f) {
            triggerEnding(EndingType.ENDING_B_LOST)
            return
        }

        // 6. Find Nearest Interactable within range
        var bestObj: WorldInteractable? = null
        var bestDist = Float.MAX_VALUE
        for (obj in WorldData.interactables) {
            if (obj.id in st.collectedInteractables && obj.kind != InteractableKind.CAMPFIRE) continue
            val d = WorldData.dist2D(playerX, playerZ, obj.x, obj.z)
            if (d <= obj.radius && kotlin.math.abs(playerY - obj.y) < 3.2f && d < bestDist) {
                bestDist = d
                bestObj = obj
            }
        }
        val promptText = bestObj?.let { obj ->
            if (obj.kind == InteractableKind.CAMPFIRE && obj.id in st.litCampfires) {
                "WARMING BY CAMPFIRE"
            } else {
                obj.label
            }
        }

        // 7. Compute Active Waypoint, Flashlight Flicker & Push RenderFrameState (60Hz lock-free!)
        val activeWaypoint = computeActiveWaypoint(st.copy(currentMission = mission))
        val wpDistM = WorldData.dist2D(playerX, playerZ, activeWaypoint.x, activeWaypoint.z).roundToInt()
        val wpRelAngleDeg = computeRelativeAngleDeg(activeWaypoint.x, activeWaypoint.z)

        var flashIntensity = if (flashOn) 1.0f else 0.0f
        if (flashOn && (battery < 16f || flashlightFlickerTimer > 0f || yetiDist < 12f)) {
            val flicker = sin(simElapsed * 41f) * cos(simElapsed * 19f)
            if (flicker > 0.35f) flashIntensity *= 0.25f
        }
        val eyeHeight = if (crouchToggled) 1.05f else 1.68f
        val activeAvIntensity = when {
            avalancheActiveSec > 0f -> (sin((avalancheActiveSec / avalancheTotalActiveSec) * PI.toFloat())).coerceIn(0.25f, 1f)
            avalancheWarningSec > 0f -> 0.16f
            else -> 0f
        }
        val avProg = if (avalancheActiveSec > 0f) (1f - avalancheActiveSec / avalancheTotalActiveSec).coerceIn(0f, 1f) else 0f
        val extraShake = maxOf(
            if (yetiAI.justRoared) 0.85f else 0f,
            if (avalancheActiveSec > 0f) 0.72f else if (avalancheWarningSec > 0f) 0.22f else 0f
        )
        renderStateRef.set(
            RenderFrameState(
                playerX = playerX,
                playerY = playerY,
                playerZ = playerZ,
                eyeHeight = eyeHeight,
                yawRad = yawRad,
                pitchRad = pitchRad,
                rollRad = rollRad,
                cameraMode = st.cameraMode,
                isCrouching = crouchToggled,
                headBobPhase = headBobPhase,
                moveSpeedRatio = moveLen * (if (wantSprint) 1.35f else 0.85f),
                areaId = area,
                flashlightOn = flashOn,
                flashlightIntensity = flashIntensity,
                hasFlashlight = st.hasFlashlight,
                fearLevel = fear,
                chaseIntensity = chaseIntensity,
                flareActive = flareActive,
                flareX = flareX,
                flareY = flareY,
                flareZ = flareZ,
                flareIntensity = flareIntensity,
                litCampfires = st.litCampfires,
                collectedInteractables = st.collectedInteractables,
                caveGateUnlocked = st.caveGateUnlocked,
                rescueSignalSent = st.rescueSignalSent,
                collapseShake = extraShake,
                waypointX = activeWaypoint.x,
                waypointY = activeWaypoint.y,
                waypointZ = activeWaypoint.z,
                showWaypoint = true,
                snowFootprints = if (snowFootprints.isEmpty()) emptyList() else snowFootprints.toList(),
                whiteoutIntensity = currentWhiteoutIntensity,
                hasIceAxe = st.hasIceAxe || st.inventory.any { it.type == ItemType.ICE_AXE },
                iceAxeSwingProgress = (iceAxeSwingTimer / 0.42f).coerceIn(0f, 1f),
                tentPitched = tentPitched,
                tentX = tentX,
                tentY = tentY,
                tentZ = tentZ,
                tentYawRad = tentYawRad,
                avalancheIntensity = activeAvIntensity,
                avalancheProgress = avProg,
                thinIceStress = thinIceStress,
                yetiPose = yetiAI.poseSnapshot(),
                settings = st.settings
            )
        )

        // 8. Push Spatial Stereo Audio Parameters (including Cave Reverb, Hypothermia Breathing & Whiteout Gale)
        val yetiAngle = atan2(yetiAI.x - playerX, -(yetiAI.z - playerZ)) - yawRad
        val yetiPan = sin(yetiAngle).coerceIn(-1f, 1f)
        val hypothermiaLevel = ((35.6f - bodyTemp) / 2.8f).coerceIn(0f, 1f)
        val ambientColdNorm = if (area.isOutdoor) {
            (0.45f + currentWhiteoutIntensity * 0.45f + hypothermiaLevel * 0.20f).coerceIn(0f, 1f)
        } else {
            (0.35f + hypothermiaLevel * 0.35f).coerceIn(0f, 1f)
        }
        val playerSpeedRatio = moveLen * (if (wantSprint) 1.35f else if (crouchToggled) 0.45f else 0.85f)
        audioEngine.updateParams(
            AudioParams(
                active = true,
                isMenuMusic = false,
                isOutdoor = area.isOutdoor,
                masterVolume = st.settings.masterVolume,
                musicVolume = st.settings.musicVolume,
                sfxVolume = st.settings.sfxVolume,
                fearLevel = fear,
                yetiDistance = yetiDist,
                yetiPan = yetiPan,
                isChasing = yetiAI.state == YetiState.CHASING || yetiAI.state == YetiState.ATTACKING,
                isNearFire = nearLitFire,
                caveReverbMix = caveReverbForArea(area, playerY),
                caveChamberScale = caveChamberScaleForArea(area, playerY),
                ambientColdNorm = ambientColdNorm,
                hypothermiaLevel = hypothermiaLevel,
                playerSpeedRatio = playerSpeedRatio,
                whiteoutIntensity = if (area.isOutdoor) currentWhiteoutIntensity else 0f
            )
        )

        // 9. Throttled Compose HUD sync (~15Hz to avoid needless Compose recompositions!)
        uiSyncAccum += dt
        if (uiSyncAccum >= 0.065f) {
            uiSyncAccum = 0f
            _uiState.update { cur ->
                cur.copy(
                    health = health,
                    stamina = stamina,
                    oxygen = oxygen,
                    bodyTempC = bodyTemp,
                    flashlightBattery = battery,
                    flashlightOn = flashOn,
                    fearLevel = fear,
                    isCrouching = crouchToggled,
                    isSprinting = wantSprint,
                    isHiding = isHiding,
                    isNearFire = nearLitFire,
                    currentArea = area,
                    discoveredAreas = discovered,
                    currentMission = mission,
                    playerX = playerX,
                    playerY = playerY,
                    playerZ = playerZ,
                    playerYawDeg = (yawRad * 180f / PI.toFloat()),
                    waypointLabel = activeWaypoint.label,
                    waypointDistanceM = wpDistM,
                    waypointRelativeAngleDeg = wpRelAngleDeg,
                    yetiState = yetiAI.state,
                    yetiDistance = yetiDist,
                    yetiX = yetiAI.x,
                    yetiZ = yetiAI.z,
                    yetiRelativeAngleDeg = yetiRelAngleDeg,
                    ambushWarningLevel = ambushWarningLevel,
                    flareActiveRemainingSec = flareTimer,
                    flareFlashAlpha = flareFlashAlpha,
                    weatherPhase = currentWeatherPhase,
                    blizzardEtaSec = currentBlizzardEtaSec,
                    whiteoutIntensity = currentWhiteoutIntensity,
                    stormBearingDeg = currentStormBearingDeg,
                    windSpeedKmh = currentWindSpeedKmh,
                    hasIceAxe = cur.hasIceAxe || cur.inventory.any { it.type == ItemType.ICE_AXE },
                    iceAxeCooldownSec = iceAxeCooldown,
                    iceAxeSwingFlashAlpha = iceAxeFlashAlpha,
                    avalancheWarningSec = avalancheWarningSec,
                    avalancheActiveIntensity = activeAvIntensity,
                    thinIceStress = thinIceStress,
                    yetiTrackingFootprints = yetiAI.isTrackingFootprints,
                    tentPitched = tentPitched,
                    insideTent = insideTent,
                    warmTeaBuffSec = warmTeaBuffSec,
                    canBrewTea = nearLitFire && ((cur.inventory.firstOrNull { it.type == ItemType.WARM_TEA }?.quantity ?: 0) < 3),
                    tutorialStep = tutorialStep,
                    tutorialDismissed = tutorialDismissed,
                    nearbyPrompt = promptText,
                    nearbyInteractableId = bestObj?.id,
                    damageFlashAlpha = damageFlash,
                    playTimeSeconds = playTimeSeconds
                )
            }
        }
    }

    private fun recordSnowFootprint(px: Float, py: Float, pz: Float, yaw: Float, depth: Float) {
        val sideSign = if (nextFootRight) 1f else -1f
        nextFootRight = !nextFootRight
        // Offset laterally so left and right boots form a realistic double-track snow trail
        val lateralX = cos(yaw) * 0.17f * sideSign
        val lateralZ = sin(yaw) * 0.17f * sideSign
        if (snowFootprints.size >= 72) {
            snowFootprints.removeAt(0)
        }
        snowFootprints.add(
            SnowFootprint(
                x = px + lateralX,
                y = py,
                z = pz + lateralZ,
                yawRad = yaw,
                isRightFoot = sideSign > 0f,
                depth = depth,
                snowFill = 0f
            )
        )
    }

    private fun updateWeatherCycle(dt: Float, area: AreaId, lang: AppLanguage) {
        // 86-second dynamic Himalayan pressure cycle:
        // 0..16s CLEAR | 16..34s APPROACHING | 34..46s WARNING (12s advance alert!) | 46..72s WHITEOUT | 72..86s SUBSIDING
        val cycleLen = 86f
        weatherCycleSec = (weatherCycleSec + dt) % cycleLen

        val targetWhiteout: Float
        when {
            weatherCycleSec < 16f -> {
                currentWeatherPhase = BlizzardPhase.CLEAR
                currentBlizzardEtaSec = (46f - weatherCycleSec).roundToInt().coerceAtLeast(1)
                targetWhiteout = 0.04f
                currentWindSpeedKmh = (24 + (weatherCycleSec * 0.9f)).roundToInt()
            }
            weatherCycleSec < 34f -> {
                currentWeatherPhase = BlizzardPhase.APPROACHING
                currentBlizzardEtaSec = (46f - weatherCycleSec).roundToInt().coerceAtLeast(1)
                val t = (weatherCycleSec - 16f) / 18f
                targetWhiteout = 0.08f + t * 0.28f
                currentWindSpeedKmh = (38 + t * 30f).roundToInt()
            }
            weatherCycleSec < 46f -> {
                currentWeatherPhase = BlizzardPhase.WARNING
                currentBlizzardEtaSec = (46f - weatherCycleSec).roundToInt().coerceAtLeast(1)
                val t = (weatherCycleSec - 34f) / 12f
                targetWhiteout = 0.36f + t * 0.32f
                currentWindSpeedKmh = (68 + t * 28f).roundToInt()
            }
            weatherCycleSec < 72f -> {
                currentWeatherPhase = BlizzardPhase.WHITEOUT
                currentBlizzardEtaSec = (72f - weatherCycleSec).roundToInt().coerceAtLeast(1)
                val pulse = 0.88f + 0.12f * sin(simElapsed * 1.4f)
                targetWhiteout = pulse.coerceIn(0.75f, 1.0f)
                currentWindSpeedKmh = (96 + 20f * abs(sin(simElapsed * 0.9f))).roundToInt()
            }
            else -> {
                currentWeatherPhase = BlizzardPhase.SUBSIDING
                currentBlizzardEtaSec = (86f - weatherCycleSec).roundToInt().coerceAtLeast(1)
                val t = (weatherCycleSec - 72f) / 14f
                targetWhiteout = (0.72f * (1f - t)).coerceAtLeast(0.04f)
                currentWindSpeedKmh = (82 - t * 54f).roundToInt()
            }
        }

        // Smooth envelope transition + gently drifting storm bearing on the radar
        currentWhiteoutIntensity += (targetWhiteout - currentWhiteoutIntensity) * (dt * 1.8f).coerceAtMost(1f)
        currentStormBearingDeg = -35f + sin(simElapsed * 0.09f) * 28f

        // Advance warning notification when entering WARNING or WHITEOUT phase
        if (currentWeatherPhase != lastAnnouncedWeatherPhase) {
            lastAnnouncedWeatherPhase = currentWeatherPhase
            if (currentWeatherPhase == BlizzardPhase.WARNING && area.isOutdoor) {
                showToast(
                    if (lang == AppLanguage.NEPALI) "चेतावनी: १२ सेकेन्डमा भीषण ह्वाइटआउट हिमआँधी आउँदैछ!"
                    else "RADAR ALERT: Himalayan Whiteout Blizzard hitting in 12s!"
                )
            } else if (currentWeatherPhase == BlizzardPhase.WHITEOUT && area.isOutdoor) {
                vibrateHazard(150L)
                showToast(
                    if (lang == AppLanguage.NEPALI) "ह्वाइटआउट हिमआँधी सुरु! गुफा वा आगोतिर छिटो जानुहोस्!"
                    else "WHITEOUT BLIZZARD ACTIVE — snow burying tracks! Seek shelter!"
                )
            }
        }
    }

    private fun stepCollapseCinematic(dt: Float) {
        collapseTimer -= dt
        val progress = (1f - (collapseTimer / 4.2f)).coerceIn(0f, 1f)
        // Phase 1 (0..0.55): Tumbling fall from Y=15 down to Y=0, Z moves to -58
        if (progress < 0.55f) {
            val t = progress / 0.55f
            playerY = 15f * (1f - t * t)
            playerZ = -46f - t * 12f
            pitchRad = (-0.5f + t * 1.1f).coerceIn(-1.1f, 1.1f)
            rollRad = sin(t * 9f) * 0.48f
        } else {
            // Phase 2 (0.55..1.0): Impact blackout & waking up in pitch-dark Ice Tunnel
            playerX = 0f
            playerY = 0f
            playerZ = -58f
            pitchRad = -0.15f * (1f - (progress - 0.55f) / 0.45f)
            rollRad = 0f
        }
        val blackout = when {
            progress < 0.45f -> 0f
            progress < 0.65f -> (progress - 0.45f) / 0.20f
            else -> (1f - (progress - 0.65f) / 0.35f).coerceIn(0f, 1f)
        }

        renderStateRef.set(
            RenderFrameState(
                playerX = playerX,
                playerY = playerY,
                playerZ = playerZ,
                eyeHeight = 1.4f,
                yawRad = yawRad,
                pitchRad = pitchRad,
                rollRad = rollRad,
                cameraMode = CameraMode.FIRST_PERSON,
                areaId = if (progress < 0.55f) AreaId.COLLAPSED_ENTRANCE else AreaId.ICE_TUNNEL,
                flashlightOn = false,
                hasFlashlight = false,
                collapseShake = if (progress < 0.6f) 1.0f else 0.15f,
                showWaypoint = false,
                settings = _uiState.value.settings
            )
        )

        _uiState.update { it.copy(blackoutAlpha = blackout, damageFlashAlpha = if (progress in 0.5f..0.68f) 0.75f else 0f) }

        if (collapseTimer <= 0f) {
            // Finish fall: player wakes injured, flashlight & backpack knocked ahead in the tunnel!
            val keepItems = _uiState.value.inventory.filter {
                it.type != ItemType.FLASHLIGHT && it.type != ItemType.BACKPACK &&
                    it.type != ItemType.CLIMBING_ROPE && it.type != ItemType.BROKEN_RADIO
            }
            _uiState.update {
                it.copy(
                    health = (it.health - 24f).coerceAtLeast(52f),
                    hasFlashlight = false,
                    flashlightOn = false,
                    isInCollapseCinematic = false,
                    blackoutAlpha = 0f,
                    damageFlashAlpha = 0f,
                    currentArea = AreaId.ICE_TUNNEL,
                    discoveredAreas = it.discoveredAreas + AreaId.ICE_TUNNEL,
                    currentMission = MissionId.M3_THE_DARKNESS,
                    inventory = keepItems
                )
            }
            val lang = _uiState.value.settings.language
            showCinematicBanner("MISSION 3: THE DARKNESS", LocalizedText.missionObjective(MissionId.M3_THE_DARKNESS, lang), 5.0f)
            showSubtitle(LocalizedText.collapseRecoverySpeech(lang), 5.5f)
            if (_uiState.value.settings.voiceGuideEnabled) {
                voiceGuide.speak(LocalizedText.collapseRecoverySpeech(lang), language = lang, force = true)
            }
            saveToSlot(0, silent = true)
        }
    }

    private fun terrainForArea(area: AreaId, y: Float): FootstepTerrain {
        return when (area) {
            AreaId.HIMALAYAN_TRAIL,
            AreaId.SNOWSTORM_ZONE,
            AreaId.COLLAPSED_ENTRANCE -> FootstepTerrain.DEEP_SNOW
            AreaId.ICE_TUNNEL,
            AreaId.UNDERGROUND_LAKE -> FootstepTerrain.CRACKING_ICE
            AreaId.HIDDEN_EXIT -> if (y > 4.0f) FootstepTerrain.DEEP_SNOW else FootstepTerrain.CAVERN_STONE
            AreaId.ABANDONED_CAMP,
            AreaId.ANCIENT_TEMPLE,
            AreaId.YETI_TERRITORY -> FootstepTerrain.CAVERN_STONE
        }
    }

    private fun caveReverbForArea(area: AreaId, y: Float): Float {
        return when (area) {
            AreaId.HIMALAYAN_TRAIL,
            AreaId.SNOWSTORM_ZONE,
            AreaId.COLLAPSED_ENTRANCE -> 0.0f
            AreaId.HIDDEN_EXIT -> if (y > 4.0f) 0.06f else 0.62f
            AreaId.ICE_TUNNEL -> 0.64f
            AreaId.ABANDONED_CAMP -> 0.70f
            AreaId.YETI_TERRITORY -> 0.78f
            AreaId.UNDERGROUND_LAKE -> 0.86f
            AreaId.ANCIENT_TEMPLE -> 0.90f
        }
    }

    private fun caveChamberScaleForArea(area: AreaId, y: Float): Float {
        return when (area) {
            AreaId.HIMALAYAN_TRAIL,
            AreaId.SNOWSTORM_ZONE,
            AreaId.COLLAPSED_ENTRANCE -> 0.0f
            AreaId.ICE_TUNNEL -> 0.30f
            AreaId.HIDDEN_EXIT -> if (y > 4.0f) 0.15f else 0.44f
            AreaId.ABANDONED_CAMP -> 0.58f
            AreaId.YETI_TERRITORY -> 0.80f
            AreaId.UNDERGROUND_LAKE -> 0.92f
            AreaId.ANCIENT_TEMPLE -> 0.96f
        }
    }

    private fun computeRelativeAngleDeg(targetX: Float, targetZ: Float): Float {
        val targetAngle = atan2(targetX - playerX, -(targetZ - playerZ))
        var diff = targetAngle - yawRad
        while (diff > PI.toFloat()) diff -= (2.0 * PI).toFloat()
        while (diff < -PI.toFloat()) diff += (2.0 * PI).toFloat()
        return diff * 180f / PI.toFloat()
    }

    private fun computeActiveWaypoint(st: GameUiState): WaypointTarget {
        return when (st.currentMission) {
            MissionId.M1_EXPEDITION, MissionId.M2_THE_FALL ->
                WaypointTarget(0f, 15f, -46f, "Cave Entrance Shelter", "Follow the glowing trail lanterns along the packed snow path.")
            MissionId.M3_THE_DARKNESS -> when {
                "item_damaged_flashlight" !in st.collectedInteractables ->
                    WaypointTarget(2.4f, 0f, -63.5f, "Dropped Flashlight", "Walk forward and tap Interact to pick up your flashlight.")
                "item_backpack_recovery" !in st.collectedInteractables ->
                    WaypointTarget(-2.3f, 0f, -68f, "Expedition Backpack", "Grab your dropped backpack with climbing rope and radio.")
                else ->
                    WaypointTarget(0f, 0f, -84f, "Yeti Footprints", "Continue north down the frozen tunnel.")
            }
            MissionId.M4_WATCHING ->
                WaypointTarget(0f, 0f, -84f, "Giant Yeti Footprints", "Inspect the giant footprints ahead and prepare to stay quiet.")
            MissionId.M5_SURVIVE -> when {
                "campfire_abandoned" !in st.litCampfires ->
                    WaypointTarget(0f, 0f, -112f, "Abandoned Campfire", "Light the campfire to warm up and keep the Yeti away.")
                "item_radio_a" !in st.collectedInteractables ->
                    WaypointTarget(9.5f, 0f, -119f, "Transceiver Coil", "Search the eastern camp tents for the radio transceiver coil.")
                else ->
                    WaypointTarget(0f, 0f, -148f, "Underground Lake", "Sneak north across the frozen subterranean lake.")
            }
            MissionId.M6_THE_SECRET -> when {
                !st.templeCarvingsExamined ->
                    WaypointTarget(0f, 0f, -194.5f, "Ancient Temple Murals", "Examine the Ancient Cave Temple murals and check the west arch for a secret.")
                "item_gate_key" !in st.collectedInteractables ->
                    WaypointTarget(4.5f, 0f, -193f, "Ancient Iron Key", "Collect the Ancient Iron Key from the eastern temple altar.")
                else ->
                    WaypointTarget(-11f, 0f, -233f, "Satellite Antenna", "Sneak carefully into Yeti Territory to recover the Satellite Antenna.")
            }
            MissionId.M7_ESCAPE -> when {
                !st.radioRestored && "item_radio_b" !in st.collectedInteractables ->
                    WaypointTarget(-11f, 0f, -233f, "Satellite Antenna", "Crouch with your light off in Yeti Territory to salvage the antenna.")
                "item_gate_key" !in st.collectedInteractables ->
                    WaypointTarget(4.5f, 0f, -193f, "Ancient Iron Key", "Retrieve the Iron Key from the Ancient Temple altar.")
                !st.caveGateUnlocked ->
                    WaypointTarget(0f, 0f, -249.5f, "Ancient Cave Exit Gate", "Unlock the iron cave gate with your Ancient Key.")
                !st.cliffClimbed ->
                    WaypointTarget(0f, 0f, -261.5f, "Ice Cliff Ascent", "Use your Climbing Rope at the glowing ice cliff to climb out.")
                !st.rescueSignalSent ->
                    WaypointTarget(0f, 7.1f, -274f, "Radio Relay Tower", "Broadcast your rescue signal from the Radio Relay Tower.")
                else ->
                    WaypointTarget(0f, 8.0f, -288.5f, "Rescue Extraction Flare", "Run to the burning red extraction flare ahead to escape!")
            }
        }
    }

    override fun onCleared() {
        stopLoop()
        audioEngine.stop()
        voiceGuide.shutdown()
        super.onCleared()
    }
}
