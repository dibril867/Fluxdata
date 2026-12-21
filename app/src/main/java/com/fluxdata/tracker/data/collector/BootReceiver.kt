package com.fluxdata.tracker.data.collector

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fluxdata.tracker.data.preferences.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            UsageCollectionWorker.schedule(context)

            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = UserPreferences(context)
                    val helper = UsageStatsHelper(context)
                    prefs.setLastBootTimeMs(helper.getCurrentBootTimeMs())

                    if (prefs.getSettings().speedNotificationEnabled) {
                        SpeedMonitorService.start(context)
                    }
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
