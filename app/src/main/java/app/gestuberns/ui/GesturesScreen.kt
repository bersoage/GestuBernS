package app.gestuberns.ui

import androidx.compose.foundation.clickable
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
import app.gestuberns.service.A11y
import app.gestuberns.service.Engine
import kotlinx.coroutines.delay

/** Pantalla principal: tus gestos y el botón NUEVO. */
@Composable
fun GesturesScreen(onOpenStatus: () -> Unit) {
    val ctx = LocalContext.current
    val config by Repo.config.collectAsState()
    val gestures = config.items
    val engine by Engine.status.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    // null = cerrado; "" = gesto nuevo; otra cosa = id del gesto que se edita
    var editor by rememberSaveable { mutableStateOf<String?>(null) }

    var serviceOk by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) { serviceOk = A11y.isEnabled(ctx) && A11y.isRunning(); delay(2000) }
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("GestuBernS", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "${gestures.size} gestos · Activados: ${gestures.count { it.enabled }}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (problem != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenStatus() },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(problem, color = MaterialTheme.colorScheme.onErrorContainer, fontWeight = FontWeight.SemiBold)
                                Text("Tocá para arreglarlo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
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
                        placeholder = { Text("Buscar") },
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (gestures.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Todavía no tenés gestos", style = MaterialTheme.typography.titleMedium)
                        Hint("Tocá NUEVO para crear el primero.")
                    }
                }
            }
            val shown = if (query.isBlank()) gestures else gestures.filter {
                val k = it.kindOrNull
                it.action.describe().contains(query, true) || (k?.label?.contains(query, true) == true) || "${it.fingers}" == query.trim()
            }
            items(shown, key = { it.id }) { g ->
                val k = g.kindOrNull
                ListItem(
                    modifier = Modifier.clickable { editor = g.id },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = { GestureBadge(g.fingers, k, g.enabled) },
                    headlineContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (ActionType.of(g.action.type) == ActionType.LAUNCH_APP) {
                                AppIcon(g.action.arg, size = 22)
                                Text("  ")
                            }
                            Text(
                                if (ActionType.of(g.action.type) == ActionType.NONE) "Solo acciones por app" else g.action.describe(),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    },
                    supportingContent = {
                        Text(g.shortLabel() + if (g.perApp.isNotEmpty()) " · ${g.perApp.size} apps aparte" else "")
                    },
                    trailingContent = { Switch(checked = g.enabled, onCheckedChange = { Repo.setGestureEnabled(g.id, it) }) },
                )
            }
        }

        ExtendedFloatingActionButton(
            onClick = { editor = "" },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("NUEVO", fontWeight = FontWeight.Bold) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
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
