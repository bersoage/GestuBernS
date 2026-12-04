package app.gestuberns.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.gestuberns.core.Area
import app.gestuberns.engine.Kind
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.gestuberns.core.ActionType
import app.gestuberns.core.GestureDef
import app.gestuberns.core.Repo
import app.gestuberns.core.describe
import app.gestuberns.service.Brain
import app.gestuberns.service.Engine
import kotlinx.coroutines.delay

/** Pantalla principal: tus gestos y el botón NUEVO. */
@Composable
fun GesturesScreen(onOpenStatus: () -> Unit) {
    val ctx = LocalContext.current
    val config by Repo.config.collectAsState()
    val gestures = config.items
    val engine by Engine.status.collectAsState()
    val last by Engine.lastGesture.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    // null = cerrado; "" = gesto nuevo; otra cosa = id del gesto que se edita
    var editor by rememberSaveable { mutableStateOf<String?>(null) }

    var serviceOk by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) { serviceOk = Brain.running(); delay(2000) }
    }
    val problem = when {
        !config.settings.enabled -> "Los gestos están apagados"
        config.settings.paused -> "Los gestos están en pausa"
        !serviceOk -> "El servicio no está activo"
        engine.error -> engine.state
        else -> null
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // ---- Encabezado: logo, nombre y cuenta ----
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    G2bLogo(36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("GestuBernS", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            "${gestures.size} gestos · ${gestures.count { it.enabled }} activos",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // ---- Último gesto y estado real del motor ----
            item {
                val running = problem == null && engine.listening
                GlassPanel(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "Ver el estado") { onOpenStatus() }
                        .semantics(mergeDescendants = true) {},
                    padding = 16.dp, spacing = 12.dp, raised = true,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Último gesto", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                        )
                        StatusPill(
                            active = running,
                            text = when {
                                running -> "Motor activo"
                                problem != null -> problem
                                else -> engine.state
                            },
                        )
                    }
                    if (last.isBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(active = false, size = 52.dp) {
                                Icon(Icons.Filled.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("Todavía no detecté ninguno", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (running) "Probá un gesto en cualquier pantalla y aparece acá." else "Tocá para ver qué le falta al motor.",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        val match = remember(last, gestures) { lastMatch(last, gestures) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(size = 52.dp) {
                                GestureGlyph(match?.second, size = 36.dp, line = MaterialTheme.colorScheme.onSurface)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(last.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    match?.first?.let { "→ " + it.action.describe() } ?: "Sin gesto asignado",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (match?.first != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            if (gestures.size > 5) {
                item {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (query.isNotEmpty()) {
                            { IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Limpiar búsqueda") } }
                        } else null,
                        placeholder = { Text("Buscar gesto o acción") },
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f),
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                Text(
                    "Tus gestos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                )
            }
            if (gestures.isEmpty()) {
                item {
                    GlassPanel(Modifier.fillMaxWidth(), padding = 24.dp) {
                        Text("Todavía no tenés gestos", style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
                        Spacer(Modifier.height(4.dp))
                        Hint("Tocá «Nuevo gesto» para crear el primero.")
                    }
                }
            }
            val shown = if (query.isBlank()) gestures else gestures.filter {
                val k = it.kindOrNull
                it.action.describe().contains(query, true) || (k?.label?.contains(query, true) == true) || "${it.fingers}" == query.trim()
            }
            if (shown.isEmpty() && gestures.isNotEmpty()) {
                item {
                    GlassPanel(Modifier.fillMaxWidth(), padding = 20.dp) {
                        Text("Ningún gesto coincide con «${query.trim()}»", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Hint("Buscá por acción, movimiento o cantidad de dedos.")
                    }
                }
            }
            items(shown, key = { it.id }) { g -> GestureRow(g) { editor = g.id } }
        }

        GradientButton(
            text = "Nuevo gesto",
            icon = Icons.Filled.Add,
            onClick = { editor = "" },
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }

    editor?.let { id ->
        val existing = gestures.firstOrNull { it.id == id }
        val initial = remember(id) { existing ?: GestureDef() }
        GestureEditor(
            initial = initial,
            isNew = existing == null,
            onDismiss = { editor = null },
            onSave = { def -> Repo.saveGesture(def); editor = null },
            onDelete = { Repo.deleteGesture(id); editor = null },
        )
    }
}

/** Una fila de la lista: ícono de la acción, nombre, dedos, movimiento e interruptor. */
@Composable
private fun GestureRow(g: GestureDef, onClick: () -> Unit) {
    val k = g.kindOrNull
    val none = ActionType.of(g.action.type) == ActionType.NONE
    val title = if (none) "Solo acciones por app" else g.action.describe()
    val detail = buildString {
        append(if (g.fingers == 1) "1 dedo" else "${g.fingers} dedos")
        append(" · ")
        append(k?.let { "${it.symbol} ${it.label}" } ?: "sin movimiento")
        g.areaEnum.takeIf { it != Area.ANYWHERE }?.let { append(" · ${it.label.lowercase()}") }
        if (g.perApp.isNotEmpty()) append(" · ${g.perApp.size} apps aparte")
    }
    GlassPanel(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .clickable(onClickLabel = "Editar") { onClick() },
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 9.dp).alpha(if (g.enabled) 1f else 0.55f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(active = g.enabled, size = 40.dp) {
                if (none) GestureGlyph(k, size = 26.dp, line = MaterialTheme.colorScheme.onSurface)
                else ActionIcon(g.action, 22.dp, tint = if (g.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FingerDots(g.fingers, if (g.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = g.enabled,
                onCheckedChange = { Repo.setGestureEnabled(g.id, it) },
                modifier = Modifier.semantics { contentDescription = if (g.enabled) "Desactivar $title" else "Activar $title" },
            )
        }
    }
}

/** Puntitos: uno por dedo. */
@Composable
fun FingerDots(n: Int, color: androidx.compose.ui.graphics.Color, dot: androidx.compose.ui.unit.Dp = 5.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(n.coerceIn(1, 5)) { Box(Modifier.size(dot).clip(CircleShape).background(color)) }
    }
}

/** Busca qué gesto del usuario corresponde a la descripción "3 dedos ↑ deslizar arriba". */
private fun lastMatch(last: String, gestures: List<GestureDef>): Pair<GestureDef?, Kind?>? {
    val fingers = last.substringBefore(' ').toIntOrNull() ?: return null
    val kind = Kind.entries.firstOrNull { last.contains(" ${it.symbol} ") } ?: return null
    return gestures.firstOrNull { it.enabled && it.fingers == fingers && it.kind == kind.name } to kind
}
