package com.example.expathousing

import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.example.expathousing.databinding.ItemApartmentBinding
import com.example.expathousing.databinding.ItemReviewBinding

class ApartmentAdapter(
    private val onClick: (Apartment) -> Unit,
    private val onFavorite: (Apartment) -> Unit
) : RecyclerView.Adapter<ApartmentAdapter.VH>() {

    private val items = mutableListOf<Apartment>()

    class VH(val b: ItemApartmentBinding) : RecyclerView.ViewHolder(b.root)

    fun submit(list: List<Apartment>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun setFavorite(id: Long, favorite: Boolean, removeWhenNotFavorite: Boolean) {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0) return
        if (!favorite && removeWhenNotFavorite) {
            items.removeAt(idx)
            notifyItemRemoved(idx)
        } else {
            items[idx] = items[idx].copy(isFavorite = favorite)
            notifyItemChanged(idx)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemApartmentBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val a = items[position]
        val b = holder.b
        val ctx = b.root.context
        b.ivPhoto.loadPath(a.imagePaths.firstOrNull(), 800, 500)
        b.tvStatus.text = ctx.getString(if (a.isAvailable) R.string.available else R.string.unavailable)
        b.tvStatus.setBackgroundResource(if (a.isAvailable) R.drawable.bg_badge_green else R.drawable.bg_badge_red)
        b.tvTitle.text = a.title
        b.tvLocation.text = "📍 ${a.university}"
        b.tvPrice.text = ctx.getString(R.string.price_format, a.price)
        b.tvRating.text = ctx.ratingLabel(a.avgRating, a.reviewCount)
        b.tvFavorite.text = if (a.isFavorite) "❤️" else "🤍"
        b.root.setOnClickListener { onClick(a) }
        b.tvFavorite.setOnClickListener { onFavorite(a) }
    }
}

class ReviewAdapter : RecyclerView.Adapter<ReviewAdapter.VH>() {

    private val items = mutableListOf<Review>()

    class VH(val b: ItemReviewBinding) : RecyclerView.ViewHolder(b.root)

    fun submit(list: List<Review>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val r = items[position]
        val b = holder.b
        b.tvReviewer.text = r.userName
        b.tvReviewStars.text = starsText(r.rating.toFloat())
        b.tvReviewComment.text = r.comment
        b.tvReviewDate.text = DateFormat.format("yyyy/MM/dd", r.createdAt)
    }
}

class ImagePagerAdapter(private val items: List<String?>) :
    RecyclerView.Adapter<ImagePagerAdapter.VH>() {

    class VH(val iv: ImageView) : RecyclerView.ViewHolder(iv)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val iv = ImageView(parent.context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        return VH(iv)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.iv.loadPath(items[position], 1200, 900)
    }
}
