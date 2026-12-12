package com.example.inputmapper.ui.keymaps

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.inputmapper.data.database.entity.KeymapEntity
import com.example.inputmapper.databinding.FragmentKeymapsBinding
import kotlinx.coroutines.launch

class KeymapsFragment : Fragment() {
    private var _binding: FragmentKeymapsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: KeymapsViewModel by viewModels()
    private lateinit var adapter: KeymapsAdapter
    private var pendingExportJson: String? = null
    private var pendingBackupJson: String? = null

    private val importDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) importFrom(uri)
    }
    private val exportDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) writeExport(uri)
        pendingExportJson = null
    }
    private val backupDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) writeBackup(uri)
        pendingBackupJson = null
    }
    private val restoreDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) confirmRestore(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentKeymapsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = KeymapsAdapter(::exportKeymap, ::confirmDelete)
        binding.rvKeymaps.layoutManager = LinearLayoutManager(requireContext())
        binding.rvKeymaps.adapter = adapter
        binding.btnImport.setOnClickListener { importDocument.launch(arrayOf("application/json", "text/json", "text/plain")) }
        binding.btnBackup.setOnClickListener { createBackup() }
        binding.btnRestore.setOnClickListener { restoreDocument.launch(arrayOf("application/json", "text/json", "text/plain")) }
        binding.fabCreate.setOnClickListener {
            viewModel.createSampleKeymap { ok, message -> if (isAdded) toast(message) }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.keymaps.collect { list ->
                    adapter.submit(list)
                    binding.tvEmpty.isVisible = list.isEmpty()
                    binding.rvKeymaps.isVisible = list.isNotEmpty()
                }
            }
        }
    }

    private fun createBackup() {
        val json = viewModel.exportBackup()
        if (json == null) { toast("Could not create backup. Check keymap data."); return }
        pendingBackupJson = json
        backupDocument.launch("InputMapper-backup.json")
    }

    private fun writeBackup(uri: Uri) {
        val json = pendingBackupJson ?: return
        try {
            requireContext().contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                ?: throw IllegalArgumentException("Could not write backup file")
            toast("Backup saved")
        } catch (e: Exception) { toast(e.message ?: "Backup failed") }
    }

    private fun confirmRestore(uri: Uri) {
        AlertDialog.Builder(requireContext())
            .setTitle("Restore all keymaps?")
            .setMessage("This replaces every keymap currently on this device with the backup contents. Export a backup first if needed.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Restore") { _, _ -> restoreFrom(uri) }
            .show()
    }

    private fun restoreFrom(uri: Uri) {
        try {
            val json = requireContext().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalArgumentException("Could not read backup file")
            viewModel.restoreBackup(json) { ok, message -> if (isAdded) toast(message) }
        } catch (e: Exception) { toast(e.message ?: "Restore failed") }
    }

    private fun importFrom(uri: Uri) {
        try {
            val json = requireContext().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalArgumentException("Could not read selected file")
            viewModel.importJson(json) { ok, message -> if (isAdded) toast(message) }
        } catch (e: Exception) {
            toast(e.message ?: "Could not import file")
        }
    }

    private fun exportKeymap(item: KeymapEntity) {
        val json = viewModel.exportJson(item)
        if (json == null) { toast("This keymap is invalid and cannot be exported"); return }
        pendingExportJson = json
        val safeName = item.name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(50).ifBlank { "keymap" }
        exportDocument.launch("$safeName.json")
    }

    private fun writeExport(uri: Uri) {
        val json = pendingExportJson ?: return
        try {
            requireContext().contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                ?: throw IllegalArgumentException("Could not write selected file")
            toast("Keymap exported")
        } catch (e: Exception) {
            toast(e.message ?: "Export failed")
        }
    }

    private fun confirmDelete(item: KeymapEntity) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete ${item.name}?")
            .setMessage("This removes the keymap from this device. Export a backup first if needed.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ -> viewModel.delete(item.id) { _, message -> if (isAdded) toast(message) } }
            .show()
    }

    private fun toast(message: String) = Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
