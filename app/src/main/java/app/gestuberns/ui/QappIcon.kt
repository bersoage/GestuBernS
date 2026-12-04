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

/**
 * Ícono de un grupo de Q'App, dibujado igual que en Q'App (estilo pastel desde su beta 25): cuadrado
 * redondeado del color pastel del grupo, con relieve suave y el ícono del rubro en blanco.
 */
object QappIcons {
    /** Colores pastel de los grupos (misma paleta y mismo orden que Q'App). */
    private val pastel: List<Int> = listOf(
        0xFFA9C5F5.toInt(), 0xFFF5BCA9.toInt(), 0xFFC6ADF0.toInt(), 0xFFA5D9BE.toInt(),
        0xFFF2D58A.toInt(), 0xFFF2A9C8.toInt(), 0xFFBFDCA0.toInt(), 0xFFB9C3D6.toInt(),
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
        val base = pastel[g.color.coerceIn(0, pastel.lastIndex)]
        val pad = s * 0.04f
        val n = s - 2 * pad
        val r = RectF(pad, pad, s - pad, s - pad * 1.6f)
        val rad = n * 0.26f

        // sombra suave
        c.drawRoundRect(RectF(r.left, r.top + s * 0.02f, r.right, r.bottom + s * 0.02f), rad, rad,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mix(base, Color.BLACK, 0.35f); alpha = 70; maskFilter = BlurMaskFilter(s * 0.025f, BlurMaskFilter.Blur.NORMAL) })
        val shape = Path().apply { addRoundRect(r, rad, rad, Path.Direction.CW) }
        c.save(); c.clipPath(shape)
        c.drawRect(0f, 0f, s, s, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, s * 0.6f, s, mix(base, Color.WHITE, 0.35f), mix(base, Color.BLACK, 0.08f), Shader.TileMode.CLAMP)
        })
        c.drawRect(0f, 0f, s, s * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, s * 0.5f, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
        // Ícono del rubro (o de una app)
        if (g.icon.startsWith("app:")) {
            runCatching { ctx.packageManager.getApplicationIcon(g.icon.removePrefix("app:")).toBitmap((n * 0.56f).toInt(), (n * 0.56f).toInt()) }
                .getOrNull()?.let { b ->
                    val w = n * 0.56f
                    c.drawBitmap(b, null, RectF(r.centerX() - w / 2, r.centerY() - w / 2, r.centerX() + w / 2, r.centerY() + w / 2), Paint(Paint.FILTER_BITMAP_FLAG))
                }
        } else {
            if (font == null) font = runCatching { ResourcesCompat.getFont(ctx, R.font.material_icons) }.getOrNull()
            font?.let { tf ->
                val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = tf; color = Color.WHITE; textSize = n * 0.50f; textAlign = Paint.Align.CENTER
                    setShadowLayer(n * 0.03f, 0f, n * 0.015f, 0x66000000)
                }
                val fm = gp.fontMetrics
                c.drawText(qappGlyph(g.icon), r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2, gp)
            }
        }
        c.restore()
        // borde claro (bisel)
        c.drawRoundRect(RectF(r.left + s * 0.005f, r.top + s * 0.005f, r.right - s * 0.005f, r.bottom - s * 0.005f), rad, rad,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = s * 0.012f; color = 0x59FFFFFF })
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
