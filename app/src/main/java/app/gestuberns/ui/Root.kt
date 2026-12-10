package app.gestuberns.ui

import app.gestuberns.R
import app.gestuberns.t

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
fun Root(startTab: Int) {
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    val tabs = listOf(
        Triple(t(R.string.gestures), Icons.Filled.TouchApp, 0),
        Triple("Launchpad", Icons.Filled.Apps, 1),
        Triple(t(R.string.status), Icons.Filled.MonitorHeart, 2),
        Triple(t(R.string.settings), Icons.Filled.Settings, 3),
    )
    Scaffold(
        modifier = Modifier.glassBackground(),
        containerColor = Color.Transparent,
        bottomBar = {
            val cs = MaterialTheme.colorScheme
            // Barra compacta (~64 dp + inset): ícono en cápsula ámbar suave y etiqueta siempre visible.
            Row(
                Modifier.fillMaxWidth()
                    .background(cs.surfaceContainerLow.copy(alpha = 0.96f))
                    .drawBehind { drawLine(cs.onSurface.copy(alpha = 0.08f), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                    .navigationBarsPadding()
                    .height(64.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { (label, icon, i) ->
                    val sel = tab == i
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .selectable(selected = sel, role = Role.Tab, onClick = { tab = i }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier.size(width = 56.dp, height = 30.dp).clip(CircleShape)
                                .background(if (sel) cs.primary.copy(alpha = 0.16f) else Color.Transparent),
                            contentAlignment = Alignment.Center,
                        ) { Icon(icon, contentDescription = null, tint = if (sel) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(22.dp)) }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            label, fontSize = 12.sp, maxLines = 1,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) cs.onSurface else cs.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> GesturesScreen(onOpenStatus = { tab = 2 })
                1 -> LaunchpadScreen()
                2 -> HomeScreen()
                else -> SettingsScreen()
            }
        }
    }
}
