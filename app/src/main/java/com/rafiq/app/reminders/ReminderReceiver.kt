package com.rafiq.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rafiq.app.Notifications
import com.rafiq.app.data.Bg
import com.rafiq.app.data.Repo

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        Bg.async({ Repo.dueCount() }) { due ->
            val body = if (due > 0) {
                "عندك $due مراجعة مستحقة. خد خمس دقايق وراجعهم."
            } else {
                "مفيش مراجعات مستحقة. تقدر تضيف موضوع جديد أو تعمل بطاقات."
            }
            Notifications.show(context, "وقت المراجعة", body)
            Reminders.schedule(context)
            pending.finish()
        }
    }
}
