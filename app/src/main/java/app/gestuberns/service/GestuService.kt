package app.gestuberns.service

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import app.gestuberns.core.Area
import app.gestuberns.core.Config
import app.gestuberns.core.Repo
import app.gestuberns.engine.Pt
import app.gestuberns.engine.Recognizer
import app.gestuberns.engine.RecognizerParams
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Servicio de accesibilidad (opcional si hay root o Shizuku):
 * - hace las acciones de sistema más rápido (atrás, inicio, recientes…) y deja abrir apps sin shell;
 * - avisa qué app está abierta;
 * - SIN root ni Shizuku, pone tiras invisibles en los bordes para los gestos de 1 dedo desde el borde.
 */
class GestuService : AccessibilityService() {

    companion object {
        @Volatile var instance: GestuService? = null
            private set
    }

    private val main = Handler(Looper.getMainLooper())
    private val scope = MainScope()

    // ---- Tiras de borde (modo sin root) ----
    private val strips = ArrayList<View>()
    private var stripsKey = ""
    private val stripParams = RecognizerParams().apply { minFingers = 1 }
    private val stripTick = Runnable { stripRec.tick(SystemClock.uptimeMillis()) }
    private val stripRec: Recognizer = Recognizer(
        stripParams,
        rotation = { 0 }, // las tiras ya trabajan en coordenadas de pantalla
        emit = { g -> Brain.onStripGesture(g) },
        scheduleTick = { ms -> main.removeCallbacks(stripTick); main.postDelayed(stripTick, ms) },
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Repo.init(this)
        Brain.attachA11y(this)
        scope.launch {
            combine(Repo.config, Engine.status) { c, st -> c to st.listening }.collect { (c, listening) ->
                updateStrips(c, listening)
            }
        }
    }

    override fun onDestroy() {
        instance = null
        removeStrips()
        Brain.detachA11y(this)
        scope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        Brain.onForeground(pkg)
    }

    fun activePackage(): String? = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()

    fun keyboardVisible(): Boolean = runCatching {
        windows.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
    }.getOrDefault(false)

    // ---------------- Tiras de borde ----------------

    /** Solo cuando el lector de toques no anda (sin root ni Shizuku) y hay gestos de borde. */
    private fun updateStrips(c: Config, listening: Boolean) {
        val s = c.settings
        val edges = if (s.enabled && !listening && s.serviceMode != ServiceMode.NO_A11Y) {
            c.items.filter { it.enabled && it.areaEnum.isEdge }.map { it.areaEnum }.toSortedSet()
        } else sortedSetOf()
        stripParams.sizeMul = s.swipeSize
        val key = edges.joinToString() + "|" + s.showStrips
        if (key == stripsKey) return
        stripsKey = key
        removeStrips()
        edges.forEach { addStrip(it, s.showStrips) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun addStrip(edge: Area, visible: Boolean) {
        val wm = getSystemService(WindowManager::class.java)
        val thick = if (edge == Area.LEFT_EDGE || edge == Area.RIGHT_EDGE) dp(14) else dp(12)
        val (w, h, gravity) = when (edge) {
            Area.LEFT_EDGE -> Triple(thick, WindowManager.LayoutParams.MATCH_PARENT, Gravity.START or Gravity.CENTER_VERTICAL)
            Area.RIGHT_EDGE -> Triple(thick, WindowManager.LayoutParams.MATCH_PARENT, Gravity.END or Gravity.CENTER_VERTICAL)
            Area.TOP_EDGE -> Triple(WindowManager.LayoutParams.MATCH_PARENT, thick, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            else -> Triple(WindowManager.LayoutParams.MATCH_PARENT, thick, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        }
        val lp = WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.gravity = gravity
            if (Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        val v = View(this)
        v.setBackgroundColor(if (visible) 0x553FD0F5 else 0x00000000)
        v.setOnTouchListener { _, e -> feedStrip(e); true }
        runCatching { wm.addView(v, lp); strips += v }
    }

    private fun removeStrips() {
        val wm = getSystemService(WindowManager::class.java)
        strips.forEach { runCatching { wm.removeView(it) } }
        strips.clear()
    }

    private fun screenSize(): Pair<Int, Int> {
        val wm = getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }
    }

    /** Pasa los toques de la tira al reconocedor, en coordenadas de pantalla (0..1). */
    private fun feedStrip(e: MotionEvent) {
        val (w, h) = screenSize()
        if (w <= 0 || h <= 0) return
        stripParams.aspect = h.toFloat() / w
        val action = e.actionMasked
        val m = HashMap<Int, Pt>()
        for (i in 0 until e.pointerCount) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) continue
            if (action == MotionEvent.ACTION_POINTER_UP && i == e.actionIndex) continue
            m[e.getPointerId(i)] = Pt((e.getRawX(i) / w).coerceIn(0f, 1f), (e.getRawY(i) / h).coerceIn(0f, 1f))
        }
        stripRec.onFrame(SystemClock.uptimeMillis(), m)
    }
}
