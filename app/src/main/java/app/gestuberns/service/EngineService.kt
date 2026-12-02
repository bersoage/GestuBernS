package app.gestuberns.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.gestuberns.MainActivity
import app.gestuberns.R
import app.gestuberns.core.Mode
import app.gestuberns.core.Shell

/**
 * Servicio en primer plano: hace andar los gestos SIN el servicio de accesibilidad (como GMD),
 * con root o Shizuku. Android exige una notificación fija mientras corre; se puede silenciar
 * u ocultar desde los ajustes de notificaciones del sistema.
 */
class EngineService : Service() {

    companion object {
        private const val CHANNEL = "engine"
        private const val ID = 7

        @Volatile var instance: EngineService? = null
            private set

        /** Lo arranca; si Android no deja (por estar en segundo plano), lo arranca con root/Shizuku. */
        fun start(ctx: Context, mode: Mode = Mode.NONE) {
            val ok = runCatching {
                ContextCompat.startForegroundService(ctx, Intent(ctx, EngineService::class.java)); true
            }.getOrDefault(false)
            if (!ok) {
                val m = if (mode == Mode.NONE) Shell.detect() else mode
                if (m != Mode.NONE) {
                    Shell.run(m, "am start-foreground-service -n ${ctx.packageName}/${EngineService::class.java.name}")
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        val n = notification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, n)
        }
        Brain.attachFgs(this)
        // Para "app anterior" sin accesibilidad: GestuBernS se da a sí misma el permiso de estadísticas de uso.
        Thread {
            val m = Shell.detect()
            if (m != Mode.NONE) Shell.run(m, "appops set $packageName GET_USAGE_STATS allow")
        }.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        Brain.detachFgs(this)
        instance = null
        super.onDestroy()
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Servicio de gestos", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Mantiene vivos los gestos sin el servicio de accesibilidad. Podés ocultar esta notificación."
                setShowBadge(false)
            }
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("GestuBernS")
            .setContentText("Gestos activos")
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
