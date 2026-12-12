package com.example.inputmapper.ui.editor

import android.os.Bundle
import android.app.AlertDialog
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.inputmapper.databinding.FragmentEditorBinding
import com.example.inputmapper.InputMapperApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.inputmapper.mapping.zones.KeyActionMode
import com.example.inputmapper.mapping.zones.NormRect
import com.example.inputmapper.mapping.zones.ZoneType
import kotlinx.coroutines.launch

class EditorFragment : Fragment() {

    private var _binding: FragmentEditorBinding? = null
    private val binding get() = _binding!!
    private val viewModel: EditorViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Ensure we can receive key events for key capture
        view.isFocusableInTouchMode = true
        view.requestFocus()

        binding.canvas.listener = object : MappingCanvasView.Listener {
            override fun onZoneSelected(zoneId: String?) {
                viewModel.selectZone(zoneId)
            }

            override fun onZoneMoved(zoneId: String, rect: NormRect) {
                viewModel.updateZoneRect(zoneId, rect)
            }

            override fun onZoneResized(zoneId: String, rect: NormRect) {
                viewModel.updateZoneRect(zoneId, rect)
            }

            override fun onEmptyTap(nx: Float, ny: Float) {
                viewModel.selectZone(null)
            }
        }

        binding.btnAddKey.setOnClickListener { viewModel.addZone(ZoneType.KEY) }
        binding.btnAddLook.setOnClickListener { viewModel.addZone(ZoneType.LOOK) }
        binding.btnAddAnalog.setOnClickListener { viewModel.addZone(ZoneType.ANALOG) }
        binding.btnAddMacro.setOnClickListener { viewModel.addZone(ZoneType.MACRO) }
        binding.btnAddScroll.setOnClickListener { viewModel.addZone(ZoneType.SCROLL) }
        binding.btnDuplicate.setOnClickListener { viewModel.duplicateSelected() }
        binding.btnDelete.setOnClickListener { viewModel.deleteSelected() }
        binding.btnUndo.setOnClickListener { viewModel.undo() }
        binding.btnRedo.setOnClickListener { viewModel.redo() }
        binding.btnSave.setOnClickListener {
            viewModel.save { ok, msg ->
                Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
            }
        }
        binding.btnAssignKey.setOnClickListener {
            viewModel.startKeyCapture()
            binding.root.requestFocus()
            Toast.makeText(requireContext(), "Press a key on the keyboard…", Toast.LENGTH_SHORT).show()
        }
        binding.btnClearKeys.setOnClickListener { viewModel.clearKeysOnSelected() }
        binding.btnAssignMouse.setOnClickListener {
            val selected = viewModel.state.value.selectedZone ?: return@setOnClickListener
            val values = intArrayOf(MotionEvent.BUTTON_PRIMARY, MotionEvent.BUTTON_SECONDARY, MotionEvent.BUTTON_TERTIARY, MotionEvent.BUTTON_BACK, MotionEvent.BUTTON_FORWARD)
            val labels = arrayOf("Left", "Right", "Middle", "Back", "Forward")
            val checked = BooleanArray(values.size) { selected.mouseButtons.contains(values[it]) }
            AlertDialog.Builder(requireContext())
                .setTitle("Mouse buttons")
                .setMultiChoiceItems(labels, checked) { _, which, isChecked -> checked[which] = isChecked }
                .setPositiveButton("Apply") { _, _ -> viewModel.setMouseButtons(values.filterIndexed { index, _ -> checked[index] }) }
                .setNegativeButton("Cancel", null)
                .show()
        }
        binding.btnAssignMacro.setOnClickListener {
            val selected = viewModel.state.value.selectedZone ?: return@setOnClickListener
            viewLifecycleOwner.lifecycleScope.launch {
                val app = requireActivity().application as InputMapperApp
                val macros = withContext(Dispatchers.IO) {
                    app.database.macroDao().getEnabled()
                }
                if (!isAdded) return@launch
                if (macros.isEmpty()) {
                    Toast.makeText(requireContext(), "Create and enable a macro first", Toast.LENGTH_SHORT).show()
                } else {
                    val labels = listOf("Not assigned") + macros.map { it.name }
                    val selectedIndex = macros.indexOfFirst { it.id.toString() == selected.macroId } + 1
                    AlertDialog.Builder(requireContext())
                        .setTitle("Assign macro")
                        .setSingleChoiceItems(labels.toTypedArray(), selectedIndex) { dialog, which ->
                            viewModel.setMacroId(if (which == 0) null else macros[which - 1].id.toString())
                            dialog.dismiss()
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            }
        }
        binding.switchEnabled.setOnCheckedChangeListener { _, checked ->
            if (binding.switchEnabled.isPressed) {
                viewModel.setZoneEnabled(checked)
            }
        }
        binding.btnModeHold.setOnClickListener { viewModel.setActionMode(KeyActionMode.HOLD) }
        binding.btnModeTap.setOnClickListener { viewModel.setActionMode(KeyActionMode.TAP) }
        binding.btnModeToggle.setOnClickListener { viewModel.setActionMode(KeyActionMode.TOGGLE) }
        binding.btnModeDoubleTap.setOnClickListener { viewModel.setActionMode(KeyActionMode.DOUBLE_TAP) }
        binding.btnModeLongPress.setOnClickListener { viewModel.setActionMode(KeyActionMode.LONG_PRESS) }
        binding.btnModeRepeat.setOnClickListener { viewModel.setActionMode(KeyActionMode.REPEAT) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { s ->
                    binding.canvas.setZones(s.document.zones, s.selectedZoneId)
                    binding.tvStatus.text = buildString {
                        append(s.document.name)
                        if (s.dirty) append(" •")
                        if (s.statusMessage.isNotBlank()) append(" — ").append(s.statusMessage)
                        if (s.capturingKey) append("  [capturing key]")
                    }
                    val z = s.selectedZone
                    if (z == null) {
                        binding.tvZoneInfo.text = "No zone selected — tap canvas or add a zone"
                        binding.switchEnabled.isEnabled = false
                        binding.btnAssignKey.isEnabled = false
                        binding.btnClearKeys.isEnabled = false
                        binding.btnAssignMouse.isEnabled = false
                        binding.btnAssignMacro.visibility = View.GONE
                    } else {
                        val keys = if (z.keyCodes.isEmpty()) "none" else
                            z.keyCodes.joinToString { code ->
                                try {
                                    KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
                                } catch (_: Exception) {
                                    code.toString()
                                }
                            }
                        val modifier = if (z.requiredMetaState == 0) "none" else "0x${z.requiredMetaState.toString(16)}"
                        val mouseButtons = z.mouseButtons.joinToString { button -> when (button) { MotionEvent.BUTTON_PRIMARY -> "Left"; MotionEvent.BUTTON_SECONDARY -> "Right"; MotionEvent.BUTTON_TERTIARY -> "Middle"; MotionEvent.BUTTON_BACK -> "Back"; MotionEvent.BUTTON_FORWARD -> "Forward"; else -> button.toString() } }.ifBlank { "none" }
                        binding.tvZoneInfo.text =
                            "${z.name} (${z.type})  mode=${z.actionMode}  keys=$keys  modifiers=$modifier  mouse=$mouseButtons\n" +
                                "pos=(${"%.2f".format(z.rect.x)}, ${"%.2f".format(z.rect.y)}) " +
                                "size=(${"%.2f".format(z.rect.w)}×${"%.2f".format(z.rect.h)})"
                        binding.switchEnabled.isEnabled = true
                        binding.switchEnabled.isChecked = z.enabled
                        binding.btnAssignKey.isEnabled = true
                        binding.btnClearKeys.isEnabled = true
                        binding.btnAssignMouse.isEnabled = z.type == ZoneType.KEY
                        binding.btnAssignMouse.text = if (z.mouseButtons.isEmpty()) "Assign mouse button" else "Mouse: $mouseButtons · Change"
                        binding.btnAssignMacro.visibility = if (z.type == ZoneType.MACRO) View.VISIBLE else View.GONE
                        binding.btnAssignMacro.text = z.macroId?.let { "Macro ID: $it · Change" } ?: "Select macro"
                    }
                }
            }
        }

        if (viewModel.state.value.document.zones.isEmpty() && viewModel.state.value.keymapId == null) {
            // Start with a blank document ready for zones
            viewModel.newDocument()
        }
    }

    override fun onResume() {
        super.onResume()
        view?.requestFocus()
    }

    /** Intercept keys while capturing assignment. */
    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        return viewModel.onKeyCaptured(event.keyCode, event.metaState)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
