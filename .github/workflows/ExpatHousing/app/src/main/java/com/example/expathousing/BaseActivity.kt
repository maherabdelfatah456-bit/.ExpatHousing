package com.example.expathousing

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

abstract class BaseActivity : AppCompatActivity() {

    protected lateinit var db: HousingDatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        db = HousingDatabaseHelper.getInstance(this)
    }

    /**
     * يعيد المستخدم الحالي من SQLite، وإذا لم يكن مسجلاً يعرض AlertDialog
     * يطالبه بإنشاء حساب ويوجهه إلى TselActivity.
     */
    protected fun requireUser(): User? {
        val user = db.getUserById(Session.get(this))
        if (user == null) {
            Session.clear(this)
            AlertDialog.Builder(this)
                .setTitle(R.string.dialog_register_title)
                .setMessage(R.string.dialog_register_msg)
                .setCancelable(false)
                .setPositiveButton(R.string.create_account) { _, _ ->
                    startActivity(Intent(this, TselActivity::class.java))
                    finish()
                }
                .show()
        }
        return user
    }

    /** ينفذ العمل الثقيل خارج الـ Main Thread ثم يعيد النتيجة إلى الواجهة. */
    protected fun <T> async(work: () -> T, done: (T) -> Unit) {
        AppExecutors.io.execute {
            val result = work()
            runOnUiThread {
                if (!isFinishing && !isDestroyed) done(result)
            }
        }
    }
}
