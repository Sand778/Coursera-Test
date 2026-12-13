package com.minerobtc.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.minerobtc.android.MainActivity
import com.minerobtc.android.R
import com.minerobtc.android.core.EngineSnapshot
import com.minerobtc.android.core.Format
import com.minerobtc.android.core.MinerState

object Notifications {
    const val CHANNEL_ID = "mineria"
    const val NOTIFICATION_ID = 21

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Minería en curso", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Aviso permanente mientras MineroBTC está minando, con botones para pausar o detener."
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun build(context: Context, snapshot: EngineSnapshot?): Notification {
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title: String
        val text: String
        when (snapshot?.state) {
            null, MinerState.STOPPED -> {
                title = "MineroBTC se está iniciando…"
                text = "Conectando con el pool"
            }
            MinerState.MINING -> {
                title = "Minando · ${Format.hashrate(snapshot.hashrate)}"
                text = "Acciones aceptadas: ${snapshot.stats.session.accepted} · Mejor dificultad: " +
                    Format.difficulty(snapshot.stats.session.bestDifficulty)
            }
            MinerState.PAUSED -> {
                title = "En pausa"
                text = snapshot.reason
            }
            MinerState.CONNECTING -> {
                title = "Conectando con el pool…"
                text = snapshot.reason
            }
            MinerState.ERROR -> {
                title = "Hay un problema"
                text = snapshot.reason
            }
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_minero)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setColor(0xFFF7931A.toInt())
        if (snapshot != null && snapshot.running) {
            if (snapshot.manualPause) {
                builder.addAction(0, "Reanudar", serviceAction(context, MiningService.ACTION_RESUME, 1))
            } else {
                builder.addAction(0, "Pausar", serviceAction(context, MiningService.ACTION_PAUSE, 2))
            }
        }
        builder.addAction(0, "Detener", serviceAction(context, MiningService.ACTION_STOP, 3))
        return builder.build()
    }

    private fun serviceAction(context: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getService(
            context, code, MiningService.intent(context, action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
