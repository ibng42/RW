package com.example.inputmapper.ui.keymaps

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.inputmapper.R
import com.example.inputmapper.data.database.entity.KeymapEntity
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KeymapsAdapter(
    private val onExport: (KeymapEntity) -> Unit,
    private val onDelete: (KeymapEntity) -> Unit
) : RecyclerView.Adapter<KeymapsAdapter.VH>() {
    private val items = mutableListOf<KeymapEntity>()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    fun submit(list: List<KeymapEntity>) {
        items.clear(); items.addAll(list); notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_keymap, parent, false)
    )

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.title.text = item.name
        holder.subtitle.text = "Updated ${dateFormat.format(Date(item.updatedAt))}"
        holder.export.setOnClickListener { onExport(item) }
        holder.delete.setOnClickListener { onDelete(item) }
    }

    override fun getItemCount(): Int = items.size

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.tvName)
        val subtitle: TextView = view.findViewById(R.id.tvUpdated)
        val export: MaterialButton = view.findViewById(R.id.btnExport)
        val delete: MaterialButton = view.findViewById(R.id.btnDelete)
    }
}
