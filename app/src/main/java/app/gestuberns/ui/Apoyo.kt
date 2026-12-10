package app.gestuberns.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * «Ayuda a que <App> siga creciendo» (2026-12-10, pedido de Ber; mismo texto que FlareBelt beta 117).
 * Va solo en Ajustes, abajo de Acerca de: nada de carteles ni recordatorios (REGLAS.md, regla 6).
 */
object Apoyo {
    data class Via(val name: String, val where: String, val url: String)

    val VIAS = listOf(
        Via("PayPal", "desde cualquier país, con tarjeta o cuenta PayPal", "https://paypal.me/bersoage"),
        Via("Cafecito", "desde Argentina, con Mercado Pago", "https://cafecito.app/bersoage"),
    )

    fun title(app: String) = "Ayuda a que $app siga creciendo"
    fun text(app: String) = "$app es gratuito y libre de publicidad. Tu apoyo nos ayuda a mantener el proyecto, incorporar mejoras y desarrollar nuevas funcionalidades."
    val where = VIAS.joinToString("   ·   ") { "${it.name}: ${it.where}" }
}

/** Los dos botones, PayPal primero, cada uno con su logo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApoyoButtons(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Apoyo.VIAS.forEach { v ->
            OutlinedButton(onClick = {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(v.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }) {
                ApoyoLogo(v.name, 20.dp)
                Spacer(Modifier.width(8.dp))
                Text(v.name)
            }
        }
    }
}

/** Logos dibujados (los mismos de FlareBelt): la «P» doble de PayPal y la taza de Cafecito, en un cuadro de 40 de lado. */
@Composable
fun ApoyoLogo(name: String, size: Dp) {
    Canvas(Modifier.size(size)) {
        val k = this.size.width / 40f
        fun path(f: Path.() -> Unit) = Path().apply(f)
        if (name == "PayPal") {
            val back = path { moveTo(11f * k, 2f * k); lineTo(23f * k, 2f * k); cubicTo(29f * k, 2f * k, 33f * k, 5f * k, 32f * k, 11f * k)
                cubicTo(31f * k, 18f * k, 26f * k, 21f * k, 20f * k, 21f * k); lineTo(16f * k, 21f * k); lineTo(14f * k, 34f * k); lineTo(7f * k, 34f * k); close() }
            val front = path { moveTo(16f * k, 8f * k); lineTo(27f * k, 8f * k); cubicTo(32f * k, 8f * k, 35f * k, 11f * k, 34f * k, 16f * k)
                cubicTo(33f * k, 22f * k, 29f * k, 25f * k, 23f * k, 25f * k); lineTo(20f * k, 25f * k); lineTo(18f * k, 38f * k); lineTo(12f * k, 38f * k); close() }
            drawPath(back, Color(0xFF003087))
            drawPath(front, Color(0xF2009CDE))
        } else {
            val ink = Color(0xFF22252B)
            drawCircle(Color.White)
            drawPath(path { moveTo(11f * k, 16f * k); lineTo(26f * k, 16f * k); lineTo(26f * k, 22f * k)
                cubicTo(26f * k, 26f * k, 23f * k, 29f * k, 19f * k, 29f * k); lineTo(18f * k, 29f * k)
                cubicTo(14f * k, 29f * k, 11f * k, 26f * k, 11f * k, 22f * k); close() }, ink)
            drawArc(ink, -90f, 180f, false, topLeft = Offset(24f * k, 18f * k), size = Size(6f * k, 6f * k), style = Stroke(2.4f * k))
            for (x in listOf(15f, 19f, 23f)) drawLine(ink, Offset(x * k, 9f * k), Offset(x * k, 14f * k), 1.8f * k, StrokeCap.Round)
        }
    }
}
