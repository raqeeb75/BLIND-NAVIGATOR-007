package com.programminghut.ann

import android.graphics.Bitmap
import android.graphics.Color

class ColorRecognizer {

    fun recognizeColor(bitmap: Bitmap, query: String = "", onResult: (String) -> Unit) {
        val result = analyzeColors(bitmap, query)
        onResult(result)
    }

    private fun analyzeColors(bitmap: Bitmap, query: String): String {
        val width = bitmap.width
        val height = bitmap.height

        val startX = width / 4
        val endX = width * 3 / 4
        val startY = height / 4
        val endY = height * 3 / 4

        val colorCounts = mutableMapOf<String, Int>()
        val step = maxOf(1, (endX - startX) / 20)

        for (y in startY until endY step step) {
            for (x in startX until endX step step) {
                val pixel = bitmap.getPixel(x, y)
                val colorName = classifyPixelToColorName(pixel)
                colorCounts[colorName] = (colorCounts[colorName] ?: 0) + 1
            }
        }

        if (colorCounts.isEmpty()) {
            return "Unable to determine the colour clearly. Please point the camera directly at the object."
        }

        val sortedColors = colorCounts.entries.sortedByDescending { it.value }
        val topColor = sortedColors[0].key
        val secondColor = if (sortedColors.size > 1 && sortedColors[1].value > sortedColors[0].value / 3) sortedColors[1].key else null

        val contextObject = when {
            query.contains("shirt") || query.contains("cloth") || query.contains("dress") -> "The shirt"
            query.contains("car") || query.contains("vehicle") -> "The car"
            query.contains("object") || query.contains("item") -> "The object in front of you"
            else -> "The object"
        }

        return if (secondColor != null && secondColor != topColor) {
            "I can see $topColor and $secondColor colours."
        } else {
            "$contextObject appears to be $topColor."
        }
    }

    private fun classifyPixelToColorName(pixel: Int): String {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)

        val hsv = FloatArray(3)
        Color.RGBToHSV(r, g, b, hsv)
        val hue = hsv[0]
        val sat = hsv[1]
        val valComp = hsv[2]

        if (valComp < 0.2f) return "black"
        if (valComp > 0.85f && sat < 0.15f) return "white"
        if (sat < 0.2f) return "grey"

        if (hue in 35f..55f && sat in 0.4f..0.8f && valComp in 0.5f..0.8f) return "golden"
        if (sat < 0.3f && valComp in 0.4f..0.7f) return "silver"
        if (hue in 10f..35f && sat > 0.4f && valComp < 0.5f) return "brown"

        return when {
            hue < 10f || hue > 345f -> "red"
            hue in 10f..22f -> "orange"
            hue in 22f..45f -> "yellow"
            hue in 45f..160f -> "green"
            hue in 160f..195f -> "cyan"
            hue in 195f..260f -> "blue"
            hue in 260f..315f -> "purple"
            hue in 315f..345f -> "pink"
            else -> "grey"
        }
    }
}
