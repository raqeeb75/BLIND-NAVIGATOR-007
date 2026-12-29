package com.programminghut.ann

import android.graphics.Bitmap

class VisualCommandRouter {

    private val currencyRecognizer = CurrencyRecognizer()
    private val signRecognizer = SignRecognizer()
    private val colorRecognizer = ColorRecognizer()
    private val trafficLightRecognizer = TrafficLightRecognizer()

    fun routeCommand(text: String, bitmap: Bitmap?, onResponse: (String) -> Unit) {
        if (bitmap == null) {
            onResponse("Camera feed is not available right now.")
            return
        }

        when {
            text.contains("currency") || text.contains("money") || text.contains("note") || 
            text.contains("coin") || text.contains("rupee") || text.contains("how much") || 
            text.contains("identify this money") || text.contains("value of this") -> {
                currencyRecognizer.recognizeCurrency(bitmap) { result ->
                    onResponse(result)
                }
            }

            text.contains("traffic light") || text.contains("signal") || text.contains("red or green") || 
            text.contains("what light") || text.contains("which signal") -> {
                trafficLightRecognizer.recognizeTrafficLight(bitmap) { result ->
                    onResponse(result)
                }
            }

            text.contains("sign") || text.contains("board") || text.contains("bus") || 
            text.contains("route") || text.contains("written") || text.contains("symbol") || 
            text.contains("building name") || text.contains("direction") || text.contains("read this") -> {
                signRecognizer.recognizeSign(bitmap) { result ->
                    onResponse(result)
                }
            }

            text.contains("colour") || text.contains("color") || text.contains("shirt") || 
            text.contains("car") || text.contains("object") || text.contains("shade") -> {
                colorRecognizer.recognizeColor(bitmap, text) { result ->
                    onResponse(result)
                }
            }

            else -> {
                onResponse("I didn't recognize that specific visual command. You can ask me about currency, signboards, traffic signs, traffic lights, or colours.")
            }
        }
    }
}
