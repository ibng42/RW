package com.example.inputmapper.ui.home

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.inputmapper.domain.model.DeviceStatus
import com.example.inputmapper.domain.model.IntegrationStatus
import com.example.inputmapper.domain.model.ServiceState
import com.example.inputmapper.input.DeviceMonitor
import com.example.inputmapper.service.foreground.InputMapperService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val serviceState: ServiceState = ServiceState.STOPPED,
    val integration: IntegrationStatus = IntegrationStatus(),
    val devices: DeviceStatus = DeviceStatus(),
    val activeGameName: String = "None",
    val activeKeymapName: String = "None"
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val monitor = DeviceMonitor.getInstance(application)

    private val _serviceState = MutableStateFlow(InputMapperService.currentState)
    private val _integration = MutableStateFlow(
        IntegrationStatus(
            message = "Shizuku/ADB integration arrives in Stage 7"
        )
    )

    val uiState: StateFlow<HomeUiState> = combine(
        _serviceState,
        _integration,
        monitor.status
    ) { service, integration, devices ->
        HomeUiState(
            serviceState = service,
            integration = integration,
            devices = devices,
            activeGameName = "None",
            activeKeymapName = "None"
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    init {
        monitor.start()
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _serviceState.value = InputMapperService.currentState
            monitor.refresh()
        }
    }

    fun startService() {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, InputMapperService::class.java)
        ContextCompat.startForegroundService(ctx, intent)
        _serviceState.value = ServiceState.RUNNING
    }

    fun stopService() {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, InputMapperService::class.java).apply {
            action = InputMapperService.ACTION_STOP
        }
        ctx.startService(intent)
        _serviceState.value = ServiceState.STOPPED
    }
}
