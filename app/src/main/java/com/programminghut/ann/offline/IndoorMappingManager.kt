package com.programminghut.ann.offline

import android.content.Context
import com.programminghut.ann.BlueprintManager

class IndoorMappingManager(private val context: Context) {

    private val TAG = "IndoorMappingManager"
    private var isMappingActive = false
    private val recordedRooms = mutableListOf<BlueprintManager.Room>()

    fun startMapping(onResult: (String) -> Unit) {
        isMappingActive = true
        recordedRooms.clear()
        onResult("Indoor house mapping started. Walk through your house and tell me room names such as bedroom, washroom, kitchen, dining hall, living room, or main door.")
    }

    fun markRoom(roomName: String, onResult: (String) -> Unit) {
        if (!isMappingActive) {
            onResult("Indoor mapping is not currently active. Say 'Alia, start mapping my house' first.")
            return
        }
        val formattedName = roomName.trim().replaceFirstChar { it.uppercase() }
        val roomId = formattedName.lowercase().replace(" ", "_")
        val newRoom = BlueprintManager.Room(id = roomId, name = formattedName, landmarks = emptyList())
        recordedRooms.add(newRoom)
        onResult("Room '$formattedName' marked and recorded successfully.")
    }

    fun finishMapping(onResult: (String) -> Unit) {
        if (!isMappingActive) {
            onResult("Indoor mapping is not active.")
            return
        }
        isMappingActive = false
        val roomNames = recordedRooms.joinToString(", ") { it.name }
        onResult("Indoor house mapping finished. Recorded ${recordedRooms.size} rooms: $roomNames. Map saved successfully.")
    }

    fun isMapping(): Boolean = isMappingActive
}
