package com.example.game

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

    fun introSpeech(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Welcome to the Forbidden Himalayas. Follow the glowing trail straight ahead toward the cave shelter. Watch your oxygen and body temperature, and stay alert—something huge is moving on the ridge."
    } else {
        "हिमालयको निषेधित क्षेत्रमा स्वागत छ। जमिनको चम्किलो बाटो पछ्याउँदै सिधा अगाडि गुफातिर जानुहोस्। आफ्नो अक्सिजन र शरीरको तापक्रममा ध्यान दिनुहोस्। सावधान रहनुहोस्, अगाडि हिउँको डाँडामा केही विशाल जीव घुमिरहेको छ।"
    }

    fun earlyTrailScareSpeech(lang: AppLanguage): String = if (lang == AppLanguage.ENGLISH) {
        "Look ahead on the snow ridge! A giant Yeti just crossed the trail! Keep following the glowing lanterns straight ahead to reach the cave shelter!"
    } else {
        "अगाडि हिउँको डाँडामा हेर्नुहोस्! एउटा विशाल येती बाटो काटेर गयो! नडराउनुहोस्, चम्किलो बाटो पछ्याउँदै छिटो गुफाको आश्रयतिर अगाडि बढ्नुहोस्!"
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
}
