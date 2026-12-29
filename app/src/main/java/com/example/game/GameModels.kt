package com.example.game

enum class AppScreen {
    MAIN_MENU,
    PLAYING,
    ENDING
}

enum class ActiveOverlay {
    NONE,
    PAUSE,
    INVENTORY,
    MAP,
    SETTINGS,
    RADIO_AI,
    NOTE_READER,
    SAVE_LOAD,
    HOW_TO_PLAY,
    CREDITS,
    ENDINGS_ARCHIVE
}

enum class AppLanguage(val code: String, val label: String, val shortLabel: String) {
    ENGLISH("en", "English", "EN"),
    NEPALI("ne", "नेपाली", "ने");

    fun toggle(): AppLanguage = if (this == ENGLISH) NEPALI else ENGLISH
}

enum class CameraMode(val shortLabel: String, val fullLabel: String) {
    FIRST_PERSON("1ST", "First-Person View"),
    THIRD_PERSON_BACK("BACK", "Third-Person Back View"),
    THIRD_PERSON_FACE("FACE", "Front Face View");

    fun next(): CameraMode = when (this) {
        FIRST_PERSON -> THIRD_PERSON_BACK
        THIRD_PERSON_BACK -> THIRD_PERSON_FACE
        THIRD_PERSON_FACE -> FIRST_PERSON
    }
}

enum class AreaId(val index: Int, val title: String, val subtitle: String, val isOutdoor: Boolean) {
    HIMALAYAN_TRAIL(1, "Himalayan Mountain Trail", "4,820m — Khumbu Forbidden Ridge", true),
    SNOWSTORM_ZONE(2, "Snowstorm Zone", "Whiteout Blizzard — Zero Visibility", true),
    COLLAPSED_ENTRANCE(3, "Collapsed Cave Entrance", "Unstable Glacial Sinkhole", true),
    ICE_TUNNEL(4, "Underground Ice Tunnel", "Sub-Glacial Fracture Passage", false),
    ABANDONED_CAMP(5, "Abandoned Explorer Camp", "1998 Himalayan Survey Site", false),
    UNDERGROUND_LAKE(6, "Underground Lake", "Frozen Subterranean Basin", false),
    ANCIENT_TEMPLE(7, "Ancient Cave Temple", "Sanctum of the Mountain Guardian", false),
    YETI_TERRITORY(8, "Yeti Territory", "Bone Pillars & Predatory Nest", false),
    HIDDEN_EXIT(9, "Hidden Mountain Exit", "Ascent to Rescue Relay Overlook", true);

    companion object {
        fun fromIndex(idx: Int): AreaId = entries.firstOrNull { it.index == idx } ?: HIMALAYAN_TRAIL
    }
}

enum class MissionId(val number: Int, val title: String, val objectiveText: String) {
    M1_EXPEDITION(
        1,
        "MISSION 1: THE EXPEDITION",
        "Push north through the Himalayan snowstorm and reach the cave entrance for shelter."
    ),
    M2_THE_FALL(
        2,
        "MISSION 2: THE FALL",
        "Cross the snow-bridge into the cave mouth before hypothermia sets in."
    ),
    M3_THE_DARKNESS(
        3,
        "MISSION 3: THE DARKNESS",
        "Recover your damaged flashlight and backpack from the cavern floor."
    ),
    M4_WATCHING(
        4,
        "MISSION 4: SOMETHING IS WATCHING",
        "Follow the ice tunnel north. Inspect the giant tracks and wrecked gear."
    ),
    M5_SURVIVE(
        5,
        "MISSION 5: SURVIVE",
        "Evade the Yeti, reach the Abandoned Explorer Camp, light the campfire, and gather supplies."
    ),
    M6_THE_SECRET(
        6,
        "MISSION 6: THE SECRET",
        "Cross the Underground Lake to the Ancient Temple and uncover what happened to previous explorers."
    ),
    M7_ESCAPE(
        7,
        "MISSION 7: ESCAPE",
        "Repair the Emergency Radio (combine Radio + Components), unlock the Hidden Exit, climb out, and signal rescue."
    );

    companion object {
        fun fromNumber(num: Int): MissionId = entries.firstOrNull { it.number == num } ?: M1_EXPEDITION
    }
}

enum class YetiState(val label: String, val threatLevel: Float) {
    SLEEPING("Dormant", 0.0f),
    IDLE("Lurking", 0.15f),
    PATROLLING("Patrolling", 0.3f),
    INVESTIGATING("Investigating Sound", 0.55f),
    SEARCHING("Searching Area", 0.65f),
    STALKING("Stalking You", 0.78f),
    CHASING("HUNTING", 1.0f),
    ATTACKING("ATTACKING", 1.0f),
    STUNNED("Staggered", 0.10f),
    RETREATING("Retreating", 0.25f),
    RETURNING("Returning to Lair", 0.2f)
}

enum class BlizzardPhase(val label: String) {
    CLEAR("Clear Ridge"),
    APPROACHING("Storm Front"),
    WARNING("Whiteout Imminent"),
    WHITEOUT("Whiteout Blizzard"),
    SUBSIDING("Storm Clearing")
}

data class SnowFootprint(
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,
    val isRightFoot: Boolean,
    val depth: Float = 1.0f,
    val snowFill: Float = 0f // 0f = deep fresh print, 1f = completely covered by snowfall
)

enum class Difficulty(
    val label: String,
    val detectionMult: Float,
    val speedMult: Float,
    val damageMult: Float,
    val coldDrainMult: Float = 1.0f,
    val hazardDamageMult: Float = 1.0f
) {
    STORY("Story", 0.72f, 0.80f, 0.65f, 0.65f, 0.60f),
    NORMAL("Survival", 1.0f, 1.0f, 1.0f, 1.0f, 1.0f),
    NIGHTMARE("Nightmare", 1.35f, 1.18f, 1.45f, 1.38f, 1.45f)
}

enum class TrailTutorialStep(val stepIndex: Int) {
    MOVE_LOOK(1),
    CAMERA_LIGHT(2),
    RADAR_TENT(3),
    AXE_SHELTER(4),
    COMPLETED(5)
}

enum class GraphicsQuality(
    val label: String,
    val particleCount: Int,
    val fogDistance: Float,
    val detailLevel: Int
) {
    LOW("Low", 140, 48f, 0),
    MEDIUM("Medium", 280, 64f, 1),
    HIGH("High", 440, 80f, 2),
    ULTRA("Ultra", 620, 96f, 3)
}

enum class EndingType(
    val code: String,
    val title: String,
    val subtitle: String,
    val epilogue: String
) {
    ENDING_A_SURVIVAL(
        "A",
        "ENDING A: SURVIVAL",
        "Rescue Signal Confirmed — Lukla Helipad",
        "As the red extraction flare burned against the black Himalayan ridge, the rescue chopper broke through the storm wall. Behind you, the ancient cavern swallowed the echoing roar of the creature. You survived the Forbidden Himalayas—though no rescue report will ever believe what hunted you beneath the ice."
    ),
    ENDING_B_LOST(
        "B",
        "ENDING B: LOST IN THE HIMALAYAS",
        "Signal Terminated — Expedition Missing",
        "The freezing darkness closed in before you could reach the summit relay. Days later, the snowstorm buried the collapsed sinkhole once more. Your flickering headlamp became another silent warning for future climbers who venture too far off the Khumbu trail."
    ),
    ENDING_C_DISCOVERY(
        "C",
        "ENDING C: THE DISCOVERY",
        "Expedition Dossier Recovered",
        "You escaped with the lost 1998 survey journals and rubbings of the Ancient Temple carvings. Together they prove the Yeti is no mindless monster—it is an ancient territorial sentinel guarding a subterranean Himalayan sanctuary undisturbed for millennia. Humanity now holds proof, and a terrifying choice."
    ),
    ENDING_D_SECRET(
        "D",
        "ENDING D: THE GUARDIAN'S TRUTH",
        "Secret Ending — Chamber of the First Snow",
        "Inside the hidden western sanctuary, the Ancient Guardian Tablet revealed the unimaginable truth: the creatures were once sworn protectors sealed beneath the peaks to guard a primordial geothermal heart keeping the Himalayan glaciers in balance. As you reached the ridge under breaking stars, the Yeti watched silently from the cliff—and let you go."
    )
}

enum class ItemType(
    val id: String,
    val displayName: String,
    val description: String,
    val consumable: Boolean,
    val droppable: Boolean,
    val category: String
) {
    FLASHLIGHT("flashlight", "Expedition Flashlight", "Damaged LED beam. Essential in cave darkness, but attracts the Yeti's gaze.", false, false, "Equipment"),
    BROKEN_RADIO("broken_radio", "Broken Emergency Radio", "Cracked mountain transceiver. Combine with Radio Components to restore rescue signal.", false, false, "Equipment"),
    RESTORED_RADIO("restored_radio", "Restored Emergency Radio", "Repaired satellite beacon. Use at the Hidden Mountain Exit relay tower to summon rescue.", false, false, "Key Item"),
    BACKPACK("backpack", "Alpine Backpack", "Reinforced 45L expedition pack holding your survival kit.", false, false, "Equipment"),
    CLIMBING_ROPE("climbing_rope", "Climbing Rope", "40m braided glacier rope. Required to ascend the ice cliff at the Hidden Exit.", false, false, "Equipment"),
    FIRST_AID("first_aid", "Small First-Aid Kit", "Bandages & antiseptic. Restores +35 Health.", true, true, "Medical"),
    MED_SUPPLIES("med_supplies", "Expedition Medkit", "Trauma compress & thermal gel. Restores +55 Health and +1.5°C Warmth.", true, true, "Medical"),
    WATER_BOTTLE("water_bottle", "Insulated Water Bottle", "Electrolyte water. Restores +60 Stamina immediately.", true, true, "Survival"),
    BATTERY("battery", "Lithium Battery", "High-cold-tolerance cell. Recharges Flashlight by +55%.", true, true, "Power"),
    RATION_FOOD("ration_food", "Alpine Ration Bar", "High-calorie expedition bar. Restores +20 Health, +35 Stamina, +1.0°C Warmth.", true, true, "Survival"),
    MATCHES("matches", "Stormproof Matches", "Windproof ignition pack. Used to light campfires and stay warm.", false, true, "Tool"),
    RADIO_COMP_A("radio_comp_a", "Transceiver Coil", "Salvaged from the 1998 Explorer Camp. Combine with Broken Radio or Antenna.", false, false, "Key Item"),
    RADIO_COMP_B("radio_comp_b", "Satellite Antenna", "Recovered from the wrecked sled in Yeti Territory. Combine to restore Radio.", false, false, "Key Item"),
    CAVE_GATE_KEY("cave_gate_key", "Ancient Iron Key", "Weathered bronze-iron key taken from the Cave Temple altar. Unlocks the Hidden Exit gate.", false, false, "Key Item"),
    GUARDIAN_TABLET("guardian_tablet", "Ancient Guardian Tablet", "Carved stone relic from the Secret Chamber. Reveals the true origin of the Yeti.", false, false, "Secret"),
    DISTRACTION_STONE("stone", "Cave Stone", "Throw to create a sharp impact sound and lure the Yeti away from your path.", true, true, "Tactical"),
    EMERGENCY_FLARE("emergency_flare", "Emergency Signal Flare", "Blinding crimson magnesium flare. Stuns and blinds a nearby Yeti for 6 seconds, casts intense red light, and warms you slightly.", true, true, "Tactical"),
    OXYGEN_CANISTER("oxygen_canister", "Alpine Oxygen Canister", "Pressurized Himalayan O₂ bottle. Restores +55% Oxygen and +20 Stamina.", true, true, "Survival"),
    ICE_AXE("ice_axe", "Mountaineering Ice Axe", "Forged steel alpine pick. Climb sheer ice walls and swing to parry & stagger ambushing Yetis.", false, false, "Tool"),
    BIVOUAC_TENT("bivouac_tent", "Emergency Blizzard Tent", "Thermal alpine shelter tent. Pitch during whiteouts or avalanches to block freezing gales and rapidly restore warmth.", false, false, "Tool"),
    WARM_TEA("warm_tea", "Warm Sherpa Tea", "Steaming spiced Himalayan tea brewed at campfires. Restores +2.6°C Warmth, +50 Stamina, +18 HP & halves cold drain for 25s.", true, true, "Survival"),
    EXPEDITION_MAP("map", "Topographic Survey Map", "Auto-sketches subterranean passages as you explore.", false, false, "Equipment");

    companion object {
        fun fromId(id: String): ItemType? = entries.firstOrNull { it.id == id }
    }
}

data class InventoryEntry(
    val type: ItemType,
    val quantity: Int = 1
)

data class LoreNote(
    val id: String,
    val title: String,
    val author: String,
    val date: String,
    val areaId: AreaId,
    val body: String,
    val isIceCaveJournal: Boolean = false,
    val caveRegionTag: String = ""
)

enum class InteractableKind {
    PICKUP_ITEM,
    READ_NOTE,
    CAMPFIRE,
    EXAMINE_FOOTPRINTS,
    EXAMINE_CARVINGS,
    CAVE_GATE,
    CLIMB_CLIFF,
    CLIMB_ICE_WALL,
    RADIO_TOWER,
    RESCUE_EXTRACTION,
    SUPPLY_CRATE,
    SECRET_ALTAR
}

data class WorldInteractable(
    val id: String,
    val kind: InteractableKind,
    val label: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 2.6f,
    val itemType: ItemType? = null,
    val itemQuantity: Int = 1,
    val noteId: String? = null,
    val areaId: AreaId
)

data class GameSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val resolutionScale: Float = 1.0f, // 0.65 .. 1.0
    val shadowsEnabled: Boolean = true,
    val textureDetailHigh: Boolean = true,
    val antiAliasing: Boolean = true,
    val lookSensitivity: Float = 1.0f, // 0.4 .. 2.2
    val masterVolume: Float = 0.85f,
    val musicVolume: Float = 0.75f,
    val sfxVolume: Float = 0.90f,
    val menuMusicEnabled: Boolean = true,
    val voiceGuideEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val autoFollowCamera: Boolean = true,
    val brightness: Float = 1.15f, // 0.6 .. 1.5
    val fieldOfView: Float = 70f, // 55 .. 88
    val cameraShakeEnabled: Boolean = true,
    val headBobEnabled: Boolean = true,
    val subtitlesEnabled: Boolean = true,
    val difficulty: Difficulty = Difficulty.NORMAL
)

data class CinematicBanner(
    val title: String,
    val subtitle: String,
    val remainingSec: Float
)

data class SaveSlotSummary(
    val slotId: Int, // 0 = auto checkpoint, 1..3 = manual slots
    val slotLabel: String,
    val areaTitle: String,
    val missionTitle: String,
    val health: Int,
    val timestampMillis: Long,
    val isEmpty: Boolean
)

data class GameUiState(
    val screen: AppScreen = AppScreen.MAIN_MENU,
    val overlay: ActiveOverlay = ActiveOverlay.NONE,
    val isPaused: Boolean = false,
    val cameraMode: CameraMode = CameraMode.FIRST_PERSON,
    // Survival metrics
    val health: Float = 100f,
    val stamina: Float = 100f,
    val oxygen: Float = 100f,
    val bodyTempC: Float = 36.8f,
    val flashlightBattery: Float = 85f,
    val flashlightOn: Boolean = false,
    val hasFlashlight: Boolean = true,
    val fearLevel: Float = 0f,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val isHiding: Boolean = false,
    val isNearFire: Boolean = false,
    // World & progression
    val currentArea: AreaId = AreaId.HIMALAYAN_TRAIL,
    val discoveredAreas: Set<AreaId> = setOf(AreaId.HIMALAYAN_TRAIL),
    val currentMission: MissionId = MissionId.M1_EXPEDITION,
    val playerX: Float = 0f,
    val playerY: Float = 16f,
    val playerZ: Float = 10f,
    val playerYawDeg: Float = 0f,
    // Active Waypoint Guidance
    val waypointLabel: String = "Cave Entrance Shelter",
    val waypointDistanceM: Int = 56,
    val waypointRelativeAngleDeg: Float = 0f, // 0 = straight ahead, -left, +right
    // Yeti telemetry & ambush cues
    val yetiState: YetiState = YetiState.SLEEPING,
    val yetiDistance: Float = 999f,
    val yetiX: Float = 0f,
    val yetiZ: Float = -120f,
    val yetiRelativeAngleDeg: Float = 0f,
    val ambushWarningLevel: Float = 0f, // 0..1 proximity & stalking threat intensity
    val flareActiveRemainingSec: Float = 0f,
    // Weather Forecast Radar & Whiteout Blizzard telemetry
    val weatherPhase: BlizzardPhase = BlizzardPhase.CLEAR,
    val blizzardEtaSec: Int = 36,
    val whiteoutIntensity: Float = 0f, // 0..1 active whiteout storm severity
    val stormBearingDeg: Float = -35f,
    val windSpeedKmh: Int = 28,
    // Collectable Ice Axe tool state
    val hasIceAxe: Boolean = false,
    val iceAxeCooldownSec: Float = 0f,
    val iceAxeSwingFlashAlpha: Float = 0f,
    // Environmental Hazards (Avalanches & Cracking Lake Ice), Yeti Tracking, Tent & Sherpa Tea
    val avalancheWarningSec: Float = 0f,
    val avalancheActiveIntensity: Float = 0f, // 0..1 active snow-slide rush
    val thinIceStress: Float = 0f, // 0..1 frozen lake ice fracture tension
    val yetiTrackingFootprints: Boolean = false,
    val tentPitched: Boolean = false,
    val insideTent: Boolean = false,
    val warmTeaBuffSec: Float = 0f,
    val canBrewTea: Boolean = false,
    // Guided First-Minute Interactive Trail Tutorial
    val tutorialStep: TrailTutorialStep = TrailTutorialStep.MOVE_LOOK,
    val tutorialDismissed: Boolean = false,
    // Interactions & feedback
    val nearbyPrompt: String? = null,
    val nearbyInteractableId: String? = null,
    val subtitleText: String? = null,
    val toastMessage: String? = null,
    val cinematicBanner: CinematicBanner? = null,
    val isInCollapseCinematic: Boolean = false,
    val damageFlashAlpha: Float = 0f,
    val flareFlashAlpha: Float = 0f,
    val blackoutAlpha: Float = 0f,
    // Inventory & lore
    val inventory: List<InventoryEntry> = emptyList(),
    val collectedNotes: List<LoreNote> = emptyList(),
    val activeNote: LoreNote? = null,
    val litCampfires: Set<String> = emptySet(),
    val collectedInteractables: Set<String> = emptySet(),
    val caveGateUnlocked: Boolean = false,
    val cliffClimbed: Boolean = false,
    val radioRestored: Boolean = false,
    val rescueSignalSent: Boolean = false,
    val secretChamberFound: Boolean = false,
    val templeCarvingsExamined: Boolean = false,
    // Meta
    val activeEnding: EndingType? = null,
    val unlockedEndings: Set<EndingType> = emptySet(),
    val saveSlots: List<SaveSlotSummary> = emptyList(),
    val hasContinueSave: Boolean = false,
    val settings: GameSettings = GameSettings(),
    val playTimeSeconds: Long = 0L
)
