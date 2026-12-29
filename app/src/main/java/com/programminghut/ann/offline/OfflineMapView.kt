package com.programminghut.ann.offline

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

class OfflineMapView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

    private var currentLat: Double = 12.9716
    private var currentLng: Double = 77.5946
    private var destLat: Double? = null
    private var destLng: Double? = null
    private var destName: String = ""

    private var zoomLevel: Float = 15f
    private var panX: Float = 0f
    private var panY: Float = 0f
    private var lastTouchX: Float = 0f
    private var lastTouchY: Float = 0f

    private val bgPaint = Paint().apply {
        color = Color.parseColor("#1a1a2e")
        style = Paint.Style.FILL
    }

    private val gridPaint = Paint().apply {
        color = Color.parseColor("#30475e")
        strokeWidth = 2f
        style = Paint.Style.STROKE
    }

    private val routePaint = Paint().apply {
        color = Color.parseColor("#00adb5")
        strokeWidth = 10f
        style = Paint.Style.STROKE
        isAntiAlias = true
        strokeCap = Paint.Cap.ROUND
    }

    private val userMarkerPaint = Paint().apply {
        color = Color.parseColor("#ff2e63")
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
        textSize = 32f
        isAntiAlias = true
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun updateLocation(lat: Double, lng: Double) {
        this.currentLat = lat
        this.currentLng = lng
        invalidate()
    }

    fun setRoute(route: WalkingRoute?) {
        if (route != null) {
            this.destLat = route.destinationLat
            this.destLng = route.destinationLng
            this.destName = route.destinationName
        } else {
            this.destLat = null
            this.destLng = null
            this.destName = ""
        }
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
                val dx = event.x - lastTouchX
                val dy = event.y - lastTouchY
                panX += dx
                panY += dy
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

        // 1. Draw Map Background
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // 2. Draw Grid / OSM Vector Roads (Simulated offline vector tiles)
        val gridSize = 100f * (zoomLevel / 15f)
        val startX = (panX % gridSize)
        val startY = (panY % gridSize)
        var x = startX
        while (x < w) {
            canvas.drawLine(x, 0f, x, h, gridPaint)
            x += gridSize
        }
        var y = startY
        while (y < h) {
            canvas.drawLine(0f, y, w, y, gridPaint)
            y += gridSize
        }

        // Center point on canvas
        val centerX = w / 2f + panX
        val centerY = h / 2f + panY

        // 3. Draw Route Polyline if destination is set
        if (destLat != null && destLng != null) {
            val dX = centerX + (((destLng!! - currentLng) * 50000.0).toFloat() * (zoomLevel / 15f))
            val dY = centerY - (((destLat!! - currentLat) * 50000.0).toFloat() * (zoomLevel / 15f))

            canvas.drawLine(centerX, centerY, dX, dY, routePaint)

            // Destination Marker
            canvas.drawCircle(dX, dY, 20f, destMarkerPaint)
            canvas.drawText(destName, dX + 25f, dY + 10f, textPaint)
        }

        // 4. Draw User Location Marker
        canvas.drawCircle(centerX, centerY, 24f, userMarkerPaint)
        canvas.drawCircle(centerX, centerY, 32f, routePaint.apply { strokeWidth = 4f; style = Paint.Style.STROKE })
        canvas.drawText("You", centerX + 30f, centerY + 10f, textPaint)
    }
}
