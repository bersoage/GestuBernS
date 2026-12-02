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
import app.gestuberns.core.Area
import app.gestuberns.core.Config
import app.gestuberns.core.GestureDef
import app.gestuberns.core.Place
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

    /** Los gestos del usuario (se actualiza solo cuando cambia la configuración). */
    @Volatile private var defs: List<GestureDef> = emptyList()
    /** Sesión que ya se ejecutó "inmediatamente" (para no repetirla al soltar). */
    private var handledSession = -1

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
        defs = c.items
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

    private data class Where(val place: Place, val pkg: String, val keyboard: Boolean)

    /** Dónde estamos: bloqueo, panel de notificaciones, pantalla de inicio o una app (y cuál). */
    private fun where(): Where {
        val pkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull() ?: foregroundPkg
        val place = when {
            locked() -> Place.LOCK
            pkg == "com.android.systemui" -> Place.NOTIFICATIONS
            pkg in launchers -> Place.HOME
            else -> Place.APPS
        }
        return Where(place, pkg, keyboardVisible())
    }

    /** El gesto del usuario que corresponde (el de borde/zona gana al de "cualquier lugar") y su acción. */
    private fun find(g: Gesture, w: Where, s: AppSettings): Pair<GestureDef, ActionSpec>? {
        fun candidates(kind: Kind) = defs.filter {
            it.enabled && it.fingers == g.fingers && it.kind == kind.name &&
                it.areaEnum.contains(g.startX, g.startY) &&
                w.place.name in it.worksIn && (!w.keyboard || it.withKeyboard)
        }.sortedBy { if (it.areaEnum == Area.ANYWHERE) 1 else 0 }

        var list = candidates(g.kind)
        if (list.isEmpty() && g.kind.isDiagonal && s.diagonalFallback) g.nearestCardinal?.let { list = candidates(it) }
        val def = list.firstOrNull() ?: return null
        val action = def.perApp[w.pkg] ?: def.action
        if (ActionType.of(action.type) == ActionType.NONE) return null
        return def to action
    }

    private fun onGesture(g: Gesture) {
        val s = Repo.settings
        if (!s.enabled) return
        val w = where()

        // Detectado con los dedos apoyados: solo cuenta si el gesto está en "inmediatamente".
        if (g.early) {
            val m = find(g, w, s) ?: return
            if (!m.first.immediate) return
            handledSession = g.session
            execute(g, m.first, m.second, s)
            return
        }
        Engine.lastGesture.value = g.describe()
        if (g.session == handledSession) return

        // Toque simple: si hay "doble toque" con los mismos dedos, esperamos a ver si llega el segundo.
        if (g.kind == Kind.TAP && defs.any { it.enabled && it.fingers == g.fingers && it.kind == Kind.DOUBLE_TAP.name }) {
            val pending = pendingTap
            if (pending != null && pendingTapFingers == g.fingers) {
                main.removeCallbacks(pending); pendingTap = null
                val d = g.copy(kind = Kind.DOUBLE_TAP)
                Engine.lastGesture.value = d.describe()
                find(d, w, s)?.let { execute(d, it.first, it.second, s) }
            } else {
                pending?.let { main.removeCallbacks(it) }
                val single = find(g, w, s)
                val r = Runnable { pendingTap = null; single?.let { execute(g, it.first, it.second, Repo.settings) } }
                pendingTap = r; pendingTapFingers = g.fingers
                main.postDelayed(r, DOUBLE_TAP_MS)
            }
            return
        }
        find(g, w, s)?.let { execute(g, it.first, it.second, s) }
    }

    private fun execute(g: Gesture, def: GestureDef, spec: ActionSpec, s: AppSettings) {
        val type = ActionType.of(spec.type)
        if (type == ActionType.NONE) return
        if (s.paused && !def.ignorePause && type != ActionType.PAUSE_GESTURES) return
        Engine.lastGesture.value = g.describe()
        if (def.feedback) feedback(s, "${g.fingers} ${g.kind.symbol}  ${spec.describe()}")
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
