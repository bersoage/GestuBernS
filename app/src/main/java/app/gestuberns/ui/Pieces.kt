package app.gestuberns.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.core.ArgKind
import app.gestuberns.core.GestureDef
import app.gestuberns.core.describe
import app.gestuberns.engine.Gesture
import app.gestuberns.engine.Kind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------------- Piezas compartidas ----------------

@Composable
internal fun ActionList(current: ActionSpec?, onSelect: (ActionType) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)) {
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
                    colors = clearItem(),
                    modifier = Modifier.clickable { onSelect(type) },
                    leadingContent = {
                        Icon(
                            actionVector(type), contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    headlineContent = {
                        Text(
                            type.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    supportingContent = if (type.shell) {
                        { Text("Necesita root o Shizuku", style = MaterialTheme.typography.bodySmall) }
                    } else null,
                )
            }
        }
    }
}

private data class AppEntry(val pkg: String, val label: String)

@Composable
internal fun AppList(onSelect: (String, String) -> Unit) {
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
            label = { Text("Buscar app") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val shown = if (query.isBlank()) list else list.filter { it.label.contains(query, true) || it.pkg.contains(query, true) }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)) {
                items(shown, key = { it.pkg }) { app ->
                    ListItem(
                        colors = clearItem(),
                        modifier = Modifier.clickable { onSelect(app.pkg, app.label) },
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
fun AppIcon(pkg: String, size: Int = 40) {
    val ctx = LocalContext.current
    var bmp by remember(pkg) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(pkg) {
        bmp = withContext(Dispatchers.IO) {
            runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
    val b = bmp
    if (b != null) Image(b, contentDescription = null, modifier = Modifier.size(size.dp)) else Box(Modifier.size(size.dp))
}

@Composable
internal fun TextArg(type: ActionType, initial: String, onDone: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    val (label, hint) = when (type.arg) {
        ArgKind.COMMAND -> "Comando" to "Se ejecuta con root o Shizuku. Ej: svc wifi enable · am start -a android.intent.action.VIEW -d https://google.com"
        ArgKind.TASKER -> "Nombre de la tarea" to "Tal cual se llama en Tasker. Activá en Tasker: Preferencias → Varios → «Permitir acceso externo»."
        ArgKind.KEYCODE -> "Tecla" to "Nombre o número de tecla de Android. Ej: KEYCODE_CAMERA, KEYCODE_SEARCH, 27"
        ArgKind.URL -> "Dirección" to "Ej: www.lanacion.com.ar · https://maps.google.com"
        ArgKind.SEARCH -> "Qué buscar (opcional)" to "Vacío = abre el buscador para escribir. Con texto = busca eso directo en Google."
        else -> "Valor" to ""
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(type.label.removeSuffix("…"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = value, onValueChange = { value = it }, label = { Text(label) },
            singleLine = type.arg != ArgKind.COMMAND, minLines = if (type.arg == ArgKind.COMMAND) 3 else 1,
            modifier = Modifier.fillMaxWidth(),
        )
        Hint(hint)
        Button(enabled = value.isNotBlank() || type.arg == ArgKind.SEARCH, onClick = { onDone(value.trim()) }) { Text("Guardar") }
    }
}

/** El dibujito de un gesto: el movimiento dibujado y la cantidad de dedos. */
@Composable
fun GestureBadge(fingers: Int, kind: Kind?, active: Boolean = true) {
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val fg = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier.size(52.dp).background(bg, RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        GestureGlyph(kind, size = 38.dp, line = fg, dot = if (active) MaterialTheme.colorScheme.primary else fg)
        Text(
            "$fingers", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = fg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 1.dp),
        )
    }
}
