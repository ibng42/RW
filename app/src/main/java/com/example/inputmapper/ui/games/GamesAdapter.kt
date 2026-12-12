package com.example.inputmapper.ui.games

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.inputmapper.data.database.entity.GameEntity
import com.example.inputmapper.data.database.entity.KeymapEntity

class GamesAdapter(
    private val onClick: (GameEntity) -> Unit
) : RecyclerView.Adapter<GamesAdapter.VH>() {
    private val items = mutableListOf<GameEntity>()
    private var keymaps: List<KeymapEntity> = emptyList()

    fun submit(list: List<GameEntity>) {
        items.clear(); items.addAll(list); notifyDataSetChanged()
    }

    fun submitKeymaps(list: List<KeymapEntity>) {
        keymaps = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(android.R.layout.simple_list_item_2, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.title.text = item.appName
        val profile = keymaps.firstOrNull { it.id == item.activeKeymapId }
        holder.subtitle.text = "${item.packageName}\nProfile: ${profile?.name ?: "Default / none"}"
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount() = items.size

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(android.R.id.text1)
        val subtitle: TextView = view.findViewById(android.R.id.text2)
    }
}
