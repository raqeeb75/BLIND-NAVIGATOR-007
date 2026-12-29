package com.programminghut.ann

import kotlin.math.abs

class SafePathPlanner {

    private var lastSteeringAngle = 0f
    private val STEERING_SMOOTHING = 0.65f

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

        // CORRIDOR: The space directly in front of the user (0.20 to 0.80)
        val corridorLeft = 0.20f
        val corridorRight = 0.80f
        
        // 2. Strict Full-Body Person & Obstacle Avoidance
        val personInPath = obstacles.find { 
            it.label == "person" && it.distance < 6.0f && it.rect.centerX() in corridorLeft..corridorRight 
        }
        if (personInPath != null) {
            return PathPlan(0f, 1.0f, Action.STOP_IMMEDIATELY, FloatArray(0), true)
        }

        val criticalObstacles = obstacles.filter { 
            it.distance < 5.0f && it.rect.centerX() in corridorLeft..corridorRight
        }
        if (criticalObstacles.isNotEmpty()) {
            return PathPlan(0f, 1.0f, Action.STOP_IMMEDIATELY, FloatArray(0), true)
        }

        // 3. Continuous Steering Calculation for Left/Right Avoidance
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
            it.rect.centerX() in corridorLeft..corridorRight && it.distance < 6.5f 
        }

        val action = when {
            centralBlockage && abs(finalSteeringAngle) > 10f -> {
                if (finalSteeringAngle < 0) Action.STEER_LEFT else Action.STEER_RIGHT
            }
            centralBlockage -> Action.STOP_IMMEDIATELY
            else -> Action.MOVE_FORWARD
        }

        val isBlocked = centralBlockage || action == Action.STOP_IMMEDIATELY

        return PathPlan(
            steeringAngle = finalSteeringAngle.coerceIn(-45f, 45f),
            confidence = (1.0f - (weightSum / 5f)).coerceIn(0.1f, 1.0f),
            suggestedAction = action,
            occupancyMap = FloatArray(0),
            isCollisionImminent = isBlocked
        )
    }
}
