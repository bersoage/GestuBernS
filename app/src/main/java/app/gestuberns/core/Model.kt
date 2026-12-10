package app.gestuberns.core

import app.gestuberns.t

import app.gestuberns.R

import app.gestuberns.engine.Kind
import kotlinx.serialization.Serializable

/** Una acción asignada a un gesto. [arg] depende del tipo (paquete de la app, comando, tarea de Tasker…). */
@Serializable
data class ActionSpec(
    val type: String = "NONE",
    val arg: String = "",
    /** Texto para mostrar (por ejemplo, el nombre de la app), así no hay que buscarlo cada vez. */
    val label: String = "",
    /** Ícono guardado (PNG en la carpeta de la app), por ejemplo el de un acceso directo. */
    val icon: String = "",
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
    val darkStyle: String = "GLASS",
    /** Índice en la paleta; [CUSTOM_ACCENT] = color propio ([customHue]). 8 = amarillo del logo. */
    val accent: Int = 8,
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
    val vibration: Int = 70,
    val showToast: Boolean = true,

    // ---- Servicio ----
    /** AUTO, NO_A11Y (servicio en primer plano, como GMD) o A11Y (servicio de accesibilidad). */
    val serviceMode: String = "AUTO",
    /** Pintar las tiras de borde (modo sin root) para verlas. */
    val showStrips: Boolean = false,
    /** Si HyperOS apaga el servicio, volver a prenderlo con root/Shizuku. */
    val keepAlive: Boolean = true,
    /** Ocultar la tarjeta "Mejor con Q'app". */
    val hidePartner: Boolean = false,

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

/** Dónde funciona un gesto. */
enum class Place(@androidx.annotation.StringRes private val labelId: Int) {
    HOME(R.string.place_home),
    APPS(R.string.place_apps),
    NOTIFICATIONS(R.string.place_notif),
    LOCK(R.string.place_lock);

    val label: String get() = t(labelId)
}

/** Zona de la pantalla donde tiene que arrancar el gesto. */
enum class Area(@androidx.annotation.StringRes private val labelId: Int) {
    ANYWHERE(R.string.area_anywhere),
    LEFT_EDGE(R.string.area_left),
    RIGHT_EDGE(R.string.area_right),
    TOP_EDGE(R.string.area_top),
    BOTTOM_EDGE(R.string.area_bottom),
    TOP_HALF(R.string.area_top_half),
    BOTTOM_HALF(R.string.area_bottom_half),
    LEFT_HALF(R.string.area_left_half),
    RIGHT_HALF(R.string.area_right_half);

    val label: String get() = t(labelId)

    val isEdge get() = this == LEFT_EDGE || this == RIGHT_EDGE || this == TOP_EDGE || this == BOTTOM_EDGE

    /** [x], [y]: punto de inicio en la pantalla (0..1). */
    fun contains(x: Float, y: Float): Boolean = when (this) {
        ANYWHERE -> true
        LEFT_EDGE -> x <= 0.07f
        RIGHT_EDGE -> x >= 0.93f
        TOP_EDGE -> y <= 0.05f
        BOTTOM_EDGE -> y >= 0.95f
        TOP_HALF -> y < 0.5f
        BOTTOM_HALF -> y >= 0.5f
        LEFT_HALF -> x < 0.5f
        RIGHT_HALF -> x >= 0.5f
    }

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: ANYWHERE
    }
}

private fun newId() = java.util.UUID.randomUUID().toString().take(12)

/** Un gesto creado por el usuario, con todas sus opciones (como en "Editar gesto" de GMD). */
@Serializable
data class GestureDef(
    val id: String = newId(),
    val enabled: Boolean = true,
    val fingers: Int = 3,
    /** Nombre de [Kind]; vacío = todavía no se eligió el movimiento. */
    val kind: String = "",
    val action: ActionSpec = ActionSpec(),
    /** Acción distinta según la app abierta (paquete → acción). Tipo NONE = el gesto no hace nada en esa app. */
    val perApp: Map<String, ActionSpec> = emptyMap(),
    /** Nombres de [Place]. */
    val worksIn: Set<String> = setOf(Place.HOME.name, Place.APPS.name, Place.NOTIFICATIONS.name),
    /** Nombre de [Area]. */
    val area: String = Area.ANYWHERE.name,
    /** Funciona también con el teclado abierto. */
    val withKeyboard: Boolean = false,
    /** Ejecutar apenas se reconoce, sin esperar a que se levanten los dedos. */
    val immediate: Boolean = false,
    /** Funciona aunque los gestos estén en pausa. */
    val ignorePause: Boolean = false,
    /** Vibrar y mostrar el cartel al ejecutarlo. */
    val feedback: Boolean = true,
) {
    val kindOrNull: Kind? get() = runCatching { Kind.valueOf(kind) }.getOrNull()
    val areaEnum: Area get() = Area.of(area)
    fun places(): List<Place> = Place.entries.filter { it.name in worksIn }

    /** "3: Arriba" (como en la lista de GMD). */
    fun shortLabel(): String {
        val k = kindOrNull?.label ?: t(R.string.no_movement)
        val a = areaEnum.takeIf { it != Area.ANYWHERE }?.let { " · ${it.label.lowercase()}" } ?: ""
        return "$fingers: $k$a"
    }
}

@Serializable
data class Config(
    val version: Int = 5,
    val settings: AppSettings = AppSettings(),
    /** Los gestos del usuario, en el orden en que los creó. */
    val items: List<GestureDef> = Defaults.items,
    /** Formato viejo (beta 1): "dedos:TIPO" → acción. Se migra a [items] al cargar. */
    val gestures: Map<String, ActionSpec> = emptyMap(),
    /** Launchpads flotantes. */
    val launchpads: List<Launchpad> = listOf(Launchpad(id = "lp1", name = "Launchpad 1")),
    /** Carpetas: se pueden usar en varios launchpads. */
    val folders: List<Folder> = emptyList(),
    /** Grupos importados de Q'App (la app hermana que congela apps). */
    val qappGroups: List<QGroup> = emptyList(),
    val qappSyncedAt: Long = 0,
    /** Solo en backups/importaciones: íconos (nombre de archivo → PNG en base64). */
    val embeddedIcons: Map<String, String> = emptyMap(),
) {
    fun launchpad(id: String): Launchpad? = launchpads.firstOrNull { it.id == id }
    fun folder(id: String): Folder? = folders.firstOrNull { it.id == id }

    fun migrated(): Config {
        var c = if (version < 2 && gestures.isNotEmpty()) copy(
            items = gestures.mapNotNull { (k, a) ->
                val f = k.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
                GestureDef(fingers = f, kind = k.substringAfter(':'), action = a)
            },
        ) else this
        // Versión 4 (vidrio ahumado): quien tenía los colores de fábrica pasa al diseño nuevo.
        // Lo que alguien eligió a mano no se toca.
        if (version < 4) {
            val st = c.settings
            c = c.copy(
                settings = st.copy(
                    darkStyle = if (st.darkStyle == "NAVY") "GLASS" else st.darkStyle,
                    accent = if (st.accent == 1) 8 else st.accent,
                ),
                launchpads = c.launchpads.map { lp ->
                    if (lp.bgColor == 0xFFF2F2F2 && lp.textColor == 0xFF222222) lp.copy(bgColor = Launchpad.GLASS_BG, textColor = Launchpad.GLASS_TEXT) else lp
                },
            )
        }
        // Versión 5 (Q'app pastel): la franja de Q'app de fábrica (azul marino) pasa al lavanda oscuro de la Q'app nueva.
        if (version < 5) c = c.copy(launchpads = c.launchpads.map { lp -> if (lp.qappColor == 0xFF1F4268) lp.copy(qappColor = Launchpad.QAPP_BAND) else lp })
        return c.copy(version = 5, gestures = emptyMap(), qappGroups = Qapp.sorted(c.qappGroups))
    }
}

// ---------------- Launchpad ----------------

object LpKind {
    /** Una acción, app o acceso directo ([LpItem.action]). */
    const val ACTION = "ACTION"
    /** Una carpeta ([LpItem.folderId]). */
    const val FOLDER = "FOLDER"
    /** Corta la grilla y empieza una sección nueva; [LpItem.label] es su título. */
    const val NEWLINE = "NEWLINE"
}

@Serializable
data class LpItem(
    val id: String = newId(),
    val kind: String = LpKind.ACTION,
    val action: ActionSpec = ActionSpec(),
    val folderId: String = "",
    /** Nombre propio (vacío = el de la acción/carpeta). En una "nueva línea", el título de la sección. */
    val label: String = "",
    /** Ícono propio (PNG en la carpeta de la app); vacío = el de siempre. */
    val icon: String = "",
)

@Serializable
data class Folder(
    val id: String = newId(),
    val name: String = t(R.string.folder),
    val items: List<LpItem> = emptyList(),
    val icon: String = "",
)

/** Dónde aparece el launchpad en la pantalla. */
enum class LpPosition(@androidx.annotation.StringRes private val labelId: Int) {
    CENTER(R.string.pos_center), TOP(R.string.pos_top), BOTTOM(R.string.pos_bottom), LEFT(R.string.pos_left), RIGHT(R.string.pos_right),
    TOP_LEFT(R.string.pos_tl), TOP_RIGHT(R.string.pos_tr),
    BOTTOM_LEFT(R.string.pos_bl), BOTTOM_RIGHT(R.string.pos_br);

    val label: String get() = t(labelId)

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: CENTER
    }
}

@Serializable
data class Launchpad(
    val id: String = newId(),
    val name: String = "Launchpad",
    val items: List<LpItem> = emptyList(),
    /** Apps recientes arriba (0 = sin esa fila). */
    val recents: Int = 5,
    val showLabels: Boolean = true,
    val position: String = LpPosition.CENTER.name,
    val columns: Int = 5,
    /** Filas visibles: si hay más, se desplaza. */
    val rows: Int = 5,
    /** Ancho de la ventana, en % del ancho de la pantalla. */
    val widthPct: Int = 90,
    val iconSize: Int = 48,
    val labelSize: Int = 12,
    val spacing: Int = 8,
    val padding: Int = 14,
    val corner: Int = 24,
    /** Color de fondo ARGB (sin la transparencia, que va aparte). */
    val bgColor: Long = GLASS_BG,
    /** Opacidad del fondo, 0..100. */
    val bgOpacity: Int = 88,
    val textColor: Long = GLASS_TEXT,
    val animation: Boolean = true,
    /** Oscurecer lo que queda atrás. */
    val dim: Boolean = true,
    /** Filas de grupos de Q'App abajo de todo (0 = no mostrarlos). */
    val qappRows: Int = 0,
    /** Qué grupos de Q'App mostrar en este launchpad (vacío = todos). */
    val qappGroupIds: List<String> = emptyList(),
    /** Color de la franja de Q'App (ARGB). */
    val qappColor: Long = Launchpad.QAPP_BAND,
) {
    companion object {
        /** Vidrio ahumado: grafito y texto marfil (los de fábrica desde la versión 4). */
        const val GLASS_BG: Long = 0xFF1C1D22
        /** Franja de Q'app de fábrica: el lavanda oscuro de Q'app pastel. */
        const val QAPP_BAND: Long = 0xFF302A3D
        const val GLASS_TEXT: Long = 0xFFF4EFE3
    }
}

/** Un grupo de Q'App (copia: el original lo maneja Q'App). */
@Serializable
data class QGroup(
    val id: String,
    val name: String = "",
    /** Clave del ícono en el catálogo de Q'App, o "app:paquete". */
    val icon: String = "folder",
    /** Índice del color en la paleta de Q'App. */
    val color: Int = 0,
    val packages: List<String> = emptyList(),
)

object Defaults {
    private fun a(t: ActionType) = ActionSpec(t.name)

    private fun g(f: Int, k: Kind, t: ActionType) = GestureDef(fingers = f, kind = k.name, action = a(t))

    val items: List<GestureDef> = listOf(
        g(3, Kind.UP, ActionType.RECENTS),
        g(3, Kind.LEFT, ActionType.BACK),
        g(3, Kind.RIGHT, ActionType.PREVIOUS_APP),
        g(3, Kind.PINCH_IN, ActionType.HOME),
        g(4, Kind.DOWN, ActionType.QUICK_SETTINGS),
        g(4, Kind.TAP, ActionType.FLASHLIGHT),
        g(4, Kind.LONG_PRESS, ActionType.PAUSE_GESTURES).copy(ignorePause = true),
    )
}
