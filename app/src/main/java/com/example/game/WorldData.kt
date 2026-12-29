package com.example.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Aabb2D(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val areaId: AreaId,
    val baseY: Float = 0f,
    val endY: Float = baseY,
    val ceilingY: Float = 99f,
    val isOutdoor: Boolean = false
) {
    fun contains(x: Float, z: Float, margin: Float = 0f): Boolean {
        return x >= minX + margin && x <= maxX - margin && z >= minZ + margin && z <= maxZ - margin
    }

    fun floorYAt(z: Float): Float {
        if (abs(endY - baseY) < 0.001f) return baseY
        val t = ((maxZ - z) / max(0.01f, maxZ - minZ)).coerceIn(0f, 1f)
        return baseY + (endY - baseY) * t
    }
}

data class SolidCollider(
    val id: String,
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val height: Float,
    val blocksVision: Boolean = true,
    val isGate: Boolean = false
)

data class HidingSpot(
    val id: String,
    val x: Float,
    val z: Float,
    val radius: Float,
    val areaId: AreaId
)

data class CampfireSpot(
    val id: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val areaId: AreaId
)

data class Vec3(val x: Float, val y: Float, val z: Float)

object WorldData {

    const val PLAYER_RADIUS = 0.55f

    val walkableZones: List<Aabb2D> = listOf(
        // Area 1: Himalayan Mountain Trail
        Aabb2D(-11f, 11f, -14.5f, 14f, AreaId.HIMALAYAN_TRAIL, baseY = 16f, endY = 16f, ceilingY = 80f, isOutdoor = true),
        // Area 2: Snowstorm Zone (slight downhill slope toward sinkhole)
        Aabb2D(-13f, 13f, -38.5f, -13.5f, AreaId.SNOWSTORM_ZONE, baseY = 16f, endY = 15f, ceilingY = 80f, isOutdoor = true),
        // Area 3: Collapsed Cave Entrance
        Aabb2D(-8f, 8f, -52f, -37.5f, AreaId.COLLAPSED_ENTRANCE, baseY = 15f, endY = 15f, ceilingY = 30f, isOutdoor = true),
        // Area 4: Underground Ice Tunnel
        Aabb2D(-6.5f, 6.5f, -97f, -54f, AreaId.ICE_TUNNEL, baseY = 0f, endY = 0f, ceilingY = 5.6f, isOutdoor = false),
        // Area 5: Abandoned Explorer Camp
        Aabb2D(-17f, 17f, -133f, -95.5f, AreaId.ABANDONED_CAMP, baseY = 0f, endY = 0f, ceilingY = 9.0f, isOutdoor = false),
        // Area 6: Underground Lake — South shore, Natural Rock Bridge, West Cliff Ledge, North shore
        Aabb2D(-16f, 16f, -140.5f, -131.5f, AreaId.UNDERGROUND_LAKE, baseY = 0f, endY = 0f, ceilingY = 11.5f, isOutdoor = false),
        Aabb2D(-4.6f, 4.6f, -172.5f, -139.5f, AreaId.UNDERGROUND_LAKE, baseY = 0f, endY = 0f, ceilingY = 11.5f, isOutdoor = false),
        Aabb2D(-16f, -9.2f, -166.5f, -139.5f, AreaId.UNDERGROUND_LAKE, baseY = 0f, endY = 0f, ceilingY = 11.5f, isOutdoor = false),
        Aabb2D(-16f, 16f, -173f, -164.5f, AreaId.UNDERGROUND_LAKE, baseY = 0f, endY = 0f, ceilingY = 11.5f, isOutdoor = false),
        // Area 7: Ancient Cave Temple + Secret West Chamber
        Aabb2D(-18f, 18f, -209f, -171.5f, AreaId.ANCIENT_TEMPLE, baseY = 0f, endY = 0f, ceilingY = 12.0f, isOutdoor = false),
        Aabb2D(-27f, -16.5f, -196f, -182f, AreaId.ANCIENT_TEMPLE, baseY = 0f, endY = 0f, ceilingY = 7.2f, isOutdoor = false),
        // Area 8: Yeti Territory
        Aabb2D(-18f, 18f, -251f, -207.5f, AreaId.YETI_TERRITORY, baseY = 0f, endY = 0f, ceilingY = 10.5f, isOutdoor = false),
        // Area 9: Hidden Mountain Exit (lower gate chamber + upper climbable overlook)
        Aabb2D(-8f, 8f, -263f, -249.5f, AreaId.HIDDEN_EXIT, baseY = 0f, endY = 0f, ceilingY = 12.0f, isOutdoor = false),
        Aabb2D(-10f, 10f, -292f, -262.5f, AreaId.HIDDEN_EXIT, baseY = 6.5f, endY = 8.0f, ceilingY = 80f, isOutdoor = true)
    )

    val solidObstacles: List<SolidCollider> = listOf(
        // Area 1 & 2 Himalayan boulders & snowdrifts
        SolidCollider("rock_a1_w", -9.5f, -5.8f, -4f, 0.5f, 3.0f),
        SolidCollider("rock_a1_e", 6.2f, 9.8f, -10f, -6f, 2.8f),
        SolidCollider("rock_a2_w", -10.5f, -6.8f, -27f, -22.5f, 3.4f),
        SolidCollider("rock_a2_e", 5.5f, 9.5f, -33f, -28.5f, 3.2f),

        // Area 4 Ice Tunnel stalagmite pillars
        SolidCollider("ice_pillar_1", -5.2f, -2.8f, -76f, -73.5f, 5.4f),
        SolidCollider("ice_pillar_2", 2.6f, 5.2f, -88f, -85.5f, 5.4f),

        // Area 5 Abandoned Explorer Camp tents & boulders
        SolidCollider("tent_1", -13.5f, -8.5f, -110f, -104.5f, 2.6f),
        SolidCollider("tent_2", 8.5f, 13.5f, -114f, -108.5f, 2.6f),
        SolidCollider("tent_3", -12.5f, -7.5f, -125f, -120f, 2.5f),
        SolidCollider("camp_rock_e", 6.5f, 10.5f, -127f, -123f, 3.2f),

        // Area 6 Lake rocks
        SolidCollider("lake_rock_w", -14.8f, -11.5f, -154f, -150.5f, 3.5f),

        // Area 7 Ancient Cave Temple monoliths
        SolidCollider("temple_pillar_sw", -10.5f, -7.5f, -184f, -181f, 11.5f),
        SolidCollider("temple_pillar_se", 7.5f, 10.5f, -184f, -181f, 11.5f),
        SolidCollider("temple_pillar_nw", -10.5f, -7.5f, -200f, -197f, 11.5f),
        SolidCollider("temple_pillar_ne", 7.5f, 10.5f, -200f, -197f, 11.5f),
        SolidCollider("temple_altar", -2.2f, 2.2f, -193f, -189f, 1.5f, blocksVision = false),

        // Area 8 Yeti Territory bone pillars & shelter boulders
        SolidCollider("yeti_pillar_1", -12f, -8.5f, -222f, -218.5f, 7.5f),
        SolidCollider("yeti_pillar_2", 8.5f, 12f, -225f, -221.5f, 7.5f),
        SolidCollider("yeti_rock_mid", -3.2f, 3.2f, -234f, -230f, 3.2f),
        SolidCollider("yeti_pillar_3", -11f, -7.5f, -244f, -240.5f, 8.0f),
        SolidCollider("yeti_pillar_4", 8f, 11.5f, -244f, -240.5f, 8.0f),

        // Locked gate between Area 8 and Area 9
        SolidCollider("cave_exit_gate", -8f, 8f, -251.5f, -250.2f, 6.0f, blocksVision = false, isGate = true)
    )

    val hidingSpots: List<HidingSpot> = listOf(
        HidingSpot("hide_tunnel_1", -4.5f, -78f, 2.4f, AreaId.ICE_TUNNEL),
        HidingSpot("hide_camp_tent1", -14.8f, -107f, 2.7f, AreaId.ABANDONED_CAMP),
        HidingSpot("hide_camp_rock", 12.2f, -125f, 2.7f, AreaId.ABANDONED_CAMP),
        HidingSpot("hide_lake_west", -14.2f, -156f, 2.7f, AreaId.UNDERGROUND_LAKE),
        HidingSpot("hide_temple_sw", -13.5f, -182.5f, 2.8f, AreaId.ANCIENT_TEMPLE),
        HidingSpot("hide_temple_secret", -23f, -189f, 3.5f, AreaId.ANCIENT_TEMPLE),
        HidingSpot("hide_yeti_rock", -13.5f, -220f, 2.8f, AreaId.YETI_TERRITORY),
        HidingSpot("hide_yeti_mid", 0f, -235.5f, 2.6f, AreaId.YETI_TERRITORY),
        HidingSpot("hide_yeti_east", 13.5f, -242f, 2.8f, AreaId.YETI_TERRITORY)
    )

    val campfires: List<CampfireSpot> = listOf(
        CampfireSpot("campfire_abandoned", 0f, 0f, -112f, AreaId.ABANDONED_CAMP),
        CampfireSpot("campfire_temple", 0f, 0f, -178f, AreaId.ANCIENT_TEMPLE)
    )

    val loreNotes: List<LoreNote> = listOf(
        LoreNote(
            id = "note_1",
            title = "Sherpa Warning — Khumbu North Ridge",
            author = "Pemba Sherpa",
            date = "Nov 14, 1998",
            areaId = AreaId.HIMALAYAN_TRAIL,
            body = "Dr. Vance refused to turn back when the barometer plummeted. Local elders call this northern fissure 'Metoh-Kangmi's Throat'. Never shelter inside the ice sinkhole during a whiteout. The wind doesn't howl from the sky—it breathes from beneath."
        ),
        LoreNote(
            id = "note_2",
            title = "Survey Camp Log #04",
            author = "Dr. Elena Vance",
            date = "Nov 17, 1998",
            areaId = AreaId.ABANDONED_CAMP,
            body = "The sinkhole collapsed behind us. Three days underground. Our floodlights failed one by one, and last night something stood beyond the campfire ring—at least three meters tall, white-grey coat matted with cave frost. Keep beams OFF when you hear heavy breathing. It hunts light and sprinting footsteps."
        ),
        LoreNote(
            id = "note_3",
            title = "Emergency Radio Repair Schematic",
            author = "R. Karki (Comms Tech)",
            date = "Nov 18, 1998",
            areaId = AreaId.ABANDONED_CAMP,
            body = "Transceiver coil is still here in the north supply crate, but the Satellite Antenna fell off the sled when we fled south past the lake into the beast's lair. Combine a Broken Radio with both components to restore rescue frequency 121.5 MHz at the high cliff relay."
        ),
        LoreNote(
            id = "note_4",
            title = "Lake Crossing Observation",
            author = "Dr. Elena Vance",
            date = "Nov 19, 1998",
            areaId = AreaId.UNDERGROUND_LAKE,
            body = "The subterranean lake never freezes solid—warm thermal vents rise from the abyssal crust below. Look closely at the carved walls ahead. Those aren't tribal hunting trophies. They are wards placed by monks centuries ago, depicting a towering white guardian keeping something sealed."
        ),
        LoreNote(
            id = "note_5",
            title = "The Guardian Chronicle",
            author = "Dr. Elena Vance",
            date = "Nov 21, 1998",
            areaId = AreaId.ANCIENT_TEMPLE,
            body = "I finally translated the crimson ochre murals! The Yeti did not attack us when we froze in silence beside the altar. It dragged our broken lantern away from the sacred western breach. There is a hidden sanctuary wall to the WEST of this temple chamber—if anyone finds this, look behind the cracked western arch."
        ),
        LoreNote(
            id = "note_6",
            title = "Tablet of the First Snow",
            author = "Ancient Himalayan Monastic Order",
            date = "Circa 1140 CE",
            areaId = AreaId.ANCIENT_TEMPLE,
            body = "To the trespasser who descends beneath the white peaks: The Metoh-Kangmi is neither demon nor beast, but the last sworn warden of the geothermal heart beneath Mount Khumbu. It drives away loud intruders whose flares and explosives would shatter the ice vault. Carry this tablet in peace to the northern ridge, and the Guardian shall judge your mercy."
        ),
        LoreNote(
            id = "journal_ice_1",
            title = "Ice Cave Journal I — Retinal Burn & Magnesium",
            author = "Dr. Henrik Lindholm (Glaciologist)",
            date = "Dec 02, 1998",
            areaId = AreaId.ICE_TUNNEL,
            body = "Sub-glacial tunnel log: Its pupils are dilated for pitch-black ice vaults. When Pemba struck a red magnesium Emergency Flare two paces away, the giant recoiled violently, shielding its eyes for nearly six full seconds before retreating into the mist. Open campfire flames also push it back if you hold ground beside the embers.",
            isIceCaveJournal = true,
            caveRegionTag = "Sub-Glacial Ice Tunnel"
        ),
        LoreNote(
            id = "journal_ice_2",
            title = "Ice Cave Journal II — Acoustic Blindspot",
            author = "Dr. Henrik Lindholm (Glaciologist)",
            date = "Dec 04, 1998",
            areaId = AreaId.ABANDONED_CAMP,
            body = "The ice walls act like an acoustic amphitheater. Heavy sprinting boots echo thirty meters down the gallery and draw it straight to you. Yet that sensitivity is also a weakness: tossing a loose Cave Stone against a distant ice pillar creates a sharp clatter that tricks the beast into abandoning its patrol path.",
            isIceCaveJournal = true,
            caveRegionTag = "Abandoned Survey Cavern"
        ),
        LoreNote(
            id = "journal_ice_3",
            title = "Ice Cave Journal III — The Cold Beam Trap",
            author = "Dr. Henrik Lindholm (Glaciologist)",
            date = "Dec 06, 1998",
            areaId = AreaId.UNDERGROUND_LAKE,
            body = "By the frozen subterranean lake I proved its hunting sight relies on contrast. A lit LED flashlight beam nearly doubles the distance from which it spots a climber across the fog. Kill the beam, crouch behind rocky alcoves or boulders, and even four meters away it sniffs right past you without attacking.",
            isIceCaveJournal = true,
            caveRegionTag = "Underground Frozen Lake"
        ),
        LoreNote(
            id = "journal_ice_4",
            title = "Ice Cave Journal IV — The Warden's Truce",
            author = "Dr. Henrik Lindholm (Glaciologist)",
            date = "Dec 08, 1998",
            areaId = AreaId.YETI_TERRITORY,
            body = "Final entry etched on frost-bitten parchment: It is not mindless rage. Deep in the western hidden arch of the Ancient Temple lies the Guardian Tablet. When I held the relic with my flashlight extinguished and knelt motionless, the beast lowered its claws, growled softly, and turned back into the dark.",
            isIceCaveJournal = true,
            caveRegionTag = "Yeti Nest Ice Cavern"
        )
    )

    val interactables: List<WorldInteractable> = listOf(
        // Area 1: Trail
        WorldInteractable("item_note_1", InteractableKind.READ_NOTE, "Read Sherpa Warning Note", 4.2f, 16f, 2f, noteId = "note_1", areaId = AreaId.HIMALAYAN_TRAIL),
        WorldInteractable("item_batt_trail", InteractableKind.PICKUP_ITEM, "Pick up Lithium Battery", -4.5f, 16f, -6f, itemType = ItemType.BATTERY, areaId = AreaId.HIMALAYAN_TRAIL),
        WorldInteractable("item_o2_trail", InteractableKind.PICKUP_ITEM, "Pick up Oxygen Canister", 0.5f, 16f, -11f, itemType = ItemType.OXYGEN_CANISTER, areaId = AreaId.HIMALAYAN_TRAIL),

        // Area 2: Snowstorm Zone
        WorldInteractable("item_ice_axe_ridge", InteractableKind.PICKUP_ITEM, "Take Mountaineering Ice Axe", -3.2f, 15.6f, -19.5f, itemType = ItemType.ICE_AXE, areaId = AreaId.SNOWSTORM_ZONE),
        WorldInteractable("item_matches_storm", InteractableKind.PICKUP_ITEM, "Pick up Stormproof Matches", -5.2f, 15.5f, -24f, itemType = ItemType.MATCHES, areaId = AreaId.SNOWSTORM_ZONE),
        WorldInteractable("item_ration_storm", InteractableKind.PICKUP_ITEM, "Pick up Alpine Ration Bar", 5.0f, 15.3f, -28f, itemType = ItemType.RATION_FOOD, areaId = AreaId.SNOWSTORM_ZONE),
        WorldInteractable("item_flare_storm", InteractableKind.PICKUP_ITEM, "Pick up Emergency Signal Flare", -2.2f, 15.2f, -33f, itemType = ItemType.EMERGENCY_FLARE, areaId = AreaId.SNOWSTORM_ZONE),

        // Area 4: Ice Tunnel (Mission 3 & 4)
        WorldInteractable("item_damaged_flashlight", InteractableKind.PICKUP_ITEM, "Recover Damaged Flashlight", 2.4f, 0f, -63.5f, itemType = ItemType.FLASHLIGHT, areaId = AreaId.ICE_TUNNEL),
        WorldInteractable("item_ice_axe_tunnel", InteractableKind.PICKUP_ITEM, "Take Mountaineering Ice Axe", -2.8f, 0f, -66.0f, itemType = ItemType.ICE_AXE, areaId = AreaId.ICE_TUNNEL),
        WorldInteractable("item_backpack_recovery", InteractableKind.PICKUP_ITEM, "Recover Expedition Backpack", -2.3f, 0f, -68f, itemType = ItemType.BACKPACK, areaId = AreaId.ICE_TUNNEL),
        WorldInteractable("item_stone_1", InteractableKind.PICKUP_ITEM, "Pick up Cave Stones (x2)", 3.5f, 0f, -75f, itemType = ItemType.DISTRACTION_STONE, itemQuantity = 2, areaId = AreaId.ICE_TUNNEL),
        WorldInteractable("item_journal_ice_1", InteractableKind.READ_NOTE, "Collect Ice Cave Journal I", -3.4f, 0f, -71f, noteId = "journal_ice_1", areaId = AreaId.ICE_TUNNEL),
        WorldInteractable("examine_footprints_1", InteractableKind.EXAMINE_FOOTPRINTS, "Examine Enormous Yeti Footprints", 0f, 0f, -84f, radius = 3.2f, areaId = AreaId.ICE_TUNNEL),

        // Area 5: Abandoned Explorer Camp
        WorldInteractable("campfire_abandoned", InteractableKind.CAMPFIRE, "Light Campfire (Matches)", 0f, 0f, -112f, radius = 3.0f, areaId = AreaId.ABANDONED_CAMP),
        WorldInteractable("item_o2_camp", InteractableKind.PICKUP_ITEM, "Take Oxygen Canister", -4.5f, 0f, -113f, itemType = ItemType.OXYGEN_CANISTER, areaId = AreaId.ABANDONED_CAMP),
        WorldInteractable("item_note_2", InteractableKind.READ_NOTE, "Read Dr. Vance's Camp Log", -6.5f, 0f, -108f, noteId = "note_2", areaId = AreaId.ABANDONED_CAMP),
        WorldInteractable("item_note_3", InteractableKind.READ_NOTE, "Read Radio Repair Schematic", 6.8f, 0f, -111f, noteId = "note_3", areaId = AreaId.ABANDONED_CAMP),
        WorldInteractable("item_radio_comp_a", InteractableKind.PICKUP_ITEM, "Take Transceiver Coil (Radio Part)", 9.5f, 0f, -119f, itemType = ItemType.RADIO_COMP_A, areaId = AreaId.ABANDONED_CAMP),
        WorldInteractable("item_batt_camp", InteractableKind.PICKUP_ITEM, "Open Supply Crate (2x Batteries)", -9.0f, 0f, -117f, itemType = ItemType.BATTERY, itemQuantity = 2, areaId = AreaId.ABANDONED_CAMP),
        WorldInteractable("item_med_camp", InteractableKind.PICKUP_ITEM, "Take Expedition Medkit", 4.5f, 0f, -125f, itemType = ItemType.MED_SUPPLIES, areaId = AreaId.ABANDONED_CAMP),
        WorldInteractable("item_flare_camp", InteractableKind.PICKUP_ITEM, "Take Emergency Signal Flares (x2)", -5.2f, 0f, -121f, itemType = ItemType.EMERGENCY_FLARE, itemQuantity = 2, areaId = AreaId.ABANDONED_CAMP),
        WorldInteractable("item_journal_ice_2", InteractableKind.READ_NOTE, "Collect Ice Cave Journal II", 11.2f, 0f, -123f, noteId = "journal_ice_2", areaId = AreaId.ABANDONED_CAMP),

        // Area 6: Underground Lake
        WorldInteractable("ice_wall_lake_west", InteractableKind.CLIMB_ICE_WALL, "Scale Sheer Ice Wall (Ice Axe)", -10.2f, 0f, -141.5f, radius = 3.2f, areaId = AreaId.UNDERGROUND_LAKE),
        WorldInteractable("item_note_4", InteractableKind.READ_NOTE, "Read Lake Crossing Observation", -12.5f, 0f, -146f, noteId = "note_4", areaId = AreaId.UNDERGROUND_LAKE),
        WorldInteractable("item_batt_lake", InteractableKind.PICKUP_ITEM, "Pick up Lithium Battery", -12.2f, 0f, -159f, itemType = ItemType.BATTERY, areaId = AreaId.UNDERGROUND_LAKE),
        WorldInteractable("item_water_lake", InteractableKind.PICKUP_ITEM, "Take Insulated Water Bottle", 2.8f, 0f, -155f, itemType = ItemType.WATER_BOTTLE, areaId = AreaId.UNDERGROUND_LAKE),
        WorldInteractable("item_journal_ice_3", InteractableKind.READ_NOTE, "Collect Ice Cave Journal III", -2.8f, 0f, -163f, noteId = "journal_ice_3", areaId = AreaId.UNDERGROUND_LAKE),

        // Area 7: Ancient Cave Temple + Secret Chamber
        WorldInteractable("campfire_temple", InteractableKind.CAMPFIRE, "Light Brazier Campfire", 0f, 0f, -178f, radius = 3.0f, areaId = AreaId.ANCIENT_TEMPLE),
        WorldInteractable("examine_carvings", InteractableKind.EXAMINE_CARVINGS, "Inspect Ancient Guardian Murals", 9.0f, 0f, -191f, radius = 3.2f, areaId = AreaId.ANCIENT_TEMPLE),
        WorldInteractable("item_note_5", InteractableKind.READ_NOTE, "Read The Guardian Chronicle", 3.5f, 0f, -191f, noteId = "note_5", areaId = AreaId.ANCIENT_TEMPLE),
        WorldInteractable("item_cave_key", InteractableKind.PICKUP_ITEM, "Take Ancient Iron Gate Key", 0f, 0f, -194.5f, itemType = ItemType.CAVE_GATE_KEY, areaId = AreaId.ANCIENT_TEMPLE),
        WorldInteractable("secret_guardian_altar", InteractableKind.SECRET_ALTAR, "Take Ancient Guardian Tablet", -23.5f, 0f, -189f, radius = 3.0f, itemType = ItemType.GUARDIAN_TABLET, noteId = "note_6", areaId = AreaId.ANCIENT_TEMPLE),

        // Area 8: Yeti Territory
        WorldInteractable("ice_wall_yeti_bypass", InteractableKind.CLIMB_ICE_WALL, "Climb Sheer Ice Wall (Ice Axe)", 12.2f, 0f, -214.5f, radius = 3.2f, areaId = AreaId.YETI_TERRITORY),
        WorldInteractable("item_radio_comp_b", InteractableKind.PICKUP_ITEM, "Salvage Satellite Antenna (Radio Part)", -11f, 0f, -233f, itemType = ItemType.RADIO_COMP_B, areaId = AreaId.YETI_TERRITORY),
        WorldInteractable("item_med_yeti", InteractableKind.PICKUP_ITEM, "Pick up Expedition Medkit", 11.5f, 0f, -231f, itemType = ItemType.MED_SUPPLIES, areaId = AreaId.YETI_TERRITORY),
        WorldInteractable("item_stone_yeti", InteractableKind.PICKUP_ITEM, "Pick up Cave Stones (x3)", 5.5f, 0f, -218f, itemType = ItemType.DISTRACTION_STONE, itemQuantity = 3, areaId = AreaId.YETI_TERRITORY),
        WorldInteractable("item_batt_yeti", InteractableKind.PICKUP_ITEM, "Pick up Lithium Battery", -5.5f, 0f, -244f, itemType = ItemType.BATTERY, areaId = AreaId.YETI_TERRITORY),
        WorldInteractable("item_flare_yeti", InteractableKind.PICKUP_ITEM, "Pick up Emergency Signal Flares (x2)", 7.2f, 0f, -226f, itemType = ItemType.EMERGENCY_FLARE, itemQuantity = 2, areaId = AreaId.YETI_TERRITORY),
        WorldInteractable("item_journal_ice_4", InteractableKind.READ_NOTE, "Collect Ice Cave Journal IV", -6.2f, 0f, -228f, noteId = "journal_ice_4", areaId = AreaId.YETI_TERRITORY),

        // Area 9: Hidden Mountain Exit
        WorldInteractable("exit_cave_gate", InteractableKind.CAVE_GATE, "Unlock Ancient Cave Gate", 0f, 0f, -249.5f, radius = 3.2f, areaId = AreaId.YETI_TERRITORY),
        WorldInteractable("exit_ice_cliff", InteractableKind.CLIMB_CLIFF, "Climb Sheer Ice Cliff (Ice Axe / Rope)", 0f, 0f, -261.5f, radius = 3.4f, areaId = AreaId.HIDDEN_EXIT),
        WorldInteractable("exit_radio_tower", InteractableKind.RADIO_TOWER, "Transmit Rescue Beacon (Restored Radio)", 0f, 7.1f, -274f, radius = 3.4f, areaId = AreaId.HIDDEN_EXIT),
        WorldInteractable("exit_rescue_point", InteractableKind.RESCUE_EXTRACTION, "Reach Rescue Overlook & Ignite Flare", 0f, 8.0f, -288.5f, radius = 4.2f, areaId = AreaId.HIDDEN_EXIT)
    )

    val yetiPatrolWaypoints: List<Vec3> = listOf(
        Vec3(-5f, 0f, -118f),
        Vec3(8f, 0f, -124f),
        Vec3(0f, 0f, -152f),
        Vec3(-6f, 0f, -186f),
        Vec3(7f, 0f, -198f),
        Vec3(-6f, 0f, -220f),
        Vec3(9f, 0f, -234f),
        Vec3(-8f, 0f, -242f),
        Vec3(0f, 0f, -214f)
    )

    fun areaAt(x: Float, z: Float, y: Float): AreaId {
        // Distinguish upper mountain vs underground by Y/Z
        if (z > -53f && y > 10f) {
            return when {
                z > -14f -> AreaId.HIMALAYAN_TRAIL
                z > -38f -> AreaId.SNOWSTORM_ZONE
                else -> AreaId.COLLAPSED_ENTRANCE
            }
        }
        return when {
            z > -96f -> AreaId.ICE_TUNNEL
            z > -132f -> AreaId.ABANDONED_CAMP
            z > -172f -> AreaId.UNDERGROUND_LAKE
            z > -208f -> AreaId.ANCIENT_TEMPLE
            z > -250f -> AreaId.YETI_TERRITORY
            else -> AreaId.HIDDEN_EXIT
        }
    }

    fun resolveMovement(
        curX: Float,
        curY: Float,
        curZ: Float,
        targetX: Float,
        targetZ: Float,
        gateUnlocked: Boolean,
        cliffClimbed: Boolean
    ): Vec3 {
        // Try full move, then slide along X, then slide along Z
        val full = tryPosition(targetX, curY, targetZ, gateUnlocked, cliffClimbed)
        if (full != null) return full

        val slideX = tryPosition(targetX, curY, curZ, gateUnlocked, cliffClimbed)
        if (slideX != null) return slideX

        val slideZ = tryPosition(curX, curY, targetZ, gateUnlocked, cliffClimbed)
        if (slideZ != null) return slideZ

        return Vec3(curX, curY, curZ)
    }

    private fun tryPosition(
        x: Float,
        curY: Float,
        z: Float,
        gateUnlocked: Boolean,
        cliffClimbed: Boolean
    ): Vec3? {
        // Find matching walkable zone compatible with current elevation
        var matchedZone: Aabb2D? = null
        for (zone in walkableZones) {
            if (zone.contains(x, z, PLAYER_RADIUS)) {
                val zy = zone.floorYAt(z)
                // Prevent stepping directly up the 6.5m ice cliff without climbing, or teleporting back up to surface
                if (abs(zy - curY) <= 2.6f || (cliffClimbed && z <= -262f && curY >= 5.0f)) {
                    matchedZone = zone
                    break
                }
            }
        }
        if (matchedZone == null) return null

        // Check solid colliders
        for (obs in solidObstacles) {
            if (obs.isGate && gateUnlocked) continue
            if (x + PLAYER_RADIUS > obs.minX && x - PLAYER_RADIUS < obs.maxX &&
                z + PLAYER_RADIUS > obs.minZ && z - PLAYER_RADIUS < obs.maxZ
            ) {
                return null
            }
        }
        return Vec3(x, matchedZone.floorYAt(z), z)
    }

    fun hasLineOfSight(x1: Float, z1: Float, x2: Float, z2: Float): Boolean {
        val steps = 16
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val px = x1 + (x2 - x1) * t
            val pz = z1 + (z2 - z1) * t
            for (obs in solidObstacles) {
                if (!obs.blocksVision) continue
                if (px >= obs.minX && px <= obs.maxX && pz >= obs.minZ && pz <= obs.maxZ) {
                    return false
                }
            }
        }
        return true
    }

    fun isInHidingSpot(x: Float, z: Float): Boolean {
        for (spot in hidingSpots) {
            val dx = x - spot.x
            val dz = z - spot.z
            if (dx * dx + dz * dz <= spot.radius * spot.radius) return true
        }
        return false
    }

    fun dist2D(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x2 - x1
        val dz = z2 - z1
        return sqrt(dx * dx + dz * dz)
    }

    fun getNoteById(id: String): LoreNote? = loreNotes.firstOrNull { it.id == id }
}
