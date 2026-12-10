package app.gestuberns.engine

import app.gestuberns.t

import app.gestuberns.R

/** Los tipos de gesto que reconoce el motor. */
enum class Kind(@androidx.annotation.StringRes private val labelId: Int, val symbol: String) {
    UP(R.string.k_up, "↑"),
    DOWN(R.string.k_down, "↓"),
    LEFT(R.string.k_left, "←"),
    RIGHT(R.string.k_right, "→"),
    UP_LEFT(R.string.k_ul, "↖"),
    UP_RIGHT(R.string.k_ur, "↗"),
    DOWN_LEFT(R.string.k_dl, "↙"),
    DOWN_RIGHT(R.string.k_dr, "↘"),
    PINCH_IN(R.string.k_pinch_in, "⤡"),
    PINCH_OUT(R.string.k_pinch_out, "⤢"),
    ROTATE_CW(R.string.k_cw, "↻"),
    ROTATE_CCW(R.string.k_ccw, "↺"),
    TAP(R.string.k_tap, "•"),
    DOUBLE_TAP(R.string.k_double, "••"),
    TRIPLE_TAP(R.string.k_triple, "•••"),
    LONG_PRESS(R.string.k_long, "◉");

    val label: String get() = t(labelId)

    val isDiagonal get() = this == UP_LEFT || this == UP_RIGHT || this == DOWN_LEFT || this == DOWN_RIGHT
}

data class Gesture(
    val fingers: Int,
    val kind: Kind,
    /** Para diagonales: la dirección recta más cercana (por si la diagonal no tiene acción). */
    val nearestCardinal: Kind? = null,
    /** true = se detectó con los dedos todavía apoyados (para "ejecutar inmediatamente"). */
    val early: Boolean = false,
    /** Número de sesión (de apoyar el primer dedo a levantar el último). */
    val session: Int = 0,
    /** Dónde arrancó el gesto, en la pantalla tal como se ve (0..1, arriba-izquierda = 0,0). */
    val startX: Float = 0.5f,
    val startY: Float = 0.5f,
) {
    val key: String get() = key(fingers, kind)
    fun describe(): String = t(R.string.gesture_describe, fingers, kind.symbol, kind.label.lowercase())

    companion object {
        const val MIN_FINGERS = 1
        const val MAX_FINGERS = 5
        fun key(fingers: Int, kind: Kind) = "$fingers:${kind.name}"
    }
}

/** Punto en unidades del motor: x de 0 a 1 (ancho natural del panel), y de 0 a [aspect]. */
data class Pt(val x: Float, val y: Float)
