package com.example.inputmapper.ui.settings

import android.os.Bundle
import android.content.Intent
import android.content.ComponentName
import android.content.ServiceConnection
import android.os.IBinder
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.inputmapper.root.RootAccessManager
import com.example.inputmapper.root.RootCheckResult
import com.example.inputmapper.service.root.RootShellService
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.inputmapper.service.overlay.FloatingControlsService
import com.example.inputmapper.BuildConfig
import com.example.inputmapper.R
import com.example.inputmapper.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private var startOverlayAfterPermission = false
    private var rootService: RootShellService? = null
    private var rootServiceBound = false
    private val rootServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            rootService = (service as? RootShellService.LocalBinder)?.service()
            _binding?.btnRootDiagnostics?.isEnabled = rootService != null
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            rootService = null
            _binding?.btnRootDiagnostics?.isEnabled = false
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.tvVersion.text = getString(
            R.string.settings_about_version,
            BuildConfig.VERSION_NAME
        )

        val soon = { Toast.makeText(requireContext(), "Detailed settings – later stages", Toast.LENGTH_SHORT).show() }
        binding.cardGeneral.setOnClickListener { soon() }
        binding.cardInput.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Toast.makeText(
                requireContext(),
                R.string.accessibility_enable_hint,
                Toast.LENGTH_LONG
            ).show()
        }
        binding.cardMouse.setOnClickListener { soon() }
        binding.cardCursor.setOnClickListener { soon() }
        binding.cardOverlay.setOnClickListener { startOverlay() }
        binding.cardAdb.setOnClickListener { soon() }
        binding.cardRoot.setOnClickListener { checkRootAccess() }
        binding.btnRootCheck.setOnClickListener { checkRootAccess() }
        binding.btnRootDiagnostics.isEnabled = false
        binding.btnRootDiagnostics.setOnClickListener { runRootDiagnostics() }
        binding.cardBackup.setOnClickListener { findNavController().navigate(R.id.keymapsFragment) }
    }

    private fun runRootDiagnostics() {
        val service = rootService
        if (service == null) {
            binding.tvRootDiagnostics.text = getString(R.string.root_diagnostics_failed, "Root service is not connected")
            return
        }
        binding.btnRootDiagnostics.isEnabled = false
        binding.tvRootDiagnostics.text = getString(R.string.root_diagnostics_running)
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { service.diagnostics() }
            }
            if (_binding == null) return@launch
            binding.btnRootDiagnostics.isEnabled = rootService != null
            result.onSuccess { rows ->
                val report = rows.joinToString("\n") { row ->
                    "${row.label}: ${row.output.ifBlank { "(empty)" }} [exit ${row.exitCode}]"
                }
                binding.tvRootDiagnostics.text = getString(R.string.root_diagnostics_result, report)
            }.onFailure { error ->
                binding.tvRootDiagnostics.text = getString(
                    R.string.root_diagnostics_failed,
                    error.message ?: "Unknown error"
                )
            }
        }
    }

    private fun checkRootAccess() {
        binding.btnRootCheck.isEnabled = false
        binding.tvRootStatus.text = getString(R.string.root_checking)
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { RootAccessManager.checkRootAccess() }
            if (_binding == null) return@launch
            binding.btnRootCheck.isEnabled = true
            when (result) {
                is RootCheckResult.Granted -> {
                    binding.tvRootStatus.text = getString(R.string.root_granted, result.identity)
                    Toast.makeText(requireContext(), R.string.root_granted_toast, Toast.LENGTH_SHORT).show()
                }
                is RootCheckResult.Denied -> {
                    binding.tvRootStatus.text = getString(R.string.root_denied, result.details)
                }
                is RootCheckResult.Unavailable -> {
                    binding.tvRootStatus.text = getString(R.string.root_unavailable, result.reason)
                }
            }
        }
    }

    private fun startOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(requireContext())) {
            startOverlayAfterPermission = true
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${requireContext().packageName}")
            )
            startActivity(intent)
            Toast.makeText(requireContext(), "Allow display over other apps, then return here", Toast.LENGTH_LONG).show()
            return
        }
        requireContext().startService(Intent(requireContext(), FloatingControlsService::class.java))
    }

    override fun onStart() {
        super.onStart()
        val intent = Intent(requireContext(), RootShellService::class.java)
        rootServiceBound = requireContext().bindService(intent, rootServiceConnection, android.content.Context.BIND_AUTO_CREATE)
    }

    override fun onStop() {
        if (rootServiceBound) {
            runCatching { requireContext().unbindService(rootServiceConnection) }
            rootServiceBound = false
        }
        rootService = null
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (startOverlayAfterPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            Settings.canDrawOverlays(requireContext())) {
            startOverlayAfterPermission = false
            requireContext().startService(Intent(requireContext(), FloatingControlsService::class.java))
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
