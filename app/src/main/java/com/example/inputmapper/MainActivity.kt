package com.example.inputmapper

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.inputmapper.databinding.ActivityMainBinding
import com.example.inputmapper.domain.model.AppSection
import com.example.inputmapper.service.foreground.MappingForegroundService
import com.example.inputmapper.ui.home.HomeViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        bindNavigation()
        bindControls()
        observeUiState()
    }

    private fun bindNavigation() {
        val chipToSection = mapOf(
            binding.chipHome.id to AppSection.HOME,
            binding.chipGames.id to AppSection.GAMES,
            binding.chipEditor.id to AppSection.EDITOR,
            binding.chipKeymaps.id to AppSection.KEYMAPS,
            binding.chipMacros.id to AppSection.MACROS,
            binding.chipDevices.id to AppSection.DEVICES,
            binding.chipSettings.id to AppSection.SETTINGS
        )

        binding.navChipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            chipToSection[id]?.let { viewModel.selectSection(it) }
        }
    }

    private fun bindControls() {
        binding.sectionHome.btnToggleService.setOnClickListener {
            val intent = Intent(this, MappingForegroundService::class.java)
            if (viewModel.serviceActive.value) {
                stopService(intent)
                viewModel.setServiceActive(false)
            } else {
                ContextCompat.startForegroundService(this, intent)
                viewModel.setServiceActive(true)
            }
        }

        binding.sectionHome.btnAddProfile.setOnClickListener {
            viewModel.createProfile(viewModel.profiles.value.size + 1)
        }

        binding.sectionSettings.swAutoStart.setOnCheckedChangeListener { _, checked ->
            viewModel.setAutoStart(checked)
        }

        binding.sectionSettings.swOverlay.setOnCheckedChangeListener { _, checked ->
            viewModel.setOverlayEnabled(checked)
        }

        binding.sectionSettings.slSensitivity.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                viewModel.setSensitivity(value)
            }
        }
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.section.collectLatest { currentSection ->
                        when (currentSection) {
                            AppSection.HOME -> {
                                binding.sectionHome.root.visibility = View.VISIBLE
                                binding.sectionStageInfo.root.visibility = View.GONE
                                binding.sectionSettings.root.visibility = View.GONE
                            }
                            AppSection.SETTINGS -> {
                                binding.sectionHome.root.visibility = View.GONE
                                binding.sectionStageInfo.root.visibility = View.GONE
                                binding.sectionSettings.root.visibility = View.VISIBLE
                            }
                            else -> {
                                binding.sectionHome.root.visibility = View.GONE
                                binding.sectionStageInfo.root.visibility = View.VISIBLE
                                binding.sectionSettings.root.visibility = View.GONE
                                binding.sectionStageInfo.tvSectionHeading.text = currentSection.label
                                binding.sectionStageInfo.tvSectionBody.text = currentSection.stageNotes
                            }
                        }
                    }
                }

                launch {
                    viewModel.serviceActive.collectLatest { active ->
                        binding.sectionHome.tvServiceStatus.text =
                            "Foreground Service: ${if (active) "Running" else "Stopped"}"
                        binding.sectionHome.btnToggleService.text =
                            if (active) "Stop Service" else "Start Service"
                    }
                }

                launch {
                    viewModel.privilegeStatus.collectLatest { status ->
                        binding.sectionHome.tvPrivilegeInfo.text = status.details
                    }
                }

                launch {
                    viewModel.profiles.collectLatest { list ->
                        binding.sectionHome.tvProfileSummary.text = "Stored Keymaps: ${list.size}"
                        binding.sectionHome.tvProfileList.text = if (list.isEmpty()) {
                            "No profiles created yet."
                        } else {
                            list.joinToString("
") { "• ${it.name} (v${it.schemaVersion})" }
                        }
                    }
                }

                launch {
                    viewModel.settings.collectLatest { cfg ->
                        if (binding.sectionSettings.swAutoStart.isChecked != cfg.autoStartService) {
                            binding.sectionSettings.swAutoStart.isChecked = cfg.autoStartService
                        }
                        if (binding.sectionSettings.swOverlay.isChecked != cfg.overlayEnabled) {
                            binding.sectionSettings.swOverlay.isChecked = cfg.overlayEnabled
                        }
                        if (binding.sectionSettings.slSensitivity.value != cfg.sensitivity) {
                            binding.sectionSettings.slSensitivity.value = cfg.sensitivity
                        }
                        binding.sectionSettings.tvSensitivityValue.text = String.format(
                            Locale.US,
                            "Sensitivity: %.2fx",
                            cfg.sensitivity
                        )
                    }
                }
            }
        }
    }
}
