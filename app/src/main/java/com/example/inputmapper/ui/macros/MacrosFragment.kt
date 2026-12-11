package com.example.inputmapper.ui.macros

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.setPadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.inputmapper.InputMapperApp
import com.example.inputmapper.data.database.entity.MacroEntity
import com.example.inputmapper.databinding.FragmentMacrosBinding
import com.example.inputmapper.domain.macro.MacroAction
import com.example.inputmapper.domain.macro.MacroEvent
import com.example.inputmapper.domain.macro.MacroRunner
import com.example.inputmapper.domain.macro.MacroSequence
import com.example.inputmapper.domain.macro.MacroSequenceCodec
import com.example.inputmapper.domain.macro.MacroStep
import kotlinx.coroutines.launch

class MacrosFragment : Fragment() {
    private var _binding: FragmentMacrosBinding? = null
    private val binding get() = _binding!!
    private val repository get() = (requireActivity().application as InputMapperApp).macroRepository
    private val runner = MacroRunner()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMacrosBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.fabCreate.setOnClickListener { showEditor() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repository.observeAll().collect(::renderMacros)
            }
        }
    }

    private fun renderMacros(items: List<MacroEntity>) {
        val b = _binding ?: return
        b.tvEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        b.macroList.removeAllViews()
        items.forEach { entity ->
            val sequence = runCatching { MacroSequenceCodec.decode(entity.stepsJson) }.getOrNull()
            val card = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(14)
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(android.graphics.Color.TRANSPARENT)
                    cornerRadius = 12f * resources.displayMetrics.density
                    setStroke((1 * resources.displayMetrics.density).toInt(), 0xFF808080.toInt())
                }
            }
            val title = TextView(requireContext()).apply {
                text = entity.name
                textSize = 18f
                setPadding(0, 0, 0, 4)
            }
            val detail = TextView(requireContext()).apply {
                text = sequence?.let { "${it.steps.size} steps · ${if (entity.enabled) "Enabled" else "Disabled"}" } ?: "Invalid macro data"
                textSize = 13f
            }
            val actions = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(actionButton("Edit") { if (sequence != null) showEditor(entity.id, sequence) })
            actions.addView(actionButton("Preview") { if (sequence != null) preview(sequence) })
            actions.addView(actionButton("Delete") { confirmDelete(entity) })
            card.addView(title); card.addView(detail); card.addView(actions)
            val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            params.bottomMargin = 12
            b.macroList.addView(card, params)
        }
    }

    private fun actionButton(label: String, click: () -> Unit) =
        com.google.android.material.button.MaterialButton(requireContext()).apply {
            text = label
            isAllCaps = false
            setOnClickListener { click() }
        }

    private fun showEditor(id: Long = 0L, existing: MacroSequence? = null) {
        val context = requireContext()
        val steps = existing?.steps?.toMutableList() ?: mutableListOf()
        val panel = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(20) }
        val name = EditText(context).apply { hint = "Macro name"; setSingleLine(); setText(existing?.name.orEmpty()) }
        val action = Spinner(context).apply {
            adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, MacroAction.values().map { it.name.replace('_', ' ') })
        }
        val keyCode = EditText(context).apply { hint = "Android key code (e.g. 29 = A)"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText("29") }
        val delay = EditText(context).apply { hint = "Delay in milliseconds"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText("100") }
        val addStep = com.google.android.material.button.MaterialButton(context).apply { text = "Add step"; isAllCaps = false }
        val stepSummary = TextView(context).apply { textSize = 13f; setPadding(0, 8, 0, 8) }
        fun refreshSteps() {
            stepSummary.text = if (steps.isEmpty()) "No steps added" else steps.mapIndexed { i, s ->
                "${i + 1}. ${s.action.name.replace('_', ' ')}" + if (s.action == MacroAction.DELAY) " ${s.delayMs} ms" else " · key ${s.keyCode}"
            }.joinToString("\n")
        }
        addStep.setOnClickListener {
            val selected = MacroAction.values()[action.selectedItemPosition]
            val step = if (selected == MacroAction.DELAY) {
                MacroStep(selected, delayMs = delay.text.toString().toLongOrNull() ?: 0L)
            } else {
                MacroStep(selected, keyCode = keyCode.text.toString().toIntOrNull() ?: 0)
            }
            steps += step
            refreshSteps()
        }
        panel.addView(name); panel.addView(action); panel.addView(keyCode); panel.addView(delay); panel.addView(addStep); panel.addView(stepSummary)
        refreshSteps()
        val dialog = AlertDialog.Builder(context).setTitle(if (id == 0L) "Create macro" else "Edit macro")
            .setView(panel).setNegativeButton("Cancel", null).setPositiveButton("Save", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val sequence = MacroSequence(name = name.text.toString().trim(), steps = steps.toList())
                val error = MacroSequenceCodec.validate(sequence)
                if (error != null) {
                    Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                } else {
                    viewLifecycleOwner.lifecycleScope.launch {
                        repository.save(sequence, id)
                        Toast.makeText(context, "Macro saved", Toast.LENGTH_SHORT).show()
                        dialog.dismiss()
                    }
                }
            }
        }
        dialog.show()
    }

    private fun preview(sequence: MacroSequence) {
        viewLifecycleOwner.lifecycleScope.launch {
            val events = mutableListOf<String>()
            runCatching {
                runner.run(sequence) { event ->
                    events += when (event) {
                        is MacroEvent.KeyDown -> "Key down: ${event.keyCode}"
                        is MacroEvent.KeyUp -> "Key up: ${event.keyCode}"
                        is MacroEvent.Wait -> "Wait: ${event.durationMs} ms"
                    }
                }
            }.onSuccess {
                if (!isAdded) return@launch
                AlertDialog.Builder(requireContext()).setTitle("Macro preview complete")
                    .setMessage(events.joinToString("\n").ifBlank { "Delay-only sequence completed." } +
                        "\n\nPreview only. Actual system input delivery is planned for Stage 7.")
                    .setPositiveButton("OK", null).show()
            }.onFailure {
                if (isAdded) Toast.makeText(requireContext(), it.message ?: "Macro failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun confirmDelete(entity: MacroEntity) {
        AlertDialog.Builder(requireContext()).setTitle("Delete ${entity.name}?")
            .setMessage("This macro will be permanently deleted.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Delete") { _, _ -> viewLifecycleOwner.lifecycleScope.launch { repository.delete(entity.id) } }
            .show()
    }

    override fun onDestroyView() { super.onDestroyView(); _binding = null }
}
