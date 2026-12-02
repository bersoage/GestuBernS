package app.gestuberns.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

private fun Gesture?.fk() = this?.let { it.fingers to it.kind }

class RecognizerTest {

    private class Rig(minFingers: Int = 2, rotation: Int = 0, aspect: Float = 1f) {
        val out = ArrayList<Gesture>()
        val params = RecognizerParams().apply { this.minFingers = minFingers; this.aspect = aspect }
        val rec = Recognizer(params, { rotation }, { out += it })
        var t = 0L

        /** Mueve [start] → [end] (posiciones normalizadas 0..1) en [steps] cuadros a lo largo de [ms]. */
        fun gesture(start: List<Pt>, end: List<Pt>, ms: Long = 300, steps: Int = 10): Gesture? {
            out.clear()
            for (i in 0..steps) {
                val k = i.toFloat() / steps
                val m = HashMap<Int, Pt>()
                start.indices.forEach { id ->
                    m[id] = Pt(start[id].x + (end[id].x - start[id].x) * k, start[id].y + (end[id].y - start[id].y) * k)
                }
                rec.onFrame(t + ms * i / steps, m)
            }
            t += ms
            rec.onFrame(t + 5, emptyMap())
            t += 1000
            return out.filter { !it.early }.singleOrNull()
        }
    }

    private fun row(n: Int, y: Float, x0: Float = 0.3f, gap: Float = 0.12f) = List(n) { Pt(x0 + it * gap, y) }
    private fun List<Pt>.shift(dx: Float, dy: Float) = map { Pt(it.x + dx, it.y + dy) }

    @Test fun tresDedosAbajo() {
        val r = Rig()
        val s = row(3, 0.3f)
        assertEquals(3 to Kind.DOWN, (r.gesture(s, s.shift(0f, 0.3f))).fk())
    }

    @Test fun cuatroDedosIzquierdaYArriba() {
        val r = Rig()
        val s = row(4, 0.5f, x0 = 0.2f, gap = 0.1f)
        assertEquals(Kind.LEFT, r.gesture(s, s.shift(-0.25f, 0.02f))?.kind)
        assertEquals(Kind.UP, r.gesture(s, s.shift(0.01f, -0.3f))?.kind)
        assertEquals(4, r.gesture(s, s.shift(0.25f, 0f))?.fingers)
    }

    @Test fun diagonalConDireccionCercana() {
        val r = Rig()
        val s = row(3, 0.6f)
        val g = r.gesture(s, s.shift(0.2f, -0.2f))!!
        assertEquals(Kind.UP_RIGHT, g.kind)
        assertTrue(g.nearestCardinal == Kind.UP || g.nearestCardinal == Kind.RIGHT)
    }

    @Test fun menosDedosQueElMinimoNoCuenta() {
        val r = Rig(minFingers = 3)
        val s = row(2, 0.3f)
        assertNull(r.gesture(s, s.shift(0f, 0.3f)))
    }

    @Test fun movimientoCortoNoEsDeslizar() {
        val r = Rig()
        val s = row(3, 0.3f)
        assertNull(r.gesture(s, s.shift(0f, 0.08f), ms = 500))
    }

    @Test fun toqueRapido() {
        val r = Rig()
        val s = row(3, 0.4f)
        assertEquals(3 to Kind.TAP, (r.gesture(s, s, ms = 120, steps = 3)).fk())
    }

    @Test fun pellizcarYSeparar() {
        val r = Rig()
        val c = Pt(0.5f, 0.5f)
        val open = List(3) { i -> val a = i * 2.094f; Pt(c.x + 0.25f * cos(a), c.y + 0.25f * sin(a)) }
        val closed = List(3) { i -> val a = i * 2.094f; Pt(c.x + 0.06f * cos(a), c.y + 0.06f * sin(a)) }
        assertEquals(Kind.PINCH_IN, r.gesture(open, closed)?.kind)
        assertEquals(Kind.PINCH_OUT, r.gesture(closed, open)?.kind)
    }

    @Test fun girar() {
        val r = Rig()
        val c = Pt(0.5f, 0.5f)
        fun ring(off: Float) = List(3) { i -> val a = i * 2.094f + off; Pt(c.x + 0.2f * cos(a), c.y + 0.2f * sin(a)) }
        // con y hacia abajo, ángulo creciente = horario en pantalla
        assertEquals(Kind.ROTATE_CW, r.gesture(ring(0f), ring(1.2f), steps = 20)?.kind)
        assertEquals(Kind.ROTATE_CCW, r.gesture(ring(0f), ring(-1.2f), steps = 20)?.kind)
    }

    @Test fun mantenerApretado() {
        val r = Rig()
        val s = row(3, 0.4f)
        val m = s.withIndex().associate { it.index to it.value }
        r.rec.onFrame(0, m)
        r.rec.tick(300)
        assertTrue(r.out.isEmpty())
        r.rec.tick(700)
        assertEquals(3 to Kind.LONG_PRESS, (r.out.single()).fk())
        // al soltar no dispara nada más
        r.rec.onFrame(900, emptyMap())
        assertEquals(1, r.out.size)
    }

    @Test fun pantallaGirada() {
        // Celular en horizontal girado a la izquierda (ROTATION_90):
        // deslizar hacia el borde superior natural (y natural baja) es "izquierda" en pantalla.
        val r90 = Rig(rotation = 1)
        val s = row(3, 0.6f)
        assertEquals(Kind.LEFT, r90.gesture(s, s.shift(0f, -0.3f))?.kind)
        assertEquals(Kind.UP, r90.gesture(s, s.shift(0.25f, 0f))?.kind)
        val r270 = Rig(rotation = 3)
        assertEquals(Kind.RIGHT, r270.gesture(s, s.shift(0f, -0.3f))?.kind)
        val r180 = Rig(rotation = 2)
        assertEquals(Kind.UP, r180.gesture(s, s.shift(0f, 0.3f))?.kind)
    }

    @Test fun cincoOMasDedosCuentanComoCinco() {
        val r = Rig()
        val s = row(6, 0.4f, x0 = 0.1f, gap = 0.15f)
        assertEquals(5 to Kind.DOWN, (r.gesture(s, s.shift(0f, 0.3f))).fk())
    }

    @Test fun dedosQueSeLevantanDeAUnoAlFinal() {
        val out = ArrayList<Gesture>()
        val rec = Recognizer(RecognizerParams().apply { aspect = 1f }, { 0 }, { out += it })
        val s = row(3, 0.3f)
        var t = 0L
        for (i in 0..10) rec.onFrame(t + i * 30, s.shift(0f, 0.03f * i).withIndex().associate { it.index to it.value })
        t += 300
        val end = s.shift(0f, 0.3f)
        rec.onFrame(t + 10, mapOf(0 to end[0], 1 to end[1]))
        rec.onFrame(t + 20, mapOf(1 to end[1]))
        rec.onFrame(t + 30, emptyMap())
        assertEquals(3 to Kind.DOWN, out.single { !it.early }.fk())
    }
}
