package com.raptor.fishai

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.raptor.fishai.data.local.FishAiDatabase
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PreviousCatchActivity : AppCompatActivity() {

    private lateinit var listPreviousCatch: RecyclerView
    private lateinit var textEmpty: TextView
    private lateinit var adapter: PreviousCatchAdapter

    private val db by lazy { FishAiDatabase.getInstance(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_previous_catch)

        val rootView = findViewById<View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, systemBars.top, 0, systemBars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(rootView)

        listPreviousCatch = findViewById(R.id.list_previous_catch)
        textEmpty = findViewById(R.id.text_previous_catch_empty)

        adapter = PreviousCatchAdapter(emptyList()) { item ->
            deleteCatch(item.catchId)
        }
        listPreviousCatch.layoutManager = LinearLayoutManager(this)
        listPreviousCatch.adapter = adapter
    }

    override fun onStart() {
        super.onStart()
        loadPreviousCatch()
    }

    private fun loadPreviousCatch() {
        Thread {
            val catches = db.previousCatchDao().getAll()
            val fishById = db.allFishDao().getAll().associateBy { it.fishId }

            val rows = catches.map { entry ->
                val fish = fishById[entry.fishId]
                val displayName = fish?.commonName?.takeIf { it.isNotBlank() }
                    ?: getString(R.string.fish_name_placeholder)
                val scientificName = fish?.scientificName?.takeIf { it.isNotBlank() }
                    ?: getString(R.string.scientific_name_placeholder)

                val captureTime = formatDate(entry.timeDateCreated)
                val location = entry.locationName
                    ?.takeIf { it.isNotBlank() }
                    ?: entry.folderLocation
                    ?.takeIf { it.isNotBlank() }
                    ?: getString(R.string.location_unavailable)

                PreviousCatchUiModel(
                    catchId = entry.catchId,
                    imageUri = entry.classificationImageLocation,
                    fishName = displayName,
                    scientificName = scientificName,
                    weightValue = formatValue(entry.weight),
                    captureDate = captureTime,
                    locationLabel = location
                )
            }

            runOnUiThread {
                adapter.submitList(rows)
                val hasItems = rows.isNotEmpty()
                textEmpty.visibility = if (hasItems) View.GONE else View.VISIBLE
                listPreviousCatch.visibility = if (hasItems) View.VISIBLE else View.GONE
            }
        }.start()
    }

    private fun deleteCatch(catchId: Int) {
        Thread {
            val deletedRows = try {
                db.previousCatchDao().deleteByCatchId(catchId)
            } catch (_: Exception) {
                0
            }

            runOnUiThread {
                if (deletedRows > 0) {
                    Toast.makeText(this, R.string.delete_catch_success, Toast.LENGTH_SHORT).show()
                    loadPreviousCatch()
                } else {
                    Toast.makeText(this, R.string.delete_catch_failed, Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun formatDate(timeMillis: Long): String {
        if (timeMillis <= 0L) return getString(R.string.capture_time_placeholder)
        val formatter = SimpleDateFormat(getString(R.string.capture_time_format), Locale.getDefault())
        return formatter.format(Date(timeMillis))
    }

    private fun formatValue(value: Float?): String {
        return if (value == null) {
            "--"
        } else {
            String.format(Locale.getDefault(), "%.2f", value)
        }
    }
}

