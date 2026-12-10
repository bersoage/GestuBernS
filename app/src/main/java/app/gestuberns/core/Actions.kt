package app.gestuberns.core

import app.gestuberns.t

import app.gestuberns.R

/** Qué dato extra necesita una acción. */
enum class ArgKind { NONE, APP, COMMAND, TASKER, KEYCODE, LAUNCHPAD, SHORTCUT, URL, SEARCH, QGROUP }

/**
 * Todas las acciones que se le pueden asignar a un gesto.
 * [shell] = necesita root o Shizuku para funcionar.
 */
enum class ActionType(
    @androidx.annotation.StringRes private val labelId: Int,
    @androidx.annotation.StringRes private val groupId: Int,
    val shell: Boolean = false,
    val arg: ArgKind = ArgKind.NONE,
) {
    NONE(R.string.act_none, 0),

    BACK(R.string.act_back, R.string.grp_system),
    HOME(R.string.act_home, R.string.grp_system),
    RECENTS(R.string.act_recents, R.string.grp_system),
    NOTIFICATIONS(R.string.act_notifications, R.string.grp_system),
    QUICK_SETTINGS(R.string.act_quick_settings, R.string.grp_system),
    SCREENSHOT(R.string.act_screenshot, R.string.grp_system),
    LOCK_SCREEN(R.string.act_lock, R.string.grp_system),
    POWER_DIALOG(R.string.act_power, R.string.grp_system),
    SPLIT_SCREEN(R.string.act_split, R.string.grp_system),

    LAUNCH_APP(R.string.act_launch_app, R.string.grp_apps, arg = ArgKind.APP),
    PREVIOUS_APP(R.string.act_previous_app, R.string.grp_apps),
    KILL_APP(R.string.act_kill_app, R.string.grp_apps, shell = true),

    PLAY_PAUSE(R.string.act_play_pause, R.string.grp_media),
    NEXT_TRACK(R.string.act_next, R.string.grp_media),
    PREV_TRACK(R.string.act_prev, R.string.grp_media),
    VOLUME_UP(R.string.act_vol_up, R.string.grp_media),
    VOLUME_DOWN(R.string.act_vol_down, R.string.grp_media),
    VOLUME_PANEL(R.string.act_vol_panel, R.string.grp_media),

    FLASHLIGHT(R.string.act_flashlight, R.string.grp_toggles),
    WIFI(R.string.act_wifi, R.string.grp_toggles, shell = true),
    BLUETOOTH(R.string.act_bt, R.string.grp_toggles, shell = true),
    MOBILE_DATA(R.string.act_data, R.string.grp_toggles, shell = true),
    AUTO_ROTATE(R.string.auto_rotate, R.string.grp_toggles, shell = true),
    DND(R.string.act_dnd, R.string.grp_toggles, shell = true),

    KEYEVENT(R.string.act_keyevent, R.string.advanced, shell = true, arg = ArgKind.KEYCODE),
    SHELL(R.string.act_shell, R.string.advanced, shell = true, arg = ArgKind.COMMAND),
    TASKER(R.string.act_tasker, R.string.advanced, arg = ArgKind.TASKER),

    OPEN_URL(R.string.act_url, R.string.grp_browser, arg = ArgKind.URL),
    WEB_SEARCH(R.string.act_search, R.string.grp_browser, arg = ArgKind.SEARCH),

    LAUNCHPAD(R.string.act_launchpad, R.string.grp_launchpad, arg = ArgKind.LAUNCHPAD),
    SHORTCUT(R.string.act_shortcut, R.string.grp_launchpad, arg = ArgKind.SHORTCUT),
    QAPP_GROUP(R.string.act_qapp, R.string.grp_launchpad, arg = ArgKind.QGROUP),

    PAUSE_GESTURES(R.string.act_pause, R.string.grp_g2b),
    OPEN_GESTUBERNS(R.string.act_open_g2b, R.string.grp_g2b);

    val label: String get() = t(labelId)
    val group: String get() = if (groupId == 0) "—" else t(groupId)

    companion object {
        fun of(name: String): ActionType = entries.firstOrNull { it.name == name } ?: NONE
        val groups: List<String> get() = entries.map { it.group }.distinct().filter { it != "—" }
    }
}

/** Texto para mostrar una acción asignada. */
fun ActionSpec.describe(): String {
    val t = ActionType.of(type)
    return when (t.arg) {
        ArgKind.NONE -> t.label
        ArgKind.APP -> t(R.string.open_named, label.ifBlank { arg })
        ArgKind.COMMAND -> t(R.string.shell_named, label.ifBlank { arg })
        ArgKind.TASKER -> t(R.string.tasker_named, arg)
        ArgKind.KEYCODE -> t(R.string.key_named, label.ifBlank { arg })
        ArgKind.LAUNCHPAD -> label.ifBlank { "Launchpad" }
        ArgKind.SHORTCUT -> label.ifBlank { t(R.string.shortcut) }
        ArgKind.URL -> label.ifBlank { arg }
        ArgKind.SEARCH -> if (arg.isBlank()) t(R.string.web_search) else t(R.string.search_named, arg)
        ArgKind.QGROUP -> label.ifBlank { t(R.string.qapp_group) }
    }
}
