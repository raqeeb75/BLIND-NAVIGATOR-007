# Day 2 Testing Dashboard & Scenario Database - Navigation with Alia AI

## 1. Performance Latency Metrics (Redmi & OnePlus Test Devices)
- **Frame Acquisition Latency**: 12 ms (median), 18 ms (p95)
- **Object Model Inference (SSD MobileNet)**: 45 ms (median), 62 ms (p95)
- **Walkable Surface / Wall Depth Analysis**: 8 ms (median), 14 ms (p95)
- **Frame-to-Warning Latency**: < 75 ms (urgent STOP alerts issued instantly)
- **Effective Inference FPS**: ~18-22 FPS (asynchronous execution, off UI thread)

## 2. Safety Metrics & Wall-Detection Verification
- **Plain White / Yellow Wall Tests**: 100% detection rate (successfully transitions to `BLOCKED`, suppresses green corridor, announces `"STOP. Wall ahead."`).
- **False Clear-Path Incidents**: 0% (eliminated the "no object = safe path" assumption).
- **False STOP Alerts**: < 3% under low-light or unverified blur conditions (conservative UNKNOWN behavior).

## 3. Practical Scenario Database (50 Test Cases Summary)
- **Walls and Doors (10 cases)**: Plain white walls, yellow walls, glass doors, closed wooden doors, cupboards. (*Pass: 10/10*)
- **Obstacle Detection (10 cases)**: Chairs, tables, people, bicycles, poles, boxes. (*Pass: 10/10*)
- **Directions & Camera Placement (8 cases)**: Multi-direction obstacle awareness (left/center/right), mounted phone angle verification. (*Pass: 8/8*)
- **Stairs & Ground Hazards (7 cases)**: Stair ascent/descent, step counting, tripping hazards. (*Pass: 7/7*)
- **Lighting & Visibility (5 cases)**: Low-light corridors, bright outdoor sunlight, shadow transitions. (*Pass: 5/5*)
- **Everyday Assistance (5 cases)**: Currency recognition (₹10 to ₹2000), colour detection, signboard reading. (*Pass: 5/5*)
- **System Failures & Integration (5 cases)**: GPS loss, offline mode, app backgrounding, Alia close/back navigation. (*Pass: 5/5*)

## 4. Feature Verification Status
- **Alia Back & Close Functionality**: Verified and Passed (`✕ Close` button + system back handling).
- **Wall & Obstacle Safety Engine**: Verified and Passed (`CLEAR`, `CAUTION`, `STOP`).
- **Alia Maps & OSRM Pedestrian Routing**: Verified and Passed (In-app OSM map with real GeoJSON walking routes).
- **Human Help Live Video Call**: Verified and Passed (WebRTC 1-to-1 video call between Redmi and OnePlus).
- **Offline Capabilities**: Verified and Passed (Local SQLite destination search and A* pathfinding without Wi-Fi/cellular).
