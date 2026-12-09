package app.gestuberns.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.clip
import app.gestuberns.BuildConfig
import app.gestuberns.core.AppSettings
import app.gestuberns.core.Defaults
import app.gestuberns.core.ModePref
import app.gestuberns.core.Repo
import app.gestuberns.core.Updater
import app.gestuberns.service.Engine
import app.gestuberns.service.ServiceMode
import app.gestuberns.service.Brain
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(scroll: androidx.compose.foundation.ScrollState = rememberScrollState()) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = Repo.config.collectAsState().value.settings
    val devices by Engine.devices.collectAsState()
    var message by remember { mutableStateOf<String?>(null) }
    var pickDevice by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }

    fun set(change: (AppSettings) -> AppSettings) = Repo.updateSettings(change = change)

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching { ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(Repo.exportJson().toByteArray()) } != null }.getOrDefault(false)
            message = if (ok) "Backup guardado" else "No se pudo guardar"
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            message = if (text != null && Repo.importJson(text)) "Configuración restaurada" else "Ese archivo no es un backup de GestuBernS"
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Ajustes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        message?.let { SectionCard { Text(it) } }

        // ---------------- Apariencia ----------------
        SectionCard("Apariencia") {
            Text("Modo", style = MaterialTheme.typography.bodyLarge)
            ChoiceChips(BackgroundNames.toList(), s.background) { v -> set { it.copy(background = v) } }
            if (s.background == "AUTO") {
                Text("Cuando el sistema está oscuro", style = MaterialTheme.typography.bodyLarge)
                ChoiceChips(DarkStyleNames.toList(), s.darkStyle) { v -> set { it.copy(darkStyle = v) } }
            }

            Text("Color de resaltado", style = MaterialTheme.typography.bodyLarge)
            val dark = currentStyle(s) != "LIGHT"
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentOrder.forEach { i ->
                    val (_, light, darkC) = Accents[i]
                    Swatch(if (dark) darkC else light, selected = !s.dynamicColor && s.accent == i) {
                        set { it.copy(accent = i, dynamicColor = false) }
                    }
                }
                val custom = accentPair(s.copy(accent = AppSettings.CUSTOM_ACCENT))
                Swatch(if (dark) custom.second else custom.first, selected = !s.dynamicColor && s.accent == AppSettings.CUSTOM_ACCENT, icon = true) {
                    set { it.copy(accent = AppSettings.CUSTOM_ACCENT, dynamicColor = false) }
                }
            }
            if (s.accent == AppSettings.CUSTOM_ACCENT && !s.dynamicColor) {
                SettingSlider("Tono propio", "${s.customHue.roundToInt()}°", s.customHue, 0f..359f) { v ->
                    Repo.updateSettings(backup = false) { it.copy(customHue = v) }
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                SettingSwitch("Material You", "Tomar los colores del fondo de pantalla", s.dynamicColor) { v -> set { it.copy(dynamicColor = v) } }
            }
        }

        // ---------------- Gestos ----------------
        SectionCard("Gestos") {
            SettingSlider(
                "Largo del deslizamiento", "×" + String.format(Locale.US, "%.1f", s.swipeSize),
                s.swipeSize, 0.5f..2f,
            ) { v -> Repo.updateSettings(backup = false) { it.copy(swipeSize = (v * 10).roundToInt() / 10f) } }
            Hint("Más alto = hay que deslizar más para que cuente (menos gestos por accidente).")
            SettingSwitch("Diagonales sin acción → dirección recta", "Si deslizás en diagonal y no le asignaste nada, hace lo de la dirección más cercana", s.diagonalFallback) { v -> set { it.copy(diagonalFallback = v) } }
            Hint("Dónde funciona cada gesto (inicio, apps, notificaciones, bloqueo, con teclado) se elige en el propio gesto, en la pestaña Avanzado.")
        }

        // ---------------- Aviso ----------------
        SectionCard("Aviso al hacer un gesto") {
            SettingSlider("Vibración", if (s.vibration == 0) "Apagada" else "${s.vibration}%", s.vibration.toFloat(), 0f..100f) { v ->
                Repo.updateSettings(backup = false) { it.copy(vibration = (v / 5).roundToInt() * 5) }
            }
            SettingSwitch("Mostrar cartel", "Muestra el gesto y la acción abajo de la pantalla", s.showToast) { v -> set { it.copy(showToast = v) } }
        }

        // ---------------- Motor ----------------
        SectionCard("Motor") {
            Text("Permisos", style = MaterialTheme.typography.bodyLarge)
            ChoiceChips(ModePref.entries.map { it.name to it.label }, s.mode) { v -> set { it.copy(mode = v) } }
            Hint("Automático: usa root si hay, y si no, Shizuku.")
            Text("Pantalla táctil", style = MaterialTheme.typography.bodyLarge)
            Hint(if (s.touchDevice.isBlank()) "Detectada sola" else "Elegida a mano: ${s.touchDevice}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDevice = true }) { Text("Elegir…") }
                OutlinedButton(onClick = { Brain.restartEngine(); message = "Motor reiniciado" }) { Text("Reiniciar motor") }
            }
            Text("Modo del servicio", style = MaterialTheme.typography.bodyLarge)
            ChoiceChips(
                listOf(
                    ServiceMode.AUTO to "Automático",
                    ServiceMode.NO_A11Y to "Sin accesibilidad (como GMD)",
                    ServiceMode.A11Y to "Con accesibilidad",
                ),
                s.serviceMode,
            ) { v -> set { it.copy(serviceMode = v) }; Brain.ensure(ctx) }
            Hint(
                when (s.serviceMode) {
                    ServiceMode.NO_A11Y -> "Todo con root o Shizuku y una notificación fija, como hacía GMD."
                    ServiceMode.A11Y -> "Usa el servicio de accesibilidad. Sin root ni Shizuku, solo gestos de 1 dedo desde los bordes."
                    else -> "Si el servicio de accesibilidad está prendido lo usa; si no, con root o Shizuku arranca sin accesibilidad."
                }
            )
            SettingSwitch("Mostrar las tiras de borde", "Solo en modo sin root: pinta las zonas invisibles de los bordes para verlas", s.showStrips) { v -> set { it.copy(showStrips = v) } }
            SettingSwitch("Mantener vivo", "Si HyperOS apaga el servicio, lo vuelve a prender con root o Shizuku (y al reiniciar el celular)", s.keepAlive) { v -> set { it.copy(keepAlive = v) } }
        }

        // ---------------- Backup ----------------
        SectionCard("Backup") {
            SettingSwitch("Backup automático", "Cada cambio se guarda en Descargas/GestuBernS/${Repo.BACKUP_NAME}", s.autoBackup) { v ->
                set { it.copy(autoBackup = v) }
                if (v) scope.launch { Repo.writeDownloadsBackup() }
            }
            Hint("Además, Android guarda la configuración en tu cuenta de Google y la devuelve sola si reinstalás.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { exporter.launch("gestuberns-backup.json") }) { Text("Exportar") }
                OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Importar") }
                TextButton(onClick = { confirmReset = true }) { Text("Gestos de fábrica") }
            }
        }

        // ---------------- Actualizaciones ----------------
        SectionCard("Actualizaciones") {
            SettingSwitch("Buscar actualizaciones", "Consulta GitHub dos veces por día", s.checkUpdates) { v -> set { it.copy(checkUpdates = v) } }
            SettingSwitch("Instalarlas solas", "Con root o Shizuku, sin preguntar", s.autoInstall) { v -> set { it.copy(autoInstall = v) } }
            val last = if (s.lastUpdateCheck == 0L) "nunca" else SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(s.lastUpdateCheck))
            Hint("Versión instalada: ${BuildConfig.VERSION_NAME} · última consulta: $last")
            OutlinedButton(enabled = !checking, onClick = {
                checking = true
                scope.launch {
                    val latest = Updater.latestBeta()
                    checking = false
                    if (latest == null) { message = "No pude consultar GitHub"; return@launch }
                    Repo.updateSettings(backup = false) { it.copy(lastUpdateCheck = System.currentTimeMillis(), latestBeta = latest) }
                    message = if (latest > BuildConfig.BETA) "Hay una beta nueva: $latest" else "Estás al día"
                }
            }) { Text(if (checking) "Buscando…" else "Buscar ahora") }
            if (s.latestBeta > BuildConfig.BETA) UpdateBox(s.latestBeta)
        }

        if (s.hidePartner) PartnerCard()

        SectionCard("Acerca de") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("GestuBernS", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text("Versión ${BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Creada por Bernardo Soage", modifier = Modifier.padding(top = 8.dp))
                    Text("Corrientes, Argentina · 2026", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Hint("Probala con Q'app ❄️: congela las apps que no usás y GestuBernS te las abre con un gesto.")
                    TextButton(onClick = { Updater.openInBrowser(ctx, Updater.REPO_URL) }, contentPadding = PaddingValues(0.dp)) {
                        Text("Ver el proyecto en GitHub")
                    }
                }
                Spacer(Modifier.width(14.dp))
                AppLogo(120.dp)
            }
        }

        // ☕ Invitame un cafecito (2026-12-09): solo acá, sin avisos ni recordatorios (REGLAS.md, regla 6).
        SectionCard("☕ Invitame un cafecito") {
            Text("GestuBernS es gratis y sin publicidad. Si te sirve, podés invitarme un café.")
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { Updater.openInBrowser(ctx, "https://cafecito.app/bersoage") }) { Text("Cafecito") }
                OutlinedButton(onClick = { Updater.openInBrowser(ctx, "https://paypal.me/bersoage") }) { Text("PayPal") }
            }
            Hint("Cafecito: Argentina, con Mercado Pago · PayPal: resto del mundo, con tarjeta")
        }
    }

    if (pickDevice) {
        AlertDialog(
            onDismissRequest = { pickDevice = false },
            title = { Text("Pantalla táctil") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { set { it.copy(touchDevice = "") }; pickDevice = false }) { Text("Detectar sola (recomendado)") }
                    if (devices.isEmpty()) Hint("Todavía no se buscaron dispositivos: prendé el servicio y volvé.")
                    devices.forEach { d ->
                        TextButton(onClick = { set { it.copy(touchDevice = d.path) }; pickDevice = false }) {
                            Text("${d.name} (${d.path})" + if (d.path == s.touchDevice) " ✓" else "")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickDevice = false }) { Text("Cerrar") } },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("¿Volver a los gestos de fábrica?") },
            text = { Text("Se borran todas tus asignaciones de gestos. Los ajustes quedan como están.") },
            confirmButton = {
                TextButton(onClick = {
                    Repo.update { it.copy(items = Defaults.items) }
                    confirmReset = false
                    message = "Gestos restaurados"
                }) { Text("Sí, restaurar") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancelar") } },
        )
    }
}

/** El ícono de la app en grande (fondo degradé + mano), con las esquinas redondeadas. */
@Composable
fun AppLogo(size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.26f))) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(app.gestuberns.R.drawable.ic_launcher_bg), contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(app.gestuberns.R.drawable.ic_launcher_fg), contentDescription = "GestuBernS",
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, icon: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp)
            .background(color, CircleShape)
            .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when {
            selected -> Icon(Icons.Filled.Check, contentDescription = "Elegido", tint = Color.Black.copy(alpha = 0.7f))
            icon -> Icon(Icons.Filled.Palette, contentDescription = "Color propio", tint = Color.Black.copy(alpha = 0.6f))
        }
    }
}
