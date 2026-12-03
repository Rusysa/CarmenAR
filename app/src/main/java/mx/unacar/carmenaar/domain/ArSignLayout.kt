package mx.unacar.carmenaar.domain

/**
 * Geometría local en metros; nunca se escala con la distancia GPS al refugio.
 *
 * Nota: es el diseño anterior de la señal AR (flechas de líneas y regla de referencia). La
 * flecha actual se arma con nodos de SceneView en `ui/ArScreen.kt` (`Flecha3d`); este objeto
 * solo lo usan sus pruebas.
 */
object ArSignLayout {
    data class Point(val x: Float, val y: Float, val z: Float)

    const val ARROW_WIDTH_METERS = 0.25f
    const val ARROW_LENGTH_METERS = 0.25f
    const val ARROW_RADIUS_METERS = 0.008f
    const val REFERENCE_HEIGHT_METERS = 1f
    const val REFERENCE_WIDTH_METERS = 0.25f
    const val REFERENCE_RADIUS_METERS = 0.004f

    val arrowPaths: List<List<Point>> = listOf(0f, -0.35f).map { z ->
        listOf(
            Point(-ARROW_WIDTH_METERS / 2f, 0.03f, z + ARROW_LENGTH_METERS / 2f),
            Point(0f, 0.03f, z - ARROW_LENGTH_METERS / 2f),
            Point(ARROW_WIDTH_METERS / 2f, 0.03f, z + ARROW_LENGTH_METERS / 2f),
        )
    }

    // La regla queda fuera del radio de giro de las flechas.
    private const val REFERENCE_X = -0.65f
    val referenceStem = listOf(
        Point(REFERENCE_X, 0f, 0f),
        Point(REFERENCE_X, REFERENCE_HEIGHT_METERS, 0f),
    )
    val referenceTicks: List<List<Point>> = listOf(0f, 0.5f, REFERENCE_HEIGHT_METERS).map { y ->
        listOf(
            Point(REFERENCE_X - REFERENCE_WIDTH_METERS / 2f, y, 0f),
            Point(REFERENCE_X + REFERENCE_WIDTH_METERS / 2f, y, 0f),
        )
    }
}
