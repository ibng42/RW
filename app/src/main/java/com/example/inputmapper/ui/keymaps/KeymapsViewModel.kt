package com.example.inputmapper.ui.keymaps

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.inputmapper.InputMapperApp
import com.example.inputmapper.data.database.entity.KeymapEntity
import com.example.inputmapper.data.backup.KeymapBackupCodec
import com.example.inputmapper.mapping.KeymapJson
import com.example.inputmapper.mapping.zones.KeymapDocument
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class KeymapsViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as InputMapperApp).keymapRepository

    val keymaps: StateFlow<List<KeymapEntity>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createSampleKeymap(onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            runCatching {
                val doc = KeymapDocument(name = "Keymap ${System.currentTimeMillis() % 10000}")
                repo.create(doc.name, null, KeymapJson.toJson(doc))
            }.onSuccess { onDone(true, "Created keymap") }
                .onFailure { onDone(false, it.message ?: "Could not create keymap") }
        }
    }

    fun importJson(json: String, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val error = KeymapJson.validationError(json)
            if (error != null) { onDone(false, error); return@launch }
            runCatching {
                val document = KeymapJson.fromJson(json)
                val canonicalJson = KeymapJson.toJson(document)
                repo.create(document.name, document.packageName, canonicalJson)
            }.onSuccess { onDone(true, "Imported keymap") }
                .onFailure { onDone(false, it.message ?: "Import failed") }
        }
    }

    fun exportJson(keymap: KeymapEntity): String? {
        val error = KeymapJson.validationError(keymap.jsonContent)
        if (error != null) return null
        return runCatching { KeymapJson.toJson(KeymapJson.fromJson(keymap.jsonContent)) }.getOrNull()
    }

    fun exportBackup(): String? = runCatching { KeymapBackupCodec.encode(keymaps.value) }.getOrNull()

    fun restoreBackup(json: String, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val restored = KeymapBackupCodec.decode(json)
                repo.replaceAll(restored)
                restored.size
            }.onSuccess { onDone(true, "Restored $it keymaps") }
                .onFailure { onDone(false, it.message ?: "Restore failed") }
        }
    }

    fun delete(id: Long, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            runCatching { repo.delete(id) }
                .onSuccess { onDone(true, "Deleted keymap") }
                .onFailure { onDone(false, it.message ?: "Delete failed") }
        }
    }
}
