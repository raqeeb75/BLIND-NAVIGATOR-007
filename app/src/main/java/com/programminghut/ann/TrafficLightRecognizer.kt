package com.programminghut.ann

import android.graphics.Bitmap
import android.graphics.Color

class TrafficLightRecognizer {

    fun recognizeTrafficLight(bitmap: Bitmap, onResult: (String) -> Unit) {
        val result = analyzeTrafficLightImage(bitmap)
        onResult(result)
    }

    private fun analyzeTrafficLightImage(bitmap: Bitmap): String {
        val width = bitmap.width
        val height = bitmap.height

        val startY = 0
        val endY = height / 2
        val startX = width / 4
        val endX = width * 3 / 4

        var redScore = 0
        var greenScore = 0
        var yellowScore = 0
        val totalPixels = 0

        val step = maxOf(1, (endX - startX) / 25)

        for (y in startY until endY step step) {
            for (x in startX until endX step step) {
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)

                val hsv = FloatArray(3)
                Color.RGBToHSV(r, g, b, hsv)
                val hue = hsv[0]
                val sat = hsv[1]
                val valComp = hsv[2]

                if (valComp > 0.6f && sat > 0.5f) {
                    when {
                        hue < 15f || hue > 340f -> redScore++
                        hue in 40f..70f -> yellowScore++
                        hue in 80f..160f -> greenScore++
                    }
                }
            }
        }

        val safetyAdvisory = " Please exercise extreme caution and check traffic conditions before crossing."

        return when {
            redScore > greenScore && redScore > yellowScore && redScore > 5 -> {
                "The visible traffic signal is red."
            }
            greenScore > redScore && greenScore > yellowScore && greenScore > 5 -> {
                "The visible traffic signal is green.$safetyAdvisory"
            }
            yellowScore > redScore && yellowScore > greenScore && yellowScore > 5 -> {
                "The visible traffic signal is yellow.$safetyAdvisory"
            }
            else -> {
                "The traffic signal is unclear or inactive. Please wait and observe carefully."
            }
        }
    }
}
