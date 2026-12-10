package app.gestuberns.ui

import app.gestuberns.R
import app.gestuberns.t

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gestuberns.MainActivity
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.core.Folder
import app.gestuberns.core.Launchpad
import app.gestuberns.core.LpItem
import app.gestuberns.core.LpKind
import app.gestuberns.core.LpPosition
import app.gestuberns.core.Repo
import app.gestuberns.core.describe
import app.gestuberns.service.Brain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * El launchpad flotante: una ventana transparente encima de lo que estés usando,
 * con las apps recientes y tus ítems (apps, accesos directos, acciones y carpetas).
 */
class LaunchpadActivity : ComponentActivity() {

    override fun attachBaseContext(base: android.content.Context) { super.attachBaseContext(app.gestuberns.Lang.wrap(base)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        Brain.init(this)
        val id = intent?.getStringExtra("id").orEmpty()
        setContent {
            GestuTheme(opaque = false) {
                val config by Repo.config.collectAsState()
                val lp = config.launchpad(id) ?: config.launchpads.firstOrNull()
                if (lp == null) { finish(); return@GestuTheme }
                LaunchpadOverlay(lp, config.folders, onClose = { close() }, onRun = { run(it) }, onEdit = {
                    startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, 1).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    close()
                })
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Si se fue a otra app (o apretaste inicio), el launchpad se cierra solo.
        if (!isFinishing) close()
    }

    private fun close() {
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    /** Ejecuta un ítem: lo que abre pantallas se abre desde acá (estamos en primer plano); el resto, por el cerebro. */
    private fun run(spec: ActionSpec) {
        val type = ActionType.of(spec.type)
        val intent: Intent? = when (type) {
            ActionType.LAUNCH_APP -> packageManager.getLaunchIntentForPackage(spec.arg)
            ActionType.SHORTCUT -> runCatching { Intent.parseUri(spec.arg, Intent.URI_INTENT_SCHEME) }.getOrNull()
            ActionType.QAPP_GROUP -> app.gestuberns.core.Qapp.groupIntent(spec.arg)
            else -> null
        }
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            val ok = runCatching { startActivity(intent); true }.getOrDefault(false)
            if (!ok) Brain.runAction(spec)
        } else {
            // Atrás, inicio, linterna…: primero se cierra el launchpad para que actúe sobre lo de abajo.
            Brain.runAction(spec, delayMs = 180)
        }
        close()
    }
}

/** Una celda: lo que se ve (ícono + nombre) y qué hace al tocarla. */
private data class Cell(val key: String, val label: String, val icon: @Composable (Dp) -> Unit, val onClick: () -> Unit)

@Composable
fun LaunchpadOverlay(
    lp: Launchpad,
    folders: List<Folder>,
    onClose: () -> Unit,
    onRun: (ActionSpec) -> Unit,
    onEdit: () -> Unit,
    preview: Boolean = false,
) {
    val ctx = LocalContext.current
    var openFolder by remember { mutableStateOf<Folder?>(null) }
    var menu by remember { mutableStateOf(false) }
    var recents by remember { mutableStateOf<List<String>>(emptyList()) }
    var usageOk by remember { mutableStateOf(true) }
    val shown = remember { MutableTransitionState(!lp.animation) }.apply { targetState = true }

    val allGroups = Repo.config.collectAsState().value.qappGroups
    val qGroups = if (lp.qappGroupIds.isEmpty()) allGroups
    else allGroups.filter { it.id in lp.qappGroupIds }
    // Con root, los grupos de Q'App se actualizan solos cada vez que se abre el launchpad.
    LaunchedEffect(lp.qappRows) {
        if (lp.qappRows > 0 && !preview) withContext(Dispatchers.IO) { runCatching { app.gestuberns.core.Qapp.syncWithRoot() } }
    }

    LaunchedEffect(lp.recents) {
        if (lp.recents > 0) {
            recents = withContext(Dispatchers.IO) { Brain.recentApps(lp.recents) }
            usageOk = Brain.hasUsageAccess() || recents.isNotEmpty()
        }
    }
    BackHandler { if (openFolder != null) openFolder = null else onClose() }

    val textColor = Color(lp.textColor)
    val pos = LpPosition.of(lp.position)
    val screenW = LocalConfiguration.current.screenWidthDp
    val panelW = (screenW * lp.widthPct / 100).coerceAtLeast(160).dp
    val cellW = (panelW - (lp.padding * 2).dp) / lp.columns
    val labelH = if (lp.showLabels) (lp.labelSize * 1.5f).dp else 0.dp
    val cellH = lp.iconSize.dp + labelH + lp.spacing.dp + 6.dp
    val noRipple = remember { MutableInteractionSource() }

    fun itemCell(it: LpItem): Cell? = when (it.kind) {
        LpKind.FOLDER -> folders.firstOrNull { f -> f.id == it.folderId }?.let { f ->
            Cell(it.id, it.label.ifBlank { f.name }, { s -> FolderIcon(s, it.icon.ifBlank { f.icon }) }) { openFolder = f }
        }
        LpKind.ACTION -> Cell(
            it.id,
            it.label.ifBlank { if (ActionType.of(it.action.type) == ActionType.LAUNCH_APP) it.action.label.ifBlank { it.action.arg } else it.action.describe() },
            { s -> ActionIcon(it.action, s, tint = textColor, customIcon = it.icon) },
        ) { onRun(it.action) }
        else -> null
    }

    Box(
        Modifier.fillMaxSize()
            .background(if (lp.dim && !preview) Color.Black.copy(alpha = 0.35f) else Color.Transparent)
            .clickable(interactionSource = noRipple, indication = null) { onClose() }
            .safeDrawingPadding(),
    ) {
        AnimatedVisibility(
            visibleState = shown,
            enter = fadeIn(tween(140)) + scaleIn(tween(160), initialScale = 0.9f),
            modifier = Modifier.align(alignmentOf(pos)).padding(12.dp),
        ) {
            Column(
                Modifier.width(panelW)
                    .lpGlass(Color(lp.bgColor).copy(alpha = lp.bgOpacity / 100f), textColor, RoundedCornerShape(lp.corner.dp))
                    .clickable(interactionSource = noRipple, indication = null) {}
                    .padding(lp.padding.dp),
            ) {
                // ---- Encabezado ----
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val folder = openFolder
                    if (folder != null) {
                        IconButton(onClick = { openFolder = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t(R.string.back), tint = textColor) }
                        Text(folder.name, color = textColor, fontWeight = FontWeight.SemiBold, fontSize = (lp.labelSize + 3).sp, modifier = Modifier.weight(1f))
                    } else {
                        Text(
                            if (lp.recents > 0) t(R.string.recents) else lp.name,
                            color = textColor, fontWeight = FontWeight.SemiBold, fontSize = (lp.labelSize + 3).sp, modifier = Modifier.weight(1f),
                        )
                    }
                    if (!preview) Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = t(R.string.more), tint = textColor) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text(t(R.string.edit_launchpads)) }, onClick = { menu = false; onEdit() })
                            DropdownMenuItem(text = { Text(t(R.string.close)) }, onClick = { menu = false; onClose() })
                        }
                    }
                }

                val scroll = rememberScrollState()
                Column(Modifier.heightIn(max = cellH * lp.rows + 40.dp).verticalScroll(scroll)) {
                    val folder = openFolder
                    if (folder != null) {
                        Grid(folder.items.mapNotNull { itemCell(it) }, lp, cellW, textColor)
                        if (folder.items.isEmpty()) Text(t(R.string.folder_empty), color = textColor.copy(alpha = 0.7f), modifier = Modifier.padding(8.dp))
                    } else {
                        // ---- Recientes ----
                        if (lp.recents > 0) {
                            if (recents.isNotEmpty()) {
                                Grid(recents.take(lp.columns).map { pkg ->
                                    Cell("r-$pkg", appName(ctx, pkg), { s -> AppIcon(pkg, s.value.toInt()) }) {
                                        onRun(ActionSpec(ActionType.LAUNCH_APP.name, pkg, appName(ctx, pkg)))
                                    }
                                }, lp, cellW, textColor)
                            } else if (!usageOk && !preview) {
                                TextButton(onClick = {
                                    Thread {
                                        if (!Brain.grantUsageAccess()) {
                                            runCatching {
                                                ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            }
                                        }
                                    }.start()
                                    onClose()
                                }) { Text(t(R.string.allow_recents), color = textColor) }
                            }
                            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = textColor.copy(alpha = 0.15f))
                        }
                        // ---- Secciones (cada "nueva línea" empieza una) ----
                        val sections = ArrayList<Pair<String, MutableList<LpItem>>>()
                        sections += "" to ArrayList()
                        lp.items.forEach { if (it.kind == LpKind.NEWLINE) sections += it.label to ArrayList() else sections.last().second += it }
                        sections.forEach { (title, items) ->
                            if (title.isNotBlank()) {
                                Text(
                                    title, color = textColor, fontWeight = FontWeight.SemiBold, fontSize = (lp.labelSize + 3).sp,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                                )
                                HorizontalDivider(color = textColor.copy(alpha = 0.15f))
                                Spacer(Modifier.size(4.dp))
                            }
                            Grid(items.mapNotNull { itemCell(it) }, lp, cellW, textColor)
                        }
                        if (lp.items.isEmpty() && (lp.qappRows == 0 || qGroups.isEmpty())) {
                            Text(
                                t(R.string.launchpad_empty),
                                color = textColor.copy(alpha = 0.75f), modifier = Modifier.padding(8.dp),
                            )
                        }
                    }
                }

                // ---- Grupos de Q'App, abajo de todo: franja de otro color con las dos apps vinculadas ----
                if (openFolder == null && lp.qappRows > 0 && qGroups.isNotEmpty()) {
                    val band = Color(lp.qappColor)
                    val bandText = if (0.2126f * band.red + 0.7152f * band.green + 0.0722f * band.blue > 0.55f) Color(0xFF1A1A1A) else Color.White
                    Spacer(Modifier.size(8.dp))
                    Column(
                        Modifier.fillMaxWidth()
                            .background(band, RoundedCornerShape((lp.corner * 0.7f).dp))
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp)) {
                            AppLogo(20.dp)
                            Icon(
                                androidx.compose.material.icons.Icons.Filled.Link, contentDescription = null, tint = bandText.copy(alpha = 0.8f),
                                modifier = Modifier.padding(horizontal = 4.dp).size(16.dp),
                            )
                            AppIcon(app.gestuberns.core.Qapp.PKG, 20)
                            Spacer(Modifier.width(8.dp))
                            Text("Q'app", color = bandText, fontWeight = FontWeight.SemiBold, fontSize = (lp.labelSize + 3).sp)
                        }
                        Column(Modifier.heightIn(max = cellH * lp.qappRows + 8.dp).verticalScroll(rememberScrollState())) {
                            Grid(qGroups.map { g ->
                                Cell("q-${g.id}", g.name, { s -> QappGroupIcon(g, s) }) { onRun(app.gestuberns.core.Qapp.groupSpec(g)) }
                            }, lp, cellW - (12.dp / lp.columns), bandText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Grid(cells: List<Cell>, lp: Launchpad, cellW: Dp, textColor: Color) {
    cells.chunked(lp.columns).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = (lp.spacing / 2).dp)) {
            row.forEach { c ->
                Column(
                    Modifier.width(cellW).clickable(onClick = c.onClick).padding(vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    c.icon(lp.iconSize.dp)
                    if (lp.showLabels) {
                        Text(
                            c.label, color = textColor, fontSize = lp.labelSize.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun alignmentOf(p: LpPosition): Alignment = when (p) {
    LpPosition.CENTER -> Alignment.Center
    LpPosition.TOP -> Alignment.TopCenter
    LpPosition.BOTTOM -> Alignment.BottomCenter
    LpPosition.LEFT -> Alignment.CenterStart
    LpPosition.RIGHT -> Alignment.CenterEnd
    LpPosition.TOP_LEFT -> Alignment.TopStart
    LpPosition.TOP_RIGHT -> Alignment.TopEnd
    LpPosition.BOTTOM_LEFT -> Alignment.BottomStart
    LpPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
}

fun appName(ctx: android.content.Context, pkg: String): String = runCatching {
    val pm = ctx.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

/**
 * Vidrio ahumado del panel: respeta el color y la transparencia elegidos,
 * y le suma un brillo arriba y un borde fino que contrasta con el texto.
 * Así se lee igual sobre una app clara que sobre una oscura.
 */
private fun Modifier.lpGlass(bg: Color, text: Color, shape: androidx.compose.ui.graphics.Shape): Modifier {
    val lightText = 0.2126f * text.red + 0.7152f * text.green + 0.0722f * text.blue > 0.5f
    val shine = if (lightText) Color.White else Color.Black
    return this
        .clip(shape)
        .background(bg)
        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(shine.copy(alpha = 0.07f), Color.Transparent)))
        .border(
            1.dp,
            androidx.compose.ui.graphics.Brush.verticalGradient(listOf(shine.copy(alpha = 0.22f), shine.copy(alpha = 0.06f))),
            shape,
        )
}
