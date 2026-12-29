package com.programminghut.ann.utils

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.UUID

class PhoneRecoveryManager(private val context: Context, private val tts: TextToSpeech?) {

    private val TAG = "PhoneRecoveryManager"
    private var isRecoveryActive = false
    private val handler = Handler(Looper.getMainLooper())
    private var toneGenerator: ToneGenerator? = null
    private val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    init {
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        } catch (e: Exception) {
            Log.e(TAG, "ToneGenerator init failed", e)
        }
    }

    private val alarmRunnable = object : Runnable {
        override fun run() {
            if (!isRecoveryActive) return

            // 1. Audible Beep
            try {
                toneGenerator?.startTone(ToneGenerator.TONE_DTMF_1, 400)
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // 2. Vibration Feedback
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(500)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            // 3. Periodic Voice Announcement
            val announcement = "Your phone may have fallen. I am here. Follow the sound when it is safe. Say Alia, I found my phone, to stop the alarm."
            tts?.speak(announcement, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())

            // Repeat every 4 seconds
            handler.postDelayed(this, 4000L)
        }
    }

    fun startRecoveryMode() {
        if (isRecoveryActive) return
        isRecoveryActive = true
        Log.d(TAG, "Phone Recovery Mode activated!")
        
        // Safety reminder
        tts?.speak("Safety reminder: Please verify your surroundings are safe before retrieving your phone.", TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())

        handler.postDelayed(alarmRunnable, 2000L)
    }

    fun stopRecoveryMode(): String {
        if (!isRecoveryActive) return "Phone recovery mode is not active."
        isRecoveryActive = false
        handler.removeCallbacks(alarmRunnable)
        Log.d(TAG, "Phone Recovery Mode stopped.")
        tts?.speak("Phone recovery alarm stopped. Glad you found your phone.", TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        return "Phone recovery alarm stopped."
    }

    fun isRecoveryActive(): Boolean = isRecoveryActive

    fun testAlarmSound() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 500)
            tts?.speak("Testing recovery alarm sound.", TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun release() {
        stopRecoveryMode()
        try {
            toneGenerator?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
