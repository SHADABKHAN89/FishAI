package com.raptor.fishai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.raptor.fishai.data.local.FishAiDatabase
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.MapPosition
import org.mapsforge.map.android.graphics.AndroidGraphicFactory
import org.mapsforge.map.android.rendertheme.AssetsRenderTheme
import org.mapsforge.map.android.util.AndroidUtil
import org.mapsforge.map.android.view.MapView
import org.mapsforge.map.layer.cache.TileCache
import org.mapsforge.map.layer.download.TileDownloadLayer
import org.mapsforge.map.layer.download.tilesource.OpenStreetMapMapnik
import org.mapsforge.map.layer.overlay.Marker

class MapActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private val db by lazy { FishAiDatabase.getInstance(applicationContext) }

    private var tileCache: TileCache? = null
    private var tileDownloadLayer: TileDownloadLayer? = null
    private var hasCatchMarkers: Boolean = false
    private var hasShownTilePolicyWarning: Boolean = false

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val hasLocationPermission = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (hasLocationPermission) {
                addCurrentLocationMarkerIfAvailable()
            } else {
                Toast.makeText(this, R.string.map_location_permission_denied, Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AndroidGraphicFactory.createInstance(application)
        enableEdgeToEdge()
        setContentView(R.layout.activity_map)

        val rootView = findViewById<View>(R.id.map_root)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, systemBars.top, 0, systemBars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(rootView)

        mapView = findViewById(R.id.map_view)
        setupMapView()
        bindBottomNavigation()
        loadCatchMarkers()
        requestLocationAccessIfNeeded()
    }

    override fun onDestroy() {
        tileDownloadLayer?.onDestroy()
        tileCache?.destroy()
        mapView.destroyAll()
        AndroidGraphicFactory.clearResourceMemoryCache()
        super.onDestroy()
    }

    private fun setupMapView() {
        mapView.setBuiltInZoomControls(true)
        mapView.isClickable = true
        mapView.mapScaleBar.isVisible = true

        configureTileSourceForPolicyCompliance()

        tileCache = AndroidUtil.createTileCache(
            this,
            "mapsforge_cache",
            mapView.model.displayModel.tileSize,
            1f,
            mapView.model.frameBufferModel.overdrawFactor
        )

        tileDownloadLayer = TileDownloadLayer(
            tileCache,
            mapView.model.mapViewPosition,
            OpenStreetMapMapnik.INSTANCE,
            AndroidGraphicFactory.INSTANCE
        )

        mapView.layerManager.layers.add(tileDownloadLayer)
        tileDownloadLayer?.start()
        maybeWarnIfKnownBlockedUserAgent()

        mapView.model.mapViewPosition.mapPosition = MapPosition(LatLong(20.5937, 78.9629), 5.toByte())
    }

    private fun configureTileSourceForPolicyCompliance() {
        OpenStreetMapMapnik.INSTANCE.userAgent = BuildConfig.OSM_USER_AGENT
    }

    private fun maybeWarnIfKnownBlockedUserAgent() {
        if (hasShownTilePolicyWarning) return
        hasShownTilePolicyWarning = true
        if (BuildConfig.OSM_USER_AGENT.contains("support@fishai.app")) {
            Toast.makeText(this, R.string.map_tile_policy_notice, Toast.LENGTH_LONG).show()
        }
    }

    private fun bindBottomNavigation() {
        findViewById<View>(R.id.nav_map)?.isEnabled = false
        findViewById<View>(R.id.nav_analyze)?.setOnClickListener {
            startActivity(Intent(this, AnalyzeActivity::class.java))
            finish()
        }
        findViewById<View>(R.id.nav_history)?.setOnClickListener {
            startActivity(Intent(this, PreviousCatchActivity::class.java))
            finish()
        }
    }

    private fun requestLocationAccessIfNeeded() {
        if (hasLocationPermission()) {
            addCurrentLocationMarkerIfAvailable()
            return
        }

        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    private fun addCurrentLocationMarkerIfAvailable() {
        val location = getBestLastKnownLocation() ?: return
        val latLong = LatLong(location.latitude, location.longitude)
        val marker = Marker(latLong, markerBitmapForRes(R.drawable.map_pin_user), 0, -48)
        mapView.layerManager.layers.add(marker)

        if (!hasCatchMarkers) {
            mapView.model.mapViewPosition.mapPosition = MapPosition(latLong, 14.toByte())
        }
    }

    private fun loadCatchMarkers() {
        Thread {
            val catchesWithCoordinates = db.previousCatchDao().getAllWithCoordinates()

            runOnUiThread {
                if (catchesWithCoordinates.isEmpty()) {
                    Toast.makeText(this, R.string.map_no_coordinates, Toast.LENGTH_SHORT).show()
                    return@runOnUiThread
                }

                val positions = mutableListOf<LatLong>()
                catchesWithCoordinates.forEach { catchEntry ->
                    val latitude = catchEntry.latitude?.toDouble() ?: return@forEach
                    val longitude = catchEntry.longitude?.toDouble() ?: return@forEach
                    val latLong = LatLong(latitude, longitude)
                    positions += latLong

                    val marker = Marker(
                        latLong,
                        markerBitmapForFish(catchEntry.fishId),
                        0,
                        -48
                    )
                    mapView.layerManager.layers.add(marker)
                }

                hasCatchMarkers = positions.isNotEmpty()
                if (positions.isEmpty()) return@runOnUiThread

                val center = averageCenter(positions)
                val zoom = if (positions.size == 1) 12.toByte() else 9.toByte()
                mapView.model.mapViewPosition.mapPosition = MapPosition(center, zoom)
            }
        }.start()
    }

    private fun markerBitmapForFish(fishId: Int) = when ((fishId and Int.MAX_VALUE) % 6) {
        0 -> markerBitmapForRes(R.drawable.map_pin_red)
        1 -> markerBitmapForRes(R.drawable.map_pin_orange)
        2 -> markerBitmapForRes(R.drawable.map_pin_yellow)
        3 -> markerBitmapForRes(R.drawable.map_pin_green)
        4 -> markerBitmapForRes(R.drawable.map_pin_cyan)
        else -> markerBitmapForRes(R.drawable.map_pin_violet)
    }

    private fun markerBitmapForRes(drawableRes: Int) =
        AndroidGraphicFactory.convertToBitmap(
            checkNotNull(ContextCompat.getDrawable(this, drawableRes)) {
                "Missing marker drawable: $drawableRes"
            }
        )

    private fun averageCenter(points: List<LatLong>): LatLong {
        val latitude = points.map { it.latitude }.average()
        val longitude = points.map { it.longitude }.average()
        return LatLong(latitude, longitude)
    }

    private fun getBestLastKnownLocation(): Location? {
        val locationManager = getSystemService(LocationManager::class.java) ?: return null
        val providers = try {
            locationManager.getProviders(true)
        } catch (_: Exception) {
            emptyList()
        }

        var bestLocation: Location? = null
        providers.forEach { provider ->
            val lastKnown = try {
                locationManager.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            }

            if (lastKnown != null && (bestLocation == null || lastKnown.accuracy < bestLocation.accuracy)) {
                bestLocation = lastKnown
            }
        }
        return bestLocation
    }
}



