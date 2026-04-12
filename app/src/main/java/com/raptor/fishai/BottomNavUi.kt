package com.raptor.fishai

import android.app.Activity
import androidx.appcompat.app.AlertDialog
import android.content.res.ColorStateList
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat

object BottomNavUi {

    private data class ItemIds(
        val containerId: Int,
        val iconId: Int,
        val labelId: Int
    )

    private val navItems = listOf(
        ItemIds(R.id.nav_analyze, R.id.icon_analyze, R.id.text_analyze),
        ItemIds(R.id.nav_history, R.id.icon_history, R.id.text_history),
        ItemIds(R.id.nav_ask_ai, R.id.icon_ask_ai, R.id.text_ask_ai),
        ItemIds(R.id.nav_map, R.id.icon_map, R.id.text_map)
    )

    fun applySelection(activity: Activity, selectedContainerId: Int) {
        navItems.forEach { item ->
            val isSelected = item.containerId == selectedContainerId
            val container = activity.findViewById<android.view.View>(item.containerId) ?: return@forEach
            val icon = activity.findViewById<ImageView>(item.iconId)
            val label = activity.findViewById<TextView>(item.labelId)

            container.isEnabled = !isSelected
            container.background = if (isSelected) {
                AppCompatResources.getDrawable(activity, R.drawable.bg_nav_selected)
            } else {
                null
            }

            val tintColor = ContextCompat.getColor(
                activity,
                if (isSelected) R.color.nav_item_active_icon_text else R.color.nav_item_inactive_icon_text
            )
            icon?.let { ImageViewCompat.setImageTintList(it, ColorStateList.valueOf(tintColor)) }
            label?.setTextColor(tintColor)
        }
    }

    fun bindAskAiComingSoon(activity: Activity) {
        activity.findViewById<android.view.View>(R.id.nav_ask_ai)?.setOnClickListener {
            AlertDialog.Builder(activity)
                .setTitle(R.string.ask_ai_title)
                .setMessage(R.string.ask_ai_coming_soon)
                .setPositiveButton(R.string.ok, null)
                .show()
        }
    }
}
