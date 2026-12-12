package com.example.inputmapper.ui.editor

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.example.inputmapper.mapping.zones.MappingZone
import com.example.inputmapper.mapping.zones.NormRect
import com.example.inputmapper.mapping.zones.ZoneType
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Visual mapping editor: draw zones, select, drag, and resize.
 * Coordinates are normalized 0..1 against this view's size.
 */
class MappingCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface Listener {
        fun onZoneSelected(zoneId: String?)
        fun onZoneMoved(zoneId: String, rect: NormRect)
        fun onZoneResized(zoneId: String, rect: NormRect)
        fun onEmptyTap(nx: Float, ny: Float)
    }

    var listener: Listener? = null

    private var zones: List<MappingZone> = emptyList()
    private var selectedId: String? = null

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        alpha = 90
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    private val selectedStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = Color.WHITE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(40, 255, 255, 255)
        strokeWidth = 1f
    }
    private val bgPaint = Paint().apply { color = Color.rgb(15, 21, 21) }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private enum class DragMode { NONE, MOVE, RESIZE }
    private var dragMode = DragMode.NONE
    private var activeId: String? = null
    private var lastX = 0f
    private var lastY = 0f
    private val handleSizePx = 36f

    fun setZones(list: List<MappingZone>, selected: String?) {
        zones = list
        selectedId = selected
        invalidate()
    }

    fun setSelected(id: String?) {
        selectedId = id
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Light grid
        val step = min(w, h) / 10f
        var gx = 0f
        while (gx <= w) {
            canvas.drawLine(gx, 0f, gx, h, gridPaint)
            gx += step
        }
        var gy = 0f
        while (gy <= h) {
            canvas.drawLine(0f, gy, w, gy, gridPaint)
            gy += step
        }

        for (z in zones) {
            if (!z.enabled) continue
            val r = toPixel(z.rect)
            fillPaint.color = colorFor(z.type)
            strokePaint.color = colorFor(z.type)
            canvas.drawRoundRect(r, 12f, 12f, fillPaint)
            canvas.drawRoundRect(r, 12f, 12f, strokePaint)
            val label = buildString {
                append(z.name)
                if (z.keyCodes.isNotEmpty()) {
                    append(" [")
                    append(z.keyCodes.joinToString(",") { keyLabel(it) })
                    append("]")
                }
            }
            canvas.drawText(
                label,
                r.centerX(),
                r.centerY() + textPaint.textSize / 3f,
                textPaint
            )
            if (z.id == selectedId) {
                canvas.drawRoundRect(r, 12f, 12f, selectedStroke)
                // Resize handle bottom-right
                canvas.drawCircle(r.right, r.bottom, handleSizePx / 2f, handlePaint)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val sel = zones.find { it.id == selectedId }
                if (sel != null) {
                    val r = toPixel(sel.rect)
                    if (hypot(x - r.right, y - r.bottom) <= handleSizePx) {
                        dragMode = DragMode.RESIZE
                        activeId = sel.id
                        lastX = x
                        lastY = y
                        return true
                    }
                }
                // Hit-test topmost zone
                val hit = zones.asReversed().firstOrNull {
                    it.enabled && toPixel(it.rect).contains(x, y)
                }
                if (hit != null) {
                    selectedId = hit.id
                    listener?.onZoneSelected(hit.id)
                    dragMode = DragMode.MOVE
                    activeId = hit.id
                    lastX = x
                    lastY = y
                    invalidate()
                    return true
                } else {
                    selectedId = null
                    listener?.onZoneSelected(null)
                    listener?.onEmptyTap(x / width, y / height)
                    dragMode = DragMode.NONE
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val id = activeId ?: return true
                val zone = zones.find { it.id == id } ?: return true
                val dx = (x - lastX) / width
                val dy = (y - lastY) / height
                lastX = x
                lastY = y
                when (dragMode) {
                    DragMode.MOVE -> {
                        val nr = zone.rect.copy(
                            x = (zone.rect.x + dx).coerceIn(0f, 1f - zone.rect.w),
                            y = (zone.rect.y + dy).coerceIn(0f, 1f - zone.rect.h)
                        )
                        listener?.onZoneMoved(id, nr)
                    }
                    DragMode.RESIZE -> {
                        val nw = max(0.04f, min(1f - zone.rect.x, zone.rect.w + dx))
                        val nh = max(0.04f, min(1f - zone.rect.y, zone.rect.h + dy))
                        val nr = zone.rect.copy(w = nw, h = nh)
                        listener?.onZoneResized(id, nr)
                    }
                    else -> {}
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragMode = DragMode.NONE
                activeId = null
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun toPixel(rect: NormRect): RectF {
        return RectF(
            rect.x * width,
            rect.y * height,
            (rect.x + rect.w) * width,
            (rect.y + rect.h) * height
        )
    }

    private fun colorFor(type: ZoneType): Int = when (type) {
        ZoneType.KEY -> Color.rgb(100, 140, 255)
        ZoneType.LOOK -> Color.rgb(255, 160, 60)
        ZoneType.ANALOG -> Color.rgb(80, 200, 120)
        ZoneType.FREE_LOOK -> Color.rgb(200, 100, 220)
        ZoneType.MACRO -> Color.rgb(240, 90, 90)
        ZoneType.PASSTHROUGH -> Color.rgb(160, 160, 160)
        ZoneType.SCROLL -> Color.rgb(80, 190, 220)
    }

    private fun keyLabel(code: Int): String {
        return try {
            android.view.KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
        } catch (_: Exception) {
            code.toString()
        }
    }
}
