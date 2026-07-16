package com.deboss.remotecontrol.data

import android.content.Context

/**
 * Sauvegarde légère (SharedPreferences) pour se souvenir :
 * - du dernier appareil Bluetooth utilisé (adresse MAC)
 * - de la dernière marque IR sélectionnée
 * - de la liste des appareils Bluetooth mis en favoris (adresses MAC)
 * Évite à l'utilisateur de tout resélectionner à chaque ouverture de l'app.
 */
class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("remote_control_prefs", Context.MODE_PRIVATE)

    var lastBluetoothDeviceAddress: String?
        get() = prefs.getString(KEY_LAST_BT_DEVICE, null)
        set(value) = prefs.edit().putString(KEY_LAST_BT_DEVICE, value).apply()

    var lastIrBrand: String?
        get() = prefs.getString(KEY_LAST_IR_BRAND, null)
        set(value) = prefs.edit().putString(KEY_LAST_IR_BRAND, value).apply()

    /** Adresses MAC des appareils Bluetooth mis en favoris par l'utilisateur. */
    fun getFavoriteDeviceAddresses(): Set<String> =
        prefs.getStringSet(KEY_FAVORITE_DEVICES, emptySet()) ?: emptySet()

    fun toggleFavoriteDevice(address: String) {
        val current = getFavoriteDeviceAddresses().toMutableSet()
        if (!current.add(address)) current.remove(address)
        prefs.edit().putStringSet(KEY_FAVORITE_DEVICES, current).apply()
    }

    fun isFavoriteDevice(address: String): Boolean = address in getFavoriteDeviceAddresses()

    companion object {
        private const val KEY_LAST_BT_DEVICE = "last_bt_device_address"
        private const val KEY_LAST_IR_BRAND = "last_ir_brand"
        private const val KEY_FAVORITE_DEVICES = "favorite_bt_devices"
    }
}
