package com.example.inputmapper.service.overlay

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.inputmapper.R

/**
 * Stage 4 floating utility panel. This panel is a visual overlay only;
 * it does not inject touch events or automate other apps.
 */
class FloatingControlsService : Service() {
    private lateinit var windowManager: WindowManager
    private var panel: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var settingsPanel: OverlaySettingsPanel? = null
    private var crosshair: CrosshairOverlay? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        settingsPanel = OverlaySettingsPanel(this, windowManager)
        crosshair = CrosshairOverlay(this, windowManager).also { it.start() }
        showPanel()
    }

    private fun showPanel() {
        val density = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((12 * density).toInt(), (8 * density).toInt(),
                (8 * density).toInt(), (8 * density).toInt())
            setBackgroundResource(R.drawable.hud_bg_pill)
        }
        val label = TextView(this).apply {
            text = "InputMapper  •  Overlay"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 13f
            setPadding(0, 0, (12 * density).toInt(), 0)
        }
        val close = TextView(this).apply {
            text = "×"
            textSize = 22f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding((8 * density).toInt(), 0, (8 * density).toInt(), 0)
            setOnClickListener { stopSelf() }
        }
        val gear = TextView(this).apply {
            text = "\u2699"
            textSize = 18f
            setTextColor(0xFF21F1A8.toInt())
            contentDescription = getString(R.string.hud_overlay_settings)
            setPadding((8 * density).toInt(), 0, (8 * density).toInt(), 0)
            setOnClickListener { settingsPanel?.toggle() }
        }
        root.addView(label)
        root.addView(gear)
        root.addView(close)
        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16 * density).toInt()
            y = (100 * density).toInt()
        }
        root.setOnTouchListener(object : View.OnTouchListener {
            private var downX = 0f
            private var downY = 0f
            private var startX = 0
            private var startY = 0
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX
                        downY = event.rawY
                        startX = lp.x
                        startY = lp.y
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = startX + (event.rawX - downX).toInt()
                        lp.y = startY + (event.rawY - downY).toInt()
                        windowManager.updateViewLayout(root, lp)
                        return true
                    }
                    MotionEvent.ACTION_UP -> return true
                }
                return false
            }
        })
        params = lp
        panel = root
        windowManager.addView(root, lp)
    }

    override fun onDestroy() {
        crosshair?.stop()
        crosshair = null
        settingsPanel?.hide()
        settingsPanel = null
        panel?.let { view ->
            try { windowManager.removeView(view) } catch (_: Exception) { }
        }
        panel = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.inputmapper.overlay.STOP"
    }
}
