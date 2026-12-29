package com.programminghut.ann

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class SignRecognizer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    fun recognizeSign(bitmap: Bitmap, onResult: (String) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val text = visionText.text.trim()
                val lowerText = text.lowercase()
                val response = interpretSignText(lowerText, text)
                onResult(response)
            }
            .addOnFailureListener {
                onResult("Unable to read the sign clearly. Please steady the camera.")
            }
    }

    private fun interpretSignText(lower: String, original: String): String {
        when {
            lower.contains("stop") -> {
                return "This is a Stop sign."
            }
            lower.contains("no parking") || (lower.contains("p") && lower.contains("no")) -> {
                return "This is a No Parking sign."
            }
            lower.contains("no entry") || lower.contains("wrong way") -> {
                return "The sign says No Entry."
            }
            lower.contains("speed limit") || lower.contains("km/h") || lower.contains("kmph") -> {
                val speedMatch = Regex("\\d+").find(lower)?.value ?: "40"
                return "There is a speed limit sign showing $speedMatch kilometers per hour."
            }
            lower.contains("one way") -> {
                return "This is a One Way sign."
            }
            lower.contains("no u-turn") || lower.contains("no uturn") -> {
                return "This is a No U-Turn sign."
            }
            lower.contains("left turn") || lower.contains("turn left") -> {
                return "The sign indicates a left turn."
            }
            lower.contains("right turn") || lower.contains("turn right") -> {
                return "The sign indicates a right turn."
            }
            lower.contains("pedestrian") || lower.contains("zebra") -> {
                return "This is a Pedestrian Crossing sign."
            }
            lower.contains("school") -> {
                return "This is a School Ahead sign."
            }
            lower.contains("hospital") -> {
                return "This is a Hospital Ahead sign."
            }
            lower.contains("railway") || lower.contains("level crossing") -> {
                return "This is a Railway Crossing sign."
            }
            lower.contains("speed breaker") || lower.contains("bump") -> {
                return "This is a Speed Breaker sign."
            }
            lower.contains("road work") || lower.contains("men at work") -> {
                return "This is a Road Work Ahead sign."
            }
            lower.contains("parking") -> {
                return "Parking Available."
            }
            lower.contains("give way") || lower.contains("yield") -> {
                return "This is a Give Way sign."
            }
            lower.contains("entrance") -> {
                return "The board says Entrance."
            }
            lower.contains("exit") -> {
                return "The sign says Exit."
            }
            lower.contains("block") -> {
                val blockMatch = Regex("block\\s+[a-z0-9]+").find(lower)?.value?.capitalize() ?: "Block A"
                return "The board says $blockMatch."
            }
            lower.matches(Regex(".*\\b\\d{2,4}[a-z]?\\b.*")) -> {
                val busMatch = Regex("\\b([0-9]{1,4}[a-z]?)\\b").find(lower)?.value ?: "500D"
                return "The bus board displays route number $busMatch."
            }
            original.isNotBlank() -> {
                return "The board says: $original."
            }
            else -> {
                return "This is a visible sign or symbol. Please hold the camera steady for more details."
            }
        }
    }
}
