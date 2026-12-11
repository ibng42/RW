package com.example.inputmapper.ui.devices

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.inputmapper.domain.model.DeviceStatus
import com.example.inputmapper.input.DeviceMonitor
import com.example.inputmapper.input.InputEventHub
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DevicesViewModel(application: Application) : AndroidViewModel(application) {

    private val monitor = DeviceMonitor.getInstance(application)
    private val hub = InputEventHub.getInstance()

    val deviceStatus: StateFlow<DeviceStatus> = monitor.status
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DeviceStatus())

    val inputStats: StateFlow<InputEventHub.InputStats> = hub.stats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InputEventHub.InputStats())

    init {
        monitor.start()
        // Ensure stats has an initial value
        viewModelScope.launch {
            hub.resetStats()
        }
    }

    fun refresh() = monitor.refresh()

    fun resetStats() = hub.resetStats()

    override fun onCleared() {
        // Keep monitor running app-wide; do not stop here
        super.onCleared()
    }
}
