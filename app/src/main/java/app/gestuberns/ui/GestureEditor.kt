package app.gestuberns.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.core.Area
import app.gestuberns.core.ArgKind
import app.gestuberns.core.GestureDef
import app.gestuberns.core.Place
import app.gestuberns.core.describe
import app.gestuberns.engine.Gesture
import app.gestuberns.engine.Kind

private enum class Sub { MAIN, ACTION_MENU, ACTION_LIST, APPS, TEXT, KIND, PER_APP, PER_APP_PICK }

private enum class Pop { NONE, FINGERS, AREA, PLACES, CONDITION, OPTIONS, DELETE, DISCARD }

/** Pantalla "Nuevo gesto" / "Editar gesto", con pestañas Básico y Avanzado (como GMD). */
@Composable
fun GestureEditor(
    initial: GestureDef,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (GestureDef) -> Unit,
    onDelete: () -> Unit,
) {
    val ctx = LocalContext.current
    var d by remember { mutableStateOf(initial) }
    var advanced by remember { mutableStateOf(false) }
    var sub by remember { mutableStateOf(Sub.MAIN) }
    var pop by remember { mutableStateOf(Pop.NONE) }
    var menu by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf<String?>(null) }
    /** null = acción principal; si no, paquete de la app a la que se le elige acción propia. */
    var target by remember { mutableStateOf<String?>(null) }
    var textType by remember { mutableStateOf(ActionType.SHELL) }

    val currentTargetAction: ActionSpec? = target?.let { d.perApp[it] } ?: d.action.takeIf { target == null }

    fun setAction(spec: ActionSpec) {
        val t = target
        d = if (t == null) d.copy(action = spec) else d.copy(perApp = d.perApp + (t to spec))
        sub = if (t == null) Sub.MAIN else Sub.PER_APP
    }

    fun back() {
        when (sub) {
            Sub.MAIN -> if (d != initial) pop = Pop.DISCARD else onDismiss()
            Sub.ACTION_MENU -> sub = if (target == null) Sub.MAIN else Sub.PER_APP
            Sub.ACTION_LIST, Sub.APPS, Sub.TEXT -> sub = Sub.ACTION_MENU
            Sub.KIND, Sub.PER_APP -> sub = Sub.MAIN
            Sub.PER_APP_PICK -> sub = Sub.PER_APP
        }
    }

    val hasAction = ActionType.of(d.action.type) != ActionType.NONE || d.perApp.isNotEmpty()
    val canSave = d.kindOrNull != null && hasAction

    fun trySave() {
        when {
            d.kindOrNull == null -> warning = "Falta elegir el movimiento (Gesto → Movimiento)."
            !hasAction -> warning = "Falta elegir la acción."
            d.fingers == 1 && d.areaEnum == Area.ANYWHERE ->
                warning = "Con 1 dedo en cualquier lugar el gesto se dispararía con cada toque. Elegí un borde o una zona en Avanzado → Áreas y bordes."
            else -> onSave(d)
        }
    }

    Dialog(onDismissRequest = { back() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                BackHandler { back() }

                // ---- Barra superior ----
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                    Text(
                        when (sub) {
                            Sub.MAIN -> if (isNew) "Nuevo gesto" else "Editar gesto"
                            Sub.ACTION_MENU, Sub.ACTION_LIST, Sub.TEXT ->
                                if (target == null) "Seleccionar acción" else "Acción en ${appLabel(ctx, target!!)}"
                            Sub.APPS -> "Seleccionar aplicación"
                            Sub.KIND -> "Movimiento"
                            Sub.PER_APP -> "Acciones por aplicación"
                            Sub.PER_APP_PICK -> "Agregar aplicación"
                        },
                        style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
                    )
                    if (sub == Sub.MAIN) {
                        TextButton(onClick = { trySave() }) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Guardar", color = if (canSave) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!isNew) {
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Más") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Borrar gesto") },
                                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                        onClick = { menu = false; pop = Pop.DELETE },
                                    )
                                }
                            }
                        }
                    }
                }

                when (sub) {
                    Sub.MAIN -> MainPage(
                        d = d, advanced = advanced, onAdvanced = { advanced = it },
                        onChange = { d = it },
                        onAction = { target = null; sub = Sub.ACTION_MENU },
                        onPerApp = { sub = Sub.PER_APP },
                        onKind = { sub = Sub.KIND },
                        onPop = { pop = it },
                    )
                    Sub.ACTION_MENU -> ActionMenu(
                        perApp = target != null,
                        onAction = { sub = Sub.ACTION_LIST },
                        onApp = { sub = Sub.APPS },
                        onNone = { setAction(ActionSpec()) },
                    )
                    Sub.ACTION_LIST -> ActionList(currentTargetAction) { type ->
                        when (type.arg) {
                            ArgKind.NONE -> setAction(ActionSpec(type.name))
                            ArgKind.APP -> sub = Sub.APPS
                            else -> { textType = type; sub = Sub.TEXT }
                        }
                    }
                    Sub.APPS -> AppList { pkg, label -> setAction(ActionSpec(ActionType.LAUNCH_APP.name, pkg, label)) }
                    Sub.TEXT -> TextArg(textType, currentTargetAction?.takeIf { it.type == textType.name }?.arg ?: "") { v ->
                        setAction(ActionSpec(textType.name, v, v))
                    }
                    Sub.KIND -> KindGrid(d.fingers, d.kindOrNull) { d = d.copy(kind = it.name); sub = Sub.MAIN }
                    Sub.PER_APP -> PerAppPage(
                        d = d,
                        onEdit = { pkg -> target = pkg; sub = Sub.ACTION_MENU },
                        onRemove = { pkg -> d = d.copy(perApp = d.perApp - pkg) },
                        onAdd = { sub = Sub.PER_APP_PICK },
                    )
                    Sub.PER_APP_PICK -> AppList { pkg, _ -> target = pkg; sub = Sub.ACTION_MENU }
                }
            }
        }
    }

    // ---------------- Ventanitas ----------------
    when (pop) {
        Pop.NONE -> Unit
        Pop.FINGERS -> ChoiceDialog(
            title = "Puntos de contacto",
            options = (Gesture.MIN_FINGERS..Gesture.MAX_FINGERS).map {
                it to (if (it == 1) "1 punto de contacto (solo desde un borde o zona)" else "$it puntos de contacto")
            },
            selected = d.fingers,
            onPick = { d = d.copy(fingers = it); pop = Pop.NONE },
            onDismiss = { pop = Pop.NONE },
        )
        Pop.AREA -> AlertDialog(
            onDismissRequest = { pop = Pop.NONE },
            title = { Text("Áreas y bordes") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Hint("El gesto solo cuenta si empieza en esta zona.")
                    Area.entries.forEach { a ->
                        RadioRow(a.label, d.areaEnum == a) { d = d.copy(area = a.name) }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    SettingSwitch("Funciona con el teclado abierto", null, d.withKeyboard) { d = d.copy(withKeyboard = it) }
                }
            },
            confirmButton = { TextButton(onClick = { pop = Pop.NONE }) { Text("Listo") } },
        )
        Pop.PLACES -> AlertDialog(
            onDismissRequest = { pop = Pop.NONE },
            title = { Text("Funciona en") },
            text = {
                Column {
                    Place.entries.forEach { p ->
                        val on = p.name in d.worksIn
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                d = d.copy(worksIn = if (on) d.worksIn - p.name else d.worksIn + p.name)
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = on, onCheckedChange = null)
                            Spacer(Modifier.width(8.dp))
                            Text(p.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pop = Pop.NONE }) { Text("Listo") } },
        )
        Pop.CONDITION -> ChoiceDialog(
            title = "Ejecutar gesto",
            options = listOf(
                false to "Al soltar los dedos (más seguro)",
                true to "Inmediatamente: apenas se reconoce, aunque los dedos sigan en la pantalla",
            ),
            selected = d.immediate,
            footer = "«Inmediatamente» se nota en los deslizamientos. Pellizcar, girar y los toques se ejecutan siempre al soltar; «mantener apretado» siempre es inmediato.",
            onPick = { d = d.copy(immediate = it); pop = Pop.NONE },
            onDismiss = { pop = Pop.NONE },
        )
        Pop.OPTIONS -> AlertDialog(
            onDismissRequest = { pop = Pop.NONE },
            title = { Text("Opciones avanzadas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingSwitch("Ignorar la pausa", "Funciona aunque los gestos estén en pausa", d.ignorePause) { d = d.copy(ignorePause = it) }
                    SettingSwitch("Aviso", "Vibrar y mostrar el cartel al ejecutarlo", d.feedback) { d = d.copy(feedback = it) }
                    SettingSwitch("Transferencia táctil", "Que la app de abajo no reciba el gesto. Próximamente (necesita root).", false) {}
                }
            },
            confirmButton = { TextButton(onClick = { pop = Pop.NONE }) { Text("Listo") } },
        )
        Pop.DELETE -> AlertDialog(
            onDismissRequest = { pop = Pop.NONE },
            title = { Text("¿Borrar este gesto?") },
            text = { Text(d.action.describe() + " · " + d.shortLabel()) },
            confirmButton = { TextButton(onClick = { pop = Pop.NONE; onDelete() }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { pop = Pop.NONE }) { Text("Cancelar") } },
        )
        Pop.DISCARD -> AlertDialog(
            onDismissRequest = { pop = Pop.NONE },
            title = { Text("¿Salir sin guardar?") },
            text = { Text("Se pierden los cambios de este gesto.") },
            confirmButton = { TextButton(onClick = { pop = Pop.NONE; onDismiss() }) { Text("Salir") } },
            dismissButton = { TextButton(onClick = { pop = Pop.NONE; trySave() }) { Text("Guardar") } },
        )
    }

    warning?.let { w ->
        AlertDialog(
            onDismissRequest = { warning = null },
            title = { Text("Falta algo") },
            text = { Text(w) },
            confirmButton = { TextButton(onClick = { warning = null }) { Text("Entendido") } },
        )
    }
}

// ---------------- Página principal ----------------

@Composable
private fun MainPage(
    d: GestureDef,
    advanced: Boolean,
    onAdvanced: (Boolean) -> Unit,
    onChange: (GestureDef) -> Unit,
    onAction: () -> Unit,
    onPerApp: () -> Unit,
    onKind: () -> Unit,
    onPop: (Pop) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Básico / Avanzado
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TabButton("Básico", !advanced, Modifier.weight(1f)) { onAdvanced(false) }
            TabButton("Avanzado", advanced, Modifier.weight(1f)) { onAdvanced(true) }
        }

        Group {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Estado", style = MaterialTheme.typography.bodyLarge)
                    Text(if (d.enabled) "Activado" else "Desactivado", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = d.enabled, onCheckedChange = { onChange(d.copy(enabled = it)) })
            }
            if (advanced) {
                Divider()
                EditorRow("Funciona en", d.places().joinToString(", ") { it.label }.ifEmpty { "En ningún lado" }) { onPop(Pop.PLACES) }
            }
        }

        Group("Acción") {
            val type = ActionType.of(d.action.type)
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onAction).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    when (type) {
                        ActionType.LAUNCH_APP -> AppIcon(d.action.arg)
                        ActionType.NONE -> Icon(Icons.Filled.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        else -> Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    if (type == ActionType.NONE) "Seleccionar acción" else d.action.describe(),
                    style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
                )
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
            if (advanced) {
                Divider()
                EditorRow(
                    "Acciones por aplicación",
                    if (d.perApp.isEmpty()) "Elegí una acción para cada aplicación." else "${d.perApp.size} apps con acción propia",
                ) { onPerApp() }
            }
        }

        Group("Gesto") {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onKind).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GestureBadge(d.fingers, d.kindOrNull, d.kindOrNull != null)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Movimiento", style = MaterialTheme.typography.bodyLarge)
                    Text(d.kindOrNull?.label ?: "Seleccionar gesto", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
            Divider()
            Row(
                Modifier.fillMaxWidth().clickable { onPop(Pop.FINGERS) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text("${d.fingers}", style = MaterialTheme.typography.titleLarge) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Puntos de contacto", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (d.fingers == 1) "1 punto de contacto" else "${d.fingers} puntos de contacto",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (advanced) {
                Divider()
                EditorRow(
                    "Áreas y bordes",
                    "Área: ${d.areaEnum.label}" + if (d.withKeyboard) " · también con teclado" else " · arriba del teclado no",
                ) { onPop(Pop.AREA) }
            }
        }

        if (advanced) {
            Group("Condiciones") {
                EditorRow(
                    "Ejecutar gesto",
                    if (d.immediate) "Inmediatamente: se ejecuta en cuanto se reconoce, incluso si los dedos siguen en la pantalla"
                    else "Al soltar los dedos",
                ) { onPop(Pop.CONDITION) }
            }
            Group("Opciones") {
                EditorRow("Opciones avanzadas", "Pausa de gestos, aviso y transferencia táctil.") { onPop(Pop.OPTIONS) }
            }
        }

        if (d.fingers == 3 && d.kind == Kind.DOWN.name) {
            Hint("HyperOS usa 3 dedos ↓ para la captura: apagalo en Ajustes → Ajustes adicionales → Atajos de gestos.")
        }
        if (d.fingers == 2 && d.areaEnum == Area.ANYWHERE) {
            Hint("Con 2 dedos en cualquier lugar choca con el zoom y el scroll de las apps.")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TabButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(44.dp).clickable(onClick = onClick),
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

@Composable
private fun Group(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        if (title != null) {
            Text(
                title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 14.dp),
            )
        }
        content()
    }
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun EditorRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}

// ---------------- Seleccionar acción (Acción / Aplicación / ninguno) ----------------

@Composable
private fun ActionMenu(perApp: Boolean, onAction: () -> Unit, onApp: () -> Unit, onNone: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Hint("Todas las acciones y apps son gratis: sin límite de espacios.")
        ListItem(
            modifier = Modifier.clickable(onClick = onAction),
            leadingContent = { Icon(Icons.Filled.Bolt, contentDescription = null) },
            headlineContent = { Text("Acción") },
            supportingContent = { Text("Atrás, inicio, recientes, captura, linterna, WiFi, comandos, Tasker…") },
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        )
        ListItem(
            modifier = Modifier.clickable(onClick = onApp),
            leadingContent = { Icon(Icons.Filled.Apps, contentDescription = null) },
            headlineContent = { Text("Aplicación") },
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        )
        ListItem(
            modifier = Modifier.clickable(onClick = onNone),
            leadingContent = { Icon(Icons.Filled.Close, contentDescription = null) },
            headlineContent = { Text(if (perApp) "<ninguno> — desactivar el gesto en esta app" else "<ninguno>") },
        )
    }
}

// ---------------- Movimiento ----------------

@Composable
private fun KindGrid(fingers: Int, selected: Kind?, onPick: (Kind) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(Kind.entries.toList(), key = { it.name }) { k ->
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
                    Text("$fingers dedos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ---------------- Acciones por aplicación ----------------

@Composable
private fun PerAppPage(d: GestureDef, onEdit: (String) -> Unit, onRemove: (String) -> Unit, onAdd: () -> Unit) {
    val ctx = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Hint("En estas apps el gesto hace otra cosa (o nada). En el resto hace la acción principal: ${d.action.describe()}.")
        }
        items(d.perApp.entries.toList(), key = { it.key }) { (pkg, spec) ->
            ListItem(
                modifier = Modifier.clickable { onEdit(pkg) },
                leadingContent = { AppIcon(pkg) },
                headlineContent = { Text(appLabel(ctx, pkg)) },
                supportingContent = {
                    Text(
                        if (ActionType.of(spec.type) == ActionType.NONE) "Desactivado en esta app" else spec.describe(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                },
                trailingContent = {
                    IconButton(onClick = { onRemove(pkg) }) { Icon(Icons.Filled.Delete, contentDescription = "Quitar") }
                },
            )
        }
        item {
            OutlinedButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Agregar app")
            }
        }
    }
}

private fun appLabel(ctx: android.content.Context, pkg: String): String = runCatching {
    val pm = ctx.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

// ---------------- Diálogos genéricos ----------------

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    footer: String? = null,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (v, label) -> RadioRow(label, v == selected) { onPick(v) } }
                if (footer != null) { Spacer(Modifier.height(8.dp)); Hint(footer) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}
