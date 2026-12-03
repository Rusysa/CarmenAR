package mx.unacar.carmenaar.data

/** Vértice geográfico del extracto de mapa, en grados WGS84 (los mismos que da el GPS). */
data class Coordenada(
    val lat: Double,
    val lon: Double,
)

/**
 * Vialidad del extracto, clasificada por su etiqueta `highway` de OSM.
 *
 * En `mapa_carmen.json` cada vía es `{c, p, n, nombre, pie}` (claves cortas para ahorrar espacio).
 *
 * @property tipo valor de `highway` (`residential`, `footway`, `primary`…); decide color y grosor.
 * @property puntos geometría de la vía, en orden OSM.
 * @property nodos id OSM de cada punto, en paralelo a [puntos]. Dos vías solo se conectan en el
 * grafo peatonal si comparten un id: un cruce dibujado (p. ej. un puente) no basta.
 * @property nombre nombre de la calle; vacío si OSM no lo tiene.
 * @property sentidoPeatonal 0: se camina en ambos sentidos; 1: solo en el orden OSM;
 * -1: solo en sentido inverso; 2: no transitable a pie (autopista, acceso privado…).
 */
data class LineaMapa(
    val tipo: String,
    val puntos: List<Coordenada>,
    val nodos: List<Long> = emptyList(),
    val nombre: String = "",
    val sentidoPeatonal: Int = 0,
)

/**
 * Metadatos del extracto: origen, licencia y el recuadro geográfico que cubre.
 * Fuera de [minLat]..[maxLat] × [minLon]..[maxLon] no hay calles ni se calculan rutas.
 */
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
) {
    /** `true` si el punto cae dentro del recuadro que cubre el mapa incluido. */
    fun contiene(lat: Double, lon: Double): Boolean =
        lat in minLat..maxLat && lon in minLon..maxLon
}

/**
 * Extracto vectorial offline de Ciudad del Carmen.
 *
 * La geometría proviene de OpenStreetMap (ODbL). La genera `tools/Import-CarmenMap.ps1`
 * durante el desarrollo, viaja en `assets/mapa_carmen.json` y se dibuja con Canvas, sin
 * teselas ni conexión a internet.
 *
 * @property calles vías del extracto; también forman la red peatonal de `WalkingGraph`.
 * @property costa líneas de costa (abiertas).
 * @property agua polígonos cerrados de cuerpos de agua.
 * @property barrerasPeatonales ids de nodos OSM con bardas, rejas o portones que cortan el paso.
 */
data class MapaCarmen(
    val meta: MapaMeta,
    val calles: List<LineaMapa>,
    val costa: List<List<Coordenada>>,
    val agua: List<List<Coordenada>>,
    val barrerasPeatonales: Set<Long> = emptySet(),
) {
    val totalPuntos: Int
        get() = calles.sumOf { it.puntos.size } +
            costa.sumOf { it.size } +
            agua.sumOf { it.size }
}
