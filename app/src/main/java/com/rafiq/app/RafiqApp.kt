package com.rafiq.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.rafiq.app.data.Backup
import com.rafiq.app.data.Bg
import com.rafiq.app.data.Prefs
import com.rafiq.app.data.Repo

class RafiqApp : Application() {

    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(this)
        Notifications.ensureChannel(this)
        Bg.onError = { error ->
            android.widget.Toast.makeText(
                this,
                "حصل خطأ: ${error.message ?: error.javaClass.simpleName}",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
        applyNightMode()
    }

    fun applyNightMode() {
        val mode = when (Repo.prefs.themeMode) {
            Prefs.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            Prefs.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }
}
