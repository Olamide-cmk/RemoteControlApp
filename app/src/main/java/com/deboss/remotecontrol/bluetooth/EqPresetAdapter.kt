package com.deboss.remotecontrol.bluetooth

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.deboss.remotecontrol.databinding.ItemEqPresetBinding

/**
 * Affiche la liste des préréglages d'égaliseur proposés par le téléphone
 * (Rock, Pop, Jazz, Bass Boost... les noms exacts dépendent du fabricant).
 */
class EqPresetAdapter(
    private val presetNames: List<String>,
    private val onPresetClick: (Int) -> Unit
) : RecyclerView.Adapter<EqPresetAdapter.PresetViewHolder>() {

    inner class PresetViewHolder(val binding: ItemEqPresetBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PresetViewHolder {
        val binding = ItemEqPresetBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PresetViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PresetViewHolder, position: Int) {
        holder.binding.presetName.text = "🎵 ${presetNames[position]}"
        holder.itemView.setOnClickListener { onPresetClick(position) }
    }

    override fun getItemCount(): Int = presetNames.size
}
