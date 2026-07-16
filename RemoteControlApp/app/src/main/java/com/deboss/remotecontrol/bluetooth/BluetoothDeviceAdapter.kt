package com.deboss.remotecontrol.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.deboss.remotecontrol.data.AppPreferences
import com.deboss.remotecontrol.databinding.ItemBluetoothDeviceBinding

/**
 * Affiche la liste des appareils Bluetooth déjà appairés sur le téléphone.
 * On se limite volontairement aux appareils appairés (pas de scan actif pour
 * cette liste-là) : c'est plus simple, plus fiable, et suffisant puisque
 * l'utilisateur doit de toute façon appairer son enceinte une première fois.
 *
 * Les appareils identifiés comme "audio" (enceintes, casques...) sont mis en
 * avant avec une étiquette 🔊, et l'utilisateur peut marquer des favoris (⭐)
 * qui remontent toujours en haut de la liste, quel que soit le type d'appareil.
 */
class BluetoothDeviceAdapter(
    private val devices: List<BluetoothDevice>,
    private val lastUsedAddress: String?,
    private val preferences: AppPreferences? = null,
    private val onDeviceClick: (BluetoothDevice) -> Unit
) : RecyclerView.Adapter<BluetoothDeviceAdapter.DeviceViewHolder>() {

    inner class DeviceViewHolder(val binding: ItemBluetoothDeviceBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
        val binding = ItemBluetoothDeviceBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return DeviceViewHolder(binding)
    }

    @SuppressLint("MissingPermission") // La permission BLUETOOTH_CONNECT est vérifiée avant l'affichage de la liste
    override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
        val device = devices[position]
        val isAudioDevice = isLikelyAudioDevice(device)
        val isLastUsed = device.address == lastUsedAddress
        val isFavorite = preferences?.isFavoriteDevice(device.address) == true

        val label = buildString {
            append(device.name ?: "Appareil inconnu")
            if (isAudioDevice) append("  🔊")
            if (isLastUsed) append("  · récemment utilisé")
        }
        holder.binding.deviceName.text = label
        holder.binding.deviceAddress.text = device.address
        holder.itemView.setOnClickListener { onDeviceClick(device) }
        holder.itemView.contentDescription = buildString {
            append(device.name ?: "Appareil Bluetooth inconnu")
            if (isAudioDevice) append(", appareil audio")
            if (isFavorite) append(", favori")
        }

        if (preferences != null) {
            holder.binding.favoriteStar.visibility = android.view.View.VISIBLE
            holder.binding.favoriteStar.text = if (isFavorite) "⭐" else "☆"
            holder.binding.favoriteStar.setOnClickListener {
                preferences.toggleFavoriteDevice(device.address)
                notifyItemChanged(position)
            }
        } else {
            holder.binding.favoriteStar.visibility = android.view.View.GONE
        }
    }

    override fun getItemCount(): Int = devices.size

    @SuppressLint("MissingPermission")
    private fun isLikelyAudioDevice(device: BluetoothDevice): Boolean {
        val deviceClass = device.bluetoothClass ?: return false
        return deviceClass.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO
    }

    companion object {
        /**
         * Trie la liste : favoris d'abord, puis appareils audio, puis le reste.
         * C'est ce tri qui donne tout son intérêt aux favoris — sans lui, une
         * étoile qui ne change jamais la position de l'appareil ne sert à rien.
         */
        @SuppressLint("MissingPermission")
        fun sortForDisplay(devices: List<BluetoothDevice>, preferences: AppPreferences?): List<BluetoothDevice> {
            val favorites = preferences?.getFavoriteDeviceAddresses() ?: emptySet()
            return devices.sortedWith(
                compareByDescending<BluetoothDevice> { it.address in favorites }
                    .thenByDescending { it.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO }
            )
        }
    }
}
