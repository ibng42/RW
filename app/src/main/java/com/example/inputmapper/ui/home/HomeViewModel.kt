package com.example.inputmapper.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.inputmapper.InputMapperApp
import com.example.inputmapper.data.database.KeymapProfile
import com.example.inputmapper.data.preferences.AppSettings
import com.example.inputmapper.domain.model.AppSection
import com.example.inputmapper.domain.model.PrivilegeStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as InputMapperApp
    private val settingsStore = app.settingsDataStore
    private val profileRepo = app.profileRepository

    private val _section = MutableStateFlow(AppSection.HOME)
    val section: StateFlow<AppSection> = _section.asStateFlow()

    private val _serviceActive = MutableStateFlow(false)
    val serviceActive: StateFlow<Boolean> = _serviceActive.asStateFlow()

    private val _privilegeStatus = MutableStateFlow(checkPrivilegeEnvironment())
    val privilegeStatus: StateFlow<PrivilegeStatus> = _privilegeStatus.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettings()
    )

    val profiles: StateFlow<List<KeymapProfile>> = profileRepo.observeProfiles().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList()
    )

    fun selectSection(newSection: AppSection) {
        _section.value = newSection
    }

    fun setServiceActive(active: Boolean) {
        _serviceActive.value = active
    }

    fun createProfile(nextNumber: Int) {
        viewModelScope.launch {
            profileRepo.createProfile(name = "Profile $nextNumber")
        }
    }

    fun setAutoStart(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoStartService(enabled) }
    }

    fun setOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setOverlayEnabled(enabled) }
    }

    fun setSensitivity(value: Float) {
        viewModelScope.launch { settingsStore.setSensitivity(value) }
    }

    private fun checkPrivilegeEnvironment(): PrivilegeStatus {
        val suPaths = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su")
        val suExists = suPaths.any { path -> runCatching { File(path).exists() }.getOrDefault(false) }
        val shizukuInstalled = runCatching {
            app.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)

        val info = buildString {
            append("Root su: ${if (suExists) "Present" else "Not detected"} · ")
            append("Shizuku: ${if (shizukuInstalled) "Installed" else "Not installed"} · ")
            append("ADB/Shizuku/Root execution added in Stage 7.")
        }

        return PrivilegeStatus(
            suFound = suExists,
            shizukuAppInstalled = shizukuInstalled,
            details = info
        )
    }
}
