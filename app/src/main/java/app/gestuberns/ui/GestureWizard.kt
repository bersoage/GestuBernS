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
import androidx.compose.foundation.layout.statusBarsPadding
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

private enum class Step { FINGERS, KIND, ACTION, APPS, TEXT }

/**
 * NUEVO gesto en tres pasos: ¿cuántos dedos? → ¿qué movimiento? → ¿qué acción?
 * Con [editing] arranca directo en la acción, pero se puede volver atrás y cambiar todo.
 */
@Composable
fun GestureWizard(
    editing: GestureDef?,
    existing: List<GestureDef>,
    onDismiss: () -> Unit,
    onSave: (GestureDef) -> Unit,
    onDelete: () -> Unit,
) {
    var fingers by remember { mutableIntStateOf(editing?.fingers ?: 3) }
    var kind by remember { mutableStateOf(editing?.kindOrNull) }
    var step by remember { mutableStateOf(if (editing != null && editing.kindOrNull != null) Step.ACTION else Step.FINGERS) }
    var textType by remember { mutableStateOf(ActionType.SHELL) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun back() {
        step = when (step) {
            Step.FINGERS -> { onDismiss(); Step.FINGERS }
            Step.KIND -> Step.FINGERS
            Step.ACTION -> Step.KIND
            Step.APPS, Step.TEXT -> Step.ACTION
        }
    }

    fun save(spec: ActionSpec) {
        val k = kind ?: return
        onSave(GestureDef(fingers, k.name, spec, enabled = editing?.enabled ?: true))
    }

    val currentAction = editing?.takeIf { it.fingers == fingers && it.kind == kind?.name }?.action
        ?: existing.firstOrNull { it.fingers == fingers && it.kind == kind?.name }?.action

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                BackHandler { back() }

                // ---- Encabezado ----
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                    Column(Modifier.weight(1f)) {
                        Text(if (editing == null) "Nuevo gesto" else "Editar gesto", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        val n = when (step) { Step.FINGERS -> 1; Step.KIND -> 2; else -> 3 }
                        val summary = buildList {
                            if (step != Step.FINGERS) add("$fingers dedos")
                            if (step != Step.FINGERS && step != Step.KIND) kind?.let { add("${it.symbol} ${it.label}") }
                        }.joinToString(" · ")
                        Text(
                            "Paso $n de 3" + if (summary.isNotEmpty()) "  ·  $summary" else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (editing != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Borrar gesto", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                when (step) {
                    Step.FINGERS -> FingersStep(fingers) { fingers = it; step = Step.KIND }
                    Step.KIND -> KindStep(fingers, kind, existing.filter { it.key != editing?.key }) { kind = it; step = Step.ACTION }
                    Step.ACTION -> ActionList(currentAction) { type ->
                        when (type.arg) {
                            ArgKind.NONE -> save(ActionSpec(type.name))
                            ArgKind.APP -> step = Step.APPS
                            else -> { textType = type; step = Step.TEXT }
                        }
                    }
                    Step.APPS -> AppList { pkg, label -> save(ActionSpec(ActionType.LAUNCH_APP.name, pkg, label)) }
                    Step.TEXT -> TextArg(textType, currentAction?.takeIf { it.type == textType.name }?.arg ?: "") { v ->
                        save(ActionSpec(textType.name, v, v))
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar este gesto?") },
            text = { Text(editing?.action?.describe() ?: "") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

// ---------------- Paso 1: dedos ----------------

@Composable
private fun FingersStep(selected: Int, onPick: (Int) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("¿Con cuántos dedos?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        (Gesture.MIN_FINGERS..Gesture.MAX_FINGERS).forEach { n ->
            val sel = n == selected
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onPick(n) },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.width(120.dp)) {
                        repeat(n) { Box(Modifier.size(16.dp).background(MaterialTheme.colorScheme.primary, CircleShape)) }
                    }
                    Column {
                        Text("$n dedos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        if (n == 2) Hint("Ojo: choca con el zoom y el scroll de las apps")
                    }
                }
            }
        }
    }
}

// ---------------- Paso 2: movimiento ----------------

@Composable
private fun KindStep(fingers: Int, selected: Kind?, others: List<GestureDef>, onPick: (Kind) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("¿Qué movimiento?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (fingers == 3) Hint("HyperOS usa 3 dedos ↓ para la captura: si lo usás acá, apagalo en Ajustes → Ajustes adicionales → Atajos de gestos.")
            }
        }
        items(Kind.entries.toList(), key = { it.name }) { k ->
            val used = others.firstOrNull { it.fingers == fingers && it.kind == k.name }
            val sel = k == selected
            Card(
                modifier = Modifier.fillMaxWidth().clickable { onPick(k) },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                ),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(k.symbol, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(k.label, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, minLines = 2, maxLines = 2)
                    if (used != null) {
                        Text(
                            "En uso", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Hint("Si elegís uno «En uso», el gesto nuevo reemplaza al anterior.")
        }
    }
}

// ---------------- Paso 3: acción ----------------

@Composable
private fun ActionList(current: ActionSpec?, onSelect: (ActionType) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                "¿Qué hace?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp),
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
private fun AppList(onSelect: (String, String) -> Unit) {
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
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { it.pkg }) { app ->
                    ListItem(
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
private fun TextArg(type: ActionType, initial: String, onDone: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    val (label, hint) = when (type.arg) {
        ArgKind.COMMAND -> "Comando" to "Se ejecuta con root o Shizuku. Ej: svc wifi enable · am start -a android.intent.action.VIEW -d https://google.com"
        ArgKind.TASKER -> "Nombre de la tarea" to "Tal cual se llama en Tasker. Activá en Tasker: Preferencias → Varios → «Permitir acceso externo»."
        ArgKind.KEYCODE -> "Tecla" to "Nombre o número de tecla de Android. Ej: KEYCODE_CAMERA, KEYCODE_SEARCH, 27"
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
        Button(enabled = value.isNotBlank(), onClick = { onDone(value.trim()) }) { Text("Guardar") }
    }
}

/** El dibujito de un gesto: el símbolo del movimiento y la cantidad de dedos. */
@Composable
fun GestureBadge(fingers: Int, kind: Kind?, active: Boolean = true) {
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val fg = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier.size(52.dp).background(bg, RoundedCornerShape(14.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(kind?.symbol ?: "?", style = MaterialTheme.typography.headlineSmall, color = fg)
        Text(
            "$fingers", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = fg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 5.dp, bottom = 2.dp),
        )
    }
}
