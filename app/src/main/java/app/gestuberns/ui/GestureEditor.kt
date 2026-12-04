package app.gestuberns.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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

private enum class Sub { MAIN, CHOOSER, KIND, PER_APP, PER_APP_PICK }

private enum class Pop { NONE, FINGERS, AREA, PLACES, CONDITION, OPTIONS, DELETE, DISCARD }

/** Pantalla "Nuevo gesto" / "Editar gesto", con pestañas Básico y Avanzado (como GMD). */
@Composable
fun GestureEditor(
    initial: GestureDef,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (GestureDef) -> Unit,
    onDelete: () -> Unit,
    /** false = dibujarlo en la ventana actual (para las capturas de prueba). */
    inDialog: Boolean = true,
    advancedStart: Boolean = false,
) {
    val ctx = LocalContext.current
    var d by remember { mutableStateOf(initial) }
    var advanced by remember { mutableStateOf(advancedStart) }
    var sub by remember { mutableStateOf(Sub.MAIN) }
    var pop by remember { mutableStateOf(Pop.NONE) }
    var menu by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf<String?>(null) }
    /** null = acción principal; si no, paquete de la app a la que se le elige acción propia. */
    var target by remember { mutableStateOf<String?>(null) }
    val chooser = remember { ChooserState() }

    val currentTargetAction: ActionSpec? = target?.let { d.perApp[it] } ?: d.action.takeIf { target == null }

    fun setAction(spec: ActionSpec) {
        val t = target
        d = if (t == null) d.copy(action = spec) else d.copy(perApp = d.perApp + (t to spec))
        sub = if (t == null) Sub.MAIN else Sub.PER_APP
    }

    fun back() {
        when (sub) {
            Sub.MAIN -> if (d != initial) pop = Pop.DISCARD else onDismiss()
            Sub.CHOOSER -> if (!chooser.back()) sub = if (target == null) Sub.MAIN else Sub.PER_APP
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

    val page: @Composable () -> Unit = {
        Surface(Modifier.fillMaxSize().glassBackground(), color = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                BackHandler { back() }

                // ---- Barra superior ----
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                    Text(
                        when (sub) {
                            Sub.MAIN -> if (isNew) "Nuevo gesto" else "Editar gesto"
                            Sub.CHOOSER ->
                                if (target == null) chooser.title() else "Acción en ${appLabel(ctx, target!!)}"
                            Sub.KIND -> "Movimiento"
                            Sub.PER_APP -> "Acciones por aplicación"
                            Sub.PER_APP_PICK -> "Agregar aplicación"
                        },
                        style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
                    )
                    if (sub == Sub.MAIN) {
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
                    Sub.MAIN -> Box(Modifier.weight(1f)) { MainPage(
                        d = d, advanced = advanced, onAdvanced = { advanced = it },
                        onChange = { d = it },
                        onAction = { target = null; chooser.step = ChooserState.Step.MENU; sub = Sub.CHOOSER },
                        onPerApp = { sub = Sub.PER_APP },
                        onKind = { sub = Sub.KIND },
                        onPop = { pop = it },
                    ) }
                    Sub.CHOOSER -> ActionChooser(
                        chooser, currentTargetAction,
                        noneLabel = if (target != null) "<ninguno> — desactivar el gesto en esta app" else "<ninguno>",
                    ) { spec -> setAction(spec) }
                    Sub.KIND -> KindGrid(d.fingers, d.kindOrNull) { d = d.copy(kind = it.name); sub = Sub.MAIN }
                    Sub.PER_APP -> PerAppPage(
                        d = d,
                        onEdit = { pkg -> target = pkg; chooser.step = ChooserState.Step.MENU; sub = Sub.CHOOSER },
                        onRemove = { pkg -> d = d.copy(perApp = d.perApp - pkg) },
                        onAdd = { sub = Sub.PER_APP_PICK },
                    )
                    Sub.PER_APP_PICK -> AppList { pkg, _ -> target = pkg; chooser.step = ChooserState.Step.MENU; sub = Sub.CHOOSER }
                }
                if (sub == Sub.MAIN) {
                    GradientButton(
                        text = "Guardar gesto", icon = Icons.Filled.Check, enabled = canSave,
                        onClick = { trySave() },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
    if (inDialog) {
        Dialog(onDismissRequest = { back() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { page() }
    } else page()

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

        // Vista previa: cambia con los dedos y el movimiento
        GlassPanel(Modifier.fillMaxWidth(), padding = 14.dp, spacing = 6.dp, raised = true) {
            GesturePreview(d.fingers, d.kindOrNull)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (d.fingers == 1) "1 dedo" else "${d.fingers} dedos") + " · " + (d.kindOrNull?.label ?: "Elegí un movimiento"),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = d.enabled, onCheckedChange = { onChange(d.copy(enabled = it)) },
                    modifier = Modifier.semantics { contentDescription = if (d.enabled) "Gesto activado" else "Gesto desactivado" },
                )
            }
            if (advanced) {
                Text(
                    "Funciona en: " + d.places().joinToString(", ") { it.label }.ifEmpty { "en ningún lado" },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { onPop(Pop.PLACES) }.padding(vertical = 6.dp),
                )
            }
        }

        // Bloque principal: Acción, Movimiento, Dedos y Ejecutar
        Group {
            val type = ActionType.of(d.action.type)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onAction).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(active = type != ActionType.NONE, size = 44.dp) {
                    ActionIcon(d.action, 24.dp, tint = if (type == ActionType.NONE) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Acción", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (type == ActionType.NONE) "Elegir acción" else d.action.describe(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
            if (advanced) {
                Divider()
                EditorRow(
                    "Acciones por aplicación",
                    if (d.perApp.isEmpty()) "Elegí una acción para cada aplicación." else "${d.perApp.size} apps con acción propia",
                ) { onPerApp() }
            }
            Divider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onKind).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(active = d.kindOrNull != null, size = 44.dp) {
                    GestureGlyph(d.kindOrNull, size = 30.dp, line = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Movimiento", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(d.kindOrNull?.label ?: "Elegir movimiento", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
            Divider()
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Dedos", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (Gesture.MIN_FINGERS..Gesture.MAX_FINGERS).forEach { n ->
                        FingerChoice(n, n == d.fingers, Modifier.weight(1f)) { onChange(d.copy(fingers = n)) }
                    }
                }
                if (d.fingers == 1) {
                    Spacer(Modifier.height(6.dp))
                    Hint("Con 1 dedo el gesto tiene que empezar en un borde o una zona (Avanzado → Áreas y bordes).")
                }
            }
            if (advanced) {
                Divider()
                EditorRow(
                    "Áreas y bordes",
                    "Área: ${d.areaEnum.label}" + if (d.withKeyboard) " · también con teclado" else " · arriba del teclado no",
                ) { onPop(Pop.AREA) }
            }
            Divider()
            EditorRow(
                "Ejecutar",
                if (d.immediate) "Inmediatamente, apenas se reconoce" else "Al soltar los dedos",
            ) { onPop(Pop.CONDITION) }
        }

        if (advanced) {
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

/** Botón de cantidad de dedos (1 a 5): el elegido lleva el degradé del logo. */
@Composable
private fun FingerChoice(n: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.height(52.dp).clip(shape)
            .then(
                if (selected) Modifier.background(G2bGradient)
                else Modifier.background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), shape),
            )
            .clickable(role = Role.RadioButton, onClickLabel = "$n dedos") { onClick() }
            .semantics { this.selected = selected; contentDescription = if (n == 1) "1 dedo" else "$n dedos" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$n", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = if (selected) G2bInk else MaterialTheme.colorScheme.onSurface,
            )
            FingerDots(n, if (selected) G2bInk else MaterialTheme.colorScheme.primary, dot = 4.dp)
        }
    }
}

@Composable
private fun TabButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.height(48.dp).clip(shape)
            .background(if (selected) cs.primary.copy(alpha = 0.16f) else cs.onSurface.copy(alpha = 0.05f))
            .border(1.dp, if (selected) cs.primary.copy(alpha = 0.55f) else cs.onSurface.copy(alpha = 0.10f), shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) cs.primary else cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun Group(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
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
private fun Divider() = HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

@Composable
private fun EditorRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}

// ---------------- Movimiento ----------------

@Composable
private fun KindGrid(fingers: Int, selected: Kind?, onPick: (Kind) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(Kind.entries.toList(), key = { it.name }) { k ->
            val sel = k == selected
            GlassPanel(
                Modifier.fillMaxWidth()
                    .then(if (sel) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp)) else Modifier)
                    .clickable { onPick(k) },
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    GestureGlyph(k, size = 44.dp)
                    Spacer(Modifier.height(6.dp))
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Hint("En estas apps el gesto hace otra cosa (o nada). En el resto hace la acción principal: ${d.action.describe()}.")
        }
        items(d.perApp.entries.toList(), key = { it.key }) { (pkg, spec) ->
            ListItem(
                colors = clearItem(),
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
