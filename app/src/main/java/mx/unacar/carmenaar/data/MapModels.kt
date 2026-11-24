package mx.unacar.carmenaar.data

/** Vértice geográfico del extracto de mapa. */
data class Coordenada(
    val lat: Double,
    val lon: Double,
)

/** Vialidad del extracto, clasificada por su etiqueta `highway` de OSM. */
data class LineaMapa(
    val tipo: String,
    val puntos: List<Coordenada>,
)

data class MapaMeta(
    val fuente: String,
    val atribucion: String,
    val licencia: String,
    val fecha: String,
    val centroLat: Double,
    val centroLon: Double,
    val minLat: Double,
    val minLon: Double,
    val maxLat: Double,
    val maxLon: Double,
    val nota: String,
)

/**
 * Extracto vectorial offline de Ciudad del Carmen.
 *
 * La geometría proviene de OpenStreetMap (ODbL) y fue simplificada para
 * dibujarse con Canvas, sin teselas ni conexión a internet.
 */
data class MapaCarmen(
    val meta: MapaMeta,
    val calles: List<LineaMapa>,
    val costa: List<List<Coordenada>>,
    val agua: List<List<Coordenada>>,
) {
    val totalPuntos: Int
        get() = calles.sumOf { it.puntos.size } +
            costa.sumOf { it.size } +
            agua.sumOf { it.size }
}
