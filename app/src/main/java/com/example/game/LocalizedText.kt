package com.example.game

import com.example.ai.RadioChannel

object LocalizedText {

    fun areaTitle(area: AreaId, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        area.title
    } else when (area) {
        AreaId.HIMALAYAN_TRAIL -> "हिमालय पर्वत बाटो"
        AreaId.SNOWSTORM_ZONE -> "हिमआँधी क्षेत्र"
        AreaId.COLLAPSED_ENTRANCE -> "भासिएको गुफा द्वार"
        AreaId.ICE_TUNNEL -> "भूमिगत बरफ सुरुङ"
        AreaId.ABANDONED_CAMP -> "पुरानो अन्वेषक शिविर"
        AreaId.UNDERGROUND_LAKE -> "भूमिगत जमेको ताल"
        AreaId.ANCIENT_TEMPLE -> "प्राचीन गुफा मन्दिर"
        AreaId.YETI_TERRITORY -> "येतीको इलाका"
        AreaId.HIDDEN_EXIT -> "गोप्य हिमाली निकास"
    }

    fun missionTitle(m: MissionId, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        m.title
    } else when (m) {
        MissionId.M1_EXPEDITION -> "मिसन १: हिमालय यात्रा"
        MissionId.M2_THE_FALL -> "मिसन २: हिउँको पहिरो"
        MissionId.M3_THE_DARKNESS -> "मिसन ३: अँध्यारो सुरुङ"
        MissionId.M4_WATCHING -> "मिसन ४: कोही हेर्दैछ"
        MissionId.M5_SURVIVE -> "मिसन ५: जीवित रहनुहोस्"
        MissionId.M6_THE_SECRET -> "मिसन ६: प्राचीन रहस्य"
        MissionId.M7_ESCAPE -> "मिसन ७: उद्धार र निकास"
    }

    fun missionObjective(m: MissionId, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        m.objectiveText
    } else when (m) {
        MissionId.M1_EXPEDITION -> "चम्किलो बाटो पछ्याउँदै उत्तरतिर गुफाको सुरक्षित आश्रयमा पुग्नुहोस्।"
        MissionId.M2_THE_FALL -> "चिसो बढ्नुअघि हिउँको पुल पार गरेर गुफाभित्र पस्नुहोस्।"
        MissionId.M3_THE_DARKNESS -> "अगाडि खसेको टर्चलाइट र झोला उठाउनुहोस्।"
        MissionId.M4_WATCHING -> "बरफ सुरुङ हुँदै अघि बढ्नुहोस् र ठूला पाइलाहरू जाँच्नुहोस्।"
        MissionId.M5_SURVIVE -> "येतीबाट जोगिँदै पुरानो शिविरमा आगो बाल्नुहोस् र सामान खोज्नुहोस्।"
        MissionId.M6_THE_SECRET -> "भूमिगत ताल पार गरी प्राचीन मन्दिरको रहस्य र साँचो खोज्नुहोस्।"
        MissionId.M7_ESCAPE -> "रेडियो मर्मत गरी ढोका खोल्नुहोस्, भीर चढ्नुहोस् र उद्धार संकेत पठाउनुहोस्।"
    }

    fun cameraShort(mode: CameraMode, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        mode.shortLabel
    } else when (mode) {
        CameraMode.FIRST_PERSON -> "आँखा"
        CameraMode.THIRD_PERSON_BACK -> "पछाडि"
        CameraMode.THIRD_PERSON_FACE -> "अनुहार"
    }

    fun cameraFull(mode: CameraMode, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        mode.fullLabel
    } else when (mode) {
        CameraMode.FIRST_PERSON -> "अगाडिबाट आफैँ हिँडेको दृश्य"
        CameraMode.THIRD_PERSON_BACK -> "पछाडिबाट हिँडेको दृश्य"
        CameraMode.THIRD_PERSON_FACE -> "अगाडि अनुहार देखिने दृश्य"
    }

    fun directionChip(relDeg: Float, lang: AppLanguage): String {
        val absDeg = kotlin.math.abs(relDeg)
        return if (lang == AppLanguage.ENGLISH) {
            when {
                absDeg <= 22f -> "AHEAD"
                relDeg in 22f..130f -> "RIGHT"
                relDeg in -130f..-22f -> "LEFT"
                else -> "BEHIND"
            }
        } else {
            when {
                absDeg <= 22f -> "अगाडि"
                relDeg in 22f..130f -> "दायाँ"
                relDeg in -130f..-22f -> "बायाँ"
                else -> "पछाडि"
            }
        }
    }

    fun directionSpoken(relDeg: Float, lang: AppLanguage): String {
        val absDeg = kotlin.math.abs(relDeg)
        return if (lang == AppLanguage.ENGLISH) {
            when {
                absDeg <= 22f -> "straight ahead"
                relDeg in 22f..65f -> "slightly to your right"
                relDeg in 65f..135f -> "to your right"
                relDeg in -65f..-22f -> "slightly to your left"
                relDeg in -135f..-65f -> "to your left"
                else -> "behind you, turn around"
            }
        } else {
            when {
                absDeg <= 22f -> "सिधा अगाडि"
                relDeg in 22f..65f -> "अलिकति दायाँतिर"
                relDeg in 65f..135f -> "दायाँतिर"
                relDeg in -65f..-22f -> "अलिकति बायाँतिर"
                relDeg in -135f..-65f -> "बायाँतिर"
                else -> "पछाडि फर्केर"
            }
        }
    }

    fun menuSubtitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Survive the storm. Descend into frozen caverns. Outsmart what hunts beneath the peaks."
    } else {
        "हिमआँधीसँग जुध्नुहोस्। बरफका गुफामा ओर्लिनुहोस्। हिमालमुनि लुकेको येतीबाट जोगिनुहोस्।"
    }

    fun menuStartLabel(hasSave: Boolean, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        if (hasSave) "CONTINUE EXPEDITION" else "START EXPEDITION"
    } else {
        if (hasSave) "यात्रा जारी राख्नुहोस्" else "खेल सुरु गर्नुहोस्"
    }

    fun menuNewGameLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "NEW GAME" else "नयाँ खेल"
    fun menuLoadLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "LOAD" else "लोड"
    fun menuSettingsLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "SETTINGS" else "सेटिङ"
    fun menuHelpLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "GUIDE" else "निर्देशन"
    fun menuEndingsLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "ENDINGS" else "अन्त्यहरू"
    fun menuCreditsLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "CREDITS" else "श्रेय"
    fun menuExitLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "EXIT" else "बाहिर"

    fun hudLight(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "LIGHT" else "टर्च"
    fun hudSprint(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "RUN" else "दौड"
    fun hudCrouch(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "DUCK" else "झुक"
    fun hudJump(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "JUMP" else "उफ्र"
    fun hudRock(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "ROCK" else "ढुङ्गा"
    fun hudFlare(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "FLARE" else "फ्लेयर"
    fun hudMed(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "MED" else "औषधि"
    fun hudBat(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "BAT" else "ब्याट्री"
    fun hudAxe(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "AXE" else "बन्चरो"
    fun hudRadarShort(phase: BlizzardPhase, etaSec: Int, lang: AppLanguage): String = when (phase) {
        BlizzardPhase.WHITEOUT -> if (lang == AppLanguage.ENGLISH) "WHT" else "आँधी!"
        BlizzardPhase.WARNING -> "${etaSec}s!"
        BlizzardPhase.APPROACHING -> "${etaSec}s"
        BlizzardPhase.SUBSIDING -> if (lang == AppLanguage.ENGLISH) "CLR" else "शान्त"
        BlizzardPhase.CLEAR -> "${etaSec}s"
    }

    fun ambushBadge(state: YetiState, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        when (state) {
            YetiState.STUNNED -> "YETI BLINDED"
            YetiState.CHASING, YetiState.ATTACKING -> "YETI CHASE!"
            else -> "YETI NEAR"
        }
    } else {
        when (state) {
            YetiState.STUNNED -> "येती अन्धो!"
            YetiState.CHASING, YetiState.ATTACKING -> "येती पछाडि!"
            else -> "येती नजिक!"
        }
    }

    // Rich, cinematic, concise Base Camp radio voice scripts (spoken by Gemini Neural TTS)
    fun introSpeech(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Base Camp to Explorer. Whiteout conditions are closing in fast. Follow the glowing trail markers straight north to the cave shelter, keep an eye on your oxygen and body warmth, and stay sharp on the ridge."
    } else {
        "बेस क्याम्पबाट सन्देश। हिमआँधी तीव्र बन्दैछ। जमिनको चम्किलो बाटो पछ्याउँदै सिधा उत्तर गुफाको आश्रयतर्फ अगाडि बढ्नुहोस्। अक्सिजन र शरीरको तापक्रममा ध्यान दिनुहोस्, डाँडामा केही असामान्य हलचल देखिएको छ।"
    }

    fun earlyTrailScareSpeech(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Hold everything! Something massive just crossed the ridge ahead of you! Do not stop in the open—follow the trail lanterns quickly into the cave entrance."
    } else {
        "सावधान! तपाईंको अगाडि हिउँको डाँडाबाट एउटा विशाल छायाँ पार भयो! खुला हिउँमा नरोकिनुहोस्—चम्किलो बत्तीहरू पछ्याउँदै तुरुन्तै गुफाभित्र पस्नुहोस्।"
    }

    fun earlyTrailScareTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "MOVEMENT ON THE RIDGE"
    } else {
        "हिउँको डाँडामा विशाल छायाँ!"
    }

    fun earlyTrailScareBody(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "A towering silhouette roared across the snowstorm! Hurry down the glowing path to the cave entrance."
    } else {
        "हिमआँधीबीच विशाल येती गर्जियो! चम्किलो बाटो पछ्याउँदै छिटो गुफाको द्वारतिर जानुहोस्।"
    }

    fun collapseRecoverySpeech(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Easy now, you survived the collapse. Your flashlight is glowing just ahead in the ice tunnel. Pick up your light and backpack, and stay quiet."
    } else {
        "बिस्तारै उठ्नुहोस्, तपाईं पहिरोबाट जोगिनुभयो। अगाडि बरफ सुरुङमा तपाईंको टर्च चम्किरहेको छ। टर्च र झोला उठाउनुहोस् र शान्त भएर अघि बढ्नुहोस्।"
    }

    fun firstYetiSpeech(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Contact ahead! That's the Yeti in the tunnel. Cut your flashlight immediately, crouch low, and slip past quietly toward the abandoned camp."
    } else {
        "अगाडि खतरा! सुरुङमा येती देखिएको छ। तुरुन्त टर्च बन्द गर्नुहोस्, तल झुक्नुहोस् र आवाज ननिकाली पुरानो शिविरतिर अघि बढ्नुहोस्।"
    }

    // --- Expedition Radio AI Bilingual Labels & Content ---
    fun radioTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "EXPEDITION RADIO"
    } else {
        "अभियान रेडियो AI"
    }

    fun radioWelcome(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Lukla Base Camp online on 121.5 MHz. Live vitals telemetry locked. Choose a specialist channel below or tap any quick briefing—tap the speaker icon on any reply for studio voice playback."
    } else {
        "लुक्ला बेस क्याम्प १२१.५ MHz मा जोडिएको छ। तपाईंको लाइभ स्वास्थ्य र स्थान संकेत प्राप्त भयो। तलको विशेषज्ञ च्यानल छान्नुहोस् वा छिटो प्रश्न सोध्नुहोस्—कुनै पनि उत्तर सुन्न स्पिकर आइकन थिच्नुहोस्।"
    }

    fun radioCleared(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Radio log cleared. Base Camp relay standing by."
    } else {
        "रेडियो संवाद सफा गरियो। बेस क्याम्प अर्को सन्देशको प्रतीक्षामा छ।"
    }

    fun radioPlaceholder(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Ask Base Camp..."
    } else {
        "बेस क्याम्पलाई सोध्नुहोस्..."
    }

    fun radioLoading(isHighThinking: Boolean, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        if (isHighThinking) "Analyzing ancient expedition clues..." else "Receiving Base Camp transmission..."
    } else {
        if (isHighThinking) "प्राचीन गुफा र अभियानका संकेतहरू विश्लेषण हुँदैछ..." else "बेस क्याम्पबाट सन्देश आउँदैछ..."
    }

    fun channelTitle(channel: RadioChannel, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        channel.title
    } else when (channel) {
        RadioChannel.DEEP_MYSTERY -> "रहस्य विश्लेषक"
        RadioChannel.TACTICAL_YETI -> "येती रणनीति"
        RadioChannel.BASE_CAMP -> "बेस क्याम्प उद्धार"
        RadioChannel.QUICK_COMMS -> "छिटो सल्लाह"
    }

    fun channelBadge(channel: RadioChannel, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        channel.badge
    } else when (channel) {
        RadioChannel.DEEP_MYSTERY -> "गहन विश्लेषण"
        RadioChannel.TACTICAL_YETI -> "रणनीति"
        RadioChannel.BASE_CAMP -> "स्वास्थ्य"
        RadioChannel.QUICK_COMMS -> "छिटो"
    }

    fun channelSubtitle(channel: RadioChannel, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        channel.subtitle
    } else when (channel) {
        RadioChannel.DEEP_MYSTERY -> "प्राचीन भित्तेचित्र, १९९८ अभियान र गोप्य अन्त्यको गहन विश्लेषण"
        RadioChannel.TACTICAL_YETI -> "येतीबाट लुक्ने, ध्यान मोड्ने र सुरक्षित बाटोको रणनीति"
        RadioChannel.BASE_CAMP -> "चिसो, अक्सिजन, प्राथमिक उपचार र रेडियो मर्मत मार्गदर्शन"
        RadioChannel.QUICK_COMMS -> "खतराको बेला तुरुन्तै छोटो र स्पष्ट निर्देशन"
    }

    fun radioQuickPrompts(lang: AppLanguage): List<String> = if (lang == AppLanguage.ENGLISH) {
        listOf(
            "Where should I go next?",
            "How do I hide from the Yeti right now?",
            "How do I restore oxygen & body warmth?",
            "Decode the 1998 expedition & Secret Ending"
        )
    } else {
        listOf(
            "अब म कता जाने र के गर्ने?",
            "अहिले येतीबाट कसरी लुक्ने र बच्ने?",
            "अक्सिजन र शरीरको तापक्रम कसरी जोगाउने?",
            "१९९८ अभियान र गोप्य अन्त्यको रहस्य बताउनुहोस्"
        )
    }

    fun voiceGeneratingLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Preparing voice..."
    } else {
        "आवाज तयार हुँदैछ..."
    }

    fun voicePlayingLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Base Camp Speaking • Tap to Stop"
    } else {
        "बेस क्याम्प बोल्दैछ • रोक्न थिच्नुहोस्"
    }

    // --- Full Menu & Overlay Bilingual Translations ---
    fun closeLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "CLOSE" else "बन्द"
    fun backLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "BACK" else "पछाडि"

    // Pause Menu
    fun pauseTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "EXPEDITION PAUSED" else "खेल रोकियो"
    fun pauseResume(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "RESUME" else "जारी राख्नुहोस्"
    fun pauseRestart(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "RESTART CHECKPOINT" else "चेकपोइन्टबाट पुन: सुरु"
    fun pauseSaveLoad(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "SAVE / LOAD GAME" else "सेभ / लोड गर्नुहोस्"
    fun pauseSettings(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "SETTINGS" else "सेटिङहरू"
    fun pauseHowToPlay(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "SURVIVAL GUIDE" else "खेल्ने तरिका"
    fun pauseMainMenu(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "RETURN TO MAIN MENU" else "मुख्य मेनुमा फर्कनुहोस्"

    // Save / Load
    fun saveLoadTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "SAVE & LOAD EXPEDITION" else "सेभ र लोड स्लटहरू"
    fun slotLabel(slotId: Int, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        if (slotId == 0) "AUTO CHECKPOINT" else "MANUAL SLOT $slotId"
    } else {
        if (slotId == 0) "अटो चेकपोइन्ट" else "सेभ स्लट $slotId"
    }
    fun emptySlotLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Empty Save Slot" else "खाली सेभ स्लट"
    fun saveBtn(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "SAVE" else "सेभ"
    fun loadBtn(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "LOAD" else "लोड"

    // Settings
    fun settingsTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "EXPEDITION SETTINGS" else "अभियान सेटिङहरू"
    fun settingsLanguageSection(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "VOICE & LANGUAGE" else "भाषा र आवाज"
    fun settingsGameplaySection(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "GAMEPLAY & DIFFICULTY" else "खेल र कठिनाइ"
    fun settingsGraphicsSection(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "GRAPHICS & ATMOSPHERE" else "ग्राफिक्स र दृश्य"
    fun settingsAudioSection(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "AUDIO & VOICE" else "ध्वनि र भ्वाइस"
    fun settingsControlsSection(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "CONTROLS & CAMERA" else "नियन्त्रण र क्यामेरा"
    fun settingsDifficulty(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Difficulty" else "कठिनाइ स्तर"
    fun settingsQuality(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Graphics Quality" else "ग्राफिक्स गुणस्तर"
    fun settingsShadows(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Dynamic Torch Shadows" else "टर्चको छाया प्रभाव"
    fun settingsSubtitles(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "On-Screen Subtitles" else "पर्दामा सबटाइटल"
    fun settingsMenuMusic(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Himalayan Menu Music" else "हिमाली मेनु संगीत"
    fun settingsVoiceGuide(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Studio Voice Guidance" else "स्टुडियो भ्वाइस निर्देशन"
    fun settingsAutoFollow(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Auto-Follow Trail Camera" else "स्वचालित बाटो क्यामेरा"
    fun settingsMasterVol(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Master Volume" else "मुख्य ध्वनि"
    fun settingsMusicVol(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Ambience & Music" else "वातावरण र संगीत"
    fun settingsSfxVol(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Horror & Effects SFX" else "डर र प्रभाव ध्वनि"
    fun settingsBrightness(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Cavern Brightness" else "गुफाको उज्यालोपन"
    fun settingsSensitivity(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Look Sensitivity" else "क्यामेरा संवेदनशीलता"

    fun difficultyLabel(d: Difficulty, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        d.label
    } else when (d) {
        Difficulty.STORY -> "कथा"
        Difficulty.NORMAL -> "सर्भाइभल"
        Difficulty.NIGHTMARE -> "भयानक"
    }

    fun graphicsQualityLabel(q: GraphicsQuality, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        q.label
    } else when (q) {
        GraphicsQuality.LOW -> "कम"
        GraphicsQuality.MEDIUM -> "मध्यम"
        GraphicsQuality.HIGH -> "उच्च"
        GraphicsQuality.ULTRA -> "अल्ट्रा"
    }

    // How To Play
    fun guideTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "SURVIVAL GUIDE" else "हिमाली जीवित रहने तरिका"
    fun guideCards(lang: AppLanguage): List<Pair<String, String>> = if (lang == AppLanguage.ENGLISH) {
        listOf(
            "Movement, Camera & Stealth" to "Use the left thumbstick to move and drag the right side to look around. Switch freely between 1st Person, Back View, and Face View. Crouch (DUCK) behind boulders or tents with your flashlight OFF to vanish from the Yeti.",
            "Emergency Flare & Quick Belt" to "Use the bottom Quick-Use Belt for instant one-tap access to Emergency Flares, O₂ Canisters, Medkits, Batteries, and Cave Stones. Igniting a Flare near the Yeti blinds it for 6 seconds so you can sprint to safety!",
            "Ambush Cues & Dynamic Chase" to "Watch for glowing crimson edge arcs showing which direction the Yeti is stalking from, and follow the glowing ground lanterns and corner radar to every landmark.",
            "Cold, Oxygen & Campfires" to "High altitude drains Oxygen (O₂) while sprinting and freezes your body temperature. Light campfires with Matches to warm up, restore O₂, and deter the Yeti.",
            "4 Endings & Radio Rescue" to "Find the Transceiver Coil (Camp) and Satellite Antenna (Yeti Territory), combine them in your Backpack to repair the Radio, unlock the Ancient Gate, and discover the Western Temple Secret Chamber for Ending D!"
        )
    } else {
        listOf(
            "हिँडाइ, क्यामेरा र लुक्ने तरिका" to "बायाँ जोइस्टिकले हिँड्नुहोस् र दायाँपट्टि तानेर चारैतिर हेर्नुहोस्। आँखा, पछाडि र अनुहार दृश्य सजिलै फेर्नुहोस्। येती नजिक हुँदा टर्च बन्द गरेर ढुङ्गा वा पालपछाडि झुकेर लुक्नुहोस्।",
            "आकस्मिक फ्लेयर र क्विक बेल्ट" to "तलको क्विक बेल्टबाट एकै ट्यापमा फ्लेयर, अक्सिजन, औषधि, ब्याट्री र ढुङ्गा प्रयोग गर्नुहोस्। येती नजिक फ्लेयर बाल्दा यो ६ सेकेन्डका लागि अन्धो हुन्छ र तपाईं सुरक्षित भाग्न सक्नुहुन्छ!",
            "खतरा संकेत र बाटो निर्देशन" to "पर्दाको किनारामा चम्किने रातो संकेतले येती कुन दिशाबाट आउँदैछ देखाउँछ। जमिनको चम्किलो बाटो र कुनाको रडार पछ्याउँदै अघि बढ्नुहोस्।",
            "चिसो, अक्सिजन र आगो" to "उच्च हिमाली हावामा दौडँदा अक्सिजन घट्छ र चिसोले स्वास्थ्य कमजोर बनाउँछ। सलाईले आगो बालेर शरीर तताउनुहोस्, अक्सिजन बढाउनुहोस् र येतीलाई टाढा राख्नुहोस्।",
            "४ अन्त्य र उद्धार रेडियो" to "पुरानो शिविरबाट ट्रान्सिभर कोइल र येती इलाकाबाट एन्टेना संकलन गरी झोलामा रेडियो मर्मत गर्नुहोस्। गोप्य अन्त्य (Ending D) का लागि प्राचीन मन्दिरको पश्चिमपट्टिको गोप्य कोठा खोज्नुहोस्!"
        )
    }

    // Endings Archive & Ending Screen
    fun endingsArchiveTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "ENDINGS ARCHIVE" else "अन्त्य अभिलेख"
    fun endingsUnlockedCount(count: Int, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Unlocked $count / 4 Himalayan Outcomes"
    } else {
        "$count / ४ हिमाली अन्त्यहरू अनलक भए"
    }
    fun endingLockedLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "LOCKED — DISCOVER IN GAME" else "बन्द — खेलमा पत्ता लगाउनुहोस्"
    fun endingTitle(e: EndingType, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        e.title
    } else when (e) {
        EndingType.ENDING_A_SURVIVAL -> "अन्त्य A: जीवित उद्धार"
        EndingType.ENDING_B_LOST -> "अन्त्य B: हिमालयमा विलीन"
        EndingType.ENDING_C_DISCOVERY -> "अन्त्य C: प्राचीन सत्यको खोज"
        EndingType.ENDING_D_SECRET -> "अन्त्य D: हिमाली रक्षकको गोप्य अन्त्य"
    }
    fun endingSummary(e: EndingType, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        e.epilogue
    } else when (e) {
        EndingType.ENDING_A_SURVIVAL -> "तपाईंले उद्धार संकेत पठाएर लुक्ला हेलिकप्टर बोलाउनुभयो। हिमआँधीमुनिबाट जीवितै फर्कनुभयो, तर येतीको रहस्य अझै बरफमुनि नै छ।"
        EndingType.ENDING_B_LOST -> "चिसो हिमआँधी र येतीको आक्रमणले तपाईंको अभियान यहीँ समाप्त भयो। हिमालयले अर्को अन्वेषकलाई सधैँका लागि निल्यो।"
        EndingType.ENDING_C_DISCOVERY -> "तपाईंले १९९८ अभियानका सबै रहस्य र प्राचीन भित्तेचित्र प्रमाणसहित संसारसामु ल्याएर सुरक्षित उद्धार प्राप्त गर्नुभयो।"
        EndingType.ENDING_D_SECRET -> "गोप्य मन्दिरको पवित्र शिलालेख बोकेर तपाईंले येतीलाई शान्त पार्नुभयो। हिमालयको प्राचीन रक्षकले तपाईंलाई सुरक्षित बाटो दियो।"
    }
    fun endingStatTime(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "EXPEDITION TIME" else "अभियान समय"
    fun endingStatAreas(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "AREAS EXPLORED" else "खोजिएका क्षेत्र"
    fun endingStatNotes(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "NOTES FOUND" else "भेटिएका नोट"
    fun endingRetryBtn(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "RETRY CHECKPOINT" else "चेकपोइन्ट पुन: प्रयास"

    // Credits
    fun creditsTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "CREDITS" else "श्रेय र निर्माण"
    fun creditsTagline(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Real-Time 3D Himalayan Survival Horror Engine"
    } else {
        "रियल-टाइम 3D हिमाली सर्भाइभल हरर अनुभव"
    }
    fun creditsBody(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Built natively for Android using OpenGL ES 2.0 custom procedural 3D shaders, swirling blizzard particles, articulated Yeti AI, dynamic chase camera, procedural stereo horror audio, Room checkpoints, and bilingual studio voice & Expedition Radio guidance."
    } else {
        "एन्ड्रोइडका लागि कस्टम 3D OpenGL ES 2.0 शेडर, हिमआँधी कण प्रभाव, येती AI, डायनामिक चेज क्यामेरा, थ्रीडी साउन्ड इन्जिन, सेभ चेकपोइन्ट र नेपाली-अङ्ग्रेजी स्टुडियो भ्वाइस तथा अभियान रेडियोसहित निर्माण गरिएको।"
    }

    // Inventory & Notes & Map
    fun inventoryTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "EXPEDITION BACKPACK" else "अभियान झोला"
    fun tabItems(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "GEAR" else "सामान"
    fun tabNotes(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "NOTES" else "नोटहरू"
    fun tabMissions(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "MISSIONS" else "मिसनहरू"
    fun useBtn(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "USE" else "प्रयोग"
    fun combineBtn(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "COMBINE" else "जोड्नुहोस्"
    fun dropBtn(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "DROP" else "फाल्नुहोस्"
    fun selectCombineHint(name: String, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Combining with $name — tap another Radio part"
    } else {
        "$name सँग जोड्न अर्को रेडियो पार्ट छान्नुहोस्"
    }
    fun noNotesYet(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "No expedition logs recovered yet. Explore the trail, abandoned camp, and temple."
    } else {
        "अहिलेसम्म कुनै अभियान नोट भेटिएको छैन। बाटो, पुरानो शिविर र प्राचीन मन्दिरमा खोज्नुहोस्।"
    }
    fun readBtn(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "READ" else "पढ्नुहोस्"
    fun noteReaderHeader(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "EXPEDITION LOG" else "अभियान अभिलेख"
    fun mapTitle(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "KHUMBU EXPEDITION MAP" else "खुम्बु हिमालय नक्सा"
    fun mapSubtitle(discovered: Int, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "9 Interconnected Alpine & Subterranean Zones • $discovered/9 Explored"
    } else {
        "९ हिमाली र भूमिगत गुफा क्षेत्रहरू • $discovered/९ पत्ता लाग्यो"
    }
    fun mapYouAreHere(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "YOU ARE HERE" else "तपाईं यहाँ हुनुहुन्छ"
    fun mapUnexplored(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Unexplored Zone" else "अन्वेषण बाँकी क्षेत्र"

    fun itemDisplayName(type: ItemType, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        type.displayName
    } else when (type) {
        ItemType.FLASHLIGHT -> "अभियान टर्चलाइट"
        ItemType.BATTERY -> "लिथियम ब्याट्री"
        ItemType.FIRST_AID -> "प्राथमिक उपचार किट"
        ItemType.MED_SUPPLIES -> "अभियान मेडिकल किट"
        ItemType.WATER_BOTTLE -> "इलेक्ट्रोलाइट पानी"
        ItemType.RATION_FOOD -> "हिमाली रासन बार"
        ItemType.OXYGEN_CANISTER -> "अक्सिजन बोतल (O₂)"
        ItemType.EMERGENCY_FLARE -> "आकस्मिक सिग्नल फ्लेयर"
        ItemType.MATCHES -> "हावा ननिभ्ने सलाई"
        ItemType.BACKPACK -> "अभियान झोला"
        ItemType.CLIMBING_ROPE -> "पर्वतारोहण डोरी"
        ItemType.BROKEN_RADIO -> "बिग्रिएको रेडियो"
        ItemType.RADIO_COMP_A -> "ट्रान्सिभर कोइल"
        ItemType.RADIO_COMP_B -> "स्याटेलाइट एन्टेना"
        ItemType.RESTORED_RADIO -> "मर्मत गरिएको उद्धार रेडियो"
        ItemType.CAVE_GATE_KEY -> "प्राचीन फलामको साँचो"
        ItemType.GUARDIAN_TABLET -> "प्राचीन रक्षक शिलालेख"
        ItemType.ICE_AXE -> "हिमाली आइस बन्चरो"
        ItemType.BIVOUAC_TENT -> "आकस्मिक हिमआँधी टेन्ट"
        ItemType.WARM_TEA -> "तातो शेर्पा चिया"
        ItemType.EXPEDITION_MAP -> "हिमालय नक्सा"
        ItemType.DISTRACTION_STONE -> "गुफाको ढुङ्गा"
    }

    // --- Dynamic Frost, Ice Cave Journals & Gemini AI Weakness Hints ---
    fun freezingChip(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "FREEZING!" else "अत्यधिक चिसो!"
    fun iceCaveJournalBadge(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "ICE CAVE JOURNAL" else "बरफ गुफा डायरी"
    fun decodeWeaknessBtn(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "DECODE YETI WEAKNESS (GEMINI AI)"
    } else {
        "येतीको कमजोरी पत्ता लगाउनुहोस् (AI)"
    }
    fun decodingWeaknessLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Gemini AI analyzing cave journal for Yeti weaknesses..."
    } else {
        "Gemini AI ले गुफा डायरीबाट येतीको कमजोरी विश्लेषण गर्दैछ..."
    }
    fun weaknessUnlockedHeader(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "YETI WEAKNESS UNLOCKED"
    } else {
        "येतीको कमजोरी पत्ता लाग्यो"
    }
    fun weaknessCountermeasureLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "TACTICAL HINT" else "रणनीतिक उपाय"
    fun weaknessDangerLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "AVOID THIS" else "यस्तो नगर्नुहोस्"
    fun weaknessGearLabel(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "BEST COUNTER GEAR" else "उत्तम उपकरण"
    fun retryDecodeBtn(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "RETRY ANALYSIS" else "पुन: प्रयास"
    fun journalsSectionTitle(found: Int, total: Int, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "ICE CAVE JOURNALS ($found/$total)"
    } else {
        "बरफ गुफा डायरीहरू ($found/$total)"
    }

    // --- Weather Forecast Radar & Whiteout Blizzard Labels ---
    fun weatherPhaseTitle(phase: BlizzardPhase, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        when (phase) {
            BlizzardPhase.CLEAR -> "RIDGE CLEAR"
            BlizzardPhase.APPROACHING -> "BLIZZARD FRONT APPROACHING"
            BlizzardPhase.WARNING -> "WHITEOUT IMMINENT!"
            BlizzardPhase.WHITEOUT -> "HIMALAYAN WHITEOUT ACTIVE"
            BlizzardPhase.SUBSIDING -> "BLIZZARD SUBSIDING"
        }
    } else {
        when (phase) {
            BlizzardPhase.CLEAR -> "मौसम शान्त छ"
            BlizzardPhase.APPROACHING -> "हिमआँधी नजिकिँदैछ"
            BlizzardPhase.WARNING -> "भीषण हिमआँधी आउँदैछ!"
            BlizzardPhase.WHITEOUT -> "ह्वाइटआउट हिमआँधी जारी!"
            BlizzardPhase.SUBSIDING -> "हिमआँधी मत्थर हुँदैछ"
        }
    }

    fun weatherAdvisory(phase: BlizzardPhase, isOutdoor: Boolean, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        when (phase) {
            BlizzardPhase.CLEAR -> "Low drift. Deep footprints remain visible in fresh snow."
            BlizzardPhase.APPROACHING -> "Barometer dropping — push toward cave shelter or campfire."
            BlizzardPhase.WARNING -> if (isOutdoor) "Severe whiteout in seconds! Take cover or light warmth!" else "Whiteout hitting upper ridge — cavern walls shield you."
            BlizzardPhase.WHITEOUT -> if (isOutdoor) "Near-zero visibility! Heavy snow burying tracks & freezing fast." else "Surface whiteout raging above the glacier."
            BlizzardPhase.SUBSIDING -> "Storm front moving east. Visibility recovering."
        }
    } else {
        when (phase) {
            BlizzardPhase.CLEAR -> "हल्का हिमपात। हिउँमा पाइलाका छाप स्पष्ट देखिन्छन्।"
            BlizzardPhase.APPROACHING -> "हावाको चाप घट्दैछ — गुफा वा आगो नजिक जानुहोस्।"
            BlizzardPhase.WARNING -> if (isOutdoor) "केही सेकेन्डमै भीषण हिमआँधी आउँदैछ! छिटो आश्रय लिनुहोस्!" else "माथि डाँडामा आँधी आउँदैछ — गुफाभित्र सुरक्षित छ।"
            BlizzardPhase.WHITEOUT -> if (isOutdoor) "अगाडि देख्न गाह्रो! हिउँले पाइला पुर्दैछ र अत्यधिक चिसो छ।" else "हिमनदीमाथि भीषण हिमआँधी चलिरहेको छ।"
            BlizzardPhase.SUBSIDING -> "आँधी पूर्वतिर सर्दैछ। दृश्यता बिस्तारै खुल्दैछ।"
        }
    }

    fun weatherEtaLabel(phase: BlizzardPhase, etaSec: Int, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        when (phase) {
            BlizzardPhase.WHITEOUT -> "ENDS IN ${etaSec}s"
            BlizzardPhase.SUBSIDING -> "CLEARING ${etaSec}s"
            else -> "WHITEOUT IN ${etaSec}s"
        }
    } else {
        when (phase) {
            BlizzardPhase.WHITEOUT -> "${etaSec} से. बाँकी"
            BlizzardPhase.SUBSIDING -> "${etaSec} से. मा शान्त"
            else -> "${etaSec} से. मा आँधी"
        }
    }

    fun whiteoutChip(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "WHITEOUT!" else "हिमआँधी!"
    fun stormWarnChip(etaSec: Int, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "STORM ${etaSec}s" else "आँधी ${etaSec}से"

    // --- Difficulty Selector, Hazards, Yeti Footprint Tracking, Tent, Tea & Trail Tutorial ---
    fun difficultyDesc(diff: Difficulty, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        when (diff) {
            Difficulty.STORY -> "Forgiving cold, lighter hazards & calmer Yeti stalking"
            Difficulty.NORMAL -> "Authentic Himalayan cold, avalanches & tracking Yeti"
            Difficulty.NIGHTMARE -> "Brutal blizzards, lethal ice & relentless footprint hunter"
        }
    } else {
        when (diff) {
            Difficulty.STORY -> "कम चिसो, सरल खतरा र सामान्य येती"
            Difficulty.NORMAL -> "वास्तविक हिमाली चिसो, हिमपहिरो र पदचाप पछ्याउने येती"
            Difficulty.NIGHTMARE -> "भयानक आँधी, घातक बरफ र अत्यधिक आक्रामक येती"
        }
    }

    fun difficultyHeader(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "EXPEDITION DIFFICULTY" else "कठिनाई स्तर छान्नुहोस्"

    fun avalancheWarnBanner(sec: Int, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "AVALANCHE RUMBLE (${sec}s)! PITCH TENT OR REACH SHELTER!"
    } else {
        "हिमपहिरो आउँदैछ (${sec}से)! टेन्ट गाड्नुहोस् वा आश्रय लिनुहोस्!"
    }

    fun avalancheActiveBanner(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "AVALANCHE STRIKING! BRACE OR SHELTER INSIDE TENT!"
    } else {
        "भीषण हिमपहिरो! छिटो टेन्ट वा गुफामा लुक्नुहोस्!"
    }

    fun thinIceWarnBanner(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "CRACKING THIN ICE! CROUCH TO SPREAD WEIGHT!"
    } else {
        "तालको बरफ चर्किंदैछ! निहुरिएर (Crouch) बिस्तारै हिँड्नुहोस्!"
    }

    fun yetiTrackingChip(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "TRACKING YOU" else "पाइला पछ्याउँदै"
    fun hudTent(pitched: Boolean, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        if (pitched) "PACK" else "TENT"
    } else {
        if (pitched) "समेट्नु" else "टेन्ट"
    }
    fun hudTea(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "TEA" else "चिया"
    fun brewTeaAction(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "BREW SHERPA TEA" else "तातो चिया पकाउनुहोस्"
    fun insideTentChip(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "IN TENT • WARM" else "टेन्टभित्र • न्यानो"
    fun warmTeaChip(sec: Int, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "TEA WARM ${sec}s" else "तातो चिया ${sec}से"

    fun tutorialBadge(step: TrailTutorialStep, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "TRAIL GUIDE ${step.stepIndex}/4"
    } else {
        "यात्रा गाइड ${step.stepIndex}/४"
    }

    fun tutorialTitle(step: TrailTutorialStep, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        when (step) {
            TrailTutorialStep.MOVE_LOOK -> "Walk North Along the Glowing Trail"
            TrailTutorialStep.CAMERA_LIGHT -> "Try 1st / Back / Face View & Light"
            TrailTutorialStep.RADAR_TENT -> "Watch Storm Radar & Pitch Tent"
            TrailTutorialStep.AXE_SHELTER -> "Grab Ice Axe & Reach Cave Shelter"
            TrailTutorialStep.COMPLETED -> "Expedition Ready"
        }
    } else {
        when (step) {
            TrailTutorialStep.MOVE_LOOK -> "चम्किलो बाटो हुँदै अगाडि बढ्नुहोस्"
            TrailTutorialStep.CAMERA_LIGHT -> "क्यामेरा (1st/Back/Face) र लाइट जाँच्नुहोस्"
            TrailTutorialStep.RADAR_TENT -> "आँधी राडार हेर्नुहोस् र टेन्ट गाड्नुहोस्"
            TrailTutorialStep.AXE_SHELTER -> "आइस बन्चरो लिनुहोस् र गुफामा पुग्नुहोस्"
            TrailTutorialStep.COMPLETED -> "अभियान तयार छ"
        }
    }

    fun tutorialHint(step: TrailTutorialStep, lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        when (step) {
            TrailTutorialStep.MOVE_LOOK -> "Drag the left joystick forward & swipe right side to look around."
            TrailTutorialStep.CAMERA_LIGHT -> "Tap the camera pill at top-right or toggle your Torch on the bottom belt."
            TrailTutorialStep.RADAR_TENT -> "Tap the Radar icon for blizzard ETA, or tap Tent to shelter from storms & avalanches."
            TrailTutorialStep.AXE_SHELTER -> "Collect the Ice Axe ahead to climb ice walls & parry Yetis, then enter the cave!"
            TrailTutorialStep.COMPLETED -> ""
        }
    } else {
        when (step) {
            TrailTutorialStep.MOVE_LOOK -> "बायाँ जोइस्टिक अगाडि तान्नुहोस् र दायाँ स्वाइप गरी वरिपरि हेर्नुहोस्।"
            TrailTutorialStep.CAMERA_LIGHT -> "माथिको क्यामेरा बटन वा तल बेल्टको टर्चलाइट थिच्नुहोस्।"
            TrailTutorialStep.RADAR_TENT -> "हिमआँधी हेर्न राडार थिच्नुहोस्, वा आँधी र हिमपहिरोबाट बच्न टेन्ट गाड्नुहोस्।"
            TrailTutorialStep.AXE_SHELTER -> "अगाडि आइस बन्चरो उठाउनुहोस् र आँधी अघि नै गुफाभित्र पस्नुहोस्!"
            TrailTutorialStep.COMPLETED -> ""
        }
    }

    fun tutorialSkip(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) "Skip" else "छोड्नुहोस्"
}


