package app.gestuberns.service

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.core.Mode
import app.gestuberns.core.Repo
import app.gestuberns.core.Shell
import java.util.concurrent.Executors

/** Ejecuta las acciones asignadas a los gestos. */
class ActionRunner(private val svc: Context) {

    private val bg = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    private val torch: CameraManager = svc.getSystemService(CameraManager::class.java)
    private val torchId: String? = runCatching {
        torch.cameraIdList.firstOrNull {
            val c = torch.getCameraCharacteristics(it)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: torch.cameraIdList.firstOrNull {
            torch.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()
    @Volatile private var torchOn = false

    init {
        runCatching {
            torch.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchId) torchOn = enabled
                }
            }, main)
        }
    }

    fun run(spec: ActionSpec) {
        when (ActionType.of(spec.type)) {
            ActionType.NONE -> Unit

            ActionType.BACK -> global(AccessibilityService.GLOBAL_ACTION_BACK, "input keyevent 4")
            ActionType.HOME -> global(AccessibilityService.GLOBAL_ACTION_HOME, "input keyevent 3")
            ActionType.RECENTS -> global(AccessibilityService.GLOBAL_ACTION_RECENTS, "input keyevent 187")
            ActionType.NOTIFICATIONS -> global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "cmd statusbar expand-notifications")
            ActionType.QUICK_SETTINGS -> global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, "cmd statusbar expand-settings")
            ActionType.SCREENSHOT -> global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, "input keyevent 120")
            ActionType.LOCK_SCREEN -> global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, "input keyevent 223")
            ActionType.POWER_DIALOG -> global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG, "input keyevent --longpress 26")
            ActionType.SPLIT_SCREEN -> splitScreen()

            ActionType.LAUNCH_APP -> launch(spec.arg)
            ActionType.PREVIOUS_APP -> Brain.previousAppTarget()?.let { launch(it) } ?: Brain.toast("No hay app anterior")
            ActionType.KILL_APP -> {
                val pkg = Brain.foregroundPkg
                if (pkg.isEmpty() || Brain.isLauncher(pkg) || pkg == svc.packageName) {
                    Brain.toast("No hay ninguna app para cerrar")
                } else {
                    global(AccessibilityService.GLOBAL_ACTION_HOME, "input keyevent 3")
                    shell("am force-stop $pkg")
                    Brain.toast("Cerré $pkg")
                }
            }

            ActionType.PLAY_PAUSE -> media(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            ActionType.NEXT_TRACK -> media(KeyEvent.KEYCODE_MEDIA_NEXT)
            ActionType.PREV_TRACK -> media(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            ActionType.VOLUME_UP -> volume(AudioManager.ADJUST_RAISE)
            ActionType.VOLUME_DOWN -> volume(AudioManager.ADJUST_LOWER)
            ActionType.VOLUME_PANEL -> volume(AudioManager.ADJUST_SAME)

            ActionType.FLASHLIGHT -> {
                val id = torchId
                if (id == null) { Brain.toast("Este celular no tiene linterna"); return }
                runCatching { torch.setTorchMode(id, !torchOn) }.onFailure { Brain.toast("La cámara está ocupada") }
            }
            ActionType.WIFI -> {
                val on = runCatching { svc.getSystemService(WifiManager::class.java).isWifiEnabled }.getOrDefault(false)
                shell("svc wifi ${if (on) "disable" else "enable"}")
                Brain.toast(if (on) "WiFi apagado" else "WiFi prendido")
            }
            ActionType.BLUETOOTH -> {
                val on = globalOn("bluetooth_on")
                val v = if (on) "disable" else "enable"
                shell("svc bluetooth $v || cmd bluetooth_manager $v")
                Brain.toast(if (on) "Bluetooth apagado" else "Bluetooth prendido")
            }
            ActionType.MOBILE_DATA -> {
                val on = globalOn("mobile_data")
                shell("svc data ${if (on) "disable" else "enable"}")
                Brain.toast(if (on) "Datos apagados" else "Datos prendidos")
            }
            ActionType.AUTO_ROTATE -> {
                val on = runCatching {
                    Settings.System.getInt(svc.contentResolver, Settings.System.ACCELEROMETER_ROTATION) == 1
                }.getOrDefault(false)
                shell("settings put system accelerometer_rotation ${if (on) 0 else 1}")
                Brain.toast(if (on) "Rotación bloqueada" else "Rotación automática")
            }
            ActionType.DND -> {
                val on = runCatching {
                    svc.getSystemService(NotificationManager::class.java).currentInterruptionFilter !=
                        NotificationManager.INTERRUPTION_FILTER_ALL
                }.getOrDefault(false)
                shell("cmd notification set_dnd ${if (on) "off" else "on"}")
                Brain.toast(if (on) "No molestar: apagado" else "No molestar: prendido")
            }

            ActionType.KEYEVENT -> spec.arg.trim().takeIf { it.isNotEmpty() }?.let { shell("input keyevent ${Shell.quote(it)}") }
            ActionType.SHELL -> spec.arg.takeIf { it.isNotBlank() }?.let { shell(it, showErrors = true) }
            ActionType.TASKER -> tasker(spec.arg)

            ActionType.OPEN_URL -> {
                val url = spec.arg.trim().let { if (it.contains("://")) it else "https://$it" }
                startIntent(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
            }
            ActionType.WEB_SEARCH -> {
                val i = if (spec.arg.isBlank()) Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, "")
                else Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=" + android.net.Uri.encode(spec.arg)))
                startIntent(i)
            }
            ActionType.LAUNCHPAD -> {
                val i = Intent().setClassName(svc.packageName, "app.gestuberns.ui.LaunchpadActivity")
                    .putExtra("id", spec.arg)
                startIntent(i)
            }
            ActionType.QAPP_GROUP -> startIntent(app.gestuberns.core.Qapp.groupIntent(spec.arg))
            ActionType.SHORTCUT -> {
                val i = runCatching { Intent.parseUri(spec.arg, Intent.URI_INTENT_SCHEME) }.getOrNull()
                if (i == null) Brain.toast("El acceso directo está roto") else startIntent(i)
            }

            ActionType.PAUSE_GESTURES -> {
                val paused = !Repo.settings.paused
                Repo.updateSettings(backup = false) { it.copy(paused = paused) }
                Brain.toast(if (paused) "Gestos en pausa" else "Gestos activos")
            }
            ActionType.OPEN_GESTUBERNS -> launch(svc.packageName)
        }
    }

    /**
     * Acción de sistema: con el servicio de accesibilidad va directo; si no, por shell (root/Shizuku),
     * simulando la tecla como hacía GMD.
     */
    private fun global(action: Int, shellCmd: String?) {
        val a = Brain.a11y
        if (a != null && a.performGlobalAction(action)) return
        if (shellCmd == null) { Brain.toast(a11yProblem(a != null)); return }
        shell(shellCmd)
    }

    /** Por qué no anduvo una acción que necesita la accesibilidad. */
    private fun a11yProblem(serviceRunning: Boolean): String = when {
        serviceRunning -> "HyperOS rechazó la acción"
        Repo.settings.serviceMode == ServiceMode.NO_A11Y ->
            "Esta acción necesita el servicio de accesibilidad, y estás en modo «Sin accesibilidad» (Ajustes → Motor)"
        else -> "El servicio de accesibilidad no está corriendo: activalo en la pestaña Estado"
    }

    /**
     * Pantalla dividida: primero con la accesibilidad; si no hay o HyperOS la rechaza, con el atajo
     * de teclado del sistema (Meta + Ctrl + ←, Android 14+) simulado con root/Shizuku.
     */
    private fun splitScreen() {
        val a = Brain.a11y
        if (a != null && a.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)) return
        bg.execute {
            val mode = Shell.detect()
            if (mode != Mode.NONE &&
                Shell.run(mode, "input keycombination KEYCODE_META_LEFT KEYCODE_CTRL_LEFT KEYCODE_DPAD_LEFT").ok
            ) return@execute
            Brain.toast(
                if (a != null) "HyperOS no dejó dividir la pantalla (ni con la accesibilidad ni con el atajo de teclado)"
                else a11yProblem(false)
            )
        }
    }

    private fun globalOn(setting: String): Boolean = runCatching {
        Settings.Global.getInt(svc.contentResolver, setting) == 1
    }.getOrDefault(false)

    /**
     * Abre una app. Con accesibilidad, Android deja abrirla directo; sin accesibilidad se abre con
     * `am start` por root/Shizuku (la shell no tiene la restricción de Android 10 para abrir desde segundo plano).
     */
    private fun launch(pkg: String) {
        val i = svc.packageManager.getLaunchIntentForPackage(pkg)
        if (i == null) { Brain.toast("No encontré la app $pkg"); return }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        val a = Brain.a11y
        if (a != null && runCatching { a.startActivity(i); true }.getOrDefault(false)) return
        val comp = i.component
        if (comp != null) {
            bg.execute {
                val mode = Shell.detect()
                val ok = mode != Mode.NONE && Shell.run(
                    mode,
                    "am start -n ${Shell.quote(comp.flattenToShortString())} -a android.intent.action.MAIN " +
                        "-c android.intent.category.LAUNCHER -f 0x10200000",
                ).ok
                if (!ok && runCatching { svc.startActivity(i); true }.getOrDefault(false).not()) {
                    Brain.toast("No pude abrir la app: activá el servicio de accesibilidad o root/Shizuku")
                }
            }
            return
        }
        runCatching { svc.startActivity(i) }.onFailure { Brain.toast("No pude abrir la app") }
    }

    /**
     * Abre cualquier pantalla: con accesibilidad directo; si no, con `am start` por root/Shizuku;
     * y como última opción, a lo bruto (Android puede bloquearlo desde segundo plano).
     */
    private fun startIntent(intent: Intent) {
        val i = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val a = Brain.a11y
        if (a != null && runCatching { a.startActivity(i); true }.getOrDefault(false)) return
        bg.execute {
            val mode = Shell.detect()
            val ok = mode != Mode.NONE && Shell.run(mode, "am start ${Shell.quote(i.toUri(Intent.URI_INTENT_SCHEME))}").ok
            if (!ok && !runCatching { svc.startActivity(i); true }.getOrDefault(false)) {
                Brain.toast("No pude abrirlo: activá el servicio de accesibilidad o root/Shizuku")
            }
        }
    }

    private fun media(code: Int) {
        val am = svc.getSystemService(AudioManager::class.java)
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0))
    }

    private fun volume(direction: Int) {
        svc.getSystemService(AudioManager::class.java)
            .adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    }

    private fun tasker(task: String) {
        if (task.isBlank()) return
        val i = Intent("net.dinglisch.android.tasker.ACTION_TASK")
            .setPackage("net.dinglisch.android.taskerm")
            .putExtra("version_number", "1.1")
            .putExtra("task_name", task)
            .putExtra("task_priority", 5)
        runCatching { svc.sendBroadcast(i) }.onFailure { Brain.toast("No pude hablar con Tasker") }
    }

    private fun shell(command: String, showErrors: Boolean = false) {
        bg.execute {
            val mode = Shell.detect()
            if (mode == Mode.NONE) { Brain.toast("Esta acción necesita root o Shizuku"); return@execute }
            val r = Shell.run(mode, command)
            if (!r.ok && showErrors) Brain.toast("Falló: ${r.output.take(120).ifBlank { "sin salida" }}")
        }
    }
}
