package com.deboss.remotecontrol.ir

import android.hardware.ConsumerIrManager
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.deboss.remotecontrol.data.AppPreferences
import com.deboss.remotecontrol.data.IrBrand
import com.deboss.remotecontrol.data.IrCode
import com.deboss.remotecontrol.data.IrCodeRepository
import com.deboss.remotecontrol.databinding.ActivityIrControlBinding

/**
 * Contrôle un appareil infrarouge (TV, climatiseur...) à partir de la base de codes locale.
 *
 * ATTENTION MATÉRIELLE : cette fonctionnalité ne marche QUE si le téléphone possède une
 * puce émettrice infrarouge (ConsumerIrManager). La plupart des téléphones Android sortis
 * après ~2019-2020 n'en ont plus. On vérifie ça au démarrage et on prévient clairement
 * l'utilisateur si ce n'est pas disponible, plutôt que de planter silencieusement.
 */
class IrControlActivity : AppCompatActivity() {

    private lateinit var binding: ActivityIrControlBinding
    private var irManager: ConsumerIrManager? = null
    private lateinit var repository: IrCodeRepository
    private lateinit var preferences: AppPreferences
    private var selectedBrand: IrBrand? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityIrControlBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = IrCodeRepository(this)
        preferences = AppPreferences(this)
        irManager = getSystemService(CONSUMER_IR_SERVICE) as? ConsumerIrManager

        checkIrAvailability()
        setupBrandSelector()
        setupControlButtons()
    }

    private fun checkIrAvailability() {
        val available = irManager?.hasIrEmitter() == true
        binding.irStatusText.text = if (available) {
            "Émetteur infrarouge détecté ✅ — choisis la marque de ton appareil ci-dessous."
        } else {
            getString(com.deboss.remotecontrol.R.string.ir_not_available)
        }
        binding.irControlPad.visibility = View.GONE
        if (!available) {
            binding.brandSpinner.isEnabled = false
        }
    }

    private fun setupBrandSelector() {
        val brands = repository.getAllBrands()
        val brandNames = brands.map { "${it.brand} (${it.deviceType})" }
        binding.brandSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, brandNames
        )

        binding.brandSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedBrand = brands.getOrNull(position)
                selectedBrand?.let { preferences.lastIrBrand = it.brand }
                binding.irControlPad.visibility = if (irManager?.hasIrEmitter() == true) View.VISIBLE else View.GONE
                updateButtonAvailability()
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        // Priorité : marque transmise par le scan caméra, sinon dernière marque utilisée,
        // sinon rien (l'utilisateur choisit lui-même dans la liste).
        val brandToPreselect = intent.getStringExtra(EXTRA_PRESELECTED_BRAND) ?: preferences.lastIrBrand
        val preselectIndex = brands.indexOfFirst { it.brand.equals(brandToPreselect, ignoreCase = true) }
        if (preselectIndex >= 0) {
            binding.brandSpinner.setSelection(preselectIndex)
            selectedBrand = brands[preselectIndex]
            updateButtonAvailability()
        }
    }

    /**
     * Grise (plutôt que masque) les boutons pour lesquels la marque sélectionnée n'a
     * pas de code connu, pour que l'utilisateur comprenne tout de suite ce qui est
     * disponible sans avoir à cliquer pour le découvrir.
     */
    private fun updateButtonAvailability() {
        val codes = selectedBrand?.codes.orEmpty()
        binding.btnPower.isEnabled = codes.containsKey("power")
        binding.btnIrVolUp.isEnabled = codes.containsKey("volumeUp")
        binding.btnIrVolDown.isEnabled = codes.containsKey("volumeDown")
        binding.btnChannelUp.isEnabled = codes.containsKey("channelUp")
        binding.btnChannelDown.isEnabled = codes.containsKey("channelDown")
    }

    private fun setupControlButtons() {
        binding.btnPower.setOnClickListener { sendCode("power") }
        binding.btnIrVolUp.setOnClickListener { sendCode("volumeUp") }
        binding.btnIrVolDown.setOnClickListener { sendCode("volumeDown") }
        binding.btnChannelUp.setOnClickListener { sendCode("channelUp") }
        binding.btnChannelDown.setOnClickListener { sendCode("channelDown") }
    }

    private fun sendCode(action: String) {
        val manager = irManager
        val brand = selectedBrand
        if (manager == null || !manager.hasIrEmitter()) {
            Toast.makeText(this, "Pas d'émetteur infrarouge sur ce téléphone.", Toast.LENGTH_SHORT).show()
            return
        }
        val code: IrCode? = brand?.codes?.get(action)
        if (code == null) {
            Toast.makeText(this, "Pas de code disponible pour cette action sur cette marque.", Toast.LENGTH_SHORT).show()
            return
        }
        // Certains protocoles (Sony/SIRC notamment) exigent l'envoi répété de la même commande
        // pour être reconnus de façon fiable par l'appareil. On respecte ça ici avec un petit
        // délai entre chaque envoi (~40ms), plutôt que d'envoyer une seule fois et laisser
        // l'utilisateur réappuyer lui-même en cas d'échec.
        val handler = android.os.Handler(mainLooper)
        for (i in 0 until code.repeatCount) {
            handler.postDelayed({ manager.transmit(code.frequencyHz, code.pattern) }, i * 45L)
        }
    }

    companion object {
        /** Nom de la marque à présélectionner, transmis par exemple depuis l'écran de scan caméra. */
        const val EXTRA_PRESELECTED_BRAND = "extra_preselected_brand"
    }
}
