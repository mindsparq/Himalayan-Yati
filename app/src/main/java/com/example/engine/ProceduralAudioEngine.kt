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
    val isNearFire: Boolean = false
)

class ProceduralAudioEngine {

    private val paramsRef = AtomicReference(AudioParams())
    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null

    // One-shot trigger envelopes (thread-safe volatile triggers)
    @Volatile private var roarEnv = 0f
    @Volatile private var growlEnv = 0f
    @Volatile private var yetiStepEnv = 0f
    @Volatile private var playerStepEnv = 0f
    @Volatile private var playerStepSnow = true
    @Volatile private var clickEnv = 0f
    @Volatile private var pickupEnv = 0f
    @Volatile private var impactEnv = 0f
    @Volatile private var rockThrowEnv = 0f

    fun updateParams(params: AudioParams) {
        paramsRef.set(params)
    }

    fun triggerRoar() { roarEnv = 1.0f }
    fun triggerGrowl() { growlEnv = 1.0f }
    fun triggerYetiStep() { yetiStepEnv = 1.0f }
    fun triggerPlayerStep(onSnow: Boolean) {
        playerStepSnow = onSnow
        playerStepEnv = 1.0f
    }
    fun triggerClick() { clickEnv = 1.0f }
    fun triggerPickup() { pickupEnv = 1.0f }
    fun triggerImpact() { impactEnv = 1.0f }
    fun triggerRockHit() { rockThrowEnv = 1.0f }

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

        var t = 0f
        var windLp = 0f
        var caveDripTimer = 2.8f
        var dripEnv = 0f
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

                for (i in 0 until frameCount) {
                    t += dt
                    val noise = rng.nextFloat() * 2f - 1f
                    // Filtered wind noise
                    val windCut = if (p.isOutdoor) 0.06f else 0.018f
                    windLp += (noise - windLp) * windCut
                    val windGust = 0.65f + 0.35f * sin(t * 0.42f)

                    // 1. Environment Ambience (Himalayan Menu Music vs Blizzard vs Cave)
                    var left = 0f
                    var right = 0f

                    if (p.isMenuMusic) {
                        // Atmospheric Himalayan Singing Bowl + Pentatonic Flute + High-Altitude Wind
                        val bowl = (sin(twoPi * 110f * t) * 0.42f +
                            sin(twoPi * 165f * t) * 0.20f +
                            sin(twoPi * 220.4f * t) * 0.14f) * (0.65f + 0.35f * sin(t * 0.45f))
                        // Slow haunting Himalayan pentatonic notes (A3, C4, D4, E4, G4, E4, D4, C4)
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
                            sin(twoPi * noteFreq * 2f * vib * t) * 0.14f) * noteEnv * 0.24f
                        val ridgeWind = windLp * 0.26f * windGust
                        left += (bowl * 0.22f + flute * 0.85f + ridgeWind) * ambVol
                        right += (bowl * 0.22f + flute * 1.15f + ridgeWind) * ambVol
                    } else if (p.isOutdoor) {
                        val howl = sin(twoPi * (145f + 35f * sin(t * 0.55f)) * t) * 0.05f * windGust
                        val blizzard = (windLp * 0.45f * windGust + howl) * ambVol
                        left += blizzard
                        right += blizzard
                    } else {
                        val caveRumble = (windLp * 0.22f + sin(twoPi * 52f * t) * 0.04f) * ambVol
                        caveDripTimer -= dt
                        if (caveDripTimer <= 0f) {
                            caveDripTimer = 2.5f + rng.nextFloat() * 4.5f
                            dripEnv = 1.0f
                        }
                        var drip = 0f
                        if (dripEnv > 0.001f) {
                            drip = sin(twoPi * (1280f + 420f * (1f - dripEnv)) * t) * dripEnv * 0.12f * ambVol
                            dripEnv *= 0.996f
                        }
                        left += caveRumble + drip * 0.7f
                        right += caveRumble + drip * 0.3f
                    }

                    // Campfire crackle when warm
                    if (p.isNearFire && rng.nextFloat() < 0.015f) {
                        val crackle = noise * 0.22f * sfxVol
                        left += crackle
                        right += crackle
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

                    // 4. Directional Spatial Yeti Audio (Roar, Growl, Heavy Footsteps)
                    if (roarEnv > 0.002f) {
                        val roarFreq = 78f + 54f * roarEnv + 16f * sin(twoPi * 24f * t)
                        val roarSig = (sin(twoPi * roarFreq * t) * 0.55f + noise * 0.45f) * roarEnv * (0.45f + 0.55f * yetiProx) * sfxVol
                        left += roarSig * panL * 1.4f
                        right += roarSig * panR * 1.4f
                        roarEnv *= 0.99985f
                    }
                    if (growlEnv > 0.002f) {
                        val growlSig = (sin(twoPi * 56f * t) * 0.6f + windLp * 0.8f) * growlEnv * (0.35f + 0.65f * yetiProx) * sfxVol
                        left += growlSig * panL * 1.1f
                        right += growlSig * panR * 1.1f
                        growlEnv *= 0.9996f
                    }
                    if (yetiStepEnv > 0.002f) {
                        val thud = sin(twoPi * (48f + 30f * yetiStepEnv) * t) * yetiStepEnv * (0.25f + 0.75f * yetiProx) * sfxVol
                        left += thud * panL
                        right += thud * panR
                        yetiStepEnv *= 0.9975f
                    }

                    // 5. Player & World SFX
                    if (playerStepEnv > 0.002f) {
                        val stepSig = if (playerStepSnow) {
                            noise * playerStepEnv * 0.18f * sfxVol
                        } else {
                            (sin(twoPi * 115f * t) * 0.4f + noise * 0.25f) * playerStepEnv * 0.22f * sfxVol
                        }
                        left += stepSig
                        right += stepSig
                        playerStepEnv *= 0.995f
                    }
                    if (clickEnv > 0.002f) {
                        val c = sin(twoPi * 1650f * t) * clickEnv * 0.28f * sfxVol
                        left += c; right += c
                        clickEnv *= 0.985f
                    }
                    if (pickupEnv > 0.002f) {
                        val chime = (sin(twoPi * 660f * t) + 0.5f * sin(twoPi * 990f * t)) * pickupEnv * 0.20f * sfxVol
                        left += chime; right += chime
                        pickupEnv *= 0.9985f
                    }
                    if (impactEnv > 0.002f) {
                        val boom = (sin(twoPi * 44f * t) + noise * 0.7f) * impactEnv * 0.55f * sfxVol
                        left += boom; right += boom
                        impactEnv *= 0.9994f
                    }
                    if (rockThrowEnv > 0.002f) {
                        val clack = (sin(twoPi * 480f * t) * 0.5f + noise * 0.6f) * rockThrowEnv * 0.36f * sfxVol
                        left += clack; right += clack
                        rockThrowEnv *= 0.994f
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
