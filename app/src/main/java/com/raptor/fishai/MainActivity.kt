package com.raptor.fishai

import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.customview.widget.ViewDragHelper
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val drawerLayout: DrawerLayout = findViewById(R.id.drawer_layout)

        // Run after layout is fully initialized
        drawerLayout.post {
            maximizeDrawerSensitivity(drawerLayout)
        }

        val mainView = findViewById<android.view.View>(R.id.main)
        if (mainView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mainView) { v, insets ->
                val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
                insets
            }
        }

        val greetText: TextView = findViewById(R.id.greet)
        val userNameText: TextView = findViewById(R.id.userName)
        val greetImage: ImageView = findViewById(R.id.greetImage)

        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)

        val greeting = when (hour) {
            in 4..11 -> "Good Morning,"
            in 12..15 -> "Good Afternoon,"
            in 16..17 -> "Good Afternoon,"
            in 18..20 -> "Good Evening,"
            else -> "Working late,"
        }

        val imageRes = when (hour) {
            in 4..11 -> R.drawable.morning
            in 12..15 -> R.drawable.noon
            in 16..17 -> R.drawable.sunset
            in 18..20 -> R.drawable.evening
            else -> R.drawable.midnight
        }

        greetText.text = greeting
        userNameText.text = "Sushobhan"
        greetImage.setImageResource(imageRes)
    }

    /**
     * Increases the touch area for swiping the drawer open.
     */
    private fun maximizeDrawerSensitivity(drawerLayout: DrawerLayout) {
        try {
            val leftDraggerField = DrawerLayout::class.java.getDeclaredField("mLeftDragger")
            leftDraggerField.isAccessible = true
            val leftDragger = leftDraggerField.get(drawerLayout) as ViewDragHelper

            val edgeSizeField = ViewDragHelper::class.java.getDeclaredField("mEdgeSize")
            edgeSizeField.isAccessible = true

            val displayMetrics = resources.displayMetrics
            edgeSizeField.setInt(leftDragger, displayMetrics.widthPixels)

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}