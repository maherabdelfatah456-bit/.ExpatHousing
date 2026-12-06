package com.example.expathousing

import android.content.Intent
import android.os.Bundle
import com.example.expathousing.databinding.ViewtsgelBinding

class TselActivity : BaseActivity() {

    private lateinit var b: ViewtsgelBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ViewtsgelBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.spUniversity.setItems(resources.getStringArray(R.array.universities).toList())
        b.btnRegister.setOnClickListener { register() }
        b.btnBackToLogin.setOnClickListener {
            startActivity(Intent(this, MainDetailsActivity::class.java))
            finish()
        }
    }

    private fun register() {
        val name = b.etFullName.text.toString().trim()
        val username = b.etUsername.text.toString().trim().lowercase()
        val phone = b.etPhone.text.toString().trim().toAsciiDigits()
        val pass = b.etPassword.text.toString()
        val confirm = b.etConfirmPassword.text.toString()
        val university = b.spUniversity.selectedItem as String

        when {
            name.isEmpty() -> b.etFullName.showError(getString(R.string.err_name_empty))
            username.length < 3 || username.any { it.isWhitespace() } ->
                b.etUsername.showError(getString(R.string.err_username_short))
            !PHONE_REGEX.matches(phone) -> b.etPhone.showError(getString(R.string.err_phone_invalid))
            pass.length < 6 -> b.etPassword.showError(getString(R.string.err_password_short))
            confirm != pass -> b.etConfirmPassword.showError(getString(R.string.err_password_mismatch))
            else -> {
                b.btnRegister.isEnabled = false
                async({ db.registerUser(name, username, pass, phone, university) }) { id ->
                    b.btnRegister.isEnabled = true
                    if (id < 0) {
                        b.etUsername.showError(getString(R.string.err_username_taken))
                    } else {
                        Session.set(this, id)
                        openHome()
                    }
                }
            }
        }
    }
}
