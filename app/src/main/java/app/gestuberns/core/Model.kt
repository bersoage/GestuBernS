package app.gestuberns.core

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

/** Un gesto creado por el usuario: cuántos dedos, qué movimiento y qué acción. */
@Serializable
data class GestureDef(
    val fingers: Int,
    /** Nombre de [Kind]. */
    val kind: String,
    val action: ActionSpec,
    val enabled: Boolean = true,
) {
    val key: String get() = "$fingers:$kind"
    val kindOrNull: Kind? get() = runCatching { Kind.valueOf(kind) }.getOrNull()
}

@Serializable
data class Config(
    val version: Int = 2,
    val settings: AppSettings = AppSettings(),
    /** Los gestos del usuario, en el orden en que los creó. */
    val items: List<GestureDef> = Defaults.items,
    /** Formato viejo (beta 1): "dedos:TIPO" → acción. Se migra a [items] al cargar. */
    val gestures: Map<String, ActionSpec> = emptyMap(),
) {
    /** Gestos activos, por clave "dedos:TIPO". */
    fun activeMap(): Map<String, ActionSpec> = items.filter { it.enabled }.associate { it.key to it.action }

    fun migrated(): Config =
        if (version < 2 && gestures.isNotEmpty()) copy(
            version = 2,
            items = gestures.mapNotNull { (k, a) ->
                val f = k.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
                GestureDef(f, k.substringAfter(':'), a)
            },
            gestures = emptyMap(),
        ) else copy(version = 2, gestures = emptyMap())
}

object Defaults {
    private fun a(t: ActionType) = ActionSpec(t.name)

    private fun g(f: Int, k: Kind, t: ActionType) = GestureDef(f, k.name, a(t))

    val items: List<GestureDef> = listOf(
        g(3, Kind.UP, ActionType.RECENTS),
        g(3, Kind.LEFT, ActionType.BACK),
        g(3, Kind.RIGHT, ActionType.PREVIOUS_APP),
        g(3, Kind.PINCH_IN, ActionType.HOME),
        g(4, Kind.DOWN, ActionType.QUICK_SETTINGS),
        g(4, Kind.TAP, ActionType.FLASHLIGHT),
        g(4, Kind.LONG_PRESS, ActionType.PAUSE_GESTURES),
    )
}
