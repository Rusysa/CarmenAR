package mx.unacar.carmenaar.domain

/**
 * Limites del area de cobertura del prototipo.
 *
 * Fuera de esta zona se advierte que el catálogo solo contiene sedes de Carmen.
 * Nunca se sustituye una posición GPS válida por el centro de una colonia:
 * cobertura del catálogo y posición real son conceptos independientes.
 *
 * Nota: la interfaz actual decide la cobertura con el recuadro del mapa (`MapaMeta.contiene`);
 * este radio solo lo usan sus pruebas.
 */
object CarmenCoverage {

    /** Centro aproximado de Ciudad del Carmen (Palacio Municipal). */
    const val CENTRO_LAT = 18.6511
    const val CENTRO_LON = -91.8034

    /** Radio que cubre el municipio y sus colonias perifericas. */
    const val RADIO_M = 80_000.0

    fun dentroDelArea(lat: Double, lon: Double): Boolean =
        GeoUtils.distanceMeters(lat, lon, CENTRO_LAT, CENTRO_LON) <= RADIO_M

    fun distanciaAlCentro(lat: Double, lon: Double): Double =
        GeoUtils.distanceMeters(lat, lon, CENTRO_LAT, CENTRO_LON)
}
