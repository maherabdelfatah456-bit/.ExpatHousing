package com.example.expathousing

import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.example.expathousing.databinding.ActivityProfileBinding

class ProfileActivity : BaseActivity() {

    private lateinit var b: ActivityProfileBinding
    private lateinit var user: User
    private var newAvatarPath: String? = null

    private val pickAvatar =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri == null) return@registerForActivityResult
            async({ ImageUtils.importImage(this, uri) }) { path ->
                if (path != null) {
                    newAvatarPath = path
                    b.ivAvatar.loadPath(path, 400, 400, R.drawable.ic_avatar)
                } else {
                    toast(R.string.err_generic)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(b.root)

        user = requireUser() ?: return

        val unis = resources.getStringArray(R.array.universities).toList()
        b.spUniversity.setItems(unis)
        b.spUniversity.setSelection(unis.indexOf(user.university).coerceAtLeast(0))
        b.etFullName.setText(user.fullName)
        b.etPhone.setText(user.phone)
        b.ivAvatar.loadPath(user.avatarPath, 400, 400, R.drawable.ic_avatar)

        b.ivAvatar.setOnClickListener { pickAvatar.launch("image/*") }
        b.tvChangePhoto.setOnClickListener { pickAvatar.launch("image/*") }
        b.btnSave.setOnClickListener { save() }
        b.btnSwitch.setOnClickListener { switchAccount() }
        b.btnLogout.setOnClickListener {
            Session.clear(this)
            openLogin()
        }
        setupBottomNav(b.bottomNav, R.id.nav_profile)
    }

    override fun onResume() {
        super.onResume()
        if (::b.isInitialized) b.bottomNav.selectedItemId = R.id.nav_profile
    }

    private fun save() {
        val name = b.etFullName.text.toString().trim()
        val phone = b.etPhone.text.toString().trim().toAsciiDigits()
        val password = b.etPassword.text.toString()
        val university = b.spUniversity.selectedItem as String

        when {
            name.isEmpty() -> b.etFullName.showError(getString(R.string.err_name_empty))
            !PHONE_REGEX.matches(phone) -> b.etPhone.showError(getString(R.string.err_phone_invalid))
            password.isNotEmpty() && password.length < 6 ->
                b.etPassword.showError(getString(R.string.err_password_short))
            else -> {
                b.btnSave.isEnabled = false
                val avatar = newAvatarPath
                async({
                    db.updateUser(user.id, name, phone, university, password.ifEmpty { null }, avatar)
                    db.getUserById(user.id)
                }) { updated ->
                    b.btnSave.isEnabled = true
                    if (updated != null) user = updated
                    newAvatarPath = null
                    b.etPassword.text?.clear()
                    toast(R.string.msg_saved)
                }
            }
        }
    }

    private fun switchAccount() {
        async({ db.getAllUsernames() }) { names ->
            AlertDialog.Builder(this)
                .setTitle(R.string.switch_title)
                .setItems(names.toTypedArray()) { _, which ->
                    Session.clear(this)
                    openLogin(names[which])
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }
}
