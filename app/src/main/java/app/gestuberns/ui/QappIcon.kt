package app.gestuberns.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import app.gestuberns.R
import app.gestuberns.core.QGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Ícono de un grupo de Q'App, dibujado igual que en Q'App: fondo del color del grupo, el ícono
 * del rubro en blanco y nieve con carámbanos arriba.
 */
object QappIcons {
    /** Color base de cada tema de grupo de Q'App (misma paleta que Q'App). */
    private val base: List<Int> = listOf(
        0xFF3478D4.toInt(), 0xFFB4531F.toInt(), 0xFF6A4FB3.toInt(), 0xFF12705C.toInt(),
        0xFFB08214.toInt(), 0xFFAA346B.toInt(), 0xFF467832.toInt(), 0xFF465569.toInt(),
    )
    private val cache = LruCache<String, ImageBitmap>(48)
    private var font: Typeface? = null

    private fun mix(c: Int, other: Int, t: Float): Int {
        fun ch(a: Int, b: Int) = (a + (b - a) * t).toInt().coerceIn(0, 255)
        return Color.rgb(ch(Color.red(c), Color.red(other)), ch(Color.green(c), Color.green(other)), ch(Color.blue(c), Color.blue(other)))
    }

    fun get(ctx: Context, g: QGroup, size: Int = 192): ImageBitmap {
        val key = "${g.id}|${g.icon}|${g.color}|$size"
        cache.get(key)?.let { return it }
        val b = draw(ctx, g, size).asImageBitmap()
        cache.put(key, b)
        return b
    }

    private fun draw(ctx: Context, g: QGroup, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val s = size.toFloat()
        val n = s
        val col = base[g.color.coerceIn(0, base.lastIndex)]
        fun X(f: Float) = f * n
        fun Y(f: Float) = f * n

        val shape = Path().apply { addRoundRect(RectF(0f, 0f, s, s), s * 0.22f, s * 0.22f, Path.Direction.CW) }
        c.save()
        c.clipPath(shape)
        c.drawRect(0f, 0f, s, s, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, s, mix(col, Color.WHITE, 0.32f), mix(col, Color.BLACK, 0.28f), Shader.TileMode.CLAMP)
        })

        // Ícono del rubro (o de una app)
        if (g.icon.startsWith("app:")) {
            runCatching { ctx.packageManager.getApplicationIcon(g.icon.removePrefix("app:")).toBitmap((n * 0.46f).toInt(), (n * 0.46f).toInt()) }
                .getOrNull()?.let { b ->
                    val w = n * 0.46f
                    c.drawBitmap(b, null, RectF(X(0.5f) - w / 2, Y(0.64f) - w / 2, X(0.5f) + w / 2, Y(0.64f) + w / 2), Paint(Paint.FILTER_BITMAP_FLAG))
                }
        } else {
            if (font == null) font = runCatching { ResourcesCompat.getFont(ctx, R.font.material_icons) }.getOrNull()
            font?.let { tf ->
                val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = tf; color = Color.WHITE; textSize = n * 0.40f; textAlign = Paint.Align.CENTER
                    setShadowLayer(n * 0.02f, 0f, n * 0.012f, 0x6E001946)
                }
                val fm = gp.fontMetrics
                c.drawText(qappGlyph(g.icon), X(0.5f), Y(0.66f) - (fm.ascent + fm.descent) / 2, gp)
            }
        }

        // Nieve y carámbanos (como en Q'App: el grupo está en cuarentena)
        val rnd = Random(g.id.hashCode())
        val capH = 0.20f
        val ice = Path()
        ice.moveTo(0f, 0f); ice.lineTo(s, 0f); ice.lineTo(s, Y(capH))
        var x = 1f
        while (x > 0f) {
            x -= 0.04f
            ice.lineTo(X(x.coerceAtLeast(0f)), Y(capH + rnd.nextFloat() * 0.04f - 0.015f))
        }
        ice.lineTo(0f, Y(capH)); ice.close()
        val drops = Path()
        val count = 9
        for (i in 0 until count) {
            val cx = 0.08f + i * 0.84f / (count - 1) + (rnd.nextFloat() - 0.5f) * 0.03f
            val len = listOf(0.10f, 0.14f, 0.19f, 0.24f, 0.28f, 0.16f, 0.12f).random(rnd)
            val w = 0.05f + rnd.nextFloat() * 0.025f
            val top = capH - 0.01f
            val p = Path()
            p.moveTo(X(cx - w / 2), Y(top)); p.lineTo(X(cx + w / 2), Y(top))
            val steps = 12
            for (k in 1..steps) {
                val t = k / steps.toFloat(); val ww = w / 2 * Math.pow((1 - t).toDouble(), 1.25).toFloat() + 0.004f
                p.lineTo(X(cx + ww), Y(top + len * t))
            }
            for (k in steps downTo 1) {
                val t = k / steps.toFloat(); val ww = w / 2 * Math.pow((1 - t).toDouble(), 1.25).toFloat() + 0.004f
                p.lineTo(X(cx - ww), Y(top + len * t))
            }
            p.close()
            ice.addPath(p)
            ice.addOval(RectF(X(cx - 0.009f), Y(top + len - 0.009f), X(cx + 0.009f), Y(top + len + 0.013f)), Path.Direction.CW)
            if (rnd.nextFloat() < 0.35f) {
                val gy = top + len + 0.03f + rnd.nextFloat() * 0.04f
                drops.addOval(RectF(X(cx - 0.009f), Y(gy - 0.011f), X(cx + 0.009f), Y(gy + 0.012f)), Path.Direction.CW)
            }
        }
        c.save(); c.translate(0f, n * 0.012f)
        c.drawPath(ice, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x590A285A; maskFilter = BlurMaskFilter(n * 0.012f, BlurMaskFilter.Blur.NORMAL) })
        c.restore()
        c.drawPath(ice, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xEBECF6FF.toInt() })
        c.drawPath(drops, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xC8ECF6FF.toInt() })
        c.save(); c.clipPath(ice)
        c.drawRect(0f, 0f, s, Y(capH * 0.45f), Paint().apply { color = 0x5AFFFFFF })
        c.restore()
        c.restore()

        c.drawRoundRect(
            RectF(s * 0.006f, s * 0.006f, s * 0.994f, s * 0.994f), s * 0.22f, s * 0.22f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = s * 0.012f; color = 0x46FFFFFF },
        )
        return out
    }
}

@Composable
fun QappGroupIcon(g: QGroup, size: Dp) {
    val ctx = LocalContext.current
    var bmp by remember(g) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(g) { bmp = withContext(Dispatchers.Default) { runCatching { QappIcons.get(ctx, g) }.getOrNull() } }
    val b = bmp
    if (b != null) Image(b, contentDescription = null, modifier = Modifier.size(size)) else Box(Modifier.size(size))
}
