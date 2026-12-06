package com.example.expathousing

import android.content.Intent
import android.os.Bundle
import com.example.expathousing.databinding.ViewmainBinding

class MainDetailsActivity : BaseActivity() {

    private lateinit var b: ViewmainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // جلسة صالحة موجودة بالفعل -> مباشرة إلى الرئيسية
        if (db.getUserById(Session.get(this)) != null) {
            openHome()
            return
        }

        b = ViewmainBinding.inflate(layoutInflater)
        setContentView(b.root)

        intent.getStringExtra(EXTRA_PREFILL_USERNAME)?.let {
            b.etUsername.setText(it)
            b.etPassword.requestFocus()
        }

        b.btnLogin.setOnClickListener { login() }
        b.btnGoToRegister.setOnClickListener {
            startActivity(Intent(this, TselActivity::class.java))
        }
    }

    private fun login() {
        val username = b.etUsername.text.toString().trim()
        val password = b.etPassword.text.toString()

        if (username.isEmpty()) {
            b.etUsername.showError(getString(R.string.err_username_empty))
            return
        }
        if (password.isEmpty()) {
            b.etPassword.showError(getString(R.string.err_password_empty))
            return
        }

        b.btnLogin.isEnabled = false
        async({ db.authenticate(username, password) }) { user ->
            b.btnLogin.isEnabled = true
            if (user == null) {
                b.etUsername.error = getString(R.string.err_invalid_credentials)
                b.etUsername.shake()
                b.etPassword.showError(getString(R.string.err_invalid_credentials))
            } else {
                Session.set(this, user.id)
                openHome()
            }
        }
    }
}
