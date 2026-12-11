package com.example.inputmapper.ui.editor

import android.os.Bundle
import android.view.KeyEvent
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
        binding.switchEnabled.setOnCheckedChangeListener { _, checked ->
            if (binding.switchEnabled.isPressed) {
                viewModel.setZoneEnabled(checked)
            }
        }
        binding.btnModeHold.setOnClickListener { viewModel.setActionMode(KeyActionMode.HOLD) }
        binding.btnModeTap.setOnClickListener { viewModel.setActionMode(KeyActionMode.TAP) }
        binding.btnModeToggle.setOnClickListener { viewModel.setActionMode(KeyActionMode.TOGGLE) }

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
                    } else {
                        val keys = if (z.keyCodes.isEmpty()) "none" else
                            z.keyCodes.joinToString { code ->
                                try {
                                    KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")
                                } catch (_: Exception) {
                                    code.toString()
                                }
                            }
                        binding.tvZoneInfo.text =
                            "${z.name} (${z.type})  mode=${z.actionMode}  keys=$keys\n" +
                                "pos=(${"%.2f".format(z.rect.x)}, ${"%.2f".format(z.rect.y)}) " +
                                "size=(${"%.2f".format(z.rect.w)}×${"%.2f".format(z.rect.h)})"
                        binding.switchEnabled.isEnabled = true
                        binding.switchEnabled.isChecked = z.enabled
                        binding.btnAssignKey.isEnabled = true
                        binding.btnClearKeys.isEnabled = true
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
        return viewModel.onKeyCaptured(event.keyCode)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
