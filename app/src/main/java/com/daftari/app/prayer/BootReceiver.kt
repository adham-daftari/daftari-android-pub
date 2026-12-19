package com.daftari.app.prayer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                { AdhanScheduler.reschedule(ctx); if (intent.action == Intent.ACTION_BOOT_COMPLETED) com.daftari.app.quran.Khatma.ensure(ctx) }
        }
    }
}
