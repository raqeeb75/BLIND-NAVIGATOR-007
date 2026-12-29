package com.programminghut.ann

import kotlin.math.abs

class SafePathPlanner {

    private var lastSteeringAngle = 0f
    private val STEERING_SMOOTHING = 0.65f

    /**
     * Enhanced Proactive Path Planner with Walkable Surface and Wall Detection.
     */
    fun planPath(
        obstacles: List<NavigationMemory.TrackedObstacle>,
        surfaceState: WalkableSurfaceDetector.SurfaceState = WalkableSurfaceDetector.SurfaceState.CLEAR
    ): PathPlan {
        // 1. Surface State & Wall Blockage Check (Highest Priority)
        if (surfaceState == WalkableSurfaceDetector.SurfaceState.BLOCKED) {
            return PathPlan(
                steeringAngle = 0f,
                confidence = 0.1f,
                suggestedAction = Action.STOP_IMMEDIATELY,
                occupancyMap = FloatArray(0),
                isCollisionImminent = true
            )
        }

        if (surfaceState == WalkableSurfaceDetector.SurfaceState.UNKNOWN) {
            return PathPlan(
                steeringAngle = 0f,
                confidence = 0.3f,
                suggestedAction = Action.PROCEED_CAREFULLY,
                occupancyMap = FloatArray(0),
                isCollisionImminent = false
            )
        }

        // CORRIDOR: The space directly in front of the user
        val corridorLeft = 0.25f
        val corridorRight = 0.75f
        
        // 2. Immediate Object Collision Check
        val criticalObstacles = obstacles.filter { 
            it.distance < 4.5f && it.rect.centerX() in 0.25f..0.75f
        }
        
        if (criticalObstacles.isNotEmpty()) {
            val nearest = criticalObstacles.minBy { it.distance }
            if (nearest.distance < 3.5f) {
                return PathPlan(0f, 1.0f, Action.STOP_IMMEDIATELY, FloatArray(0), true)
            }
        }

        // 3. Continuous Steering Calculation
        var totalSteerForce = 0f
        var weightSum = 0f

        for (obs in obstacles) {
            if (obs.distance > 15.0f) continue
            
            val centerX = obs.rect.centerX()
            val normalizedPos = (centerX - 0.5f) * 2.0f
            
            val proximityWeight = (15.0f - obs.distance) / 15.0f
            val centralityWeight = 1.0f - abs(normalizedPos)
            val weight = proximityWeight * centralityWeight
            
            totalSteerForce += (-normalizedPos) * weight
            weightSum += weight
        }

        val rawSteeringAngle = if (weightSum > 0) {
            (totalSteerForce / weightSum) * 45f 
        } else {
            0f
        }
        
        val finalSteeringAngle = (rawSteeringAngle * (1f - STEERING_SMOOTHING)) + (lastSteeringAngle * STEERING_SMOOTHING)
        lastSteeringAngle = finalSteeringAngle

        // 4. Action Determination
        val centralBlockage = obstacles.any { 
            it.rect.centerX() in corridorLeft..corridorRight && it.distance < 7.0f 
        }

        val action = when {
            criticalObstacles.isNotEmpty() -> Action.PROCEED_CAREFULLY
            centralBlockage && abs(finalSteeringAngle) > 10f -> {
                if (finalSteeringAngle < 0) Action.STEER_LEFT else Action.STEER_RIGHT
            }
            centralBlockage -> Action.PROCEED_CAREFULLY
            else -> Action.MOVE_FORWARD
        }

        return PathPlan(
            steeringAngle = finalSteeringAngle.coerceIn(-45f, 45f),
            confidence = (1.0f - (weightSum / 5f)).coerceIn(0.1f, 1.0f),
            suggestedAction = action,
            occupancyMap = FloatArray(0),
            isCollisionImminent = criticalObstacles.any { it.distance < 3.5f }
        )
    }
}
