package app.gestuberns.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.engine.Kind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// ======================================================================
// Íconos de los movimientos (dibujados a mano: punto = donde apoyás el dedo)
// ======================================================================

/**
 * Dibujo de un movimiento. [line] es el color del trazo y [dot] el del punto de apoyo
 * (por defecto, el color de resaltado).
 */
@Composable
fun GestureGlyph(
    kind: Kind?,
    size: Dp = 40.dp,
    line: Color = MaterialTheme.colorScheme.onSurface,
    dot: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val c = Offset(this.size.width / 2, this.size.height / 2)
        val w = s * 0.075f
        when (kind) {
            null -> drawCircle(line.copy(alpha = 0.3f), radius = s * 0.3f, center = c, style = Stroke(w))
            Kind.UP -> swipe(c, s, 0f, -1f, line, dot, w)
            Kind.DOWN -> swipe(c, s, 0f, 1f, line, dot, w)
            Kind.LEFT -> swipe(c, s, -1f, 0f, line, dot, w)
            Kind.RIGHT -> swipe(c, s, 1f, 0f, line, dot, w)
            Kind.UP_LEFT -> swipe(c, s, -1f, -1f, line, dot, w)
            Kind.UP_RIGHT -> swipe(c, s, 1f, -1f, line, dot, w)
            Kind.DOWN_LEFT -> swipe(c, s, -1f, 1f, line, dot, w)
            Kind.DOWN_RIGHT -> swipe(c, s, 1f, 1f, line, dot, w)
            Kind.PINCH_IN -> pinch(c, s, inward = true, line, dot, w)
            Kind.PINCH_OUT -> pinch(c, s, inward = false, line, dot, w)
            Kind.ROTATE_CW -> rotate(c, s, clockwise = true, line, dot, w)
            Kind.ROTATE_CCW -> rotate(c, s, clockwise = false, line, dot, w)
            Kind.TAP -> taps(c, s, 1, line, dot, w)
            Kind.DOUBLE_TAP -> taps(c, s, 2, line, dot, w)
            Kind.TRIPLE_TAP -> taps(c, s, 3, line, dot, w)
            Kind.LONG_PRESS -> {
                drawCircle(dot.copy(alpha = 0.22f), radius = s * 0.34f, center = c)
                drawCircle(line, radius = s * 0.34f, center = c, style = Stroke(w * 0.8f))
                drawCircle(dot, radius = s * 0.12f, center = c)
            }
        }
    }
}

private fun norm(x: Float, y: Float): Offset {
    val l = sqrt(x * x + y * y)
    return Offset(x / l, y / l)
}

/** Punta de flecha en [tip] apuntando hacia [dir]. */
private fun DrawScope.arrowHead(tip: Offset, dir: Offset, len: Float, color: Color, w: Float) {
    for (sign in listOf(1f, -1f)) {
        val a = Math.toRadians(150.0 * sign)
        val dx = (dir.x * cos(a) - dir.y * sin(a)).toFloat()
        val dy = (dir.x * sin(a) + dir.y * cos(a)).toFloat()
        drawLine(color, tip, Offset(tip.x + dx * len, tip.y + dy * len), w, StrokeCap.Round)
    }
}

private fun DrawScope.swipe(c: Offset, s: Float, x: Float, y: Float, line: Color, dot: Color, w: Float) {
    val d = norm(x, y)
    val start = c - d * (s * 0.32f)
    val end = c + d * (s * 0.34f)
    drawLine(line, start, end, w, StrokeCap.Round)
    arrowHead(end, d, s * 0.17f, line, w)
    drawCircle(dot, radius = s * 0.085f, center = start)
}

private fun DrawScope.pinch(c: Offset, s: Float, inward: Boolean, line: Color, dot: Color, w: Float) {
    for ((x, y) in listOf(1f to 1f, -1f to 1f, 1f to -1f, -1f to -1f)) {
        val d = norm(x, y)
        val outer = c + d * (s * 0.42f)
        val inner = c + d * (s * 0.12f)
        val (from, to) = if (inward) outer to inner else inner to outer
        val dir = if (inward) d * -1f else d
        drawLine(line, from, to, w * 0.85f, StrokeCap.Round)
        arrowHead(to, dir, s * 0.12f, line, w * 0.85f)
        drawCircle(dot, radius = s * 0.06f, center = from)
    }
}

private fun DrawScope.rotate(c: Offset, s: Float, clockwise: Boolean, line: Color, dot: Color, w: Float) {
    val r = s * 0.32f
    val startDeg = if (clockwise) 200f else -20f
    val sweep = if (clockwise) 250f else -250f
    drawArc(
        line, startDeg, sweep, useCenter = false,
        topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
        style = Stroke(w, cap = StrokeCap.Round),
    )
    val endA = Math.toRadians((startDeg + sweep).toDouble())
    val end = Offset(c.x + r * cos(endA).toFloat(), c.y + r * sin(endA).toFloat())
    // tangente en el final del arco (en el sentido del giro)
    val t = if (clockwise) Offset(-sin(endA).toFloat(), cos(endA).toFloat()) else Offset(sin(endA).toFloat(), -cos(endA).toFloat())
    arrowHead(end, t, s * 0.16f, line, w)
    val stA = Math.toRadians(startDeg.toDouble())
    drawCircle(dot, radius = s * 0.075f, center = Offset(c.x + r * cos(stA).toFloat(), c.y + r * sin(stA).toFloat()))
}

private fun DrawScope.taps(c: Offset, s: Float, n: Int, line: Color, dot: Color, w: Float) {
    drawCircle(dot, radius = s * 0.1f, center = c)
    for (i in 1..n) {
        val r = s * (0.13f + 0.11f * i)
        val tl = Offset(c.x - r, c.y - r)
        val sz = Size(r * 2, r * 2)
        drawArc(line, -45f, 90f, false, tl, sz, style = Stroke(w * 0.8f, cap = StrokeCap.Round))
        drawArc(line, 135f, 90f, false, tl, sz, style = Stroke(w * 0.8f, cap = StrokeCap.Round))
    }
}

// ======================================================================
// Íconos de las acciones
// ======================================================================

fun actionVector(type: ActionType): ImageVector = when (type) {
    ActionType.NONE -> Icons.Filled.Widgets
    ActionType.BACK -> Icons.AutoMirrored.Filled.ArrowBack
    ActionType.HOME -> Icons.Filled.Home
    ActionType.RECENTS -> Icons.Filled.Layers
    ActionType.NOTIFICATIONS -> Icons.Filled.Notifications
    ActionType.QUICK_SETTINGS -> Icons.Filled.Tune
    ActionType.SCREENSHOT -> Icons.Filled.Screenshot
    ActionType.LOCK_SCREEN -> Icons.Filled.Lock
    ActionType.POWER_DIALOG -> Icons.Filled.PowerSettingsNew
    ActionType.SPLIT_SCREEN -> Icons.Filled.VerticalSplit
    ActionType.LAUNCH_APP -> Icons.Filled.Apps
    ActionType.PREVIOUS_APP -> Icons.Filled.SwapHoriz
    ActionType.KILL_APP -> Icons.Filled.Close
    ActionType.PLAY_PAUSE -> Icons.Filled.PlayCircle
    ActionType.NEXT_TRACK -> Icons.Filled.SkipNext
    ActionType.PREV_TRACK -> Icons.Filled.SkipPrevious
    ActionType.VOLUME_UP -> Icons.AutoMirrored.Filled.VolumeUp
    ActionType.VOLUME_DOWN -> Icons.AutoMirrored.Filled.VolumeDown
    ActionType.VOLUME_PANEL -> Icons.Filled.Equalizer
    ActionType.FLASHLIGHT -> Icons.Filled.FlashlightOn
    ActionType.WIFI -> Icons.Filled.Wifi
    ActionType.BLUETOOTH -> Icons.Filled.Bluetooth
    ActionType.MOBILE_DATA -> Icons.Filled.SignalCellularAlt
    ActionType.AUTO_ROTATE -> Icons.Filled.ScreenRotation
    ActionType.DND -> Icons.Filled.DoNotDisturbOn
    ActionType.KEYEVENT -> Icons.Filled.Keyboard
    ActionType.SHELL -> Icons.Filled.Terminal
    ActionType.TASKER -> Icons.Filled.Bolt
    ActionType.OPEN_URL -> Icons.Filled.Language
    ActionType.WEB_SEARCH -> Icons.Filled.Search
    ActionType.LAUNCHPAD -> Icons.Filled.Apps
    ActionType.SHORTCUT -> Icons.Filled.Link
    ActionType.QAPP_GROUP -> Icons.Filled.Folder
    ActionType.PAUSE_GESTURES -> Icons.Filled.PauseCircle
    ActionType.OPEN_GESTUBERNS -> Icons.Filled.TouchApp
}

/** Ícono de una acción: el de la app, el ícono guardado (accesos directos) o uno dibujado. */
@Composable
fun ActionIcon(spec: ActionSpec, size: Dp = 40.dp, tint: Color = MaterialTheme.colorScheme.primary, customIcon: String = "") {
    val type = ActionType.of(spec.type)
    val file = customIcon.ifBlank { spec.icon }
    when {
        file.isNotBlank() -> StoredIcon(file, size)
        type == ActionType.QAPP_GROUP -> {
            val g = app.gestuberns.core.Repo.config.value.qappGroups.firstOrNull { it.id == spec.arg }
            if (g != null) QappGroupIcon(g, size) else FolderIcon(size)
        }
        type == ActionType.LAUNCH_APP && spec.arg.isNotBlank() -> AppIcon(spec.arg, size.value.toInt())
        else -> Box(Modifier.size(size), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Icon(actionVector(type), contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.7f))
        }
    }
}

@Composable
fun FolderIcon(size: Dp, custom: String = "") {
    if (custom.isNotBlank()) StoredIcon(custom, size)
    else Box(Modifier.size(size), contentAlignment = androidx.compose.ui.Alignment.Center) {
        Icon(Icons.Filled.Folder, contentDescription = null, tint = Color(0xFFE8B04B), modifier = Modifier.size(size))
    }
}

// ======================================================================
// Íconos guardados (accesos directos, íconos elegidos por el usuario)
// ======================================================================

object IconStore {
    private val cache = LruCache<String, ImageBitmap>(64)

    private fun dir(ctx: Context) = File(ctx.filesDir, "icons").apply { mkdirs() }

    private fun scaled(b: Bitmap): Bitmap {
        val max = 192
        if (b.width <= max && b.height <= max) return b
        val k = max.toFloat() / maxOf(b.width, b.height)
        return Bitmap.createScaledBitmap(b, (b.width * k).toInt().coerceAtLeast(1), (b.height * k).toInt().coerceAtLeast(1), true)
    }

    /** Guarda el ícono y devuelve su nombre de archivo. */
    fun save(ctx: Context, bmp: Bitmap): String {
        val name = java.util.UUID.randomUUID().toString().take(12) + ".png"
        File(dir(ctx), name).outputStream().use { scaled(bmp).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return name
    }

    /** Guarda una imagen elegida de la galería. */
    fun saveFromUri(ctx: Context, uri: Uri): String? = runCatching {
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
        save(ctx, bmp)
    }.getOrNull()

    fun load(ctx: Context, name: String): ImageBitmap? {
        cache.get(name)?.let { return it }
        // "res:paquete|paquete:tipo/nombre" = un ícono que está dentro de otra app (por ejemplo, el de Q'App)
        if (name.startsWith("res:")) {
            val (pkg, resName) = name.removePrefix("res:").split('|', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            val b = runCatching {
                val res = ctx.packageManager.getResourcesForApplication(pkg)
                val id = res.getIdentifier(resName, null, null)
                androidx.core.content.res.ResourcesCompat.getDrawable(res, id, null)
            }.getOrNull()?.let { d -> d.toBitmap(192, 192).asImageBitmap() }
                ?: runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(192, 192).asImageBitmap() }.getOrNull()
                ?: return null
            cache.put(name, b)
            return b
        }
        val f = File(dir(ctx), name)
        if (!f.exists()) return null
        val b = BitmapFactory.decodeFile(f.path)?.asImageBitmap() ?: return null
        cache.put(name, b)
        return b
    }
}

@Composable
fun StoredIcon(name: String, size: Dp) {
    val ctx = LocalContext.current
    var bmp by remember(name) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(name) { bmp = withContext(Dispatchers.IO) { IconStore.load(ctx, name) } }
    val b = bmp
    if (b != null) Image(b, contentDescription = null, modifier = Modifier.size(size)) else Box(Modifier.size(size))
}
