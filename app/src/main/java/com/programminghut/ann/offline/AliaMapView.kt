package com.programminghut.ann.offline

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.InputStream
import kotlin.math.*

class AliaMapView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    // 1. Actual GPS User Location (Only updated by GPS callbacks)
    private var gpsLat: Double = 12.9716
    private var gpsLng: Double = 77.5946

    // 2. Map Camera Center & Zoom (Updated by map pan/zoom gestures)
    private var camLat: Double = 12.9716
    private var camLng: Double = 77.5946
    private var zoom: Int = 15

    // 3. Destination & Route Geometry
    private var destLat: Double? = null
    private var destLng: Double? = null
    private var destName: String = ""
    private var routePoints: List<Pair<Double, Double>> = emptyList()

    private var isFollowUser: Boolean = true
    private var lastTouchX: Float = 0f
    private var lastTouchY: Float = 0f

    private val tileCache = mutableMapOf<String, Bitmap>()
    private val client = OkHttpClient()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val routePaint = Paint().apply {
        color = Color.parseColor("#00adb5")
        strokeWidth = 14f
        style = Paint.Style.STROKE
        isAntiAlias = true
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val userMarkerPaint = Paint().apply {
        color = Color.parseColor("#ff2e63")
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val userAccuracyPaint = Paint().apply {
        color = Color.parseColor("#33ff2e63")
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val destMarkerPaint = Paint().apply {
        color = Color.parseColor("#f0a500")
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private val textPaint = Paint().apply {
        color = Color.WHITE
        textSize = 36f
        isAntiAlias = true
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(6f, 0f, 0f, Color.BLACK)
    }

    fun updateGpsLocation(lat: Double, lng: Double) {
        this.gpsLat = lat
        this.gpsLng = lng
        if (isFollowUser) {
            this.camLat = lat
            this.camLng = lng
        }
        invalidate()
    }

    fun setRoute(route: WalkingRoute?) {
        if (route != null) {
            this.destLat = route.destinationLat
            this.destLng = route.destinationLng
            this.destName = route.destinationName
            this.routePoints = route.geometryCoordinates
            this.camLat = route.destinationLat
            this.camLng = route.destinationLng
            this.isFollowUser = false
        } else {
            this.destLat = null
            this.destLng = null
            this.destName = ""
            this.routePoints = emptyList()
        }
        invalidate()
    }

    fun recenterOnUser() {
        this.isFollowUser = true
        this.camLat = gpsLat
        this.camLng = gpsLng
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                isFollowUser = false
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                
                val tileSize = 256.0
                val centerTileX = lonToTileX(camLng, zoom)
                val centerTileY = latToTileY(camLat, zoom)

                val newTileX = centerTileX - dx.toDouble() / tileSize
                val newTileY = centerTileY - dy.toDouble() / tileSize

                camLng = tileXToLon(newTileX, zoom)
                camLat = tileYToLat(newTileY, zoom)

                lastTouchX = event.x
                lastTouchY = event.y
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f) return

        val tileSize = 256.0
        val centerTileX = lonToTileX(camLng, zoom)
        val centerTileY = latToTileY(camLat, zoom)

        val startTileX = floor(centerTileX - (w / 2) / tileSize).toInt()
        val endTileX = ceil(centerTileX + (w / 2) / tileSize).toInt()
        val startTileY = floor(centerTileY - (h / 2) / tileSize).toInt()
        val endTileY = ceil(centerTileY + (h / 2) / tileSize).toInt()
        val numTiles = 1 shl zoom

        // 1. Render OSM Tiles
        for (tx in startTileX..endTileX) {
            for (ty in startTileY..endTileY) {
                if (ty < 0 || ty >= numTiles) continue
                val wrappedTx = (tx % numTiles + numTiles) % numTiles
                val tileKey = "$zoom/$wrappedTx/$ty"
                
                val screenX = ((wrappedTx - centerTileX) * tileSize + w / 2).toFloat()
                val screenY = ((ty - centerTileY) * tileSize + h / 2).toFloat()

                val bitmap = tileCache[tileKey]
                if (bitmap != null) {
                    canvas.drawBitmap(bitmap, screenX, screenY, null)
                } else {
                    loadTile(zoom, wrappedTx, ty, tileKey)
                    canvas.drawRect(screenX, screenY, screenX + tileSize.toFloat(), screenY + tileSize.toFloat(), Paint().apply { color = Color.parseColor("#1a1a2e") })
                }
            }
        }

        // 2. Draw Full Route Geometry Polyline
        if (routePoints.isNotEmpty()) {
            val path = Path()
            for ((index, pt) in routePoints.withIndex()) {
                val ptTileX = lonToTileX(pt.first, zoom)
                val ptTileY = latToTileY(pt.second, zoom)
                val ptScreenX = ((ptTileX - centerTileX) * tileSize + w / 2).toFloat()
                val ptScreenY = ((ptTileY - centerTileY) * tileSize + h / 2).toFloat()

                if (index == 0) path.moveTo(ptScreenX, ptScreenY) else path.lineTo(ptScreenX, ptScreenY)
            }
            canvas.drawPath(path, routePaint)
        } else if (destLat != null && destLng != null) {
            val userTileX = lonToTileX(gpsLng, zoom)
            val userTileY = latToTileY(gpsLat, zoom)
            val destTileX = lonToTileX(destLng!!, zoom)
            val destTileY = latToTileY(destLat!!, zoom)

            val uX = ((userTileX - centerTileX) * tileSize + w / 2).toFloat()
            val uY = ((userTileY - centerTileY) * tileSize + h / 2).toFloat()
            val dX = ((destTileX - centerTileX) * tileSize + w / 2).toFloat()
            val dY = ((destTileY - centerTileY) * tileSize + h / 2).toFloat()

            canvas.drawLine(uX, uY, dX, dY, routePaint)
        }

        // 3. Draw Destination Marker
        if (destLat != null && destLng != null) {
            val destTileX = lonToTileX(destLng!!, zoom)
            val destTileY = latToTileY(destLat!!, zoom)
            val destScreenX = ((destTileX - centerTileX) * tileSize + w / 2).toFloat()
            val destScreenY = ((destTileY - centerTileY) * tileSize + h / 2).toFloat()

            canvas.drawCircle(destScreenX, destScreenY, 24f, destMarkerPaint)
            canvas.drawText(destName, destScreenX + 30f, destScreenY + 10f, textPaint)
        }

        // 4. Draw GPS User Location Marker at exact geographic coordinates
        val userTileX = lonToTileX(gpsLng, zoom)
        val userTileY = latToTileY(gpsLat, zoom)
        val userScreenX = ((userTileX - centerTileX) * tileSize + w / 2).toFloat()
        val userScreenY = ((userTileY - centerTileY) * tileSize + h / 2).toFloat()

        canvas.drawCircle(userScreenX, userScreenY, 45f, userAccuracyPaint)
        canvas.drawCircle(userScreenX, userScreenY, 26f, userMarkerPaint)
        canvas.drawCircle(userScreenX, userScreenY, 36f, routePaint.apply { strokeWidth = 6f; style = Paint.Style.STROKE })
        canvas.drawText("You", userScreenX + 40f, userScreenY + 10f, textPaint)
    }

    private fun loadTile(z: Int, x: Int, y: Int, key: String) {
        scope.launch {
            try {
                val url = "https://tile.openstreetmap.org/$z/$x/$y.png"
                val request = Request.Builder().url(url).header("User-Agent", "NavigationAliaApp/1.0").build()
                val response = client.newCall(request).execute()
                val inputStream: InputStream? = response.body?.byteStream()
                if (inputStream != null) {
                    val bitmap = BitmapFactory.decodeStream(inputStream)
                    if (bitmap != null) {
                        tileCache[key] = bitmap
                        withContext(Dispatchers.Main) { invalidate() }
                    }
                }
            } catch (e: Exception) {}
        }
    }

    private fun lonToTileX(lon: Double, z: Int): Double = (lon + 180.0) / 360.0 * (1 shl z)
    private fun latToTileY(lat: Double, z: Int): Double {
        val latRad = Math.toRadians(lat)
        return (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * (1 shl z)
    }
    private fun tileXToLon(x: Double, z: Int): Double = x / (1 shl z) * 360.0 - 180.0
    private fun tileYToLat(y: Double, z: Int): Double {
        val n = PI - 2.0 * PI * y / (1 shl z)
        return Math.toDegrees(atan(sinh(n)))
    }
}
