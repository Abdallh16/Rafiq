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
        paparazzi.snapshot(inflateRtl(layout))
    }

    /** Inflates with the same Arabic RTL configuration BaseActivity applies at runtime. */
    private fun inflateRtl(layout: Int): android.view.View {
        val view = LayoutInflater.from(paparazzi.context).inflate(layout, null)
        forceRtl(view)
        view.requestLayout()
        return view
    }

    /** The renderer caches each view's direction at inflate time, so every node is set. */
    private fun forceRtl(view: android.view.View) {
        view.layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) forceRtl(view.getChildAt(i))
        }
    }

    @Test fun home() = shot(R.layout.fragment_home)

    /** A populated study screen, so the design can be judged with content, not empty. */
    @Test
    fun studyPopulated() {
        val view = inflateRtl(R.layout.fragment_study)
        view.findViewById<android.widget.TextView>(R.id.dueCount)?.text = "12"
        view.findViewById<android.widget.TextView>(R.id.dueNote)?.text = "جاهزة للمراجعة الآن."
        view.findViewById<android.widget.TextView>(R.id.goalLine)?.text = "النهاردة: 7 من 20 · 5 أيام متواصلة"
        view.findViewById<android.widget.TextView>(R.id.greeting)?.text = "عندك 12 بطاقة مستحقة. نبدأ؟"
        view.findViewById<android.widget.TextView>(R.id.cardsCount)?.text = "كل البطاقات: 34"
        view.findViewById<android.widget.TextView>(R.id.peekQuestion)?.text = "إيه أركان العقد؟"
        paparazzi.snapshot(view)
    }
    @Test fun library() = shot(R.layout.fragment_library)
    @Test fun study() = shot(R.layout.fragment_study)
    @Test fun settings() = shot(R.layout.fragment_settings)
    @Test fun map() = shot(R.layout.fragment_map)
    @Test fun importScreen() = shot(R.layout.activity_import)
}
