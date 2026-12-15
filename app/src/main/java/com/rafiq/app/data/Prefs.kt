package com.rafiq.app.data

import android.content.ContentValues

/**
 * App settings, stored in the local `settings` table so a backup carries them too.
 * The in-memory copy is loaded once at start-up so the theme can be applied before
 * the first frame is drawn.
 */
class Prefs(private val db: RafiqDb) {

    private val cache = HashMap<String, String>()
    private var loaded = false

    fun load() {
        if (loaded) return
        db.readableDatabase.rawQuery("SELECT key, value FROM settings", null).use { c ->
            while (c.moveToNext()) cache[c.getString(0)] = c.getString(1)
        }
        loaded = true
    }

    fun string(key: String, fallback: String): String = cache[key] ?: fallback
    fun int(key: String, fallback: Int): Int = cache[key]?.toIntOrNull() ?: fallback
    fun float(key: String, fallback: Float): Float = cache[key]?.toFloatOrNull() ?: fallback
    fun bool(key: String, fallback: Boolean): Boolean = cache[key]?.toBooleanStrictOrNull() ?: fallback

    fun put(key: String, value: Any) {
        val text = value.toString()
        cache[key] = text
        Bg.async({ putNow(key, text) }) { }
    }

    fun putNow(key: String, value: String) {
        val values = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.writableDatabase.insertWithOnConflict("settings", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    // Theme
    var themeMode: Int
        get() = int(KEY_THEME, THEME_SYSTEM)
        set(value) = put(KEY_THEME, value)

    var colorIndex: Int
        get() = int(KEY_COLOR, 0)
        set(value) = put(KEY_COLOR, value)

    var fontScale: Float
        get() = float(KEY_FONT, 1f).coerceIn(0.85f, 1.35f)
        set(value) = put(KEY_FONT, value.coerceIn(0.85f, 1.35f))

    var role: String
        get() = string(KEY_ROLE, "")
        set(value) = put(KEY_ROLE, value)

    var lastSubjectId: Long
        get() = int(KEY_LAST_SUBJECT, -1).toLong()
        set(value) = put(KEY_LAST_SUBJECT, value)

    var remindersEnabled: Boolean
        get() = bool(KEY_REM_ON, false)
        set(value) = put(KEY_REM_ON, value)

    var reminderHour: Int
        get() = int(KEY_REM_HOUR, 20)
        set(value) = put(KEY_REM_HOUR, value)

    var reminderMinute: Int
        get() = int(KEY_REM_MIN, 0)
        set(value) = put(KEY_REM_MIN, value)

    var reminderDays: Int
        get() = int(KEY_REM_DAYS, 0b1111111)
        set(value) = put(KEY_REM_DAYS, value)

    companion object {
        const val THEME_SYSTEM = 0
        const val THEME_LIGHT = 1
        const val THEME_DARK = 2

        const val KEY_THEME = "theme_mode"
        const val KEY_COLOR = "color_index"
        const val KEY_FONT = "font_scale"
        const val KEY_ROLE = "role"
        const val KEY_LAST_SUBJECT = "last_subject"
        const val KEY_REM_ON = "reminders_enabled"
        const val KEY_REM_HOUR = "reminder_hour"
        const val KEY_REM_MIN = "reminder_minute"
        const val KEY_REM_DAYS = "reminder_days"
    }
}
