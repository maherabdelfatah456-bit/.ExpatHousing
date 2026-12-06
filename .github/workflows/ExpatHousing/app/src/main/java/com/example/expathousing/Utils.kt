package com.example.expathousing

import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors
import kotlin.math.roundToInt

const val EXTRA_APARTMENT_ID = "apartment_id"
const val EXTRA_PREFILL_USERNAME = "prefill_username"
const val MAX_IMAGES = 6

val PHONE_REGEX = Regex("^01[0125][0-9]{8}$")

// ------------------------------------------------------------------ أمان

object Security {
    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(password: String, salt: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest((salt + password).toByteArray(Charsets.UTF_8))
            .toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

// ----------------------------------------------------------------- الجلسة

object Session {
    private const val PREF = "session"
    private const val KEY_USER_ID = "user_id"

    fun get(ctx: Context): Long =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong(KEY_USER_ID, -1L)

    fun set(ctx: Context, userId: Long) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putLong(KEY_USER_ID, userId).apply()
    }

    fun clear(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().remove(KEY_USER_ID).apply()
    }
}

// ----------------------------------------------------------------- خيوط

object AppExecutors {
    val io = Executors.newFixedThreadPool(3)
    val main = Handler(Looper.getMainLooper())
}

// ----------------------------------------------------------------- الصور

object ImageUtils {
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private fun sampleSize(w: Int, h: Int, reqW: Int, reqH: Int): Int {
        var sample = 1
        if (h > reqH || w > reqW) {
            val halfH = h / 2
            val halfW = w / 2
            while (halfH / sample >= reqH && halfW / sample >= reqW) sample *= 2
        }
        return sample
    }

    fun getCached(key: String): Bitmap? = cache.get(key)

    fun load(path: String, key: String, reqW: Int, reqH: Int, callback: (Bitmap?) -> Unit) {
        AppExecutors.io.execute {
            val bmp = decodeFile(path, reqW, reqH)
            if (bmp != null) cache.put(key, bmp)
            AppExecutors.main.post { callback(bmp) }
        }
    }

    private fun decodeFile(path: String, reqW: Int, reqH: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH)
        }
        BitmapFactory.decodeFile(path, opts)
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    /** ينسخ الصورة المختارة من الاستوديو إلى التخزين الداخلي للتطبيق بعد تصغيرها. */
    fun importImage(ctx: Context, uri: Uri): String? {
        return try {
            val cr = ctx.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, 1600, 1600)
            }
            var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null

            val orientation = cr.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees != 0f) {
                val m = Matrix().apply { postRotate(degrees) }
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }

            val dir = File(ctx.filesDir, "images").apply { mkdirs() }
            val file = File(dir, "img_${System.currentTimeMillis()}_${(0..9999).random()}.jpg")
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            file.absolutePath
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }
}

fun ImageView.loadPath(
    path: String?,
    reqW: Int = 800,
    reqH: Int = 600,
    @DrawableRes placeholder: Int = R.drawable.img_placeholder
) {
    tag = path
    if (path.isNullOrEmpty()) {
        setImageResource(placeholder)
        return
    }
    val key = "$path@$reqW"
    val cached = ImageUtils.getCached(key)
    if (cached != null) {
        setImageBitmap(cached)
        return
    }
    setImageResource(placeholder)
    ImageUtils.load(path, key, reqW, reqH) { bmp ->
        if (bmp != null && tag == path) setImageBitmap(bmp)
    }
}

// -------------------------------------------------------------- أدوات واجهة

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

fun Context.toast(@StringRes res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

fun View.shake() {
    ObjectAnimator.ofFloat(this, "translationX", 0f, -18f, 18f, -12f, 12f, -6f, 6f, 0f)
        .setDuration(400).start()
}

fun EditText.showError(message: String) {
    error = message
    requestFocus()
    shake()
}

fun Spinner.setItems(items: List<String>) {
    val a = ArrayAdapter(context, android.R.layout.simple_spinner_item, items)
    a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    adapter = a
}

fun String.toAsciiDigits(): String =
    map { if (it in '٠'..'٩') '0' + (it - '٠') else it }.joinToString("")

fun starsText(rating: Float): String {
    val n = rating.roundToInt().coerceIn(0, 5)
    return "★".repeat(n) + "☆".repeat(5 - n)
}

fun Context.ratingLabel(avg: Float, count: Int): String =
    if (count == 0) getString(R.string.no_rating)
    else getString(R.string.rating_format, starsText(avg), avg, count)

/** يحوّل الرقم المحلي (01xxxxxxxxx) إلى الصيغة الدولية لواتساب (20 1xxxxxxxxx). */
fun toWhatsappNumber(raw: String): String {
    val d = raw.toAsciiDigits().filter { it.isDigit() }
    return when {
        d.startsWith("00") -> d.substring(2)
        d.startsWith("0") -> "20" + d.substring(1)
        else -> d
    }
}

fun Activity.openHome() {
    startActivity(
        Intent(this, HomeActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    )
    finish()
}

fun Activity.openLogin(prefillUsername: String? = null) {
    val i = Intent(this, MainDetailsActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    if (prefillUsername != null) i.putExtra(EXTRA_PREFILL_USERNAME, prefillUsername)
    startActivity(i)
    finish()
}

/** شريط التنقل السفلي المشترك بين الرئيسية والمفضلة وحسابي. */
fun AppCompatActivity.setupBottomNav(nav: BottomNavigationView, selected: Int) {
    nav.selectedItemId = selected
    nav.setOnItemSelectedListener { item ->
        if (item.itemId == selected) return@setOnItemSelectedListener true
        when (item.itemId) {
            R.id.nav_home -> {
                startActivity(
                    Intent(this, HomeActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
                true
            }
            R.id.nav_favorites -> {
                startActivity(Intent(this, FavoritesActivity::class.java))
                if (this !is HomeActivity) finish()
                true
            }
            R.id.nav_profile -> {
                startActivity(Intent(this, ProfileActivity::class.java))
                if (this !is HomeActivity) finish()
                true
            }
            R.id.nav_add -> {
                startActivity(Intent(this, AddApartmentActivity::class.java))
                false
            }
            else -> false
        }
    }
}
