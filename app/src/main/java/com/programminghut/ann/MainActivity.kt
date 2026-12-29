package com.programminghut.ann

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.*
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.programminghut.ann.ml.SsdMobilenetV11Metadata1
import com.programminghut.ann.models.UserRole
import com.programminghut.ann.ui.CallActivity
import com.programminghut.ann.ui.FallAlertActivity
import com.programminghut.ann.ui.HomeMappingActivity
import com.programminghut.ann.utils.EmergencyManager
import com.programminghut.ann.utils.FallDetectionManager
import com.programminghut.ann.utils.HomeMapRepository
import com.programminghut.ann.utils.PhoneDropDetector
import com.programminghut.ann.utils.PhoneRecoveryManager
import com.programminghut.ann.utils.SettingsHelper
import com.programminghut.ann.utils.UserRoleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import java.util.*

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private var labels: List<String> = emptyList()
    private lateinit var imageProcessor: ImageProcessor
    private lateinit var textureView: TextureView
    private lateinit var visionOverlay: VisionOverlayView
    private lateinit var aliaUi: View
    private lateinit var aliaBars: View
    private lateinit var tvAliaSubtitle: TextView
    private lateinit var tvAliaTranscription: TextView
    
    private lateinit var cameraDevice: CameraDevice
    private lateinit var handler: Handler
    private lateinit var cameraManager: CameraManager
    private var model: SsdMobilenetV11Metadata1? = null

    // VisionGuide Core
    private val memory = NavigationMemory()
    private val predictor = CollisionPredictor()
    private val depthEstimator = DepthEstimator()
    private val riskEngine = RiskAssessmentEngine()
    private val pathPlanner = SafePathPlanner()
    private val surfaceDetector = WalkableSurfaceDetector()
    private val blueprintManager = BlueprintManager()
    private val roomRecognizer = RoomRecognizer(blueprintManager)
    private val sceneContext = SceneContextEngine()
    
    // Latest State for Voice Queries
    private var latestTrackedObstacles: List<NavigationMemory.TrackedObstacle> = emptyList()
    private var latestPlan: PathPlan? = null
    
    private lateinit var guidanceManager: GuidanceManager
    private lateinit var hapticManager: HapticManager
    private lateinit var ocrManager: OcrManager
    private lateinit var aliaAgent: AliaAgent
    private val bookingManager = BookingManager()
    private val visualCommandRouter = VisualCommandRouter()
    private val outdoorNavigationManager = OutdoorNavigationManager(this)
    private val indoorMappingManager = com.programminghut.ann.offline.IndoorMappingManager(this)

    private lateinit var aliaMapView: com.programminghut.ann.offline.AliaMapView
    private lateinit var cardMapPanel: View
    private lateinit var tvMapDestination: TextView
    private lateinit var tvMapInstruction: TextView
    private lateinit var tvMapDistance: TextView
    private lateinit var tvSignalStatus: TextView
    private lateinit var tvPedestrianSignal: TextView
    private var tts: TextToSpeech? = null
    private lateinit var fallDetectionManager: FallDetectionManager
    private lateinit var emergencyManager: EmergencyManager
    private lateinit var phoneDropDetector: PhoneDropDetector
    private lateinit var phoneRecoveryManager: PhoneRecoveryManager
    private lateinit var cardPhoneRecovery: View
    
    // Voice/Interactivity
    private var speechRecognizer: SpeechRecognizer? = null
    private var isWaitingForDestination = false
    private var isWaitingForUberConfirmation = false
    private var uberDestination = ""
    private var currentDetectedRoom: BlueprintManager.Room? = null
    private var isProcessing = false
    private var isSpeechListening = false
    private var isAliaActive = false 
    private var forceAliaProcess = false
    private var toneGenerator: ToneGenerator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        checkPermissions()

        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)
        } catch (e: Exception) {
            Log.e("MainActivity", "ToneGenerator init failed", e)
        }

        tts = TextToSpeech(this, this)
        guidanceManager = GuidanceManager(tts)
        ocrManager = OcrManager()
        aliaAgent = AliaAgent()
        emergencyManager = EmergencyManager(this)
        guidanceManager.setOnArrivalListener(object : GuidanceManager.OnArrivalListener {
            override fun onArrivedAtTarget(roomName: String) {
                // Arrival logic handled by guidanceManager
            }
        })
        hapticManager = HapticManager(this)
        
        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
            setupSpeechRecognizer()
        } catch (e: Exception) {
            Log.e("MainActivity", "SpeechRecognizer init failed", e)
        }

        try {
            labels = FileUtil.loadLabels(this, "labels.txt")
            imageProcessor = ImageProcessor.Builder().add(ResizeOp(300, 300, ResizeOp.ResizeMethod.BILINEAR)).build()
            model = SsdMobilenetV11Metadata1.newInstance(this)
        } catch (e: Exception) {
            Log.e("MainActivity", "ML Model or labels load failed", e)
        }
        
        val handlerThread = HandlerThread("visionThread"); handlerThread.start()
        handler = Handler(handlerThread.looper)

        fallDetectionManager = FallDetectionManager(this, object : FallDetectionManager.FallListener {
            override fun onPossibleFallDetected(confidence: Float) {
                val intent = Intent(this@MainActivity, FallAlertActivity::class.java)
                startActivity(intent)
            }
        })

        visionOverlay = findViewById(R.id.visionOverlay)
        textureView = findViewById(R.id.textureView)
        aliaUi = findViewById(R.id.aliaUi)
        aliaBars = findViewById(R.id.aliaBars)
        tvAliaSubtitle = findViewById(R.id.tvAliaSubtitle)
        tvAliaTranscription = findViewById(R.id.tvAliaTranscription)

        findViewById<FloatingActionButton>(R.id.btnAliaTrigger).setOnClickListener {
            activateAlia()
        }

        findViewById<ExtendedFloatingActionButton>(R.id.btnMarkHome).setOnClickListener {
            val intent = Intent(this, HomeMappingActivity::class.java)
            startActivity(intent)
        }

        findViewById<ExtendedFloatingActionButton>(R.id.btnHumanHelp).setOnClickListener {
            initiateHumanAssistanceCall()
        }

        findViewById<FloatingActionButton>(R.id.btnProfile).setOnClickListener {
            openProfileOrAuth()
        }

        findViewById<FloatingActionButton>(R.id.btnOpenMaps).setOnClickListener {
            cardMapPanel.visibility = View.VISIBLE
            aliaMapView.visibility = View.VISIBLE
            speakWithAlia("Alia Maps opened. Where would you like to go?", "MAPS_OPEN")
        }

        aliaMapView = findViewById(R.id.aliaMapView)
        cardMapPanel = findViewById(R.id.cardMapPanel)
        tvMapDestination = findViewById(R.id.tvMapDestination)
        tvMapInstruction = findViewById(R.id.tvMapInstruction)
        tvMapDistance = findViewById(R.id.tvMapDistance)
        tvSignalStatus = findViewById(R.id.tvSignalStatus)
        tvPedestrianSignal = findViewById(R.id.tvPedestrianSignal)

        outdoorNavigationManager.setAliaMapView(aliaMapView)

        findViewById<View>(R.id.btnMapMinimize).setOnClickListener {
            val isMinimized = aliaMapView.visibility == View.GONE
            if (isMinimized) {
                aliaMapView.visibility = View.VISIBLE
                tvMapInstruction.visibility = View.VISIBLE
                tvMapDistance.visibility = View.VISIBLE
            } else {
                aliaMapView.visibility = View.GONE
                tvMapInstruction.visibility = View.GONE
                tvMapDistance.visibility = View.GONE
            }
        }

        findViewById<View>(R.id.btnMapClose).setOnClickListener {
            cardMapPanel.visibility = View.GONE
            outdoorNavigationManager.stopNavigation()
        }

        findViewById<View>(R.id.btnCloseAlia).setOnClickListener {
            deactivateAlia()
        }

        cardPhoneRecovery = findViewById(R.id.cardPhoneRecovery)
        phoneRecoveryManager = PhoneRecoveryManager(this, tts)
        phoneDropDetector = PhoneDropDetector(this, object : PhoneDropDetector.DropListener {
            override fun onPhoneDropped() {
                cardPhoneRecovery.visibility = View.VISIBLE
                phoneRecoveryManager.startRecoveryMode()
            }
        })
        phoneDropDetector.startMonitoring()

        findViewById<View>(R.id.btnFoundMyPhone).setOnClickListener {
            cardPhoneRecovery.visibility = View.GONE
            phoneRecoveryManager.stopRecoveryMode()
        }
        findViewById<View>(R.id.btnStopAlarm).setOnClickListener {
            cardPhoneRecovery.visibility = View.GONE
            phoneRecoveryManager.stopRecoveryMode()
        }

        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (aliaUi.visibility == View.VISIBLE) {
                    deactivateAlia()
                } else {
                    finish()
                }
            }
        })

        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(p0: SurfaceTexture, p1: Int, p2: Int) { openCamera() }
            override fun onSurfaceTextureSizeChanged(p0: SurfaceTexture, p1: Int, p2: Int) {}
            override fun onSurfaceTextureDestroyed(p0: SurfaceTexture): Boolean = false

            override fun onSurfaceTextureUpdated(p0: SurfaceTexture) {
                if (isProcessing) return
                
                val currentBitmap = textureView.bitmap ?: return
                val currentModel = model ?: return
                isProcessing = true
                
                handler.post {
                    try {
                        val isBlocked = checkCameraBlockage(currentBitmap)

                        var image = TensorImage.fromBitmap(currentBitmap)
                        image = imageProcessor.process(image)

                        val outputs = currentModel.process(image)
                        val locations = outputs.locationsAsTensorBuffer.floatArray
                        val classes = outputs.classesAsTensorBuffer.floatArray
                        val scores = outputs.scoresAsTensorBuffer.floatArray

                        val instantaneousObstacles = mutableListOf<VisionObstacle>()
                        val hazardLabels = setOf("person", "car", "bus", "truck", "motorcycle", "bicycle", "chair", "couch", "bed", "dining table", "toilet")

                        for (i in scores.indices) {
                            if (scores[i] > 0.48f) {
                                var label = if (classes[i].toInt() in labels.indices) labels[classes[i].toInt()] else "Obstacle"
                                if (label == "???") label = "Obstacle"
                                
                                val rect = RectF(locations[i * 4 + 1], locations[i * 4], locations[i * 4 + 3], locations[i * 4 + 2])
                                val distance = depthEstimator.estimateDistance(label, rect)
                                
                                val isHighRisk = (hazardLabels.contains(label) && distance < 4.0f) || distance < 3.5f
                                
                                if (isHighRisk) {
                                    val riskScore = riskEngine.assessRisk(label, rect, distance)
                                    instantaneousObstacles.add(VisionObstacle(label, rect, distance, riskScore + 100f)) 
                                } else if (distance < 12.0f) {
                                    val riskScore = riskEngine.assessRisk(label, rect, distance)
                                    instantaneousObstacles.add(VisionObstacle(label, rect, distance, riskScore))
                                }
                            }
                        }

                        val trackedObstacles = memory.update(instantaneousObstacles, 0f, 0f, 0f)
                        latestTrackedObstacles = trackedObstacles
                        currentDetectedRoom = roomRecognizer.processDetections(trackedObstacles)

                        val surfaceState = surfaceDetector.analyzeSurface(currentBitmap)
                        val prediction = predictor.predict(trackedObstacles)
                        val plan = pathPlanner.planPath(trackedObstacles, surfaceState)
                        latestPlan = plan

                        val isAliaBusy = isAliaActive || (tts?.isSpeaking == true) || (aliaUi.visibility == View.VISIBLE)
                        val primaryObstacle = trackedObstacles.maxByOrNull { it.riskScore }
                        
                        guidanceManager.provideGuidance(plan, primaryObstacle, trackedObstacles, prediction, isBlocked, currentDetectedRoom, isAliaBusy)
                        
                        val maxHazard = riskEngine.getHazardLevel(primaryObstacle?.riskScore ?: 0f)
                        if (!isAliaBusy) {
                            hapticManager.playFeedback(maxHazard, plan.steeringAngle)
                        }

                        runOnUiThread {
                            visionOverlay.updateOrientation(0f, 0f)
                            visionOverlay.updateData(plan, trackedObstacles)
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        isProcessing = false
                    }
                }
            }
        }
        cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
    }

    private fun setupSpeechRecognizer() {
        Log.d("BLA_DEBUG", "WAKE_LISTENER_STARTED")
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isSpeechListening = true
            }
            override fun onBeginningOfSpeech() {
                if (aliaUi.visibility == View.VISIBLE || isWaitingForDestination || isWaitingForUberConfirmation) {
                    runOnUiThread { tvAliaSubtitle.text = "Hearing..." }
                }
            }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isSpeechListening = false
            }
            override fun onError(error: Int) {
                isSpeechListening = false
                if (tts?.isSpeaking != true) {
                    Handler(Looper.getMainLooper()).postDelayed({ startListening() }, 1000)
                }
            }
            override fun onResults(results: Bundle?) {
                isSpeechListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val rawText = matches[0].lowercase(Locale.getDefault())
                    Log.d("BLA_DEBUG", "RECOGNIZED_COMMAND: $rawText")
                    
                    if (!isAliaActive) {
                        val isWakeWord = rawText.contains("alia") || rawText.contains("aliya") || rawText.contains("hey alia") || rawText.contains("hello alia")
                        if (isWakeWord) {
                            Log.d("BLA_DEBUG", "WAKE_WORD_DETECTED")
                            Log.d("BLA_DEBUG", "ALIA_ACTIVATION_CALLBACK")
                            activateAlia()
                            Log.d("BLA_DEBUG", "ALIA_SCREEN_OPENED")
                            
                            val cleaned = rawText.replace("hey", "").replace("hello", "").replace("alia", "").replace("aliya", "").replace("start", "").trim()
                            if (cleaned.isNotEmpty()) {
                                Log.d("BLA_DEBUG", "DETECTED_INTENT: $cleaned")
                                processAliaCommand(cleaned)
                            } else {
                                speakWithAlia("Yes, I'm listening.", "WAKE_ACK")
                            }
                        } else {
                            if (tts?.isSpeaking != true) {
                                Handler(Looper.getMainLooper()).postDelayed({ startListening() }, 1000)
                            }
                        }
                    } else {
                        runOnUiThread { tvAliaTranscription.text = rawText }
                        if (rawText.contains("quit") || rawText.contains("close") || rawText.contains("resume navigation")) {
                            deactivateAlia()
                            speakWithAlia("Resuming navigation.", "RESUME_NAV")
                            if (tts?.isSpeaking != true) {
                                Handler(Looper.getMainLooper()).postDelayed({ startListening() }, 2000)
                            }
                        } else {
                            Log.d("BLA_DEBUG", "DETECTED_INTENT: $rawText")
                            processAliaCommand(rawText)
                        }
                    }
                } else {
                    if (tts?.isSpeaking != true) {
                        Handler(Looper.getMainLooper()).postDelayed({ startListening() }, 1000)
                    }
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun processAliaCommand(text: String) {
        val isPhoneFinderActive = phoneRecoveryManager.isRecoveryActive()
        val isCancelPhoneFinder = text.contains("i found my phone") || text.contains("i got my phone") || 
                                  text.contains("yes, i found my phone") || text.contains("i have found my phone") ||
                                  text.contains("i found it") || text.contains("i got it") || 
                                  text.contains("i have my phone now") || text.contains("stop ringing") || 
                                  text.contains("stop vibrating") || text.contains("stop the alarm") || 
                                  text.contains("turn off the alarm") || text.contains("cancel phone finder")

        if (isPhoneFinderActive && isCancelPhoneFinder) {
            deactivateAlia()
            runOnUiThread { cardPhoneRecovery.visibility = View.GONE }
            val msg = phoneRecoveryManager.stopRecoveryMode()
            speakWithAlia(msg, "RECOVERY_STOP")
            return
        }

        if (isWaitingForDestination) {
            isWaitingForDestination = false
            uberDestination = text
            askForUberConfirmation()
            return
        }

        if (isWaitingForUberConfirmation) {
            handleUberConfirmation(text)
            return
        }

        when {
            isVisualRecognitionQuery(text) -> {
                handleVisualRecognitionQuery(text)
            }
            text.contains("start mapping") || text.contains("start house mapping") -> {
                indoorMappingManager.startMapping { msg -> speakWithAlia(msg, "INDOOR_MAP_START") }
            }
            text.contains("mark this as") || text.contains("mark room") -> {
                val roomName = text.replace("mark this as my", "").replace("mark this as", "").replace("mark room", "").trim()
                indoorMappingManager.markRoom(if (roomName.isNotEmpty()) roomName else "Room") { msg -> speakWithAlia(msg, "ROOM_MARKED") }
            }
            text.contains("finish mapping") || text.contains("finish house mapping") -> {
                indoorMappingManager.finishMapping { msg -> speakWithAlia(msg, "INDOOR_MAP_FINISH") }
            }
            text.contains("open alia maps") || text.contains("internal map") -> {
                cardMapPanel.visibility = View.VISIBLE
                aliaMapView.visibility = View.VISIBLE
                speakWithAlia("Alia Maps is ready. Where would you like to go?", "MAPS_PROMPT")
            }
            text.contains("open google maps") || text.contains("open maps") || text.contains("start google maps") -> {
                Log.d("BLA_DEBUG", "GOOGLE_MAPS_LAUNCH_REQUESTED")
                launchGoogleMapsApp()
            }
            text.contains("take me to") || text.contains("navigate to") || text.contains("i want to go to") || text.contains("find the nearest") -> {
                val dest = extractOutdoorDestination(text)
                if (dest.isNotEmpty()) {
                    launchGoogleMapsNavigation(dest)
                } else {
                    speakWithAlia("Where would you like to go?", "MAPS_PROMPT")
                }
            }
            text.contains("where are you") || text.contains("ring my phone") || text.contains("find my phone") || text.contains("make a sound") || text.contains("dropped my phone") -> {
                deactivateAlia()
                runOnUiThread { cardPhoneRecovery.visibility = View.VISIBLE }
                phoneRecoveryManager.startRecoveryMode()
                speakWithAlia("Activating phone recovery alarm. Follow the sound.", "RECOVERY_START")
            }
            text.contains("i found my phone") || text.contains("stop ringing") || text.contains("stop the alarm") || text.contains("i have my phone now") -> {
                deactivateAlia()
                runOnUiThread { cardPhoneRecovery.visibility = View.GONE }
                val msg = phoneRecoveryManager.stopRecoveryMode()
                speakWithAlia(msg, "RECOVERY_STOP")
            }
            text.contains("how far") || text.contains("distance") -> {
                val info = outdoorNavigationManager.getRemainingDistanceText()
                speakWithAlia(info, "MAPS_DISTANCE")
            }
            text.contains("where am i") -> {
                val loc = outdoorNavigationManager.getCurrentLocationDescription()
                speakWithAlia(loc, "MAPS_LOCATION")
            }
            text.contains("what is the next turn") || text.contains("next turn") -> {
                val turn = outdoorNavigationManager.getNextTurnInstruction()
                speakWithAlia(turn, "MAPS_TURN")
            }
            text.contains("minimize map") -> {
                runOnUiThread {
                    aliaMapView.visibility = View.GONE
                    tvMapInstruction.visibility = View.GONE
                    tvMapDistance.visibility = View.GONE
                }
                speakWithAlia("Map minimized.", "MAPS_MIN")
            }
            text.contains("close map") || text.contains("stop navigation") || text.contains("cancel navigation") -> {
                runOnUiThread {
                    cardMapPanel.visibility = View.GONE
                }
                val msg = outdoorNavigationManager.stopNavigation()
                speakWithAlia(msg, "MAPS_STOP")
            }
            text.contains("house") || text.contains("inside") || text.contains("reached home") || text.contains("guide me") || text.contains("take me to") || text.contains("where am i") || text.contains("marked locations") || text.contains("home map") -> {
                deactivateAlia()
                handleIndoorGuidanceVoiceCommand(text)
            }
            text.contains("emergency") || text.contains("sos") || text.contains("call contact") || (text.contains("need") && text.contains("help")) -> {
                deactivateAlia()
                handleVoiceEmergencyCall()
            }
            text.contains("human") || text.contains("volunteer") || text.contains("call human") -> {
                deactivateAlia()
                initiateHumanAssistanceCall()
            }
            text.contains("read") || text.contains("text") || text.contains("ocr") -> performOCR()
            text.contains("describe") || text.contains("what do you see") || text.contains("around me") -> describeScene(text)
            text.contains("status") || text.contains("check connection") || text.contains("api") -> checkApiStatus()
            text.contains("uber") || text.contains("cab") || text.contains("ride") -> handleUberVoiceCommand(text)
            text.contains("close alia") || text.contains("go back") || text.contains("exit assistant") -> {
                speakWithAlia("Closing Alia.", "ALIA_DISMISS")
                deactivateAlia()
            }
            text.contains("stop") || text.contains("cancel") || text.contains("dismiss") -> {
                speakWithAlia("Okay, stopping.", "ALIA_DISMISS")
            }
            else -> {
                if (text.contains("what can you do") || text.contains("help")) {
                    speakWithAlia("I am Alia, your spatial and navigation assistant. I can help you navigate, identify currency, read signs, find your phone, and connect with volunteers.", "HELP_INFO")
                } else if (text.contains("joke")) {
                    speakWithAlia("Why did the blind person use the navigation assistant? To find their way with confidence!", "JOKE")
                } else {
                    speakWithAlia("I didn't quite catch that. You can ask me to navigate, describe surroundings, identify currency, or find your phone.", "UNKNOWN_QUERY")
                }
            }
        }
    }

    private fun isVisualRecognitionQuery(text: String): Boolean {
        return text.contains("currency") || text.contains("money") || text.contains("note") || 
               text.contains("coin") || text.contains("rupee") || text.contains("how much") || 
               text.contains("identify this money") || text.contains("value of this") ||
               text.contains("traffic light") || text.contains("signal") || text.contains("red or green") || 
               text.contains("what light") || text.contains("which signal") ||
               text.contains("sign") || text.contains("board") || text.contains("bus") || 
               text.contains("route") || text.contains("written") || text.contains("symbol") || 
               text.contains("building name") || text.contains("direction") || text.contains("read this") ||
               text.contains("colour") || text.contains("color") || text.contains("shirt") || 
               text.contains("car") || text.contains("object") || text.contains("shade")
    }

    private fun handleVisualRecognitionQuery(text: String) {
        val bitmap = textureView.bitmap
        runOnUiThread { tvAliaSubtitle.text = "Analyzing visual..." }
        visualCommandRouter.routeCommand(text, bitmap) { response ->
            speakWithAlia(response, "VISUAL_RECOGNITION_RESULT")
        }
    }

    private fun handleIndoorGuidanceVoiceCommand(text: String) {
        val homeRepo = HomeMapRepository(this)
        val savedHome = homeRepo.getHomeById("house_1")

        if (savedHome == null || savedHome.rooms.isEmpty()) {
            speakWithAlia("No saved map found for House 1. Please tap Mark My Home on the main screen to map your house first.", "NO_HOUSE_MAP")
            Toast.makeText(this, "Please map your home first using Mark My Home", Toast.LENGTH_LONG).show()
            return
        }

        when {
            text.contains("reached home") || text.contains("inside house") || text.contains("inside house 1") -> {
                val roomListString = savedHome.rooms.joinToString(", ") { it.name }
                speakWithAlia("Welcome home. House 1 map loaded with ${savedHome.rooms.size} marked locations: $roomListString. Where would you like to go?", "HOME_ARRIVED")
                Toast.makeText(this, "House 1 map loaded (${savedHome.rooms.size} rooms)", Toast.LENGTH_SHORT).show()
            }

            text.contains("read") || text.contains("marked locations") || text.contains("show my home map") || text.contains("all rooms") -> {
                val roomListString = savedHome.rooms.joinToString(", ") { it.name }
                speakWithAlia("House 1 contains ${savedHome.rooms.size} marked locations: $roomListString.", "READ_LOCATIONS")
                Toast.makeText(this, "House 1 Rooms: $roomListString", Toast.LENGTH_LONG).show()
            }

            text.contains("where am i") -> {
                val currentRoomName = currentDetectedRoom?.name ?: savedHome.rooms.firstOrNull()?.name ?: "Entrance"
                speakWithAlia("You are inside House 1. Your estimated current location is $currentRoomName.", "LOCATION_ANN")
            }

            else -> {
                val targetRoom = savedHome.rooms.firstOrNull { room -> text.contains(room.name.lowercase(Locale.getDefault())) }
                if (targetRoom != null) {
                    val startRoomName = currentDetectedRoom?.name ?: savedHome.rooms.firstOrNull()?.name ?: "Entrance"
                    val announcement = "Navigating in House 1 from $startRoomName to ${targetRoom.name}. Walk forward carefully."
                    speakWithAlia(announcement, "INDOOR_NAV_START")
                    Toast.makeText(this, "Navigating to ${targetRoom.name}", Toast.LENGTH_SHORT).show()
                } else {
                    val roomNames = savedHome.rooms.joinToString(", ") { it.name }
                    speakWithAlia("House 1 map is active. Available locations are: $roomNames. Where would you like to go?", "INDOOR_NAV_PROMPT")
                }
            }
        }
    }

    private fun handleVoiceEmergencyCall() {
        if (!emergencyManager.hasEmergencyContact()) {
            speakWithAlia("No emergency contact configured in Settings. Please open Settings to add an emergency contact.", "NO_EMERGENCY_CONTACT")
            Toast.makeText(this, "Please configure Emergency Contact in Settings", Toast.LENGTH_LONG).show()
            return
        }

        val contactName = emergencyManager.getEmergencyContactName()
        speakWithAlia("Emergency command recognized. Placing call to $contactName now.", "VOICE_EMERGENCY_CALL")

        Handler(Looper.getMainLooper()).postDelayed({
            emergencyManager.escalateEmergency("Voice command emergency trigger") { success, details ->
                Log.d("VISIONGUIDE_SOS", "Voice emergency call status: $details")
            }
        }, 2500)
    }

    private fun checkApiStatus() {
        speakWithAlia("Checking my connection to the cloud. Please wait.", "API_CHECK_START")
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val working = aliaAgent.testApiConnection()
                if (working) {
                    speakWithAlia("Connection successful. Artificial intelligence is online and ready.", "API_CHECK_SUCCESS")
                } else {
                    speakWithAlia("Cloud AI is currently offline. Operating in on-device vision mode.", "API_CHECK_FAIL")
                }
            } catch (e: Exception) {
                speakWithAlia("Operating in on-device vision mode.", "API_CHECK_ERROR")
            }
        }
    }

    private fun describeScene(userQuery: String? = null) {
        runOnUiThread { tvAliaSubtitle.text = "Processing..." }
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val summary = aliaAgent.analyzeScene(latestTrackedObstacles, currentDetectedRoom?.name, userQuery)
                speakWithAlia(summary, "SCENE_SUMMARY")
            } catch (e: Exception) {
                speakWithAlia("Area in front of you detected. Please proceed with caution.", "SCENE_SUMMARY_ERROR")
            }
        }
    }

    private fun handleUberConfirmation(text: String) {
        val confirmed = listOf("yes", "confirm", "yeah", "ok", "book it", "correct", "sure", "do it")
        val cancelled = listOf("no", "cancel", "stop", "don't", "wait")
        
        if (confirmed.any { text.contains(it) }) {
            isWaitingForUberConfirmation = false
            bookUber(uberDestination)
            if (currentDetectedRoom?.name != "Front Door") startNavigatingToExit()
        } else if (cancelled.any { text.contains(it) }) {
            speakWithAlia("Uber booking cancelled.", "UBER_CANCEL")
        }
    }

    private fun activateAlia() {
        isAliaActive = true
        forceAliaProcess = true
        
        speechRecognizer?.stopListening()
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 100)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        runOnUiThread {
            if (aliaUi.visibility != View.VISIBLE) {
                aliaUi.visibility = View.VISIBLE
                tvAliaSubtitle.text = "I'm listening..."
                tvAliaTranscription.text = ""
                startAliaAnimation()
                hapticManager.stop()
            }
        }
        Handler(Looper.getMainLooper()).postDelayed({ startListening() }, 500)
    }

    private fun startAliaAnimation() {
        if (!isAliaActive) return
        
        aliaBars.animate()
            .scaleY(1.3f)
            .scaleX(1.1f)
            .setDuration(400)
            .withEndAction {
                aliaBars.animate()
                    .scaleY(0.9f)
                    .scaleX(0.95f)
                    .setDuration(450)
                    .withEndAction { startAliaAnimation() }
                    .start()
            }.start()
    }

    private fun speakWithAlia(message: String, id: String) {
        runOnUiThread {
            tvAliaSubtitle.text = "Speaking..."
            tvAliaTranscription.text = message
        }
        val params = Bundle()
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, params, id)
    }

    private fun deactivateAlia() {
        isAliaActive = false
        isWaitingForDestination = false
        isWaitingForUberConfirmation = false
        runOnUiThread {
            aliaUi.animate()
                .alpha(0f)
                .setDuration(300)
                .withEndAction { 
                    aliaUi.visibility = View.GONE
                    aliaUi.alpha = 1f
                }.start()
        }
    }

    private fun startListening() {
        if (isSpeechListening) return 
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        
        runOnUiThread { 
            try {
                Log.d("BLA_DEBUG", "SPEECH_RECOGNITION_STARTED")
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                isSpeechListening = false
            }
        }
    }

    private fun startNavigatingToExit() {
        val currentRoomId = currentDetectedRoom?.id ?: "living_room"
        val path = blueprintManager.findPath(currentRoomId, "exit")
        if (path != null) guidanceManager.setNavigationPath(path, "Front Door")
    }

    private fun handleUberVoiceCommand(text: String) {
        runOnUiThread { 
            aliaUi.visibility = View.VISIBLE
            tvAliaSubtitle.text = "Booking Mode Active"
        }
        val toIndex = text.indexOf(" to ")
        if (toIndex != -1) {
            uberDestination = text.substring(toIndex + 4).trim()
            if (uberDestination.isNotEmpty()) askForUberConfirmation() else promptForDestination()
        } else promptForDestination()
    }

    private fun promptForDestination() {
        isWaitingForDestination = true
        runOnUiThread {
            latestPlan?.let { 
                visionOverlay.updateData(it.copy(steeringAngle = 0f, suggestedAction = Action.MOVE_FORWARD), emptyList())
            } ?: visionOverlay.updateData(PathPlan(0f, 1f, Action.MOVE_FORWARD, FloatArray(0)), emptyList())
            aliaUi.visibility = View.VISIBLE
            tvAliaSubtitle.text = "Where would you like to go?"
        }
        speakWithAlia("Where would you like to go?", "DEST_ASK")
    }

    private fun askForUberConfirmation() {
        isWaitingForUberConfirmation = true
        runOnUiThread {
            latestPlan?.let { 
                visionOverlay.updateData(it.copy(steeringAngle = 0f, suggestedAction = Action.MOVE_FORWARD), emptyList())
            } ?: visionOverlay.updateData(PathPlan(0f, 1f, Action.MOVE_FORWARD, FloatArray(0)), emptyList())
            aliaUi.visibility = View.VISIBLE
            tvAliaSubtitle.text = "Confirm Uber to $uberDestination?"
        }
        speakWithAlia("I found a ride to $uberDestination. Should I confirm this booking?", "UBER_CONFIRM")
    }

    private fun performOCR() {
        val bitmap = textureView.bitmap ?: return
        speakWithAlia("Reading. Please hold still.", "OCR_START")
        ocrManager.detectText(bitmap, object : OcrManager.OcrCallback {
            override fun onTextDetected(text: String) { guidanceManager.speakOCRResult(text) }
            override fun onError(e: Exception) { speakWithAlia("Sorry, I couldn't read the text.", "OCR_ERROR") }
        })
    }

    private fun bookUber(destination: String) {
        runOnUiThread {
            aliaUi.visibility = View.VISIBLE
            tvAliaSubtitle.text = "BOOKING IN PROGRESS..."
        }
        speakWithAlia("Okay, I'm booking your ride to $destination now. One moment.", "UBER_BOOK_START")
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val ride = bookingManager.bookRide(destination)
                runOnUiThread {
                    tvAliaSubtitle.text = "RIDE CONFIRMED"
                    tvAliaTranscription.text = "${ride.carModel}\nETA: ${ride.etaMinutes} mins"
                }
                val announcement = "Success. I've booked your ride. Driver ${ride.driverName} is in a ${ride.carModel}. They will arrive in ${ride.etaMinutes} minutes."
                speakWithAlia(announcement, "UBER_BOOK_SUCCESS")
                Handler(Looper.getMainLooper()).postDelayed({ deactivateAlia() }, 8000)
            } catch (e: Exception) {
                speakWithAlia("I'm sorry, I couldn't complete the booking.", "UBER_BOOK_ERROR")
                runOnUiThread { tvAliaSubtitle.text = "BOOKING FAILED" }
            }
        }
    }

    private fun initiateHumanAssistanceCall() {
        try {
            speechRecognizer?.stopListening()
            tts?.stop()
            deactivateAlia()
            closeCamera()
        } catch (e: Exception) {
            Log.e("MainActivity", "Error preparing for call", e)
        }

        val intent = Intent(this, CallActivity::class.java).apply {
            putExtra("isCaller", true)
        }
        startActivity(intent)
    }

    private fun openProfileOrAuth() {
        SettingsHelper.showSettingsDialog(this)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK && data != null) {
            val bitmap = MediaStore.Images.Media.getBitmap(this.contentResolver, data.data)
            blueprintManager.scanBlueprintImage(bitmap)
            Toast.makeText(this, "Blueprint scanned.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun closeCamera() {
        try {
            if (::cameraDevice.isInitialized) {
                cameraDevice.close()
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error closing camera", e)
        }
    }

    override fun onResume() {
        super.onResume()
        if (textureView.isAvailable) {
            openCamera()
        }
        startListening()
        if (::fallDetectionManager.isInitialized) {
            fallDetectionManager.startMonitoring()
        }
    }

    override fun onPause() {
        super.onPause()
        speechRecognizer?.stopListening()
        closeCamera()
        if (::fallDetectionManager.isInitialized) {
            fallDetectionManager.stopMonitoring()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        closeCamera()
        try { model?.close() } catch (e: Exception) {}
        try { tts?.stop(); tts?.shutdown() } catch (e: Exception) {}
        try { hapticManager.stop() } catch (e: Exception) {}
        try { speechRecognizer?.destroy() } catch (e: Exception) {}
        try { toneGenerator?.release() } catch (e: Exception) {}
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) { runOnUiThread { speechRecognizer?.stopListening() } }
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == "ALIA_DISMISS" || utteranceId == "UBER_BOOK_SUCCESS" || utteranceId == "UBER_CANCEL") {
                        deactivateAlia()
                    }
                    runOnUiThread { startListening() }
                }
                override fun onError(utteranceId: String?) { 
                    Log.e("MainActivity", "TTS Error: $utteranceId")
                    runOnUiThread { 
                        tvAliaSubtitle.text = "Error speaking response."
                        startListening() 
                    }
                }
            })
        }
    }

    private fun launchGoogleMapsNavigation(destination: String) {
        deactivateAlia()
        val gmmIntentUri = android.net.Uri.parse("https://www.google.com/maps/search/?api=1&query=${android.net.Uri.encode(destination)}&travelmode=walking")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTI_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        }
        try {
            speakWithAlia("Opening Google Maps walking directions for $destination.", "MAPS_LAUNCH")
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    startActivity(mapIntent)
                } catch (e: Exception) {
                    val browserIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                    startActivity(browserIntent)
                }
            }, 1000)
        } catch (e: Exception) {
            speakWithAlia("Google Maps is not installed or unavailable.", "MAPS_ERROR")
        }
    }

    private fun extractOutdoorDestination(text: String): String {
        for (prefix in listOf("take me to ", "navigate to ", "i want to go to ", "find the nearest ")) {
            val index = text.indexOf(prefix)
            if (index != -1) {
                return text.substring(index + prefix.length).trim().replaceFirstChar { it.uppercase() }
            }
        }
        return ""
    }

    @SuppressLint("MissingPermission")
    private fun openCamera() {
        val cameraId = cameraManager.cameraIdList.getOrNull(0) ?: return
        cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
            override fun onOpened(p0: CameraDevice) {
                cameraDevice = p0
                val st = textureView.surfaceTexture ?: return
                val surface = Surface(st)
                val captureRequest = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                captureRequest.addTarget(surface)
                cameraDevice.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(p0: CameraCaptureSession) { p0.setRepeatingRequest(captureRequest.build(), null, null) }
                    override fun onConfigureFailed(p0: CameraCaptureSession) {}
                }, handler)
            }
            override fun onDisconnected(p0: CameraDevice) {}
            override fun onError(p0: CameraDevice, p1: Int) {}
        }, handler)
    }

    private fun checkPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = permissions.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 101)
    }

    private fun checkCameraBlockage(bitmap: Bitmap): Boolean {
        val step = 40; var total = 0L; var count = 0
        for (y in 0 until bitmap.height step step) {
            for (x in 0 until bitmap.width step step) {
                val p = bitmap.getPixel(x, y)
                total += (0.299 * Color.red(p) + 0.587 * Color.green(p) + 0.114 * Color.blue(p)).toLong()
                count++
            }
        }
        return (if (count > 0) total / count else 255) < 15
    }
}
