package com.example.expathousing

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.expathousing.databinding.ActivityFavoritesBinding

class FavoritesActivity : BaseActivity() {

    private lateinit var b: ActivityFavoritesBinding
    private lateinit var adapter: ApartmentAdapter
    private var user: User? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityFavoritesBinding.inflate(layoutInflater)
        setContentView(b.root)

        val u = requireUser() ?: return
        user = u

        adapter = ApartmentAdapter(
            onClick = { apt ->
                startActivity(
                    Intent(this, ApartmentDetailsActivity::class.java).putExtra(EXTRA_APARTMENT_ID, apt.id)
                )
            },
            onFavorite = { apt ->
                async({ db.toggleFavorite(u.id, apt.id) }) { fav ->
                    adapter.setFavorite(apt.id, fav, true)
                    b.tvEmpty.visibility = if (adapter.itemCount == 0) View.VISIBLE else View.GONE
                }
            }
        )
        b.rvFavorites.layoutManager = LinearLayoutManager(this)
        b.rvFavorites.adapter = adapter
        setupBottomNav(b.bottomNav, R.id.nav_favorites)
    }

    override fun onResume() {
        super.onResume()
        val u = user ?: return
        b.bottomNav.selectedItemId = R.id.nav_favorites
        async({ db.getFavorites(u.id) }) { list ->
            adapter.submit(list)
            b.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
    }
}
