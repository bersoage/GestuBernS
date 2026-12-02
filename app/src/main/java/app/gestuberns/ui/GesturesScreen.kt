package app.gestuberns.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.gestuberns.core.ActionType
import app.gestuberns.core.Repo
import app.gestuberns.core.describe
import app.gestuberns.engine.Gesture
import app.gestuberns.engine.Kind

@Composable
fun GesturesScreen() {
    val config by Repo.config.collectAsState()
    var fingers by rememberSaveable { mutableIntStateOf(3) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Gestos", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                ChoiceChips(
                    options = (Gesture.MIN_FINGERS..Gesture.MAX_FINGERS).map { it to "$it dedos" },
                    selected = fingers,
                    onSelect = { fingers = it },
                )
                if (fingers == 3) Hint("Ojo: HyperOS usa 3 dedos ↓ para la captura. Si lo asignás acá, apagá ese atajo en Ajustes → Ajustes adicionales → Atajos de gestos.")
                if (fingers == 2) Hint("Los gestos de 2 dedos se activan solo si les asignás algo. Ojo: pellizcar y deslizar con 2 dedos chocan con el zoom y el scroll de las apps; los toques, el doble toque y mantener apretado son más seguros.")
            }
        }
        items(Kind.entries.toList(), key = { it.name }) { kind ->
            val key = Gesture.key(fingers, kind)
            val spec = config.gestures[key]
            val assigned = spec != null && spec.type != ActionType.NONE.name
            ListItem(
                modifier = Modifier.clickable { editing = key },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                leadingContent = {
                    Box(
                        Modifier.size(40.dp).background(
                            if (assigned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                            CircleShape,
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            kind.symbol, style = MaterialTheme.typography.titleMedium,
                            color = if (assigned) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                headlineContent = { Text(kind.label) },
                supportingContent = {
                    Text(
                        if (assigned) spec!!.describe() else "Sin asignar",
                        color = if (assigned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
            )
        }
        item { Box(Modifier.padding(8.dp)) }
    }

    editing?.let { key ->
        val parts = key.split(":")
        val title = "${parts[0]} dedos · ${runCatching { Kind.valueOf(parts[1]).label }.getOrDefault(parts[1])}"
        ActionPicker(
            title = title,
            current = config.gestures[key],
            onDismiss = { editing = null },
            onPick = { spec -> Repo.setAction(key, spec); editing = null },
        )
    }
}
