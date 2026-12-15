package com.rafiq.app.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.rafiq.app.data.Repo
import java.util.Calendar

/** Local reminders only: AlarmManager plus a receiver that re-arms itself. No servers. */
object Reminders {

    const val REQUEST_CODE = 4201

    fun schedule(context: Context) {
        val prefs = Repo.prefs
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(pendingIntent(context))
        if (!prefs.remindersEnabled) return
        val next = nextTrigger(prefs.reminderHour, prefs.reminderMinute, prefs.reminderDays) ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pendingIntent(context))
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pendingIntent(context))
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pendingIntent(context))
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Next moment matching the chosen time and weekdays. Null when every day is switched off. */
    fun nextTrigger(hour: Int, minute: Int, daysMask: Int, now: Long = System.currentTimeMillis()): Long? {
        if (daysMask == 0) return null
        val calendar = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        for (offset in 0..8) {
            val candidate = Calendar.getInstance().apply {
                timeInMillis = calendar.timeInMillis
                add(Calendar.DAY_OF_YEAR, offset)
            }
            if (offset == 0 && candidate.timeInMillis <= now) continue
            val day = candidate.get(Calendar.DAY_OF_WEEK) // 1 = Sunday
            val bit = 1 shl (day - 1)
            if (daysMask and bit != 0) return candidate.timeInMillis
        }
        return null
    }
}
