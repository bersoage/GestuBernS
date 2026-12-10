package app.gestuberns

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import app.gestuberns.core.Notifier
import app.gestuberns.core.Repo
import app.gestuberns.service.Brain
import app.gestuberns.ui.GestuTheme
import app.gestuberns.ui.Root
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(base: android.content.Context) { super.attachBaseContext(app.gestuberns.Lang.wrap(base)) }

    companion object {
        /** Pestaña a abrir (0 gestos, 1 launchpad, 2 estado, 3 ajustes). */
        const val EXTRA_TAB = "tab"
    }

    private val shizukuListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        if (result == PackageManager.PERMISSION_GRANTED) Brain.restartEngine()
    }

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Repo.init(this)
        Notifier.channels(this)
        runCatching { Shizuku.addRequestPermissionResultListener(shizukuListener) }

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)

        val openUpdates = intent?.getBooleanExtra(Notifier.EXTRA_OPEN_UPDATE, false) == true
        val tab = if (openUpdates) 3 else intent?.getIntExtra(EXTRA_TAB, 0) ?: 0
        setContent { GestuTheme { Root(tab) } }
    }

    override fun onResume() {
        super.onResume()
        Brain.ensure(this)
    }

    override fun onDestroy() {
        runCatching { Shizuku.removeRequestPermissionResultListener(shizukuListener) }
        super.onDestroy()
    }
}
