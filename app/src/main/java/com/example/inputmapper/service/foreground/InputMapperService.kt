package com.example.inputmapper.service.foreground

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.inputmapper.MainActivity
import com.example.inputmapper.InputMapperApp
import com.example.inputmapper.R
import com.example.inputmapper.domain.model.ServiceState
import com.example.inputmapper.data.database.AppDatabase
import com.example.inputmapper.domain.macro.MacroSequenceCodec
import com.example.inputmapper.input.InputEventHub
import com.example.inputmapper.mapping.KeymapJson
import com.example.inputmapper.mapping.runtime.MappingRuntimeController
import com.example.inputmapper.root.RootInputInjector
import com.example.inputmapper.root.RootShellSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import com.example.inputmapper.input.ActiveGameProfile
import com.example.inputmapper.mapping.zones.KeymapDocument

/**
 * Foreground service hosting the mapping runtime and live per-game profile switching.
 */
class InputMapperService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var runtimeController: MappingRuntimeController? = null
    private val inputInjector by lazy { RootInputInjector() }
    private var macroShellSession: RootShellSession? = null
    private var profileObserver: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRuntime()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                currentState = ServiceState.STOPPED
                return START_NOT_STICKY
            }
            else -> {
                val notification = buildNotification()
                startForeground(NOTIFICATION_ID, notification)
                currentState = ServiceState.RUNNING
                configureRuntime(intent)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopRuntime()
        serviceScope.cancel()
        currentState = ServiceState.STOPPED
        super.onDestroy()
    }

    private fun configureRuntime(intent: Intent?) {
        val width = intent?.getIntExtra(EXTRA_SCREEN_WIDTH, 0)?.takeIf { it > 0 }
            ?: resources.displayMetrics.widthPixels
        val height = intent?.getIntExtra(EXTRA_SCREEN_HEIGHT, 0)?.takeIf { it > 0 }
            ?: resources.displayMetrics.heightPixels
        if (width <= 0 || height <= 0) return
        val suppliedJson = intent?.getStringExtra(EXTRA_KEYMAP_JSON)
        stopRuntime()
        serviceScope.launch {
            try {
                val app = application as InputMapperApp
                val initialEntity = app.keymapRepository.getDefaultGlobal()
                val initialDocument = suppliedJson?.let { KeymapJson.fromJson(it) }
                    ?: initialEntity?.let { KeymapJson.fromJson(it.jsonContent) }
                    ?: KeymapDocument(name = "Default")
                val macroEntities = AppDatabase.getInstance(applicationContext).macroDao().getEnabled()
                val macros = macroEntities.mapNotNull { entity ->
                    runCatching { entity.id.toString() to MacroSequenceCodec.decode(entity.stepsJson) }.getOrNull()
                }.toMap()
                val controller = MappingRuntimeController(
                    scope = serviceScope,
                    hub = InputEventHub.getInstance(),
                    documentProvider = { initialDocument },
                    screenSizeProvider = { width to height },
                    tap = { x, y -> inputInjector.tap(x, y, width, height) },
                    swipe = { startX, startY, endX, endY, durationMs ->
                        inputInjector.swipe(startX, startY, endX, endY, width, height, durationMs)
                    },
                    touch = { action, x, y ->
                        val rootAction = when (action) {
                            MappingRuntimeController.TouchAction.DOWN -> RootInputInjector.TouchAction.DOWN
                            MappingRuntimeController.TouchAction.MOVE -> RootInputInjector.TouchAction.MOVE
                            MappingRuntimeController.TouchAction.UP -> RootInputInjector.TouchAction.UP
                        }
                        inputInjector.motionEvent(rootAction, x, y, width, height)
                    },
                    macroSequences = macros,
                    macroKeyEvent = { keyCode ->
                        val shell = macroShellSession ?: RootShellSession().also { macroShellSession = it }
                        shell.injectKeyTap(keyCode)
                    },
                    onError = { currentState = ServiceState.ERROR }
                )
                runtimeController = controller
                controller.start()

                // Observe game changes and hot-swap the active document in-place.
                profileObserver?.cancel()
                profileObserver = serviceScope.launch {
                    ActiveGameProfile.state.collectLatest { active ->
                        val entity = active?.keymapId?.let { app.keymapRepository.getById(it) }
                            ?: app.keymapRepository.getDefaultGlobal()
                        val document = entity?.let { runCatching { KeymapJson.fromJson(it.jsonContent) }.getOrNull() }
                            ?: KeymapDocument(name = "Default")
                        controller.updateDocument(document)
                    }
                }
            } catch (_: Exception) {
                stopRuntime()
                currentState = ServiceState.ERROR
            }
        }
    }

    private fun stopRuntime() {
        profileObserver?.cancel()
        profileObserver = null
        runtimeController?.stop()
        runtimeController = null
        macroShellSession?.close()
        macroShellSession = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Input Mapper Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps mapping engine active while using games"
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, InputMapperService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Mapping service is running")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "input_mapper_service"
        const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.example.inputmapper.STOP_SERVICE"
        const val EXTRA_KEYMAP_JSON = "com.example.inputmapper.extra.KEYMAP_JSON"
        const val EXTRA_SCREEN_WIDTH = "com.example.inputmapper.extra.SCREEN_WIDTH"
        const val EXTRA_SCREEN_HEIGHT = "com.example.inputmapper.extra.SCREEN_HEIGHT"

        @Volatile
        var currentState: ServiceState = ServiceState.STOPPED
            private set
    }
}
