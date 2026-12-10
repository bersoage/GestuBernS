package app.gestuberns.ui

import app.gestuberns.R
import app.gestuberns.t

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
    var langDialog by remember { mutableStateOf(false) }

    fun set(change: (AppSettings) -> AppSettings) = Repo.updateSettings(change = change)

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching { ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(Repo.exportJson().toByteArray()) } != null }.getOrDefault(false)
            message = if (ok) t(R.string.backup_saved) else t(R.string.save_failed)
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            message = if (text != null && Repo.importJson(text)) t(R.string.config_restored) else t(R.string.not_g2b_backup)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(t(R.string.settings), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        message?.let { SectionCard { Text(it) } }

        // ---------------- Idioma (2026-12-10) ----------------
        // Ícono universal de idioma (globos 文 / A, pedido de Ber): se reconoce aunque el menú esté en otro idioma.
        SectionCard {
            val cur = app.gestuberns.Lang.current()
            val i = app.gestuberns.Lang.CODES.indexOf(cur).coerceAtLeast(0)
            Row(Modifier.fillMaxWidth().clickable { langDialog = true }.heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.ic_language), null, Modifier.size(30.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.language), style = MaterialTheme.typography.bodyLarge)
                    Text(if (i == 0) t(R.string.language_system) else app.gestuberns.Lang.NATIVE[i],
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
            }
        }
        if (langDialog) androidx.compose.material3.AlertDialog(
            onDismissRequest = { langDialog = false },
            icon = { androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.ic_language), null, Modifier.size(40.dp)) },
            title = { Text(t(R.string.language)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val cur = app.gestuberns.Lang.current()
                    app.gestuberns.Lang.CODES.forEachIndexed { i, code ->
                        Row(Modifier.fillMaxWidth().clickable {
                            langDialog = false
                            app.gestuberns.Lang.set(code)
                            if (android.os.Build.VERSION.SDK_INT < 33) (ctx as? android.app.Activity)?.recreate()
                        }.heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(selected = code == cur, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(if (i == 0) t(R.string.language_system) else app.gestuberns.Lang.NATIVE[i])
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { langDialog = false }) { Text(t(R.string.cancel)) } },
        )

        // ---------------- Apariencia ----------------
        SectionCard(t(R.string.appearance)) {
            Text(t(R.string.mode), style = MaterialTheme.typography.bodyLarge)
            ChoiceChips(BackgroundNames.toList(), s.background) { v -> set { it.copy(background = v) } }
            if (s.background == "AUTO") {
                Text(t(R.string.when_dark), style = MaterialTheme.typography.bodyLarge)
                ChoiceChips(DarkStyleNames.toList(), s.darkStyle) { v -> set { it.copy(darkStyle = v) } }
            }

            Text(t(R.string.accent_color), style = MaterialTheme.typography.bodyLarge)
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
                SettingSlider(t(R.string.custom_hue), "${s.customHue.roundToInt()}°", s.customHue, 0f..359f) { v ->
                    Repo.updateSettings(backup = false) { it.copy(customHue = v) }
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                SettingSwitch("Material You", t(R.string.material_you_sub), s.dynamicColor) { v -> set { it.copy(dynamicColor = v) } }
            }
        }

        // ---------------- Gestos ----------------
        SectionCard(t(R.string.gestures)) {
            SettingSlider(
                t(R.string.swipe_length), "×" + String.format(Locale.US, "%.1f", s.swipeSize),
                s.swipeSize, 0.5f..2f,
            ) { v -> Repo.updateSettings(backup = false) { it.copy(swipeSize = (v * 10).roundToInt() / 10f) } }
            Hint(t(R.string.swipe_length_sub))
            SettingSwitch(t(R.string.diag_fallback), t(R.string.diag_fallback_sub), s.diagonalFallback) { v -> set { it.copy(diagonalFallback = v) } }
            Hint(t(R.string.where_hint))
        }

        // ---------------- Aviso ----------------
        SectionCard(t(R.string.gesture_feedback)) {
            SettingSlider(t(R.string.vibration), if (s.vibration == 0) t(R.string.off_f) else "${s.vibration}%", s.vibration.toFloat(), 0f..100f) { v ->
                Repo.updateSettings(backup = false) { it.copy(vibration = (v / 5).roundToInt() * 5) }
            }
            SettingSwitch(t(R.string.show_banner), t(R.string.show_banner_sub), s.showToast) { v -> set { it.copy(showToast = v) } }
        }

        // ---------------- Motor ----------------
        SectionCard(t(R.string.engine)) {
            Text(t(R.string.permissions), style = MaterialTheme.typography.bodyLarge)
            ChoiceChips(ModePref.entries.map { it.name to it.label }, s.mode) { v -> set { it.copy(mode = v) } }
            Hint(t(R.string.perms_auto))
            Text(t(R.string.touchscreen), style = MaterialTheme.typography.bodyLarge)
            Hint(if (s.touchDevice.isBlank()) t(R.string.auto_detected) else t(R.string.manual_device, s.touchDevice))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDevice = true }) { Text(t(R.string.choose)) }
                OutlinedButton(onClick = { Brain.restartEngine(); message = t(R.string.engine_restarted) }) { Text(t(R.string.restart_engine)) }
            }
            Text(t(R.string.service_mode), style = MaterialTheme.typography.bodyLarge)
            ChoiceChips(
                listOf(
                    ServiceMode.AUTO to t(R.string.automatic),
                    ServiceMode.NO_A11Y to t(R.string.no_a11y_gmd),
                    ServiceMode.A11Y to t(R.string.with_a11y),
                ),
                s.serviceMode,
            ) { v -> set { it.copy(serviceMode = v) }; Brain.ensure(ctx) }
            Hint(
                when (s.serviceMode) {
                    ServiceMode.NO_A11Y -> t(R.string.mode_no_a11y_sub)
                    ServiceMode.A11Y -> t(R.string.mode_a11y_sub)
                    else -> t(R.string.mode_auto_sub)
                }
            )
            SettingSwitch(t(R.string.show_strips), t(R.string.show_strips_sub), s.showStrips) { v -> set { it.copy(showStrips = v) } }
            SettingSwitch(t(R.string.keep_alive), t(R.string.keep_alive_sub), s.keepAlive) { v -> set { it.copy(keepAlive = v) } }
        }

        // ---------------- Backup ----------------
        SectionCard(t(R.string.backup)) {
            SettingSwitch(t(R.string.auto_backup), t(R.string.auto_backup_sub, Repo.BACKUP_NAME), s.autoBackup) { v ->
                set { it.copy(autoBackup = v) }
                if (v) scope.launch { Repo.writeDownloadsBackup() }
            }
            Hint(t(R.string.android_backup))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { exporter.launch("gestuberns-backup.json") }) { Text(t(R.string.export)) }
                OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text(t(R.string.import_)) }
                TextButton(onClick = { confirmReset = true }) { Text(t(R.string.factory_gestures)) }
            }
        }

        // ---------------- Actualizaciones ----------------
        SectionCard(t(R.string.updates)) {
            SettingSwitch(t(R.string.check_updates), t(R.string.check_updates_sub), s.checkUpdates) { v -> set { it.copy(checkUpdates = v) } }
            SettingSwitch(t(R.string.auto_install), t(R.string.auto_install_sub), s.autoInstall) { v -> set { it.copy(autoInstall = v) } }
            val last = if (s.lastUpdateCheck == 0L) "nunca" else SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(s.lastUpdateCheck))
            Hint(t(R.string.installed_version, BuildConfig.VERSION_NAME, last))
            OutlinedButton(enabled = !checking, onClick = {
                checking = true
                scope.launch {
                    val latest = Updater.latestBeta()
                    checking = false
                    if (latest == null) { message = t(R.string.github_failed); return@launch }
                    Repo.updateSettings(backup = false) { it.copy(lastUpdateCheck = System.currentTimeMillis(), latestBeta = latest) }
                    message = if (latest > BuildConfig.BETA) t(R.string.new_beta, latest) else t(R.string.up_to_date)
                }
            }) { Text(if (checking) t(R.string.searching) else t(R.string.check_now)) }
            if (s.latestBeta > BuildConfig.BETA) UpdateBox(s.latestBeta)
        }

        if (s.hidePartner) PartnerCard()

        SectionCard(t(R.string.about)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("GestuBernS", fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text(t(R.string.version_n, BuildConfig.VERSION_NAME), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(t(R.string.created_by), modifier = Modifier.padding(top = 8.dp))
                    Text(t(R.string.made_in), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Hint(t(R.string.qapp_about))
                    TextButton(onClick = { Updater.openInBrowser(ctx, Updater.REPO_URL) }, contentPadding = PaddingValues(0.dp)) {
                        Text(t(R.string.see_github_project))
                    }
                    TextButton(onClick = { Updater.openInBrowser(ctx, "https://github.com/bersoage/GestuBernS/issues") }, contentPadding = PaddingValues(0.dp)) {
                        Text(t(R.string.translation_help))
                    }
                }
                Spacer(Modifier.width(14.dp))
                AppLogo(120.dp)
            }
        }

        // Apoyo (2026-12-10, mismo texto que FlareBelt beta 117): solo acá, sin avisos ni recordatorios (REGLAS.md, regla 6).
        SectionCard(Apoyo.title("GestuBernS")) {
            Text(Apoyo.text("GestuBernS"))
            ApoyoButtons(Modifier.padding(top = 8.dp))
            Hint(Apoyo.where)
        }
    }

    if (pickDevice) {
        AlertDialog(
            onDismissRequest = { pickDevice = false },
            title = { Text(t(R.string.touchscreen)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { set { it.copy(touchDevice = "") }; pickDevice = false }) { Text(t(R.string.detect_auto)) }
                    if (devices.isEmpty()) Hint(t(R.string.no_devices_yet))
                    devices.forEach { d ->
                        TextButton(onClick = { set { it.copy(touchDevice = d.path) }; pickDevice = false }) {
                            Text("${d.name} (${d.path})" + if (d.path == s.touchDevice) " ✓" else "")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickDevice = false }) { Text(t(R.string.close)) } },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(t(R.string.factory_q)) },
            text = { Text(t(R.string.factory_text)) },
            confirmButton = {
                TextButton(onClick = {
                    Repo.update { it.copy(items = Defaults.items) }
                    confirmReset = false
                    message = t(R.string.gestures_restored)
                }) { Text(t(R.string.yes_restore)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(t(R.string.cancel)) } },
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
            selected -> Icon(Icons.Filled.Check, contentDescription = t(R.string.selected), tint = Color.Black.copy(alpha = 0.7f))
            icon -> Icon(Icons.Filled.Palette, contentDescription = t(R.string.custom_color), tint = Color.Black.copy(alpha = 0.6f))
        }
    }
}
