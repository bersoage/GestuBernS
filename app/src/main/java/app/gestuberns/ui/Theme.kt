package app.gestuberns.ui

import app.gestuberns.t

import app.gestuberns.R

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.gestuberns.core.AppSettings
import app.gestuberns.core.Repo

/** Colores de resaltado: nombre, tono para fondo claro, tono para fondo oscuro. */
val Accents: List<Triple<String, Color, Color>> = listOf(
    Triple("Azul", Color(0xFF2F5E8E), Color(0xFF8CC0F2)),
    Triple("Celeste", Color(0xFF0B6FA8), Color(0xFF7FD3F5)),
    Triple("Verde", Color(0xFF2E7D3A), Color(0xFF8FD39A)),
    Triple("Violeta", Color(0xFF6A4FB3), Color(0xFFC3B1F5)),
    Triple("Rosa", Color(0xFFA3346B), Color(0xFFF5A8CB)),
    Triple("Naranja", Color(0xFFB4531F), Color(0xFFF7B48A)),
    Triple("Rojo", Color(0xFFB3261E), Color(0xFFFFB4AB)),
    Triple("Dorado", Color(0xFF8A6A12), Color(0xFFE8C66A)),
    // El amarillo del logo (va al final para no correr los colores que ya eligió la gente)
    Triple("Sol", Color(0xFF8A5A00), Color(0xFFFFC21A)),
)

/** Índice del amarillo del logo en [Accents]: el de fábrica. */
const val SUN_ACCENT = 8

/** Orden en que se muestran los colores (el del logo primero). */
val AccentOrder: List<Int> = listOf(SUN_ACCENT) + (0 until SUN_ACCENT)

/** Fondos disponibles (nombre interno → nombre para mostrar). */
val BackgroundNames: Map<String, String> get() = linkedMapOf(
    "AUTO" to t(R.string.bg_auto),
    "GLASS" to t(R.string.bg_glass),
    "LIGHT" to t(R.string.bg_light),
    "NAVY" to t(R.string.bg_navy),
    "CHARCOAL" to t(R.string.bg_charcoal),
    "OLED" to t(R.string.bg_oled),
)

private data class Bg(
    val background: Color, val lowest: Color, val low: Color, val container: Color, val high: Color, val highest: Color,
    val text: Color, val sub: Color, val outline: Color, val outlineVariant: Color,
)

/** Estilos oscuros para "según el sistema". */
val DarkStyleNames: Map<String, String> get() = linkedMapOf(
    "GLASS" to t(R.string.bg_glass),
    "NAVY" to t(R.string.bg_navy),
    "CHARCOAL" to t(R.string.bg_charcoal),
    "OLED" to t(R.string.bg_oled),
)

private val Backgrounds = mapOf(
    // Vidrio ahumado (guía 3.1): grafito, capas de gris humo, texto marfil
    "GLASS" to Bg(Color(0xFF141415), Color(0xFF101011), Color(0xFF1B1B1E), Color(0xFF222226), Color(0xFF2A292D), Color(0xFF303034),
        Color(0xFFF4EFE5), Color(0xFFB9B4AB), Color(0xFF5C5A60), Color(0xFF353438)),
    "LIGHT" to Bg(Color(0xFFF0F6FC), Color.White, Color.White, Color(0xFFE6EEF7), Color(0xFFE1EBF6), Color(0xFFD8E3F0),
        Color(0xFF14202C), Color(0xFF56626F), Color(0xFF8A97A6), Color(0xFFC5CED8)),
    "NAVY" to Bg(Color(0xFF0C1830), Color(0xFF0A1428), Color(0xFF162646), Color(0xFF10203E), Color(0xFF1C2E52), Color(0xFF26395F),
        Color(0xFFE8F0FA), Color(0xFF96AAC8), Color(0xFF5E739A), Color(0xFF32466A)),
    "CHARCOAL" to Bg(Color(0xFF1A1A19), Color(0xFF151515), Color(0xFF262625), Color(0xFF20201F), Color(0xFF2C2C2A), Color(0xFF363634),
        Color(0xFFECECEA), Color(0xFFA0A09C), Color(0xFF6A6865), Color(0xFF3D3B39)),
    "OLED" to Bg(Color.Black, Color.Black, Color(0xFF121212), Color(0xFF0A0A0A), Color(0xFF1A1A1A), Color(0xFF242424),
        Color(0xFFEDEDED), Color(0xFF9E9E9E), Color(0xFF5A5A5A), Color(0xFF2A2A2A)),
)

/** Tonos del color de resaltado elegido (de la paleta o el propio). */
fun accentPair(s: AppSettings): Pair<Color, Color> =
    if (s.accent == AppSettings.CUSTOM_ACCENT) {
        Color.hsv(s.customHue.coerceIn(0f, 359.9f), 0.62f, 0.58f) to Color.hsv(s.customHue.coerceIn(0f, 359.9f), 0.42f, 0.97f)
    } else {
        val a = Accents[s.accent.coerceIn(0, Accents.lastIndex)]
        a.second to a.third
    }

private fun scheme(style: String, s: AppSettings): ColorScheme {
    val bg = Backgrounds[style] ?: Backgrounds.getValue("GLASS")
    val (aLight, aDark) = accentPair(s)
    return if (style == "LIGHT") lightColorScheme(
        primary = aLight, onPrimary = Color.White,
        primaryContainer = lerp(aLight, Color.White, 0.82f), onPrimaryContainer = lerp(aLight, Color.Black, 0.4f),
        secondary = aLight, onSecondary = Color.White,
        secondaryContainer = lerp(aLight, Color.White, 0.86f), onSecondaryContainer = lerp(aLight, Color.Black, 0.45f),
        tertiary = aLight,
        background = bg.background, onBackground = bg.text, surface = bg.background, onSurface = bg.text,
        surfaceVariant = bg.highest, onSurfaceVariant = bg.sub,
        surfaceContainerLowest = bg.lowest, surfaceContainerLow = bg.low, surfaceContainer = bg.container,
        surfaceContainerHigh = bg.high, surfaceContainerHighest = bg.highest,
        outline = bg.outline, outlineVariant = bg.outlineVariant, error = Color(0xFFB3261E),
    ) else darkColorScheme(
        primary = aDark, onPrimary = lerp(aLight, Color.Black, 0.6f),
        primaryContainer = lerp(aLight, bg.background, 0.35f), onPrimaryContainer = lerp(aDark, Color.White, 0.6f),
        secondary = aDark, onSecondary = lerp(aLight, Color.Black, 0.6f),
        secondaryContainer = lerp(aLight, bg.background, 0.5f), onSecondaryContainer = lerp(aDark, Color.White, 0.6f),
        tertiary = aDark,
        background = bg.background, onBackground = bg.text, surface = bg.background, onSurface = bg.text,
        surfaceVariant = bg.highest, onSurfaceVariant = bg.sub,
        surfaceContainerLowest = bg.lowest, surfaceContainerLow = bg.low, surfaceContainer = bg.container,
        surfaceContainerHigh = bg.high, surfaceContainerHighest = bg.highest,
        outline = bg.outline, outlineVariant = bg.outlineVariant, error = Color(0xFFFFB4AB),
    )
}

/** El estilo de fondo que toca ahora (resolviendo "según el sistema"). */
@Composable
fun currentStyle(s: AppSettings): String =
    if (s.background == "AUTO") (if (isSystemInDarkTheme()) s.darkStyle else "LIGHT") else s.background

@Composable
fun GestuTheme(opaque: Boolean = true, content: @Composable () -> Unit) {
    val s = Repo.config.collectAsState().value.settings
    val style = currentStyle(s)
    val ctx = LocalContext.current
    val colors = if (s.dynamicColor && Build.VERSION.SDK_INT >= 31) {
        if (style == "LIGHT") dynamicLightColorScheme(ctx) else {
            val d = dynamicDarkColorScheme(ctx)
            if (style == "OLED") d.copy(background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black) else d
        }
    } else scheme(style, s)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            if (opaque) window.decorView.setBackgroundColor(colors.background.toArgb())
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = style == "LIGHT"
                isAppearanceLightNavigationBars = style == "LIGHT"
            }
        }
    }
    MaterialTheme(colorScheme = colors, content = content)
}
