package com.example.inputmapper.ui.devices

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.inputmapper.databinding.FragmentDevicesBinding
import kotlinx.coroutines.launch

class DevicesFragment : Fragment() {

    private var _binding: FragmentDevicesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DevicesViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDevicesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnRefresh.setOnClickListener { viewModel.refresh() }
        binding.btnResetStats.setOnClickListener { viewModel.resetStats() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.deviceStatus.collect { status ->
                        binding.tvKeyboard.text = if (status.keyboards.isEmpty()) {
                            "None detected"
                        } else {
                            status.keyboards.joinToString("\n") {
                                "• ${it.name} (id=${it.id}, vid=${it.vendorId}, pid=${it.productId})"
                            }
                        }
                        binding.tvMouse.text = if (status.mice.isEmpty()) {
                            "None detected"
                        } else {
                            status.mice.joinToString("\n") {
                                "• ${it.name} (id=${it.id}, vid=${it.vendorId}, pid=${it.productId})"
                            }
                        }
                        binding.tvOther.text = if (status.other.isEmpty()) {
                            "—"
                        } else {
                            status.other.joinToString("\n") {
                                "• ${it.name} [${it.displayType}]"
                            }
                        }
                    }
                }
                launch {
                    viewModel.inputStats.collect { stats ->
                        binding.tvStats.text = buildString {
                            append("Key downs: ${stats.keyDownCount}\n")
                            append("Mouse moves: ${stats.mouseMoveCount}\n")
                            append("Mouse clicks: ${stats.mouseClickCount}\n")
                            append("Scroll events: ${stats.scrollCount}")
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
