package id.unduhin.app

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

/** Menjaga proses tetap hidup selama ada unduhan aktif; berhenti sendiri saat antrean kosong. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val downloads = (application as App).downloads
        if (intent?.action == ACTION_CANCEL) downloads.cancelAll()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Unduhan", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, build(0, null), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        scope.coroutineContext.cancelChildren()
        scope.launch {
            downloads.tasks.collect { tasks ->
                val active = tasks.filter { it.active }
                if (active.isEmpty()) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return@collect }
                val fractions = active.map { (it.state as? State.Running)?.progress?.fraction ?: 0f }
                getSystemService(NotificationManager::class.java)
                    .notify(1, build(active.size, fractions.average().toFloat().takeIf { active.any { t -> t.state is State.Running } }))
            }
        }
        return START_NOT_STICKY // antrean ada di memori; bila proses mati, tidak ada yang bisa dilanjutkan
    }

    private fun build(count: Int, fraction: Float?): Notification {
        val cancel = PendingIntent.getService(this, 0, Intent(this, DownloadService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(if (count > 1) "Mengunduh $count berkas" else "Mengunduh")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setProgress(100, ((fraction ?: 0f) * 100).toInt(), fraction == null)
            .addAction(0, "Batal", cancel).build()
    }

    override fun onDestroy() { scope.cancel() }

    companion object { const val CHANNEL = "unduhan"; const val ACTION_CANCEL = "id.unduhin.app.CANCEL" }
}
