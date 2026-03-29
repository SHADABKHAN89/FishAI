package com.raptor.fishai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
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
import com.raptor.fishai.data.local.AllFishEntity
import com.raptor.fishai.data.local.FishAiDatabase
import com.google.android.material.button.MaterialButton
import java.io.File
import java.util.Locale
import java.util.regex.Pattern

class AnalyzeActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_SOURCE_URI = "extra_source_uri"
        private const val EXTRA_CROP_ERROR = "extra_crop_error"
    }

    private enum class UiState {
        CAPTURE,
        CAPTURING,
        READY_TO_ANALYZE,
        ANALYZING,
        ANALYZED
    }

    private lateinit var previewView: PreviewView
    private lateinit var selectedImageView: ImageView
    private lateinit var buttonGallery: View
    private lateinit var buttonShutter: View
    private lateinit var buttonAnalyze: MaterialButton
    private lateinit var buttonRetry: MaterialButton
    private lateinit var captureControls: View
    private lateinit var analyzeControls: LinearLayout
    private lateinit var resultText: TextView
    private lateinit var buttonForward: ImageButton

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var isStartingCamera: Boolean = false
    private var isCaptureInProgress: Boolean = false
    private var selectedImageUri: Uri? = null
    private var uiState: UiState = UiState.CAPTURE
    private var classifier: TFLiteClassifier? = null
    private val fishDao by lazy { FishAiDatabase.getInstance(applicationContext).allFishDao() }
    private var modelInitError: String? = null
    @Volatile
    private var isModelInitializing: Boolean = true

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startCameraPreview()
            } else {
                showToast(getString(R.string.camera_permission_required))
            }
        }

    private val galleryPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult

            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some providers do not allow persistable grants; reading the URI can still work.
            }

            launchSquareCrop(uri)
        }

    private val cropLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val outputUri = result.data?.data ?: return@registerForActivityResult
                showSelectedImage(outputUri)
                return@registerForActivityResult
            }

            val cropError = result.data?.getStringExtra(EXTRA_CROP_ERROR)
            if (!cropError.isNullOrBlank()) {
                showToast(cropError)
            }
        }

    private val fishLabelById by lazy { loadFishLabelsFromSqlAsset() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_analyze)

        val rootView = findViewById<View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, systemBars.top, 0, systemBars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(rootView)

        previewView = findViewById(R.id.camera_preview)
        selectedImageView = findViewById(R.id.captured_image)
        buttonGallery = findViewById(R.id.button_gallery)
        buttonShutter = findViewById(R.id.button_shutter)
        buttonAnalyze = findViewById(R.id.button_analyze_image)
        buttonRetry = findViewById(R.id.button_retry)
        captureControls = findViewById(R.id.capture_controls)
        analyzeControls = findViewById(R.id.analyze_controls)
        resultText = findViewById(R.id.analysis_result)
        buttonForward = findViewById(R.id.button_forward)

        buttonAnalyze.isEnabled = false
        bindBottomNavigation()
        initializeClassifierAsync()

        buttonGallery.setOnClickListener {
            galleryPickerLauncher.launch(arrayOf("image/*"))
        }

        buttonShutter.setOnClickListener {
            captureFromCamera()
        }

        buttonAnalyze.setOnClickListener {
            analyzeSelectedImage()
        }

        buttonRetry.setOnClickListener {
            resetToCaptureState()
        }

        buttonForward.setOnClickListener {
            resetToCaptureState()
            showToast(getString(R.string.ready_for_next_analysis))
        }

        updateUi(UiState.CAPTURE)
    }

    private fun bindBottomNavigation() {
        findViewById<View>(R.id.nav_analyze)?.isEnabled = false
        findViewById<View>(R.id.nav_map)?.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        if (uiState == UiState.CAPTURE) {
            ensureCameraReady()
        }
    }

    override fun onStop() {
        super.onStop()
        cameraProvider?.unbindAll()
        imageCapture = null
        isStartingCamera = false
    }

    override fun onDestroy() {
        classifier?.close()
        super.onDestroy()
    }


    private fun ensureCameraReady() {
        if (hasCameraPermission()) {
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
                    val cameraProvider = cameraProviderFuture.get()
                    this.cameraProvider = cameraProvider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setTargetRotation(previewView.display?.rotation ?: Surface.ROTATION_0)
                        .setJpegQuality(90)
                        .build()

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        this,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture
                    )
                } catch (e: Exception) {
                    showToast(e.localizedMessage ?: getString(R.string.camera_initializing))
                } finally {
                    isStartingCamera = false
                }
            },
            ContextCompat.getMainExecutor(this)
        )
    }

    private fun captureFromCamera() {
        if (isCaptureInProgress) return

        val captureUseCase = imageCapture
        if (captureUseCase == null) {
            ensureCameraReady()
            showToast(getString(R.string.camera_initializing))
            return
        }

        isCaptureInProgress = true
        buttonShutter.isEnabled = false
        buttonShutter.animate().scaleX(0.9f).scaleY(0.9f).setDuration(70).withEndAction {
            buttonShutter.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
        }.start()

        showFrozenPreviewFrame()

        val captureStartMs = SystemClock.elapsedRealtime()

        val outputFile = createTempImageFile("capture")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()

        captureUseCase.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val elapsedMs = SystemClock.elapsedRealtime() - captureStartMs
                    Log.d("AnalyzeActivity", "Capture finished in ${elapsedMs}ms")

                    val capturedUri = FileProvider.getUriForFile(
                        this@AnalyzeActivity,
                        "$packageName.fileprovider",
                        outputFile
                    )
                    isCaptureInProgress = false
                    showSelectedImage(capturedUri)
                }

                override fun onError(exception: ImageCaptureException) {
                    isCaptureInProgress = false
                    buttonShutter.isEnabled = true
                    resetToCaptureState()
                    showToast(exception.localizedMessage ?: getString(R.string.capture_failed))
                }
            }
        )
    }

    private fun showFrozenPreviewFrame() {
        val snapshot = previewView.bitmap ?: return
        selectedImageUri = null
        selectedImageView.setImageBitmap(snapshot)
        resultText.text = ""
        updateUi(UiState.CAPTURING)
    }

    private fun launchSquareCrop(sourceUri: Uri) {
        val cropIntent = Intent().apply {
            setClassName(packageName, "$packageName.CropActivity")
            putExtra(EXTRA_SOURCE_URI, sourceUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }

        cropLauncher.launch(cropIntent)
    }

    private fun showSelectedImage(uri: Uri) {
        selectedImageUri = uri
        selectedImageView.setImageURI(uri)
        resultText.text = ""
        updateUi(UiState.READY_TO_ANALYZE)
    }

    private fun updateUi(newState: UiState) {
        uiState = newState

        val isCaptureState = newState == UiState.CAPTURE
        val isCapturing = newState == UiState.CAPTURING
        val isAnalyzing = newState == UiState.ANALYZING
        val isAnalyzed = newState == UiState.ANALYZED

        previewView.visibility = if (isCaptureState) View.VISIBLE else View.GONE
        selectedImageView.visibility = if (isCaptureState) View.GONE else View.VISIBLE

        captureControls.visibility = if (isCaptureState) View.VISIBLE else View.GONE
        analyzeControls.visibility = if (isCaptureState) View.GONE else View.VISIBLE

        resultText.visibility = if (isAnalyzing || isAnalyzed) View.VISIBLE else View.GONE
        buttonForward.visibility = if (isAnalyzed) View.VISIBLE else View.GONE
        buttonAnalyze.isEnabled =
            !isAnalyzing && !isCapturing && !isModelInitializing && classifier != null && selectedImageUri != null
        buttonRetry.isEnabled = !isAnalyzing && !isCapturing
        buttonGallery.isEnabled = !isAnalyzing && !isCapturing
        buttonShutter.isEnabled = !isAnalyzing && !isCapturing && !isCaptureInProgress

        if (isCaptureState) {
            ensureCameraReady()
        }
    }

    private fun resolvePredictedFish(predictedClassIndex: Int): AllFishEntity? {
        fishDao.getByFishId(predictedClassIndex)?.let { return it }

        // Some exported models use 1-based class IDs while our DB is 0-based.
        if (predictedClassIndex > 0) {
            fishDao.getByFishId(predictedClassIndex - 1)?.let { return it }
        }

        val allFish = fishDao.getAll()
        if (allFish.isEmpty()) return null

        return when {
            predictedClassIndex in allFish.indices -> allFish[predictedClassIndex]
            predictedClassIndex - 1 in allFish.indices -> allFish[predictedClassIndex - 1]
            else -> null
        }
    }

    private fun loadFishLabelsFromSqlAsset(): Map<Int, String> {
        val pattern = Pattern.compile("VALUES \\((\\d+), '([^']*)'")
        return try {
            assets.open("allFish.sql").bufferedReader().useLines { lines ->
                buildMap {
                    lines.forEach { line ->
                        val matcher = pattern.matcher(line)
                        if (matcher.find()) {
                            val id = matcher.group(1)?.toIntOrNull() ?: return@forEach
                            val commonName = matcher.group(2).orEmpty()
                            if (commonName.isNotBlank()) {
                                put(id, commonName)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("AnalyzeActivity", "Failed to load labels from allFish.sql", e)
            emptyMap()
        }
    }

    private fun resolveFishCommonName(predictedClassIndex: Int, fish: AllFishEntity?): String {
        fish?.commonName?.takeIf { it.isNotBlank() }?.let { return it }

        fishLabelById[predictedClassIndex]?.let { return it }
        if (predictedClassIndex > 0) {
            fishLabelById[predictedClassIndex - 1]?.let { return it }
        }

        return "Unknown fish"
    }

    private fun analyzeSelectedImage() {
        if (isModelInitializing) {
            showToast("Model is still initializing. Please wait.")
            return
        }

        val imageUri = selectedImageUri
        if (imageUri == null) {
            showToast(getString(R.string.select_image_first))
            return
        }

        val modelClassifier = classifier
        if (modelClassifier == null) {
            val error = modelInitError ?: getString(R.string.model_not_initialized)
            showToast(error)
            return
        }

        resultText.text = getString(R.string.analysis_in_progress)
        updateUi(UiState.ANALYZING)

        Thread {
            val result = modelClassifier.classifyImageFromUri(imageUri)
            val fish = result?.let { resolvePredictedFish(it.first) }
            runOnUiThread {
                if (result == null) {
                    resultText.visibility = View.GONE
                    updateUi(UiState.READY_TO_ANALYZE)
                    val reason = modelClassifier.lastInferenceError
                    showToast(
                        if (reason.isNullOrBlank()) getString(R.string.inference_failed)
                        else "Inference failed: $reason"
                    )
                    return@runOnUiThread
                }

                resultText.text = buildString {
                    append("Fish: ")
                    append(resolveFishCommonName(result.first, fish))
                    val scientificName = fish?.scientificName
                    if (!scientificName.isNullOrBlank()) {
                        append("\nScientific Name: ")
                        append(scientificName)
                    }
                    append("\nConfidence: ")
                    append(String.format(Locale.US, "%.2f%%", result.second * 100f))
                    append("\nInference: ")
                    append(modelClassifier.lastInferenceTimeMs)
                    append(" ms")
                }
                updateUi(UiState.ANALYZED)
            }
        }.start()
    }

    private fun resetToCaptureState() {
        selectedImageUri = null
        selectedImageView.setImageDrawable(null)
        resultText.text = ""
        updateUi(UiState.CAPTURE)
    }

    private fun createTempImageFile(prefix: String): File {
        val imageDir = File(cacheDir, "analysis_images")
        if (!imageDir.exists()) {
            imageDir.mkdirs()
        }

        return File.createTempFile("${prefix}_", ".jpg", imageDir)
    }

    private fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun initializeClassifierAsync() {
        isModelInitializing = true
        Thread {
            val loadedClassifier = try {
                TFLiteClassifier(this).also {
                    modelInitError = it.initializationError
                }
            } catch (e: Exception) {
                modelInitError = e.localizedMessage ?: e.javaClass.simpleName
                Log.e("AnalyzeActivity", "Failed to initialize TFLite classifier", e)
                null
            }

            runOnUiThread {
                classifier = loadedClassifier
                isModelInitializing = false
                updateUi(uiState)

                if (classifier == null || modelInitError != null) {
                    showToast("Model init failed: ${modelInitError ?: "unknown error"}")
                }
            }
        }.start()
    }
}
