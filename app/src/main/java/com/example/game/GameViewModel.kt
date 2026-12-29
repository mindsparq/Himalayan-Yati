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
    val voiceGuide = VoiceGuideEngine(application)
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
        voiceGuide.speak(LocalizedText.introSpeech(lang), force = true)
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

    fun toggleLanguage() {
        val nextLang = _uiState.value.settings.language.toggle()
        updateSettings { it.copy(language = nextLang) }
        if (nextLang == AppLanguage.NEPALI) {
            showToast("भाषा: नेपाली")
            voiceGuide.speak("नेपाली भाषा र अडियो निर्देशन सक्रिय गरियो।", force = true)
        } else {
            showToast("Language: English")
            voiceGuide.speak("English voice guidance enabled.", force = true)
        }
    }

    fun toggleVoiceGuide() {
        val nextEnabled = !_uiState.value.settings.voiceGuideEnabled
        updateSettings { it.copy(voiceGuideEnabled = nextEnabled) }
        val lang = _uiState.value.settings.language
        if (!nextEnabled) {
            voiceGuide.stopSpeaking()
            showToast(if (lang == AppLanguage.NEPALI) "अडियो निर्देशन बन्द" else "Voice Guide muted")
        } else {
            showToast(if (lang == AppLanguage.NEPALI) "अडियो निर्देशन चालु" else "Voice Guide ON")
            speakCurrentGuidance(force = true)
        }
    }

    fun cycleCameraMode() {
        setCameraMode(_uiState.value.cameraMode.next())
    }

    fun setCameraMode(mode: CameraMode) {
        val lang = _uiState.value.settings.language
        _uiState.update { it.copy(cameraMode = mode) }
        val label = LocalizedText.cameraFull(mode, lang)
        showToast(label)
        voiceGuide.speak(
            if (lang == AppLanguage.NEPALI) "$label मा बदलियो।" else "Switched to $label.",
            force = true
        )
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
        voiceGuide.speak(spoken, force = force)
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
        val hasStone = st.inventory.any { it.type == ItemType.DISTRACTION_STONE && it.quantity > 0 }
        if (!hasStone) {
            showToast("No Cave Stones to throw")
            return
        }
        consumeItem(ItemType.DISTRACTION_STONE, 1)
        val impactX = (playerX + sin(yawRad) * 11f).coerceIn(-16f, 16f)
        val impactZ = (playerZ - cos(yawRad) * 11f).coerceIn(-248f, -56f)
        audioEngine.triggerRockHit()
        yetiAI.notifySound(SoundStimulus(impactX, impactZ, loudnessRadius = 38f, priority = 2), st.settings.difficulty)
        showToast("Threw Cave Stone — Yeti distracted!")
        showSubtitle("A sharp echo bounces off the cavern wall...", 3.0f)
    }

    fun interactWithNearby() {
        val st = _uiState.value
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
                voiceGuide.speak("Campfire lit. Stay nearby to restore your body temperature and oxygen. Now search the eastern tents for the transceiver coil.", force = true)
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

            InteractableKind.CLIMB_CLIFF -> {
                val hasRope = st.inventory.any { it.type == ItemType.CLIMBING_ROPE }
                if (!hasRope) {
                    showToast("Need Climbing Rope (from your Expedition Backpack)!")
                    return
                }
                audioEngine.triggerPickup()
                playerX = 0f
                playerY = 6.6f
                playerZ = -265.5f
                _uiState.update {
                    it.copy(
                        cliffClimbed = true,
                        collectedInteractables = it.collectedInteractables + obj.id
                    )
                }
                showCinematicBanner("ASCENDED TO RESCUE OVERLOOK", "Reach the Radio Relay Tower and transmit your rescue beacon!", 4.5f)
                showSubtitle("Made it up the ice wall! Now reach the relay mast and signal Lukla Rescue!", 4.5f)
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
                voiceGuide.speak("Oxygen restored. Keep moving carefully.", force = false)
            }
            ItemType.DISTRACTION_STONE -> {
                closeOverlay()
                throwDistractionStone()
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
            Discovered Areas: ${st.discoveredAreas.size}/9 | Notes Collected: ${st.collectedNotes.size}/6 | Secret Chamber: ${st.secretChamberFound} | Radio Restored: ${st.radioRestored}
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
        showSubtitle("God... look down the tunnel! That silhouette—it's real! Keep your light OFF and crouch!", 6.0f)
        voiceGuide.speak("The Yeti is ahead in the tunnel! Turn off your flashlight, tap crouch, and move quietly toward the abandoned camp.", force = true)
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
        crouchToggled = false
        playTimeSeconds = 0L
        clearInputs()
        yetiAI.reset()

        val startingInventory = listOf(
            InventoryEntry(ItemType.FLASHLIGHT, 1),
            InventoryEntry(ItemType.BROKEN_RADIO, 1),
            InventoryEntry(ItemType.BACKPACK, 1),
            InventoryEntry(ItemType.CLIMBING_ROPE, 1),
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
        firstEncounterTriggered = snap.firstEncounterTriggered
        playTimeSeconds = snap.playTimeSeconds
        yetiAI.restore(snap.yetiX, snap.yetiZ, snap.yetiState)

        val notes = snap.collectedNoteIds.mapNotNull { WorldData.getNoteById(it) }
        val discovered = snap.discoveredAreaIndices.map { AreaId.fromIndex(it) }.toSet()
        _uiState.update {
            it.copy(
                health = snap.health,
                stamina = snap.stamina,
                oxygen = snap.oxygen,
                bodyTempC = snap.bodyTempC,
                flashlightBattery = snap.flashlightBattery,
                flashlightOn = snap.flashlightOn,
                hasFlashlight = snap.hasFlashlight,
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
            voiceGuide.speak(LocalizedText.earlyTrailScareSpeech(lang), force = true)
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

            // Head bob & footstep audio + Yeti sound stimulus
            headBobPhase += dt * (if (wantSprint) 14.5f else if (crouchToggled) 6.5f else 10.2f)
            stepAccum += actualDist
            val stepThreshold = if (wantSprint) 1.55f else 1.95f
            if (stepAccum >= stepThreshold && isGrounded) {
                stepAccum = 0f
                val onSnow = st.currentArea.isOutdoor
                audioEngine.triggerPlayerStep(onSnow)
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
                audioEngine.triggerPlayerStep(st.currentArea.isOutdoor)
            }
        }

        // 3. Area Detection, Progression & Auto-Checkpoints
        val area = WorldData.areaAt(playerX, playerZ, playerY)
        var discovered = st.discoveredAreas
        var mission = st.currentMission
        if (area !in discovered) {
            discovered = discovered + area
            showCinematicBanner(area.title.uppercase(), area.subtitle, 3.6f)
            voiceGuide.speak("Entered ${area.title}.", force = false)
            if (area == AreaId.COLLAPSED_ENTRANCE && mission.number < 2) {
                mission = MissionId.M2_THE_FALL
                voiceGuide.speak("You reached the cave mouth! Walk forward across the snow bridge into shelter.", force = true)
            } else if (area == AreaId.ABANDONED_CAMP) {
                yetiAI.activateHunting()
                if (mission.number < 5) mission = MissionId.M5_SURVIVE
                voiceGuide.speak("You reached the Abandoned Explorer Camp. Light the campfire ahead to warm up, and watch for the Yeti.", force = true)
            } else if (area == AreaId.UNDERGROUND_LAKE && mission.number < 6) {
                mission = MissionId.M6_THE_SECRET
                voiceGuide.speak("Stay quiet across the Underground Lake and continue north to the Ancient Temple.", force = true)
            } else if (area == AreaId.ANCIENT_TEMPLE) {
                voiceGuide.speak("Ancient Cave Temple ahead. Inspect the murals and collect the Iron Key on the east altar.", force = true)
            } else if (area == AreaId.YETI_TERRITORY) {
                voiceGuide.speak("Entering Yeti Territory. Crouch and turn off your light while retrieving the Satellite Antenna.", force = true)
            }
            saveToSlot(0, silent = true)
        }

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
            voiceGuide.speak("Oxygen is running low. Pause to catch your breath or use an Oxygen Canister.", force = false)
        }

        if (nearLitFire) {
            bodyTemp = (bodyTemp + dt * 0.65f).coerceAtMost(37.2f)
        } else {
            val coldDrain = when (area) {
                AreaId.SNOWSTORM_ZONE, AreaId.COLLAPSED_ENTRANCE -> 0.085f
                AreaId.ICE_TUNNEL, AreaId.UNDERGROUND_LAKE -> 0.055f
                else -> 0.032f
            }
            bodyTemp = (bodyTemp - dt * coldDrain).coerceAtLeast(32.0f)
        }
        // Hypothermia damages health slowly below 33.6°C
        if (bodyTemp < 33.6f) {
            health = (health - dt * 1.8f).coerceAtLeast(0f)
        }
        if (bodyTemp < 34.2f && lowTempVoiceCooldown <= 0f) {
            lowTempVoiceCooldown = 34f
            voiceGuide.speak("Warning, hypothermia risk. Find a campfire or use rations to warm up.", force = false)
        }

        // Flashlight battery drain & realistic low-battery / Yeti-proximity flicker
        if (flashOn) {
            battery = (battery - dt * 0.52f).coerceAtLeast(0f)
            if (battery < 15f && lowBatVoiceCooldown <= 0f) {
                lowBatVoiceCooldown = 35f
                voiceGuide.speak("Flashlight battery is below fifteen percent. Recharge with a spare battery soon.", force = false)
            }
            if (battery <= 0f) {
                flashOn = false
                audioEngine.triggerClick()
                showToast("Flashlight battery dead!")
            }
        }
        if (flashlightFlickerTimer > 0f) flashlightFlickerTimer -= dt

        val isHiding = crouchToggled && WorldData.isInHidingSpot(playerX, playerZ)
        val hasGuardianTablet = st.inventory.any { it.type == ItemType.GUARDIAN_TABLET }

        // 5. Yeti AI Tick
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
            difficulty = st.settings.difficulty
        )

        if (yetiAI.justRoared) {
            audioEngine.triggerRoar()
            vibrateHazard(210L)
            flashlightFlickerTimer = 1.6f
            if (yetiVoiceCooldown <= 0f) {
                yetiVoiceCooldown = 20f
                voiceGuide.speak("The Yeti spotted you! Run or turn off your light and hide!", force = false)
            }
        }
        if (yetiAI.justGrowled) audioEngine.triggerGrowl()
        if (yetiAI.justStepped) audioEngine.triggerYetiStep()
        if (yetiAI.dealDamageAmount > 0f) {
            health = (health - yetiAI.dealDamageAmount).coerceAtLeast(0f)
            damageFlash = 0.85f
            audioEngine.triggerImpact()
            vibrateHazard(280L)
        }

        val yetiDist = if (yetiAI.visible) WorldData.dist2D(playerX, playerZ, yetiAI.x, yetiAI.z) else 999f

        // Fear System
        var fearTarget = 0f
        if (!area.isOutdoor && !flashOn && !nearLitFire) fearTarget += 28f
        if (yetiDist < 26f) fearTarget += ((1f - yetiDist / 26f) * 58f)
        if (yetiAI.state == YetiState.CHASING || yetiAI.state == YetiState.ATTACKING) fearTarget = 100f
        if (nearLitFire) fearTarget = (fearTarget - 35f).coerceAtLeast(0f)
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
                litCampfires = st.litCampfires,
                collectedInteractables = st.collectedInteractables,
                caveGateUnlocked = st.caveGateUnlocked,
                rescueSignalSent = st.rescueSignalSent,
                collapseShake = if (yetiAI.justRoared) 0.85f else 0f,
                waypointX = activeWaypoint.x,
                waypointY = activeWaypoint.y,
                waypointZ = activeWaypoint.z,
                showWaypoint = true,
                yetiPose = yetiAI.poseSnapshot(),
                settings = st.settings
            )
        )

        // 8. Push Spatial Stereo Audio Parameters
        val yetiAngle = atan2(yetiAI.x - playerX, -(yetiAI.z - playerZ)) - yawRad
        val yetiPan = sin(yetiAngle).coerceIn(-1f, 1f)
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
                isNearFire = nearLitFire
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
                    nearbyPrompt = promptText,
                    nearbyInteractableId = bestObj?.id,
                    damageFlashAlpha = damageFlash,
                    playTimeSeconds = playTimeSeconds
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
            showCinematicBanner("MISSION 3: THE DARKNESS", "You survived the fall. Recover your dropped flashlight & backpack ahead.", 5.0f)
            showSubtitle("My ribs... radio's dead. I can see the faint glow of my dropped flashlight just ahead.", 5.5f)
            voiceGuide.speak("You survived the collapse into the ice tunnel. Walk forward to pick up your glowing flashlight and dropped backpack.", force = true)
            saveToSlot(0, silent = true)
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
