package com.deboss.remotecontrol.scan

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.deboss.remotecontrol.data.IrCodeRepository
import com.deboss.remotecontrol.databinding.ActivityCameraScanBinding
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Scanne l'appareil ou sa télécommande avec la caméra pour tenter de reconnaître
 * automatiquement la marque (via reconnaissance de texte / ML Kit), puis propose
 * de basculer directement vers le module IR avec la marque pré-sélectionnée.
 *
 * Important : ceci reconnaît un NOM DE MARQUE écrit sur l'appareil, pas un signal
 * infrarouge. Si aucune correspondance n'est trouvée dans notre base, l'utilisateur
 * doit choisir manuellement sa marque dans l'écran IR classique.
 */
class CameraScanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCameraScanBinding
    private lateinit var imageCapture: ImageCapture
    private lateinit var repository: IrCodeRepository

    private val requestCameraPermission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera() else {
            Toast.makeText(this, "Pas d'accès caméra — passage à la sélection manuelle.", Toast.LENGTH_LONG).show()
            openManualSelection()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCameraScanBinding.inflate(layoutInflater)
        setContentView(binding.root)
        repository = IrCodeRepository(this)

        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY)) {
            Toast.makeText(this, "Ce téléphone n'a pas de caméra utilisable. Passage à la sélection manuelle.", Toast.LENGTH_LONG).show()
            openManualSelection()
            return
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            requestCameraPermission.launch(Manifest.permission.CAMERA)
        }

        binding.btnCapture.setOnClickListener { capturePhoto() }
        binding.btnManualSelect.setOnClickListener { openManualSelection() }
    }

    private fun openManualSelection() {
        startActivity(android.content.Intent(this, com.deboss.remotecontrol.ir.IrControlActivity::class.java))
        finish()
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.cameraPreview.surfaceProvider)
            }
            imageCapture = ImageCapture.Builder().build()

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture
                )
            } catch (e: Exception) {
                Toast.makeText(this, "Impossible de démarrer la caméra : ${e.message}", Toast.LENGTH_LONG).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun capturePhoto() {
        imageCapture.takePicture(
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    runTextRecognition(image)
                }

                override fun onError(exception: ImageCaptureException) {
                    Toast.makeText(this@CameraScanActivity, "Échec de la capture : ${exception.message}", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    @androidx.camera.core.ExperimentalGetImage
    private fun runTextRecognition(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        recognizer.process(inputImage)
            .addOnSuccessListener { result ->
                val recognizedText = result.text
                val matchedBrand = repository.guessBrandFromText(recognizedText)
                if (matchedBrand != null) {
                    binding.scanResultText.text = "Marque reconnue : ${matchedBrand.brand} (${matchedBrand.deviceType})"
                    Toast.makeText(this, "Trouvé : ${matchedBrand.brand}. Ouverture de l'écran de contrôle...", Toast.LENGTH_SHORT).show()
                    val intent = android.content.Intent(this, com.deboss.remotecontrol.ir.IrControlActivity::class.java)
                    intent.putExtra(com.deboss.remotecontrol.ir.IrControlActivity.EXTRA_PRESELECTED_BRAND, matchedBrand.brand)
                    startActivity(intent)
                    finish()
                } else {
                    binding.scanResultText.text = "Texte lu : \"$recognizedText\"\nAucune marque reconnue dans la base — sélection manuelle nécessaire."
                }
            }
            .addOnFailureListener { exception ->
                val message = if (exception.message?.contains("network", ignoreCase = true) == true ||
                    exception.message?.contains("download", ignoreCase = true) == true
                ) {
                    "La reconnaissance de texte a besoin d'une connexion internet la toute première fois " +
                        "(pour télécharger son modèle). Connecte-toi au wifi/données une fois, puis " +
                        "réessaie — ensuite ça marche hors-ligne."
                } else {
                    "Échec de la reconnaissance de texte : ${exception.message}"
                }
                binding.scanResultText.text = message
                Toast.makeText(this, "Reconnaissance impossible, tu peux choisir la marque manuellement.", Toast.LENGTH_LONG).show()
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }
}
