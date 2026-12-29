const express = require('express');
const { AccessToken } = require('livekit-server-sdk');
const cors = require('cors');

const app = express();
app.use(express.json());
app.use(cors());

const apiKey = "devkey";
const apiSecret = "secret";

let pairedDevices = new Map(); // userId -> helperId
let activeCalls = new Map(); // roomId -> {callerId, helperId, status}
let pairingCodes = new Map(); // code -> deviceId

app.get('/health', (req, res) => {
    res.json({ status: 'healthy', timestamp: Date.now() });
});

app.post('/api/pair', (req, res) => {
    const { deviceId, role, code } = req.body;
    if (role === 'USER') {
        const pairingCode = Math.floor(100000 + Math.random() * 900000).toString();
        pairingCodes.set(pairingCode, deviceId);
        res.json({ success: true, pairingCode });
    } else if (role === 'HELPER') {
        const userId = pairingCodes.get(code);
        if (userId) {
            pairedDevices.set(userId, deviceId);
            pairedDevices.set(deviceId, userId);
            res.json({ success: true, pairedUserId: userId });
        } else {
            res.status(400).json({ success: false, error: 'Invalid or expired pairing code' });
        }
    }
});

app.post('/api/call/invite', (req, res) => {
    const { callerId, helperId } = req.body;
    const roomId = `room_${Date.now()}`;
    activeCalls.set(roomId, { callerId, helperId, status: 'RINGING' });
    res.json({ success: true, roomId });
});

app.get('/api/call/pending/:helperId', (req, res) => {
    const helperId = req.params.helperId;
    for (let [roomId, call] of activeCalls.entries()) {
        if (call.helperId === helperId && call.status === 'RINGING') {
            return res.json({ success: true, roomId, callerId: call.callerId });
        }
    }
    res.json({ success: false, active: false });
});

app.post('/api/call/respond', (req, res) => {
    const { roomId, accept } = req.body;
    const call = activeCalls.get(roomId);
    if (call) {
        call.status = accept ? 'CONNECTED' : 'DECLINED';
        res.json({ success: true, status: call.status });
    } else {
        res.status(404).json({ success: false, error: 'Call not found' });
    }
});

app.post('/api/token', (req, res) => {
    const { roomName, participantName } = req.body;
    if (!roomName || !participantName) {
        return res.status(400).json({ error: 'Missing roomName or participantName' });
    }

    const at = new AccessToken(apiKey, apiSecret, {
        identity: participantName,
    });
    at.addGrant({ roomJoin: true, room: roomName, canPublish: true, canSubscribe: true });

    const token = at.toJwt();
    res.json({ token, wsUrl: process.env.LIVEKIT_URL || "ws://10.110.38.218:7880" });
});

const PORT = process.env.PORT || 3000;
app.listen(PORT, '0.0.0.0', () => {
    console.log(`Navigation Human Help Backend running on port ${PORT}`);
});
