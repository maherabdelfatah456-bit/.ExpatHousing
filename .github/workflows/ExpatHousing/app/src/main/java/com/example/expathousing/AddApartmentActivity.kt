package com.example.expathousing

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.example.expathousing.databinding.ActivityAddApartmentBinding

class AddApartmentActivity : BaseActivity() {

    private lateinit var b: ActivityAddApartmentBinding
    private lateinit var user: User
    private val imagePaths = mutableListOf<String>()

    private val pickImages =
        registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            if (uris.isEmpty()) return@registerForActivityResult
            val room = MAX_IMAGES - imagePaths.size
            if (room <= 0 || uris.size > room) toast(R.string.msg_max_images)
            val chosen = uris.take(room.coerceAtLeast(0))
            if (chosen.isEmpty()) return@registerForActivityResult
            b.btnPickImages.isEnabled = false
            async({ chosen.mapNotNull { ImageUtils.importImage(this, it) } }) { paths ->
                b.btnPickImages.isEnabled = true
                imagePaths.addAll(paths)
                renderThumbnails()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityAddApartmentBinding.inflate(layoutInflater)
        setContentView(b.root)

        user = requireUser() ?: return

        val unis = resources.getStringArray(R.array.universities).toList()
        b.spUniversity.setItems(unis)
        b.spUniversity.setSelection(unis.indexOf(user.university).coerceAtLeast(0))
        b.etLandlordPhone.setText(user.phone)

        b.ivBack.setOnClickListener { finish() }
        b.btnPickImages.setOnClickListener { pickImages.launch("image/*") }
        b.btnSave.setOnClickListener { save() }
    }

    private fun renderThumbnails() {
        b.llImages.removeAllViews()
        imagePaths.toList().forEach { path ->
            val iv = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply { marginEnd = dp(8) }
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = getString(R.string.delete_image_title)
                loadPath(path, 300, 300)
                setOnClickListener {
                    AlertDialog.Builder(this@AddApartmentActivity)
                        .setTitle(R.string.delete_image_title)
                        .setPositiveButton(R.string.delete) { _, _ ->
                            imagePaths.remove(path)
                            renderThumbnails()
                        }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                }
            }
            b.llImages.addView(iv)
        }
        b.llImages.visibility = if (imagePaths.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun save() {
        val title = b.etTitle.text.toString().trim()
        val price = b.etPrice.text.toString().trim().toAsciiDigits().toIntOrNull()
        val phone = b.etLandlordPhone.text.toString().trim().toAsciiDigits()
        val bedsText = b.etBeds.text.toString().trim().toAsciiDigits()
        val beds = if (bedsText.isEmpty()) 1 else bedsText.toIntOrNull()
        val university = b.spUniversity.selectedItem as String

        when {
            title.isEmpty() -> b.etTitle.showError(getString(R.string.err_title_empty))
            price == null || price <= 0 -> b.etPrice.showError(getString(R.string.err_price_invalid))
            !PHONE_REGEX.matches(phone) -> b.etLandlordPhone.showError(getString(R.string.err_phone_invalid))
            beds == null || beds < 1 -> b.etBeds.showError(getString(R.string.err_beds_invalid))
            else -> {
                val apt = Apartment(
                    id = 0,
                    ownerId = user.id,
                    title = title,
                    university = university,
                    price = price,
                    isAvailable = b.cbAvailable.isChecked,
                    hasWifi = b.cbWifi.isChecked,
                    hasAc = b.cbAc.isChecked,
                    hasWasher = b.cbWasher.isChecked,
                    beds = beds,
                    description = b.etDescription.text.toString().trim(),
                    landlordPhone = phone,
                    imagePaths = imagePaths.toList(),
                    avgRating = 0f,
                    reviewCount = 0
                )
                b.btnSave.isEnabled = false
                async({ db.addApartment(apt) }) { id ->
                    b.btnSave.isEnabled = true
                    if (id > 0) {
                        NotificationHelper.notifyIfNearUser(this, apt.copy(id = id), user)
                        toast(R.string.msg_apt_added)
                        finish()
                    } else {
                        toast(R.string.err_generic)
                    }
                }
            }
        }
    }
}
