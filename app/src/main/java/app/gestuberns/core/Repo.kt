package app.gestuberns.core

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

/**
 * La configuración de GestuBernS: se guarda en `config.json` (que Android respalda en la cuenta de Google)
 * y, si está activado, también en Descargas/GestuBernS para sobrevivir a un formateo.
 */
object Repo {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    private lateinit var app: Context
    private val _config = MutableStateFlow(Config())
    val config: StateFlow<Config> = _config
    val settings: AppSettings get() = _config.value.settings

    /** true si la app arrancó sin configuración guardada (recién instalada o formateada). */
    var firstRun = false
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var backupJob: Job? = null

    const val BACKUP_NAME = "gestuberns-backup.json"
    val BACKUP_DIR = Environment.DIRECTORY_DOWNLOADS + "/GestuBernS/"

    private val file get() = File(app.filesDir, "config.json")

    @Synchronized
    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        val f = file
        firstRun = !f.exists()
        if (f.exists()) {
            runCatching {
                _config.value = json.decodeFromString(Config.serializer(), f.readText()).migrated()
                save(_config.value)
            }
        }
    }

    fun update(backup: Boolean = true, change: (Config) -> Config) {
        val n = _config.updateAndGet(change)
        save(n)
        if (backup && n.settings.autoBackup) scheduleBackup()
    }

    fun updateSettings(backup: Boolean = true, change: (AppSettings) -> AppSettings) =
        update(backup) { it.copy(settings = change(it.settings)) }

    /** Guarda un gesto nuevo o editado (por [GestureDef.id]). */
    fun saveGesture(def: GestureDef) = update { c ->
        val i = c.items.indexOfFirst { it.id == def.id }
        c.copy(items = if (i >= 0) c.items.toMutableList().also { it[i] = def } else c.items + def)
    }

    fun deleteGesture(id: String) = update { c -> c.copy(items = c.items.filterNot { it.id == id }) }

    fun setGestureEnabled(id: String, enabled: Boolean) = update { c ->
        c.copy(items = c.items.map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    // ---------------- Launchpads y carpetas ----------------

    fun saveLaunchpad(lp: Launchpad) = update { c ->
        val i = c.launchpads.indexOfFirst { it.id == lp.id }
        c.copy(launchpads = if (i >= 0) c.launchpads.toMutableList().also { it[i] = lp } else c.launchpads + lp)
    }

    fun deleteLaunchpad(id: String) = update { c -> c.copy(launchpads = c.launchpads.filterNot { it.id == id }) }

    fun saveFolder(f: Folder) = update { c ->
        val i = c.folders.indexOfFirst { it.id == f.id }
        c.copy(folders = if (i >= 0) c.folders.toMutableList().also { it[i] = f } else c.folders + f)
    }

    /** Borra la carpeta y la saca de todos los launchpads. */
    fun deleteFolder(id: String) = update { c ->
        c.copy(
            folders = c.folders.filterNot { it.id == id },
            launchpads = c.launchpads.map { lp -> lp.copy(items = lp.items.filterNot { it.kind == LpKind.FOLDER && it.folderId == id }) },
        )
    }

    @Synchronized
    private fun save(c: Config) {
        runCatching {
            val tmp = File(app.filesDir, "config.json.tmp")
            tmp.writeText(json.encodeToString(Config.serializer(), c))
            tmp.renameTo(file)
        }
    }

    // ---------------- Backup ----------------

    private val iconDir get() = File(app.filesDir, "icons").apply { mkdirs() }

    /** Nombres de los íconos guardados (archivos) que usa la configuración. */
    private fun usedIcons(c: Config): Set<String> {
        val out = HashSet<String>()
        fun spec(a: ActionSpec) { if (a.icon.isNotBlank()) out += a.icon }
        fun item(i: LpItem) { spec(i.action); if (i.icon.isNotBlank()) out += i.icon }
        c.items.forEach { g -> spec(g.action); g.perApp.values.forEach(::spec) }
        c.launchpads.forEach { lp -> lp.items.forEach(::item) }
        c.folders.forEach { f -> if (f.icon.isNotBlank()) out += f.icon; f.items.forEach(::item) }
        return out.filterNot { it.startsWith("res:") }.toSet()
    }

    /** La configuración en JSON, con los íconos adentro (así un backup sobrevive a un formateo completo). */
    fun exportJson(): String {
        val c = _config.value
        val icons = usedIcons(c).mapNotNull { name ->
            val f = File(iconDir, name)
            if (f.exists()) name to android.util.Base64.encodeToString(f.readBytes(), android.util.Base64.NO_WRAP) else null
        }.toMap()
        return json.encodeToString(Config.serializer(), c.copy(embeddedIcons = icons))
    }

    /** Carga una configuración exportada. Los datos de esta instalación (última beta vista) se conservan. */
    fun importJson(text: String): Boolean = runCatching {
        val c = json.decodeFromString(Config.serializer(), text).migrated()
        c.embeddedIcons.forEach { (name, b64) ->
            if (name.contains('/') || name.contains("..")) return@forEach
            runCatching { File(iconDir, name).writeBytes(android.util.Base64.decode(b64, android.util.Base64.DEFAULT)) }
        }
        val keep = _config.value.settings
        update {
            c.copy(
                embeddedIcons = emptyMap(),
                settings = c.settings.copy(lastUpdateCheck = keep.lastUpdateCheck, latestBeta = keep.latestBeta, paused = false),
            )
        }
        true
    }.getOrDefault(false)

    private fun scheduleBackup() {
        backupJob?.cancel()
        backupJob = scope.launch {
            delay(3000)
            writeDownloadsBackup()
        }
    }

    /** Copia en Descargas/GestuBernS/gestuberns-backup.json (no necesita permisos desde Android 10). */
    fun writeDownloadsBackup(): Boolean = runCatching {
        val resolver = app.contentResolver
        val coll = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val existing = resolver.query(
            coll, arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?",
            arrayOf(BACKUP_DIR, BACKUP_NAME), null
        )?.use { if (it.moveToFirst()) ContentUris.withAppendedId(coll, it.getLong(0)) else null }
        val uri = existing ?: resolver.insert(coll, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, BACKUP_NAME)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.RELATIVE_PATH, BACKUP_DIR)
        }) ?: return@runCatching false
        resolver.openOutputStream(uri, "wt")?.use { it.write(exportJson().toByteArray()) } ?: return@runCatching false
        true
    }.getOrDefault(false)
}
