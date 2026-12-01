package com.ecotrack.campus.ui

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.ecotrack.campus.R
import com.ecotrack.campus.databinding.ActivityMainBinding
import com.ecotrack.campus.ui.common.applySystemBarInsets
import com.ecotrack.campus.ui.events.EventsFragment
import com.ecotrack.campus.ui.home.HomeFragment
import com.ecotrack.campus.ui.leaderboard.LeaderboardFragment
import com.ecotrack.campus.ui.profile.ProfileFragment

/** Hosts the four main tabs behind a bottom navigation bar. */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // BottomNavigationView pads itself for the navigation bar; the content only needs the status bar.
        binding.fragmentContainer.applySystemBarInsets(top = true, bottom = false)

        binding.bottomNav.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }
        binding.bottomNav.setOnItemReselectedListener { /* already on this tab */ }

        if (savedInstanceState == null) {
            // Home is already the checked item, so selecting it again would only fire "reselected".
            showTab(R.id.nav_home)
        }
    }

    private fun showTab(itemId: Int) {
        val fragment: Fragment = when (itemId) {
            R.id.nav_leaderboard -> LeaderboardFragment()
            R.id.nav_events -> EventsFragment()
            R.id.nav_profile -> ProfileFragment()
            else -> HomeFragment()
        }
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
}
