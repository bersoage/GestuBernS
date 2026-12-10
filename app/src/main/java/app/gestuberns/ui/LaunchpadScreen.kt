package app.gestuberns.ui

import app.gestuberns.R
import app.gestuberns.t
import app.gestuberns.tp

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
                Hint(t(R.string.launchpad_intro))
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
                            t(R.string.lp_summary, lp.items.count { it.kind != LpKind.NEWLINE }, lp.columns, lp.rows, LpPosition.of(lp.position).label.lowercase()),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { openLaunchpad(ctx, lp.id) }) { Text(t(R.string.try_it)) }
                }
            }
        }
        item {
            OutlinedButton(onClick = {
                val lp = Launchpad(name = "Launchpad ${config.launchpads.size + 1}")
                Repo.saveLaunchpad(lp); editLp = lp.id
            }) {
                Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(t(R.string.new_launchpad))
            }
        }
        item { QappGroupsCard() }
        item {
            Text(
                t(R.string.folders), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp),
            )
            Hint(t(R.string.folders_hint))
        }
        itemsIndexed(config.folders, key = { _, f -> f.id }) { _, f ->
            ListItem(
                modifier = Modifier.clickable { editFolder = f.id },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                leadingContent = { FolderIcon(40.dp, f.icon) },
                headlineContent = { Text(f.name) },
                supportingContent = { Text(tp(R.plurals.items_n, f.items.size, f.items.size)) },
            )
        }
        item {
            OutlinedButton(onClick = {
                val f = Folder(name = t(R.string.folder_n, config.folders.size + 1))
                Repo.saveFolder(f); editFolder = f.id
            }) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(t(R.string.new_folder))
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
        message = if (g == null) t(R.string.not_qapp_backup) else {
            app.gestuberns.core.Qapp.store(g); tp(R.plurals.groups_imported, g.size, g.size)
        }
    }
    SectionCard(t(R.string.qapp_groups_title)) {
        Hint(t(R.string.qapp_groups_intro))
        if (groups.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                groups.take(6).forEach { QappGroupIcon(it, 40.dp) }
            }
            val fecha = java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date(config.qappSyncedAt))
            Hint(t(R.string.qapp_groups_status, groups.size, fecha))
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(enabled = !busy, onClick = {
                busy = true; message = t(R.string.reading_qapp)
                scope.launch {
                    val (g, why) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.gestuberns.core.Qapp.readWithRootDetailed() }
                    busy = false
                    message = if (g != null) { app.gestuberns.core.Qapp.store(g); tp(R.plurals.groups_imported, g.size, g.size) } else why
                }
            }) { Text(if (groups.isEmpty()) t(R.string.import_groups) else t(R.string.refresh)) }
            OutlinedButton(onClick = { picker.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text(t(R.string.from_qapp_backup)) }
        }
        if (!app.gestuberns.core.Partner.installed(ctx)) {
            TextButton(onClick = { app.gestuberns.core.Partner.open(ctx) }) { Text(t(R.string.no_qapp_get)) }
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
                Icon(Icons.Filled.Check, contentDescription = null); Spacer(Modifier.width(4.dp)); Text(t(R.string.save))
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = t(R.string.more)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(t(R.string.try_it)) }, onClick = { menu = false; save(); openLaunchpad(ctx, d.id) })
                    DropdownMenuItem(
                        text = { Text(t(R.string.delete_launchpad)) },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        onClick = { menu = false; confirmDelete = true },
                    )
                }
            }
        },
    ) {
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tab(t(R.string.items), !design, Modifier.weight(1f)) { design = false }
            Tab(t(R.string.size_design), design, Modifier.weight(1f)) { design = true }
        }
        Spacer(Modifier.height(10.dp))
        if (!design) {
            ItemsEditor(
                items = d.items, folders = folders, allowFolders = true,
                header = {
                    OutlinedTextField(
                        value = d.name, onValueChange = { d = d.copy(name = it) }, singleLine = true,
                        label = { Text(t(R.string.name)) }, modifier = Modifier.fillMaxWidth(),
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
                SectionCard(t(R.string.grid)) {
                    SettingSlider(t(R.string.columns), "${d.columns}", d.columns.toFloat(), 2f..8f, steps = 5) { d = d.copy(columns = it.roundToInt()) }
                    SettingSlider(t(R.string.visible_rows), "${d.rows}", d.rows.toFloat(), 1f..10f, steps = 8) { d = d.copy(rows = it.roundToInt()) }
                    Hint(t(R.string.rows_scroll))
                    SettingSlider(t(R.string.recent_apps), if (d.recents == 0) t(R.string.no_row) else "${d.recents}", d.recents.toFloat(), 0f..10f, steps = 9) { d = d.copy(recents = it.roundToInt()) }
                }
                SectionCard(t(R.string.qapp_groups_bottom)) {
                    SettingSlider(t(R.string.rows), if (d.qappRows == 0) t(R.string.dont_show) else "${d.qappRows}", d.qappRows.toFloat(), 0f..6f, steps = 5) { d = d.copy(qappRows = it.roundToInt()) }
                    val all = Repo.config.value.qappGroups
                    if (all.isEmpty()) Hint(t(R.string.import_first))
                    else if (d.qappRows > 0) {
                        Text(t(R.string.strip_color), style = MaterialTheme.typography.bodyLarge)
                        ColorRow(QappColors, d.qappColor) { d = d.copy(qappColor = it) }
                        Hint(if (d.qappGroupIds.isEmpty()) t(R.string.groups_all_shown) else t(R.string.groups_of, d.qappGroupIds.size, all.size))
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
                SectionCard(t(R.string.size)) {
                    SettingSlider(t(R.string.window_width), "${d.widthPct}%", d.widthPct.toFloat(), 40f..100f) { d = d.copy(widthPct = it.roundToInt()) }
                    SettingSlider(t(R.string.icon_size), "${d.iconSize}dp", d.iconSize.toFloat(), 28f..80f) { d = d.copy(iconSize = it.roundToInt()) }
                    SettingSwitch(t(R.string.show_names), null, d.showLabels) { d = d.copy(showLabels = it) }
                    if (d.showLabels) SettingSlider(t(R.string.text_size), "${d.labelSize}sp", d.labelSize.toFloat(), 8f..18f, steps = 9) { d = d.copy(labelSize = it.roundToInt()) }
                    SettingSlider(t(R.string.item_spacing), "${d.spacing}dp", d.spacing.toFloat(), 0f..24f) { d = d.copy(spacing = it.roundToInt()) }
                    SettingSlider(t(R.string.padding), "${d.padding}dp", d.padding.toFloat(), 4f..32f) { d = d.copy(padding = it.roundToInt()) }
                    SettingSlider(t(R.string.corners), "${d.corner}dp", d.corner.toFloat(), 0f..40f) { d = d.copy(corner = it.roundToInt()) }
                }
                SectionCard(t(R.string.position)) {
                    ChoiceChips(LpPosition.entries.map { it.name to it.label }, d.position) { d = d.copy(position = it) }
                }
                SectionCard(t(R.string.colors)) {
                    Text(t(R.string.background), style = MaterialTheme.typography.bodyLarge)
                    ColorRow(BgColors, d.bgColor) { d = d.copy(bgColor = it) }
                    SettingSlider(t(R.string.bg_opacity), "${d.bgOpacity}%", d.bgOpacity.toFloat(), 0f..100f) { d = d.copy(bgOpacity = it.roundToInt()) }
                    Text(t(R.string.action_fg), style = MaterialTheme.typography.bodyLarge)
                    ColorRow(TextColors, d.textColor) { d = d.copy(textColor = it) }
                    SettingSwitch(t(R.string.dim_behind), null, d.dim) { d = d.copy(dim = it) }
                    SettingSwitch(t(R.string.open_animation), null, d.animation) { d = d.copy(animation = it) }
                }
                Button(onClick = { save(); openLaunchpad(ctx, d.id) }) { Text(t(R.string.preview_it)) }
                Spacer(Modifier.height(120.dp))
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(t(R.string.delete_named_q, d.name)) },
            text = { Text(t(R.string.delete_lp_text)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; Repo.deleteLaunchpad(d.id); onDismiss() }) { Text(t(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(t(R.string.cancel)) } },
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
                Icon(Icons.Filled.Check, contentDescription = null); Spacer(Modifier.width(4.dp)); Text(t(R.string.save))
            }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = t(R.string.delete_folder), tint = MaterialTheme.colorScheme.error) }
        },
    ) {
        ItemsEditor(
            items = f.items, folders = emptyList(), allowFolders = false,
            header = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = f.name, onValueChange = { f = f.copy(name = it) }, singleLine = true,
                        label = { Text(t(R.string.folder_name)) }, modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FolderIcon(44.dp, f.icon)
                        OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(t(R.string.change_icon)) }
                        if (f.icon.isNotBlank()) TextButton(onClick = { f = f.copy(icon = "") }) { Text(t(R.string.original)) }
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
            title = { Text(t(R.string.delete_folder_q, f.name)) },
            text = { Text(t(R.string.delete_folder_text)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; Repo.deleteFolder(f.id); onDismiss() }) { Text(t(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(t(R.string.cancel)) } },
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
            Hint(t(R.string.items_hint))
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
                            LpKind.FOLDER -> it.label.ifBlank { folder?.name ?: t(R.string.folder_deleted) }
                            LpKind.NEWLINE -> it.label.ifBlank { t(R.string.newline_item) }
                            else -> it.label.ifBlank { it.action.label.takeIf { l -> ActionType.of(it.action.type) == ActionType.LAUNCH_APP && l.isNotBlank() } ?: it.action.describe() }
                        },
                        fontWeight = if (it.kind == LpKind.NEWLINE) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
                supportingContent = {
                    Text(
                        when (it.kind) {
                            LpKind.FOLDER -> tp(R.plurals.folder_items, folder?.items?.size ?: 0, folder?.items?.size ?: 0)
                            LpKind.NEWLINE -> t(R.string.newline_sub)
                            else -> when (ActionType.of(it.action.type)) {
                                ActionType.LAUNCH_APP -> t(R.string.application)
                                ActionType.SHORTCUT -> t(R.string.shortcut)
                                else -> t(R.string.action)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                trailingContent = {
                    Row {
                        IconButton(onClick = { move(i, -1) }, enabled = i > 0) { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = t(R.string.move_up)) }
                        IconButton(onClick = { move(i, 1) }, enabled = i < items.lastIndex) { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = t(R.string.move_down)) }
                    }
                },
            )
        }
        item {
            Button(onClick = { addMenu = true }, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text(t(R.string.add))
            }
        }
    }

    // ---- Agregar: Acción / Acceso directo / Aplicación / Carpeta / Nueva línea ----
    if (addMenu) {
        AlertDialog(
            onDismissRequest = { addMenu = false },
            title = { Text(t(R.string.add)) },
            text = {
                Column {
                    AddRow(Icons.Filled.Bolt, t(R.string.action)) { addMenu = false; replacing = null; chooserFor = AddKind.ACTION }
                    AddRow(Icons.Filled.Link, t(R.string.shortcut)) { addMenu = false; replacing = null; chooserFor = AddKind.SHORTCUT }
                    AddRow(Icons.Filled.Apps, t(R.string.application)) { addMenu = false; replacing = null; chooserFor = AddKind.APP }
                    if (allowFolders) AddRow(Icons.Filled.CreateNewFolder, t(R.string.folder)) { addMenu = false; pickFolder = true }
                    AddRow(Icons.Filled.HorizontalRule, t(R.string.newline_item_cap)) { addMenu = false; newLine = true }
                }
            },
            confirmButton = { TextButton(onClick = { addMenu = false }) { Text(t(R.string.cancel)) } },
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
            title = { Text(t(R.string.folder)) },
            text = {
                Column {
                    folders.forEach { f ->
                        Row(
                            Modifier.fillMaxWidth().clickable { pickFolder = false; onChange(items + LpItem(kind = LpKind.FOLDER, folderId = f.id)) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) { FolderIcon(32.dp, f.icon); Spacer(Modifier.width(10.dp)); Text(f.name) }
                    }
                    AddRow(Icons.Filled.CreateNewFolder, t(R.string.new_folder_dots)) {
                        pickFolder = false
                        val f = Folder(name = t(R.string.folder_n, folders.size + 1))
                        Repo.saveFolder(f)
                        onChange(items + LpItem(kind = LpKind.FOLDER, folderId = f.id))
                        onEditFolder(f.id)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickFolder = false }) { Text(t(R.string.cancel)) } },
        )
    }

    if (newLine) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { newLine = false },
            title = { Text(t(R.string.newline)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Hint(t(R.string.newline_hint))
                    OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true, label = { Text(t(R.string.title_optional)) })
                }
            },
            confirmButton = { TextButton(onClick = { newLine = false; onChange(items + LpItem(kind = LpKind.NEWLINE, label = title.trim())) }) { Text(t(R.string.add)) } },
            dismissButton = { TextButton(onClick = { newLine = false }) { Text(t(R.string.cancel)) } },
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
        title = { Text(if (item.kind == LpKind.NEWLINE) t(R.string.newline) else t(R.string.item)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = cur.label, onValueChange = { v -> cur = cur.copy(label = v) }, singleLine = true,
                    label = { Text(if (item.kind == LpKind.NEWLINE) t(R.string.section_title) else t(R.string.name_or_original)) },
                )
                if (item.kind != LpKind.NEWLINE) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (item.kind == LpKind.FOLDER) FolderIcon(40.dp, cur.icon) else ActionIcon(cur.action, 40.dp, customIcon = cur.icon)
                        OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(t(R.string.change_icon)) }
                        if (cur.icon.isNotBlank()) TextButton(onClick = { cur = cur.copy(icon = "") }) { Text(t(R.string.original)) }
                    }
                }
                if (item.kind == LpKind.ACTION) TextButton(onClick = onChangeAction) { Text(t(R.string.change_action)) }
                if (onOpenFolder != null) TextButton(onClick = onOpenFolder) { Text(t(R.string.edit_folder)) }
                TextButton(onClick = onDelete) { Text(t(R.string.remove_from_lp), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(cur) }) { Text(t(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t(R.string.cancel)) } },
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
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.back)) }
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
