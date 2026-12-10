package app.gestuberns.ui

import app.gestuberns.R
import app.gestuberns.t
import app.gestuberns.tp

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.gestuberns.engine.Kind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Vista previa del gesto: los dedos (puntos amarillos) haciendo el movimiento elegido, en loop.
 * Cambia sola con la cantidad de dedos y el movimiento.
 */
@Composable
fun GesturePreview(fingers: Int, kind: Kind?, modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "preview").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    val dot = MaterialTheme.colorScheme.primary
    val faint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val desc = (if (fingers == 1) t(R.string.one_finger) else tp(R.plurals.fingers_n, fingers, fingers)) + " · " + (kind?.label ?: t(R.string.no_movement))
    Canvas(modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = t(R.string.preview_named, desc) }) {
        // Cuadrícula muy suave, como una pantalla
        val step = 24.dp.toPx()
        var x = step
        while (x < size.width) { drawLine(faint, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
        var y = step
        while (y < size.height) { drawLine(faint, Offset(0f, y), Offset(size.width, y), 1f); y += step }
        drawFingers(fingers.coerceIn(1, 5), kind, t, dot)
    }
}

private fun ease(x: Float) = if (x < 0.5f) 4 * x * x * x else 1 - (-2 * x + 2).let { it * it * it } / 2

private fun DrawScope.drawFingers(n: Int, kind: Kind?, t: Float, color: Color) {
    val c = Offset(size.width / 2, size.height / 2)
    val r = 11.dp.toPx()
    val gap = 26.dp.toPx()
    val travel = min(size.height * 0.30f, 46.dp.toPx())
    // Los dedos en fila, perpendiculares al movimiento
    fun row(dx: Float, dy: Float): List<Offset> {
        val px = -dy; val py = dx
        return (0 until n).map { i ->
            val k = (i - (n - 1) / 2f) * gap
            Offset(c.x + px * k, c.y + py * k)
        }
    }
    // Fase: 0..0.15 aparece, 0.15..0.75 se mueve, 0.75..1 se desvanece
    val move = ease(((t - 0.15f) / 0.6f).coerceIn(0f, 1f))
    val alpha = when {
        t < 0.15f -> t / 0.15f
        t > 0.8f -> max(0f, 1 - (t - 0.8f) / 0.2f)
        else -> 1f
    }
    val col = color.copy(alpha = alpha)

    fun swipe(dx: Float, dy: Float) {
        val len = kotlin.math.sqrt(dx * dx + dy * dy); val ux = dx / len; val uy = dy / len
        row(ux, uy).forEach { p ->
            val from = Offset(p.x - ux * travel, p.y - uy * travel)
            val now = Offset(from.x + ux * travel * 2 * move, from.y + uy * travel * 2 * move)
            drawLine(
                Brush.linearGradient(listOf(Color.Transparent, col.copy(alpha = alpha * 0.7f)), from, now),
                from, now, strokeWidth = r * 1.1f, cap = StrokeCap.Round,
            )
            drawCircle(col, r, now)
        }
    }

    when (kind) {
        Kind.UP -> swipe(0f, -1f)
        Kind.DOWN -> swipe(0f, 1f)
        Kind.LEFT -> swipe(-1f, 0f)
        Kind.RIGHT -> swipe(1f, 0f)
        Kind.UP_LEFT -> swipe(-1f, -1f)
        Kind.UP_RIGHT -> swipe(1f, -1f)
        Kind.DOWN_LEFT -> swipe(-1f, 1f)
        Kind.DOWN_RIGHT -> swipe(1f, 1f)
        Kind.PINCH_IN, Kind.PINCH_OUT -> {
            val far = travel * 1.3f; val near = travel * 0.6f
            val d = if (kind == Kind.PINCH_IN) far + (near - far) * move else near + (far - near) * move
            (0 until n).forEach { i ->
                val a = (2 * PI * i / n - PI / 2).toFloat()
                drawCircle(col, r, Offset(c.x + cos(a) * d, c.y + sin(a) * d))
            }
        }
        Kind.ROTATE_CW, Kind.ROTATE_CCW -> {
            val rad = travel * 0.9f
            val turn = (if (kind == Kind.ROTATE_CW) 1 else -1) * move * (PI / 2).toFloat()
            drawCircle(col.copy(alpha = alpha * 0.25f), rad, c, style = Stroke(2.dp.toPx()))
            (0 until n).forEach { i ->
                val a = (2 * PI * i / n - PI / 2).toFloat() + turn
                drawCircle(col, r, Offset(c.x + cos(a) * rad, c.y + sin(a) * rad))
            }
        }
        Kind.TAP, Kind.DOUBLE_TAP, Kind.TRIPLE_TAP -> {
            val taps = when (kind) { Kind.TAP -> 1; Kind.DOUBLE_TAP -> 2; else -> 3 }
            val seg = 0.8f / taps
            val i = (t / seg).toInt()
            val local = if (i < taps) (t - i * seg) / seg else 1f
            row(1f, 0f).forEach { p ->
                if (i < taps) {
                    val press = sin(PI * local).toFloat()
                    drawCircle(color.copy(alpha = 0.35f * (1 - local)), r * (1 + 1.6f * local), p, style = Stroke(2.dp.toPx()))
                    drawCircle(color, r * (1 - 0.25f * press), p)
                } else drawCircle(color.copy(alpha = 0.35f), r, p)
            }
        }
        Kind.LONG_PRESS -> {
            val hold = (t / 0.8f).coerceIn(0f, 1f)
            row(1f, 0f).forEach { p ->
                drawCircle(color, r, p)
                drawArc(
                    color.copy(alpha = 0.8f), -90f, 360f * hold, false,
                    topLeft = Offset(p.x - r * 1.7f, p.y - r * 1.7f),
                    size = androidx.compose.ui.geometry.Size(r * 3.4f, r * 3.4f), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        null -> row(1f, 0f).forEach { p -> drawCircle(color.copy(alpha = 0.45f), r, p) }
    }
}
