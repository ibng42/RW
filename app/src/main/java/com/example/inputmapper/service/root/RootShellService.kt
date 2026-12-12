package com.example.inputmapper.service.root

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import com.example.inputmapper.root.RootShellSession
import com.example.inputmapper.root.RootInputInjector

/** Bound service: owns one authorized root shell for the lifetime of active clients. */
class RootShellService : Service() {
    private val binder = LocalBinder()
    private var session: RootShellSession? = null
    private val inputInjector by lazy { RootInputInjector() }

    inner class LocalBinder : Binder() {
        fun service(): RootShellService = this@RootShellService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    fun diagnostics(): List<RootShellSession.CommandResult> {
        val shell = session ?: RootShellSession().also { session = it }
        return shell.runDiagnostics()
    }

    fun isSessionAlive(): Boolean = session?.isAlive() == true

    /** Persistent-shell key tap. The key code is validated before reaching the shell. */
    fun injectKeyTap(keyCode: Int): RootShellSession.CommandResult {
        val shell = session ?: RootShellSession().also { session = it }
        return shell.injectKeyTap(keyCode)
    }

    /** Explicit, validated root input operations. Call from a background dispatcher. */
    fun injectKeyEvent(keyCode: Int): RootInputInjector.InjectionResult =
        inputInjector.keyEvent(keyCode)

    fun injectTap(x: Int, y: Int, screenWidth: Int, screenHeight: Int): RootInputInjector.InjectionResult =
        inputInjector.tap(x, y, screenWidth, screenHeight)

    fun injectSwipe(
        startX: Int, startY: Int, endX: Int, endY: Int,
        screenWidth: Int, screenHeight: Int, durationMs: Int = RootInputInjector.DEFAULT_SWIPE_DURATION_MS
    ): RootInputInjector.InjectionResult = inputInjector.swipe(
        startX, startY, endX, endY, screenWidth, screenHeight, durationMs
    )

    fun closeSession() {
        session?.close()
        session = null
    }

    override fun onUnbind(intent: Intent?): Boolean {
        closeSession()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        closeSession()
        super.onDestroy()
    }
}
