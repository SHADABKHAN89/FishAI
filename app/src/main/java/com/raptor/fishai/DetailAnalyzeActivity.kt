package com.raptor.fishai

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton
import com.raptor.fishai.data.local.FishAiDatabase
import com.raptor.fishai.data.local.PreviousCatchEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DetailAnalyzeActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_IMAGE_URI = "extra_image_uri"
        const val EXTRA_FISH_ID = "extra_fish_id"
        const val EXTRA_FISH_NAME = "extra_fish_name"
        const val EXTRA_SCIENTIFIC_NAME = "extra_scientific_name"
        const val EXTRA_CONFIDENCE_PERCENT = "extra_confidence_percent"
        const val EXTRA_CAPTURE_TIME_MILLIS = "extra_capture_time_millis"
        const val EXTRA_LOCATION_NAME = "extra_location_name"
        const val EXTRA_CAPTURE_TIME_TEXT = "extra_capture_time_text"
        const val EXTRA_LOCATION_TEXT = "extra_location_text"
        const val EXTRA_LATITUDE = "extra_latitude"
        const val EXTRA_LONGITUDE = "extra_longitude"
        const val EXTRA_LENGTH = "extra_length"
        const val EXTRA_WEIGHT = "extra_weight"
        const val EXTRA_FRESHNESS_SCORE = "extra_freshness_score"
        const val EXTRA_ADDITIONAL_IMAGE_URIS = "extra_additional_image_uris"
        private const val EXTRA_IMAGES_NOTE_PREFIX = "[extra_images]"
        private const val EXTRA_IMAGES_NOTE_SUFFIX = "[/extra_images]"
    }

    private val previousCatchDao by lazy { FishAiDatabase.getInstance(applicationContext).previousCatchDao() }
    private var currentFreshnessScore: Float? = null
    private var currentFreshnessImageUri: String? = null
    private val currentAdditionalImageUris = mutableListOf<String>()

    private val freshnessCaptureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) return@registerForActivityResult

            val score = result.data?.getFloatExtra(
                FreshnessCaptureActivity.EXTRA_FRESHNESS_SCORE,
                Float.NaN
            ) ?: Float.NaN
            if (score.isNaN()) return@registerForActivityResult

            currentFreshnessScore = score
            currentFreshnessImageUri = result.data?.getStringExtra(
                FreshnessCaptureActivity.EXTRA_FRESHNESS_IMAGE_URI
            )
            bindFreshnessState()
        }

    private val addPicturesLauncher =
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
            if (uris.isEmpty()) return@registerForActivityResult
            currentAdditionalImageUris.clear()
            currentAdditionalImageUris.addAll(uris.map(Uri::toString))
            bindAdditionalPicturesState()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.detail_analyze)

        val rootView = findViewById<android.view.View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, systemBars.top, 0, systemBars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(rootView)

        bindDetailData()
    }

    private fun bindDetailData() {
        val fishImageView = findViewById<ImageView>(R.id.image_verified_fish)
        val fishNameText = findViewById<TextView>(R.id.text_detail_fish_name)
        val scientificNameText = findViewById<TextView>(R.id.text_detail_scientific_name)
        val fishMetaText = findViewById<TextView>(R.id.text_detail_fish_id_confidence)
        val captureDateText = findViewById<TextView>(R.id.text_detail_capture_date)
        val locationNameText = findViewById<TextView>(R.id.text_detail_location_name)
        val coordinatesText = findViewById<TextView>(R.id.text_detail_coordinates)
        val noteInput = findViewById<EditText>(R.id.edit_detail_note)
        val saveButton = findViewById<MaterialButton>(R.id.button_save_catch)
        val estimateFreshnessCard = findViewById<android.view.View>(R.id.card_estimate_freshness)
        val addMorePicturesCard = findViewById<View>(R.id.card_add_more_pictures)

        val imageUriString = intent.getStringExtra(EXTRA_IMAGE_URI)
        val fishId = intent.getIntExtra(EXTRA_FISH_ID, -1)
        val fishName = intent.getStringExtra(EXTRA_FISH_NAME).orEmpty()
        val scientificName = intent.getStringExtra(EXTRA_SCIENTIFIC_NAME).orEmpty()
        val confidencePercent = intent.getFloatExtra(EXTRA_CONFIDENCE_PERCENT, 0f)
        val captureTimeMillis = intent.getLongExtra(EXTRA_CAPTURE_TIME_MILLIS, 0L)
        val locationName = intent.getStringExtra(EXTRA_LOCATION_NAME).orEmpty()
        val captureTimeText = intent.getStringExtra(EXTRA_CAPTURE_TIME_TEXT).orEmpty()
        val locationText = intent.getStringExtra(EXTRA_LOCATION_TEXT).orEmpty()
        val latitude = intent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
        val longitude = intent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)
        val length = intent.getFloatExtra(EXTRA_LENGTH, Float.NaN)
        val weight = intent.getFloatExtra(EXTRA_WEIGHT, Float.NaN)
        val freshnessScore = intent.getFloatExtra(EXTRA_FRESHNESS_SCORE, Float.NaN)
        currentFreshnessScore = freshnessScore.takeIf { !it.isNaN() }
        currentFreshnessImageUri = null
        currentAdditionalImageUris.clear()
        currentAdditionalImageUris.addAll(intent.getStringArrayListExtra(EXTRA_ADDITIONAL_IMAGE_URIS).orEmpty())

        bindFreshnessState()
        bindAdditionalPicturesState()

        estimateFreshnessCard.setOnClickListener {
            freshnessCaptureLauncher.launch(Intent(this, FreshnessCaptureActivity::class.java))
        }

        addMorePicturesCard.setOnClickListener {
            addPicturesLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        if (!imageUriString.isNullOrBlank()) {
            fishImageView.setImageURI(Uri.parse(imageUriString))
        }

        fishNameText.text = fishName.ifBlank { getString(R.string.fish_name_placeholder) }
        scientificNameText.text = scientificName.ifBlank { getString(R.string.scientific_name_placeholder) }

        fishMetaText.text = getString(
            R.string.detail_fish_meta_format,
            confidencePercent
        )

        val resolvedCaptureTime = if (captureTimeMillis > 0L) {
            formatCaptureTime(captureTimeMillis)
        } else {
            captureTimeText.ifBlank { getString(R.string.capture_time_placeholder) }
        }

        captureDateText.text = getString(
            R.string.detail_capture_time_format,
            resolvedCaptureTime
        )

        val resolvedLocationName = locationName.ifBlank {
            locationText.ifBlank { getString(R.string.location_unavailable) }
        }

        locationNameText.text = getString(
            R.string.detail_location_format,
            resolvedLocationName
        )

        coordinatesText.text = if (!latitude.isNaN() && !longitude.isNaN()) {
            getString(R.string.detail_coordinates_format, latitude, longitude)
        } else {
            getString(R.string.detail_coordinates_placeholder)
        }

        saveButton.setOnClickListener {
            if (fishId < 0) {
                Toast.makeText(this, R.string.detail_save_missing_fish, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val userNote = noteInput.text?.toString()?.trim().orEmpty().ifBlank { null }
            val note = buildNoteWithExtraImages(userNote)
            val now = System.currentTimeMillis()
            val entry = PreviousCatchEntity(
                fishId = fishId,
                timeDateCreated = if (captureTimeMillis > 0L) captureTimeMillis else now,
                timeDateModified = now,
                locationName = resolvedLocationName,
                folderLocation = resolvedLocationName,
                classificationImageLocation = imageUriString,
                latitude = latitude.takeIf { !it.isNaN() }?.toFloat(),
                longitude = longitude.takeIf { !it.isNaN() }?.toFloat(),
                freshnessImageLocation = currentFreshnessImageUri,
                freshnessScore = currentFreshnessScore,
                aiConfidence = confidencePercent,
                length = length.takeIf { !it.isNaN() },
                weight = weight.takeIf { !it.isNaN() },
                note = note
            )

            saveButton.isEnabled = false
            Thread {
                val isSaved = try {
                    previousCatchDao.insert(entry)
                    true
                } catch (_: Exception) {
                    false
                }

                runOnUiThread {
                    saveButton.isEnabled = true
                    Toast.makeText(
                        this,
                        if (isSaved) R.string.detail_save_success else R.string.detail_save_failed,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }.start()
        }
    }

    private fun formatCaptureTime(captureTimeMillis: Long): String {
        if (captureTimeMillis <= 0L) return getString(R.string.capture_time_placeholder)
        val formatter = SimpleDateFormat(getString(R.string.capture_time_format), Locale.getDefault())
        return formatter.format(Date(captureTimeMillis))
    }

    private fun bindFreshnessState() {
        val freshnessScoreText = findViewById<TextView>(R.id.text_detail_freshness_score)
        val freshnessStatusText = findViewById<TextView>(R.id.text_detail_freshness_status)
        val score = currentFreshnessScore

        if (score == null) {
            freshnessScoreText.text = getString(R.string.freshness_score_placeholder)
            freshnessStatusText.text = getString(R.string.freshness_tap_to_scan)
            return
        }

        freshnessScoreText.text = getString(R.string.freshness_score_value_format, score)
        freshnessStatusText.text = getString(
            R.string.freshness_score_status_format,
            interpretFreshnessScore(score)
        )
    }

    private fun bindAdditionalPicturesState() {
        val extraPicturesText = findViewById<TextView>(R.id.text_detail_extra_pictures)
        val count = currentAdditionalImageUris.size
        extraPicturesText.text = if (count == 0) {
            getString(R.string.detail_extra_pictures_none)
        } else {
            getString(R.string.detail_extra_pictures_count, count)
        }
    }

    private fun buildNoteWithExtraImages(userNote: String?): String? {
        if (currentAdditionalImageUris.isEmpty()) return userNote

        val extraImagesMetadata = currentAdditionalImageUris.joinToString(separator = ",")
        val extrasBlock = "$EXTRA_IMAGES_NOTE_PREFIX$extraImagesMetadata$EXTRA_IMAGES_NOTE_SUFFIX"
        if (userNote.isNullOrBlank()) return extrasBlock
        return "$userNote\n\n$extrasBlock"
    }


    private fun interpretFreshnessScore(score: Float): String {
        return when {
            score < 0.4f -> getString(R.string.freshness_level_low)
            score < 0.8f -> getString(R.string.freshness_level_medium)
            else -> getString(R.string.freshness_level_high)
        }
    }

}

