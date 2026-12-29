package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.AreaId
import com.example.game.CameraMode
import com.example.game.GameSettings
import com.example.game.InteractableKind
import com.example.game.ItemType
import com.example.game.SnowFootprint
import com.example.game.WorldData
import com.example.game.YetiPoseSnapshot
import com.example.game.YetiState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class RenderFrameState(
    val playerX: Float = 0f,
    val playerY: Float = 16f,
    val playerZ: Float = 10f,
    val eyeHeight: Float = 1.68f,
    val yawRad: Float = 0f,
    val pitchRad: Float = 0f,
    val rollRad: Float = 0f,
    val cameraMode: CameraMode = CameraMode.FIRST_PERSON,
    val isCrouching: Boolean = false,
    val headBobPhase: Float = 0f,
    val moveSpeedRatio: Float = 0f,
    val areaId: AreaId = AreaId.HIMALAYAN_TRAIL,
    val flashlightOn: Boolean = false,
    val flashlightIntensity: Float = 1f,
    val hasFlashlight: Boolean = true,
    val fearLevel: Float = 0f,
    val chaseIntensity: Float = 0f, // 0..1 smooth adrenaline camera surge during Yeti chase
    val flareActive: Boolean = false,
    val flareX: Float = 0f,
    val flareY: Float = 0f,
    val flareZ: Float = 0f,
    val flareIntensity: Float = 0f, // 0..1 pulsing crimson magnesium light
    val litCampfires: Set<String> = emptySet(),
    val collectedInteractables: Set<String> = emptySet(),
    val caveGateUnlocked: Boolean = false,
    val rescueSignalSent: Boolean = false,
    val collapseShake: Float = 0f,
    val waypointX: Float = 0f,
    val waypointY: Float = 15f,
    val waypointZ: Float = -46f,
    val showWaypoint: Boolean = true,
    val snowFootprints: List<SnowFootprint> = emptyList(),
    val whiteoutIntensity: Float = 0f, // 0..1 incoming/active Himalayan whiteout blizzard
    val hasIceAxe: Boolean = false,
    val iceAxeSwingProgress: Float = 0f, // 0 = idle, 1..0 = active parry/climb swing
    val tentPitched: Boolean = false,
    val tentX: Float = 0f,
    val tentY: Float = 0f,
    val tentZ: Float = 0f,
    val tentYawRad: Float = 0f,
    val avalancheIntensity: Float = 0f, // 0..1 active mountain avalanche cascade
    val avalancheProgress: Float = 0f, // 0..1 sweep progress across slope
    val thinIceStress: Float = 0f, // 0..1 lake ice fracture expansion under boots
    val yetiPose: YetiPoseSnapshot = YetiPoseSnapshot(
        x = 0f, y = 0f, z = -124f, yawRad = 0f, state = YetiState.SLEEPING,
        walkCycle = 0f, breathCycle = 0f, roarAmount = 0f, attackSwipe = 0f,
        sniffAmount = 0f, headYawOffset = 0f, visible = false
    ),
    val settings: GameSettings = GameSettings()
)

private class GlMesh(vertices: FloatArray) {
    val vertexCount: Int = vertices.size / FLOATS_PER_VERTEX
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(vertices)
            position(0)
        }
}

class YetiGlRenderer(
    private val frameStateRef: AtomicReference<RenderFrameState>
) : GLSurfaceView.Renderer {

    private var worldProgram = 0
    private var particleProgram = 0

    // World shader locations
    private var aPos = 0; private var aNormal = 0; private var aColor = 0
    private var uMVP = 0; private var uModel = 0
    private var uCamPos = 0; private var uCamDir = 0
    private var uAmbient = 0; private var uDirLightDir = 0; private var uDirLightColor = 0
    private var uFlashOn = 0; private var uFlashIntensity = 0
    private var uPointPos = 0; private var uPointColor = 0; private var uPointRadius = 0
    private var uFogColor = 0; private var uFogDensity = 0
    private var uMistHeight = 0; private var uMistColor = 0
    private var uBrightness = 0; private var uDetailEnabled = 0; private var uTime = 0

    // Particle shader locations
    private var pPos = 0; private var pColor = 0; private var pSize = 0
    private var pMVP = 0; private var pScale = 0

    // Meshes
    private lateinit var worldMesh: GlMesh
    private lateinit var pickupMesh: GlMesh
    private lateinit var flameMesh: GlMesh
    private lateinit var gateMesh: GlMesh
    private lateinit var waypointMesh: GlMesh
    private lateinit var trailChevronMesh: GlMesh
    private lateinit var breathPuffMesh: GlMesh
    private lateinit var yetiTorso: GlMesh
    private lateinit var yetiHead: GlMesh
    private lateinit var yetiArm: GlMesh
    private lateinit var yetiLeg: GlMesh
    private lateinit var hikerTorso: GlMesh
    private lateinit var hikerHead: GlMesh
    private lateinit var hikerLeftArm: GlMesh
    private lateinit var hikerRightArm: GlMesh
    private lateinit var hikerLeg: GlMesh
    private lateinit var fpFlashlight: GlMesh
    private lateinit var footprintMesh: GlMesh
    private lateinit var iceAxeMesh: GlMesh
    private lateinit var bivouacTentMesh: GlMesh
    private lateinit var avalancheBoulderMesh: GlMesh
    private lateinit var thinIceCrackMesh: GlMesh

    // Matrices
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val partMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    // Dynamic point lights arrays (6 lights)
    private val pointPosArr = FloatArray(18)
    private val pointColorArr = FloatArray(18)
    private val pointRadiusArr = FloatArray(6)

    // Swirling Multi-Layer Snowstorm & Flare Ember Particle System (up to 640 particles)
    private val maxParticles = 640
    private val partX = FloatArray(maxParticles)
    private val partY = FloatArray(maxParticles)
    private val partZ = FloatArray(maxParticles)
    private val partVy = FloatArray(maxParticles)
    private val partDrift = FloatArray(maxParticles)
    private val partSize = FloatArray(maxParticles)
    private val partLayer = IntArray(maxParticles) // 0=near gust snow, 1=mid swirl snow, 2=embers/sparks
    private val particleFloats = FloatArray(maxParticles * 8)
    private val particleBuffer: FloatBuffer = ByteBuffer.allocateDirect(maxParticles * 8 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var currentFov = -1f
    private var smoothChase = 0f
    private var elapsedSec = 0f
    private var lastFrameNanos = System.nanoTime()

    // Smoothly interpolated camera & hiker animation state
    private var camInitialized = false
    private var smoothEyeX = 0f; private var smoothEyeY = 17.6f; private var smoothEyeZ = 10f
    private var smoothLookX = 0f; private var smoothLookY = 17.6f; private var smoothLookZ = 9f
    private var smoothMoveRatio = 0f
    private var smoothCrouch = 0f
    private var lastCameraMode: CameraMode = CameraMode.FIRST_PERSON

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        worldProgram = GlShaders.compileProgram(GlShaders.WORLD_VERTEX_SHADER, GlShaders.WORLD_FRAGMENT_SHADER)
        particleProgram = GlShaders.compileProgram(GlShaders.PARTICLE_VERTEX_SHADER, GlShaders.PARTICLE_FRAGMENT_SHADER)

        aPos = GLES20.glGetAttribLocation(worldProgram, "aPosition")
        aNormal = GLES20.glGetAttribLocation(worldProgram, "aNormal")
        aColor = GLES20.glGetAttribLocation(worldProgram, "aColor")
        uMVP = GLES20.glGetUniformLocation(worldProgram, "uMVPMatrix")
        uModel = GLES20.glGetUniformLocation(worldProgram, "uModelMatrix")
        uCamPos = GLES20.glGetUniformLocation(worldProgram, "uCameraPos")
        uCamDir = GLES20.glGetUniformLocation(worldProgram, "uCameraDir")
        uAmbient = GLES20.glGetUniformLocation(worldProgram, "uAmbientColor")
        uDirLightDir = GLES20.glGetUniformLocation(worldProgram, "uDirLightDir")
        uDirLightColor = GLES20.glGetUniformLocation(worldProgram, "uDirLightColor")
        uFlashOn = GLES20.glGetUniformLocation(worldProgram, "uFlashlightOn")
        uFlashIntensity = GLES20.glGetUniformLocation(worldProgram, "uFlashlightIntensity")
        uPointPos = GLES20.glGetUniformLocation(worldProgram, "uPointLightPos")
        uPointColor = GLES20.glGetUniformLocation(worldProgram, "uPointLightColor")
        uPointRadius = GLES20.glGetUniformLocation(worldProgram, "uPointLightRadius")
        uFogColor = GLES20.glGetUniformLocation(worldProgram, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(worldProgram, "uFogDensity")
        uMistHeight = GLES20.glGetUniformLocation(worldProgram, "uMistHeight")
        uMistColor = GLES20.glGetUniformLocation(worldProgram, "uMistColor")
        uBrightness = GLES20.glGetUniformLocation(worldProgram, "uBrightness")
        uDetailEnabled = GLES20.glGetUniformLocation(worldProgram, "uDetailEnabled")
        uTime = GLES20.glGetUniformLocation(worldProgram, "uTime")

        pPos = GLES20.glGetAttribLocation(particleProgram, "aPosition")
        pColor = GLES20.glGetAttribLocation(particleProgram, "aColor")
        pSize = GLES20.glGetAttribLocation(particleProgram, "aSize")
        pMVP = GLES20.glGetUniformLocation(particleProgram, "uMVPMatrix")
        pScale = GLES20.glGetUniformLocation(particleProgram, "uPointScale")

        worldMesh = GlMesh(WorldGeometryBuilder.buildStaticWorld())
        pickupMesh = GlMesh(WorldGeometryBuilder.buildPickupMarkerMesh())
        flameMesh = GlMesh(WorldGeometryBuilder.buildCampfireFlameMesh())
        gateMesh = GlMesh(WorldGeometryBuilder.buildCaveGateMesh())
        waypointMesh = GlMesh(WorldGeometryBuilder.buildWaypointBeaconMesh())
        trailChevronMesh = GlMesh(WorldGeometryBuilder.buildTrailChevronMesh())
        breathPuffMesh = GlMesh(WorldGeometryBuilder.buildBreathPuffMesh())
        yetiTorso = GlMesh(WorldGeometryBuilder.buildYetiTorsoMesh())
        yetiHead = GlMesh(WorldGeometryBuilder.buildYetiHeadMesh())
        yetiArm = GlMesh(WorldGeometryBuilder.buildYetiArmMesh())
        yetiLeg = GlMesh(WorldGeometryBuilder.buildYetiLegMesh())
        hikerTorso = GlMesh(WorldGeometryBuilder.buildHikerTorsoMesh())
        hikerHead = GlMesh(WorldGeometryBuilder.buildHikerHeadMesh())
        hikerLeftArm = GlMesh(WorldGeometryBuilder.buildHikerArmMesh(withFlashlight = false))
        hikerRightArm = GlMesh(WorldGeometryBuilder.buildHikerArmMesh(withFlashlight = true))
        hikerLeg = GlMesh(WorldGeometryBuilder.buildHikerLegMesh())
        fpFlashlight = GlMesh(WorldGeometryBuilder.buildFirstPersonFlashlightMesh())
        footprintMesh = GlMesh(WorldGeometryBuilder.buildSnowFootprintMesh())
        iceAxeMesh = GlMesh(WorldGeometryBuilder.buildIceAxeMesh())
        bivouacTentMesh = GlMesh(WorldGeometryBuilder.buildBivouacTentMesh())
        avalancheBoulderMesh = GlMesh(WorldGeometryBuilder.buildAvalancheBoulderMesh())
        thinIceCrackMesh = GlMesh(WorldGeometryBuilder.buildThinIceCrackMesh())

        initParticles()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        currentFov = -1f
    }

    private fun initParticles() {
        val rng = Random(42)
        for (i in 0 until maxParticles) {
            partX[i] = (rng.nextFloat() - 0.5f) * 36f
            partY[i] = rng.nextFloat() * 15f
            partZ[i] = (rng.nextFloat() - 0.5f) * 36f
            partVy[i] = 1.5f + rng.nextFloat() * 3.0f
            partDrift[i] = rng.nextFloat() * 6.283f
            partSize[i] = 0.22f + rng.nextFloat() * 0.52f
            partLayer[i] = when {
                i % 10 == 0 -> 2 // ember / flare sparks layer
                i % 3 == 0 -> 0  // crisp close wind-streaked snow
                else -> 1        // swirling mid-air snowstorm flakes
            }
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now
        elapsedSec += dt

        val state = frameStateRef.get()
        val settings = state.settings

        // Dynamic Chase Camera FOV Surge (+9.5 deg adrenaline stretch when Yeti hunts you!)
        val chaseAlpha = (1f - exp(-5.5f * dt)).coerceIn(0f, 1f)
        smoothChase += (state.chaseIntensity - smoothChase) * chaseAlpha
        val targetFov = (settings.fieldOfView + smoothChase * 9.5f).coerceIn(55f, 96f)
        if (abs(currentFov - targetFov) > 0.05f) {
            val aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
            Matrix.perspectiveM(projMatrix, 0, targetFov, aspect, 0.12f, 185f)
            currentFov = targetFov
        }

        // Zone-graded Himalayan lighting + dual-layer valley/cavern mist parameters
        val isOutdoor = state.areaId.isOutdoor
        val fogR: Float; val fogG: Float; val fogB: Float; val fogDensity: Float
        val mistH: Float; val mistR: Float; val mistG: Float; val mistB: Float
        val ambR: Float; val ambG: Float; val ambB: Float
        val dirR: Float; val dirG: Float; val dirB: Float

        when (state.areaId) {
            AreaId.HIMALAYAN_TRAIL -> {
                fogR = 0.21f; fogG = 0.31f; fogB = 0.46f; fogDensity = 0.015f
                mistH = 18.6f; mistR = 0.44f; mistG = 0.56f; mistB = 0.72f
                ambR = 0.44f; ambG = 0.52f; ambB = 0.66f
                dirR = 0.74f; dirG = 0.84f; dirB = 0.98f
            }
            AreaId.SNOWSTORM_ZONE, AreaId.COLLAPSED_ENTRANCE -> {
                fogR = 0.23f; fogG = 0.32f; fogB = 0.45f; fogDensity = 0.025f
                mistH = 19.2f; mistR = 0.52f; mistG = 0.63f; mistB = 0.78f
                ambR = 0.39f; ambG = 0.47f; ambB = 0.61f
                dirR = 0.64f; dirG = 0.74f; dirB = 0.90f
            }
            AreaId.ICE_TUNNEL -> {
                fogR = 0.05f; fogG = 0.10f; fogB = 0.18f; fogDensity = 0.029f
                mistH = 2.6f; mistR = 0.14f; mistG = 0.26f; mistB = 0.40f
                ambR = 0.17f; ambG = 0.25f; ambB = 0.36f
                dirR = 0.20f; dirG = 0.31f; dirB = 0.46f
            }
            AreaId.ABANDONED_CAMP -> {
                fogR = 0.05f; fogG = 0.08f; fogB = 0.14f; fogDensity = 0.024f
                mistH = 2.3f; mistR = 0.12f; mistG = 0.19f; mistB = 0.29f
                ambR = 0.16f; ambG = 0.20f; ambB = 0.29f
                dirR = 0.18f; dirG = 0.24f; dirB = 0.34f
            }
            AreaId.UNDERGROUND_LAKE -> {
                fogR = 0.05f; fogG = 0.14f; fogB = 0.24f; fogDensity = 0.021f
                mistH = 3.2f; mistR = 0.14f; mistG = 0.34f; mistB = 0.48f
                ambR = 0.20f; ambG = 0.33f; ambB = 0.46f
                dirR = 0.22f; dirG = 0.40f; dirB = 0.54f
            }
            AreaId.ANCIENT_TEMPLE -> {
                fogR = 0.07f; fogG = 0.06f; fogB = 0.10f; fogDensity = 0.023f
                mistH = 2.5f; mistR = 0.20f; mistG = 0.15f; mistB = 0.22f
                ambR = 0.21f; ambG = 0.18f; ambB = 0.24f
                dirR = 0.27f; dirG = 0.22f; dirB = 0.27f
            }
            AreaId.YETI_TERRITORY -> {
                fogR = 0.09f; fogG = 0.05f; fogB = 0.08f; fogDensity = 0.027f
                mistH = 2.8f; mistR = 0.24f; mistG = 0.11f; mistB = 0.15f
                ambR = 0.18f; ambG = 0.15f; ambB = 0.20f
                dirR = 0.23f; dirG = 0.17f; dirB = 0.22f
            }
            AreaId.HIDDEN_EXIT -> {
                fogR = 0.16f; fogG = 0.25f; fogB = 0.40f; fogDensity = 0.014f
                mistH = 9.4f; mistR = 0.36f; mistG = 0.48f; mistB = 0.66f
                ambR = 0.39f; ambG = 0.49f; ambB = 0.65f
                dirR = 0.70f; dirG = 0.82f; dirB = 0.98f
            }
        }

        // Blend dynamic Himalayan Whiteout Blizzard into outdoor fog, sky, and mist layers
        val whiteoutOutdoor = if (isOutdoor) state.whiteoutIntensity.coerceIn(0f, 1f) else 0f
        val finalFogR = fogR + (0.76f - fogR) * whiteoutOutdoor * 0.78f
        val finalFogG = fogG + (0.83f - fogG) * whiteoutOutdoor * 0.78f
        val finalFogB = fogB + (0.91f - fogB) * whiteoutOutdoor * 0.78f
        val finalFogDensity = fogDensity * (1f + whiteoutOutdoor * 1.95f)
        val finalMistR = mistR + (0.86f - mistR) * whiteoutOutdoor * 0.75f
        val finalMistG = mistG + (0.91f - mistG) * whiteoutOutdoor * 0.75f
        val finalMistB = mistB + (0.96f - mistB) * whiteoutOutdoor * 0.75f

        GLES20.glClearColor(finalFogR, finalFogG, finalFogB, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Dynamic Chase Camera Shake, Adrenaline Stride Roll & Head Bob
        val bobAmp = if (settings.headBobEnabled && state.cameraMode == CameraMode.FIRST_PERSON) {
            (0.055f + smoothChase * 0.032f) * state.moveSpeedRatio
        } else 0f
        val shakeMag = if (settings.cameraShakeEnabled) {
            state.collapseShake * 0.22f + (state.fearLevel / 100f) * 0.022f + smoothChase * 0.042f
        } else 0f
        val shakeX = sin(elapsedSec * (31f + smoothChase * 14f)) * shakeMag
        val shakeY = cos(elapsedSec * (27f + smoothChase * 12f)) * shakeMag + sin(state.headBobPhase) * bobAmp
        val chaseRoll = if (settings.cameraShakeEnabled) {
            sin(state.headBobPhase * 0.5f) * 0.055f * smoothChase
        } else 0f

        val sinYaw = sin(state.yawRad)
        val cosYaw = cos(state.yawRad)
        val cosPitch = cos(state.pitchRad)
        val fwdX = sinYaw * cosPitch
        val fwdY = sin(state.pitchRad)
        val fwdZ = -cosYaw * cosPitch

        val eyeX: Float; val eyeY: Float; val eyeZ: Float
        val lookX: Float; val lookY: Float; val lookZ: Float
        val flashDirX: Float; val flashDirY: Float; val flashDirZ: Float

        when (state.cameraMode) {
            CameraMode.FIRST_PERSON -> {
                eyeX = state.playerX + shakeX
                eyeY = state.playerY + state.eyeHeight + shakeY
                eyeZ = state.playerZ
                lookX = eyeX + fwdX
                lookY = eyeY + fwdY
                lookZ = eyeZ + fwdZ
                flashDirX = fwdX; flashDirY = fwdY; flashDirZ = fwdZ
            }
            CameraMode.THIRD_PERSON_BACK -> {
                // Slightly closer & lower tense over-shoulder tracking when Yeti is chasing!
                val camDistBack = 3.8f - smoothChase * 0.75f
                val camLift = 2.45f - smoothChase * 0.25f - sin(state.pitchRad) * 1.1f
                eyeX = state.playerX - sinYaw * camDistBack + shakeX
                eyeY = state.playerY + camLift.coerceIn(1.45f, 3.8f) + shakeY
                eyeZ = state.playerZ + cosYaw * camDistBack
                lookX = state.playerX + sinYaw * 6.0f
                lookY = state.playerY + 1.45f + sin(state.pitchRad) * 4.5f
                lookZ = state.playerZ - cosYaw * 6.0f
                flashDirX = fwdX; flashDirY = fwdY; flashDirZ = fwdZ
            }
            CameraMode.THIRD_PERSON_FACE -> {
                val camDistFront = 3.1f
                eyeX = state.playerX + sinYaw * camDistFront + shakeX
                eyeY = state.playerY + 1.85f + shakeY
                eyeZ = state.playerZ - cosYaw * camDistFront
                lookX = state.playerX
                lookY = state.playerY + (if (state.isCrouching) 1.05f else 1.42f)
                lookZ = state.playerZ
                flashDirX = -sinYaw; flashDirY = -0.15f; flashDirZ = cosYaw
            }
        }

        val modeChanged = state.cameraMode != lastCameraMode
        lastCameraMode = state.cameraMode
        if (!camInitialized) {
            smoothEyeX = eyeX; smoothEyeY = eyeY; smoothEyeZ = eyeZ
            smoothLookX = lookX; smoothLookY = lookY; smoothLookZ = lookZ
            camInitialized = true
        } else {
            val camAlpha = if (state.cameraMode == CameraMode.FIRST_PERSON && !modeChanged) {
                (1f - exp(-28f * dt)).coerceIn(0f, 1f)
            } else {
                (1f - exp(-11f * dt)).coerceIn(0f, 1f)
            }
            smoothEyeX += (eyeX - smoothEyeX) * camAlpha
            smoothEyeY += (eyeY - smoothEyeY) * camAlpha
            smoothEyeZ += (eyeZ - smoothEyeZ) * camAlpha
            smoothLookX += (lookX - smoothLookX) * camAlpha
            smoothLookY += (lookY - smoothLookY) * camAlpha
            smoothLookZ += (lookZ - smoothLookZ) * camAlpha
        }

        val animAlpha = (1f - exp(-10f * dt)).coerceIn(0f, 1f)
        smoothMoveRatio += (state.moveSpeedRatio - smoothMoveRatio) * animAlpha
        smoothCrouch += ((if (state.isCrouching) 1f else 0f) - smoothCrouch) * animAlpha

        val totalRoll = state.rollRad + chaseRoll
        val upX = sin(totalRoll)
        val upY = cos(totalRoll)

        Matrix.setLookAtM(viewMatrix, 0, smoothEyeX, smoothEyeY, smoothEyeZ, smoothLookX, smoothLookY, smoothLookZ, upX, upY, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Populate 6 dynamic point lights (including blinding crimson Emergency Flare when active!)
        val fireFlicker = 0.88f + 0.12f * sin(elapsedSec * 14.5f) * cos(elapsedSec * 7.3f)
        val flarePulse = 0.86f + 0.14f * sin(elapsedSec * 29.0f)
        setPointLight(0, 0f, 1.4f, -112f, 1.65f * fireFlicker, 0.80f * fireFlicker, 0.24f, if ("campfire_abandoned" in state.litCampfires) 26f else 0f)
        setPointLight(1, 0f, 1.4f, -178f, 1.65f * fireFlicker, 0.80f * fireFlicker, 0.24f, if ("campfire_temple" in state.litCampfires) 26f else 0f)
        setPointLight(2, 13f, 2.2f, -152f, 0.30f, 0.90f, 1.30f, 28f)
        setPointLight(3, 15.5f, 3.8f, -191f, 1.25f, 0.52f, 0.18f, 24f)
        if (state.flareActive && state.flareIntensity > 0.05f) {
            // Blinding crimson magnesium Emergency Flare illuminates the blizzard/cavern!
            val fGain = state.flareIntensity * flarePulse
            setPointLight(4, state.flareX, state.flareY + 0.9f, state.flareZ, 2.80f * fGain, 0.42f * fGain, 0.26f * fGain, 32f)
        } else if (state.tentPitched) {
            // Cozy warm amber thermal lantern inside the pitched Emergency Bivouac Tent!
            setPointLight(4, state.tentX, state.tentY + 1.25f, state.tentZ, 1.85f * fireFlicker, 1.15f * fireFlicker, 0.48f, 18f)
        } else {
            setPointLight(4, -23.5f, 2.2f, -189f, 0.38f, 0.95f, 1.20f, 18f)
        }
        // Light 5: Active Waypoint Beacon warm-cyan guide light
        setPointLight(5, state.waypointX, state.waypointY + 2.5f, state.waypointZ, 0.65f, 0.92f, 1.25f, if (state.showWaypoint) 20f else 0f)

        GLES20.glUseProgram(worldProgram)
        GLES20.glUniform3f(uCamPos, smoothEyeX, smoothEyeY, smoothEyeZ)
        GLES20.glUniform3f(uCamDir, flashDirX, flashDirY, flashDirZ)
        GLES20.glUniform3f(uAmbient, ambR, ambG, ambB)
        GLES20.glUniform3f(uDirLightDir, 0.35f, 0.85f, 0.45f)
        GLES20.glUniform3f(uDirLightColor, dirR, dirG, dirB)
        GLES20.glUniform1f(uFlashOn, if (state.flashlightOn && state.hasFlashlight) 1f else 0f)
        GLES20.glUniform1f(uFlashIntensity, state.flashlightIntensity)
        GLES20.glUniform3fv(uPointPos, 6, pointPosArr, 0)
        GLES20.glUniform3fv(uPointColor, 6, pointColorArr, 0)
        GLES20.glUniform1fv(uPointRadius, 6, pointRadiusArr, 0)
        GLES20.glUniform3f(uFogColor, finalFogR, finalFogG, finalFogB)
        val qualityFogScale = 64f / settings.graphicsQuality.fogDistance
        GLES20.glUniform1f(uFogDensity, finalFogDensity * qualityFogScale)
        GLES20.glUniform1f(uMistHeight, mistH)
        GLES20.glUniform3f(uMistColor, finalMistR, finalMistG, finalMistB)
        GLES20.glUniform1f(uBrightness, settings.brightness)
        GLES20.glUniform1f(uDetailEnabled, if (settings.textureDetailHigh && settings.graphicsQuality.detailLevel >= 1) 1f else 0f)
        GLES20.glUniform1f(uTime, elapsedSec)

        // 1. Draw static Himalayan & cave world
        drawMesh(worldMesh, identityMatrix)

        // 1b. Draw Real-Time Snow Deformation Footprints (deep tracks gradually buried by snowfall!)
        if (state.snowFootprints.isNotEmpty()) {
            drawSnowFootprints(state)
        }

        // 2. Draw Cave Gate if still locked
        if (!state.caveGateUnlocked) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, -250.8f)
            drawMesh(gateMesh, modelMatrix)
        }

        // 3. Draw lit campfires
        for (spot in WorldData.campfires) {
            if (spot.id in state.litCampfires) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, spot.x, spot.y, spot.z)
                val s = 0.92f + 0.14f * sin(elapsedSec * 12f)
                Matrix.scaleM(modelMatrix, 0, s, s * 1.08f, s)
                drawMesh(flameMesh, modelMatrix)
            }
        }

        // 3b. Draw Burning Emergency Signal Flare on snow/cave floor
        if (state.flareActive && state.flareIntensity > 0.05f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, state.flareX, state.flareY + 0.08f, state.flareZ)
            val s = (0.55f + 0.22f * flarePulse) * state.flareIntensity
            Matrix.scaleM(modelMatrix, 0, s, s * 1.45f, s)
            drawMesh(flameMesh, modelMatrix)
        }

        // 3c. Draw Pitched Emergency Bivouac Tent (shelter against whiteouts & avalanches)
        if (state.tentPitched) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, state.tentX, state.tentY, state.tentZ)
            val tentYawDeg = -(state.tentYawRad * 180f / PI.toFloat())
            Matrix.rotateM(modelMatrix, 0, tentYawDeg, 0f, 1f, 0f)
            drawMesh(bivouacTentMesh, modelMatrix)
        }

        // 3d. Draw Tumbling Himalayan Avalanche Snow-and-Ice Cascade on outdoor slopes
        if (state.areaId.isOutdoor && state.avalancheIntensity > 0.04f) {
            val prog = state.avalancheProgress.coerceIn(0f, 1f)
            for (b in 0 until 9) {
                val lane = (b - 4) * 2.2f
                val waveZ = state.playerZ - 14f + prog * 28f + sin(b * 2.1f) * 3.5f
                val sweepX = lane + sin(elapsedSec * 4.5f + b) * 1.4f + (prog - 0.5f) * 5.0f
                val dropY = state.playerY + (1f - prog) * 4.8f + abs(sin(elapsedSec * 6.5f + b * 1.3f)) * 1.1f
                val scale = (0.75f + (b % 3) * 0.42f) * (0.55f + 0.65f * state.avalancheIntensity)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sweepX, dropY, waveZ)
                Matrix.rotateM(modelMatrix, 0, (elapsedSec * (110f + b * 24f)) % 360f, 1f, 0.4f, 0.6f)
                Matrix.scaleM(modelMatrix, 0, scale, scale * 0.85f, scale)
                drawMesh(avalancheBoulderMesh, modelMatrix)
            }
        }

        // 3e. Draw Cracking Thin-Ice Fracture Fissures beneath player on Underground Lake
        if (state.areaId == AreaId.UNDERGROUND_LAKE && state.thinIceStress > 0.12f) {
            val crackScale = (0.55f + state.thinIceStress * 1.65f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, state.playerX, state.playerY + 0.03f, state.playerZ)
            Matrix.rotateM(modelMatrix, 0, (state.playerX * 19f + state.playerZ * 13f) % 360f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, crackScale, 1f, crackScale)
            drawMesh(thinIceCrackMesh, modelMatrix)
        }

        // 4. Draw uncollected world pickups / notes with bobbing glowing beacon
        val bobY = sin(elapsedSec * 2.8f) * 0.10f
        val spinDeg = (elapsedSec * 56f) % 360f
        for (item in WorldData.interactables) {
            if (item.id in state.collectedInteractables) continue
            if (item.kind == InteractableKind.PICKUP_ITEM || item.kind == InteractableKind.READ_NOTE || item.kind == InteractableKind.SECRET_ALTAR) {
                val distSq = (item.x - state.playerX) * (item.x - state.playerX) + (item.z - state.playerZ) * (item.z - state.playerZ)
                if (distSq > 85f * 85f) continue
                Matrix.setIdentityM(modelMatrix, 0)
                if (item.itemType == ItemType.ICE_AXE) {
                    Matrix.translateM(modelMatrix, 0, item.x, item.y + 0.35f + bobY * 0.6f, item.z)
                    Matrix.rotateM(modelMatrix, 0, spinDeg * 0.6f, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, 22f, 0f, 0f, 1f)
                    Matrix.scaleM(modelMatrix, 0, 1.85f, 1.85f, 1.85f)
                    drawMesh(iceAxeMesh, modelMatrix)
                } else {
                    Matrix.translateM(modelMatrix, 0, item.x, item.y + bobY, item.z)
                    Matrix.rotateM(modelMatrix, 0, spinDeg, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 1.25f, 1.25f, 1.25f)
                    drawMesh(pickupMesh, modelMatrix)
                }
            }
        }

        // 5. Draw 3D Objective Waypoint Beacon & Glowing Ground Breadcrumb Trail
        if (state.showWaypoint) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, state.waypointX, state.waypointY + bobY * 1.8f, state.waypointZ)
            Matrix.rotateM(modelMatrix, 0, spinDeg, 0f, 1f, 0f)
            drawMesh(waypointMesh, modelMatrix)

            drawGlowingGroundTrail(state)
        }

        // 6. Draw Articulated 3D Hiker Character (visible in Back View & Face View)
        if (state.cameraMode != CameraMode.FIRST_PERSON) {
            drawArticulatedHiker(state)
        }

        // 7. Draw Articulated Procedurally-Animated 3D Yeti (including Stunned blinding recoil!)
        if (state.yetiPose.visible) {
            drawArticulatedYeti(state.yetiPose)
        }

        // 8. Draw Multi-Layer Swirling Snowstorm, Whiteout Gusts, Cave Frost & Flare Sparks
        drawParticles(
            dt = dt,
            camX = smoothEyeX,
            camY = smoothEyeY,
            camZ = smoothEyeZ,
            areaId = state.areaId,
            collapseShake = state.collapseShake,
            whiteoutIntensity = whiteoutOutdoor,
            flareActive = state.flareActive,
            flareX = state.flareX,
            flareY = state.flareY,
            flareZ = state.flareZ,
            activeCount = settings.graphicsQuality.particleCount
        )

        // 9. Draw First-Person 3D Gloved Hand, Flashlight & Mountaineering Ice Axe ViewModel
        if (state.cameraMode == CameraMode.FIRST_PERSON && (state.hasFlashlight || state.hasIceAxe)) {
            drawFirstPersonEquipment(state)
        }
    }

    private fun drawSnowFootprints(state: RenderFrameState) {
        for (fp in state.snowFootprints) {
            val remaining = (1f - fp.snowFill).coerceIn(0f, 1f)
            if (remaining <= 0.03f) continue
            val dx = fp.x - state.playerX
            val dz = fp.z - state.playerZ
            if (dx * dx + dz * dz > 54f * 54f) continue

            val yawDeg = -(fp.yawRad * 180f / PI.toFloat())
            val scaleXZ = 0.58f + 0.48f * remaining
            val scaleY = (0.14f + 0.86f * remaining) * fp.depth.coerceIn(0.65f, 1.35f)
            val sinkY = -0.024f * fp.snowFill

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, fp.x, fp.y + sinkY, fp.z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, if (fp.isRightFoot) scaleXZ else -scaleXZ, scaleY, scaleXZ)
            drawMesh(footprintMesh, modelMatrix)
        }
    }

    private fun drawGlowingGroundTrail(state: RenderFrameState) {
        val dx = state.waypointX - state.playerX
        val dz = state.waypointZ - state.playerZ
        val totalDist = sqrt(dx * dx + dz * dz)
        if (totalDist < 3.2f) return

        val dirX = dx / totalDist
        val dirZ = dz / totalDist
        val yawDeg = -(atan2(dirX, -dirZ) * 180f / PI.toFloat())
        val spacing = 2.8f
        val maxMarkers = 7
        val travelOffset = (elapsedSec * 1.8f) % spacing

        for (i in 0 until maxMarkers) {
            val d = 2.4f + i * spacing + travelOffset
            if (d >= totalDist - 1.5f) break
            val frac = (d / totalDist).coerceIn(0f, 1f)
            val gx = state.playerX + dirX * d
            val gz = state.playerZ + dirZ * d
            val gy = state.playerY + (state.waypointY - state.playerY) * frac
            val pulse = 0.85f + 0.25f * sin(elapsedSec * 4.5f - i * 0.8f)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, gx, gy + 0.04f, gz)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, pulse, pulse, pulse)
            drawMesh(trailChevronMesh, modelMatrix)
        }
    }

    private fun drawArticulatedHiker(state: RenderFrameState) {
        val moveAmp = smoothMoveRatio.coerceIn(0f, 1.3f)
        val walkSwing = sin(state.headBobPhase) * 36f * moveAmp
        val strideBounce = abs(sin(state.headBobPhase)) * 0.065f * moveAmp
        val idleBreath = sin(elapsedSec * 2.2f) * 0.015f
        val crouchDrop = smoothCrouch * 0.34f
        val crouchLean = smoothCrouch * 22f + 7f * moveAmp
        val torsoTwist = sin(state.headBobPhase) * 8f * moveAmp
        val yawDeg = -(state.yawRad * 180f / PI.toFloat())

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, state.playerX, state.playerY + 0.78f - crouchDrop + strideBounce, state.playerZ)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, -0.15f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, walkSwing, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        drawMesh(hikerLeg, tempMatrix)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0.15f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, -walkSwing, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        drawMesh(hikerLeg, tempMatrix)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 0.34f + idleBreath, 0f)
        Matrix.rotateM(partMatrix, 0, crouchLean, 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, torsoTwist, 0f, 1f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        val torsoWorld = tempMatrix.copyOf()
        drawMesh(hikerTorso, torsoWorld)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 0.54f, 0f)
        Matrix.rotateM(partMatrix, 0, (state.pitchRad * 24f).coerceIn(-18f, 18f), 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, -torsoTwist * 0.6f + sin(elapsedSec * 1.3f) * 3.5f, 0f, 1f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        val headWorld = tempMatrix.copyOf()
        drawMesh(hikerHead, headWorld)

        val breathPhase = (elapsedSec * 0.45f) % 1.0f
        if (breathPhase < 0.65f) {
            val bt = breathPhase / 0.65f
            val bScale = (0.4f + bt * 1.1f) * (1f - bt * 0.5f)
            Matrix.setIdentityM(partMatrix, 0)
            Matrix.translateM(partMatrix, 0, sin(elapsedSec * 2f) * 0.03f, 0.07f + bt * 0.16f, -0.20f - bt * 0.32f)
            Matrix.scaleM(partMatrix, 0, bScale, bScale, bScale)
            Matrix.multiplyMM(tempMatrix, 0, headWorld, 0, partMatrix, 0)
            drawMesh(breathPuffMesh, tempMatrix)
        }

        val swingPitch = if (state.iceAxeSwingProgress > 0.01f) {
            sin(state.iceAxeSwingProgress * PI.toFloat()) * 115f
        } else 0f
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, -0.35f, 0.36f, 0f)
        Matrix.rotateM(partMatrix, 0, -walkSwing * 0.85f + swingPitch, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        val leftArmWorld = tempMatrix.copyOf()
        drawMesh(hikerLeftArm, leftArmWorld)

        if (state.hasIceAxe) {
            Matrix.setIdentityM(partMatrix, 0)
            Matrix.translateM(partMatrix, 0, 0f, -0.60f, -0.06f)
            Matrix.rotateM(partMatrix, 0, 72f, 1f, 0f, 0f)
            Matrix.scaleM(partMatrix, 0, 0.95f, 0.95f, 0.95f)
            Matrix.multiplyMM(tempMatrix, 0, leftArmWorld, 0, partMatrix, 0)
            drawMesh(iceAxeMesh, tempMatrix)
        }

        val rightArmPitch = if (state.flashlightOn && state.hasFlashlight) {
            58f + sin(state.headBobPhase) * 4f * moveAmp
        } else {
            walkSwing * 0.85f
        }
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0.35f, 0.36f, 0f)
        Matrix.rotateM(partMatrix, 0, rightArmPitch, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        drawMesh(if (state.hasFlashlight) hikerRightArm else hikerLeftArm, tempMatrix)
    }

    private fun setPointLight(index: Int, x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, radius: Float) {
        val o = index * 3
        pointPosArr[o] = x; pointPosArr[o + 1] = y; pointPosArr[o + 2] = z
        pointColorArr[o] = r; pointColorArr[o + 1] = g; pointColorArr[o + 2] = b
        pointRadiusArr[index] = radius
    }

    private fun drawArticulatedYeti(pose: YetiPoseSnapshot) {
        val isStunned = pose.state == YetiState.STUNNED
        val isMoving = pose.state == YetiState.PATROLLING || pose.state == YetiState.STALKING ||
            pose.state == YetiState.CHASING || pose.state == YetiState.INVESTIGATING ||
            pose.state == YetiState.SEARCHING || pose.state == YetiState.RETREATING ||
            pose.state == YetiState.RETURNING

        val strideAmp = when (pose.state) {
            YetiState.CHASING -> 38f
            YetiState.STALKING -> 18f
            YetiState.STUNNED -> 4f
            else -> if (isMoving) 24f else 2f
        }
        val legSwing = sin(pose.walkCycle) * strideAmp
        val armSwing = -sin(pose.walkCycle) * (strideAmp * 0.9f)
        val breathLift = sin(pose.breathCycle) * 0.06f
        val bodyHunch = when (pose.state) {
            YetiState.CHASING -> 16f
            YetiState.STALKING -> 22f
            YetiState.STUNNED -> -14f + sin(elapsedSec * 14f) * 5f
            else -> 10f - pose.roarAmount * 18f
        }
        val yawDeg = -(pose.yawRad * 180f / PI.toFloat())

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pose.x, pose.y + 1.32f + abs(sin(pose.walkCycle)) * 0.08f, pose.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, -0.36f, -0.05f, 0f)
        Matrix.rotateM(partMatrix, 0, legSwing, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        drawMesh(yetiLeg, tempMatrix)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0.36f, -0.05f, 0f)
        Matrix.rotateM(partMatrix, 0, -legSwing, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        drawMesh(yetiLeg, tempMatrix)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 0.68f + breathLift, 0f)
        Matrix.rotateM(partMatrix, 0, bodyHunch, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        val torsoWorld = tempMatrix.copyOf()
        drawMesh(yetiTorso, torsoWorld)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 0.96f, -0.14f)
        val stunShake = if (isStunned) sin(elapsedSec * 22f) * 28f else 0f
        Matrix.rotateM(partMatrix, 0, pose.headYawOffset * 57.3f + stunShake, 0f, 1f, 0f)
        Matrix.rotateM(partMatrix, 0, -pose.roarAmount * 28f + pose.sniffAmount * 14f - (if (isStunned) 22f else 0f), 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        drawMesh(yetiHead, tempMatrix)

        // Arms: raised shielding face when blinded by Emergency Flare!
        val stunRaise = if (isStunned) 118f + sin(elapsedSec * 12f) * 14f else 0f
        val roarRaise = pose.roarAmount * 65f + stunRaise
        val swipePitch = pose.attackSwipe * 110f
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, -0.92f, 0.62f, 0f)
        Matrix.rotateM(partMatrix, 0, armSwing + roarRaise + swipePitch, 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, -10f - pose.roarAmount * 36f + (if (isStunned) 38f else 0f), 0f, 0f, 1f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        drawMesh(yetiArm, tempMatrix)

        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0.92f, 0.62f, 0f)
        Matrix.rotateM(partMatrix, 0, -armSwing + roarRaise + swipePitch * 0.7f, 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, 10f + pose.roarAmount * 36f - (if (isStunned) 38f else 0f), 0f, 0f, 1f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        drawMesh(yetiArm, tempMatrix)
    }

    private fun drawFirstPersonEquipment(state: RenderFrameState) {
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(worldProgram)
        val swayX = cos(state.headBobPhase * 0.5f) * 0.018f * state.moveSpeedRatio
        val swayY = sin(state.headBobPhase) * 0.020f * state.moveSpeedRatio

        GLES20.glUniform3f(uCamPos, 0f, 0f, 0f)
        GLES20.glUniform3f(uCamDir, 0f, 0f, -1f)
        GLES20.glUniform3f(uAmbient, 0.46f, 0.52f, 0.60f)
        GLES20.glUniform1f(uFogDensity, 0.0f)
        GLES20.glUniform1f(uMistHeight, -999f)

        // Right-hand Expedition Flashlight
        if (state.hasFlashlight) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0.30f + swayX, -0.26f + swayY, -0.52f)
            Matrix.rotateM(modelMatrix, 0, -8f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 4f, 1f, 0f, 0f)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            bindAndDrawRaw(fpFlashlight)
        }

        // Left-hand Forged Mountaineering Ice Axe (ready at lower-left, arcs sharply across center on parry/climb!)
        if (state.hasIceAxe) {
            val swing = sin(state.iceAxeSwingProgress.coerceIn(0f, 1f) * PI.toFloat())
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(
                modelMatrix, 0,
                -0.31f - swayX * 0.8f + swing * 0.24f,
                -0.36f + swayY * 0.8f + swing * 0.14f,
                -0.50f - swing * 0.16f
            )
            Matrix.rotateM(modelMatrix, 0, 14f - swing * 42f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, -16f - swing * 76f, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, -12f + swing * 32f, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.68f, 0.68f, 0.68f)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            bindAndDrawRaw(iceAxeMesh)
        }
    }

    private fun drawParticles(
        dt: Float,
        camX: Float,
        camY: Float,
        camZ: Float,
        areaId: AreaId,
        collapseShake: Float,
        whiteoutIntensity: Float,
        flareActive: Boolean,
        flareX: Float,
        flareY: Float,
        flareZ: Float,
        activeCount: Int
    ) {
        val boostedCount = (activeCount + (whiteoutIntensity * 180f).toInt()).coerceIn(80, maxParticles)
        val count = boostedCount
        val isOutdoor = areaId.isOutdoor
        val isBlizzard = areaId == AreaId.SNOWSTORM_ZONE || areaId == AreaId.COLLAPSED_ENTRANCE || whiteoutIntensity > 0.35f
        // Swirling gusts oscillate smoothly so the Himalayan wind feels alive
        val gustWave = 1.0f + 0.45f * sin(elapsedSec * 0.72f) + 0.25f * cos(elapsedSec * 1.65f)
        val stormBoost = 1.0f + whiteoutIntensity * 1.35f
        val windX = when {
            isBlizzard -> 5.4f * gustWave * stormBoost
            isOutdoor -> 3.1f * gustWave * stormBoost
            else -> 0.28f
        }
        val windZ = when {
            isBlizzard -> 1.8f * sin(elapsedSec * 0.55f) * stormBoost
            isOutdoor -> 0.9f * cos(elapsedSec * 0.45f) * stormBoost
            else -> 0.15f
        }
        val fallMult = when {
            collapseShake > 0.1f -> 3.4f
            isBlizzard -> 1.65f * (1f + whiteoutIntensity * 0.65f)
            isOutdoor -> 1.20f * (1f + whiteoutIntensity * 0.55f)
            else -> 0.30f
        }

        var idx = 0
        for (i in 0 until count) {
            val layer = partLayer[i]
            if (layer == 2 && flareActive) {
                // Rising glowing crimson flare sparks swirling above the burning Emergency Flare!
                partY[i] += (2.4f + partVy[i] * 0.6f) * dt
                val angle = elapsedSec * 4.2f + partDrift[i]
                partX[i] += cos(angle) * 1.3f * dt
                partZ[i] += sin(angle) * 1.3f * dt
                if (partY[i] > flareY + 4.8f || partY[i] < flareY - 0.5f ||
                    abs(partX[i] - flareX) > 3.6f || abs(partZ[i] - flareZ) > 3.6f
                ) {
                    partX[i] = flareX + cos(partDrift[i] + elapsedSec * 3f) * 0.45f
                    partY[i] = flareY + 0.15f + (i % 5) * 0.12f
                    partZ[i] = flareZ + sin(partDrift[i] + elapsedSec * 3f) * 0.45f
                }
                particleFloats[idx++] = partX[i]
                particleFloats[idx++] = partY[i]
                particleFloats[idx++] = partZ[i]
                particleFloats[idx++] = 1.0f
                particleFloats[idx++] = 0.28f + (i % 4) * 0.14f
                particleFloats[idx++] = 0.18f
                particleFloats[idx++] = 0.92f
                particleFloats[idx++] = partSize[i] * 1.35f
                continue
            }

            // Swirling helical snow / cave frost drift
            val swirlAmp = if (isBlizzard) 1.65f else if (isOutdoor) 0.95f else 0.35f
            val layerSpeed = if (layer == 0) 1.35f else 0.85f
            partY[i] -= partVy[i] * fallMult * layerSpeed * dt
            partX[i] += (windX * layerSpeed + sin(elapsedSec * 1.8f + partDrift[i]) * swirlAmp) * dt
            partZ[i] += (windZ + cos(elapsedSec * 1.3f + partDrift[i]) * swirlAmp) * dt

            if (partY[i] < camY - 5.5f) partY[i] = camY + 9.5f
            if (partY[i] > camY + 10.5f) partY[i] = camY - 4.5f
            if (partX[i] < camX - 18f) partX[i] += 36f
            if (partX[i] > camX + 18f) partX[i] -= 36f
            if (partZ[i] < camZ - 18f) partZ[i] += 36f
            if (partZ[i] > camZ + 18f) partZ[i] -= 36f

            particleFloats[idx++] = partX[i]
            particleFloats[idx++] = partY[i]
            particleFloats[idx++] = partZ[i]
            if (collapseShake > 0.1f) {
                particleFloats[idx++] = 0.68f; particleFloats[idx++] = 0.72f; particleFloats[idx++] = 0.78f; particleFloats[idx++] = 0.84f
            } else if (isOutdoor) {
                val snowAlpha = if (isBlizzard) (if (layer == 0) 0.86f else 0.62f) else (if (layer == 0) 0.72f else 0.50f)
                particleFloats[idx++] = 0.92f; particleFloats[idx++] = 0.96f; particleFloats[idx++] = 1.0f; particleFloats[idx++] = snowAlpha
            } else {
                particleFloats[idx++] = 0.55f; particleFloats[idx++] = 0.84f; particleFloats[idx++] = 1.0f; particleFloats[idx++] = 0.36f
            }
            val sizeScale = when {
                isBlizzard && layer == 0 -> 1.42f
                isOutdoor -> 1.18f
                else -> 0.78f
            }
            particleFloats[idx++] = partSize[i] * sizeScale
        }

        particleBuffer.position(0)
        particleBuffer.put(particleFloats, 0, count * 8)
        particleBuffer.position(0)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        GLES20.glUseProgram(particleProgram)
        GLES20.glUniformMatrix4fv(pMVP, 1, false, vpMatrix, 0)
        GLES20.glUniform1f(pScale, surfaceHeight * 0.24f)

        val pStride = 8 * 4
        particleBuffer.position(0)
        GLES20.glEnableVertexAttribArray(pPos)
        GLES20.glVertexAttribPointer(pPos, 3, GLES20.GL_FLOAT, false, pStride, particleBuffer)

        particleBuffer.position(3)
        GLES20.glEnableVertexAttribArray(pColor)
        GLES20.glVertexAttribPointer(pColor, 4, GLES20.GL_FLOAT, false, pStride, particleBuffer)

        particleBuffer.position(7)
        GLES20.glEnableVertexAttribArray(pSize)
        GLES20.glVertexAttribPointer(pSize, 1, GLES20.GL_FLOAT, false, pStride, particleBuffer)

        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count)

        GLES20.glDisableVertexAttribArray(pPos)
        GLES20.glDisableVertexAttribArray(pColor)
        GLES20.glDisableVertexAttribArray(pSize)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawMesh(mesh: GlMesh, model: FloatArray) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)
        bindAndDrawRaw(mesh)
    }

    private fun bindAndDrawRaw(mesh: GlMesh) {
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, mesh.buffer)

        mesh.buffer.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, mesh.buffer)

        mesh.buffer.position(6)
        GLES20.glEnableVertexAttribArray(aColor)
        GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, STRIDE_BYTES, mesh.buffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNormal)
        GLES20.glDisableVertexAttribArray(aColor)
    }
}
