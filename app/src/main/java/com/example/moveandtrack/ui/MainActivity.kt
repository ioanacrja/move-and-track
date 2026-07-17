package com.example.moveandtrack.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.example.moveandtrack.ui.fragments.HomeFragment
import com.example.moveandtrack.ui.fragments.StatsFragment
import com.example.moveandtrack.ui.fragments.ProfileFragment
import com.example.moveandtrack.ui.fragments.WorkoutFragment
import com.example.moveandtrack.ui.fragments.CalendarFragment
import com.example.moveandtrack.R
import com.example.moveandtrack.model.ExerciseSeeder
import com.example.moveandtrack.model.FoodSeeder

class MainActivity : AppCompatActivity() {

    private val homeFragment     = HomeFragment()
    private val statsFragment    = StatsFragment()
    private val profileFragment  = ProfileFragment()
    private val workoutFragment  = WorkoutFragment()
    private val calendarFragment = CalendarFragment()

    private var activeFragment: Fragment = homeFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        ExerciseSeeder.seedIfNeeded(this)
        FoodSeeder.seedIfNeeded(this)

        // Add all fragments once; only home is visible initially
        supportFragmentManager.beginTransaction().apply {
            add(R.id.fragment_container, calendarFragment).hide(calendarFragment)
            add(R.id.fragment_container, workoutFragment).hide(workoutFragment)
            add(R.id.fragment_container, profileFragment).hide(profileFragment)
            add(R.id.fragment_container, statsFragment).hide(statsFragment)
            add(R.id.fragment_container, homeFragment)
        }.commit()

        // Handle deep-link tab from intent
        val selectedTab = intent.getStringExtra("selected_tab")
        if (selectedTab != null) {
            val target = when (selectedTab) {
                "stats"    -> statsFragment
                "profile"  -> profileFragment
                "workouts" -> workoutFragment
                "calendar" -> calendarFragment
                else       -> homeFragment
            }
            if (target !== homeFragment) switchTo(target)
        }

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.setOnItemSelectedListener { item ->
            val target = when (item.itemId) {
                R.id.nav_home     -> homeFragment
                R.id.nav_stats    -> statsFragment
                R.id.nav_profile  -> profileFragment
                R.id.nav_workouts -> workoutFragment
                R.id.nav_calendar -> calendarFragment
                else              -> return@setOnItemSelectedListener false
            }
            switchTo(target)
            true
        }
    }

    private fun switchTo(target: Fragment) {
        if (target === activeFragment) return
        supportFragmentManager.beginTransaction()
            .hide(activeFragment)
            .show(target)
            .commit()
        activeFragment = target
    }
}
