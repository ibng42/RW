package com.example.inputmapper.service.overlay

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Visual-only crosshair drawn on top of other apps. Reads the values saved by
 * [OverlaySettingsPanel] and follows them live. It is not touchable, so it never
 * intercepts or injects input.
 */
class CrosshairOverlay(
    private val context: Context,
    private val windowManager: WindowManager
) {
    private val density = context.resources.displayMetrics.density
    private val prefs = context.getSharedPreferences(OverlaySettingsPanel.PREFS, Context.MODE_PRIVATE)
    private var view: CrosshairView? = null
    private var params: WindowManager.LayoutParams? = null

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }

    fun start() {
        prefs.registerOnSharedPreferenceChangeListener(listener)
        refresh()
    }

    fun stop() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
        remove()
    }

    private fun refresh() {
        if (!prefs.getBoolean(OverlaySettingsPanel.KEY_CROSSHAIR_ON, false)) {
            remove()
            return
        }
        val x = (prefs.getInt(OverlaySettingsPanel.KEY_CROSS_X, 0) * density).toInt()
        val y = (prefs.getInt(OverlaySettingsPanel.KEY_CROSS_Y, 0) * density).toInt()
        val style = prefs.getInt(OverlaySettingsPanel.KEY_CROSS_STYLE, 0)
        val existing = view
        if (existing == null) {
            val v = CrosshairView(context, density).also { it.style = style }
            val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            val size = (64 * density).toInt()
            val lp = WindowManager.LayoutParams(
                size, size, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
                this.x = x
                this.y = y
            }
            try {
                windowManager.addView(v, lp)
                view = v
                params = lp
            } catch (_: Exception) { }
        } else {
            existing.style = style
            params?.let {
                it.x = x
                it.y = y
                try { windowManager.updateViewLayout(existing, it) } catch (_: Exception) { }
            }
        }
    }

    private fun remove() {
        view?.let { try { windowManager.removeView(it) } catch (_: Exception) { } }
        view = null
        params = null
    }

    private class CrosshairView(context: Context, private val density: Float) : View(context) {
        var style: Int = 0
            set(value) { field = value; invalidate() }

        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF21F1A8.toInt()
            this.style = Paint.Style.STROKE
            strokeWidth = 2f * density
            strokeCap = Paint.Cap.ROUND
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF21F1A8.toInt()
            this.style = Paint.Style.FILL
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val arm = 12f * density
            val gap = 4f * density
            when (style) {
                0 -> { // plus
                    canvas.drawLine(cx - arm, cy, cx + arm, cy, stroke)
                    canvas.drawLine(cx, cy - arm, cx, cy + arm, stroke)
                }
                1 -> { // ring + dot
                    canvas.drawCircle(cx, cy, arm, stroke)
                    canvas.drawCircle(cx, cy, 2f * density, fill)
                }
                2 -> canvas.drawCircle(cx, cy, 3.5f * density, fill) // dot
                else -> { // plus with centre gap
                    canvas.drawLine(cx - arm, cy, cx - gap, cy, stroke)
                    canvas.drawLine(cx + gap, cy, cx + arm, cy, stroke)
                    canvas.drawLine(cx, cy - arm, cx, cy - gap, stroke)
                    canvas.drawLine(cx, cy + gap, cx, cy + arm, stroke)
                }
            }
        }
    }
}
