package app.gestuberns.engine

/** Rango de coordenadas crudas del panel táctil (lo que informa `getevent -p`). */
data class TouchRange(val minX: Int, val maxX: Int, val minY: Int, val maxY: Int) {
    private val w get() = (maxX - minX).coerceAtLeast(1)
    private val h get() = (maxY - minY).coerceAtLeast(1)

    /** Alto / ancho del panel en su orientación natural (un celular parado da ~2.2). */
    val aspect: Float get() = h.toFloat() / w

    fun nx(raw: Int): Float = ((raw - minX).toFloat() / w).coerceIn(0f, 1f)
    fun ny(raw: Int): Float = ((raw - minY).toFloat() / h).coerceIn(0f, 1f)
}

data class TouchDevice(
    val path: String,
    val name: String,
    val range: TouchRange,
    val direct: Boolean,
)

/**
 * Traduce los eventos crudos del kernel (struct input_event) a "cuadros":
 * la lista de dedos apoyados en cada instante, con su posición normalizada (0..1).
 *
 * Soporta el protocolo multitáctil B (ranuras + tracking id, el de todos los celulares modernos)
 * y el A (contactos anónimos separados por SYN_MT_REPORT, el de los muy viejos).
 */
class EvdevParser(
    private val range: TouchRange,
    private val onFrame: (Map<Int, Pt>) -> Unit,
) {
    companion object {
        const val EV_SYN = 0
        const val EV_ABS = 3
        const val SYN_REPORT = 0
        const val SYN_MT_REPORT = 2
        const val SYN_DROPPED = 3
        const val ABS_MT_SLOT = 0x2f
        const val ABS_MT_POSITION_X = 0x35
        const val ABS_MT_POSITION_Y = 0x36
        const val ABS_MT_TRACKING_ID = 0x39
        const val MAX_SLOTS = 20
    }

    // Protocolo B
    private val ids = IntArray(MAX_SLOTS) { -1 }
    private val xs = IntArray(MAX_SLOTS)
    private val ys = IntArray(MAX_SLOTS)
    private var slot = 0

    // Protocolo A
    private var protocolA = false
    private var aX = Int.MIN_VALUE
    private var aY = Int.MIN_VALUE
    private val aContacts = ArrayList<Pt>()

    private var dropping = false

    fun feed(type: Int, code: Int, value: Int) {
        when (type) {
            EV_ABS -> onAbs(code, value)
            EV_SYN -> when (code) {
                SYN_REPORT -> onReport()
                SYN_MT_REPORT -> {
                    protocolA = true
                    if (aX != Int.MIN_VALUE && aY != Int.MIN_VALUE) {
                        aContacts += Pt(range.nx(aX), range.ny(aY))
                    }
                    aX = Int.MIN_VALUE; aY = Int.MIN_VALUE
                }
                SYN_DROPPED -> dropping = true
            }
        }
    }

    private fun onAbs(code: Int, value: Int) {
        when (code) {
            ABS_MT_SLOT -> slot = value.coerceIn(0, MAX_SLOTS - 1)
            ABS_MT_TRACKING_ID -> ids[slot] = if (value < 0) -1 else value
            ABS_MT_POSITION_X -> { xs[slot] = value; aX = value }
            ABS_MT_POSITION_Y -> { ys[slot] = value; aY = value }
        }
    }

    private fun onReport() {
        if (dropping) {
            // Se perdieron eventos: arrancamos de cero y cerramos cualquier gesto a medias.
            dropping = false
            ids.fill(-1)
            aContacts.clear()
            onFrame(emptyMap())
            return
        }
        if (protocolA) {
            val m = HashMap<Int, Pt>(aContacts.size)
            aContacts.forEachIndexed { i, p -> m[i] = p }
            aContacts.clear()
            onFrame(m)
            return
        }
        val m = HashMap<Int, Pt>()
        for (i in 0 until MAX_SLOTS) {
            val id = ids[i]
            if (id >= 0) m[id] = Pt(range.nx(xs[i]), range.ny(ys[i]))
        }
        onFrame(m)
    }
}

/** Busca la pantalla táctil en la salida de `getevent -pl`. */
object DeviceProbe {
    private val addRe = Regex("""^add device \d+:\s*(\S+)""")
    private val nameRe = Regex("""^\s*name:\s*"(.*)"""")
    private val absRe = Regex("""(ABS_MT_POSITION_[XY])\s*:\s*value\s*-?\d+,\s*min\s*(-?\d+),\s*max\s*(-?\d+)""")
    private val touchWords = listOf("touch", "_ts", "-ts", "ts_", "fts", "goodix", "synaptics", "focal", "nvt", "himax", "sec_", "xiaomi")

    fun parse(output: String): List<TouchDevice> {
        val out = ArrayList<TouchDevice>()
        var path: String? = null
        var name = ""
        var minX = 0; var maxX = -1; var minY = 0; var maxY = -1
        var direct = false

        fun flush() {
            val p = path
            if (p != null && maxX > minX && maxY > minY) {
                out += TouchDevice(p, name, TouchRange(minX, maxX, minY, maxY), direct)
            }
            path = null; name = ""; minX = 0; maxX = -1; minY = 0; maxY = -1; direct = false
        }

        for (line in output.lineSequence()) {
            addRe.find(line)?.let { flush(); path = it.groupValues[1]; return@let }
            nameRe.find(line)?.let { name = it.groupValues[1] }
            absRe.find(line)?.let {
                val min = it.groupValues[2].toInt()
                val max = it.groupValues[3].toInt()
                if (it.groupValues[1].endsWith("X")) { minX = min; maxX = max } else { minY = min; maxY = max }
            }
            if (line.contains("INPUT_PROP_DIRECT")) direct = true
        }
        flush()
        return out
    }

    /** La más probable: pantalla "directa" (no touchpad) y con nombre de táctil. */
    fun pick(devices: List<TouchDevice>, preferredPath: String = ""): TouchDevice? {
        if (preferredPath.isNotBlank()) devices.firstOrNull { it.path == preferredPath }?.let { return it }
        return devices.maxByOrNull { d ->
            var score = 0
            if (d.direct) score += 2
            val n = d.name.lowercase()
            if (touchWords.any { n.contains(it) }) score += 1
            score
        }
    }
}
