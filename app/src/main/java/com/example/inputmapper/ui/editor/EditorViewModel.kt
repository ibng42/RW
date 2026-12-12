package com.example.inputmapper.ui.editor

import android.app.Application
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.inputmapper.InputMapperApp
import com.example.inputmapper.mapping.KeymapJson
import com.example.inputmapper.mapping.zones.KeyActionMode
import com.example.inputmapper.mapping.zones.KeymapDocument
import com.example.inputmapper.mapping.zones.MappingZone
import com.example.inputmapper.mapping.zones.NormRect
import com.example.inputmapper.mapping.zones.ZoneType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.ArrayDeque
import java.util.UUID

data class EditorUiState(
    val document: KeymapDocument = KeymapDocument(),
    val selectedZoneId: String? = null,
    val keymapId: Long? = null,
    val dirty: Boolean = false,
    val statusMessage: String = "",
    val capturingKey: Boolean = false
) {
    val selectedZone: MappingZone?
        get() = document.zones.find { it.id == selectedZoneId }
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as InputMapperApp).keymapRepository

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val undoStack = ArrayDeque<KeymapDocument>(32)
    private val redoStack = ArrayDeque<KeymapDocument>(32)

    fun newDocument(name: String = "New Keymap") {
        pushUndo()
        _state.value = EditorUiState(
            document = KeymapDocument(name = name, zones = emptyList()),
            dirty = true,
            statusMessage = "New keymap"
        )
    }

    fun loadFromJson(json: String, keymapId: Long? = null) {
        val doc = KeymapJson.fromJson(json)
        undoStack.clear()
        redoStack.clear()
        _state.value = EditorUiState(
            document = doc,
            keymapId = keymapId,
            dirty = false,
            statusMessage = "Loaded ${doc.name}"
        )
    }

    fun selectZone(id: String?) {
        _state.update { it.copy(selectedZoneId = id, capturingKey = false) }
    }

    fun addZone(type: ZoneType) {
        pushUndo()
        val zone = MappingZone(
            id = UUID.randomUUID().toString(),
            type = type,
            name = type.name.lowercase().replaceFirstChar { it.uppercase() },
            rect = defaultRectFor(type),
            keyCodes = emptyList()
        )
        _state.update { s ->
            s.copy(
                document = s.document.copy(zones = s.document.zones + zone),
                selectedZoneId = zone.id,
                dirty = true,
                statusMessage = "Added ${zone.name}"
            )
        }
    }

    fun deleteSelected() {
        val id = _state.value.selectedZoneId ?: return
        pushUndo()
        _state.update { s ->
            s.copy(
                document = s.document.copy(zones = s.document.zones.filterNot { it.id == id }),
                selectedZoneId = null,
                dirty = true,
                statusMessage = "Deleted zone"
            )
        }
    }

    fun duplicateSelected() {
        val z = _state.value.selectedZone ?: return
        pushUndo()
        val copy = z.copy(
            id = UUID.randomUUID().toString(),
            name = z.name + " copy",
            rect = z.rect.copy(
                x = (z.rect.x + 0.05f).coerceAtMost(0.9f),
                y = (z.rect.y + 0.05f).coerceAtMost(0.9f)
            )
        )
        _state.update { s ->
            s.copy(
                document = s.document.copy(zones = s.document.zones + copy),
                selectedZoneId = copy.id,
                dirty = true
            )
        }
    }

    fun updateZoneRect(id: String, rect: NormRect) {
        // Continuous drag — do not push undo every frame
        _state.update { s ->
            val zones = s.document.zones.map {
                if (it.id == id) it.copy(rect = rect) else it
            }
            s.copy(document = s.document.copy(zones = zones), dirty = true)
        }
    }

    fun commitRectChange() {
        // Snapshot after drag ends
        // (caller can invoke once on ACTION_UP if desired)
    }

    fun setMacroId(macroId: String?) {
        val id = _state.value.selectedZoneId ?: return
        pushUndo()
        updateZone(id) { it.copy(macroId = macroId) }
    }

    fun setActionMode(mode: KeyActionMode) {
        val id = _state.value.selectedZoneId ?: return
        pushUndo()
        updateZone(id) { it.copy(actionMode = mode) }
    }

    fun setZoneEnabled(enabled: Boolean) {
        val id = _state.value.selectedZoneId ?: return
        pushUndo()
        updateZone(id) { it.copy(enabled = enabled) }
    }

    fun renameSelected(name: String) {
        val id = _state.value.selectedZoneId ?: return
        pushUndo()
        updateZone(id) { it.copy(name = name) }
    }

    fun startKeyCapture() {
        _state.update { it.copy(capturingKey = true, statusMessage = "Press a key…") }
    }

    fun cancelKeyCapture() {
        _state.update { it.copy(capturingKey = false) }
    }

    /** Called from Activity/Fragment when a key is pressed during capture. */
    fun onKeyCaptured(keyCode: Int, metaState: Int = 0): Boolean {
        if (!_state.value.capturingKey) return false
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            cancelKeyCapture()
            return true
        }
        val id = _state.value.selectedZoneId ?: run {
            cancelKeyCapture()
            return true
        }
        pushUndo()
        updateZone(id) { z ->
            val keys = if (z.keyCodes.contains(keyCode)) z.keyCodes else z.keyCodes + keyCode
            z.copy(keyCodes = keys, requiredMetaState = metaState)
        }
        _state.update {
            it.copy(capturingKey = false, statusMessage = "Bound key $keyCode")
        }
        return true
    }

    fun clearKeysOnSelected() {
        val id = _state.value.selectedZoneId ?: return
        pushUndo()
        updateZone(id) { it.copy(keyCodes = emptyList(), requiredMetaState = 0) }
    }

    fun setMouseButtons(buttons: List<Int>) {
        val id = _state.value.selectedZoneId ?: return
        pushUndo()
        updateZone(id) { it.copy(mouseButtons = buttons.distinct()) }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(_state.value.document)
        val prev = undoStack.removeLast()
        _state.update { it.copy(document = prev, dirty = true, statusMessage = "Undo") }
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(_state.value.document)
        val next = redoStack.removeLast()
        _state.update { it.copy(document = next, dirty = true, statusMessage = "Redo") }
    }

    fun save(onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val s = _state.value
                val json = KeymapJson.toJson(s.document)
                if (!KeymapJson.validate(json)) {
                    onDone(false, "Invalid keymap")
                    return@launch
                }
                val id = s.keymapId
                if (id == null) {
                    val newId = repo.create(s.document.name, s.document.packageName, json)
                    _state.update { it.copy(keymapId = newId, dirty = false, statusMessage = "Saved") }
                    onDone(true, "Saved as new keymap")
                } else {
                    val existing = repo.getById(id)
                    if (existing != null) {
                        repo.update(
                            existing.copy(
                                name = s.document.name,
                                packageName = s.document.packageName,
                                jsonContent = json
                            )
                        )
                        _state.update { it.copy(dirty = false, statusMessage = "Saved") }
                        onDone(true, "Saved")
                    } else {
                        val newId = repo.create(s.document.name, s.document.packageName, json)
                        _state.update { it.copy(keymapId = newId, dirty = false) }
                        onDone(true, "Saved as new keymap")
                    }
                }
            } catch (e: Exception) {
                onDone(false, e.message ?: "Save failed")
            }
        }
    }

    private fun updateZone(id: String, transform: (MappingZone) -> MappingZone) {
        _state.update { s ->
            s.copy(
                document = s.document.copy(
                    zones = s.document.zones.map { if (it.id == id) transform(it) else it }
                ),
                dirty = true
            )
        }
    }

    private fun pushUndo() {
        undoStack.addLast(_state.value.document)
        if (undoStack.size > 30) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun defaultRectFor(type: ZoneType): NormRect = when (type) {
        ZoneType.LOOK, ZoneType.FREE_LOOK -> NormRect(0.55f, 0.25f, 0.35f, 0.45f)
        ZoneType.ANALOG -> NormRect(0.08f, 0.55f, 0.22f, 0.28f)
        ZoneType.SCROLL -> NormRect(0.82f, 0.35f, 0.12f, 0.3f)
        else -> NormRect(0.4f, 0.4f, 0.12f, 0.12f)
    }
}
