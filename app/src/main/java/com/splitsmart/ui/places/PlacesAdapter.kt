package com.splitsmart.ui.places

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.splitsmart.data.model.BadgeType
import com.splitsmart.data.model.Place
import com.splitsmart.databinding.ItemPlaceBinding

class PlacesAdapter(
    private val places: List<Place>,
    private val onClick: (Place) -> Unit
) : RecyclerView.Adapter<PlacesAdapter.VH>() {

    inner class VH(val binding: ItemPlaceBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        return VH(ItemPlaceBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun getItemCount() = places.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = places[position]
        val b = holder.binding

        b.tvEmoji.text    = p.emoji
        b.tvName.text     = p.name
        b.tvCategory.text = p.category
        b.tvRating.text   = "★ ${p.rating}"
        b.tvDistance.text = p.distance
        b.tvStatus.text   = p.status

        // Badge colors
        val (bgColor, textColor) = when (p.badgeType) {
            BadgeType.RESTAURANT -> "#FEF3C7" to "#92400E"
            BadgeType.HOTEL      -> "#EDE9FE" to "#5B21B6"
            BadgeType.MONUMENT   -> "#FCE7F3" to "#9D174D"
            BadgeType.MALL       -> "#DBEAFE" to "#1E40AF"
            BadgeType.LANDMARK   -> "#FCE7F3" to "#9D174D"
        }
        b.tvCategory.setBackgroundColor(Color.parseColor(bgColor))
        b.tvCategory.setTextColor(Color.parseColor(textColor))

        b.root.setOnClickListener { onClick(p) }
    }
}
