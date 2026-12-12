package com.example.inputmapper.service.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.SeekBar
import android.widget.TextView
import com.example.inputmapper.R
import com.example.inputmapper.databinding.OverlaySettingsDrawerBinding

/**
 * Right-side settings drawer shown on top of other apps (Mouse + Crosshair tabs).
 * Values are persisted in SharedPreferences so the drawer reopens with the last state.
 * Visual/UI layer only: it does not inject input into other apps.
 */
class OverlaySettingsPanel(
    context: Context,
    private val windowManager: WindowManager
) {
    private val themed = ContextThemeWrapper(context, R.style.Theme_InputMapper_Overlay)
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var binding: OverlaySettingsDrawerBinding? = null

    val isShowing: Boolean get() = binding != null

    fun toggle() = if (isShowing) hide() else show()

    fun show() {
        if (binding != null) return
        val b = OverlaySettingsDrawerBinding.inflate(LayoutInflater.from(themed))
        bind(b)
        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        windowManager.addView(b.root, lp)
        binding = b
    }

    fun hide() {
        val b = binding ?: return
        try { windowManager.removeView(b.root) } catch (_: Exception) { }
        binding = null
    }

    private fun bind(b: OverlaySettingsDrawerBinding) {
        b.hudScrim.setOnClickListener { hide() }

        // Tabs
        val tabs = listOf(b.hudTabMouse, b.hudTabCrosshair)
        fun showPage(index: Int) {
            select(tabs, index)
            b.hudPageMouse.visibility = if (index == 0) View.VISIBLE else View.GONE
            b.hudPageCrosshair.visibility = if (index == 1) View.VISIBLE else View.GONE
        }
        b.hudTabMouse.setOnClickListener { showPage(0) }
        b.hudTabCrosshair.setOnClickListener { showPage(1) }
        showPage(0)

        // Cursor speed (1..10)
        b.hudSpeedSeek.progress = prefs.getInt(KEY_SPEED, 0)
        b.hudSpeedValue.text = (b.hudSpeedSeek.progress + 1).toString()
        b.hudSpeedSeek.setOnSeekBarChangeListener(seekListener { p ->
            b.hudSpeedValue.text = (p + 1).toString()
            prefs.edit().putInt(KEY_SPEED, p).apply()
        })

        // Cursor size (50%..150%)
        b.hudSizeSeek.progress = prefs.getInt(KEY_SIZE, 50)
        b.hudSizeValue.text = "${50 + b.hudSizeSeek.progress}%"
        b.hudSizeSeek.setOnSeekBarChangeListener(seekListener { p ->
            b.hudSizeValue.text = "${50 + p}%"
            prefs.edit().putInt(KEY_SIZE, p).apply()
        })

        // Polling rate
        val poll = listOf(b.hudPoll125, b.hudPoll250, b.hudPoll500, b.hudPoll1000)
        select(poll, prefs.getInt(KEY_POLL, 3))
        poll.forEachIndexed { i, v ->
            v.setOnClickListener {
                select(poll, i)
                prefs.edit().putInt(KEY_POLL, i).apply()
            }
        }

        // Cursor style
        val cursorStyle = listOf(b.hudCursorStyle0, b.hudCursorStyle1, b.hudCursorStyle2, b.hudCursorStyle3)
        select(cursorStyle, prefs.getInt(KEY_CURSOR_STYLE, 0))
        cursorStyle.forEachIndexed { i, v ->
            v.setOnClickListener {
                select(cursorStyle, i)
                prefs.edit().putInt(KEY_CURSOR_STYLE, i).apply()
            }
        }

        // Cursor color
        val swatches = listOf(b.hudColorWhite, b.hudColorRed, b.hudColorYellow, b.hudColorGreen)
        fun markColor(index: Int) {
            swatches.forEachIndexed { i, v -> v.alpha = if (i == index) 1f else 0.45f }
        }
        markColor(prefs.getInt(KEY_CURSOR_COLOR, 0))
        swatches.forEachIndexed { i, v ->
            v.setOnClickListener {
                markColor(i)
                prefs.edit().putInt(KEY_CURSOR_COLOR, i).apply()
            }
        }

        // Crosshair switch
        b.hudCrosshairSwitch.isChecked = prefs.getBoolean(KEY_CROSSHAIR_ON, false)
        b.hudCrosshairSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean(KEY_CROSSHAIR_ON, checked).apply()
        }

        // Crosshair position
        var x = prefs.getInt(KEY_CROSS_X, 0)
        var y = prefs.getInt(KEY_CROSS_Y, 0)
        fun renderPos() {
            b.hudPosX.text = "X  $x"
            b.hudPosY.text = "Y  $y"
            prefs.edit().putInt(KEY_CROSS_X, x).putInt(KEY_CROSS_Y, y).apply()
        }
        fun clamp(v: Int) = v.coerceIn(-POS_LIMIT, POS_LIMIT)
        b.hudUp.setOnClickListener { y = clamp(y - POS_STEP); renderPos() }
        b.hudDown.setOnClickListener { y = clamp(y + POS_STEP); renderPos() }
        b.hudLeft.setOnClickListener { x = clamp(x - POS_STEP); renderPos() }
        b.hudRight.setOnClickListener { x = clamp(x + POS_STEP); renderPos() }
        b.hudResetX.setOnClickListener { x = 0; renderPos() }
        b.hudResetY.setOnClickListener { y = 0; renderPos() }
        renderPos()

        // Crosshair style
        val crossStyle = listOf(b.hudCrossStyle0, b.hudCrossStyle1, b.hudCrossStyle2, b.hudCrossStyle3)
        select(crossStyle, prefs.getInt(KEY_CROSS_STYLE, 0))
        crossStyle.forEachIndexed { i, v ->
            v.setOnClickListener {
                select(crossStyle, i)
                prefs.edit().putInt(KEY_CROSS_STYLE, i).apply()
            }
        }
    }

    private fun select(items: List<TextView>, index: Int) {
        val on = themed.getColor(R.color.hud_on_accent)
        val off = themed.getColor(R.color.hud_text)
        items.forEachIndexed { i, tv ->
            val selected = i == index
            tv.setBackgroundResource(
                if (selected) R.drawable.hud_bg_tab_selected else R.drawable.hud_bg_tab
            )
            tv.setTextColor(if (selected) on else off)
        }
    }

    private fun seekListener(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            onChange(progress)
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
        override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
    }

    companion object {
        const val PREFS = "hud_overlay_prefs"
        const val KEY_SPEED = "cursor_speed"
        const val KEY_SIZE = "cursor_size"
        const val KEY_POLL = "polling_rate_index"
        const val KEY_CURSOR_STYLE = "cursor_style"
        const val KEY_CURSOR_COLOR = "cursor_color"
        const val KEY_CROSSHAIR_ON = "crosshair_on"
        const val KEY_CROSS_X = "crosshair_x"
        const val KEY_CROSS_Y = "crosshair_y"
        const val KEY_CROSS_STYLE = "crosshair_style"
        private const val POS_STEP = 2
        private const val POS_LIMIT = 300
    }
}
