package app.gestuberns.engine

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Ajustes del reconocedor que se pueden cambiar en caliente desde la app. */
class RecognizerParams {
    @Volatile var minFingers = 2
    /** Multiplicador del largo mínimo de un deslizamiento (1 = normal, 2 = hay que deslizar el doble). */
    @Volatile var sizeMul = 1f
    /** Alto / ancho del panel táctil, para medir distancias en las mismas unidades en ambos ejes. */
    @Volatile var aspect = 2.2f
    @Volatile var longPressMs = 600L
}

/**
 * Convierte la secuencia de cuadros (dedos apoyados + posiciones) en gestos.
 *
 * Una "sesión" va desde que se apoya el primer dedo hasta que se levanta el último.
 * La cantidad de dedos del gesto es el máximo que hubo apoyados a la vez; el movimiento se mide
 * desde el momento en que se llegó a ese máximo.
 *
 * Las distancias se miden en fracciones del lado corto del panel (el ancho, con el celular parado).
 * El tiempo lo pone quien llama (ms), así se puede testear sin reloj real.
 */
class Recognizer(
    private val p: RecognizerParams,
    /** Rotación de la pantalla (0..3, como Surface.ROTATION_*), para que "arriba" sea arriba en horizontal. */
    private val rotation: () -> Int,
    private val emit: (Gesture) -> Unit,
    /** Pide que se llame a [tick] dentro de N ms (para detectar "mantener apretado" con los dedos quietos). */
    private val scheduleTick: (Long) -> Unit = {},
) {
    companion object {
        const val SWIPE_MIN = 0.14f
        const val TAP_MAX_MS = 280L
        const val TAP_MAX_MOVE = 0.045f
        const val HOLD_MAX_MOVE = 0.05f
        const val MAX_GESTURE_MS = 2500L
        const val PINCH_IN = 0.68f
        const val PINCH_OUT = 1.45f
        const val ROTATE_MIN_DEG = 40f
        const val CARDINAL_HALF_ANGLE = 27.5f
    }

    private var active = false
    private var t0 = 0L
    private var maxF = 0
    private var maxAt = 0L
    private var count = 0
    private var snap: Map<Int, Pt> = emptyMap()
    private val first = HashMap<Int, Pt>()
    private val last = HashMap<Int, Pt>()
    /** Ya se disparó "mantener apretado": el resto de la sesión no cuenta. */
    private var consumed = false
    private var session = 0
    private var earlyFired = false
    /** Dónde arrancó el gesto (centro de los dedos al apoyarlos), ya pasado a la pantalla. */
    private var startScreen = Pt(0.5f, 0.5f)

    val isActive: Boolean @Synchronized get() = active

    @Synchronized
    fun onFrame(t: Long, raw: Map<Int, Pt>) {
        if (!active) {
            if (raw.isEmpty()) return
            active = true; t0 = t; maxF = 0; consumed = false
            session++; earlyFired = false
            first.clear(); last.clear()
        }
        val aspect = p.aspect
        val contacts = HashMap<Int, Pt>(raw.size)
        for ((id, pt) in raw) contacts[id] = Pt(pt.x, pt.y * aspect)

        for ((id, pt) in contacts) {
            if (!first.containsKey(id)) first[id] = pt
            last[id] = pt
        }
        count = contacts.size
        if (count > maxF) {
            maxF = count; maxAt = t; snap = contacts
            startScreen = toScreenPoint(centroid(snap.keys.map { first.getValue(it) }), aspect)
            if (maxF >= p.minFingers) scheduleTick(p.longPressMs + 20)
        }
        if (count == 0) {
            active = false
            if (!consumed) evaluate(t)?.let(emit)
            return
        }
        checkLongPress(t)
        if (!consumed) checkEarlySwipe(t, contacts)
    }

    private fun toScreenPoint(c: Pt, aspect: Float): Pt {
        val nx = c.x
        val ny = c.y / aspect
        return when (rotation() and 3) {
            1 -> Pt(ny, 1 - nx)
            2 -> Pt(1 - nx, 1 - ny)
            3 -> Pt(1 - ny, nx)
            else -> Pt(nx, ny)
        }
    }

    private fun make(kind: Kind, cardinal: Kind? = null, early: Boolean = false) =
        Gesture(fingers(), kind, cardinal, early, session, startScreen.x, startScreen.y)

    /** Deslizamiento detectado antes de soltar (una sola vez por sesión). */
    private fun checkEarlySwipe(t: Long, now: Map<Int, Pt>) {
        if (earlyFired || maxF < p.minFingers || count != maxF || t - t0 > MAX_GESTURE_MS) return
        val ids = snap.keys.filter { now.containsKey(it) }
        if (ids.size != snap.size) return
        val s = ids.map { snap.getValue(it) }
        val e = ids.map { now.getValue(it) }
        val cs = centroid(s); val ce = centroid(e)
        val dx = ce.x - cs.x; val dy = ce.y - cs.y
        if (hypot(dx, dy) < SWIPE_MIN * p.sizeMul) return
        val spreadS = spread(s, cs)
        if (spreadS > 0.02f) {
            val ratio = spread(e, ce) / spreadS
            if (ratio < 0.75f || ratio > 1.33f) return
        }
        earlyFired = true
        emit(swipe(dx, dy, early = true))
    }

    @Synchronized
    fun tick(t: Long) {
        if (active) checkLongPress(t)
    }

    private fun fingers() = maxF.coerceAtMost(Gesture.MAX_FINGERS)

    private fun maxMove(): Float {
        var m = 0f
        for ((id, a) in first) {
            val b = last[id] ?: continue
            m = maxOf(m, hypot(b.x - a.x, b.y - a.y))
        }
        return m
    }

    private fun checkLongPress(t: Long) {
        if (consumed || maxF < p.minFingers || count != maxF) return
        if (t - maxAt < p.longPressMs) return
        if (maxMove() > HOLD_MAX_MOVE) return
        consumed = true
        emit(make(Kind.LONG_PRESS))
    }

    private fun evaluate(t: Long): Gesture? {
        if (maxF < p.minFingers) return null
        val dur = t - t0
        if (dur <= TAP_MAX_MS && maxMove() <= TAP_MAX_MOVE) return make(Kind.TAP)
        if (dur > MAX_GESTURE_MS) return null

        val ids = snap.keys.filter { last.containsKey(it) }
        if (ids.isEmpty()) return null
        val s = ids.map { snap.getValue(it) }
        val e = ids.map { last.getValue(it) }
        val cs = centroid(s)
        val ce = centroid(e)
        val dx = ce.x - cs.x
        val dy = ce.y - cs.y
        val dist = hypot(dx, dy)
        val spreadS = spread(s, cs)
        val spreadE = spread(e, ce)
        val ratio = if (spreadS > 0.02f) spreadE / spreadS else 1f

        if (ids.size >= 2 && spreadS > 0.03f) {
            val rot = meanRotationDeg(s, cs, e, ce)
            if (abs(rot) >= ROTATE_MIN_DEG && ratio in 0.7f..1.45f && dist < spreadS * 1.5f) {
                return make(if (rot > 0) Kind.ROTATE_CW else Kind.ROTATE_CCW)
            }
        }
        if ((ratio <= PINCH_IN || ratio >= PINCH_OUT) && abs(spreadE - spreadS) >= dist * 0.6f) {
            return make(if (ratio < 1f) Kind.PINCH_IN else Kind.PINCH_OUT)
        }
        if (dist >= SWIPE_MIN * p.sizeMul) return swipe(dx, dy)
        return null
    }

    /** Pasa el desplazamiento (en la orientación natural del panel) a la pantalla tal como se ve, y lo clasifica. */
    private fun swipe(dx: Float, dy: Float, early: Boolean = false): Gesture {
        val (sx, sy) = toScreen(rotation(), dx, dy)
        var a = Math.toDegrees(atan2(-sy.toDouble(), sx.toDouble())).toFloat()
        if (a < 0) a += 360f
        val cardinal = when {
            a < 45f || a >= 315f -> Kind.RIGHT
            a < 135f -> Kind.UP
            a < 225f -> Kind.LEFT
            else -> Kind.DOWN
        }
        val m = a % 90f
        val off = if (m > 45f) m - 90f else m
        if (abs(off) <= CARDINAL_HALF_ANGLE) return make(cardinal, early = early)
        val diagonal = when ((a / 90f).toInt() % 4) {
            0 -> Kind.UP_RIGHT
            1 -> Kind.UP_LEFT
            2 -> Kind.DOWN_LEFT
            else -> Kind.DOWN_RIGHT
        }
        return make(diagonal, cardinal, early)
    }
}

/**
 * Rotación 1 (ROTATION_90): el celular está girado a la izquierda; el borde superior natural queda a la izquierda.
 * Rotación 3 (ROTATION_270): girado a la derecha.
 */
internal fun toScreen(rotation: Int, dx: Float, dy: Float): Pair<Float, Float> = when (rotation and 3) {
    1 -> dy to -dx
    2 -> -dx to -dy
    3 -> -dy to dx
    else -> dx to dy
}

private fun centroid(pts: List<Pt>): Pt {
    var x = 0f; var y = 0f
    for (p in pts) { x += p.x; y += p.y }
    return Pt(x / pts.size, y / pts.size)
}

private fun spread(pts: List<Pt>, c: Pt): Float {
    var d = 0f
    for (p in pts) d += hypot(p.x - c.x, p.y - c.y)
    return d / pts.size
}

/** Giro promedio de los dedos alrededor del centro, en grados. Positivo = horario (en pantalla, con y hacia abajo). */
private fun meanRotationDeg(s: List<Pt>, cs: Pt, e: List<Pt>, ce: Pt): Float {
    var sum = 0.0
    for (i in s.indices) {
        val a0 = atan2((s[i].y - cs.y).toDouble(), (s[i].x - cs.x).toDouble())
        val a1 = atan2((e[i].y - ce.y).toDouble(), (e[i].x - ce.x).toDouble())
        var d = a1 - a0
        while (d > Math.PI) d -= 2 * Math.PI
        while (d < -Math.PI) d += 2 * Math.PI
        sum += d
    }
    return Math.toDegrees(sum / s.size).toFloat()
}
