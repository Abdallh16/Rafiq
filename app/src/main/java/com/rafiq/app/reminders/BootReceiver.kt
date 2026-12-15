package com.rafiq.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rafiq.app.data.Repo

/** Android drops alarms on reboot, so the reminder is re-armed when the phone starts. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Repo.init(context)
            Reminders.schedule(context)
        }
    }
}
