package com.raptor.fishai

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class PreviousCatchAdapter(
    private var items: List<PreviousCatchUiModel>,
    private val onDeleteClick: (PreviousCatchUiModel) -> Unit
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
        holder.bind(items[position], onDeleteClick)
    }

    override fun getItemCount(): Int = items.size

    class PreviousCatchViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageCatch = itemView.findViewById<ImageView>(R.id.image_fish)
        private val textName = itemView.findViewById<TextView>(R.id.text_fish_name)
        private val textScientific = itemView.findViewById<TextView>(R.id.text_scientific_name)
        private val textWeight = itemView.findViewById<TextView>(R.id.text_weight_value)
        private val textDate = itemView.findViewById<TextView>(R.id.text_date)
        private val textLocation = itemView.findViewById<TextView>(R.id.text_location)
        private val deleteButton = itemView.findViewById<ImageButton>(R.id.button_delete_catch)

        fun bind(item: PreviousCatchUiModel, onDeleteClick: (PreviousCatchUiModel) -> Unit) {
            textName.text = item.fishName
            textScientific.text = item.scientificName
            textWeight.text = item.weightValue
            textDate.text = item.captureDate
            textLocation.text = item.locationLabel

            if (item.imageUri.isNullOrBlank()) {
                imageCatch.setImageResource(R.drawable.pfp)
            } else {
                imageCatch.setImageURI(Uri.parse(item.imageUri))
            }

            deleteButton.setOnClickListener { onDeleteClick(item) }
        }
    }
}

data class PreviousCatchUiModel(
    val catchId: Int,
    val imageUri: String?,
    val fishName: String,
    val scientificName: String,
    val weightValue: String,
    val captureDate: String,
    val locationLabel: String
)

