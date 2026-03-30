package com.raptor.fishai

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.net.Uri
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import java.util.Calendar
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var gestureDetector: GestureDetector
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var drawerUserNameText: TextView
    private lateinit var greetUserNameText: TextView
    private lateinit var drawerProfileImage: ImageView
    private lateinit var greetImage: ImageView

    private var profileImageUri: Uri? = null
    private var pendingProfileImageUri: Uri? = null
    private var profilePreviewTarget: ImageView? = null

    private val profileImagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult

        try {
            contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Some providers do not allow persistable grants; direct URI usage still works.
        }

        pendingProfileImageUri = uri
        profilePreviewTarget?.setImageURI(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
        AppCompatDelegate.setDefaultNightMode(readThemeMode())

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        drawerLayout = findViewById(R.id.drawer_layout)
        val mainView = findViewById<android.view.View>(R.id.main)

        // Disable default edge swipe completely
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)

        // Insets
        if (mainView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
                insets
            }
        }

        // Gesture detector
        gestureDetector = GestureDetector(this,
            object : GestureDetector.SimpleOnGestureListener() {

                private val SWIPE_THRESHOLD = 80
                private val SWIPE_VELOCITY_THRESHOLD = 80

                override fun onDown(e: MotionEvent): Boolean {
                    return true // IMPORTANT: must return true
                }

                override fun onFling(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    velocityX: Float,
                    velocityY: Float
                ): Boolean {

                    if (e1 == null) return false

                    val diffX = e2.x - e1.x
                    val diffY = e2.y - e1.y

                    if (abs(diffX) > abs(diffY)) {
                        if (abs(diffX) > SWIPE_THRESHOLD &&
                            abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {

                            if (diffX > 0) {
                                // LEFT → RIGHT → OPEN
                                if (!drawerLayout.isDrawerOpen(GravityCompat.START)) {
                                    drawerLayout.openDrawer(GravityCompat.START)
                                }
                            } else {
                                // RIGHT → LEFT → CLOSE
                                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                                    drawerLayout.closeDrawer(GravityCompat.START)
                                }
                            }
                            return true
                        }
                    }
                    return false
                }
            })

        drawerUserNameText = findViewById(R.id.drawer_user_name)
        greetUserNameText = findViewById(R.id.userName)
        drawerProfileImage = findViewById(R.id.profile_image)
        greetImage = findViewById(R.id.greetImage)

        setupGreeting()
        loadProfileFromPreferences()
        bindDrawerActions()
        bindHomeActions()
        bindBottomNavigation()
        applyProfileToUi()
    }

    // 🔥 THIS IS THE KEY PART (GLOBAL TOUCH HANDLING)
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    private fun setupGreeting() {
        val greetText: TextView = findViewById(R.id.greet)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

        val greeting = when (hour) {
            in 1..3 -> "Up early?"
            in 4..11 -> "Good Morning,"
            in 12..17 -> "Good Afternoon,"
            in 18..20 -> "Good Evening,"
            else -> "Working late?"
        }

        val imageRes = when (hour) {
            in 4..11 -> R.drawable.morning
            in 12..15 -> R.drawable.noon
            in 16..17 -> R.drawable.sunset
            in 18..20 -> R.drawable.evening
            else -> R.drawable.midnight
        }

        greetText.text = greeting
        greetImage.setImageResource(imageRes)
    }

    private fun loadProfileFromPreferences() {
        val profileUriValue = prefs.getString(KEY_PROFILE_URI, null)
        profileImageUri = profileUriValue?.let(Uri::parse)
    }

    private fun applyProfileToUi() {
        val userName = prefs.getString(KEY_USERNAME, getString(R.string.user_name)) ?: getString(R.string.user_name)
        drawerUserNameText.text = userName
        greetUserNameText.text = userName
        setProfileImage(drawerProfileImage, profileImageUri)
    }

    private fun setProfileImage(target: ImageView, uri: Uri?) {
        if (uri == null) {
            target.setImageResource(R.drawable.pfp)
            return
        }

        target.setImageURI(uri)
    }

    private fun bindDrawerActions() {
        findViewById<MaterialButton>(R.id.option_edit_profile).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            showEditProfileDialog()
        }

        findViewById<MaterialButton>(R.id.option_change_theme).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            showThemeDialog()
        }

        findViewById<MaterialButton>(R.id.option_change_units).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            showUnitsDialog()
        }

        findViewById<MaterialButton>(R.id.option_about_us).setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            showAboutDialog()
        }
    }

    private fun bindHomeActions() {
        findViewById<View>(R.id.card_analyze).setOnClickListener {
            startActivity(Intent(this, AnalyzeActivity::class.java))
        }

        findViewById<View>(R.id.card_previous_catch).setOnClickListener {
            startActivity(Intent(this, PreviousCatchActivity::class.java))
        }
    }

    private fun bindBottomNavigation() {
        findViewById<View>(R.id.nav_analyze)?.setOnClickListener {
            startActivity(Intent(this, AnalyzeActivity::class.java))
        }

        findViewById<View>(R.id.nav_history)?.setOnClickListener {
            startActivity(Intent(this, PreviousCatchActivity::class.java))
        }

        findViewById<View>(R.id.nav_map)?.setOnClickListener {
            startActivity(Intent(this, MapActivity::class.java))
        }
    }

    private fun showEditProfileDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_profile, null)
        val usernameInput = dialogView.findViewById<TextInputEditText>(R.id.input_username)
        val profilePreview = dialogView.findViewById<ImageView>(R.id.dialog_profile_preview)
        val pickPictureButton = dialogView.findViewById<MaterialButton>(R.id.button_pick_profile_picture)

        usernameInput.setText(prefs.getString(KEY_USERNAME, getString(R.string.user_name)))
        pendingProfileImageUri = profileImageUri
        setProfileImage(profilePreview, pendingProfileImageUri)
        profilePreviewTarget = profilePreview

        pickPictureButton.setOnClickListener {
            profileImagePicker.launch(arrayOf("image/*"))
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.edit_profile_title)
            .setView(dialogView)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val typedName = usernameInput.text?.toString()?.trim().orEmpty()
                val finalName = typedName.ifBlank { getString(R.string.user_name) }

                profileImageUri = pendingProfileImageUri
                prefs.edit()
                    .putString(KEY_USERNAME, finalName)
                    .putString(KEY_PROFILE_URI, profileImageUri?.toString())
                    .apply()

                applyProfileToUi()
            }
            .setOnDismissListener {
                profilePreviewTarget = null
                pendingProfileImageUri = null
            }
            .show()

        applyDialogButtonColors(dialog)
    }

    private fun showThemeDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_change_theme, null)
        val groupTheme = dialogView.findViewById<RadioGroup>(R.id.group_theme)

        when (readThemeMode()) {
            AppCompatDelegate.MODE_NIGHT_NO -> groupTheme.check(R.id.theme_light)
            AppCompatDelegate.MODE_NIGHT_YES -> groupTheme.check(R.id.theme_dark)
            else -> groupTheme.check(R.id.theme_system)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.theme_title)
            .setView(dialogView)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val selectedMode = when (groupTheme.checkedRadioButtonId) {
                    R.id.theme_light -> AppCompatDelegate.MODE_NIGHT_NO
                    R.id.theme_dark -> AppCompatDelegate.MODE_NIGHT_YES
                    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }

                prefs.edit().putInt(KEY_THEME_MODE, selectedMode).apply()
                AppCompatDelegate.setDefaultNightMode(selectedMode)
            }
            .show()

        applyDialogButtonColors(dialog)
    }

    private fun showUnitsDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_change_units, null)
        val lengthGroup = dialogView.findViewById<RadioGroup>(R.id.group_length)
        val weightGroup = dialogView.findViewById<RadioGroup>(R.id.group_weight)
        val temperatureGroup = dialogView.findViewById<RadioGroup>(R.id.group_temperature)

        lengthGroup.check(
            when (prefs.getString(KEY_LENGTH_UNIT, "cm")) {
                "mm" -> R.id.length_mm
                "inch" -> R.id.length_inch
                else -> R.id.length_cm
            }
        )

        weightGroup.check(
            when (prefs.getString(KEY_WEIGHT_UNIT, "kg")) {
                "lbs" -> R.id.weight_lbs
                else -> R.id.weight_kg
            }
        )

        temperatureGroup.check(
            when (prefs.getString(KEY_TEMPERATURE_UNIT, "C")) {
                "K" -> R.id.temp_k
                else -> R.id.temp_c
            }
        )

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.units_title)
            .setView(dialogView)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val length = when (lengthGroup.checkedRadioButtonId) {
                    R.id.length_mm -> "mm"
                    R.id.length_inch -> "inch"
                    else -> "cm"
                }

                val weight = when (weightGroup.checkedRadioButtonId) {
                    R.id.weight_lbs -> "lbs"
                    else -> "kg"
                }

                val temperature = when (temperatureGroup.checkedRadioButtonId) {
                    R.id.temp_k -> "K"
                    else -> "C"
                }

                prefs.edit()
                    .putString(KEY_LENGTH_UNIT, length)
                    .putString(KEY_WEIGHT_UNIT, weight)
                    .putString(KEY_TEMPERATURE_UNIT, temperature)
                    .apply()
            }
            .show()

        applyDialogButtonColors(dialog)
    }

    private fun showAboutDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_about_us, null)

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.about_us_title)
            .setView(dialogView)
            .setPositiveButton(R.string.cancel, null)
            .show()

        applyDialogButtonColors(dialog)
    }

    private fun applyDialogButtonColors(dialog: AlertDialog) {
        val isNight = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val readableColor = if (isNight) {
            ContextCompat.getColor(this, R.color.beige_on_dark)
        } else {
            ContextCompat.getColor(this, R.color.beige_primary_dark)
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(readableColor)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(readableColor)
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(readableColor)
    }

    private fun readThemeMode(): Int {
        return prefs.getInt(KEY_THEME_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
    }

    companion object {
        private const val PREFS_FILE = "fish_ai_prefs"
        private const val KEY_USERNAME = "username"
        private const val KEY_PROFILE_URI = "profile_image_uri"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LENGTH_UNIT = "length_unit"
        private const val KEY_WEIGHT_UNIT = "weight_unit"
        private const val KEY_TEMPERATURE_UNIT = "temperature_unit"
    }
}