package app.gestuberns.core

import app.gestuberns.engine.Gesture
import app.gestuberns.engine.Kind
import kotlinx.serialization.Serializable

/** Una acción asignada a un gesto. [arg] depende del tipo (paquete de la app, comando, tarea de Tasker…). */
@Serializable
data class ActionSpec(
    val type: String = "NONE",
    val arg: String = "",
    /** Texto para mostrar (por ejemplo, el nombre de la app), así no hay que buscarlo cada vez. */
    val label: String = "",
)

@Serializable
data class AppSettings(
    /** Interruptor general. */
    val enabled: Boolean = true,
    /** Pausa temporal (acción "Pausar gestos"). */
    val paused: Boolean = false,
    /** AUTO, ROOT o SHIZUKU. */
    val mode: String = "AUTO",

    // ---- Apariencia ----
    /** AUTO, LIGHT, NAVY, CHARCOAL u OLED. */
    val background: String = "AUTO",
    /** Estilo oscuro que se usa en AUTO cuando el sistema está en modo oscuro. */
    val darkStyle: String = "NAVY",
    /** Índice en la paleta; [CUSTOM_ACCENT] = color propio ([customHue]). */
    val accent: Int = 1,
    val customHue: Float = 200f,
    /** Material You: tomar los colores del fondo de pantalla (Android 12+). */
    val dynamicColor: Boolean = false,

    // ---- Gestos ----
    val minFingers: Int = 3,
    /** Largo mínimo de los deslizamientos (multiplicador). */
    val swipeSize: Float = 1f,
    /** Si una diagonal no tiene acción, usar la de la dirección recta más cercana. */
    val diagonalFallback: Boolean = true,
    val pauseOnKeyboard: Boolean = true,
    val activeOnLockScreen: Boolean = false,
    /** Ruta elegida a mano (/dev/input/eventN); vacía = detectar sola. */
    val touchDevice: String = "",

    // ---- Aviso ----
    /** 0 = sin vibración, 100 = fuerte. */
    val vibration: Int = 50,
    val showToast: Boolean = true,

    // ---- Servicio ----
    /** Si HyperOS apaga el servicio, volver a prenderlo con root/Shizuku. */
    val keepAlive: Boolean = true,

    // ---- Backup y actualizaciones ----
    val autoBackup: Boolean = true,
    val checkUpdates: Boolean = true,
    /** Con root o Shizuku, instalar las betas nuevas sin preguntar. */
    val autoInstall: Boolean = true,
    val lastUpdateCheck: Long = 0,
    val latestBeta: Int = 0,
) {
    companion object {
        const val CUSTOM_ACCENT = 99
    }
}

@Serializable
data class Config(
    val version: Int = 1,
    val settings: AppSettings = AppSettings(),
    /** Clave: "dedos:TIPO" (por ejemplo "3:DOWN"). */
    val gestures: Map<String, ActionSpec> = Defaults.gestures,
)

object Defaults {
    private fun a(t: ActionType) = ActionSpec(t.name)

    val gestures: Map<String, ActionSpec> = mapOf(
        Gesture.key(3, Kind.DOWN) to a(ActionType.NOTIFICATIONS),
        Gesture.key(3, Kind.UP) to a(ActionType.RECENTS),
        Gesture.key(3, Kind.LEFT) to a(ActionType.BACK),
        Gesture.key(3, Kind.RIGHT) to a(ActionType.PREVIOUS_APP),
        Gesture.key(3, Kind.PINCH_IN) to a(ActionType.HOME),
        Gesture.key(4, Kind.DOWN) to a(ActionType.QUICK_SETTINGS),
        Gesture.key(4, Kind.UP) to a(ActionType.SCREENSHOT),
        Gesture.key(4, Kind.TAP) to a(ActionType.FLASHLIGHT),
        Gesture.key(4, Kind.PINCH_IN) to a(ActionType.LOCK_SCREEN),
        Gesture.key(4, Kind.LONG_PRESS) to a(ActionType.PAUSE_GESTURES),
    )
}
