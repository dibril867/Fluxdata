package com.fluxdata.tracker.data.collector

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.TrafficStats
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.fluxdata.tracker.FluxDataApp
import com.fluxdata.tracker.MainActivity
import com.fluxdata.tracker.R
import com.fluxdata.tracker.domain.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SpeedMonitorService : Service() {

    private var job: Job? = null
    private var lastRx = 0L
    private var lastTx = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification("↓ 0 o/s  •  ↑ 0 o/s"))

        lastRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        lastTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)

        job?.cancel()
        job = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                delay(2000L)
                val rxNow = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
                val txNow = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
                val rxSpeed = ((rxNow - lastRx).coerceAtLeast(0L)) / 2L
                val txSpeed = ((txNow - lastTx).coerceAtLeast(0L)) / 2L
                lastRx = rxNow
                lastTx = txNow

                val text = "↓ ${Formatters.formatSpeed(rxSpeed)}  •  ↑ ${Formatters.formatSpeed(txSpeed)}"
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, buildNotification(text))
            }
        }

        return START_STICKY
    }

    private fun buildNotification(content: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, FluxDataApp.CHANNEL_SPEED)
            .setSmallIcon(R.drawable.ic_stat_data)
            .setContentTitle("Débit réseau en direct")
            .setContentText(content)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onDestroy() {
        job?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val NOTIFICATION_ID = 4001

        fun start(context: Context) {
            val intent = Intent(context, SpeedMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SpeedMonitorService::class.java))
        }
    }
}
