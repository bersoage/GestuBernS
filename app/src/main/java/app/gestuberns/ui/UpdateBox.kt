package app.gestuberns.ui

import app.gestuberns.R
import app.gestuberns.t

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.gestuberns.core.Mode
import app.gestuberns.core.Shell
import app.gestuberns.core.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Tarjeta "hay una beta nueva": la baja y la instala (sola con root/Shizuku). */
@Composable
fun UpdateBox(latest: Int) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(-1) }
    var message by remember { mutableStateOf<String?>(null) }

    SectionCard(t(R.string.new_version, latest)) {
        if (busy) {
            if (progress >= 0) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        message?.let { Hint(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy, onClick = {
                busy = true; message = t(R.string.downloading); progress = -1
                scope.launch {
                    val apk = Updater.download(ctx, latest) { p -> progress = p }
                    if (apk == null) {
                        message = t(R.string.download_failed)
                        busy = false
                        return@launch
                    }
                    val mode = withContext(Dispatchers.IO) { Shell.detect() }
                    if (mode != Mode.NONE) {
                        message = t(R.string.installing_with, mode.label)
                        if (Updater.installSilently(mode, apk)) return@launch
                    }
                    if (!Updater.canInstall(ctx)) {
                        message = t(R.string.allow_install)
                        Updater.openInstallPermission(ctx)
                    } else {
                        Updater.openInstaller(ctx, apk)
                        message = null
                    }
                    busy = false
                }
            }) { Text(t(R.string.install)) }
            TextButton(onClick = { Updater.openInBrowser(ctx, Updater.releaseUrl(latest)) }) { Text(t(R.string.see_github)) }
        }
    }
}
