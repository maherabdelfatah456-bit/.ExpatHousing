package com.example.expathousing

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.annotation.StringRes
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.ViewPager2
import com.example.expathousing.databinding.ActivityApartmentDetailsBinding

class ApartmentDetailsActivity : BaseActivity() {

    private lateinit var b: ActivityApartmentDetailsBinding
    private lateinit var user: User
    private var apartmentId = -1L
    private var apartment: Apartment? = null
    private val reviewAdapter = ReviewAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityApartmentDetailsBinding.inflate(layoutInflater)
        setContentView(b.root)

        user = requireUser() ?: return
        apartmentId = intent.getLongExtra(EXTRA_APARTMENT_ID, -1L)

        b.rvReviews.layoutManager = LinearLayoutManager(this)
        b.rvReviews.adapter = reviewAdapter
        b.rvReviews.isNestedScrollingEnabled = false

        b.ivBack.setOnClickListener { finish() }
        b.vpImages.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = updateCounter(position)
        })
        b.tvFavorite.setOnClickListener { toggleFavorite() }
        b.btnWhatsapp.setOnClickListener { openWhatsapp() }
        b.btnCall.setOnClickListener { dial() }
        b.btnSubmitReview.setOnClickListener { submitReview() }

        load()
    }

    private fun load() {
        async({ Pair(db.getApartment(apartmentId, user.id), db.getReviews(apartmentId)) }) { (apt, reviews) ->
            if (apt == null) {
                toast(R.string.err_generic)
                finish()
            } else {
                bind(apt, reviews)
            }
        }
    }

    private fun bind(a: Apartment, reviews: List<Review>) {
        apartment = a
        b.vpImages.adapter = ImagePagerAdapter(if (a.imagePaths.isEmpty()) listOf(null) else a.imagePaths)
        updateCounter(b.vpImages.currentItem)

        b.tvStatus.text = getString(if (a.isAvailable) R.string.available else R.string.unavailable)
        b.tvStatus.setBackgroundResource(if (a.isAvailable) R.drawable.bg_badge_green else R.drawable.bg_badge_red)
        b.tvTitle.text = a.title
        b.tvLocation.text = "📍 ${a.university}"
        b.tvPrice.text = getString(R.string.price_format, a.price)
        b.tvRating.text = ratingLabel(a.avgRating, a.reviewCount)
        b.tvFavorite.text = if (a.isFavorite) "❤️" else "🤍"

        fun mark(has: Boolean, @StringRes res: Int) = "${if (has) "✅" else "❌"} ${getString(res)}"
        b.tvAmenities.text = listOf(
            mark(a.hasWifi, R.string.wifi),
            mark(a.hasAc, R.string.ac),
            mark(a.hasWasher, R.string.washer),
            getString(R.string.beds_format, a.beds)
        ).joinToString("\n")

        val hasDesc = a.description.isNotBlank()
        b.tvDescription.text = a.description
        b.tvDescription.visibility = if (hasDesc) View.VISIBLE else View.GONE
        b.tvDescriptionTitle.visibility = if (hasDesc) View.VISIBLE else View.GONE

        reviewAdapter.submit(reviews)
        b.tvNoReviews.visibility = if (reviews.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun updateCounter(position: Int) {
        val count = b.vpImages.adapter?.itemCount ?: 0
        if (apartment?.imagePaths.isNullOrEmpty() || count <= 1) {
            b.tvImageCounter.visibility = View.GONE
        } else {
            b.tvImageCounter.visibility = View.VISIBLE
            b.tvImageCounter.text = getString(R.string.image_counter, position + 1, count)
        }
    }

    private fun toggleFavorite() {
        val a = apartment ?: return
        async({ db.toggleFavorite(user.id, a.id) }) { fav ->
            apartment = a.copy(isFavorite = fav)
            b.tvFavorite.text = if (fav) "❤️" else "🤍"
        }
    }

    private fun openWhatsapp() {
        val a = apartment ?: return
        val message = getString(R.string.wa_message, a.title)
        val uri = Uri.parse("https://wa.me/${toWhatsappNumber(a.landlordPhone)}?text=${Uri.encode(message)}")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: ActivityNotFoundException) {
            toast(R.string.err_no_app)
        }
    }

    private fun dial() {
        val a = apartment ?: return
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${a.landlordPhone}")))
        } catch (e: ActivityNotFoundException) {
            toast(R.string.err_no_app)
        }
    }

    private fun submitReview() {
        val rating = b.ratingBar.rating.toInt()
        val comment = b.etComment.text.toString().trim()
        if (rating == 0) {
            toast(R.string.err_rating_empty)
            b.ratingBar.shake()
            return
        }
        if (comment.isEmpty()) {
            b.etComment.showError(getString(R.string.err_comment_empty))
            return
        }
        b.btnSubmitReview.isEnabled = false
        async({ db.addReview(apartmentId, user.id, user.fullName, rating, comment) }) {
            b.btnSubmitReview.isEnabled = true
            b.ratingBar.rating = 0f
            b.etComment.text?.clear()
            toast(R.string.msg_review_added)
            load()
        }
    }
}
