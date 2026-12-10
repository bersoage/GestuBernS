package app.gestuberns.ui

import app.gestuberns.R
import app.gestuberns.t
import app.gestuberns.tp

import android.app.Activity
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.core.ArgKind
import app.gestuberns.core.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** En qué paso está el selector de acción (para que el "volver" de afuera lo maneje). */
class ChooserState {
    enum class Step { MENU, LIST, APPS, SHORTCUTS, LAUNCHPADS, TEXT, QGROUPS }

    var step by mutableStateOf(Step.MENU)
    var textType by mutableStateOf(ActionType.SHELL)

    /** Un paso para atrás. false = ya estaba en el menú principal. */
    fun back(): Boolean {
        step = when (step) {
            Step.MENU -> return false
            Step.LIST, Step.APPS, Step.SHORTCUTS -> Step.MENU
            Step.LAUNCHPADS, Step.TEXT, Step.QGROUPS -> Step.LIST
        }
        return true
    }

    fun title(): String = when (step) {
        Step.MENU -> t(R.string.select_action)
        Step.LIST -> t(R.string.action)
        Step.APPS -> t(R.string.application)
        Step.SHORTCUTS -> t(R.string.shortcut)
        Step.LAUNCHPADS -> "Launchpad"
        Step.TEXT -> textType.label.removeSuffix("…")
        Step.QGROUPS -> t(R.string.qapp_group)
    }
}

/**
 * Elegir qué hace algo: Acción / Aplicación / Acceso directo / ninguno (como GMD).
 * [noneLabel] = texto de la opción "ninguno" (null = no mostrarla).
 */
@Composable
fun ActionChooser(state: ChooserState, current: ActionSpec?, noneLabel: String?, onPick: (ActionSpec) -> Unit) {
    when (state.step) {
        ChooserState.Step.MENU -> Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Hint(t(R.string.chooser_free))
            MenuRow(Icons.Filled.Bolt, t(R.string.action), t(R.string.chooser_actions_sub)) { state.step = ChooserState.Step.LIST }
            MenuRow(Icons.Filled.Apps, t(R.string.application), null) { state.step = ChooserState.Step.APPS }
            MenuRow(Icons.Filled.Link, t(R.string.shortcut), t(R.string.chooser_shortcuts_sub)) { state.step = ChooserState.Step.SHORTCUTS }
            if (noneLabel != null) {
                ListItem(
                    colors = clearItem(),
                    modifier = Modifier.clickable { onPick(ActionSpec()) },
                    leadingContent = { Icon(Icons.Filled.Close, contentDescription = null) },
                    headlineContent = { Text(noneLabel) },
                )
            }
        }
        ChooserState.Step.LIST -> ActionList(current) { type ->
            when (type.arg) {
                ArgKind.NONE -> onPick(ActionSpec(type.name))
                ArgKind.APP -> state.step = ChooserState.Step.APPS
                ArgKind.SHORTCUT -> state.step = ChooserState.Step.SHORTCUTS
                ArgKind.LAUNCHPAD -> state.step = ChooserState.Step.LAUNCHPADS
                ArgKind.QGROUP -> state.step = ChooserState.Step.QGROUPS
                else -> { state.textType = type; state.step = ChooserState.Step.TEXT }
            }
        }
        ChooserState.Step.APPS -> AppList { pkg, label -> onPick(ActionSpec(ActionType.LAUNCH_APP.name, pkg, label)) }
        ChooserState.Step.SHORTCUTS -> ShortcutList(onPick)
        ChooserState.Step.LAUNCHPADS -> LaunchpadList(onPick)
        ChooserState.Step.QGROUPS -> QGroupList(onPick)
        ChooserState.Step.TEXT -> TextArg(state.textType, current?.takeIf { it.type == state.textType.name }?.arg ?: "") { v ->
            onPick(ActionSpec(state.textType.name, v, if (state.textType.arg == ArgKind.SEARCH) "" else v))
        }
    }
}

@Composable
private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String?, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.glass(androidx.compose.foundation.shape.RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        colors = clearItem(),
        leadingContent = { IconTile(size = 40.dp) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) } },
        headlineContent = { Text(title) },
        supportingContent = if (sub != null) { { Text(sub) } } else null,
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
    )
}

@Composable
private fun LaunchpadList(onPick: (ActionSpec) -> Unit) {
    val lps = Repo.config.collectAsState().value.launchpads
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)) {
        if (lps.isEmpty()) item { Hint(t(R.string.no_launchpads)) }
        items(lps, key = { it.id }) { lp ->
            ListItem(
                colors = clearItem(),
                modifier = Modifier.clickable { onPick(ActionSpec(ActionType.LAUNCHPAD.name, lp.id, lp.name)) },
                leadingContent = { Icon(Icons.Filled.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                headlineContent = { Text(lp.name, fontWeight = FontWeight.SemiBold) },
                supportingContent = { Text(tp(R.plurals.items_n, lp.items.size, lp.items.size)) },
            )
        }
    }
}

@Composable
private fun QGroupList(onPick: (ActionSpec) -> Unit) {
    val groups = Repo.config.collectAsState().value.qappGroups
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)) {
        if (groups.isEmpty()) item {
            Hint(t(R.string.no_qapp_groups))
        }
        items(groups, key = { it.id }) { g ->
            ListItem(
                colors = clearItem(),
                modifier = Modifier.clickable { onPick(app.gestuberns.core.Qapp.groupSpec(g)) },
                leadingContent = { QappGroupIcon(g, 40.dp) },
                headlineContent = { Text(g.name, fontWeight = FontWeight.SemiBold) },
                supportingContent = { Text(tp(R.plurals.apps_n, g.packages.size, g.packages.size)) },
            )
        }
    }
}

private data class ShortcutSource(val info: ResolveInfo, val label: String)

/**
 * Accesos directos "clásicos" que ofrecen las apps (los mismos que muestra un launcher):
 * se abre la pantalla de la app para elegir (por ejemplo, qué contacto) y se guarda el resultado.
 */
@Composable
private fun ShortcutList(onPick: (ActionSpec) -> Unit) {
    val ctx = LocalContext.current
    var sources by remember { mutableStateOf<List<ShortcutSource>?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val data = res.data
        if (res.resultCode != Activity.RESULT_OK || data == null) return@rememberLauncherForActivityResult
        @Suppress("DEPRECATION")
        val target = data.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)
        if (target == null) {
            message = t(R.string.shortcut_launcher_only)
            return@rememberLauncherForActivityResult
        }
        @Suppress("DEPRECATION")
        val name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME) ?: t(R.string.shortcut)
        @Suppress("DEPRECATION")
        val bmp: Bitmap? = data.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON) ?: runCatching {
            val r = data.getParcelableExtra<Intent.ShortcutIconResource>(Intent.EXTRA_SHORTCUT_ICON_RESOURCE) ?: return@runCatching null
            val res2 = ctx.packageManager.getResourcesForApplication(r.packageName)
            val id = res2.getIdentifier(r.resourceName, null, null)
            ResourcesCompat.getDrawable(res2, id, null)?.toBitmap(192, 192)
        }.getOrNull()
        val icon = bmp?.let { IconStore.save(ctx, it) } ?: ""
        onPick(ActionSpec(ActionType.SHORTCUT.name, target.toUri(Intent.URI_INTENT_SCHEME), name, icon))
    }

    LaunchedEffect(Unit) {
        sources = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_CREATE_SHORTCUT), 0)
                .map { ShortcutSource(it, it.loadLabel(pm).toString()) }
                .sortedBy { it.label.lowercase() }
        }
    }
    Column(Modifier.fillMaxSize()) {
        message?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
        val list = sources
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)) {
                if (list.isEmpty()) item { Hint(t(R.string.no_shortcut_apps)) }
                items(list, key = { it.info.activityInfo.packageName + "/" + it.info.activityInfo.name }) { src ->
                    ListItem(
                        colors = clearItem(),
                        modifier = Modifier.clickable {
                            message = null
                            val i = Intent(Intent.ACTION_CREATE_SHORTCUT)
                                .setClassName(src.info.activityInfo.packageName, src.info.activityInfo.name)
                            runCatching { launcher.launch(i) }.onFailure { message = t(R.string.cant_open_option) }
                        },
                        leadingContent = { ResolveIcon(src.info) },
                        headlineContent = { Text(src.label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ResolveIcon(info: ResolveInfo) {
    val ctx = LocalContext.current
    var bmp by remember(info) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(info) {
        bmp = withContext(Dispatchers.IO) {
            runCatching { info.loadIcon(ctx.packageManager).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
    val b = bmp
    if (b != null) Image(b, contentDescription = null, modifier = Modifier.size(40.dp)) else Box(Modifier.size(40.dp))
}

/** Filas de lista sobre el fondo de vidrio: sin el color de fondo propio de ListItem. */
@Composable
fun clearItem() = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
