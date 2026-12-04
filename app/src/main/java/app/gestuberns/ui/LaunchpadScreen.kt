package app.gestuberns.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.core.Folder
import app.gestuberns.core.Launchpad
import app.gestuberns.core.LpItem
import app.gestuberns.core.LpKind
import app.gestuberns.core.LpPosition
import app.gestuberns.core.Repo
import app.gestuberns.core.describe
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private fun openLaunchpad(ctx: Context, id: String) {
    runCatching {
        ctx.startActivity(Intent(ctx, LaunchpadActivity::class.java).putExtra("id", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Pestaña Launchpad: tus launchpads y carpetas. */
@Composable
fun LaunchpadScreen() {
    val ctx = LocalContext.current
    val config by Repo.config.collectAsState()
    var editLp by rememberSaveable { mutableStateOf<String?>(null) }
    var editFolder by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Launchpad", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Hint("Una ventana flotante con tus apps, accesos directos, acciones y carpetas. Para abrirlo con un gesto: Gestos → NUEVO → Acción → Abrir launchpad.")
            }
        }
        itemsIndexed(config.launchpads, key = { _, lp -> lp.id }) { _, lp ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { editLp = lp.id },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(lp.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${lp.items.count { it.kind != LpKind.NEWLINE }} ítems · ${lp.columns}×${lp.rows} · ${LpPosition.of(lp.position).label.lowercase()}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { openLaunchpad(ctx, lp.id) }) { Text("Probar") }
                }
            }
        }
        item {
            OutlinedButton(onClick = {
                val lp = Launchpad(name = "Launchpad ${config.launchpads.size + 1}")
                Repo.saveLaunchpad(lp); editLp = lp.id
            }) {
                Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Nuevo launchpad")
            }
        }
        item { QappGroupsCard() }
        item {
            Text(
                "Carpetas", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp),
            )
            Hint("Una carpeta se puede poner en varios launchpads a la vez.")
        }
        itemsIndexed(config.folders, key = { _, f -> f.id }) { _, f ->
            ListItem(
                modifier = Modifier.clickable { editFolder = f.id },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                leadingContent = { FolderIcon(40.dp, f.icon) },
                headlineContent = { Text(f.name) },
                supportingContent = { Text("${f.items.size} ítems") },
            )
        }
        item {
            OutlinedButton(onClick = {
                val f = Folder(name = "Carpeta ${config.folders.size + 1}")
                Repo.saveFolder(f); editFolder = f.id
            }) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Nueva carpeta")
            }
        }
    }

    editLp?.let { id ->
        val lp = config.launchpad(id)
        if (lp == null) editLp = null
        else LaunchpadEditor(lp, config.folders, onDismiss = { editLp = null }, onEditFolder = { editFolder = it })
    }
    editFolder?.let { id ->
        val f = config.folder(id)
        if (f == null) editFolder = null
        else FolderEditor(f, onDismiss = { editFolder = null })
    }
}

// ======================================================================
// Grupos de Q'App
// ======================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QappGroupsCard() {
    val ctx = LocalContext.current
    val config by Repo.config.collectAsState()
    val groups = config.qappGroups
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
        val g = text?.let { app.gestuberns.core.Qapp.parseGroups(it) }
        message = if (g == null) "Ese archivo no es un backup de Q'app." else {
            app.gestuberns.core.Qapp.store(g); "Listo: ${g.size} grupos importados."
        }
    }
    SectionCard("Grupos de Q'app ❄️") {
        Hint(
            "Traé tus grupos de Q'app para abrirlos desde el launchpad (abajo de todo, con las filas que elijas) " +
                "o con un gesto (Acción → Grupo de Q'app). Al tocarlos, Q'app descongela y abre las apps."
        )
        if (groups.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                groups.take(6).forEach { QappGroupIcon(it, 40.dp) }
            }
            val fecha = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date(config.qappSyncedAt))
            Hint("${groups.size} grupos · actualizados $fecha. Con root se actualizan solos al abrir el launchpad.")
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(enabled = !busy, onClick = {
                busy = true; message = "Leyendo Q'app con root…"
                scope.launch {
                    val (g, why) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.gestuberns.core.Qapp.readWithRootDetailed() }
                    busy = false
                    message = if (g != null) { app.gestuberns.core.Qapp.store(g); "Listo: ${g.size} grupos importados." } else why
                }
            }) { Text(if (groups.isEmpty()) "Importar grupos" else "Actualizar") }
            OutlinedButton(onClick = { picker.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Desde un backup de Q'app") }
        }
        if (!app.gestuberns.core.Partner.installed(ctx)) {
            TextButton(onClick = { app.gestuberns.core.Partner.open(ctx) }) { Text("¿No tenés Q'app? Conseguila gratis") }
        }
    }
}

// ======================================================================
// Editor de un launchpad
// ======================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LaunchpadEditor(initial: Launchpad, folders: List<Folder>, onDismiss: () -> Unit, onEditFolder: (String) -> Unit) {
    val ctx = LocalContext.current
    var d by remember(initial.id) { mutableStateOf(initial) }
    var design by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun save() = Repo.saveLaunchpad(d)

    EditorDialog(
        title = d.name,
        onBack = { save(); onDismiss() },
        actions = {
            TextButton(onClick = { save(); onDismiss() }) {
                Icon(Icons.Filled.Check, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Guardar")
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Más") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Probar") }, onClick = { menu = false; save(); openLaunchpad(ctx, d.id) })
                    DropdownMenuItem(
                        text = { Text("Borrar launchpad") },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        onClick = { menu = false; confirmDelete = true },
                    )
                }
            }
        },
    ) {
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tab("Ítems", !design, Modifier.weight(1f)) { design = false }
            Tab("Tamaño y diseño", design, Modifier.weight(1f)) { design = true }
        }
        Spacer(Modifier.height(10.dp))
        if (!design) {
            ItemsEditor(
                items = d.items, folders = folders, allowFolders = true,
                header = {
                    OutlinedTextField(
                        value = d.name, onValueChange = { d = d.copy(name = it) }, singleLine = true,
                        label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(),
                    )
                },
                onEditFolder = { save(); onEditFolder(it) },
                onChange = { d = d.copy(items = it) },
            )
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionCard("Grilla") {
                    SettingSlider("Columnas", "${d.columns}", d.columns.toFloat(), 2f..8f, steps = 5) { d = d.copy(columns = it.roundToInt()) }
                    SettingSlider("Filas visibles", "${d.rows}", d.rows.toFloat(), 1f..10f, steps = 8) { d = d.copy(rows = it.roundToInt()) }
                    Hint("Si hay más ítems que filas, se desplaza.")
                    SettingSlider("Apps recientes", if (d.recents == 0) "Sin fila" else "${d.recents}", d.recents.toFloat(), 0f..10f, steps = 9) { d = d.copy(recents = it.roundToInt()) }
                }
                SectionCard("Grupos de Q'app (abajo de todo)") {
                    SettingSlider("Filas", if (d.qappRows == 0) "No mostrar" else "${d.qappRows}", d.qappRows.toFloat(), 0f..6f, steps = 5) { d = d.copy(qappRows = it.roundToInt()) }
                    val all = Repo.config.value.qappGroups
                    if (all.isEmpty()) Hint("Primero importá los grupos de Q'app (en la pestaña Launchpad).")
                    else if (d.qappRows > 0) {
                        Text("Color de la franja", style = MaterialTheme.typography.bodyLarge)
                        ColorRow(QappColors, d.qappColor) { d = d.copy(qappColor = it) }
                        Hint(if (d.qappGroupIds.isEmpty()) "Se muestran todos los grupos. Destildá los que no quieras en este launchpad." else "${d.qappGroupIds.size} de ${all.size} grupos en este launchpad.")
                        all.forEach { g ->
                            val on = d.qappGroupIds.isEmpty() || g.id in d.qappGroupIds
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    val cur = if (d.qappGroupIds.isEmpty()) all.map { it.id } else d.qappGroupIds
                                    val next = if (on) cur - g.id else (cur + g.id)
                                    // en el orden de Q'App; si quedan todos, se guarda vacío (= todos, incluso los nuevos)
                                    val ordered = all.map { it.id }.filter { it in next }
                                    d = d.copy(qappGroupIds = if (ordered.size == all.size) emptyList() else ordered)
                                }.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                androidx.compose.material3.Checkbox(checked = on, onCheckedChange = null)
                                Spacer(Modifier.width(8.dp))
                                QappGroupIcon(g, 32.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(g.name)
                            }
                        }
                    }
                }
                SectionCard("Tamaño") {
                    SettingSlider("Ancho de la ventana", "${d.widthPct}%", d.widthPct.toFloat(), 40f..100f) { d = d.copy(widthPct = it.roundToInt()) }
                    SettingSlider("Tamaño de los íconos", "${d.iconSize}dp", d.iconSize.toFloat(), 28f..80f) { d = d.copy(iconSize = it.roundToInt()) }
                    SettingSwitch("Mostrar nombres", null, d.showLabels) { d = d.copy(showLabels = it) }
                    if (d.showLabels) SettingSlider("Tamaño del texto", "${d.labelSize}sp", d.labelSize.toFloat(), 8f..18f, steps = 9) { d = d.copy(labelSize = it.roundToInt()) }
                    SettingSlider("Espacio entre ítems", "${d.spacing}dp", d.spacing.toFloat(), 0f..24f) { d = d.copy(spacing = it.roundToInt()) }
                    SettingSlider("Margen interno", "${d.padding}dp", d.padding.toFloat(), 4f..32f) { d = d.copy(padding = it.roundToInt()) }
                    SettingSlider("Esquinas redondeadas", "${d.corner}dp", d.corner.toFloat(), 0f..40f) { d = d.copy(corner = it.roundToInt()) }
                }
                SectionCard("Posición") {
                    ChoiceChips(LpPosition.entries.map { it.name to it.label }, d.position) { d = d.copy(position = it) }
                }
                SectionCard("Colores") {
                    Text("Fondo", style = MaterialTheme.typography.bodyLarge)
                    ColorRow(BgColors, d.bgColor) { d = d.copy(bgColor = it) }
                    SettingSlider("Opacidad del fondo", "${d.bgOpacity}%", d.bgOpacity.toFloat(), 0f..100f) { d = d.copy(bgOpacity = it.roundToInt()) }
                    Text("Texto e íconos de acción", style = MaterialTheme.typography.bodyLarge)
                    ColorRow(TextColors, d.textColor) { d = d.copy(textColor = it) }
                    SettingSwitch("Oscurecer lo de atrás", null, d.dim) { d = d.copy(dim = it) }
                    SettingSwitch("Animación al abrir", null, d.animation) { d = d.copy(animation = it) }
                }
                Button(onClick = { save(); openLaunchpad(ctx, d.id) }) { Text("Probar cómo queda") }
                Spacer(Modifier.height(120.dp))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar «${d.name}»?") },
            text = { Text("Los gestos que lo abrían van a dejar de hacer algo. Las carpetas no se borran.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; Repo.deleteLaunchpad(d.id); onDismiss() }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

private val BgColors = listOf(
    0xFF1C1D22, 0xFFF2F2F2, 0xFFFFFFFF, 0xFFFFF3D6, 0xFFFFD36B, 0xFF1E1E1E, 0xFF000000, 0xFF0C1830, 0xFF2F5E8E, 0xFF2E4A3A, 0xFF4A2E4A,
)
private val QappColors = listOf(
    0xFF302A3D, 0xFFECE3F5, 0xFFCDB4F7, 0xFF1F4268, 0xFF16324F, 0xFF3478D4, 0xFFD6E4F5, 0xFFECF6FF, 0xFF12463A, 0xFF3A2A6B, 0xFF6B2E12, 0xFF5A4300, 0xFF2A3646,
)

private val TextColors = listOf(
    0xFFF4EFE3, 0xFF222222, 0xFF000000, 0xFFFFFFFF, 0xFF8A8A8A, 0xFFFFC107, 0xFFFF8F00, 0xFF3FD0F5, 0xFF8FD39A,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorRow(colors: List<Long>, selected: Long, onPick: (Long) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEach { c ->
            val sel = c == selected
            Box(
                Modifier.size(38.dp).background(Color(c), CircleShape)
                    .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable { onPick(c) },
                contentAlignment = Alignment.Center,
            ) {
                if (sel) Icon(Icons.Filled.Check, contentDescription = null, tint = if (Color(c).luminance() > 0.5f) Color.Black else Color.White)
            }
        }
    }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

// ======================================================================
// Editor de una carpeta
// ======================================================================

@Composable
private fun FolderEditor(initial: Folder, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var f by remember(initial.id) { mutableStateOf(initial) }
    var confirmDelete by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) IconStore.saveFromUri(ctx, uri)?.let { f = f.copy(icon = it) }
    }

    EditorDialog(
        title = f.name,
        onBack = { Repo.saveFolder(f); onDismiss() },
        actions = {
            TextButton(onClick = { Repo.saveFolder(f); onDismiss() }) {
                Icon(Icons.Filled.Check, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Guardar")
            }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Borrar carpeta", tint = MaterialTheme.colorScheme.error) }
        },
    ) {
        ItemsEditor(
            items = f.items, folders = emptyList(), allowFolders = false,
            header = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = f.name, onValueChange = { f = f.copy(name = it) }, singleLine = true,
                        label = { Text("Nombre de la carpeta") }, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FolderIcon(44.dp, f.icon)
                        OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Cambiar ícono") }
                        if (f.icon.isNotBlank()) TextButton(onClick = { f = f.copy(icon = "") }) { Text("Original") }
                    }
                }
            },
            onEditFolder = {},
            onChange = { f = f.copy(items = it) },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar la carpeta «${f.name}»?") },
            text = { Text("Se saca de todos los launchpads donde esté.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; Repo.deleteFolder(f.id); onDismiss() }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

// ======================================================================
// Lista de ítems (launchpad o carpeta)
// ======================================================================

private enum class AddKind { ACTION, APP, SHORTCUT }

@Composable
private fun ItemsEditor(
    items: List<LpItem>,
    folders: List<Folder>,
    allowFolders: Boolean,
    header: @Composable () -> Unit,
    onEditFolder: (String) -> Unit,
    onChange: (List<LpItem>) -> Unit,
) {
    val ctx = LocalContext.current
    var addMenu by remember { mutableStateOf(false) }
    var chooserFor by remember { mutableStateOf<AddKind?>(null) }
    /** Ítem al que se le cambia la acción (null = se agrega uno nuevo). */
    var replacing by remember { mutableStateOf<String?>(null) }
    var pickFolder by remember { mutableStateOf(false) }
    var newLine by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LpItem?>(null) }

    fun move(i: Int, delta: Int) {
        val j = i + delta
        if (j !in items.indices) return
        onChange(items.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t })
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item { header() }
        item {
            Hint("Tocá un ítem para cambiarle el nombre, el ícono o la acción. Con las flechas lo movés.")
        }
        itemsIndexed(items, key = { _, it -> it.id }) { i, it ->
            val folder = if (it.kind == LpKind.FOLDER) folders.firstOrNull { f -> f.id == it.folderId } else null
            ListItem(
                modifier = Modifier.clickable { if (it.kind == LpKind.NEWLINE) editing = it else editing = it },
                colors = ListItemDefaults.colors(
                    containerColor = if (it.kind == LpKind.NEWLINE) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
                ),
                leadingContent = {
                    when (it.kind) {
                        LpKind.FOLDER -> FolderIcon(40.dp, it.icon.ifBlank { folder?.icon ?: "" })
                        LpKind.NEWLINE -> Icon(Icons.Filled.HorizontalRule, contentDescription = null, modifier = Modifier.size(40.dp))
                        else -> ActionIcon(it.action, 40.dp, customIcon = it.icon)
                    }
                },
                headlineContent = {
                    Text(
                        when (it.kind) {
                            LpKind.FOLDER -> it.label.ifBlank { folder?.name ?: "Carpeta borrada" }
                            LpKind.NEWLINE -> it.label.ifBlank { "— nueva línea —" }
                            else -> it.label.ifBlank { it.action.label.takeIf { l -> ActionType.of(it.action.type) == ActionType.LAUNCH_APP && l.isNotBlank() } ?: it.action.describe() }
                        },
                        fontWeight = if (it.kind == LpKind.NEWLINE) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
                supportingContent = {
                    Text(
                        when (it.kind) {
                            LpKind.FOLDER -> "Carpeta · ${folder?.items?.size ?: 0} ítems"
                            LpKind.NEWLINE -> "Empieza una sección nueva"
                            else -> when (ActionType.of(it.action.type)) {
                                ActionType.LAUNCH_APP -> "Aplicación"
                                ActionType.SHORTCUT -> "Acceso directo"
                                else -> "Acción"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                trailingContent = {
                    Row {
                        IconButton(onClick = { move(i, -1) }, enabled = i > 0) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Subir") }
                        IconButton(onClick = { move(i, 1) }, enabled = i < items.lastIndex) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Bajar") }
                    }
                },
            )
        }
        item {
            Button(onClick = { addMenu = true }, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Agregar")
            }
        }
    }

    // ---- Agregar: Acción / Acceso directo / Aplicación / Carpeta / Nueva línea ----
    if (addMenu) {
        AlertDialog(
            onDismissRequest = { addMenu = false },
            title = { Text("Agregar") },
            text = {
                Column {
                    AddRow(Icons.Filled.Bolt, "Acción") { addMenu = false; replacing = null; chooserFor = AddKind.ACTION }
                    AddRow(Icons.Filled.Link, "Acceso directo") { addMenu = false; replacing = null; chooserFor = AddKind.SHORTCUT }
                    AddRow(Icons.Filled.Apps, "Aplicación") { addMenu = false; replacing = null; chooserFor = AddKind.APP }
                    if (allowFolders) AddRow(Icons.Filled.CreateNewFolder, "Carpeta") { addMenu = false; pickFolder = true }
                    AddRow(Icons.Filled.HorizontalRule, "— Nueva línea —") { addMenu = false; newLine = true }
                }
            },
            confirmButton = { TextButton(onClick = { addMenu = false }) { Text("Cancelar") } },
        )
    }

    chooserFor?.let { kind ->
        ChooserDialog(
            start = when (kind) {
                AddKind.ACTION -> ChooserState.Step.LIST
                AddKind.APP -> ChooserState.Step.APPS
                AddKind.SHORTCUT -> ChooserState.Step.SHORTCUTS
            },
            onDismiss = { chooserFor = null },
        ) { spec ->
            val r = replacing
            onChange(
                if (r == null) items + LpItem(action = spec)
                else items.map { if (it.id == r) it.copy(action = spec) else it }
            )
            chooserFor = null; replacing = null
        }
    }

    if (pickFolder) {
        AlertDialog(
            onDismissRequest = { pickFolder = false },
            title = { Text("Carpeta") },
            text = {
                Column {
                    folders.forEach { f ->
                        Row(
                            Modifier.fillMaxWidth().clickable { pickFolder = false; onChange(items + LpItem(kind = LpKind.FOLDER, folderId = f.id)) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) { FolderIcon(32.dp, f.icon); Spacer(Modifier.width(10.dp)); Text(f.name) }
                    }
                    AddRow(Icons.Filled.CreateNewFolder, "Nueva carpeta…") {
                        pickFolder = false
                        val f = Folder(name = "Carpeta ${folders.size + 1}")
                        Repo.saveFolder(f)
                        onChange(items + LpItem(kind = LpKind.FOLDER, folderId = f.id))
                        onEditFolder(f.id)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickFolder = false }) { Text("Cancelar") } },
        )
    }

    if (newLine) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newLine = false },
            title = { Text("Nueva línea") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Hint("Corta la grilla y empieza una sección. Si le ponés título, aparece arriba (como «Access» en GMD).")
                    OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true, label = { Text("Título (opcional)") })
                }
            },
            confirmButton = { TextButton(onClick = { newLine = false; onChange(items + LpItem(kind = LpKind.NEWLINE, label = title.trim())) }) { Text("Agregar") } },
            dismissButton = { TextButton(onClick = { newLine = false }) { Text("Cancelar") } },
        )
    }

    editing?.let { item ->
        ItemDialog(
            item = item,
            onDismiss = { editing = null },
            onSave = { upd -> onChange(items.map { if (it.id == upd.id) upd else it }); editing = null },
            onDelete = { onChange(items.filterNot { it.id == item.id }); editing = null },
            onChangeAction = {
                editing = null; replacing = item.id
                chooserFor = AddKind.ACTION
            },
            onOpenFolder = if (item.kind == LpKind.FOLDER) ({ editing = null; onEditFolder(item.folderId) }) else null,
        )
    }
}

@Composable
private fun AddRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Cambiar nombre, ícono o acción de un ítem. */
@Composable
private fun ItemDialog(
    item: LpItem,
    onDismiss: () -> Unit,
    onSave: (LpItem) -> Unit,
    onDelete: () -> Unit,
    onChangeAction: () -> Unit,
    onOpenFolder: (() -> Unit)?,
) {
    val ctx = LocalContext.current
    var cur by remember(item.id) { mutableStateOf(item) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) IconStore.saveFromUri(ctx, uri)?.let { name -> cur = cur.copy(icon = name) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item.kind == LpKind.NEWLINE) "Nueva línea" else "Ítem") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = cur.label, onValueChange = { v -> cur = cur.copy(label = v) }, singleLine = true,
                    label = { Text(if (item.kind == LpKind.NEWLINE) "Título de la sección" else "Nombre (vacío = el original)") },
                )
                if (item.kind != LpKind.NEWLINE) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (item.kind == LpKind.FOLDER) FolderIcon(40.dp, cur.icon) else ActionIcon(cur.action, 40.dp, customIcon = cur.icon)
                        OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Cambiar ícono") }
                        if (cur.icon.isNotBlank()) TextButton(onClick = { cur = cur.copy(icon = "") }) { Text("Original") }
                    }
                }
                if (item.kind == LpKind.ACTION) TextButton(onClick = onChangeAction) { Text("Cambiar la acción…") }
                if (onOpenFolder != null) TextButton(onClick = onOpenFolder) { Text("Editar el contenido de la carpeta…") }
                TextButton(onClick = onDelete) { Text("Quitar del launchpad", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(cur) }) { Text("Listo") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** El selector de acción en pantalla completa. */
@Composable
private fun ChooserDialog(start: ChooserState.Step, onDismiss: () -> Unit, onPick: (ActionSpec) -> Unit) {
    val state = remember { ChooserState().also { it.step = start } }
    fun back() { if (state.step == start || !state.back()) onDismiss() }
    EditorDialog(title = state.title(), onBack = { back() }, actions = {}) {
        ActionChooser(state, null, noneLabel = null, onPick = onPick)
    }
}

// ======================================================================
// Piezas
// ======================================================================

/** Ventana de pantalla completa con barra superior (volver + título + acciones). */
@Composable
private fun EditorDialog(
    title: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                BackHandler { onBack() }
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    actions()
                }
                content()
            }
        }
    }
}

@Composable
private fun Tab(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(42.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
