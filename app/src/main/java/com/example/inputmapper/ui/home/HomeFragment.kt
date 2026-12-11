package com.example.inputmapper.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.inputmapper.R
import com.example.inputmapper.databinding.FragmentHomeBinding
import com.example.inputmapper.domain.model.ServiceState
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val viewModel: HomeViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnStartService.setOnClickListener { viewModel.startService() }
        binding.btnStopService.setOnClickListener { viewModel.stopService() }
        binding.btnOpenEditor.setOnClickListener {
            findNavController().navigate(R.id.editorFragment)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.tvServiceStatus.text = when (state.serviceState) {
                        ServiceState.RUNNING -> getString(R.string.status_running)
                        ServiceState.STARTING -> "Starting…"
                        ServiceState.ERROR -> "Error"
                        ServiceState.STOPPED -> getString(R.string.status_stopped)
                    }
                    binding.tvShizukuStatus.text = state.integration.message
                    binding.tvDevicesStatus.text = state.devices.summary
                    binding.tvActiveGame.text = state.activeGameName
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
