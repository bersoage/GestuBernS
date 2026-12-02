package app.gestuberns.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.gestuberns.MainActivity
import app.gestuberns.R

object Notifier {
    private const val CH_UPDATES = "updates"
    const val EXTRA_OPEN_UPDATE = "open_update"

    fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_UPDATES, "Actualizaciones", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Aviso cuando hay una beta nueva de GestuBernS" }
        )
    }

    fun updateAvailable(ctx: Context, beta: Int) {
        channels(ctx)
        val open = PendingIntent.getActivity(
            ctx, 1,
            Intent(ctx, MainActivity::class.java).putExtra(EXTRA_OPEN_UPDATE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CH_UPDATES)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("GestuBernS beta $beta disponible")
            .setContentText("Tocá para instalarla")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(100, n) }
    }
}
