package com.raptor.fishai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.Surface
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import java.io.File

class FreshnessCaptureActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_FRESHNESS_SCORE = "extra_freshness_score"
        const val EXTRA_FRESHNESS_IMAGE_URI = "extra_freshness_image_uri"
    }

    private lateinit var previewView: PreviewView
    private lateinit var capturedImageView: ImageView
    private lateinit var buttonShutter: View
    private lateinit var buttonGallery: View
    private lateinit var buttonCancel: MaterialButton
    private lateinit var buttonUseScore: MaterialButton
    private lateinit var scoreText: TextView
    private lateinit var statusText: TextView

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var isStartingCamera = false
    private var isCaptureInProgress = false
    private var pendingScore: Float? = null
    private var pendingImageUri: Uri? = null
    private var regressor: FishQualityRegressor? = null

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCameraPreview()
            } else {
                Toast.makeText(this, R.string.camera_permission_required, Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_freshness_capture)

        val rootView = findViewById<View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, systemBars.top, 0, systemBars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(rootView)

        previewView = findViewById(R.id.camera_preview)
        capturedImageView = findViewById(R.id.captured_image)
        buttonShutter = findViewById(R.id.button_shutter)
        buttonGallery = findViewById(R.id.button_gallery)
        buttonCancel = findViewById(R.id.button_cancel_freshness)
        buttonUseScore = findViewById(R.id.button_use_freshness)
        scoreText = findViewById(R.id.text_freshness_score)
        statusText = findViewById(R.id.text_freshness_status)

        regressor = FishQualityRegressor(applicationContext)
        buttonGallery.visibility = View.GONE

        regressor?.initializationError?.let { initError ->
            statusText.text = getString(R.string.freshness_init_failed_format, initError)
            buttonShutter.isEnabled = false
        }

        buttonShutter.setOnClickListener { captureFromCamera() }
        buttonCancel.setOnClickListener {
            setResult(RESULT_CANCELED)
            finish()
        }
        buttonUseScore.setOnClickListener {
            val score = pendingScore ?: return@setOnClickListener
            val resultIntent = Intent().apply {
                putExtra(EXTRA_FRESHNESS_SCORE, score)
                pendingImageUri?.toString()?.let { putExtra(EXTRA_FRESHNESS_IMAGE_URI, it) }
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        }

        ensureCameraReady()
    }

    override fun onStop() {
        super.onStop()
        cameraProvider?.unbindAll()
        imageCapture = null
        isStartingCamera = false
    }

    override fun onDestroy() {
        regressor?.close()
        super.onDestroy()
    }

    private fun ensureCameraReady() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCameraPreview()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCameraPreview() {
        if (isStartingCamera || imageCapture != null) return
        isStartingCamera = true

        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener(
            {
                try {
                    val provider = cameraProviderFuture.get()
                    cameraProvider = provider

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setTargetRotation(previewView.display?.rotation ?: Surface.ROTATION_0)
                        .setJpegQuality(90)
                        .build()

                    provider.unbindAll()
                    provider.bindToLifecycle(
                        this,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture
                    )
                } catch (_: Exception) {
                    Toast.makeText(this, R.string.camera_initializing, Toast.LENGTH_SHORT).show()
                } finally {
                    isStartingCamera = false
                }
            },
            ContextCompat.getMainExecutor(this)
        )
    }

    private fun captureFromCamera() {
        if (isCaptureInProgress) return
        if (regressor?.initializationError != null) {
            Toast.makeText(this, R.string.freshness_model_unavailable, Toast.LENGTH_SHORT).show()
            return
        }

        val capture = imageCapture
        if (capture == null) {
            ensureCameraReady()
            Toast.makeText(this, R.string.camera_initializing, Toast.LENGTH_SHORT).show()
            return
        }

        isCaptureInProgress = true
        buttonShutter.isEnabled = false
        buttonUseScore.isEnabled = false
        statusText.text = getString(R.string.freshness_processing)

        val outputFile = createTempImageFile()
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val capturedUri = FileProvider.getUriForFile(
                        this@FreshnessCaptureActivity,
                        "$packageName.fileprovider",
                        outputFile
                    )
                    runFreshnessPrediction(capturedUri)
                }

                override fun onError(exception: ImageCaptureException) {
                    isCaptureInProgress = false
                    buttonShutter.isEnabled = true
                    statusText.text = getString(R.string.capture_failed)
                    Toast.makeText(
                        this@FreshnessCaptureActivity,
                        exception.localizedMessage ?: getString(R.string.capture_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    private fun runFreshnessPrediction(imageUri: Uri) {
        pendingImageUri = imageUri
        capturedImageView.setImageURI(imageUri)
        capturedImageView.visibility = View.VISIBLE

        Thread {
            val score = regressor?.predict(imageUri)
            runOnUiThread {
                isCaptureInProgress = false
                buttonShutter.isEnabled = true

                if (score == null) {
                    scoreText.text = getString(R.string.freshness_score_placeholder)
                    buttonUseScore.isEnabled = false
                    val reason = regressor?.lastInferenceError
                    statusText.text = if (reason.isNullOrBlank()) {
                        getString(R.string.freshness_failed)
                    } else {
                        getString(R.string.freshness_failed_reason_format, reason)
                    }
                    return@runOnUiThread
                }

                pendingScore = score
                scoreText.text = getString(R.string.freshness_score_value_format, score)
                statusText.text = getString(
                    R.string.freshness_score_status_format,
                    regressor?.interpretScore(score).orEmpty()
                )
                buttonUseScore.isEnabled = true
            }
        }.start()
    }

    private fun createTempImageFile(): File {
        val freshnessDir = File(cacheDir, "freshness").apply { mkdirs() }
        return File.createTempFile("freshness_", ".jpg", freshnessDir)
    }
}


