package app.gestuberns.service

import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Display
import android.widget.Toast
import app.gestuberns.core.ActionSpec
import app.gestuberns.core.ActionType
import app.gestuberns.core.AppSettings
import app.gestuberns.core.Area
import app.gestuberns.core.Config
import app.gestuberns.core.GestureDef
import app.gestuberns.core.Mode
import app.gestuberns.core.Place
import app.gestuberns.core.Repo
import app.gestuberns.core.Shell
import app.gestuberns.core.describe
import app.gestuberns.engine.Gesture
import app.gestuberns.engine.Kind
import app.gestuberns.engine.RecognizerParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Modo del servicio elegido en Ajustes. */
object ServiceMode {
    const val AUTO = "AUTO"
    /** Servicio en primer plano + root/Shizuku, como GMD. */
    const val NO_A11Y = "NO_A11Y"
    /** Servicio de accesibilidad (y, sin root, tiras en los bordes). */
    const val A11Y = "A11Y"
}

/**
 * El cerebro de GestuBernS: recibe los gestos (del lector de toques con root/Shizuku o de las tiras
 * de borde), decide qué gesto del usuario corresponde y ejecuta la acción.
 *
 * Lo "hospeda" el servicio de accesibilidad o el servicio en primer plano (sin accesibilidad, como GMD).
 */
object Brain {
    private const val DOUBLE_TAP_MS = 320L

    private lateinit var app: Context
    private val thread = HandlerThread("gestu-brain").apply { start() }
    private val handler = Handler(thread.looper)
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val params = RecognizerParams()
    private lateinit var reader: TouchReader
    private lateinit var actions: ActionRunner

    /** Servicio de accesibilidad conectado (o null). */
    @Volatile var a11y: GestuService? = null
        private set
    /** Servicio en primer plano corriendo (o null). */
    @Volatile var fgs: EngineService? = null
        private set

    @Volatile private var defs: List<GestureDef> = emptyList()
    private var handledKey = ""
    // Toques seguidos (doble / triple toque)
    private var tapRun: Runnable? = null
    private var tapFingers = 0
    private var tapCount = 0

    // ---- Qué app está abierta ----
    @Volatile var foregroundPkg = ""; private set
    @Volatile private var currentApp = ""
    @Volatile private var previousApp = ""
    private var launchers: Set<String> = emptySet()
    private val launchable = HashMap<String, Boolean>()

    private var lastDevice = ""
    private var lastMode = ""

    private val tick = Runnable { reader.recognizer?.tick(SystemClock.uptimeMillis()) }

    @Synchronized
    fun init(ctx: Context) {
        if (::app.isInitialized) return
        app = ctx.applicationContext
        Repo.init(app)
        launchers = homePackages()
        actions = ActionRunner(app)
        reader = TouchReader(
            params,
            rotation = ::rotation,
            onGesture = { g -> handler.post { onGesture(g, "raw") } },
            scheduleTick = { ms -> handler.removeCallbacks(tick); handler.postDelayed(tick, ms) },
        )
        scope.launch { Repo.config.collect { c -> handler.post { apply(c) } } }
    }

    // ---------------- Servicios que lo hospedan ----------------

    fun attachA11y(svc: GestuService) {
        init(svc)
        a11y = svc
        launchers = homePackages()
        handler.post {
            refresh()
            // Con accesibilidad en automático, el servicio en primer plano sobra.
            if (Repo.settings.serviceMode != ServiceMode.NO_A11Y) fgs?.let { main.post { it.stopSelf() } }
        }
    }

    fun detachA11y(svc: GestuService) {
        if (a11y !== svc) return
        a11y = null
        handler.post { refresh() }
        ensure(app)
    }

    fun attachFgs(svc: EngineService) {
        init(svc)
        fgs = svc
        handler.post { refresh() }
    }

    fun detachFgs(svc: EngineService) {
        if (fgs !== svc) return
        fgs = null
        handler.post { refresh() }
    }

    /** ¿Hay algún servicio corriendo que pueda hacer andar los gestos? */
    fun running(): Boolean = a11y != null || fgs != null

    /**
     * Arranca o frena el servicio en primer plano según el modo elegido. Se puede llamar desde cualquier lado:
     * si Android no deja arrancarlo desde segundo plano, lo arranca con root/Shizuku.
     */
    fun ensure(ctx: Context) {
        init(ctx)
        scope.launch(Dispatchers.IO) { ensureNow() }
    }

    fun ensureNow() {
        val s = Repo.settings
        val wantFgs = s.enabled && when (s.serviceMode) {
            ServiceMode.A11Y -> false
            ServiceMode.NO_A11Y -> true
            else -> a11y == null
        }
        if (!wantFgs) { fgs?.let { f -> main.post { f.stopSelf() } }; return }
        if (fgs != null) return
        val mode = Shell.detect()
        if (mode == Mode.NONE) return // sin root ni Shizuku el servicio en primer plano no puede leer toques
        EngineService.start(app, mode)
    }

    // ---------------- Configuración ----------------

    private fun apply(c: Config) {
        defs = c.items
        params.minFingers = c.items.filter { it.enabled }.minOfOrNull { it.fingers }
            ?.coerceIn(Gesture.MIN_FINGERS, Gesture.MAX_FINGERS) ?: 3
        params.sizeMul = c.settings.swipeSize
        refresh()
    }

    /** Prende, apaga o reinicia el lector de toques. */
    private fun refresh() {
        if (!::reader.isInitialized) return
        val s = Repo.settings
        if (!s.enabled || !running()) { if (reader.running) reader.stop(); return }
        val changed = s.touchDevice != lastDevice || s.mode != lastMode
        lastDevice = s.touchDevice; lastMode = s.mode
        if (!reader.running) reader.start() else if (changed) reader.restart()
    }

    fun restartEngine() = handler.post { if (Repo.settings.enabled && running()) reader.restart() }

    // ---------------- Gestos ----------------

    /** Gesto que viene de las tiras de borde (modo sin root). */
    fun onStripGesture(g: Gesture) = handler.post { onGesture(g, "strip") }

    private data class Where(val place: Place, val pkg: String, val keyboard: Boolean)

    /** Dónde estamos: bloqueo, panel de notificaciones, pantalla de inicio o una app (y cuál). */
    private fun where(): Where {
        val svc = a11y
        var pkg: String
        val keyboard: Boolean
        if (svc != null) {
            pkg = svc.activePackage() ?: foregroundPkg
            keyboard = svc.keyboardVisible()
        } else {
            // Sin accesibilidad: le preguntamos al sistema con root/Shizuku (como hacía GMD).
            val mode = Shell.detect()
            val out = Shell.run(
                mode,
                "dumpsys window | grep -m1 mCurrentFocus; dumpsys input_method | grep -m1 -E 'mInputShown|isInputShown'",
                3000,
            ).output
            val focus = out.lineSequence().firstOrNull { it.contains("mCurrentFocus") } ?: ""
            pkg = Regex("""([A-Za-z0-9_.]+)/[A-Za-z0-9_.$]+""").find(focus)?.groupValues?.get(1)
                ?: if (focus.contains("NotificationShade") || focus.contains("StatusBar")) "com.android.systemui" else foregroundPkg
            keyboard = out.contains("InputShown=true")
            onForeground(pkg)
        }
        val place = when {
            locked() -> Place.LOCK
            pkg == "com.android.systemui" -> Place.NOTIFICATIONS
            pkg in launchers -> Place.HOME
            else -> Place.APPS
        }
        return Where(place, pkg, keyboard)
    }

    private fun candidates(g: Gesture, kind: Kind) = defs.filter {
        it.enabled && it.fingers == g.fingers && it.kind == kind.name && it.areaEnum.contains(g.startX, g.startY)
    }

    /** El gesto del usuario que corresponde (el de borde/zona gana al de "cualquier lugar") y su acción. */
    private fun find(g: Gesture, s: AppSettings): Pair<GestureDef, ActionSpec>? {
        var list = candidates(g, g.kind)
        if (list.isEmpty() && g.kind.isDiagonal && s.diagonalFallback) g.nearestCardinal?.let { list = candidates(g, it) }
        if (list.isEmpty()) return null // no hay nada asignado: ni preguntamos dónde estamos
        val w = where()
        val def = list.filter { w.place.name in it.worksIn && (!w.keyboard || it.withKeyboard) }
            .minByOrNull { if (it.areaEnum == Area.ANYWHERE) 1 else 0 } ?: return null
        val action = def.perApp[w.pkg] ?: def.action
        if (ActionType.of(action.type) == ActionType.NONE) return null
        return def to action
    }

    private fun onGesture(g: Gesture, source: String) {
        val s = Repo.settings
        if (!s.enabled) return
        val key = "$source:${g.session}"

        // Detectado con los dedos apoyados: solo cuenta si el gesto está en "inmediatamente".
        if (g.early) {
            val m = find(g, s) ?: return
            if (!m.first.immediate) return
            handledKey = key
            execute(g, m.first, m.second, s)
            return
        }
        Engine.lastGesture.value = g.describe()
        if (key == handledKey) return

        // Toques: si hay doble o triple toque con los mismos dedos, esperamos a ver si llegan más.
        if (g.kind == Kind.TAP) {
            fun has(k: Kind) = defs.any { it.enabled && it.fingers == g.fingers && it.kind == k.name }
            val maxTaps = when { has(Kind.TRIPLE_TAP) -> 3; has(Kind.DOUBLE_TAP) -> 2; else -> 1 }
            if (maxTaps > 1) {
                val pending = tapRun
                if (pending != null && tapFingers == g.fingers) {
                    handler.removeCallbacks(pending); tapCount++
                } else {
                    pending?.let { handler.removeCallbacks(it) }
                    tapCount = 1; tapFingers = g.fingers
                }
                if (tapCount >= maxTaps) { tapRun = null; fireTaps(g, tapCount); return }
                val n = tapCount
                val r = Runnable { tapRun = null; fireTaps(g, n) }
                tapRun = r
                handler.postDelayed(r, DOUBLE_TAP_MS)
                return
            }
        }
        find(g, s)?.let { execute(g, it.first, it.second, s) }
    }

    private fun fireTaps(g: Gesture, n: Int) {
        val d = g.copy(kind = when (n) { 1 -> Kind.TAP; 2 -> Kind.DOUBLE_TAP; else -> Kind.TRIPLE_TAP })
        Engine.lastGesture.value = d.describe()
        val s = Repo.settings
        find(d, s)?.let { execute(d, it.first, it.second, s) }
    }

    private fun execute(g: Gesture, def: GestureDef, spec: ActionSpec, s: AppSettings) {
        val type = ActionType.of(spec.type)
        if (type == ActionType.NONE) return
        if (s.paused && !def.ignorePause && type != ActionType.PAUSE_GESTURES) return
        Engine.lastGesture.value = g.describe()
        if (def.feedback) {
            if (s.vibration > 0) vibrate(s.vibration)
            if (s.showToast) toast("${g.fingers} ${g.kind.symbol}  ${spec.describe()}")
        }
        actions.run(spec)
    }

    fun toast(text: String) {
        main.post { Toast.makeText(app, text, Toast.LENGTH_SHORT).show() }
    }

    fun vibrate(strength: Int = Repo.settings.vibration) = runCatching {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
            app.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION") app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val amp = (strength * 255 / 100).coerceIn(1, 255)
        val effect = if (v.hasAmplitudeControl()) VibrationEffect.createOneShot(40, amp)
        else VibrationEffect.createOneShot((15 + strength / 2).toLong(), VibrationEffect.DEFAULT_AMPLITUDE)
        if (Build.VERSION.SDK_INT >= 33) {
            // "Accesibilidad": no se silencia aunque esté apagada la vibración al tocar.
            v.vibrate(effect, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_ACCESSIBILITY))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(effect, android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).build())
        }
    }

    private fun locked(): Boolean = runCatching {
        app.getSystemService(KeyguardManager::class.java).isKeyguardLocked
    }.getOrDefault(false)

    fun rotation(): Int = runCatching {
        app.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).rotation
    }.getOrDefault(0)

    // ---------------- App abierta / app anterior ----------------

    /** La accesibilidad avisa cada vez que cambia la ventana. */
    fun onForeground(pkg: String) {
        if (pkg in launchers) { foregroundPkg = pkg; return }
        if (pkg == app.packageName || !isLaunchable(pkg)) return
        synchronized(mru) { mru.remove(pkg); mru.add(0, pkg); if (mru.size > 20) mru.removeAt(mru.lastIndex) }
        foregroundPkg = pkg
        if (pkg != currentApp) {
            if (currentApp.isNotEmpty()) previousApp = currentApp
            currentApp = pkg
        }
    }

    private fun isLaunchable(pkg: String): Boolean = synchronized(launchable) {
        launchable.getOrPut(pkg) { app.packageManager.getLaunchIntentForPackage(pkg) != null }
    }

    fun isLauncher(pkg: String) = pkg in launchers

    /** Últimas apps abiertas (de la accesibilidad, mientras corre). */
    private val mru = ArrayList<String>()

    /** Ejecuta una acción (por ejemplo, desde el launchpad), con un pequeño retraso opcional. */
    fun runAction(spec: ActionSpec, delayMs: Long = 0) {
        handler.postDelayed({ actions.run(spec) }, delayMs)
    }

    /** ¿GestuBernS puede leer las estadísticas de uso (para las apps recientes)? */
    fun hasUsageAccess(): Boolean = runCatching {
        val ops = app.getSystemService(android.app.AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), app.packageName) ==
            android.app.AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    /** Se da el permiso de estadísticas de uso con root/Shizuku. Bloquea: llamar fuera del hilo principal. */
    fun grantUsageAccess(): Boolean {
        val m = Shell.detect()
        return m != Mode.NONE && Shell.run(m, "appops set ${app.packageName} GET_USAGE_STATS allow").ok
    }

    /** Las [n] apps usadas más recientemente (la más nueva primero), sin el launcher ni GestuBernS. */
    fun recentApps(n: Int): List<String> {
        if (n <= 0) return emptyList()
        val fromUsage = runCatching {
            val usm = app.getSystemService(UsageStatsManager::class.java)
            val now = System.currentTimeMillis()
            val ev = usm.queryEvents(now - 3 * 24 * 3600_000L, now)
            val seq = ArrayList<String>()
            val e = UsageEvents.Event()
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e)
                @Suppress("DEPRECATION")
                if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    val p = e.packageName
                    if (p in launchers || p == app.packageName || !isLaunchable(p)) continue
                    seq.remove(p); seq.add(p)
                }
            }
            seq.asReversed().take(n)
        }.getOrDefault(emptyList())
        if (fromUsage.isNotEmpty()) return fromUsage
        return synchronized(mru) { mru.take(n) }
    }

    /** La app a la que hay que volver con "app anterior". */
    fun previousAppTarget(): String? {
        if (a11y == null) usageApps()?.let { (cur, prev) ->
            if (cur.isNotEmpty()) { previousApp = prev; currentApp = cur }
        }
        val target = if (foregroundPkg == currentApp) previousApp else currentApp
        return target.takeIf { it.isNotEmpty() && it != foregroundPkg }
    }

    /**
     * Sin accesibilidad: las dos últimas apps usadas, según las estadísticas de uso de Android
     * (el permiso se lo da GestuBernS a sí misma con root/Shizuku).
     */
    private fun usageApps(): Pair<String, String>? = runCatching {
        val usm = app.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val ev = usm.queryEvents(now - 6 * 3600_000L, now)
        val seq = ArrayList<String>()
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            @Suppress("DEPRECATION")
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                val p = e.packageName
                if (p in launchers || p == app.packageName || !isLaunchable(p)) continue
                if (seq.lastOrNull() != p) { seq.remove(p); seq.add(p) }
            }
        }
        if (seq.isEmpty()) null else seq.last() to (seq.getOrNull(seq.size - 2) ?: "")
    }.getOrNull()

    private fun homePackages(): Set<String> = runCatching {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        app.packageManager.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }.toSet() + "com.android.systemui"
    }.getOrDefault(setOf("com.android.systemui"))
}
