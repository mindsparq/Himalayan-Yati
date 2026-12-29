package com.example.game

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class SoundStimulus(
    val x: Float,
    val z: Float,
    val loudnessRadius: Float,
    val priority: Int = 1 // 2 = distraction rock impact / radio beacon
)

data class YetiPoseSnapshot(
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,
    val state: YetiState,
    val walkCycle: Float,
    val breathCycle: Float,
    val roarAmount: Float,
    val attackSwipe: Float,
    val sniffAmount: Float,
    val headYawOffset: Float,
    val visible: Boolean
)

class YetiAI {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = -124f
    var yawRad: Float = 0f
    var state: YetiState = YetiState.SLEEPING
    var visible: Boolean = false

    private var waypointIndex = 0
    private var stateTimer = 0f
    private var attackCooldown = 0f
    private var roarCooldown = 0f
    private var walkCycle = 0f
    private var breathCycle = 0f
    private var roarAmount = 0f
    private var attackSwipe = 0f
    private var sniffAmount = 0f
    private var headYawOffset = 0f

    private var lastKnownPlayerX = 0f
    private var lastKnownPlayerZ = -120f
    private var investigateX = 0f
    private var investigateZ = -120f
    private var searchAngle = 0f

    // Scripted sighting events (Early Outdoor Trail & Mission 4 Cave Tunnel)
    private var scriptedEncounterTimer = 0f
    private var inScriptedSighting = false
    private var inEarlyTrailSighting = false

    // Pending audio & gameplay events emitted each tick
    var justRoared: Boolean = false
        private set
    var justGrowled: Boolean = false
        private set
    var justStepped: Boolean = false
        private set
    var dealDamageAmount: Float = 0f
        private set
    var isTrackingFootprints: Boolean = false
        private set
    private var stepAccum = 0f
    private var trackTargetX = 0f
    private var trackTargetZ = -120f
    private var trackRefreshCooldown = 0f

    fun reset() {
        x = 0f
        y = 0f
        z = -124f
        yawRad = 0f
        state = YetiState.SLEEPING
        visible = false
        waypointIndex = 0
        stateTimer = 0f
        attackCooldown = 0f
        roarCooldown = 0f
        walkCycle = 0f
        breathCycle = 0f
        roarAmount = 0f
        attackSwipe = 0f
        sniffAmount = 0f
        headYawOffset = 0f
        inScriptedSighting = false
        inEarlyTrailSighting = false
        scriptedEncounterTimer = 0f
        isTrackingFootprints = false
        trackRefreshCooldown = 0f
        clearFrameEvents()
    }

    fun restore(rx: Float, rz: Float, rState: YetiState) {
        x = rx
        y = 0f
        z = rz
        state = rState
        visible = rState != YetiState.SLEEPING
        inScriptedSighting = false
        inEarlyTrailSighting = false
        clearFrameEvents()
    }

    fun triggerEarlyTrailSighting() {
        // Towering Yeti appears ahead on the snowstorm pass, roars, crosses the ridge, and vanishes into the cave mouth!
        x = 6.0f
        y = 15.2f
        z = -28.0f
        yawRad = (-Math.PI / 2.0).toFloat()
        state = YetiState.STALKING
        visible = true
        inEarlyTrailSighting = true
        inScriptedSighting = false
        scriptedEncounterTimer = 5.4f
        roarAmount = 1.0f
        justRoared = true
    }

    fun triggerFirstSighting() {
        // Appears silhouetted across the cavern mouth at Z = -103, slowly stalks sideways and vanishes
        x = -5.5f
        y = 0f
        z = -103f
        yawRad = (Math.PI / 2.0).toFloat()
        state = YetiState.STALKING
        visible = true
        inScriptedSighting = true
        scriptedEncounterTimer = 6.5f
        justRoared = true
    }

    fun activateHunting() {
        if (state == YetiState.SLEEPING) {
            visible = true
            x = 8f
            y = 0f
            z = -126f
            state = YetiState.PATROLLING
            waypointIndex = 1
        }
    }

    fun triggerFinalChase(playerX: Float, playerZ: Float) {
        visible = true
        inScriptedSighting = false
        // Spawn behind the player at a fair dramatic distance (not right on top!)
        x = playerX.coerceIn(-6f, 6f)
        y = 0f
        z = (playerZ + 18f).coerceAtMost(-236f)
        lastKnownPlayerX = playerX
        lastKnownPlayerZ = playerZ
        state = YetiState.CHASING
        roarAmount = 1.0f
        justRoared = true
    }

    fun stunByFlare(flareX: Float, flareZ: Float): Boolean {
        if (!visible || state == YetiState.SLEEPING || inEarlyTrailSighting) return false
        val dist = WorldData.dist2D(x, z, flareX, flareZ)
        if (dist <= 24f) {
            inScriptedSighting = false
            state = YetiState.STUNNED
            stateTimer = 6.0f
            attackSwipe = 0f
            roarAmount = 1.0f
            justRoared = true
            headYawOffset = 0f
            return true
        } else if (dist <= 32f && (state == YetiState.CHASING || state == YetiState.STALKING)) {
            state = YetiState.RETREATING
            stateTimer = 4.0f
            justGrowled = true
        }
        return false
    }

    fun parryWithIceAxe(playerX: Float, playerZ: Float): Boolean {
        if (!visible || state == YetiState.SLEEPING || inEarlyTrailSighting) return false
        val dist = WorldData.dist2D(x, z, playerX, playerZ)
        if (dist <= 5.8f) {
            inScriptedSighting = false
            // Shove the ambushing Yeti back & stagger it so the climber can escape!
            val awayX = x - playerX
            val awayZ = z - playerZ
            val len = sqrt(awayX * awayX + awayZ * awayZ).coerceAtLeast(0.01f)
            val pushX = (x + (awayX / len) * 3.4f).coerceIn(-16f, 16f)
            val pushZ = (z + (awayZ / len) * 3.4f).coerceIn(-248f, -98f)
            val resolved = WorldData.resolveMovement(x, 0f, z, pushX, pushZ, gateUnlocked = false, cliffClimbed = false)
            x = resolved.x
            z = resolved.z
            state = YetiState.STUNNED
            stateTimer = 3.8f
            attackSwipe = 0f
            dealDamageAmount = 0f
            attackCooldown = 2.6f
            roarAmount = 1.0f
            justRoared = true
            headYawOffset = 0f
            return true
        }
        return false
    }

    fun notifySound(stimulus: SoundStimulus, difficulty: Difficulty) {
        if (state == YetiState.SLEEPING || state == YetiState.STUNNED || inScriptedSighting || inEarlyTrailSighting) return
        val dist = WorldData.dist2D(x, z, stimulus.x, stimulus.z)
        val effectiveRadius = stimulus.loudnessRadius * difficulty.detectionMult
        if (dist <= effectiveRadius) {
            if (stimulus.priority >= 2 || (state != YetiState.CHASING && state != YetiState.ATTACKING)) {
                investigateX = stimulus.x
                investigateZ = stimulus.z
                if (stimulus.priority >= 2 && state == YetiState.CHASING && dist < 24f) {
                    // Distraction stone diverts Yeti briefly!
                    state = YetiState.INVESTIGATING
                    stateTimer = 6.5f
                    justGrowled = true
                } else if (state == YetiState.PATROLLING || state == YetiState.IDLE || state == YetiState.RETURNING) {
                    state = YetiState.INVESTIGATING
                    stateTimer = 7.5f
                    justGrowled = true
                }
            }
        }
    }

    private fun clearFrameEvents() {
        justRoared = false
        justGrowled = false
        justStepped = false
        dealDamageAmount = 0f
    }

    fun update(
        dt: Float,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        playerCrouching: Boolean,
        playerHiding: Boolean,
        playerFlashlightOn: Boolean,
        playerNearFire: Boolean,
        hasGuardianTablet: Boolean,
        difficulty: Difficulty,
        playerFootprints: List<SnowFootprint> = emptyList()
    ) {
        clearFrameEvents()
        breathCycle += dt * (if (state == YetiState.CHASING) 3.4f else 1.4f)
        if (attackCooldown > 0f) attackCooldown -= dt
        if (roarCooldown > 0f) roarCooldown -= dt
        if (trackRefreshCooldown > 0f) trackRefreshCooldown -= dt
        if (roarAmount > 0f) roarAmount = (roarAmount - dt * 0.85f).coerceAtLeast(0f)
        if (attackSwipe > 0f) attackSwipe = (attackSwipe - dt * 2.4f).coerceAtLeast(0f)

        if (state == YetiState.SLEEPING) {
            isTrackingFootprints = false
            return
        }

        // Handle Early Outdoor Trail Yeti Sighting (stalks dramatically across snowy pass & vanishes into cave mouth)
        if (inEarlyTrailSighting) {
            scriptedEncounterTimer -= dt
            val step = 3.2f * dt
            x = (x - step).coerceAtLeast(-9.5f)
            z = (z - step * 0.45f).coerceAtLeast(-37f)
            y = 15.2f
            yawRad = -1.95f
            walkCycle += dt * 5.8f
            headYawOffset = sin(breathCycle * 1.2f) * 0.45f
            stepAccum += step
            if (stepAccum >= 2.2f) {
                stepAccum = 0f
                justStepped = true
            }
            if (scriptedEncounterTimer <= 0f) {
                inEarlyTrailSighting = false
                visible = false
                state = YetiState.SLEEPING
                x = 0f
                y = 0f
                z = -124f
            }
            return
        }

        // Handle scripted Mission 4 sighting cleanly
        if (inScriptedSighting) {
            scriptedEncounterTimer -= dt
            moveToward(11f, -106f, 2.3f, dt)
            headYawOffset = sin(breathCycle * 0.8f) * 0.35f
            if (scriptedEncounterTimer <= 0f) {
                inScriptedSighting = false
                // Move deeper into Area 5/6 to begin real patrolling
                x = 10f
                z = -126f
                state = YetiState.PATROLLING
                waypointIndex = 2
            }
            return
        }

        // Player is outdoors on upper ridge (Area 1-3) or climbed upper Area 9 cliff
        val playerUnderground = playerY < 3.5f && playerZ < -54f
        if (!playerUnderground) {
            if (state == YetiState.CHASING || state == YetiState.STALKING) {
                state = YetiState.RETURNING
            }
        }

        val distToPlayer = WorldData.dist2D(x, z, playerX, playerZ)
        val canSeePlayer = if (playerUnderground) {
            evaluateVision(
                playerX, playerZ, distToPlayer,
                playerCrouching, playerHiding, playerFlashlightOn, difficulty
            )
        } else {
            false
        }

        // If player holds the Ancient Guardian Tablet AND turns off flashlight and crouches calmly, Yeti respects the relic and retreats!
        if (hasGuardianTablet && !playerFlashlightOn && playerCrouching && distToPlayer < 16f &&
            state != YetiState.RETREATING && state != YetiState.STUNNED
        ) {
            state = YetiState.RETREATING
            stateTimer = 7.0f
            justGrowled = true
        }

        // Scan for fresh underground player footprints so the Yeti can sniff and stalk your trail through dark caves!
        val canPickUpTracks = playerUnderground &&
            state != YetiState.CHASING &&
            state != YetiState.ATTACKING &&
            state != YetiState.STUNNED &&
            state != YetiState.RETREATING &&
            playerFootprints.isNotEmpty()

        if (canPickUpTracks && trackRefreshCooldown <= 0f) {
            val sniffRadius = 15.5f * difficulty.detectionMult
            var matchedIndex = -1
            for (idx in playerFootprints.indices.reversed()) {
                val fp = playerFootprints[idx]
                if (fp.y >= 3.5f || fp.z > -56f || fp.snowFill > 0.78f) continue
                val d = WorldData.dist2D(x, z, fp.x, fp.z)
                if (d <= sniffRadius) {
                    matchedIndex = idx
                    break
                }
            }
            if (matchedIndex >= 0) {
                // Follow 2–3 prints ahead along the fresh trail toward the climber
                val leadIdx = (matchedIndex + 3).coerceAtMost(playerFootprints.lastIndex)
                val leadFp = playerFootprints[leadIdx]
                if (leadFp.y < 3.5f && leadFp.z < -56f) {
                    trackTargetX = leadFp.x
                    trackTargetZ = leadFp.z
                    if (!isTrackingFootprints && (state == YetiState.PATROLLING || state == YetiState.IDLE || state == YetiState.RETURNING || state == YetiState.SEARCHING)) {
                        isTrackingFootprints = true
                        state = YetiState.STALKING
                        stateTimer = 8.5f
                        justGrowled = true
                    } else if (state == YetiState.STALKING) {
                        isTrackingFootprints = true
                        stateTimer = maxOf(stateTimer, 6.5f)
                    }
                    trackRefreshCooldown = 0.75f
                }
            }
        }

        when (state) {
            YetiState.IDLE -> {
                isTrackingFootprints = false
                stateTimer -= dt
                sniffAmount = 0.65f
                headYawOffset = sin(breathCycle * 1.1f) * 0.55f
                if (canSeePlayer) {
                    enterChase(playerX, playerZ)
                } else if (stateTimer <= 0f) {
                    state = YetiState.PATROLLING
                }
            }

            YetiState.PATROLLING -> {
                isTrackingFootprints = false
                sniffAmount = 0.15f
                headYawOffset = sin(walkCycle * 0.5f) * 0.2f
                if (canSeePlayer) {
                    if (distToPlayer > 14f && !playerFlashlightOn) {
                        lastKnownPlayerX = playerX
                        lastKnownPlayerZ = playerZ
                        state = YetiState.STALKING
                        stateTimer = 5.5f
                    } else {
                        enterChase(playerX, playerZ)
                    }
                } else {
                    val wp = WorldData.yetiPatrolWaypoints[waypointIndex]
                    val arrived = moveToward(wp.x, wp.z, 2.35f * difficulty.speedMult, dt)
                    if (arrived) {
                        waypointIndex = (waypointIndex + 1) % WorldData.yetiPatrolWaypoints.size
                        state = YetiState.IDLE
                        stateTimer = 2.4f
                    }
                }
            }

            YetiState.INVESTIGATING -> {
                sniffAmount = 0.5f
                headYawOffset = sin(breathCycle * 1.4f) * 0.4f
                stateTimer -= dt
                if (canSeePlayer) {
                    enterChase(playerX, playerZ)
                } else {
                    val arrived = moveToward(investigateX, investigateZ, 3.1f * difficulty.speedMult, dt)
                    if (arrived || stateTimer <= 0f) {
                        state = YetiState.SEARCHING
                        stateTimer = 6.5f
                        searchAngle = yawRad
                    }
                }
            }

            YetiState.SEARCHING -> {
                sniffAmount = 0.85f
                stateTimer -= dt
                searchAngle += dt * 1.3f
                headYawOffset = sin(searchAngle) * 0.7f
                // Pace slowly around last known position
                val sx = investigateX + cos(searchAngle * 0.6f) * 3.5f
                val sz = investigateZ + sin(searchAngle * 0.6f) * 3.5f
                moveToward(sx, sz, 1.8f, dt)

                if (canSeePlayer) {
                    enterChase(playerX, playerZ)
                } else if (stateTimer <= 0f) {
                    isTrackingFootprints = false
                    state = YetiState.RETURNING
                }
            }

            YetiState.STALKING -> {
                sniffAmount = if (isTrackingFootprints) 0.92f else 0.42f
                headYawOffset = sin(breathCycle * 1.5f) * (if (isTrackingFootprints) 0.55f else 0.25f)
                stateTimer -= dt
                // When following footprints in dark caves, track the trail target until closing within ambush range!
                val goalX = if (isTrackingFootprints && distToPlayer > 9.5f) trackTargetX else playerX
                val goalZ = if (isTrackingFootprints && distToPlayer > 9.5f) trackTargetZ else playerZ
                lastKnownPlayerX = goalX
                lastKnownPlayerZ = goalZ
                val stalkSpeed = (if (isTrackingFootprints) 2.85f else 2.60f) * difficulty.speedMult
                val reachedPrint = moveToward(goalX, goalZ, stalkSpeed, dt)
                if (canSeePlayer && (distToPlayer < 12.5f || playerFlashlightOn)) {
                    enterChase(playerX, playerZ)
                } else if (distToPlayer < 7.0f && !playerHiding) {
                    enterChase(playerX, playerZ)
                } else if (reachedPrint && isTrackingFootprints && distToPlayer > 12f) {
                    // Pause to sniff for next print if trail ended or was snow-buried
                    investigateX = goalX
                    investigateZ = goalZ
                    state = YetiState.SEARCHING
                    stateTimer = 5.5f
                } else if (!canSeePlayer && stateTimer <= 0f) {
                    isTrackingFootprints = false
                    investigateX = lastKnownPlayerX
                    investigateZ = lastKnownPlayerZ
                    state = YetiState.SEARCHING
                    stateTimer = 5.5f
                }
            }

            YetiState.CHASING -> {
                sniffAmount = 0f
                headYawOffset = 0f
                if (canSeePlayer) {
                    lastKnownPlayerX = playerX
                    lastKnownPlayerZ = playerZ
                    stateTimer = 5.5f
                } else {
                    stateTimer -= dt
                }

                // Lit campfire deters Yeti slightly when player stands right next to warm fire & doesn't sprint into it
                if (playerNearFire && distToPlayer < 5.5f && distToPlayer > 2.8f) {
                    state = YetiState.RETREATING
                    stateTimer = 4.5f
                    justRoared = true
                    return
                }

                if (distToPlayer <= 2.35f && playerUnderground) {
                    state = YetiState.ATTACKING
                    attackSwipe = 1.0f
                    if (attackCooldown <= 0f) {
                        dealDamageAmount = 26f * difficulty.damageMult
                        attackCooldown = 1.65f
                        justRoared = true
                    }
                } else {
                    val chaseSpeed = 4.45f * difficulty.speedMult
                    val arrived = moveToward(lastKnownPlayerX, lastKnownPlayerZ, chaseSpeed, dt)
                    if (!canSeePlayer && (arrived || stateTimer <= 0f)) {
                        investigateX = lastKnownPlayerX
                        investigateZ = lastKnownPlayerZ
                        state = YetiState.SEARCHING
                        stateTimer = 6.5f
                    }
                }
            }

            YetiState.ATTACKING -> {
                if (attackSwipe <= 0.1f) {
                    if (distToPlayer <= 2.6f && playerUnderground && attackCooldown <= 0f) {
                        attackSwipe = 1.0f
                        dealDamageAmount = 26f * difficulty.damageMult
                        attackCooldown = 1.65f
                        justRoared = true
                    } else {
                        state = YetiState.CHASING
                    }
                }
            }

            YetiState.RETREATING -> {
                isTrackingFootprints = false
                stateTimer -= dt
                val awayX = (x - playerX)
                val awayZ = (z - playerZ)
                val len = sqrt(awayX * awayX + awayZ * awayZ).coerceAtLeast(0.01f)
                val tx = (x + (awayX / len) * 14f).coerceIn(-14f, 14f)
                val tz = (z + (awayZ / len) * 14f).coerceIn(-244f, -104f)
                moveToward(tx, tz, 3.6f, dt)
                if (stateTimer <= 0f) {
                    state = YetiState.PATROLLING
                }
            }

            YetiState.RETURNING -> {
                isTrackingFootprints = false
                val wp = WorldData.yetiPatrolWaypoints[waypointIndex]
                val arrived = moveToward(wp.x, wp.z, 2.5f, dt)
                if (canSeePlayer) {
                    enterChase(playerX, playerZ)
                } else if (arrived) {
                    state = YetiState.PATROLLING
                }
            }

            YetiState.STUNNED -> {
                isTrackingFootprints = false
                stateTimer -= dt
                sniffAmount = 0f
                headYawOffset = sin(breathCycle * 6.5f) * 0.72f
                if (stateTimer <= 0f) {
                    state = YetiState.RETREATING
                    stateTimer = 4.5f
                }
            }

            YetiState.SLEEPING -> Unit
        }
    }

    private fun enterChase(px: Float, pz: Float) {
        lastKnownPlayerX = px
        lastKnownPlayerZ = pz
        if (state != YetiState.CHASING) {
            state = YetiState.CHASING
            stateTimer = 6.0f
            if (roarCooldown <= 0f) {
                roarAmount = 1.0f
                justRoared = true
                roarCooldown = 8.0f
            }
        }
    }

    private fun evaluateVision(
        playerX: Float,
        playerZ: Float,
        dist: Float,
        crouching: Boolean,
        hiding: Boolean,
        flashlightOn: Boolean,
        difficulty: Difficulty
    ): Boolean {
        // Hidden in alcove with flashlight OFF -> invisible beyond 3.5m!
        if (hiding && !flashlightOn && dist > 3.6f) return false

        var range = 14f * difficulty.detectionMult
        if (flashlightOn) range *= 1.85f
        if (crouching) range *= 0.65f
        if (hiding) range *= 0.55f

        if (dist > range) return false

        // Field of view check (140 deg cone, or 360 deg if super close < 4.5m)
        if (dist > 4.5f) {
            val toPlayerAngle = atan2((playerX - x), -(playerZ - z))
            var diff = toPlayerAngle - yawRad
            while (diff > Math.PI) diff -= (2 * Math.PI).toFloat()
            while (diff < -Math.PI) diff += (2 * Math.PI).toFloat()
            if (kotlin.math.abs(diff) > 1.25f) return false
        }

        return WorldData.hasLineOfSight(x, z, playerX, playerZ)
    }

    private fun moveToward(tx: Float, tz: Float, speed: Float, dt: Float): Boolean {
        val dx = tx - x
        val dz = tz - z
        val dist = sqrt(dx * dx + dz * dz)
        if (dist < 0.7f) return true

        val dirX = dx / dist
        val dirZ = dz / dist
        val step = (speed * dt).coerceAtMost(dist)

        val nx = (x + dirX * step).coerceIn(-16f, 16f)
        val nz = (z + dirZ * step).coerceIn(-248f, -98f)
        // Simple obstacle avoidance nudge
        val resolved = WorldData.resolveMovement(x, 0f, z, nx, nz, gateUnlocked = false, cliffClimbed = false)
        x = resolved.x
        z = resolved.z
        y = resolved.y

        val targetYaw = atan2(dirX, -dirZ)
        var diff = targetYaw - yawRad
        while (diff > Math.PI) diff -= (2 * Math.PI).toFloat()
        while (diff < -Math.PI) diff += (2 * Math.PI).toFloat()
        yawRad += diff * (dt * 6f).coerceAtMost(1f)

        walkCycle += dt * speed * 2.1f
        stepAccum += dt * speed
        if (stepAccum >= 2.2f) {
            stepAccum = 0f
            justStepped = true
        }
        return false
    }

    fun poseSnapshot(): YetiPoseSnapshot = YetiPoseSnapshot(
        x = x,
        y = y,
        z = z,
        yawRad = yawRad,
        state = state,
        walkCycle = walkCycle,
        breathCycle = breathCycle,
        roarAmount = roarAmount,
        attackSwipe = attackSwipe,
        sniffAmount = sniffAmount,
        headYawOffset = headYawOffset,
        visible = visible
    )
}
