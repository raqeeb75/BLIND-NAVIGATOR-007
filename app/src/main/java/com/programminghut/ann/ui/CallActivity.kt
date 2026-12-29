package com.programminghut.ann.ui

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.programminghut.ann.databinding.ActivityCallBinding
import com.programminghut.ann.webrtc.CallRepository
import com.programminghut.ann.webrtc.WebRtcClient
import org.webrtc.*
import java.util.*

class CallActivity : AppCompatActivity(), TextToSpeech.OnInitListener, WebRtcClient.Listener {

    private lateinit var binding: ActivityCallBinding
    private val repo = CallRepository()
    private var eglBase: EglBase? = null
    private var webRtcClient: WebRtcClient? = null
    private var tts: TextToSpeech? = null
    private var isCaller: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCallBinding.inflate(layoutInflater)
        setContentView(binding.root)

        isCaller = intent.getBooleanExtra("isCaller", true)
        tts = TextToSpeech(this, this)

        try {
            eglBase = EglBase.create()
            webRtcClient = WebRtcClient(this, eglBase!!, this)
            webRtcClient?.initLocalMedia(binding.localVideoView)
            webRtcClient?.initRemoteRenderer(binding.remoteVideoView)
            webRtcClient?.toggleSpeaker(true)
        } catch (e: Exception) {
            Log.e("CallActivity", "WebRTC init failed", e)
        }

        setupControls()
        speak("Connected to live assistance video call.")
    }

    private fun setupControls() {
        binding.btnMuteAudio.setOnClickListener {
            val muted = webRtcClient?.toggleAudioMute() ?: false
            speak(if (muted) "Microphone muted" else "Microphone unmuted")
        }
        binding.btnToggleVideo.setOnClickListener {
            val videoOn = webRtcClient?.toggleVideo() ?: true
            speak(if (videoOn) "Camera enabled" else "Camera disabled")
        }
        binding.btnSwitchCamera.setOnClickListener {
            webRtcClient?.switchCamera()
            speak("Switched camera")
        }
        binding.btnEndCall.setOnClickListener {
            terminateCall()
        }
        binding.btnCancelCall.setOnClickListener {
            terminateCall()
        }
    }

    private fun terminateCall() {
        webRtcClient?.close()
        finish()
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
        }
    }

    override fun onLocalIceCandidate(candidate: IceCandidate) {}
    override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
        runOnUiThread {
            if (state == PeerConnection.IceConnectionState.CONNECTED) {
                binding.tvCallStatusTitle.text = "Connected"
                binding.tvCallStatusSubtitle.text = "Live video assistance active"
                speak("Connected to helper.")
            }
        }
    }
    override fun onAddStream(mediaStream: MediaStream) {
        runOnUiThread {
            if (mediaStream.videoTracks.isNotEmpty()) {
                mediaStream.videoTracks[0].addSink(binding.remoteVideoView)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        webRtcClient?.close()
        try { tts?.stop(); tts?.shutdown() } catch (e: Exception) {}
    }
}
