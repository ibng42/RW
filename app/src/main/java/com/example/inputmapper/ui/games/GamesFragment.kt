package com.example.inputmapper.ui.games

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.inputmapper.data.database.entity.GameEntity
import com.example.inputmapper.data.database.entity.KeymapEntity
import com.example.inputmapper.databinding.FragmentGamesBinding
import kotlinx.coroutines.launch

class GamesFragment : Fragment() {
    private var _binding: FragmentGamesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: GamesViewModel by viewModels()
    private lateinit var adapter: GamesAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentGamesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = GamesAdapter(::showGameOptions)
        binding.rvGames.layoutManager = LinearLayoutManager(requireContext())
        binding.rvGames.adapter = adapter
        binding.fabAddGame.setOnClickListener { showInstalledApps() }
        binding.etSearch.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString()?.trim().orEmpty()
                val all = viewModel.games.value
                val filtered = if (query.isEmpty()) all else all.filter {
                    it.appName.contains(query, true) || it.packageName.contains(query, true)
                }
                adapter.submit(filtered)
                binding.tvEmpty.isVisible = filtered.isEmpty()
                binding.rvGames.isVisible = filtered.isNotEmpty()
            }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.games.collect { list ->
                    val q = binding.etSearch.text?.toString().orEmpty()
                    val filtered = if (q.isBlank()) list else list.filter { it.appName.contains(q, true) || it.packageName.contains(q, true) }
                    adapter.submit(filtered)
                    binding.tvEmpty.isVisible = filtered.isEmpty()
                    binding.rvGames.isVisible = filtered.isNotEmpty()
                } }
                launch { viewModel.keymaps.collect { adapter.submitKeymaps(it) } }
            }
        }
    }

    private fun showInstalledApps() {
        val pm = requireContext().packageManager
        val apps = pm.getInstalledApplications(0).mapNotNull { info ->
            val launch = pm.getLaunchIntentForPackage(info.packageName) ?: return@mapNotNull null
            if (info.packageName == requireContext().packageName) return@mapNotNull null
            Triple(info.packageName, pm.getApplicationLabel(info).toString(), launch)
        }.sortedBy { it.second.lowercase() }
        if (apps.isEmpty()) { toast("No launchable apps found"); return }
        val existing = viewModel.games.value.map { it.packageName }.toSet()
        val available = apps.filter { it.first !in existing }
        if (available.isEmpty()) { toast("All launchable apps are already added"); return }
        AlertDialog.Builder(requireContext())
            .setTitle("Add installed app")
            .setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, available.map { it.second })) { _, which ->
                val selected = available[which]
                viewModel.addGame(selected.first, selected.second)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showGameOptions(game: GameEntity) {
        val keymaps = viewModel.keymaps.value.filter { it.packageName == null || it.packageName == game.packageName }
        val labels = listOf("No profile (use global/default)") + keymaps.map { it.name }
        val selected = keymaps.indexOfFirst { it.id == game.activeKeymapId }.let { if (it < 0) 0 else it + 1 }
        AlertDialog.Builder(requireContext())
            .setTitle(game.appName)
            .setSingleChoiceItems(labels.toTypedArray(), selected) { dialog, which ->
                viewModel.assignKeymap(game.packageName, if (which == 0) null else keymaps[which - 1].id)
                dialog.dismiss()
                toast("Profile assigned")
            }
            .setNeutralButton("Create profile") { _, _ ->
                viewModel.createGameProfile(game)
                toast("Game profile created and selected")
            }
            .setNegativeButton("Remove") { _, _ ->
                AlertDialog.Builder(requireContext()).setMessage("Remove ${game.appName} from InputMapper?")
                    .setNegativeButton("Cancel", null).setPositiveButton("Remove") { _, _ -> viewModel.removeGame(game.packageName) }.show()
            }
            .setPositiveButton("App info") { _, _ ->
                runCatching { startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${game.packageName}"))) }
            }
            .show()
    }

    private fun toast(message: String) = Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
