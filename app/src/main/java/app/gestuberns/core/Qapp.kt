package app.gestuberns.core

import android.content.Intent
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Grupos de Q'App: GestuBernS los lee (con root, directo de Q'App; o desde un backup de Q'App)
 * y los muestra en el launchpad. Al tocarlos se abre la ventanita del grupo en Q'App, que es la que
 * descongela y abre las apps. Las dos apps siguen siendo independientes.
 */
object Qapp {
    const val PKG = "app.qarentenapp"
    private const val POPUP = "app.qarentenapp.ui.PopupActivity"

    /** Saca los grupos de un config.json (o un backup) de Q'App. null = no es un archivo de Q'App. */
    fun parseGroups(text: String): List<QGroup>? = runCatching {
        val root = Repo.json.parseToJsonElement(text).jsonObject
        val arr = root["groups"]?.jsonArray ?: return null
        arr.map { e ->
            val o = e.jsonObject
            QGroup(
                id = o["id"]!!.jsonPrimitive.content,
                name = o["name"]?.jsonPrimitive?.content ?: "",
                icon = o["icon"]?.jsonPrimitive?.content ?: "folder",
                color = runCatching { o["color"]!!.jsonPrimitive.int }.getOrDefault(0),
                packages = o["packages"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList(),
            )
        }
    }.getOrNull()

    /** Con root, lee los grupos directo de Q'App. Devuelve los grupos o, si falla, por qué. Bloquea. */
    fun readWithRootDetailed(): Pair<List<QGroup>?, String> {
        val mode = Shell.detect(forceRoot = true)
        if (mode != Mode.ROOT) return null to "GestuBernS no tiene root (modo: ${mode.label}). Sin root, usá un backup de Q'App."
        val path = Shell.run(Mode.ROOT, "pm path $PKG", 8000)
        if (!path.output.contains("package:")) return null to "Q'App ($PKG) no está instalada en este usuario."
        val r = Shell.run(
            Mode.ROOT,
            "f=\$(ls /data/user/0/$PKG/files/config.json /data/data/$PKG/files/config.json 2>/dev/null | head -1); " +
                "[ -n \"\$f\" ] && cat \"\$f\" || echo NOFILE",
            8000,
        )
        if (r.output.trim() == "NOFILE") return null to "Q'App está instalada pero todavía no guardó su configuración (abrila una vez y creá un grupo)."
        val g = parseGroups(r.output) ?: return null to "No entendí la configuración de Q'App: ${r.output.take(80)}"
        return g to ""
    }

    fun readWithRoot(): List<QGroup>? = readWithRootDetailed().first

    /** Guarda los grupos (solo si cambiaron). */
    fun store(groups: List<QGroup>) {
        if (groups == Repo.config.value.qappGroups) return
        Repo.update(backup = false) { it.copy(qappGroups = groups, qappSyncedAt = System.currentTimeMillis()) }
    }

    /** Actualiza con root, en silencio. true si pudo. */
    fun syncWithRoot(): Boolean {
        if (Shell.detect() != Mode.ROOT) return false
        return readWithRoot()?.let { store(it); true } ?: false
    }

    /** La ventanita del grupo en Q'App (la que descongela y abre las apps). */
    fun groupIntent(id: String): Intent = Intent(Intent.ACTION_VIEW)
        .setClassName(PKG, POPUP)
        .putExtra("mode", "group")
        .putExtra("id", id)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    fun groupSpec(g: QGroup) = ActionSpec(ActionType.QAPP_GROUP.name, g.id, g.name)
}
