package com.raptor.fishai

import android.net.Uri
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ImageButton
import android.widget.PopupMenu
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton

class PreviousCatchAdapter(
    private var items: List<PreviousCatchUiModel>,
    private val onCardClick: (PreviousCatchUiModel) -> Unit,
    private val onEditClick: (PreviousCatchUiModel) -> Unit,
    private val onDeleteClick: (PreviousCatchUiModel) -> Unit,
    private val onNavigateClick: (PreviousCatchUiModel) -> Unit
) : RecyclerView.Adapter<PreviousCatchAdapter.PreviousCatchViewHolder>() {

    fun submitList(nextItems: List<PreviousCatchUiModel>) {
        items = nextItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PreviousCatchViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.catch_card, parent, false)
        return PreviousCatchViewHolder(view)
    }

    override fun onBindViewHolder(holder: PreviousCatchViewHolder, position: Int) {
        holder.bind(
            item = items[position],
            onCardClick = onCardClick,
            onEditClick = onEditClick,
            onDeleteClick = onDeleteClick,
            onNavigateClick = onNavigateClick
        )
    }

    override fun getItemCount(): Int = items.size

    class PreviousCatchViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageCatch = itemView.findViewById<ImageView>(R.id.image_fish)
        private val textName = itemView.findViewById<TextView>(R.id.text_fish_name)
        private val textScientific = itemView.findViewById<TextView>(R.id.text_scientific_name)
        private val textWeight = itemView.findViewById<TextView>(R.id.text_weight_value)
        private val textLength = itemView.findViewById<TextView>(R.id.text_length_value)
        private val textDate = itemView.findViewById<TextView>(R.id.text_date)
        private val textLocation = itemView.findViewById<TextView>(R.id.text_location)
        private val actionsButton = itemView.findViewById<ImageButton>(R.id.button_more_actions)
        private val navigateButton = itemView.findViewById<MaterialButton>(R.id.button_navigate)

        fun bind(
            item: PreviousCatchUiModel,
            onCardClick: (PreviousCatchUiModel) -> Unit,
            onEditClick: (PreviousCatchUiModel) -> Unit,
            onDeleteClick: (PreviousCatchUiModel) -> Unit,
            onNavigateClick: (PreviousCatchUiModel) -> Unit
        ) {
            textName.text = item.fishName
            textScientific.text = item.scientificName
            textWeight.text = item.weightValue
            textLength.text = item.lengthValue
            textDate.text = item.captureDate
            textLocation.text = item.locationLabel

            if (item.imageUri.isNullOrBlank()) {
                imageCatch.setImageResource(R.drawable.pfp)
            } else {
                imageCatch.setImageURI(Uri.parse(item.imageUri))
            }

            itemView.setOnClickListener { onCardClick(item) }

            actionsButton.setOnClickListener { anchor ->
                showActionsMenu(anchor, item, onEditClick, onDeleteClick)
            }

            navigateButton.visibility = if (item.hasNavigableLocation) View.VISIBLE else View.GONE
            navigateButton.setOnClickListener { onNavigateClick(item) }
        }

        private fun showActionsMenu(
            anchor: View,
            item: PreviousCatchUiModel,
            onEditClick: (PreviousCatchUiModel) -> Unit,
            onDeleteClick: (PreviousCatchUiModel) -> Unit
        ) {
            val popupMenu = PopupMenu(anchor.context, anchor)
            popupMenu.menuInflater.inflate(R.menu.previous_catch_item_actions, popupMenu.menu)
            popupMenu.setOnMenuItemClickListener { menuItem: MenuItem ->
                when (menuItem.itemId) {
                    R.id.action_edit_catch -> {
                        onEditClick(item)
                        true
                    }

                    R.id.action_delete_catch -> {
                        onDeleteClick(item)
                        true
                    }

                    else -> false
                }
            }
            popupMenu.show()
        }
    }
}

data class PreviousCatchUiModel(
    val catchId: Int,
    val imageUri: String?,
    val fishName: String,
    val scientificName: String,
    val weightValue: String,
    val lengthValue: String,
    val captureDate: String,
    val locationLabel: String,
    val hasNavigableLocation: Boolean,
    val latitude: Double?,
    val longitude: Double?
)

