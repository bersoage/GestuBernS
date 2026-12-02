package app.gestuberns.engine

/** Los tipos de gesto que reconoce el motor. */
enum class Kind(val label: String, val symbol: String) {
    UP("Deslizar arriba", "↑"),
    DOWN("Deslizar abajo", "↓"),
    LEFT("Deslizar a la izquierda", "←"),
    RIGHT("Deslizar a la derecha", "→"),
    UP_LEFT("Diagonal arriba-izquierda", "↖"),
    UP_RIGHT("Diagonal arriba-derecha", "↗"),
    DOWN_LEFT("Diagonal abajo-izquierda", "↙"),
    DOWN_RIGHT("Diagonal abajo-derecha", "↘"),
    PINCH_IN("Pellizcar (juntar dedos)", "⤡"),
    PINCH_OUT("Separar dedos", "⤢"),
    ROTATE_CW("Girar en sentido horario", "↻"),
    ROTATE_CCW("Girar en sentido antihorario", "↺"),
    TAP("Toque", "•"),
    DOUBLE_TAP("Doble toque", "••"),
    TRIPLE_TAP("Triple toque", "•••"),
    LONG_PRESS("Mantener apretado", "◉");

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
    fun describe(): String = "$fingers dedos ${kind.symbol} ${kind.label.lowercase()}"

    companion object {
        const val MIN_FINGERS = 1
        const val MAX_FINGERS = 5
        fun key(fingers: Int, kind: Kind) = "$fingers:${kind.name}"
    }
}

/** Punto en unidades del motor: x de 0 a 1 (ancho natural del panel), y de 0 a [aspect]. */
data class Pt(val x: Float, val y: Float)
