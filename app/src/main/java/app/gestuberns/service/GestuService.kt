package app.gestuberns.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.core.AppSettings
import app.gestuberns.core.Config
import app.gestuberns.core.Repo
import app.gestuberns.core.describe
import app.gestuberns.engine.Gesture
import app.gestuberns.engine.Kind
import app.gestuberns.engine.RecognizerParams
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Servicio de accesibilidad: arranca el lector de toques, recibe los gestos y ejecuta las acciones.
 * Al ser de accesibilidad, Android lo deja abrir apps y hacer "atrás", "inicio", etc. desde segundo plano.
 */
class GestuService : AccessibilityService() {

    companion object {
        @Volatile var instance: GestuService? = null
            private set
        private const val DOUBLE_TAP_MS = 320L
    }

    private val main = Handler(Looper.getMainLooper())
    private val scope = MainScope()
    private val params = RecognizerParams()
    private lateinit var reader: TouchReader
    private lateinit var actions: ActionRunner

    private var pendingTap: Runnable? = null
    private var pendingTapFingers = 0

    // ---- Qué app está abierta (para "app anterior" y "cerrar app") ----
    @Volatile var foregroundPkg = ""; private set
    @Volatile var currentApp = ""; private set
    @Volatile var previousApp = ""; private set
    private var launchers: Set<String> = emptySet()
    private val launchable = HashMap<String, Boolean>()

    /** Gestos activos por clave "dedos:TIPO". */
    @Volatile private var active: Map<String, ActionSpec> = emptyMap()

    private var lastDevice = ""
    private var lastMode = ""

    private val tick = Runnable { reader.recognizer?.tick(SystemClock.uptimeMillis()) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Repo.init(this)
        launchers = homePackages()
        actions = ActionRunner(this)
        reader = TouchReader(
            params,
            rotation = ::rotation,
            onGesture = { g -> main.post { onGesture(g) } },
            scheduleTick = { ms -> main.removeCallbacks(tick); main.postDelayed(tick, ms) },
        )
        scope.launch { Repo.config.collect { apply(it) } }
    }

    private fun apply(c: Config) {
        val s = c.settings
        // Los gestos con pocos dedos solo se escuchan si tienen algo asignado (así no molestan al zoom o al scroll).
        active = c.activeMap()
        params.minFingers = c.items.filter { it.enabled }.minOfOrNull { it.fingers }
            ?.coerceIn(Gesture.MIN_FINGERS, Gesture.MAX_FINGERS) ?: 3
        params.sizeMul = s.swipeSize
        if (!s.enabled) { if (reader.running) reader.stop(); return }
        val changed = s.touchDevice != lastDevice || s.mode != lastMode
        lastDevice = s.touchDevice; lastMode = s.mode
        if (!reader.running) reader.start() else if (changed) reader.restart()
    }

    /** Reinicia el lector (por ejemplo, después de dar permiso de Shizuku). */
    fun restartEngine() { if (Repo.settings.enabled) reader.restart() }

    override fun onDestroy() {
        instance = null
        if (::reader.isInitialized) reader.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() {}

    // ---------------- Gestos ----------------

    private fun lookup(g: Gesture, s: AppSettings): ActionSpec? {
        val map = active
        map[g.key]?.let { return it }
        if (g.kind.isDiagonal && s.diagonalFallback) g.nearestCardinal?.let { return map[Gesture.key(g.fingers, it)] }
        return null
    }

    private fun onGesture(g: Gesture) {
        val s = Repo.settings
        Engine.lastGesture.value = g.describe()
        if (!s.enabled) return

        // Toque simple: si hay "doble toque" asignado con los mismos dedos, esperamos a ver si llega el segundo.
        if (g.kind == Kind.TAP) {
            val dbl = active[Gesture.key(g.fingers, Kind.DOUBLE_TAP)]
            if (dbl != null) {
                val pending = pendingTap
                if (pending != null && pendingTapFingers == g.fingers) {
                    main.removeCallbacks(pending); pendingTap = null
                    val d = Gesture(g.fingers, Kind.DOUBLE_TAP)
                    Engine.lastGesture.value = d.describe()
                    execute(d, dbl, s)
                } else {
                    pending?.let { main.removeCallbacks(it) }
                    val single = lookup(g, s)
                    val r = Runnable { pendingTap = null; single?.let { execute(g, it, Repo.settings) } }
                    pendingTap = r; pendingTapFingers = g.fingers
                    main.postDelayed(r, DOUBLE_TAP_MS)
                }
                return
            }
        }
        lookup(g, s)?.let { execute(g, it, s) }
    }

    private fun execute(g: Gesture, spec: ActionSpec, s: AppSettings) {
        val type = ActionType.of(spec.type)
        if (type == ActionType.NONE) return
        val always = type == ActionType.PAUSE_GESTURES
        if (!always) {
            if (s.paused) return
            if (s.pauseOnKeyboard && keyboardVisible()) return
            if (!s.activeOnLockScreen && locked()) return
        }
        feedback(s, "${g.fingers} ${g.kind.symbol}  ${spec.describe()}")
        actions.run(spec)
    }

    private fun feedback(s: AppSettings, text: String) {
        if (s.vibration > 0) vibrate(s.vibration)
        if (s.showToast) toast(text)
    }

    fun toast(text: String) {
        main.post { Toast.makeText(this, text, Toast.LENGTH_SHORT).show() }
    }

    private fun vibrate(strength: Int) = runCatching {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION") getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
        val amp = (strength * 255 / 100).coerceIn(1, 255)
        v.vibrate(VibrationEffect.createOneShot(28, amp))
    }

    private fun keyboardVisible(): Boolean = runCatching {
        windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
    }.getOrDefault(false)

    private fun locked(): Boolean = runCatching {
        getSystemService(KeyguardManager::class.java).isKeyguardLocked
    }.getOrDefault(false)

    private fun rotation(): Int = runCatching {
        getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).rotation
    }.getOrDefault(0)

    // ---------------- App abierta ----------------

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in launchers) { foregroundPkg = pkg; return }
        if (!isLaunchable(pkg)) return
        foregroundPkg = pkg
        if (pkg != currentApp) {
            if (currentApp.isNotEmpty()) previousApp = currentApp
            currentApp = pkg
        }
    }

    private fun isLaunchable(pkg: String): Boolean = launchable.getOrPut(pkg) {
        packageManager.getLaunchIntentForPackage(pkg) != null
    }

    fun isLauncher(pkg: String) = pkg in launchers

    /** La app a la que hay que volver con "app anterior". */
    fun previousAppTarget(): String? {
        val target = if (foregroundPkg == currentApp) previousApp else currentApp
        return target.takeIf { it.isNotEmpty() && it != foregroundPkg }
    }

    private fun homePackages(): Set<String> = runCatching {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }.toSet() + "com.android.systemui"
    }.getOrDefault(setOf("com.android.systemui"))
}
