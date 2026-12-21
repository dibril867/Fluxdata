package com.fluxdata.tracker

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.fluxdata.tracker.data.collector.UsageCollectionWorker

class FluxDataApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        UsageCollectionWorker.schedule(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            val alerts = NotificationChannel(
                CHANNEL_ALERTS,
                getString(R.string.channel_alerts_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.channel_alerts_desc)
            }

            val speed = NotificationChannel(
                CHANNEL_SPEED,
                getString(R.string.channel_speed_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_speed_desc)
                setShowBadge(false)
            }

            manager.createNotificationChannel(alerts)
            manager.createNotificationChannel(speed)
        }
    }

    companion object {
        const val CHANNEL_ALERTS = "fluxdata_alerts"
        const val CHANNEL_SPEED = "fluxdata_speed"
    }
}
