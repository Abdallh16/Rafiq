package com.rafiq.app.ui

import android.os.Bundle
import androidx.fragment.app.Fragment
import com.rafiq.app.R
import com.rafiq.app.databinding.ActivityMainBinding
import com.rafiq.app.ui.home.HomeFragment
import com.rafiq.app.ui.library.LibraryFragment
import com.rafiq.app.ui.map.MapFragment
import com.rafiq.app.ui.settings.SettingsFragment
import com.rafiq.app.ui.study.StudyFragment

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentTag: String = TAG_HOME

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState != null) {
            currentTag = savedInstanceState.getString("tab") ?: TAG_HOME
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> show(TAG_HOME) { HomeFragment() }
                R.id.nav_map -> show(TAG_MAP) { MapFragment() }
                R.id.nav_library -> show(TAG_LIBRARY) { LibraryFragment() }
                R.id.nav_study -> show(TAG_STUDY) { StudyFragment() }
                R.id.nav_settings -> show(TAG_SETTINGS) { SettingsFragment() }
                else -> return@setOnItemSelectedListener false
            }
            true
        }

        binding.bottomNav.selectedItemId = when (currentTag) {
            TAG_MAP -> R.id.nav_map
            TAG_LIBRARY -> R.id.nav_library
            TAG_STUDY -> R.id.nav_study
            TAG_SETTINGS -> R.id.nav_settings
            else -> R.id.nav_home
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("tab", currentTag)
        super.onSaveInstanceState(outState)
    }

    private fun show(tag: String, factory: () -> Fragment) {
        val manager = supportFragmentManager
        val transaction = manager.beginTransaction()
        transaction.setCustomAnimations(
            android.R.anim.fade_in, android.R.anim.fade_out, android.R.anim.fade_in, android.R.anim.fade_out
        )
        manager.fragments.forEach { transaction.hide(it) }

        var target = manager.findFragmentByTag(tag)
        if (target == null) {
            target = factory()
            transaction.add(R.id.container, target, tag)
        } else {
            transaction.show(target)
        }
        transaction.commit()
        currentTag = tag
    }

    /** Lets a screen move to another tab, e.g. from an empty home page to the library. */
    fun selectTab(itemId: Int) {
        binding.bottomNav.selectedItemId = itemId
    }

    companion object {
        const val TAG_HOME = "home"
        const val TAG_MAP = "map"
        const val TAG_LIBRARY = "library"
        const val TAG_STUDY = "study"
        const val TAG_SETTINGS = "settings"
    }
}
