package app.gestuberns.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.core.ArgKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AppEntry(val pkg: String, val label: String)

private sealed interface Step {
    data object List : Step
    data object Apps : Step
    data class Text(val type: ActionType) : Step
}

/** Pantalla para elegir qué hace un gesto. */
@Composable
fun ActionPicker(title: String, current: ActionSpec?, onDismiss: () -> Unit, onPick: (ActionSpec?) -> Unit) {
    var step by remember { mutableStateOf<Step>(Step.List) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                BackHandler { if (step == Step.List) onDismiss() else step = Step.List }
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (step == Step.List) onDismiss() else step = Step.List }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                    Column {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            when (val st = step) {
                                Step.List -> "Elegí la acción"
                                Step.Apps -> "Elegí la app"
                                is Step.Text -> st.type.label.removeSuffix("…")
                            },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                when (val st = step) {
                    Step.List -> ActionList(current) { type ->
                        when (type.arg) {
                            ArgKind.NONE -> onPick(if (type == ActionType.NONE) null else ActionSpec(type.name))
                            ArgKind.APP -> step = Step.Apps
                            else -> step = Step.Text(type)
                        }
                    }
                    Step.Apps -> AppList { app -> onPick(ActionSpec(ActionType.LAUNCH_APP.name, app.pkg, app.label)) }
                    is Step.Text -> TextArg(st.type, current?.takeIf { it.type == st.type.name }?.arg ?: "") { value ->
                        onPick(ActionSpec(st.type.name, value, value))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionList(current: ActionSpec?, onSelect: (ActionType) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            ListItem(
                modifier = Modifier.clickable { onSelect(ActionType.NONE) },
                headlineContent = { Text("Nada (quitar)", color = MaterialTheme.colorScheme.error) },
            )
        }
        ActionType.groups.forEach { group ->
            item(key = "h-$group") {
                Text(
                    group, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            items(ActionType.entries.filter { it.group == group }, key = { it.name }) { type ->
                val selected = current?.type == type.name
                ListItem(
                    modifier = Modifier.clickable { onSelect(type) },
                    headlineContent = {
                        Text(type.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    },
                    supportingContent = if (type.shell) {
                        { Text("Necesita root o Shizuku", style = MaterialTheme.typography.bodySmall) }
                    } else null,
                )
            }
        }
    }
}

@Composable
private fun AppList(onSelect: (AppEntry) -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(i, 0)
                .map { AppEntry(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .distinctBy { it.pkg }
                .sortedBy { it.label.lowercase() }
        }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            label = { Text("Buscar") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val shown = if (query.isBlank()) list else list.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.pkg }) { app ->
                    ListItem(
                        modifier = Modifier.clickable { onSelect(app) },
                        leadingContent = { AppIcon(app.pkg) },
                        headlineContent = { Text(app.label) },
                        supportingContent = { Text(app.pkg, style = MaterialTheme.typography.bodySmall) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIcon(pkg: String) {
    val ctx = LocalContext.current
    var bmp by remember(pkg) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(pkg) {
        bmp = withContext(Dispatchers.IO) {
            runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
    val b = bmp
    if (b != null) Image(b, contentDescription = null, modifier = Modifier.size(40.dp)) else Box(Modifier.size(40.dp))
}

@Composable
private fun TextArg(type: ActionType, initial: String, onDone: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    val (label, hint) = when (type.arg) {
        ArgKind.COMMAND -> "Comando" to "Se ejecuta con root o Shizuku. Ej: svc wifi enable · am start -a android.intent.action.VIEW -d https://google.com"
        ArgKind.TASKER -> "Nombre de la tarea" to "Tal cual se llama en Tasker. Activá en Tasker: Preferencias → Varios → «Permitir acceso externo»."
        ArgKind.KEYCODE -> "Tecla" to "Nombre o número de tecla de Android. Ej: KEYCODE_CAMERA, KEYCODE_SEARCH, 27"
        else -> "Valor" to ""
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = value, onValueChange = { value = it }, label = { Text(label) },
            singleLine = type.arg != ArgKind.COMMAND, minLines = if (type.arg == ArgKind.COMMAND) 3 else 1,
            modifier = Modifier.fillMaxWidth(),
        )
        Hint(hint)
        Button(enabled = value.isNotBlank(), onClick = { onDone(value.trim()) }) { Text("Guardar") }
    }
}
