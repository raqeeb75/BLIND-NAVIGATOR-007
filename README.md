# BLIND NAVIGATOR AI

**CODERED'26 Grand Finale Submission**  
An AI-powered assistive navigation system for blind and visually impaired people, combining computer vision, AR navigation, intelligent voice assistance, emergency features, and live sighted-human video assistance, powered by **Alia AI Voice Assistant**.

---

## 1. Project Overview
Navigating unfamiliar indoor and outdoor environments independently presents monumental challenges for visually impaired individuals. **BLIND NAVIGATOR AI** bridges this gap by integrating on-device computer vision perception, AR spatial corridor guidance, depth-based wall/obstacle safety analysis, offline OpenStreetMap raster map rendering and OSRM pedestrian routing, an intelligent AI voice assistant (**Alia**), Phone Recovery Mode, and 1-to-1 WebRTC live video assistance with sighted helpers.

---

## 2. Core Implemented Features & Verified Status
1. **Centralized Safety Decision Engine & Wall Detection**:
   - Detects plain white/yellow walls, closed doors, cupboards, glass doors, and unknown obstacles without relying solely on object classification.
   - Enforces a 3-state navigation model (`CLEAR`, `CAUTION`, `STOP`), immediately suppressing forward movement and announcing *"Obstacle ahead. Stop."* when blocked.
2. **Alia AI Voice Assistant**:
   - Fully interactive offline speech recognition and Text-to-Speech engine.
   - Natural voice command routing for vision queries, object recognition, currency detection, signboard OCR, indoor room navigation, and emergency SOS.
3. **Alia Maps & Offline OSRM Pedestrian Routing**:
   - Native OpenStreetMap raster tile renderer (`AliaMapView`).
   - SQLite offline database and FOSSGIS OSRM pedestrian routing engine parsing GeoJSON geometry to guide users along actual walkways.
4. **Genuine 3D Indoor House Mapping & Room-to-Room AR Navigation**:
   - Extends "Mark My Home" to record indoor room nodes (Bedroom, Washroom, Kitchen, Living Room, Dining Hall, Main Door) and physical connecting pathways.
   - Graph pathfinding (Dijkstra / A*) with world-anchored 3D AR guidance lines.
5. **Get Human Help Live Video Assistance**:
   - One-to-one real-time WebRTC video calling between a visually impaired Navigation User and a Sighted Helper.
   - Shares rear-camera surroundings, two-way audio, speakerphone, mute, and camera switching.
6. **Alia Phone Recovery Mode**:
   - Automatic drop detection via accelerometer/gyroscope free-fall and impact analysis.
   - Triggers repeated audible alarm beeps, voice announcements, and vibration so users can locate dropped phones independently.

---

## 3. Technology Stack & System Architecture
- **Language**: Kotlin & Java
- **UI / Views**: Material 3, Android Views, Custom AR Canvas overlays (`VisionOverlayView`, `AliaMapView`)
- **Computer Vision & AI**: TensorFlow Lite (SSD MobileNet), ML Kit Text Recognition (OCR), offline NLP intent routing
- **Spatial & Sensors**: ARCore depth principles, Android SensorManager (Accelerometer, Gyroscope)
- **Mapping & Routing**: OpenStreetMap raster tiles, SQLite offline spatial database, OSRM pedestrian routing
- **Video Assistance & Signaling**: WebRTC (`org.webrtc`), Node.js & Express local signaling backend (`server/server.js`)

---

## 4. Installation & Android Studio Build Instructions
1. Clone the repository:
   ```bash
   git clone https://github.com/<your-username>/BLIND-NAVIGATOR-AI.git
   ```
2. Open the project in **Android Studio** (Hedgehog / Iguana or newer).
3. Ensure **Android SDK 34** and **Gradle 8.5** are configured.
4. Build the debug APK via Gradle:
   ```bash
   ./gradlew assembleDebug
   ```
5. Install the APK on your Android device:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

---

## 5. Video-Call Server Setup
To run the 1-to-1 live video assistance feature between two devices on the same Wi-Fi network:
1. Navigate to the `server/` directory on your development machine.
2. Run the one-click startup script:
   ```cmd
   server\start-human-help.bat
   ```
   *(This automatically installs Node.js backend dependencies, detects your local Wi-Fi LAN IP, and starts the signaling server).*
3. To stop the server when finished:
   ```cmd
   server\stop-human-help.bat
   ```

---

## 6. Testing, Validation & Future Scope
- **50-Scenario Practical Test Database**: Evaluated across 7 test groups covering walls, doors, obstacles, mounting angles, stairs, lighting, everyday assistance, and system integrations.
- **Performance Latency**: Sub-75ms frame-to-warning latency for instant hazard mitigation.
- **Future Scope**: Commercial cloud deployment, multi-floor indoor SLAM reconstruction, wearable haptic feedback bands, and smart cane sensor integration.
