package com.raptor.fishai

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.raptor.fishai.data.local.RecommendationEntity

class RecommendationAdapter(
    private val onNavigateClick: (RecommendationEntity) -> Unit
) : RecyclerView.Adapter<RecommendationAdapter.RecommendationViewHolder>() {

    private val items = mutableListOf<RecommendationEntity>()

    fun submitList(newItems: List<RecommendationEntity>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecommendationViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_recommendation_card, parent, false)
        return RecommendationViewHolder(view)
    }

    override fun onBindViewHolder(holder: RecommendationViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class RecommendationViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val titleText = itemView.findViewById<TextView>(R.id.text_recommendation_title)
        private val subtitleText = itemView.findViewById<TextView>(R.id.text_recommendation_subtitle)
        private val scoreText = itemView.findViewById<TextView>(R.id.text_recommendation_score)
        private val navigateButton = itemView.findViewById<MaterialButton>(R.id.button_recommendation_navigate)

        fun bind(item: RecommendationEntity) {
            titleText.text = item.title
            subtitleText.text = item.subtitle
            scoreText.text = itemView.context.getString(R.string.recommendation_score_format, item.score)
            navigateButton.setOnClickListener { onNavigateClick(item) }
        }
    }
}

