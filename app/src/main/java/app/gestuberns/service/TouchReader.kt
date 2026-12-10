package app.gestuberns.service

import app.gestuberns.R
import app.gestuberns.t

import android.os.Build
import android.os.SystemClock
import app.gestuberns.core.Mode
import app.gestuberns.core.Repo
import app.gestuberns.core.Shell
import app.gestuberns.engine.DeviceProbe
import app.gestuberns.engine.EvdevParser
import app.gestuberns.engine.Gesture
import app.gestuberns.engine.Recognizer
import app.gestuberns.engine.RecognizerParams
import app.gestuberns.engine.TouchDevice
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Lo que muestra la pantalla de inicio sobre el motor. */
data class EngineStatus(
    val mode: Mode = Mode.NONE,
    val state: String = t(R.string.engine_off),
    val device: String = "",
    val listening: Boolean = false,
    val error: Boolean = false,
)

object Engine {
    val status = MutableStateFlow(EngineStatus())
    val lastGesture = MutableStateFlow("")
    /** Pantallas táctiles encontradas en la última búsqueda (para elegir a mano). */
    val devices = MutableStateFlow<List<TouchDevice>>(emptyList())
}

/**
 * Lee los toques crudos del kernel (/dev/input/eventN) con root o Shizuku, usando el `cat` del propio
 * sistema (de 64 bits: nada de binarios viejos como los de GMD), y se los pasa al reconocedor.
 * Si se corta (se reinició Shizuku, Magisk negó el permiso…), reintenta solo.
 */
class TouchReader(
    private val params: RecognizerParams,
    private val rotation: () -> Int,
    private val onGesture: (Gesture) -> Unit,
    private val scheduleTick: (Long) -> Unit,
) {
    @Volatile private var generation = 0
    @Volatile private var proc: Process? = null
    @Volatile var recognizer: Recognizer? = null
        private set
    @Volatile var running = false
        private set

    @Synchronized
    fun start() {
        if (running) return
        running = true
        val g = ++generation
        Thread({ loop(g) }, "gestu-touch").apply { isDaemon = true; start() }
    }

    @Synchronized
    fun stop() {
        running = false
        generation++
        proc?.destroy()
        proc = null
        recognizer = null
        Engine.status.value = Engine.status.value.copy(state = t(R.string.engine_off), listening = false, error = false)
    }

    fun restart() { stop(); start() }

    private fun alive(g: Int) = running && generation == g

    private fun status(s: EngineStatus) { Engine.status.value = s }

    private fun sleep(ms: Long) = runCatching { Thread.sleep(ms) }

    private fun loop(g: Int) {
        var backoff = 2000L
        while (alive(g)) {
            var mode = Mode.NONE
            try {
                mode = Shell.detect()
                if (mode == Mode.NONE) {
                    status(EngineStatus(mode, t(R.string.engine_no_root), error = true))
                    sleep(5000); continue
                }
                status(EngineStatus(mode, t(R.string.finding_touch)))
                val probe = Shell.run(mode, "getevent -pl", 15_000)
                val devices = DeviceProbe.parse(probe.output)
                Engine.devices.value = devices
                val dev = DeviceProbe.pick(devices, Repo.settings.touchDevice)
                if (dev == null) {
                    status(EngineStatus(mode, t(R.string.touch_not_found), error = true))
                    sleep(10_000); continue
                }
                params.aspect = dev.range.aspect
                val rec = Recognizer(params, rotation, onGesture, scheduleTick)
                recognizer = rec
                val parser = EvdevParser(dev.range) { frame -> rec.onFrame(SystemClock.uptimeMillis(), frame) }

                val p = Shell.process(mode, "exec cat ${dev.path}")
                proc = p
                if (!alive(g)) { p.destroy(); break }
                status(EngineStatus(mode, t(R.string.listening), "${dev.name} · ${dev.path}", listening = true))

                // struct input_event: timeval (16 bytes en 64 bits, 8 en 32) + type u16 + code u16 + value s32
                val size = if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) 24 else 16
                val off = size - 8
                val input = DataInputStream(BufferedInputStream(p.inputStream, size * 128))
                val buf = ByteArray(size)
                val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
                backoff = 2000L
                while (alive(g)) {
                    input.readFully(buf)
                    val type = bb.getShort(off).toInt() and 0xffff
                    val code = bb.getShort(off + 2).toInt() and 0xffff
                    val value = bb.getInt(off + 4)
                    parser.feed(type, code, value)
                }
            } catch (e: InterruptedException) {
                break
            } catch (e: Exception) {
                if (alive(g)) status(EngineStatus(mode, t(R.string.read_cut, e.javaClass.simpleName), error = true))
            } finally {
                if (generation == g) { proc?.destroy(); proc = null; recognizer = null }
            }
            if (alive(g)) { sleep(backoff); backoff = (backoff * 2).coerceAtMost(30_000L) }
        }
    }
}
