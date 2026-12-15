package com.rafiq.app

import android.view.LayoutInflater
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test

/** Renders the real screens to PNG off-device so the design can be looked at, not guessed. */
class ScreensTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5,
        theme = "Theme.Rafiq.Screenshot",
        showSystemUi = false
    )

    private fun shot(layout: Int) {
        val view = LayoutInflater.from(paparazzi.context).inflate(layout, null)
        paparazzi.snapshot(view)
    }

    @Test fun home() = shot(R.layout.fragment_home)
    @Test fun library() = shot(R.layout.fragment_library)
    @Test fun study() = shot(R.layout.fragment_study)
    @Test fun settings() = shot(R.layout.fragment_settings)
    @Test fun map() = shot(R.layout.fragment_map)
    @Test fun importScreen() = shot(R.layout.activity_import)
}
