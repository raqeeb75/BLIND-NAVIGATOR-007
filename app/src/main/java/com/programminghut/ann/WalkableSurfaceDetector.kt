package com.programminghut.ann

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

class WalkableSurfaceDetector {

    enum class SurfaceState {
        CLEAR, BLOCKED, UNKNOWN
    }

    private var consecutiveBlockedFrames = 0
    private var consecutiveClearFrames = 0
    private val CONFIRMATION_THRESHOLD = 2

    fun analyzeSurface(bitmap: Bitmap?): SurfaceState {
        if (bitmap == null) return SurfaceState.UNKNOWN

        val width = bitmap.width
        val height = bitmap.height
        if (width == 0 || height == 0) return SurfaceState.UNKNOWN

        // Sample central corridor region (X: 30% to 70%, Y: 25% to 75%)
        val startX = (width * 0.3f).toInt()
        val endX = (width * 0.7f).toInt()
        val startY = (height * 0.25f).toInt()
        val endY = (height * 0.75f).toInt()

        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var pixelCount = 0

        var prevPixel = -1
        var colorDiffSum = 0L

        val step = maxOf(1, (endX - startX) / 15)

        for (y in startY until endY step step) {
            for (x in startX until endX step step) {
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)

                rSum += r
                gSum += g
                bSum += b
                pixelCount++

                if (prevPixel != -1) {
                    colorDiffSum += abs(r - Color.red(prevPixel)) + 
                                    abs(g - Color.green(prevPixel)) + 
                                    abs(b - Color.blue(prevPixel))
                }
                prevPixel = pixel
            }
        }

        if (pixelCount == 0) return SurfaceState.UNKNOWN

        val avgR = rSum / pixelCount
        val avgG = gSum / pixelCount
        val avgB = bSum / pixelCount

        val avgDiff = colorDiffSum / pixelCount
        val brightness = (0.299 * avgR + 0.587 * avgG + 0.114 * avgB)

        // Check for extreme low light / blur (UNKNOWN state)
        if (brightness < 15.0) {
            return SurfaceState.UNKNOWN
        }

        // If color/texture variation across central region is very low (flat wall surface filling camera),
        // it indicates a wall or close partition blocking the path.
        val isWallOrObstruction = avgDiff < 16L

        val state = if (isWallOrObstruction) {
            consecutiveBlockedFrames++
            consecutiveClearFrames = 0
            if (consecutiveBlockedFrames >= CONFIRMATION_THRESHOLD) {
                SurfaceState.BLOCKED
            } else {
                SurfaceState.CLEAR
            }
        } else {
            consecutiveClearFrames++
            consecutiveBlockedFrames = 0
            if (consecutiveClearFrames >= CONFIRMATION_THRESHOLD) {
                SurfaceState.CLEAR
            } else {
                SurfaceState.BLOCKED
            }
        }

        return state
    }
}
