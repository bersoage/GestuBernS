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
            runCatching { _config.value = json.decodeFromString(Config.serializer(), f.readText()).migrated() }
        }
    }

    fun update(backup: Boolean = true, change: (Config) -> Config) {
        val n = _config.updateAndGet(change)
        save(n)
        if (backup && n.settings.autoBackup) scheduleBackup()
    }

    fun updateSettings(backup: Boolean = true, change: (AppSettings) -> AppSettings) =
        update(backup) { it.copy(settings = change(it.settings)) }

    /** Guarda un gesto. Si ya había uno con los mismos dedos y movimiento (o es el que se está editando, [replacing]), lo reemplaza. */
    fun saveGesture(def: GestureDef, replacing: String? = null) = update { c ->
        val list = c.items.toMutableList()
        val at = list.indexOfFirst { it.key == (replacing ?: def.key) }
        list.removeAll { it.key == def.key || it.key == replacing }
        if (at >= 0) list.add(at.coerceAtMost(list.size), def) else list.add(def)
        c.copy(items = list)
    }

    fun deleteGesture(key: String) = update { c -> c.copy(items = c.items.filterNot { it.key == key }) }

    fun setGestureEnabled(key: String, enabled: Boolean) = update { c ->
        c.copy(items = c.items.map { if (it.key == key) it.copy(enabled = enabled) else it })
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

    fun exportJson(): String = json.encodeToString(Config.serializer(), _config.value)

    /** Carga una configuración exportada. Los datos de esta instalación (última beta vista) se conservan. */
    fun importJson(text: String): Boolean = runCatching {
        val c = json.decodeFromString(Config.serializer(), text).migrated()
        val keep = _config.value.settings
        update { c.copy(settings = c.settings.copy(lastUpdateCheck = keep.lastUpdateCheck, latestBeta = keep.latestBeta, paused = false)) }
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
