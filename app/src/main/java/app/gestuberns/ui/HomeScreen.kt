package app.gestuberns.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.gestuberns.BuildConfig
import app.gestuberns.core.HyperOs
import app.gestuberns.core.Mode
import app.gestuberns.core.Repo
import app.gestuberns.core.Shell
import app.gestuberns.service.A11y
import app.gestuberns.service.EngineService
import app.gestuberns.service.ServiceMode
import app.gestuberns.service.Engine
import app.gestuberns.service.Brain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by Repo.config.collectAsState()
    val s = config.settings
    val engine by Engine.status.collectAsState()
    val lastGesture by Engine.lastGesture.collectAsState()

    // Estado que no avisa solo: se revisa cada un par de segundos mientras la pantalla está abierta.
    var mode by remember { mutableStateOf(Mode.NONE) }
    var shizukuRunning by remember { mutableStateOf(false) }
    var a11yOn by remember { mutableStateOf(A11y.isEnabled(ctx)) }
    var a11yRunning by remember { mutableStateOf(A11y.isRunning()) }
    var fgsRunning by remember { mutableStateOf(EngineService.instance != null) }
    var refresh by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var showRestore by remember { mutableStateOf(Repo.firstRun) }

    LaunchedEffect(refresh) {
        while (true) {
            mode = withContext(Dispatchers.IO) { Shell.detect() }
            shizukuRunning = Shell.shizukuRunning()
            a11yOn = A11y.isEnabled(ctx)
            a11yRunning = A11y.isRunning()
            fgsRunning = EngineService.instance != null
            delay(2500)
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            message = if (text != null && Repo.importJson(text)) "Configuración restaurada" else "Ese archivo no es un backup de GestuBernS"
            showRestore = false
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text("Estado", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(
                "Gestos multitáctiles para todo el celular · ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        message?.let { SectionCard { Text(it) } }

        if (showRestore) {
            SectionCard("¿Venís de un formateo?") {
                Hint("Si tenés un backup (por ejemplo en Descargas/GestuBernS), lo podés cargar ahora y queda todo como antes.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Cargar backup") }
                    TextButton(onClick = { showRestore = false }) { Text("Empezar de cero") }
                }
            }
        }

        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Gestos activados", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            !s.enabled -> "Apagados"
                            s.paused -> "En pausa (acción «Pausar / reanudar gestos»)"
                            else -> "Funcionando en todas las apps"
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = s.enabled, onCheckedChange = { v -> Repo.updateSettings { it.copy(enabled = v, paused = false) } })
            }
            if (s.paused) {
                OutlinedButton(onClick = { Repo.updateSettings(backup = false) { it.copy(paused = false) } }) { Text("Reanudar gestos") }
            }
        }

        SectionCard("Estado") {
            // 1. Permisos
            when (mode) {
                Mode.ROOT -> StatusLine(Tone.OK, "Motor con root")
                Mode.SHIZUKU -> StatusLine(Tone.OK, "Motor con Shizuku", "Si reiniciás el celular, acordate de volver a iniciar Shizuku.")
                Mode.NONE -> StatusLine(
                    Tone.WARN, "Sin root ni Shizuku",
                    if (shizukuRunning) "Shizuku está corriendo: falta darle permiso a GestuBernS."
                    else "GestuBernS necesita root (Magisk, KernelSU, APatch) o Shizuku para leer los toques.",
                )
            }
            if (mode == Mode.NONE) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (shizukuRunning) Button(onClick = { Shell.requestShizukuPermission() }) { Text("Dar permiso a Shizuku") }
                    OutlinedButton(onClick = {
                        scope.launch {
                            message = "Pidiendo root… (aceptá el cartel de Magisk / KernelSU)"
                            val ok = withContext(Dispatchers.IO) { Shell.hasRoot(force = true) }
                            message = if (ok) "¡Root concedido!" else "No hay root (o lo negaste)."
                            if (ok) Brain.restartEngine()
                            refresh++
                        }
                    }) { Text("Pedir root") }
                }
            }

            // 2. Servicio (con o sin accesibilidad)
            val sm = s.serviceMode
            val viaA11y = a11yRunning && sm != ServiceMode.NO_A11Y
            when {
                !s.enabled -> Unit
                viaA11y && mode == Mode.NONE -> StatusLine(
                    Tone.OK, "Servicio de accesibilidad activo",
                    "Sin root ni Shizuku solo andan los gestos de 1 dedo desde los bordes (tiras invisibles).",
                )
                viaA11y -> StatusLine(Tone.OK, "Servicio de accesibilidad activo")
                fgsRunning -> StatusLine(
                    Tone.OK, "Servicio activo, sin accesibilidad (como GMD)",
                    "La notificación fija lo mantiene vivo. La podés silenciar u ocultar desde los ajustes de notificaciones.",
                )
                else -> StatusLine(
                    Tone.WARN, "Servicio apagado",
                    when {
                        mode != Mode.NONE && sm != ServiceMode.A11Y -> "Tocá «Arrancar» para prenderlo sin accesibilidad."
                        a11yOn -> "El servicio de accesibilidad está tildado pero HyperOS lo frenó."
                        else -> "Sin root ni Shizuku hace falta el servicio de accesibilidad (solo gestos desde los bordes)."
                    },
                )
            }
            if (s.enabled && !viaA11y && !fgsRunning) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mode != Mode.NONE && sm != ServiceMode.A11Y) {
                        Button(onClick = { Brain.ensure(ctx); message = "Arrancando el servicio…"; refresh++ }) { Text("Arrancar") }
                    }
                    if (sm != ServiceMode.NO_A11Y) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                val ok = mode != Mode.NONE && withContext(Dispatchers.IO) { A11y.enableWithShell(ctx, mode) }
                                if (!ok) {
                                    message = "Buscá «GestuBernS · gestos» y prendelo. Si Android no te deja, tocá «Info de la app» → ⋮ → «Permitir ajustes restringidos»."
                                    A11y.openSettings(ctx)
                                } else message = "Servicio de accesibilidad activado con ${mode.label}"
                                refresh++
                            }
                        }) { Text("Usar accesibilidad") }
                    }
                    OutlinedButton(onClick = { HyperOs.appInfo(ctx) }) { Text("Info de la app") }
                }
            }
            if (s.enabled && fgsRunning && !a11yRunning && sm == ServiceMode.AUTO) {
                Hint("Opcional: con el servicio de accesibilidad las acciones son un toque más rápidas y no hace falta la notificación fija.")
            }

            // 3. Motor de toques
            if (s.enabled && (viaA11y || fgsRunning) && mode != Mode.NONE) {
                StatusLine(
                    when { engine.listening -> Tone.OK; engine.error -> Tone.WARN; else -> Tone.INFO },
                    engine.state,
                    engine.device.ifBlank { null },
                )
            }

            // 4. Último gesto
            StatusLine(
                Tone.INFO,
                if (lastGesture.isBlank()) "Todavía no hiciste ningún gesto" else "Último gesto: $lastGesture",
                if (lastGesture.isBlank()) "Probá deslizar con 3 dedos y fijate acá." else null,
            )
        }

        if (s.latestBeta > BuildConfig.BETA && BuildConfig.BETA > 0) UpdateBox(s.latestBeta)

        if (!s.hidePartner) PartnerCard(onHide = { Repo.updateSettings { it.copy(hidePartner = true) } })

        if (HyperOs.isXiaomi) {
            SectionCard("Para que HyperOS no lo mate") {
                Hint("1. Inicio automático: prendido.\n2. Batería: «Sin restricciones».\n3. Otros permisos: «Mostrar ventanas emergentes en segundo plano» (para abrir apps con gestos).\n4. En Ajustes → Ajustes adicionales → Atajos de gestos, apagá la captura con 3 dedos si usás 3 dedos ↓.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { HyperOs.autostart(ctx) }) { Text("Inicio automático") }
                    OutlinedButton(onClick = { HyperOs.battery(ctx) }) { Text("Batería") }
                    OutlinedButton(onClick = { HyperOs.otherPermissions(ctx) }) { Text("Otros permisos") }
                }
            }
        }
    }
}
