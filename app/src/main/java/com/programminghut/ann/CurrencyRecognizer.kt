package com.programminghut.ann

import android.graphics.Bitmap
import android.graphics.Color
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class CurrencyRecognizer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    fun recognizeCurrency(bitmap: Bitmap, onResult: (String) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val text = visionText.text.lowercase()
                val response = analyzeTextAndVisuals(bitmap, text)
                onResult(response)
            }
            .addOnFailureListener {
                val response = analyzeVisualsOnly(bitmap)
                onResult(response)
            }
    }

    private fun analyzeTextAndVisuals(bitmap: Bitmap, text: String): String {
        when {
            text.contains("2000") || text.contains("two thousand") -> {
                return "This is a 2000 rupee Indian banknote, which has been withdrawn from circulation."
            }
            text.contains("500") || text.contains("five hundred") -> {
                return "This is a 500 rupee Indian banknote."
            }
            text.contains("200") || text.contains("two hundred") -> {
                return "This is a 200 rupee Indian banknote."
            }
            text.contains("100") || text.contains("one hundred") -> {
                return "This is a 100 rupee Indian banknote."
            }
            text.contains("50") || text.contains("fifty") -> {
                return "This is a 50 rupee Indian banknote."
            }
            text.contains("20") || text.contains("twenty") -> {
                if (text.contains("coin") || isCoinShape(bitmap)) {
                    return "This is a 20 rupee coin."
                }
                return "This is a 20 rupee Indian banknote."
            }
            text.contains("10") || text.contains("ten") -> {
                if (text.contains("coin") || isCoinShape(bitmap)) {
                    return "This appears to be a 10 rupee coin."
                }
                return "This is a 10 rupee Indian banknote."
            }
            text.contains("5") || text.contains("five") -> {
                if (text.contains("coin") || isCoinShape(bitmap)) {
                    return "This appears to be a 5 rupee coin."
                }
                return "This is a 5 rupee banknote."
            }
            text.contains("2") || text.contains("two") -> {
                if (text.contains("coin") || isCoinShape(bitmap)) {
                    return "This appears to be a 2 rupee coin."
                }
                return "This is a 2 rupee legacy Indian banknote."
            }
            text.contains("1") || text.contains("one") -> {
                if (text.contains("coin") || isCoinShape(bitmap)) {
                    return "This appears to be a 1 rupee coin."
                }
                return "This is a 1 rupee legacy Indian banknote."
            }
            text.contains("paise") || text.contains("50 paise") -> {
                return "This appears to be a 50 paise coin."
            }
            text.contains("reserve bank") || text.contains("rupees") || text.contains("rupee") -> {
                return analyzeVisualsOnly(bitmap)
            }
        }
        return analyzeVisualsOnly(bitmap)
    }

    private fun analyzeVisualsOnly(bitmap: Bitmap): String {
        val width = bitmap.width
        val height = bitmap.height
        val isLandscape = width > height

        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0

        val step = maxOf(1, width / 20)
        for (y in 0 until height step step) {
            for (x in 0 until width step step) {
                val pixel = bitmap.getPixel(x, y)
                rSum += Color.red(pixel)
                gSum += Color.green(pixel)
                bSum += Color.blue(pixel)
                count++
            }
        }

        if (count == 0) return "Please reposition or flip the currency in front of the camera."

        val avgR = (rSum / count).toInt()
        val avgG = (gSum / count).toInt()
        val avgB = (bSum / count).toInt()

        if (isCoinLike(bitmap)) {
            return "This appears to be an Indian currency coin. Please hold it closer for exact denomination."
        }

        return when {
            avgR > 180 && avgG > 100 && avgB > 150 -> "This appears to be a 100 rupee Indian banknote."
            avgR > 150 && avgG > 150 && avgB > 150 -> "This appears to be a 500 rupee Indian banknote."
            avgR < 100 && avgG > 120 && avgB > 140 -> "This appears to be a 50 rupee Indian banknote."
            avgR > 160 && avgG > 130 && avgB < 100 -> "This appears to be a 10 or 20 rupee Indian banknote."
            else -> "Uncertain denomination. Please reposition or flip the currency in front of the camera."
        }
    }

    private fun isCoinShape(bitmap: Bitmap): Boolean {
        val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
        return aspect in 0.85f..1.15f
    }

    private fun isCoinLike(bitmap: Bitmap): Boolean {
        val aspect = bitmap.width.toFloat() / bitmap.height.toFloat()
        return aspect in 0.8f..1.2f
    }
}
