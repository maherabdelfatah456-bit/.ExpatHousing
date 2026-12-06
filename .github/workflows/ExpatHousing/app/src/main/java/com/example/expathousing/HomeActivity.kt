package com.example.expathousing

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.expathousing.databinding.ViewhomeBinding

class HomeActivity : BaseActivity() {

    private lateinit var b: ViewhomeBinding
    private lateinit var adapter: ApartmentAdapter
    private var user: User? = null
    private var status = -1            // -1 الكل، 1 متاحة، 0 غير متاحة
    private var university: String? = null
    private var ready = false

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ViewhomeBinding.inflate(layoutInflater)
        setContentView(b.root)

        val u = requireUser() ?: return
        user = u
        b.tvUserName.text = u.fullName

        adapter = ApartmentAdapter(
            onClick = { apt ->
                startActivity(
                    Intent(this, ApartmentDetailsActivity::class.java).putExtra(EXTRA_APARTMENT_ID, apt.id)
                )
            },
            onFavorite = { apt ->
                async({ db.toggleFavorite(u.id, apt.id) }) { fav ->
                    adapter.setFavorite(apt.id, fav, false)
                }
            }
        )
        b.rvApartments.layoutManager = LinearLayoutManager(this)
        b.rvApartments.adapter = adapter

        val items = listOf(getString(R.string.all_universities)) +
            resources.getStringArray(R.array.universities).toList()
        b.spUniversityFilter.setItems(items)
        b.spUniversityFilter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val newValue = if (position == 0) null else items[position]
                if (newValue != university) {
                    university = newValue
                    loadApartments()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        b.tvFilterAll.setOnClickListener { setStatus(-1) }
        b.tvFilterAvailable.setOnClickListener { setStatus(1) }
        b.tvFilterUnavailable.setOnClickListener { setStatus(0) }
        updatePills()

        setupBottomNav(b.bottomNav, R.id.nav_home)
        askNotificationPermission()
        ready = true
    }

    override fun onResume() {
        super.onResume()
        if (!ready) return
        // تحديث الاسم بعد تعديل الحساب، والقائمة بعد الإضافة/المفضلة
        db.getUserById(Session.get(this))?.let {
            user = it
            b.tvUserName.text = it.fullName
        }
        b.bottomNav.selectedItemId = R.id.nav_home
        loadApartments()
    }

    private fun setStatus(newStatus: Int) {
        status = newStatus
        updatePills()
        loadApartments()
    }

    private fun updatePills() {
        listOf(
            b.tvFilterAll to -1,
            b.tvFilterAvailable to 1,
            b.tvFilterUnavailable to 0
        ).forEach { (tv, s) ->
            val selected = s == status
            tv.setBackgroundResource(if (selected) R.drawable.bg_pill_selected else R.drawable.bg_pill)
            tv.setTextColor(ContextCompat.getColor(this, if (selected) R.color.navy else R.color.white))
        }
    }

    private fun loadApartments() {
        val u = user ?: return
        val st = status
        val uni = university
        async({ db.getApartments(u.id, st, uni) }) { list ->
            adapter.submit(list)
            b.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
