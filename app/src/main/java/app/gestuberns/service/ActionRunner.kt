package app.gestuberns.service

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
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
class ActionRunner(private val svc: GestuService) {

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

            ActionType.BACK -> global(AccessibilityService.GLOBAL_ACTION_BACK)
            ActionType.HOME -> global(AccessibilityService.GLOBAL_ACTION_HOME)
            ActionType.RECENTS -> global(AccessibilityService.GLOBAL_ACTION_RECENTS)
            ActionType.NOTIFICATIONS -> global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            ActionType.QUICK_SETTINGS -> global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            ActionType.SCREENSHOT -> global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            ActionType.LOCK_SCREEN -> global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            ActionType.POWER_DIALOG -> global(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            ActionType.SPLIT_SCREEN -> global(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)

            ActionType.LAUNCH_APP -> launch(spec.arg)
            ActionType.PREVIOUS_APP -> svc.previousAppTarget()?.let { launch(it) } ?: svc.toast("No hay app anterior")
            ActionType.KILL_APP -> {
                val pkg = svc.foregroundPkg
                if (pkg.isEmpty() || svc.isLauncher(pkg) || pkg == svc.packageName) {
                    svc.toast("No hay ninguna app para cerrar")
                } else {
                    global(AccessibilityService.GLOBAL_ACTION_HOME)
                    shell("am force-stop $pkg")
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
                if (id == null) { svc.toast("Este celular no tiene linterna"); return }
                runCatching { torch.setTorchMode(id, !torchOn) }.onFailure { svc.toast("La cámara está ocupada") }
            }
            ActionType.WIFI -> {
                val on = runCatching { svc.getSystemService(WifiManager::class.java).isWifiEnabled }.getOrDefault(false)
                shell("svc wifi ${if (on) "disable" else "enable"}")
                svc.toast(if (on) "WiFi apagado" else "WiFi prendido")
            }
            ActionType.BLUETOOTH -> {
                val on = globalOn("bluetooth_on")
                val v = if (on) "disable" else "enable"
                shell("svc bluetooth $v || cmd bluetooth_manager $v")
                svc.toast(if (on) "Bluetooth apagado" else "Bluetooth prendido")
            }
            ActionType.MOBILE_DATA -> {
                val on = globalOn("mobile_data")
                shell("svc data ${if (on) "disable" else "enable"}")
                svc.toast(if (on) "Datos apagados" else "Datos prendidos")
            }
            ActionType.AUTO_ROTATE -> {
                val on = runCatching {
                    Settings.System.getInt(svc.contentResolver, Settings.System.ACCELEROMETER_ROTATION) == 1
                }.getOrDefault(false)
                shell("settings put system accelerometer_rotation ${if (on) 0 else 1}")
                svc.toast(if (on) "Rotación bloqueada" else "Rotación automática")
            }
            ActionType.DND -> {
                val on = runCatching {
                    svc.getSystemService(NotificationManager::class.java).currentInterruptionFilter !=
                        NotificationManager.INTERRUPTION_FILTER_ALL
                }.getOrDefault(false)
                shell("cmd notification set_dnd ${if (on) "off" else "on"}")
                svc.toast(if (on) "No molestar: apagado" else "No molestar: prendido")
            }

            ActionType.KEYEVENT -> spec.arg.trim().takeIf { it.isNotEmpty() }?.let { shell("input keyevent ${Shell.quote(it)}") }
            ActionType.SHELL -> spec.arg.takeIf { it.isNotBlank() }?.let { shell(it, showErrors = true) }
            ActionType.TASKER -> tasker(spec.arg)

            ActionType.PAUSE_GESTURES -> {
                val paused = !Repo.settings.paused
                Repo.updateSettings(backup = false) { it.copy(paused = paused) }
                svc.toast(if (paused) "Gestos en pausa" else "Gestos activos")
            }
            ActionType.OPEN_GESTUBERNS -> launch(svc.packageName)
        }
    }

    private fun global(action: Int) {
        if (!svc.performGlobalAction(action)) svc.toast("Android no dejó hacer esa acción")
    }

    private fun globalOn(setting: String): Boolean = runCatching {
        Settings.Global.getInt(svc.contentResolver, setting) == 1
    }.getOrDefault(false)

    private fun launch(pkg: String) {
        val i = svc.packageManager.getLaunchIntentForPackage(pkg)
        if (i == null) { svc.toast("No encontré la app $pkg"); return }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { svc.startActivity(i) }.onFailure {
            svc.toast("HyperOS no dejó abrir la app: activá «Mostrar ventanas en segundo plano» para GestuBernS")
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
        runCatching { svc.sendBroadcast(i) }.onFailure { svc.toast("No pude hablar con Tasker") }
    }

    private fun shell(command: String, showErrors: Boolean = false) {
        bg.execute {
            val mode = Shell.detect()
            if (mode == Mode.NONE) { svc.toast("Esta acción necesita root o Shizuku"); return@execute }
            val r = Shell.run(mode, command)
            if (!r.ok && showErrors) svc.toast("Falló: ${r.output.take(120).ifBlank { "sin salida" }}")
        }
    }
}
