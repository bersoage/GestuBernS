package app.gestuberns.core

/** Qué dato extra necesita una acción. */
enum class ArgKind { NONE, APP, COMMAND, TASKER, KEYCODE, LAUNCHPAD, SHORTCUT, URL, SEARCH, QGROUP }

/**
 * Todas las acciones que se le pueden asignar a un gesto.
 * [shell] = necesita root o Shizuku para funcionar.
 */
enum class ActionType(
    val label: String,
    val group: String,
    val shell: Boolean = false,
    val arg: ArgKind = ArgKind.NONE,
) {
    NONE("Nada", "—"),

    BACK("Atrás", "Sistema"),
    HOME("Inicio", "Sistema"),
    RECENTS("Apps recientes", "Sistema"),
    NOTIFICATIONS("Notificaciones", "Sistema"),
    QUICK_SETTINGS("Ajustes rápidos", "Sistema"),
    SCREENSHOT("Captura de pantalla", "Sistema"),
    LOCK_SCREEN("Bloquear / apagar pantalla", "Sistema"),
    POWER_DIALOG("Menú de apagado", "Sistema"),
    SPLIT_SCREEN("Pantalla dividida", "Sistema"),

    LAUNCH_APP("Abrir app…", "Apps", arg = ArgKind.APP),
    PREVIOUS_APP("App anterior", "Apps"),
    KILL_APP("Cerrar la app actual", "Apps", shell = true),

    PLAY_PAUSE("Reproducir / pausar", "Multimedia"),
    NEXT_TRACK("Tema siguiente", "Multimedia"),
    PREV_TRACK("Tema anterior", "Multimedia"),
    VOLUME_UP("Subir volumen", "Multimedia"),
    VOLUME_DOWN("Bajar volumen", "Multimedia"),
    VOLUME_PANEL("Mostrar volumen", "Multimedia"),

    FLASHLIGHT("Linterna", "Interruptores"),
    WIFI("WiFi", "Interruptores", shell = true),
    BLUETOOTH("Bluetooth", "Interruptores", shell = true),
    MOBILE_DATA("Datos móviles", "Interruptores", shell = true),
    AUTO_ROTATE("Rotación automática", "Interruptores", shell = true),
    DND("No molestar", "Interruptores", shell = true),

    KEYEVENT("Simular tecla…", "Avanzado", shell = true, arg = ArgKind.KEYCODE),
    SHELL("Comando de shell…", "Avanzado", shell = true, arg = ArgKind.COMMAND),
    TASKER("Tarea de Tasker…", "Avanzado", arg = ArgKind.TASKER),

    OPEN_URL("Abrir página web…", "Navegador", arg = ArgKind.URL),
    WEB_SEARCH("Buscar en la web…", "Navegador", arg = ArgKind.SEARCH),

    LAUNCHPAD("Abrir launchpad…", "Launchpad", arg = ArgKind.LAUNCHPAD),
    SHORTCUT("Acceso directo…", "Launchpad", arg = ArgKind.SHORTCUT),
    QAPP_GROUP("Grupo de Q'App…", "Launchpad", arg = ArgKind.QGROUP),

    PAUSE_GESTURES("Pausar / reanudar gestos", "GestuBernS"),
    OPEN_GESTUBERNS("Abrir GestuBernS", "GestuBernS");

    companion object {
        fun of(name: String): ActionType = entries.firstOrNull { it.name == name } ?: NONE
        val groups: List<String> = entries.map { it.group }.distinct().filter { it != "—" }
    }
}

/** Texto para mostrar una acción asignada. */
fun ActionSpec.describe(): String {
    val t = ActionType.of(type)
    return when (t.arg) {
        ArgKind.NONE -> t.label
        ArgKind.APP -> "Abrir ${label.ifBlank { arg }}"
        ArgKind.COMMAND -> "Shell: ${label.ifBlank { arg }}"
        ArgKind.TASKER -> "Tasker: $arg"
        ArgKind.KEYCODE -> "Tecla ${label.ifBlank { arg }}"
        ArgKind.LAUNCHPAD -> label.ifBlank { "Launchpad" }
        ArgKind.SHORTCUT -> label.ifBlank { "Acceso directo" }
        ArgKind.URL -> label.ifBlank { arg }
        ArgKind.SEARCH -> if (arg.isBlank()) "Buscar en la web" else "Buscar: $arg"
        ArgKind.QGROUP -> label.ifBlank { "Grupo de Q'App" }
    }
}
