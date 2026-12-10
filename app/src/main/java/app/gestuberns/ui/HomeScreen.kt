package app.gestuberns.ui

import app.gestuberns.R
import app.gestuberns.t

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
            message = if (text != null && Repo.importJson(text)) t(R.string.config_restored) else t(R.string.not_g2b_backup)
            showRestore = false
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(t(R.string.status), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Text(
                t(R.string.tagline, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        message?.let { SectionCard { Text(it) } }

        if (showRestore) {
            SectionCard(t(R.string.restore_q)) {
                Hint(t(R.string.restore_q_text))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text(t(R.string.load_backup)) }
                    TextButton(onClick = { showRestore = false }) { Text(t(R.string.start_fresh)) }
                }
            }
        }

        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.gestures_enabled), style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            !s.enabled -> t(R.string.off_pl)
                            s.paused -> t(R.string.paused_by_action)
                            else -> t(R.string.working_all_apps)
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = s.enabled, onCheckedChange = { v -> Repo.updateSettings { it.copy(enabled = v, paused = false) } })
            }
            if (s.paused) {
                OutlinedButton(onClick = { Repo.updateSettings(backup = false) { it.copy(paused = false) } }) { Text(t(R.string.resume_gestures)) }
            }
        }

        SectionCard(t(R.string.status)) {
            // 1. Permisos
            when (mode) {
                Mode.ROOT -> StatusLine(Tone.OK, t(R.string.engine_root))
                Mode.SHIZUKU -> StatusLine(Tone.OK, t(R.string.engine_shizuku), t(R.string.shizuku_reboot))
                Mode.NONE -> StatusLine(
                    Tone.WARN, t(R.string.no_root_shizuku),
                    if (shizukuRunning) t(R.string.shizuku_needs_perm)
                    else t(R.string.needs_root_text),
                )
            }
            if (mode == Mode.NONE) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (shizukuRunning) Button(onClick = { Shell.requestShizukuPermission() }) { Text(t(R.string.grant_shizuku)) }
                    OutlinedButton(onClick = {
                        scope.launch {
                            message = t(R.string.asking_root)
                            val ok = withContext(Dispatchers.IO) { Shell.hasRoot(force = true) }
                            message = if (ok) t(R.string.root_granted) else t(R.string.no_root_denied)
                            if (ok) Brain.restartEngine()
                            refresh++
                        }
                    }) { Text(t(R.string.ask_root)) }
                }
            }

            // 2. Servicio (con o sin accesibilidad)
            val sm = s.serviceMode
            val viaA11y = a11yRunning && sm != ServiceMode.NO_A11Y
            when {
                !s.enabled -> Unit
                viaA11y && mode == Mode.NONE -> StatusLine(
                    Tone.OK, t(R.string.a11y_active),
                    t(R.string.a11y_only_edges),
                )
                viaA11y -> StatusLine(Tone.OK, t(R.string.a11y_active))
                fgsRunning -> StatusLine(
                    Tone.OK, t(R.string.service_no_a11y),
                    t(R.string.service_no_a11y_text),
                )
                else -> StatusLine(
                    Tone.WARN, t(R.string.service_off),
                    when {
                        mode != Mode.NONE && sm != ServiceMode.A11Y -> t(R.string.tap_start)
                        a11yOn -> t(R.string.a11y_stopped)
                        else -> t(R.string.a11y_needed)
                    },
                )
            }
            if (s.enabled && !viaA11y && !fgsRunning) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mode != Mode.NONE && sm != ServiceMode.A11Y) {
                        Button(onClick = { Brain.ensure(ctx); message = t(R.string.starting_service); refresh++ }) { Text(t(R.string.start)) }
                    }
                    if (sm != ServiceMode.NO_A11Y) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                val ok = mode != Mode.NONE && withContext(Dispatchers.IO) { A11y.enableWithShell(ctx, mode) }
                                if (!ok) {
                                    message = t(R.string.a11y_howto)
                                    A11y.openSettings(ctx)
                                } else message = t(R.string.a11y_enabled_with, mode.label)
                                refresh++
                            }
                        }) { Text(t(R.string.use_a11y)) }
                    }
                    OutlinedButton(onClick = { HyperOs.appInfo(ctx) }) { Text(t(R.string.app_info)) }
                }
            }
            if (s.enabled && fgsRunning && !a11yRunning && sm == ServiceMode.AUTO) {
                Hint(t(R.string.a11y_optional))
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
                if (lastGesture.isBlank()) t(R.string.no_gesture_yet) else t(R.string.last_gesture_named, lastGesture),
                if (lastGesture.isBlank()) t(R.string.try_3f) else null,
            )
        }

        if (s.latestBeta > BuildConfig.BETA && BuildConfig.BETA > 0) UpdateBox(s.latestBeta)

        if (!s.hidePartner) PartnerCard(onHide = { Repo.updateSettings { it.copy(hidePartner = true) } })

        if (HyperOs.isXiaomi) {
            SectionCard(t(R.string.hyperos_title)) {
                Hint(t(R.string.hyperos_steps))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = { HyperOs.autostart(ctx) }) { Text(t(R.string.autostart)) }
                    OutlinedButton(onClick = { HyperOs.battery(ctx) }) { Text(t(R.string.battery)) }
                    OutlinedButton(onClick = { HyperOs.otherPermissions(ctx) }) { Text(t(R.string.other_perms)) }
                }
            }
        }
    }
}
