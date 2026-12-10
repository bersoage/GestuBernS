package app.gestuberns.core

import app.gestuberns.t

import app.gestuberns.R

import android.content.pm.PackageManager
import android.os.SystemClock
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Con qué permisos corre el motor: root, Shizuku (usuario "shell" de ADB) o ninguno. */
enum class Mode(private val raw: String) {
    ROOT("Root"), SHIZUKU("Shizuku"), NONE("");
    val label: String get() = if (this == NONE) t(R.string.mode_none) else raw
}

/** Lo que eligió el usuario. */
enum class ModePref(val label: String) { AUTO(t(R.string.automatic)), ROOT("Root"), SHIZUKU("Shizuku") }

data class ShellResult(val ok: Boolean, val output: String)

/**
 * Ejecuta comandos con root o con Shizuku.
 *
 * Para las acciones mantiene UNA shell abierta y le va pasando comandos: así Magisk no muestra
 * el cartelito de "permiso concedido" cada vez que hacés un gesto.
 */
object Shell {

    // ---------- Detección ----------

    @Volatile private var rootChecked = 0L
    @Volatile private var rootOk = false

    /** ¿Hay root? Se recuerda un rato para no llamar a `su` a cada rato. */
    fun hasRoot(force: Boolean = false): Boolean {
        val now = SystemClock.elapsedRealtime()
        val ttl = if (rootOk) 10 * 60_000L else 30_000L
        if (!force && rootChecked != 0L && now - rootChecked < ttl) return rootOk
        rootOk = runCatching {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val finished = p.waitFor(12, TimeUnit.SECONDS)
            if (!finished) { p.destroy(); return@runCatching false }
            p.inputStream.bufferedReader().readText().contains("uid=0")
        }.getOrDefault(false)
        rootChecked = now
        return rootOk
    }

    fun shizukuRunning(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun shizukuGranted(): Boolean = runCatching {
        Shizuku.pingBinder() && !Shizuku.isPreV11() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun requestShizukuPermission(code: Int = 7) {
        runCatching { if (Shizuku.pingBinder()) Shizuku.requestPermission(code) }
    }

    fun pref(): ModePref = runCatching { ModePref.valueOf(Repo.settings.mode) }.getOrDefault(ModePref.AUTO)

    /** Bloquea (puede tardar si Magisk está preguntando): llamar fuera del hilo principal. */
    fun detect(pref: ModePref = pref(), forceRoot: Boolean = false): Mode = when (pref) {
        ModePref.ROOT -> if (hasRoot(forceRoot)) Mode.ROOT else Mode.NONE
        ModePref.SHIZUKU -> if (shizukuGranted()) Mode.SHIZUKU else Mode.NONE
        ModePref.AUTO -> when {
            hasRoot(forceRoot) -> Mode.ROOT
            shizukuGranted() -> Mode.SHIZUKU
            else -> Mode.NONE
        }
    }

    // ---------- Procesos ----------

    /** Arranca [command] con los permisos de [mode] y devuelve el proceso (para leer su salida en vivo). */
    fun process(mode: Mode, command: String): Process = when (mode) {
        Mode.ROOT -> Runtime.getRuntime().exec(arrayOf("su", "-c", command))
        Mode.SHIZUKU -> shizukuProcess(arrayOf("sh", "-c", command))
        Mode.NONE -> throw IllegalStateException(t(R.string.no_root_shizuku))
    }

    /** Shizuku.newProcess es privado desde la API 13: se llama por reflexión. */
    private fun shizukuProcess(cmd: Array<String>): Process {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        m.isAccessible = true
        return m.invoke(null, cmd, null, null) as Process
    }

    // ---------- Shell persistente ----------

    private class Session(val mode: Mode, val proc: Process) {
        val writer: BufferedWriter = proc.outputStream.bufferedWriter()
        val reader: BufferedReader = proc.inputStream.bufferedReader()
        fun alive(): Boolean = runCatching { proc.exitValue(); false }.getOrDefault(true)
    }

    private var session: Session? = null
    private var counter = 0
    private val readerPool = Executors.newCachedThreadPool()

    private fun openSession(mode: Mode): Session {
        val p = when (mode) {
            Mode.ROOT -> Runtime.getRuntime().exec(arrayOf("su"))
            Mode.SHIZUKU -> shizukuProcess(arrayOf("sh"))
            Mode.NONE -> throw IllegalStateException(t(R.string.no_root_shizuku))
        }
        return Session(mode, p)
    }

    /** Ejecuta [command] (una línea de shell) y devuelve su salida. Bloquea: llamar fuera del hilo principal. */
    @Synchronized
    fun run(mode: Mode, command: String, timeoutMs: Long = 20_000): ShellResult {
        if (mode == Mode.NONE) return ShellResult(false, t(R.string.no_root_shizuku))
        val s = session?.takeIf { it.mode == mode && it.alive() } ?: runCatching {
            session?.proc?.destroy()
            openSession(mode).also { session = it }
        }.getOrElse { return ShellResult(false, it.message ?: t(R.string.shell_open_failed)) }

        val n = ++counter
        val mark = "__GB_${n}_"
        val task = readerPool.submit<ShellResult> {
            val out = StringBuilder()
            var result: ShellResult? = null
            while (result == null) {
                val line = s.reader.readLine()
                if (line == null) {
                    result = ShellResult(false, out.toString())
                } else {
                    val i = line.indexOf(mark)
                    if (i >= 0) {
                        out.append(line, 0, i)
                        val code = line.substring(i + mark.length).trim().toIntOrNull() ?: 1
                        result = ShellResult(code == 0, out.toString().trimEnd())
                    } else {
                        out.append(line).append('\n')
                    }
                }
            }
            result!!
        }
        return try {
            s.writer.write("( $command ) </dev/null 2>&1; echo \"$mark\$?\"\n")
            s.writer.flush()
            task.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            task.cancel(true); s.proc.destroy(); session = null
            ShellResult(false, t(R.string.timed_out))
        } catch (e: Exception) {
            task.cancel(true); s.proc.destroy(); session = null
            ShellResult(false, e.message ?: "error")
        }
    }

    /** Igual que [run] pero averigua el modo solo. */
    fun run(command: String): ShellResult = run(detect(), command)

    /**
     * Ejecuta [command] pasándole [input] por la entrada estándar (por ejemplo, un APK a `pm install -S`).
     * Con Shizuku el comando corre como «shell», que no puede leer los archivos privados de la app: por eso va por stdin.
     */
    fun runWithInput(mode: Mode, command: String, input: File): ShellResult = runCatching {
        val p = process(mode, command)
        p.outputStream.use { o -> input.inputStream().use { it.copyTo(o) } }
        val out = p.inputStream.bufferedReader().readText() + p.errorStream.bufferedReader().readText()
        p.waitFor(120, TimeUnit.SECONDS)
        ShellResult(p.exitValue() == 0, out)
    }.getOrElse { ShellResult(false, it.message ?: "error") }

    /** Pone el texto entre comillas simples para la shell. */
    fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"
}
