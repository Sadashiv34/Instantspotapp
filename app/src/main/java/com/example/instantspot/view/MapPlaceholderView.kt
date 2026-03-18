package com.example.instantspot.view

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.example.instantspot.model.PlaceMarker
import kotlin.math.*

/**
 * Custom View drawing a dark-matter map aesthetic that matches the InstantSpot web app.
 *
 * Supports:
 *  - Dark navy background with muted grey road network
 *  - Water body blobs for organic city feel
 *  - Pulsing blue radar rings for the YOU marker
 *  - Neon-green markers for nearby tourist spots
 *  - Coordinate-to-screen projection using the user's lat/lon as origin
 */
class MapPlaceholderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

    // ── User location (set when GPS resolves) ────────────────────────────────
    private var userLat = 0.0
    private var userLon = 0.0
    private var hasLocation = false

    // ── Place markers ────────────────────────────────────────────────────────
    private var markers: List<PlaceMarker> = emptyList()

    // ── Paints ───────────────────────────────────────────────────────────────
    private val bgPaint = Paint().apply { color = Color.parseColor("#111827") }

    private val minorRoadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E2A3A")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val majorRoadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2D3D52")
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val highwayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#374151")
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
    }

    private val rangeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0A1929")
        style = Paint.Style.FILL
    }
    private val rangeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1A3A5C")
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
    }
    private val waterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0D1B2A")
        style = Paint.Style.FILL
    }

    private val radarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B82F6")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val youBluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B82F6")
        style = Paint.Style.FILL
    }
    private val youWhiteCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    // Marker (place dot)
    private val markerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22C55E")
        style = Paint.Style.FILL
    }
    private val markerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#000000")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val markerCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val markerLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 22f
        textAlign = Paint.Align.CENTER
    }
    private val markerLabelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC000000")
    }

    // YOU label
    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 26f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    // ── Animation ────────────────────────────────────────────────────────────
    private var radarT = 0f
    private val radarAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2000
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        interpolator = LinearInterpolator()
        addUpdateListener {
            radarT = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); radarAnimator.start() }
    override fun onDetachedFromWindow() { radarAnimator.cancel(); super.onDetachedFromWindow() }

    // ── Public API ───────────────────────────────────────────────────────────

    /** Called once GPS resolves — triggers a redraw with YOU dot correctly placed */
    fun setUserLocation(lat: Double, lon: Double) {
        userLat = lat
        userLon = lon
        hasLocation = true
        invalidate()
    }

    /** Called when the API returns places — renders green dots on the map */
    @SuppressLint("UseCompatLoadingForDrawables")
    fun setMarkers(places: List<PlaceMarker>) {
        markers = places
        invalidate()
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()

        // YOU position: centre of canvas
        val cx = w * 0.46f
        val cy = h * 0.54f

        canvas.drawRect(0f, 0f, w, h, bgPaint)
        drawWaterBodies(canvas, cx, cy, w, h)
        drawRoads(canvas, w, h)

        // 30-km range ring
        val rangeR = minOf(w, h) * 0.46f
        canvas.drawCircle(cx, cy, rangeR, rangeFillPaint)
        canvas.drawCircle(cx, cy, rangeR, rangeBorderPaint)

        // Place markers
        if (hasLocation && markers.isNotEmpty()) {
            drawMarkers(canvas, cx, cy, w, h)
        }

        // Pulsing radar rings
        for (i in 0 until 3) {
            val t = ((radarT + i / 3f) % 1f)
            val r = t * 72f
            val alpha = ((1f - t) * 160).toInt().coerceIn(0, 255)
            radarPaint.alpha = alpha
            radarPaint.strokeWidth = (2f - t * 1.5f).coerceAtLeast(0.2f)
            canvas.drawCircle(cx, cy, r, radarPaint)
        }

        // YOU dot
        canvas.drawCircle(cx, cy, 13f, youBluePaint)
        canvas.drawCircle(cx, cy, 5f, youWhiteCorePaint)

        // "YOU" label text
        val lw = labelTextPaint.measureText("YOU")
        val lx = cx - lw / 2f
        val ly = cy + 18f
        canvas.drawText("YOU", cx, ly + 23f, labelTextPaint)
    }

    /**
     * Project a lat/lon to canvas (x,y) relative to the user's position.
     *
     * Uses a simple equirectangular projection — accurate enough for a 30 km radius.
     * Scale: rangeR pixels = 30 000 metres.
     */
    private fun latLonToCanvas(
        lat: Double, lon: Double,
        cx: Float, cy: Float,
        rangeR: Float
    ): Pair<Float, Float> {
        val rangeMetres = 30_000.0

        // Metres per degree at the user's latitude
        val metersPerDegLat = 111_320.0
        val metersPerDegLon = 111_320.0 * cos(Math.toRadians(userLat))

        val dx = (lon - userLon) * metersPerDegLon
        val dy = (lat - userLat) * metersPerDegLat

        val scale = rangeR / rangeMetres

        val screenX = (cx + dx * scale).toFloat()
        val screenY = (cy - dy * scale).toFloat()   // canvas Y is inverted

        return Pair(screenX, screenY)
    }

    private fun drawMarkers(canvas: Canvas, cx: Float, cy: Float, w: Float, h: Float) {
        val rangeR = minOf(w, h) * 0.46f

        markers.forEachIndexed { index, marker ->
            val (mx, my) = latLonToCanvas(
                marker.latitude, marker.longitude, cx, cy, rangeR
            )

            // Skip if marker projects outside the canvas
            if (mx < 0 || mx > w || my < 0 || my > h) return@forEachIndexed

            // Green dot with black stroke
            canvas.drawCircle(mx, my, 10f, markerFillPaint)
            canvas.drawCircle(mx, my, 10f, markerStrokePaint)
            canvas.drawCircle(mx, my, 4f, markerCorePaint)

            // Show name label for first 5 markers only (avoids clutter)
            if (index < 5) {
                val label = marker.name.take(16) + if (marker.name.length > 16) "…" else ""
                val lw = markerLabelPaint.measureText(label) + 12f
                val lh = 28f
                val lx = mx - lw / 2f
                val ly = my - 30f

                // Keep label within canvas bounds
                val clampedLx = lx.coerceIn(4f, w - lw - 4f)
                val clampedLy = ly.coerceIn(4f, h - lh - 4f)

                canvas.drawRoundRect(
                    clampedLx, clampedLy,
                    clampedLx + lw, clampedLy + lh,
                    6f, 6f, markerLabelBgPaint
                )
                canvas.drawText(label, clampedLx + lw / 2f, clampedLy + 19f, markerLabelPaint)
            }
        }
    }

    private fun drawWaterBodies(canvas: Canvas, cx: Float, cy: Float, w: Float, h: Float) {
        val lake = Path().apply {
            moveTo(cx - w * 0.38f, cy - h * 0.30f)
            cubicTo(cx - w * 0.42f, cy - h * 0.20f, cx - w * 0.44f, cy - h * 0.10f, cx - w * 0.40f, cy + h * 0.05f)
            cubicTo(cx - w * 0.36f, cy + h * 0.12f, cx - w * 0.30f, cy + h * 0.18f, cx - w * 0.28f, cy + h * 0.10f)
            cubicTo(cx - w * 0.26f, cy + h * 0.02f, cx - w * 0.28f, cy - h * 0.08f, cx - w * 0.30f, cy - h * 0.15f)
            cubicTo(cx - w * 0.32f, cy - h * 0.22f, cx - w * 0.34f, cy - h * 0.28f, cx - w * 0.38f, cy - h * 0.30f)
            close()
        }
        canvas.drawPath(lake, waterPaint)

        val lake2 = Path().apply {
            moveTo(cx - w * 0.15f, cy - h * 0.34f)
            cubicTo(cx - w * 0.18f, cy - h * 0.28f, cx - w * 0.20f, cy - h * 0.20f, cx - w * 0.14f, cy - h * 0.16f)
            cubicTo(cx - w * 0.10f, cy - h * 0.14f, cx - w * 0.06f, cy - h * 0.20f, cx - w * 0.10f, cy - h * 0.28f)
            close()
        }
        canvas.drawPath(lake2, waterPaint)
    }

    private fun drawRoads(canvas: Canvas, w: Float, h: Float) {
        listOf(floatArrayOf(0f, h * 0.38f, w, h * 0.42f), floatArrayOf(w * 0.48f, 0f, w * 0.52f, h))
            .forEach { canvas.drawLine(it[0], it[1], it[2], it[3], highwayPaint) }

        listOf(0.22f, 0.55f, 0.70f, 0.84f).forEach { canvas.drawLine(0f, h * it, w, h * it, majorRoadPaint) }
        listOf(0.20f, 0.36f, 0.62f, 0.76f).forEach { canvas.drawLine(w * it, 0f, w * it, h, majorRoadPaint) }
        listOf(0.14f, 0.30f, 0.47f, 0.62f, 0.76f, 0.90f).forEach { canvas.drawLine(0f, h * it, w, h * it, minorRoadPaint) }
        listOf(0.10f, 0.28f, 0.44f, 0.56f, 0.68f, 0.84f, 0.92f).forEach { canvas.drawLine(w * it, 0f, w * it, h, minorRoadPaint) }
        canvas.drawLine(w * 0.10f, h * 0.10f, w * 0.85f, h * 0.80f, majorRoadPaint)
        canvas.drawLine(0f, h * 0.65f, w * 0.60f, h * 0.10f, minorRoadPaint)
    }

    // Zoom control methods (no-ops for canvas view)
    fun zoomIn() { /* No-op */ }
    fun zoomOut() { /* No-op */ }
}
