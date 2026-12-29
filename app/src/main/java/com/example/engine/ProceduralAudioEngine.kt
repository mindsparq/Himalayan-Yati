package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class FootstepTerrain {
    DEEP_SNOW,
    CRACKING_ICE,
    CAVERN_STONE
}

data class AudioParams(
    val active: Boolean = false,
    val isMenuMusic: Boolean = false,
    val isOutdoor: Boolean = true,
    val masterVolume: Float = 0.85f,
    val musicVolume: Float = 0.75f,
    val sfxVolume: Float = 0.90f,
    val fearLevel: Float = 0f, // 0..100
    val yetiDistance: Float = 999f,
    val yetiPan: Float = 0f, // -1 (left) .. +1 (right)
    val isChasing: Boolean = false,
    val isNearFire: Boolean = false,
    val caveReverbMix: Float = 0f, // 0 (outdoors) .. 0.90 (vaulted dark cavern)
    val caveChamberScale: Float = 0.5f, // 0 (narrow ice tunnel) .. 1 (vast dark mountain cavern)
    val ambientColdNorm: Float = 0.55f, // 0 (mild) .. 1 (sub-zero blizzard crunch crispness)
    val hypothermiaLevel: Float = 0f, // 0 (warm) .. 1 (critical freezing)
    val playerSpeedRatio: Float = 0f, // 0 (idle) .. 1.4 (sprint)
    val whiteoutIntensity: Float = 0f // 0 (calm) .. 1 (howling Himalayan whiteout)
)

class ProceduralAudioEngine {

    private val paramsRef = AtomicReference(AudioParams())
    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null

    // One-shot trigger envelopes (thread-safe volatile triggers)
    @Volatile private var roarEnv = 0f
    @Volatile private var growlEnv = 0f
    @Volatile private var yetiStepEnv = 0f

    // Dual-voice alternating footstep state so consecutive steps overlap naturally without tail cutoff
    @Volatile private var stepVoiceToggle = 0
    @Volatile private var step0Env = 0f
    @Volatile private var step0Age = 0f
    @Volatile private var step0Terrain = FootstepTerrain.DEEP_SNOW
    @Volatile private var step0Intensity = 0.85f
    @Volatile private var step0Speed = 0.85f
    @Volatile private var step0FootSign = -1f
    @Volatile private var step0PitchJitter = 1.0f

    @Volatile private var step1Env = 0f
    @Volatile private var step1Age = 0f
    @Volatile private var step1Terrain = FootstepTerrain.DEEP_SNOW
    @Volatile private var step1Intensity = 0.85f
    @Volatile private var step1Speed = 0.85f
    @Volatile private var step1FootSign = 1f
    @Volatile private var step1PitchJitter = 1.0f

    @Volatile private var clickEnv = 0f
    @Volatile private var pickupEnv = 0f
    @Volatile private var impactEnv = 0f
    @Volatile private var rockThrowEnv = 0f
    @Volatile private var flareEnv = 0f
    @Volatile private var iceAxeEnv = 0f
    @Volatile private var iceAxeSolidHit = false
    @Volatile private var avalancheEnv = 0f
    @Volatile private var iceCrackEnv = 0f
    @Volatile private var teaEnv = 0f

    fun updateParams(params: AudioParams) {
        paramsRef.set(params)
    }

    fun triggerRoar() { roarEnv = 1.0f }
    fun triggerGrowl() { growlEnv = 1.0f }
    fun triggerYetiStep() { yetiStepEnv = 1.0f }

    fun triggerPlayerStep(
        terrain: FootstepTerrain,
        intensity: Float = 0.85f,
        speedRatio: Float = 0.85f
    ) {
        val clampedInt = intensity.coerceIn(0.30f, 1.48f)
        val clampedSpd = speedRatio.coerceIn(0.35f, 1.48f)
        val jitter = 0.90f + Random.nextFloat() * 0.20f
        if (stepVoiceToggle == 0) {
            stepVoiceToggle = 1
            step0Terrain = terrain
            step0Intensity = clampedInt
            step0Speed = clampedSpd
            step0FootSign = -1f
            step0PitchJitter = jitter
            step0Age = 0f
            step0Env = 1.0f
        } else {
            stepVoiceToggle = 0
            step1Terrain = terrain
            step1Intensity = clampedInt
            step1Speed = clampedSpd
            step1FootSign = 1f
            step1PitchJitter = jitter
            step1Age = 0f
            step1Env = 1.0f
        }
    }

    fun triggerPlayerStep(onSnow: Boolean) {
        triggerPlayerStep(
            terrain = if (onSnow) FootstepTerrain.DEEP_SNOW else FootstepTerrain.CAVERN_STONE,
            intensity = 0.85f,
            speedRatio = 0.85f
        )
    }

    fun triggerClick() { clickEnv = 1.0f }
    fun triggerPickup() { pickupEnv = 1.0f }
    fun triggerImpact() { impactEnv = 1.0f }
    fun triggerRockHit() { rockThrowEnv = 1.0f }
    fun triggerFlare() { flareEnv = 1.0f }
    fun triggerIceAxeStrike(hitSolid: Boolean) {
        iceAxeSolidHit = hitSolid
        iceAxeEnv = 1.0f
    }
    fun triggerAvalancheRumble() { avalancheEnv = 1.0f }
    fun triggerIceCrack() { iceCrackEnv = 1.0f }
    fun triggerTeaBrewOrSip() { teaEnv = 1.0f }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        audioThread = Thread(::audioLoop, "YetiAudioSynth").apply {
            priority = Thread.MAX_PRIORITY - 1
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        audioThread?.interrupt()
        audioThread = null
    }

    private fun audioLoop() {
        val sampleRate = 22050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            Log.w("ProceduralAudio", "AudioTrack unavailable: ${e.message}")
            running.set(false)
            return
        }

        val frameCount = 512
        val pcm = ShortArray(frameCount * 2)
        val rng = Random(1337)
        val twoPi = (2.0 * PI).toFloat()
        val dt = 1f / sampleRate

        // Dedicated Stereo Mountain Cave Slapback Echo Ring Buffer (~743 ms @ 22050 Hz)
        val echoBufLen = 16384
        val echoBufMask = echoBufLen - 1
        val echoBuf = FloatArray(echoBufLen)
        var echoWriteIdx = 0
        var echoDarkLp1 = 0f
        var echoDarkLp2 = 0f
        var echoDarkLp3 = 0f

        // Pre-allocated stereo multi-tap Cave Reverberation comb lines (prime sample lengths @ 22050 Hz)
        val revBuf1 = FloatArray(1279) // ~58 ms early cavern bounce (L)
        val revBuf2 = FloatArray(2477) // ~112 ms rock wall reflection (R)
        val revBuf3 = FloatArray(3989) // ~181 ms deep ice corridor reflection (L)
        val revBuf4 = FloatArray(5923) // ~269 ms vaulted cavern tail (R)
        var revIdx1 = 0
        var revIdx2 = 0
        var revIdx3 = 0
        var revIdx4 = 0
        var revLp1 = 0f
        var revLp2 = 0f
        var revLp3 = 0f
        var revLp4 = 0f

        var t = 0f
        var windLp = 0f
        var stepLpFast = 0f
        var stepLpMid = 0f
        var stepLpSlow = 0f
        var breathLpFast = 0f
        var breathLpSlow = 0f
        var coldBreathPhase = 0f
        var caveDripTimer = 2.8f
        var dripEnv = 0f
        var dripPan = 0.3f
        var heartbeatPhase = 0f

        try {
            track.play()
            while (running.get()) {
                val p = paramsRef.get()
                if (!p.active || p.masterVolume <= 0.005f) {
                    pcm.fill(0)
                    track.write(pcm, 0, pcm.size)
                    Thread.sleep(24)
                    continue
                }

                val master = p.masterVolume
                val ambVol = p.musicVolume * master
                val sfxVol = p.sfxVolume * master
                val fearNorm = (p.fearLevel / 100f).coerceIn(0f, 1f)
                val yetiProx = (1f - (p.yetiDistance / 36f)).coerceIn(0f, 1f)
                val panL = ((1f - p.yetiPan) * 0.5f).coerceIn(0.15f, 0.85f)
                val panR = ((1f + p.yetiPan) * 0.5f).coerceIn(0.15f, 0.85f)
                val reverbMix = if (p.isMenuMusic) 0f else p.caveReverbMix.coerceIn(0f, 0.92f)
                val chamberScale = p.caveChamberScale.coerceIn(0f, 1f)
                val coldCrispness = p.ambientColdNorm.coerceIn(0f, 1f)
                val revFeedback = if (reverbMix > 0.01f) (0.36f + 0.34f * reverbMix) else 0f
                val hypo = if (p.isMenuMusic || p.isNearFire) 0f else p.hypothermiaLevel.coerceIn(0f, 1f)

                // Dynamic stereo cave slapback tap offsets (tight in ice tunnel, expansive in dark vaulted caverns)
                val tapDelay1 = (1480 + (chamberScale * 980f)).toInt()   // 67–112 ms (L wall)
                val tapDelay2 = (2840 + (chamberScale * 1960f)).toInt()  // 129–218 ms (R wall)
                val tapDelay3 = (4520 + (chamberScale * 3160f)).toInt()  // 205–348 ms (L deep gallery)
                val tapDelay4 = (6540 + (chamberScale * 4420f)).toInt()  // 297–497 ms (R vaulted tail)

                for (i in 0 until frameCount) {
                    t += dt
                    val noise = rng.nextFloat() * 2f - 1f
                    // Filtered wind noise
                    val windCut = if (p.isOutdoor) 0.06f else 0.018f
                    windLp += (noise - windLp) * windCut
                    val windGust = 0.65f + 0.35f * sin(t * 0.42f)

                    // Multi-band noise filters for granular snow crunch, powder brush & freezing breath (zero allocations)
                    stepLpFast += (noise - stepLpFast) * 0.56f
                    stepLpMid += (noise - stepLpMid) * 0.24f
                    stepLpSlow += (noise - stepLpSlow) * 0.075f
                    val stepHighNoise = noise - stepLpFast          // crisp snow crust crystals / ice bite
                    val stepBandNoise = stepLpFast - stepLpSlow     // rich granular snow crunch body
                    val stepMidNoise = stepLpMid - stepLpSlow       // soft deep-powder compression & toe-off brush

                    breathLpFast += (noise - breathLpFast) * 0.24f
                    breathLpSlow += (noise - breathLpSlow) * 0.045f
                    val breathBandNoise = breathLpFast - breathLpSlow

                    // 1. Environment Ambience (Himalayan Menu Music vs Blizzard vs Cave)
                    var left = 0f
                    var right = 0f
                    var caveRevSend = 0f
                    var caveEchoSend = 0f

                    if (p.isMenuMusic) {
                        // Atmospheric Himalayan Singing Bowl + Pentatonic Flute + High-Altitude Wind
                        val bowl = (sin(twoPi * 110f * t) * 0.42f +
                            sin(twoPi * 165f * t) * 0.20f +
                            sin(twoPi * 220.4f * t) * 0.14f) * (0.65f + 0.35f * sin(t * 0.45f))
                        val noteStep = ((t / 3.2f).toInt()) % 8
                        val noteFreq = when (noteStep) {
                            0 -> 220.0f
                            1 -> 261.63f
                            2 -> 293.66f
                            3 -> 329.63f
                            4 -> 392.00f
                            5 -> 329.63f
                            6 -> 293.66f
                            else -> 261.63f
                        }
                        val noteFrac = (t % 3.2f) / 3.2f
                        val noteEnv = sin(PI.toFloat() * noteFrac).coerceIn(0f, 1f)
                        val vib = 1f + 0.006f * sin(twoPi * 5.2f * t)
                        val flute = (sin(twoPi * noteFreq * vib * t) * 0.72f +
                            sin(twoPi * noteFreq * 2f * vib * t) * 0.10f) * noteEnv * 0.16f
                        val ridgeWind = windLp * 0.24f * windGust
                        left += (bowl * 0.20f + flute * 0.85f + ridgeWind) * ambVol
                        right += (bowl * 0.20f + flute * 1.15f + ridgeWind) * ambVol
                    } else if (p.isOutdoor) {
                        val wBoost = p.whiteoutIntensity.coerceIn(0f, 1f)
                        val howlFreq = 145f + 35f * sin(t * 0.55f) + wBoost * (85f + 45f * sin(t * 1.15f))
                        val howl = sin(twoPi * howlFreq * t) * (0.05f + wBoost * 0.13f) * windGust
                        val galeRoar = windLp * (0.42f + wBoost * 0.54f) * windGust
                        val blizzard = (galeRoar + howl) * ambVol
                        left += blizzard * (1f + wBoost * 0.10f * sin(t * 1.7f))
                        right += blizzard * (1f - wBoost * 0.10f * sin(t * 1.7f))
                    } else {
                        val caveRumble = (windLp * 0.20f + sin(twoPi * 52f * t) * 0.04f) * ambVol
                        caveDripTimer -= dt
                        if (caveDripTimer <= 0f) {
                            caveDripTimer = 2.1f + rng.nextFloat() * 4.2f
                            dripEnv = 1.0f
                            dripPan = 0.2f + rng.nextFloat() * 0.6f
                        }
                        var drip = 0f
                        if (dripEnv > 0.001f) {
                            drip = sin(twoPi * (1260f + 460f * (1f - dripEnv)) * t) * dripEnv * 0.14f * ambVol
                            dripEnv *= 0.9955f
                            caveRevSend += drip * 1.40f
                            caveEchoSend += drip * 0.90f
                        }
                        left += caveRumble + drip * (1f - dripPan)
                        right += caveRumble + drip * dripPan
                    }

                    // Campfire crackle when warm
                    if (p.isNearFire && rng.nextFloat() < 0.015f) {
                        val crackle = noise * 0.22f * sfxVol
                        left += crackle
                        right += crackle
                        caveRevSend += crackle * 0.35f
                    }

                    // 2. Silence-first horror tension drone (only swells with Yeti proximity or chase)
                    val tension = if (p.isChasing) 0.30f else (yetiProx * yetiProx * 0.18f)
                    if (tension > 0.005f) {
                        val drone = (sin(twoPi * 61.7f * t) + 0.5f * sin(twoPi * 65.4f * t)) * tension * ambVol
                        left += drone
                        right += drone
                    }

                    // 3. Dynamic Heartbeat tied directly to Fear Level
                    if (fearNorm > 0.22f) {
                        val bpm = 64f + fearNorm * 78f
                        heartbeatPhase += (bpm / 60f) * dt
                        if (heartbeatPhase >= 1f) heartbeatPhase -= 1f
                        val lub = exp(-((heartbeatPhase - 0.12f) * 34f).let { it * it })
                        val dub = exp(-((heartbeatPhase - 0.28f) * 42f).let { it * it }) * 0.72f
                        val beat = sin(twoPi * 58f * t) * (lub + dub) * fearNorm * 0.42f * sfxVol
                        left += beat
                        right += beat
                    }

                    // 3b. Freezing Heavy Breathing & Subtle Cold Shiver Tremor
                    if (hypo > 0.22f) {
                        val cycleHz = 0.34f + hypo * 0.17f
                        coldBreathPhase += cycleHz * dt
                        if (coldBreathPhase >= 1f) coldBreathPhase -= 1f
                        val breathAmp = when {
                            coldBreathPhase < 0.34f -> {
                                val u = coldBreathPhase / 0.34f
                                sin(PI.toFloat() * u) * 0.42f
                            }
                            coldBreathPhase < 0.86f -> {
                                val u = (coldBreathPhase - 0.34f) / 0.52f
                                sin(PI.toFloat() * u) * 1.0f
                            }
                            else -> 0f
                        }
                        val shiverTremolo = 1f + hypo * 0.26f * sin(twoPi * 11.2f * t)
                        val breathSig = breathBandNoise * breathAmp * shiverTremolo * ((hypo - 0.20f) / 0.80f) * 0.22f * sfxVol
                        left += breathSig * 0.96f
                        right += breathSig * 1.04f
                        if (reverbMix > 0.15f) {
                            caveRevSend += breathSig * 0.30f
                        }
                    }

                    // 4. Directional Spatial Yeti Audio (Roar, Growl, Heavy Footsteps)
                    if (roarEnv > 0.002f) {
                        val roarFreq = 78f + 54f * roarEnv + 16f * sin(twoPi * 24f * t)
                        val roarSig = (sin(twoPi * roarFreq * t) * 0.55f + noise * 0.45f) * roarEnv * (0.45f + 0.55f * yetiProx) * sfxVol
                        left += roarSig * panL * 1.4f
                        right += roarSig * panR * 1.4f
                        caveRevSend += roarSig * 0.90f
                        caveEchoSend += roarSig * 0.65f
                        roarEnv *= 0.99985f
                    }
                    if (growlEnv > 0.002f) {
                        val growlSig = (sin(twoPi * 56f * t) * 0.6f + windLp * 0.8f) * growlEnv * (0.35f + 0.65f * yetiProx) * sfxVol
                        left += growlSig * panL * 1.1f
                        right += growlSig * panR * 1.1f
                        caveRevSend += growlSig * 0.72f
                        caveEchoSend += growlSig * 0.45f
                        growlEnv *= 0.9996f
                    }
                    if (yetiStepEnv > 0.002f) {
                        val thud = sin(twoPi * (48f + 30f * yetiStepEnv) * t) * yetiStepEnv * (0.25f + 0.75f * yetiProx) * sfxVol
                        left += thud * panL
                        right += thud * panR
                        caveRevSend += thud * 0.82f
                        caveEchoSend += thud * 0.78f
                        yetiStepEnv *= 0.9975f
                    }

                    // 5. Dual-Voice Dynamic Terrain Footstep Synthesizer (Deep Snow Crunch & Dark Mountain Cave Echoes)
                    for (voiceIdx in 0..1) {
                        val env = if (voiceIdx == 0) step0Env else step1Env
                        if (env <= 0.0018f) continue

                        val age = if (voiceIdx == 0) {
                            step0Age += dt; step0Age
                        } else {
                            step1Age += dt; step1Age
                        }
                        val terrain = if (voiceIdx == 0) step0Terrain else step1Terrain
                        val intensity = if (voiceIdx == 0) step0Intensity else step1Intensity
                        val spd = if (voiceIdx == 0) step0Speed else step1Speed
                        val jitter = if (voiceIdx == 0) step0PitchJitter else step1PitchJitter
                        val footSign = if (voiceIdx == 0) step0FootSign else step1FootSign

                        val stepSig = when (terrain) {
                            FootstepTerrain.DEEP_SNOW -> {
                                // Stage 1 (0–28ms): Frozen crust break-in + muffled deep boot sink thud
                                val crustBreak = stepHighNoise * exp(-(age * 88f)) * (0.48f + coldCrispness * 0.34f)
                                val sinkThud = sin(twoPi * (74f * jitter) * t) * exp(-(age * 38f)) * 0.34f
                                // Stage 2 (20–160ms): Layered granular powder compression crunch + sub-zero snow squeak
                                val compEnv = exp(-((age - 0.056f) * 24f).let { it * it })
                                val grainRate = 34f + spd * 26f
                                val crunchWave = 0.52f + 0.48f * sin(twoPi * grainRate * age + jitter * 4f)
                                val microFracture = if (rng.nextFloat() < (0.20f + 0.16f * intensity)) 1.85f else 0.68f
                                val granularCrunch = (stepBandNoise * 0.95f + stepHighNoise * 0.42f * spd) *
                                    crunchWave * microFracture * (compEnv * 0.85f + exp(-(age * 16f)) * 0.38f)
                                // Authentic sub-zero cold snow crystal squeak harmonic (brighter in blizzards)
                                val squeakFreq = (1820f + 560f * coldCrispness) * jitter
                                val snowSqueak = sin(twoPi * squeakFreq * t) * compEnv *
                                    (0.06f + coldCrispness * 0.11f) * (0.7f + 0.3f * sin(twoPi * 44f * age))
                                // Stage 3 (110–235ms): Soft toe-off powder swish/drag as boot lifts from deep drift
                                val liftEnv = exp(-((age - 0.158f) * 26f).let { it * it })
                                val powderSwish = stepMidNoise * liftEnv * (0.30f + spd * 0.18f)
                                (crustBreak + sinkThud + granularCrunch * 0.72f + snowSqueak + powderSwish) *
                                    intensity * 0.48f * sfxVol
                            }
                            FootstepTerrain.CRACKING_ICE -> {
                                // Crampon boot bite on glacial cave ice + glassy harmonics + brittle fracture snaps
                                val heelImpact = sin(twoPi * (174f * jitter) * t) * exp(-(age * 64f)) * 0.38f
                                val icePing = (sin(twoPi * (1140f * jitter) * t) * 0.62f +
                                    sin(twoPi * (1760f * jitter) * t) * 0.36f) * exp(-(age * 32f)) * 0.28f
                                val crack1 = exp(-((age - 0.016f) * 250f).let { it * it }) * stepHighNoise * 0.95f
                                val crack2 = if (intensity > 0.70f) {
                                    exp(-((age - 0.048f) * 210f).let { it * it }) * stepHighNoise * 0.68f
                                } else 0f
                                val scrape = stepBandNoise * exp(-(age * 24f)) * 0.36f
                                (heelImpact + icePing + crack1 + crack2 + scrape) * intensity * 0.44f * sfxVol
                            }
                            FootstepTerrain.CAVERN_STONE -> {
                                // Crisp dark mountain cave boot heel strike + hollow subterranean stone resonance + loose gravel
                                val heelClick = (sin(twoPi * (146f * jitter) * t) * 0.55f +
                                    sin(twoPi * (310f * jitter) * t) * 0.32f +
                                    sin(twoPi * (680f * jitter) * t) * 0.18f) * exp(-(age * 62f)) * 0.52f
                                val hollowCavernThud = sin(twoPi * (88f * jitter) * t) * exp(-(age * 28f)) * 0.36f
                                val gravelScuff = (stepBandNoise * 0.65f + stepHighNoise * 0.40f) * exp(-(age * 30f)) * 0.46f
                                val pebbleClick = if (spd > 0.85f) {
                                    sin(twoPi * (2240f * jitter) * t) *
                                        exp(-((age - 0.038f) * 185f).let { it * it }) * 0.26f
                                } else 0f
                                (heelClick + hollowCavernThud + gravelScuff + pebbleClick) * intensity * 0.46f * sfxVol
                            }
                        }

                        val stepPanL = 0.5f - footSign * 0.10f
                        val stepPanR = 0.5f + footSign * 0.10f
                        left += stepSig * (stepPanL * 2f)
                        right += stepSig * (stepPanR * 2f)

                        if (reverbMix > 0.04f) {
                            val echoWeight = when (terrain) {
                                FootstepTerrain.DEEP_SNOW -> 0.22f
                                FootstepTerrain.CRACKING_ICE -> 1.32f
                                FootstepTerrain.CAVERN_STONE -> 1.42f
                            }
                            caveEchoSend += stepSig * echoWeight
                            caveRevSend += stepSig * (echoWeight * 0.92f)
                        }

                        val stepDecay = when (terrain) {
                            FootstepTerrain.DEEP_SNOW -> if (spd > 1.05f) 0.9964f else 0.9972f
                            FootstepTerrain.CRACKING_ICE -> 0.9954f
                            FootstepTerrain.CAVERN_STONE -> 0.9952f
                        }
                        if (voiceIdx == 0) {
                            step0Env *= stepDecay
                        } else {
                            step1Env *= stepDecay
                        }
                    }

                    if (clickEnv > 0.002f) {
                        val c = sin(twoPi * 720f * t) * clickEnv * 0.16f * sfxVol
                        left += c; right += c
                        caveRevSend += c * 0.45f
                        clickEnv *= 0.985f
                    }
                    if (pickupEnv > 0.002f) {
                        val chime = (sin(twoPi * 660f * t) + 0.5f * sin(twoPi * 990f * t)) * pickupEnv * 0.20f * sfxVol
                        left += chime; right += chime
                        caveRevSend += chime * 0.40f
                        pickupEnv *= 0.9985f
                    }
                    if (impactEnv > 0.002f) {
                        val boom = (sin(twoPi * 44f * t) + noise * 0.7f) * impactEnv * 0.55f * sfxVol
                        left += boom; right += boom
                        caveRevSend += boom * 0.85f
                        caveEchoSend += boom * 0.75f
                        impactEnv *= 0.9994f
                    }
                    if (rockThrowEnv > 0.002f) {
                        val clack = (sin(twoPi * 480f * t) * 0.5f + noise * 0.6f) * rockThrowEnv * 0.36f * sfxVol
                        left += clack; right += clack
                        caveRevSend += clack * 1.15f
                        caveEchoSend += clack * 1.25f
                        rockThrowEnv *= 0.994f
                    }
                    if (flareEnv > 0.002f) {
                        val strikePop = if (flareEnv > 0.92f) sin(twoPi * 320f * t) * 0.55f else 0f
                        val magHiss = (noise * 0.72f + sin(twoPi * (1650f + 420f * sin(t * 28f)) * t) * 0.14f) * flareEnv
                        val flareSig = (strikePop + magHiss) * 0.44f * sfxVol
                        left += flareSig; right += flareSig
                        caveRevSend += flareSig * 0.45f
                        flareEnv *= 0.99972f
                    }
                    if (iceAxeEnv > 0.002f) {
                        val axeSig = if (iceAxeSolidHit) {
                            val steelRing = (sin(twoPi * 1380f * t) * 0.45f + sin(twoPi * 2140f * t) * 0.30f) * iceAxeEnv
                            val iceCrack = (stepBandNoise * 0.75f + sin(twoPi * 195f * t) * 0.45f) * iceAxeEnv * iceAxeEnv
                            (steelRing + iceCrack) * 0.48f * sfxVol
                        } else {
                            val whoosh = (stepBandNoise * 0.65f + sin(twoPi * (420f + 380f * iceAxeEnv) * t) * 0.22f) * iceAxeEnv
                            whoosh * 0.32f * sfxVol
                        }
                        left += axeSig; right += axeSig
                        caveRevSend += axeSig * 0.95f
                        caveEchoSend += axeSig * 1.05f
                        iceAxeEnv *= if (iceAxeSolidHit) 0.9965f else 0.9940f
                    }
                    if (avalancheEnv > 0.002f) {
                        val subRumble = sin(twoPi * (36f + 16f * sin(t * 2.1f)) * t) * 0.55f
                        val snowRoar = (windLp * 1.15f + stepBandNoise * 0.55f) * (0.75f + 0.25f * sin(t * 7.5f))
                        val avSig = (subRumble + snowRoar) * avalancheEnv * 0.62f * sfxVol
                        left += avSig * (0.85f + 0.15f * sin(t * 3.4f))
                        right += avSig * (0.85f - 0.15f * sin(t * 3.4f))
                        avalancheEnv *= 0.99990f
                    }
                    if (iceCrackEnv > 0.002f) {
                        // Sharp high-tension glacial glass fracture snap echoing across the underground lake
                        val fractureFreq = 980f + 1480f * iceCrackEnv * iceCrackEnv
                        val iceSnap = (sin(twoPi * fractureFreq * t) * 0.45f + stepHighNoise * 0.85f) * iceCrackEnv
                        val lakeBoom = sin(twoPi * 64f * t) * iceCrackEnv * iceCrackEnv * 0.45f
                        val crackSig = (iceSnap + lakeBoom) * 0.54f * sfxVol
                        left += crackSig; right += crackSig
                        caveRevSend += crackSig * 1.30f
                        caveEchoSend += crackSig * 1.45f
                        iceCrackEnv *= 0.9968f
                    }
                    if (teaEnv > 0.002f) {
                        val steam = breathBandNoise * teaEnv * 0.22f * sfxVol
                        val warmth = sin(twoPi * 528f * t) * teaEnv * teaEnv * 0.14f * sfxVol
                        left += steam + warmth; right += steam + warmth
                        teaEnv *= 0.9988f
                    }

                    // 6. Stereo Discrete Mountain Cave Slapback Echoes + Vaulted Cavern Reverberation Bus
                    if (reverbMix > 0.01f) {
                        val tap1 = echoBuf[(echoWriteIdx - tapDelay1) and echoBufMask]
                        val tap2 = echoBuf[(echoWriteIdx - tapDelay2) and echoBufMask]
                        val tap3 = echoBuf[(echoWriteIdx - tapDelay3) and echoBufMask]
                        val tap4 = echoBuf[(echoWriteIdx - tapDelay4) and echoBufMask]

                        // Progressive stone-wall high-frequency damping across successive bounces
                        echoDarkLp1 += (tap2 - echoDarkLp1) * 0.56f
                        echoDarkLp2 += (tap3 - echoDarkLp2) * 0.38f
                        echoDarkLp3 += (tap4 - echoDarkLp3) * 0.24f

                        val echoFeedback = (0.20f + chamberScale * 0.22f) * reverbMix
                        echoBuf[echoWriteIdx] = (caveEchoSend + echoDarkLp2 * echoFeedback).coerceIn(-1.2f, 1.2f)
                        echoWriteIdx = (echoWriteIdx + 1) and echoBufMask

                        val echoGain = reverbMix * (0.58f + chamberScale * 0.26f)
                        val echoL = (tap1 * 0.54f + echoDarkLp2 * 0.38f + echoDarkLp1 * 0.14f + echoDarkLp3 * 0.12f) * echoGain
                        val echoR = (echoDarkLp1 * 0.50f + echoDarkLp3 * 0.34f + tap1 * 0.16f + echoDarkLp2 * 0.14f) * echoGain
                        left += echoL
                        right += echoR

                        // Feed discrete bounces subtly into the late diffuse cavern tail
                        val diffuseSend = caveRevSend + (tap1 * 0.28f + echoDarkLp1 * 0.22f)

                        val d1 = revBuf1[revIdx1]
                        val d2 = revBuf2[revIdx2]
                        val d3 = revBuf3[revIdx3]
                        val d4 = revBuf4[revIdx4]

                        // 1-pole low-pass damping simulates cold rock/ice high-frequency absorption
                        revLp1 += (d1 - revLp1) * 0.46f
                        revLp2 += (d2 - revLp2) * 0.42f
                        revLp3 += (d3 - revLp3) * 0.36f
                        revLp4 += (d4 - revLp4) * 0.30f

                        revBuf1[revIdx1] = (diffuseSend + revLp1 * revFeedback).coerceIn(-1.2f, 1.2f)
                        revBuf2[revIdx2] = (diffuseSend + revLp2 * revFeedback).coerceIn(-1.2f, 1.2f)
                        revBuf3[revIdx3] = (diffuseSend * 0.85f + revLp3 * (revFeedback * 0.96f)).coerceIn(-1.2f, 1.2f)
                        revBuf4[revIdx4] = (diffuseSend * 0.80f + revLp4 * (revFeedback * 0.92f)).coerceIn(-1.2f, 1.2f)

                        if (++revIdx1 >= revBuf1.size) revIdx1 = 0
                        if (++revIdx2 >= revBuf2.size) revIdx2 = 0
                        if (++revIdx3 >= revBuf3.size) revIdx3 = 0
                        if (++revIdx4 >= revBuf4.size) revIdx4 = 0

                        val wetL = (revLp1 * 0.40f + revLp3 * 0.34f + revLp2 * 0.16f + revLp4 * 0.14f) * reverbMix * 0.66f
                        val wetR = (revLp2 * 0.40f + revLp4 * 0.34f + revLp1 * 0.16f + revLp3 * 0.14f) * reverbMix * 0.66f
                        left += wetL
                        right += wetR
                    } else if (revLp1 != 0f || revLp2 != 0f || revLp3 != 0f || revLp4 != 0f || echoDarkLp1 != 0f) {
                        // Gentle flush when moving back outdoors so caves never leave residual tail
                        echoBuf[echoWriteIdx] = 0f
                        echoWriteIdx = (echoWriteIdx + 1) and echoBufMask
                        echoDarkLp1 *= 0.90f; echoDarkLp2 *= 0.90f; echoDarkLp3 *= 0.90f
                        revBuf1[revIdx1] = 0f
                        revBuf2[revIdx2] = 0f
                        revBuf3[revIdx3] = 0f
                        revBuf4[revIdx4] = 0f
                        revLp1 *= 0.92f; revLp2 *= 0.92f; revLp3 *= 0.92f; revLp4 *= 0.92f
                        if (++revIdx1 >= revBuf1.size) revIdx1 = 0
                        if (++revIdx2 >= revBuf2.size) revIdx2 = 0
                        if (++revIdx3 >= revBuf3.size) revIdx3 = 0
                        if (++revIdx4 >= revBuf4.size) revIdx4 = 0
                    }

                    val lOut = (left.coerceIn(-0.98f, 0.98f) * 32767f).toInt().toShort()
                    val rOut = (right.coerceIn(-0.98f, 0.98f) * 32767f).toInt().toShort()
                    pcm[i * 2] = lOut
                    pcm[i * 2 + 1] = rOut
                }
                track.write(pcm, 0, pcm.size)
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } catch (e: Exception) {
            Log.e("ProceduralAudio", "Audio synth stopped: ${e.message}")
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {}
        }
    }
}

