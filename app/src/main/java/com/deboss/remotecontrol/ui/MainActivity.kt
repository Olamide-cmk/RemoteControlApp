package com.deboss.remotecontrol.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.deboss.remotecontrol.bluetooth.BluetoothControlActivity
import com.deboss.remotecontrol.databinding.ActivityMainBinding
import com.deboss.remotecontrol.ir.IrControlActivity
import com.deboss.remotecontrol.scan.CameraScanActivity

/**
 * Écran d'accueil : point d'entrée de l'application.
 * L'utilisateur choisit s'il veut contrôler un appareil Bluetooth,
 * un appareil infrarouge, ou scanner un appareil pour l'identifier automatiquement.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBluetooth.setOnClickListener {
            startActivity(Intent(this, BluetoothControlActivity::class.java))
        }

        binding.btnInfrared.setOnClickListener {
            startActivity(Intent(this, IrControlActivity::class.java))
        }

        binding.btnScanCamera.setOnClickListener {
            startActivity(Intent(this, CameraScanActivity::class.java))
        }
    }
}
