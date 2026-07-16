package com.deboss.remotecontrol.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.deboss.remotecontrol.data.AppPreferences
import com.deboss.remotecontrol.databinding.ActivityBluetoothControlBinding

/**
 * Contrôle un appareil audio Bluetooth déjà appairé (ex: la fameuse enceinte DB-5503).
 * Permet aussi de rechercher et appairer un nouvel appareil directement depuis l'app.
 *
 * Important sur le plan technique : on n'a PAS besoin de "scanner" une télécommande
 * physique pour contrôler un appareil déjà appairé. Le protocole Bluetooth audio (AVRCP)
 * est standardisé : dès que le téléphone envoie un événement média, Android le relaie
 * automatiquement à l'enceinte connectée — exactement comme le bouton "play" d'un casque.
 */
class BluetoothControlActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBluetoothControlBinding
    private lateinit var audioManager: AudioManager
    private lateinit var preferences: AppPreferences
    private var bluetoothAdapter: BluetoothAdapter? = null
    private var equalizer: Equalizer? = null
    private val discoveredDevices = mutableListOf<BluetoothDevice>()
    private var isDiscovering = false

    private val discoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    if (device != null && device.bondState != BluetoothDevice.BOND_BONDED &&
                        discoveredDevices.none { it.address == device.address }
                    ) {
                        discoveredDevices.add(device)
                        refreshDiscoveredList()
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    isDiscovering = false
                    binding.btnScanDevices.text = "🔍 Rechercher des appareils à proximité"
                    binding.btnScanDevices.isEnabled = true
                    if (discoveredDevices.isEmpty()) {
                        Toast.makeText(this@BluetoothControlActivity, "Aucun nouvel appareil trouvé à proximité.", Toast.LENGTH_SHORT).show()
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    val state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)
                    if (state == BluetoothDevice.BOND_BONDED) {
                        Toast.makeText(this@BluetoothControlActivity, "Appairé avec ${device?.name ?: "l'appareil"} ✅", Toast.LENGTH_SHORT).show()
                        discoveredDevices.removeAll { it.address == device?.address }
                        refreshDiscoveredList()
                        loadPairedDevices()
                    }
                }
            }
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            ensureBluetoothEnabledThenLoad()
        } else {
            val permanentlyDenied = results.keys.any {
                !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(this, it)
            }
            binding.statusText.text = if (permanentlyDenied) {
                "Permission Bluetooth refusée définitivement. Active-la manuellement : " +
                    "Paramètres du téléphone → Applications → RemoteControl → Autorisations."
            } else {
                "La permission Bluetooth est nécessaire pour afficher les appareils appairés."
            }
        }
    }

    // Lance la demande d'activation du Bluetooth si besoin, et recharge la liste au retour.
    private val enableBluetoothLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            loadPairedDevices()
        } else {
            binding.statusText.text = "Le Bluetooth doit être activé pour utiliser cet écran."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBluetoothControlBinding.inflate(layoutInflater)
        setContentView(binding.root)

        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        preferences = AppPreferences(this)
        val bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter

        binding.deviceList.layoutManager = LinearLayoutManager(this)
        binding.discoveredList.layoutManager = LinearLayoutManager(this)

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            this, discoveryReceiver, filter, androidx.core.content.ContextCompat.RECEIVER_EXPORTED
        )

        binding.btnScanDevices.setOnClickListener { toggleDiscovery() }

        checkPermissionsAndLoadDevices()
        setupControlPad()
    }

    override fun onResume() {
        super.onResume()
        // Recharge la liste à chaque retour sur l'écran, au cas où l'utilisateur vient
        // d'appairer un nouvel appareil depuis les paramètres système.
        if (hasBluetoothPermission()) loadPairedDevices()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopDiscoverySafely()
        unregisterReceiver(discoveryReceiver)
        equalizer?.release()
    }

    private fun hasBluetoothPermission(): Boolean {
        val needed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Manifest.permission.BLUETOOTH_CONNECT
        } else {
            Manifest.permission.ACCESS_FINE_LOCATION
        }
        return ContextCompat.checkSelfPermission(this, needed) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkPermissionsAndLoadDevices() {
        val neededPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        if (neededPermissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) {
            ensureBluetoothEnabledThenLoad()
        } else {
            requestPermissionLauncher.launch(neededPermissions)
        }
    }

    @SuppressLint("MissingPermission")
    private fun ensureBluetoothEnabledThenLoad() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            Toast.makeText(this, "Ce téléphone ne supporte pas le Bluetooth.", Toast.LENGTH_LONG).show()
            return
        }
        if (!adapter.isEnabled) {
            // Demande l'activation du Bluetooth via la boîte de dialogue système standard,
            // plutôt que de simplement dire à l'utilisateur d'aller le faire dans les paramètres.
            enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        loadPairedDevices()
    }

    @SuppressLint("MissingPermission")
    private fun toggleDiscovery() {
        val adapter = bluetoothAdapter ?: return
        if (!hasBluetoothPermission()) {
            checkPermissionsAndLoadDevices()
            return
        }
        if (isDiscovering) {
            stopDiscoverySafely()
            return
        }
        discoveredDevices.clear()
        refreshDiscoveredList()
        isDiscovering = adapter.startDiscovery()
        if (isDiscovering) {
            binding.btnScanDevices.text = "⏳ Recherche en cours... (touche pour arrêter)"
        } else {
            Toast.makeText(this, "Impossible de démarrer la recherche.", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopDiscoverySafely() {
        if (isDiscovering) {
            bluetoothAdapter?.cancelDiscovery()
            isDiscovering = false
            binding.btnScanDevices.text = "🔍 Rechercher des appareils à proximité"
        }
    }

    private fun refreshDiscoveredList() {
        binding.discoveredLabel.visibility = if (discoveredDevices.isEmpty()) View.GONE else View.VISIBLE
        binding.discoveredList.visibility = if (discoveredDevices.isEmpty()) View.GONE else View.VISIBLE
        binding.discoveredList.adapter = BluetoothDeviceAdapter(discoveredDevices.toList(), null) { device ->
            pairDevice(device)
        }
    }

    @SuppressLint("MissingPermission")
    private fun pairDevice(device: BluetoothDevice) {
        Toast.makeText(this, "Appairage avec ${device.name ?: device.address}...", Toast.LENGTH_SHORT).show()
        stopDiscoverySafely()
        device.createBond() // Le résultat arrive de façon asynchrone via ACTION_BOND_STATE_CHANGED ci-dessus.
    }

    @SuppressLint("MissingPermission") // Vérifié via hasBluetoothPermission()/checkPermissionsAndLoadDevices()
    private fun loadPairedDevices() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) return

        val pairedDevices = BluetoothDeviceAdapter.sortForDisplay(adapter.bondedDevices.toList(), preferences)
        if (pairedDevices.isEmpty()) {
            binding.statusText.text = getString(com.deboss.remotecontrol.R.string.bt_no_devices)
            return
        }

        binding.statusText.text = getString(com.deboss.remotecontrol.R.string.bt_select_device)
        val lastUsed = preferences.lastBluetoothDeviceAddress
        binding.deviceList.adapter = BluetoothDeviceAdapter(pairedDevices, lastUsed, preferences) { device ->
            onDeviceSelected(device)
        }

        // Si l'appareil précédemment utilisé est toujours dans la liste, on ouvre directement
        // le pavé de contrôle pour lui, pour éviter une étape inutile.
        pairedDevices.firstOrNull { it.address == lastUsed }?.let { onDeviceSelected(it) }
    }

    @SuppressLint("MissingPermission")
    private fun onDeviceSelected(device: BluetoothDevice) {
        val isAudioDevice = device.bluetoothClass?.majorDeviceClass ==
            android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO

        binding.statusText.text = if (isAudioDevice) {
            "Connecté à : ${device.name ?: device.address}"
        } else {
            "⚠️ ${device.name ?: device.address} ne semble pas être un appareil audio — " +
                "les commandes ci-dessous risquent de ne rien faire."
        }
        binding.controlPad.visibility = View.VISIBLE
        preferences.lastBluetoothDeviceAddress = device.address
        // Remarque : on ne fait pas de connexion socket manuelle ici. Le système Android gère
        // déjà la connexion audio Bluetooth (A2DP/AVRCP) dès que l'appareil est appairé et à
        // portée. On envoie simplement les commandes média standard ci-dessous.
    }

    private fun setupControlPad() {
        binding.btnPlayPause.setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        binding.btnNext.setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }
        binding.btnPrev.setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }

        binding.btnVolUp.setOnClickListener {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI
            )
        }
        binding.btnVolDown.setOnClickListener {
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI
            )
        }

        binding.btnEqualizer.setOnClickListener { toggleEqualizerPanel() }
    }

    /**
     * Affiche (ou masque) la liste des préréglages EQ, en initialisant l'effet audio
     * la première fois. On attache l'effet à la session audio globale (0) plutôt qu'à
     * une session précise, pour qu'il s'applique à tout le son qui sort du téléphone —
     * c'est la seule façon de toucher l'app de musique de l'utilisateur depuis notre app.
     *
     * ⚠️ Ne fonctionne pas garanti sur tous les téléphones : certains fabricants
     * (notamment Samsung) restreignent les effets sur la session globale.
     */
    private fun toggleEqualizerPanel() {
        if (binding.eqPresetList.visibility == View.VISIBLE) {
            binding.eqPresetList.visibility = View.GONE
            return
        }

        if (equalizer == null) {
            try {
                equalizer = Equalizer(0, 0).apply { enabled = true }
            } catch (e: Exception) {
                binding.eqStatusText.text = "Égaliseur non supporté sur ce téléphone (${e.message ?: "erreur inconnue"})."
                return
            }
        }

        val eq = equalizer ?: return
        val presetCount = eq.numberOfPresets
        if (presetCount <= 0) {
            binding.eqStatusText.text = "Aucun préréglage disponible sur ce téléphone."
            return
        }

        val presetNames = (0 until presetCount).map { eq.getPresetName(it.toShort()) }
        binding.eqStatusText.text = "Choisis un style — s'applique à tout le son du téléphone."
        binding.eqPresetList.layoutManager = LinearLayoutManager(this)
        binding.eqPresetList.adapter = EqPresetAdapter(presetNames) { index ->
            try {
                eq.usePreset(index.toShort())
                binding.eqStatusText.text = "Préréglage actif : ${presetNames[index]}"
            } catch (e: Exception) {
                binding.eqStatusText.text = "Impossible d'appliquer ce préréglage : ${e.message}"
            }
        }
        binding.eqPresetList.visibility = View.VISIBLE
    }

    /**
     * Envoie un événement "touche média" standard (down puis up), exactement comme le ferait
     * un bouton physique sur un casque/enceinte Bluetooth. Android le transmet à l'application
     * de musique actuellement active (Spotify, YouTube Music, lecteur système, etc.).
     */
    private fun sendMediaKey(keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}
