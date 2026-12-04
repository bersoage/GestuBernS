package app.gestuberns.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.gestuberns.R

// ---------------- Vidrio ahumado: la identidad visual de GestuBernS ----------------
// Se logra con capas y bordes finos (sin desenfoque real), así anda igual desde Android 10.

/** El degradé del logo: la acción principal. */
val G2bYellow = Color(0xFFFFD308)
val G2bOrange = Color(0xFFFF9F0A)
val G2bGradient = Brush.linearGradient(listOf(G2bYellow, G2bOrange))
/** Texto e íconos sobre el degradé: grafito. */
val G2bInk = Color(0xFF1B1710)
/** "Motor activo". */
val MotorGreen = Color(0xFF3DD68C)

@Composable
fun isLightUi(): Boolean = MaterialTheme.colorScheme.background.luminance() > 0.5f

/** Panel de vidrio: capa de gris humo con un borde fino que brilla apenas arriba. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp), raised: Boolean = false): Modifier = composed {
    val cs = MaterialTheme.colorScheme
    val light = cs.background.luminance() > 0.5f
    val top = when {
        light -> Color.White.copy(alpha = 0.94f)
        raised -> cs.surfaceContainerHighest.copy(alpha = 0.92f)
        else -> cs.surfaceContainerHigh.copy(alpha = 0.88f)
    }
    val bottom = when {
        light -> Color.White.copy(alpha = 0.80f)
        raised -> cs.surfaceContainerHigh.copy(alpha = 0.90f)
        else -> cs.surfaceContainer.copy(alpha = 0.82f)
    }
    val edge = if (light) Color.Black else Color.White
    this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, bottom)), shape)
        .border(1.dp, Brush.verticalGradient(listOf(edge.copy(alpha = if (light) 0.08f else 0.14f), edge.copy(alpha = if (light) 0.05f else 0.05f))), shape)
}

/** Panel de vidrio con el texto en marfil (o el color de texto del tema). */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    padding: Dp = 0.dp,
    spacing: Dp = 0.dp,
    raised: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Column(modifier.glass(shape, raised).padding(padding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
}

/** Fondo de las pantallas: mate, con un reflejo cálido muy suave arriba que se apaga antes de la lista. */
fun Modifier.glassBackground(): Modifier = composed {
    val cs = MaterialTheme.colorScheme
    val light = cs.background.luminance() > 0.5f
    val glow = cs.primary.copy(alpha = if (light) 0.05f else 0.07f)
    this.background(cs.background).drawBehind {
        drawRect(Brush.radialGradient(listOf(glow, glow.copy(alpha = glow.alpha * 0.4f), Color.Transparent),
            center = Offset(size.width * 0.82f, -size.width * 0.12f), radius = size.width * 0.95f))
        drawRect(Brush.verticalGradient(listOf(glow.copy(alpha = glow.alpha * 0.5f), Color.Transparent), startY = 0f, endY = size.height * 0.28f))
    }
}

/** Botón principal con el degradé del logo (texto grafito). Con [enabled] en false se ve apagado pero se puede tocar (para avisar qué falta). */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .heightIn(min = 52.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .clip(RoundedCornerShape(18.dp))
            .background(G2bGradient)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = G2bInk, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = G2bInk, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Pastilla de estado: verde con "Motor activo", o ámbar con lo que pasa. */
@Composable
fun StatusPill(active: Boolean, text: String, modifier: Modifier = Modifier) {
    val c = if (active) MotorGreen else Color(0xFFFFB547)
    Row(
        modifier
            .clip(CircleShape)
            .background(c.copy(alpha = 0.13f))
            .border(1.dp, c.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(8.dp))
        Text(
            text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            color = if (isLightUi()) MaterialTheme.colorScheme.onSurface else c,
        )
    }
}

/** El logo: la mano marfil sobre el degradé amarillo-naranja. */
@Composable
fun G2bLogo(size: Dp = 44.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(G2bGradient)) {
        Image(painterResource(R.drawable.ic_launcher_fg), contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}

/** Cuadradito con el ícono de una acción, teñido con el color de resaltado. */
@Composable
fun IconTile(active: Boolean = true, size: Dp = 46.dp, content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.3f))
            .background(if (active) cs.primary.copy(alpha = 0.15f) else cs.onSurface.copy(alpha = 0.06f))
            .border(1.dp, if (active) cs.primary.copy(alpha = 0.28f) else cs.onSurface.copy(alpha = 0.08f), RoundedCornerShape(size * 0.3f)),
        contentAlignment = Alignment.Center,
    ) { content() }
}
