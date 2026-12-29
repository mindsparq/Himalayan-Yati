package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.AreaId
import com.example.game.CameraMode
import com.example.game.GameSettings
import com.example.game.InteractableKind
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
    val litCampfires: Set<String> = emptySet(),
    val collectedInteractables: Set<String> = emptySet(),
    val caveGateUnlocked: Boolean = false,
    val rescueSignalSent: Boolean = false,
    val collapseShake: Float = 0f,
    val waypointX: Float = 0f,
    val waypointY: Float = 15f,
    val waypointZ: Float = -46f,
    val showWaypoint: Boolean = true,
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

    // Particle system (max 400 particles)
    private val maxParticles = 400
    private val partX = FloatArray(maxParticles)
    private val partY = FloatArray(maxParticles)
    private val partZ = FloatArray(maxParticles)
    private val partVy = FloatArray(maxParticles)
    private val partDrift = FloatArray(maxParticles)
    private val partSize = FloatArray(maxParticles)
    private val particleFloats = FloatArray(maxParticles * 8)
    private val particleBuffer: FloatBuffer = ByteBuffer.allocateDirect(maxParticles * 8 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private var surfaceWidth = 1
    private var surfaceHeight = 1
    private var lastFov = -1f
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

        initParticles()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceWidth = width.coerceAtLeast(1)
        surfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
        lastFov = -1f
    }

    private fun initParticles() {
        val rng = Random(42)
        for (i in 0 until maxParticles) {
            partX[i] = (rng.nextFloat() - 0.5f) * 32f
            partY[i] = rng.nextFloat() * 14f
            partZ[i] = (rng.nextFloat() - 0.5f) * 32f
            partVy[i] = 1.4f + rng.nextFloat() * 2.6f
            partDrift[i] = rng.nextFloat() * 6.28f
            partSize[i] = 0.25f + rng.nextFloat() * 0.45f
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now
        elapsedSec += dt

        val state = frameStateRef.get()
        val settings = state.settings

        if (lastFov != settings.fieldOfView) {
            val aspect = surfaceWidth.toFloat() / surfaceHeight.toFloat()
            Matrix.perspectiveM(projMatrix, 0, settings.fieldOfView, aspect, 0.12f, 185f)
            lastFov = settings.fieldOfView
        }

        // Brighter, crisper atmospheric lighting so forward terrain, paths & landmarks are always clear!
        val isOutdoor = state.areaId.isOutdoor
        val fogR: Float; val fogG: Float; val fogB: Float; val fogDensity: Float
        val ambR: Float; val ambG: Float; val ambB: Float
        val dirR: Float; val dirG: Float; val dirB: Float

        when (state.areaId) {
            AreaId.HIMALAYAN_TRAIL -> {
                fogR = 0.20f; fogG = 0.30f; fogB = 0.45f; fogDensity = 0.014f
                ambR = 0.44f; ambG = 0.52f; ambB = 0.66f
                dirR = 0.72f; dirG = 0.82f; dirB = 0.96f
            }
            AreaId.SNOWSTORM_ZONE, AreaId.COLLAPSED_ENTRANCE -> {
                fogR = 0.20f; fogG = 0.29f; fogB = 0.42f; fogDensity = 0.022f
                ambR = 0.38f; ambG = 0.46f; ambB = 0.60f
                dirR = 0.62f; dirG = 0.72f; dirB = 0.88f
            }
            AreaId.ICE_TUNNEL -> {
                fogR = 0.05f; fogG = 0.10f; fogB = 0.17f; fogDensity = 0.028f
                ambR = 0.17f; ambG = 0.24f; ambB = 0.34f
                dirR = 0.20f; dirG = 0.30f; dirB = 0.44f
            }
            AreaId.ABANDONED_CAMP -> {
                fogR = 0.05f; fogG = 0.08f; fogB = 0.13f; fogDensity = 0.024f
                ambR = 0.16f; ambG = 0.20f; ambB = 0.28f
                dirR = 0.18f; dirG = 0.23f; dirB = 0.32f
            }
            AreaId.UNDERGROUND_LAKE -> {
                fogR = 0.05f; fogG = 0.13f; fogB = 0.22f; fogDensity = 0.020f
                ambR = 0.20f; ambG = 0.32f; ambB = 0.44f
                dirR = 0.22f; dirG = 0.38f; dirB = 0.52f
            }
            AreaId.ANCIENT_TEMPLE -> {
                fogR = 0.07f; fogG = 0.06f; fogB = 0.10f; fogDensity = 0.023f
                ambR = 0.20f; ambG = 0.18f; ambB = 0.24f
                dirR = 0.26f; dirG = 0.22f; dirB = 0.26f
            }
            AreaId.YETI_TERRITORY -> {
                fogR = 0.08f; fogG = 0.05f; fogB = 0.08f; fogDensity = 0.026f
                ambR = 0.18f; ambG = 0.15f; ambB = 0.20f
                dirR = 0.22f; dirG = 0.17f; dirB = 0.22f
            }
            AreaId.HIDDEN_EXIT -> {
                fogR = 0.15f; fogG = 0.24f; fogB = 0.38f; fogDensity = 0.013f
                ambR = 0.38f; ambG = 0.48f; ambB = 0.64f
                dirR = 0.68f; dirG = 0.80f; dirB = 0.96f
            }
        }

        GLES20.glClearColor(fogR, fogG, fogB, 1.0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Compute Camera Pose for all 3 Camera Modes (1st Person, 3rd Person Back, 3rd Person Face View!)
        val bobAmp = if (settings.headBobEnabled && state.cameraMode == CameraMode.FIRST_PERSON) 0.055f * state.moveSpeedRatio else 0f
        val shakeMag = if (settings.cameraShakeEnabled) {
            state.collapseShake * 0.22f + (state.fearLevel / 100f) * 0.022f
        } else 0f
        val shakeX = sin(elapsedSec * 31f) * shakeMag
        val shakeY = cos(elapsedSec * 27f) * shakeMag + sin(state.headBobPhase) * bobAmp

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
                // Behind & slightly above the hiker so you see their full walking body AND clear view ahead!
                val camDistBack = 3.8f
                val camLift = 2.45f - sin(state.pitchRad) * 1.1f
                eyeX = state.playerX - sinYaw * camDistBack + shakeX
                eyeY = state.playerY + camLift.coerceIn(1.5f, 3.8f) + shakeY
                eyeZ = state.playerZ + cosYaw * camDistBack
                lookX = state.playerX + sinYaw * 6.0f
                lookY = state.playerY + 1.45f + sin(state.pitchRad) * 4.5f
                lookZ = state.playerZ - cosYaw * 6.0f
                flashDirX = fwdX; flashDirY = fwdY; flashDirZ = fwdZ
            }
            CameraMode.THIRD_PERSON_FACE -> {
                // Front-facing cinematic camera showing the hiker's FACE & walking motion directly!
                val camDistFront = 3.1f
                eyeX = state.playerX + sinYaw * camDistFront + shakeX
                eyeY = state.playerY + 1.85f + shakeY
                eyeZ = state.playerZ - cosYaw * camDistFront
                lookX = state.playerX
                lookY = state.playerY + (if (state.isCrouching) 1.05f else 1.42f)
                lookZ = state.playerZ
                // Keep flashlight illuminating ahead & softly lighting the face
                flashDirX = -sinYaw; flashDirY = -0.15f; flashDirZ = cosYaw
            }
        }

        // Smooth camera transitions (instant snap in First-Person for crisp aiming, buttery lerp in 3rd-person & mode switches!)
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

        // Smooth hiker stride & crouch blending
        val animAlpha = (1f - exp(-10f * dt)).coerceIn(0f, 1f)
        smoothMoveRatio += (state.moveSpeedRatio - smoothMoveRatio) * animAlpha
        smoothCrouch += ((if (state.isCrouching) 1f else 0f) - smoothCrouch) * animAlpha

        val upX = sin(state.rollRad)
        val upY = cos(state.rollRad)

        Matrix.setLookAtM(viewMatrix, 0, smoothEyeX, smoothEyeY, smoothEyeZ, smoothLookX, smoothLookY, smoothLookZ, upX, upY, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Populate 6 dynamic point lights (including active waypoint glow!)
        val fireFlicker = 0.88f + 0.12f * sin(elapsedSec * 14.5f) * cos(elapsedSec * 7.3f)
        setPointLight(0, 0f, 1.4f, -112f, 1.55f * fireFlicker, 0.76f * fireFlicker, 0.24f, if ("campfire_abandoned" in state.litCampfires) 24f else 0f)
        setPointLight(1, 0f, 1.4f, -178f, 1.55f * fireFlicker, 0.76f * fireFlicker, 0.24f, if ("campfire_temple" in state.litCampfires) 24f else 0f)
        setPointLight(2, 13f, 2.2f, -152f, 0.30f, 0.88f, 1.25f, 28f)
        setPointLight(3, 15.5f, 3.8f, -191f, 1.20f, 0.50f, 0.18f, 22f)
        setPointLight(4, -23.5f, 2.2f, -189f, 0.38f, 0.95f, 1.20f, 18f)
        // Light 5: Active Waypoint Beacon warm-cyan guide light (so destination visibly glows in the distance!)
        setPointLight(5, state.waypointX, state.waypointY + 2.5f, state.waypointZ, 0.65f, 0.92f, 1.25f, if (state.showWaypoint) 20f else 0f)

        GLES20.glUseProgram(worldProgram)
        GLES20.glUniform3f(uCamPos, eyeX, eyeY, eyeZ)
        GLES20.glUniform3f(uCamDir, flashDirX, flashDirY, flashDirZ)
        GLES20.glUniform3f(uAmbient, ambR, ambG, ambB)
        GLES20.glUniform3f(uDirLightDir, 0.35f, 0.85f, 0.45f)
        GLES20.glUniform3f(uDirLightColor, dirR, dirG, dirB)
        GLES20.glUniform1f(uFlashOn, if (state.flashlightOn && state.hasFlashlight) 1f else 0f)
        GLES20.glUniform1f(uFlashIntensity, state.flashlightIntensity)
        GLES20.glUniform3fv(uPointPos, 6, pointPosArr, 0)
        GLES20.glUniform3fv(uPointColor, 6, pointColorArr, 0)
        GLES20.glUniform1fv(uPointRadius, 6, pointRadiusArr, 0)
        GLES20.glUniform3f(uFogColor, fogR, fogG, fogB)
        val qualityFogScale = 64f / settings.graphicsQuality.fogDistance
        GLES20.glUniform1f(uFogDensity, fogDensity * qualityFogScale)
        GLES20.glUniform1f(uBrightness, settings.brightness)
        GLES20.glUniform1f(uDetailEnabled, if (settings.textureDetailHigh && settings.graphicsQuality.detailLevel >= 1) 1f else 0f)
        GLES20.glUniform1f(uTime, elapsedSec)

        // 1. Draw static Himalayan & cave world
        drawMesh(worldMesh, identityMatrix)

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

        // 4. Draw uncollected world pickups / notes with bobbing glowing beacon
        val bobY = sin(elapsedSec * 2.8f) * 0.10f
        val spinDeg = (elapsedSec * 56f) % 360f
        for (item in WorldData.interactables) {
            if (item.id in state.collectedInteractables) continue
            if (item.kind == InteractableKind.PICKUP_ITEM || item.kind == InteractableKind.READ_NOTE || item.kind == InteractableKind.SECRET_ALTAR) {
                val distSq = (item.x - state.playerX) * (item.x - state.playerX) + (item.z - state.playerZ) * (item.z - state.playerZ)
                if (distSq > 85f * 85f) continue
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, item.x, item.y + bobY, item.z)
                Matrix.rotateM(modelMatrix, 0, spinDeg, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 1.25f, 1.25f, 1.25f)
                drawMesh(pickupMesh, modelMatrix)
            }
        }

        // 5. Draw 3D Objective Waypoint Beacon & Glowing Ground Breadcrumb Trail!
        if (state.showWaypoint) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, state.waypointX, state.waypointY + bobY * 1.8f, state.waypointZ)
            Matrix.rotateM(modelMatrix, 0, spinDeg, 0f, 1f, 0f)
            drawMesh(waypointMesh, modelMatrix)

            drawGlowingGroundTrail(state)
        }

        // 6. Draw Articulated 3D Hiker Character (visible in Back View & Face View!)
        if (state.cameraMode != CameraMode.FIRST_PERSON) {
            drawArticulatedHiker(state)
        }

        // 7. Draw Articulated Procedurally-Animated 3D Yeti!
        if (state.yetiPose.visible) {
            drawArticulatedYeti(state.yetiPose)
        }

        // 8. Draw Snowstorm / Cave Frost Particles
        drawParticles(dt, eyeX, eyeY, eyeZ, isOutdoor, state.collapseShake, settings.graphicsQuality.particleCount)

        // 9. Draw First-Person 3D Gloved Hand & Flashlight ViewModel (only in First-Person mode)
        if (state.cameraMode == CameraMode.FIRST_PERSON && state.hasFlashlight) {
            drawFirstPersonFlashlight(state)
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

        // Root at hip height (0.78m above ground)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, state.playerX, state.playerY + 0.78f - crouchDrop + strideBounce, state.playerZ)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)

        // Left Leg
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, -0.15f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, walkSwing, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        drawMesh(hikerLeg, tempMatrix)

        // Right Leg
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0.15f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, -walkSwing, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        drawMesh(hikerLeg, tempMatrix)

        // Torso + Backpack with natural walking twist & breathing
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 0.34f + idleBreath, 0f)
        Matrix.rotateM(partMatrix, 0, crouchLean, 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, torsoTwist, 0f, 1f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        val torsoWorld = tempMatrix.copyOf()
        drawMesh(hikerTorso, torsoWorld)

        // Head with visible Face + LED Headlamp (subtle breathing & look pitch)
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 0.54f, 0f)
        Matrix.rotateM(partMatrix, 0, (state.pitchRad * 24f).coerceIn(-18f, 18f), 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, -torsoTwist * 0.6f + sin(elapsedSec * 1.3f) * 3.5f, 0f, 1f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        val headWorld = tempMatrix.copyOf()
        drawMesh(hikerHead, headWorld)

        // Subtle animated cold mountain breath frost puff drifting from hiker's mouth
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

        // Left Arm swinging opposite to left leg
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, -0.35f, 0.36f, 0f)
        Matrix.rotateM(partMatrix, 0, -walkSwing * 0.85f, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        drawMesh(hikerLeftArm, tempMatrix)

        // Right Arm holding Flashlight forward if light is ON, otherwise swinging naturally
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
        val isMoving = pose.state == YetiState.PATROLLING || pose.state == YetiState.STALKING ||
            pose.state == YetiState.CHASING || pose.state == YetiState.INVESTIGATING ||
            pose.state == YetiState.SEARCHING || pose.state == YetiState.RETREATING ||
            pose.state == YetiState.RETURNING

        val strideAmp = when (pose.state) {
            YetiState.CHASING -> 38f
            YetiState.STALKING -> 18f
            else -> if (isMoving) 24f else 2f
        }
        val legSwing = sin(pose.walkCycle) * strideAmp
        val armSwing = -sin(pose.walkCycle) * (strideAmp * 0.9f)
        val breathLift = sin(pose.breathCycle) * 0.06f
        val bodyHunch = when (pose.state) {
            YetiState.CHASING -> 16f
            YetiState.STALKING -> 22f
            else -> 10f - pose.roarAmount * 18f
        }
        val yawDeg = -(pose.yawRad * 180f / PI.toFloat())

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pose.x, pose.y + 1.32f + abs(sin(pose.walkCycle)) * 0.08f, pose.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)

        // Left Leg
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, -0.36f, -0.05f, 0f)
        Matrix.rotateM(partMatrix, 0, legSwing, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        drawMesh(yetiLeg, tempMatrix)

        // Right Leg
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0.36f, -0.05f, 0f)
        Matrix.rotateM(partMatrix, 0, -legSwing, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        drawMesh(yetiLeg, tempMatrix)

        // Upper Torso
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 0.68f + breathLift, 0f)
        Matrix.rotateM(partMatrix, 0, bodyHunch, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, modelMatrix, 0, partMatrix, 0)
        val torsoWorld = tempMatrix.copyOf()
        drawMesh(yetiTorso, torsoWorld)

        // Head
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0f, 0.96f, -0.14f)
        Matrix.rotateM(partMatrix, 0, pose.headYawOffset * 57.3f, 0f, 1f, 0f)
        Matrix.rotateM(partMatrix, 0, -pose.roarAmount * 28f + pose.sniffAmount * 14f, 1f, 0f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        drawMesh(yetiHead, tempMatrix)

        // Left Arm
        val roarRaise = pose.roarAmount * 65f
        val swipePitch = pose.attackSwipe * 110f
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, -0.92f, 0.62f, 0f)
        Matrix.rotateM(partMatrix, 0, armSwing + roarRaise + swipePitch, 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, -10f - pose.roarAmount * 36f, 0f, 0f, 1f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        drawMesh(yetiArm, tempMatrix)

        // Right Arm
        Matrix.setIdentityM(partMatrix, 0)
        Matrix.translateM(partMatrix, 0, 0.92f, 0.62f, 0f)
        Matrix.rotateM(partMatrix, 0, -armSwing + roarRaise + swipePitch * 0.7f, 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, 10f + pose.roarAmount * 36f, 0f, 0f, 1f)
        Matrix.multiplyMM(tempMatrix, 0, torsoWorld, 0, partMatrix, 0)
        drawMesh(yetiArm, tempMatrix)
    }

    private fun drawFirstPersonFlashlight(state: RenderFrameState) {
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(worldProgram)
        val swayX = cos(state.headBobPhase * 0.5f) * 0.018f * state.moveSpeedRatio
        val swayY = sin(state.headBobPhase) * 0.020f * state.moveSpeedRatio

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.30f + swayX, -0.26f + swayY, -0.52f)
        Matrix.rotateM(modelMatrix, 0, -8f, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, 4f, 1f, 0f, 0f)

        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniform3f(uCamPos, 0f, 0f, 0f)
        GLES20.glUniform3f(uCamDir, 0f, 0f, -1f)
        GLES20.glUniform3f(uAmbient, 0.42f, 0.46f, 0.54f)
        GLES20.glUniform1f(uFogDensity, 0.0f)

        bindAndDrawRaw(fpFlashlight)
    }

    private fun drawParticles(
        dt: Float,
        camX: Float,
        camY: Float,
        camZ: Float,
        isOutdoor: Boolean,
        collapseShake: Float,
        activeCount: Int
    ) {
        val count = activeCount.coerceIn(40, maxParticles)
        val windX = if (isOutdoor) 2.8f else 0.25f
        val fallMult = if (collapseShake > 0.1f) 3.2f else if (isOutdoor) 1.2f else 0.35f

        var idx = 0
        for (i in 0 until count) {
            partY[i] -= partVy[i] * fallMult * dt
            partX[i] += (windX + sin(elapsedSec + partDrift[i]) * 0.5f) * dt
            partZ[i] += cos(elapsedSec * 0.7f + partDrift[i]) * 0.4f * dt

            if (partY[i] < camY - 5f) partY[i] = camY + 9f
            if (partY[i] > camY + 10f) partY[i] = camY - 4f
            if (partX[i] < camX - 16f) partX[i] += 32f
            if (partX[i] > camX + 16f) partX[i] -= 32f
            if (partZ[i] < camZ - 16f) partZ[i] += 32f
            if (partZ[i] > camZ + 16f) partZ[i] -= 32f

            particleFloats[idx++] = partX[i]
            particleFloats[idx++] = partY[i]
            particleFloats[idx++] = partZ[i]
            if (collapseShake > 0.1f) {
                particleFloats[idx++] = 0.62f; particleFloats[idx++] = 0.65f; particleFloats[idx++] = 0.70f; particleFloats[idx++] = 0.82f
            } else if (isOutdoor) {
                particleFloats[idx++] = 0.90f; particleFloats[idx++] = 0.95f; particleFloats[idx++] = 1.0f; particleFloats[idx++] = 0.65f
            } else {
                particleFloats[idx++] = 0.58f; particleFloats[idx++] = 0.80f; particleFloats[idx++] = 0.95f; particleFloats[idx++] = 0.32f
            }
            particleFloats[idx++] = partSize[i] * (if (isOutdoor) 1.15f else 0.75f)
        }

        particleBuffer.position(0)
        particleBuffer.put(particleFloats, 0, count * 8)
        particleBuffer.position(0)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)

        GLES20.glUseProgram(particleProgram)
        GLES20.glUniformMatrix4fv(pMVP, 1, false, vpMatrix, 0)
        GLES20.glUniform1f(pScale, surfaceHeight * 0.22f)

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
