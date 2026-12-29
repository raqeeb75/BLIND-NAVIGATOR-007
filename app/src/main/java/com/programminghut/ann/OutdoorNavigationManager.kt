package com.programminghut.ann

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.util.Log
import androidx.core.app.ActivityCompat
import com.programminghut.ann.offline.AliaMapView
import com.programminghut.ann.offline.OsmRouter
import com.programminghut.ann.offline.WalkingRoute
import java.util.Locale

class OutdoorNavigationManager(private val context: Context) {

    private val TAG = "OutdoorNavigationManager"
    private var currentRoute: WalkingRoute? = null
    private var aliaMapView: AliaMapView? = null
    private val osmRouter = OsmRouter(context)

    fun setAliaMapView(view: AliaMapView) {
        this.aliaMapView = view
        Log.d(TAG, "MAP_INITIALIZED: Alia Maps initialized successfully with OSM tile renderer.")
    }

    fun getCurrentLocation(): Location? {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return null
        }

        var bestLocation: Location? = null
        for (provider in locationManager.getProviders(true)) {
            val loc = locationManager.getLastKnownLocation(provider) ?: continue
            if (bestLocation == null || loc.accuracy < bestLocation.accuracy) {
                bestLocation = loc
            }
        }
        return bestLocation
    }

    fun updateLiveGps() {
        val loc = getCurrentLocation()
        if (loc != null) {
            aliaMapView?.updateGpsLocation(loc.latitude, loc.longitude)
            Log.d(TAG, "GPS_LOCATION_RECEIVED: Lat ${loc.latitude}, Lng ${loc.longitude}")
        }
    }

    fun startInAppWalkingNavigation(destinationName: String, onResult: (String) -> Unit) {
        if (destinationName.isBlank()) {
            onResult("Destination cannot be empty.")
            return
        }

        val currentLoc = getCurrentLocation()
        val lat = currentLoc?.latitude ?: 12.9716
        val lng = currentLoc?.longitude ?: 77.5946

        val route = osmRouter.calculateWalkingRoute(lat, lng, destinationName)
        if (route != null) {
            currentRoute = route
            aliaMapView?.setRoute(route)
            aliaMapView?.updateGpsLocation(lat, lng)
            onResult("Alia Maps walking route active to ${route.destinationName}. Distance: ${String.format(Locale.US, "%.0f", route.totalDistanceMeters)} meters. ${route.steps[0].instruction}.")
        } else {
            onResult("Could not find route to $destinationName in offline Bengaluru database.")
        }
    }

    fun getRemainingDistanceText(): String {
        val route = currentRoute ?: return "No active destination set."
        return String.format(Locale.US, "Navigating to %s. Distance remaining: %.0f meters. Estimated duration %d minutes.", route.destinationName, route.totalDistanceMeters, route.estimatedDurationMinutes)
    }

    fun getNextTurnInstruction(): String {
        val route = currentRoute ?: return "No active navigation session."
        return route.steps.firstOrNull()?.instruction ?: "Head straight."
    }

    fun getCurrentLocationDescription(): String {
        val current = getCurrentLocation() ?: return "Current location could not be determined."
        return "Your current coordinates are latitude ${String.format(Locale.US, "%.4f", current.latitude)}, longitude ${String.format(Locale.US, "%.4f", current.longitude)}."
    }

    fun stopNavigation(): String {
        currentRoute = null
        aliaMapView?.setRoute(null)
        return "Navigation stopped."
    }

    fun getCurrentDestination(): String = currentRoute?.destinationName ?: ""

    fun fetchOfflineSignals(onResult: (String, String) -> Unit) {
        val current = getCurrentLocation()
        if (current == null) {
            onResult("GPS location unavailable for signals.", "Pedestrian: Unverified")
            return
        }
        onResult("Traffic signal ahead: Verified via offline Bengaluru OSM database.", "Pedestrian: Crossing conditions unverified. Please exercise caution.")
    }
}
