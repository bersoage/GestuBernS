package app.gestuberns.service

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.gestuberns.BuildConfig
import app.gestuberns.core.Mode
import app.gestuberns.core.Notifier
import app.gestuberns.core.Repo
import app.gestuberns.core.Shell
import app.gestuberns.core.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Prender el servicio de accesibilidad y mantenerlo vivo aunque HyperOS lo apague. */
object A11y {
    fun component(ctx: Context) = ComponentName(ctx, GestuService::class.java)

    private fun enabledList(ctx: Context): List<String> =
        (Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "")
            .split(':').filter { it.isNotBlank() && it != "null" }

    /** ¿Está tildado en Ajustes > Accesibilidad? */
    fun isEnabled(ctx: Context): Boolean {
        val me = component(ctx)
        return enabledList(ctx).any { ComponentName.unflattenFromString(it) == me }
    }

    /** ¿Está realmente corriendo? (puede estar tildado pero caído). */
    fun isRunning() = GestuService.instance != null

    /**
     * Lo prende con root o Shizuku, sin pasar por Ajustes (y sin el lío de "ajustes restringidos").
     * Si estaba tildado pero caído, lo saca y lo vuelve a poner para que Android lo reinicie.
     */
    fun enableWithShell(ctx: Context, mode: Mode): Boolean {
        if (mode == Mode.NONE) return false
        val me = component(ctx).flattenToString()
        val others = enabledList(ctx).filter { ComponentName.unflattenFromString(it)?.packageName != ctx.packageName }
        val without = others.joinToString(":")
        val with = (others + me).joinToString(":")
        val key = "enabled_accessibility_services"
        val clear = if (without.isEmpty()) "settings delete secure $key" else "settings put secure $key ${Shell.quote(without)}"
        val cmd = "$clear; settings put secure $key ${Shell.quote(with)}; settings put secure accessibility_enabled 1"
        return Shell.run(mode, cmd).ok
    }

    fun openSettings(ctx: Context) {
        runCatching {
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

object Keeper {
    private const val KEEP = "gestu-keepalive"
    private const val KEEP_NOW = "gestu-keepalive-now"
    private const val UPDATES = "gestu-updates"

    fun schedule(ctx: Context) {
        runCatching {
            val wm = WorkManager.getInstance(ctx)
            wm.enqueueUniquePeriodicWork(
                KEEP, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<KeepAliveWorker>(15, TimeUnit.MINUTES).build()
            )
            wm.enqueueUniquePeriodicWork(
                UPDATES, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
            )
        }
    }

    /** Después de reiniciar: reintenta un rato, porque Shizuku o Magisk pueden tardar en estar listos. */
    fun reviveSoon(ctx: Context) {
        runCatching {
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                KEEP_NOW, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<KeepAliveWorker>()
                    .setInitialDelay(20, TimeUnit.SECONDS)
                    .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.MINUTES)
                    .build()
            )
        }
    }
}

class KeepAliveWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        Repo.init(applicationContext)
        val s = Repo.settings
        if (!s.enabled || !s.keepAlive) return@withContext Result.success()
        val mode = Shell.detect()
        // Con accesibilidad (elegida, o sin root/Shizuku): que esté prendida.
        val wantA11y = s.serviceMode == ServiceMode.A11Y || (s.serviceMode == ServiceMode.AUTO && A11y.isEnabled(applicationContext))
        if (wantA11y && mode != Mode.NONE && !A11y.isRunning()) A11y.enableWithShell(applicationContext, mode)
        // Sin accesibilidad: el servicio en primer plano.
        Brain.init(applicationContext)
        Brain.ensureNow()
        if (mode == Mode.NONE && !Brain.running()) {
            return@withContext if (runAttemptCount < 10) Result.retry() else Result.success()
        }
        Result.success()
    }
}

class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Repo.init(applicationContext)
        val s = Repo.settings
        if (!s.checkUpdates) return Result.success()
        val latest = Updater.latestBeta() ?: return Result.retry()
        Repo.updateSettings(backup = false) { it.copy(lastUpdateCheck = System.currentTimeMillis(), latestBeta = latest) }
        if (latest <= BuildConfig.BETA || BuildConfig.BETA == 0) return Result.success()

        if (s.autoInstall) {
            val mode = withContext(Dispatchers.IO) { Shell.detect() }
            if (mode != Mode.NONE) {
                val apk = Updater.download(applicationContext, latest) {}
                if (apk != null && Updater.installSilently(mode, apk)) return Result.success()
            }
        }
        Notifier.updateAvailable(applicationContext, latest)
        return Result.success()
    }
}

/** Al prender el celular o al actualizarse GestuBernS: volver a levantar todo. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, "android.intent.action.QUICKBOOT_POWERON" -> {
                Repo.init(context)
                if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) Updater.cleanup(context)
                Keeper.schedule(context)
                Brain.ensure(context)
                Keeper.reviveSoon(context)
            }
        }
    }
}
