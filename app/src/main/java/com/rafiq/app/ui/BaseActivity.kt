package com.rafiq.app.ui

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.rafiq.app.R
import com.rafiq.app.data.Repo
import java.util.Locale

/**
 * Every screen inherits from here so the Arabic layout direction, the chosen font size
 * and the chosen theme colour apply everywhere, not only on one page.
 */
open class BaseActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        val locale = Locale("ar", "EG")
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        config.fontScale = Repo.prefs.fontScale
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applyThemeColor()
        super.onCreate(savedInstanceState)
    }

    private fun applyThemeColor() {
        val index = Repo.prefs.colorIndex.coerceIn(0, COLOR_OVERLAYS.size - 1)
        theme.applyStyle(COLOR_OVERLAYS[index], true)
    }

    companion object {
        val COLOR_OVERLAYS = intArrayOf(
            R.style.ThemeOverlay_Rafiq_Teal,
            R.style.ThemeOverlay_Rafiq_Indigo,
            R.style.ThemeOverlay_Rafiq_Amber,
            R.style.ThemeOverlay_Rafiq_Rose,
            R.style.ThemeOverlay_Rafiq_Green,
            R.style.ThemeOverlay_Rafiq_Slate
        )
        val COLOR_NAMES = arrayOf("تركواز", "نيلي", "عسلي", "وردي", "أخضر", "رمادي")
    }
}
