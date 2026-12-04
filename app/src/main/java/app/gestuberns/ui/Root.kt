package app.gestuberns.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
        Triple("Gestos", Icons.Filled.TouchApp, 0),
        Triple("Launchpad", Icons.Filled.Apps, 1),
        Triple("Estado", Icons.Filled.MonitorHeart, 2),
        Triple("Ajustes", Icons.Filled.Settings, 3),
    )
    Scaffold(
        modifier = Modifier.glassBackground(),
        containerColor = Color.Transparent,
        bottomBar = {
            val cs = MaterialTheme.colorScheme
            NavigationBar(
                containerColor = cs.surfaceContainerLow.copy(alpha = 0.96f),
                modifier = Modifier.drawBehind {
                    drawLine(cs.onSurface.copy(alpha = 0.08f), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                },
            ) {
                tabs.forEach { (label, icon, i) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(label, fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = cs.primary,
                            selectedTextColor = cs.onSurface,
                            indicatorColor = cs.primary.copy(alpha = 0.16f),
                            unselectedIconColor = cs.onSurfaceVariant,
                            unselectedTextColor = cs.onSurfaceVariant,
                        ),
                    )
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
