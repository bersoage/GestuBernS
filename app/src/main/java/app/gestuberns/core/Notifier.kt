package app.gestuberns.core

import app.gestuberns.t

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
            NotificationChannel(CH_UPDATES, t(R.string.updates), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = t(R.string.ch_updates_desc) }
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
            .setContentTitle(t(R.string.beta_available, beta))
            .setContentText(t(R.string.tap_to_install))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(100, n) }
    }
}
