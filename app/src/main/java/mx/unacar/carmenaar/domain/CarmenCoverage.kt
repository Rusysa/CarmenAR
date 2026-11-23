package mx.unacar.carmenaar.domain

/**
 * Limites del area de cobertura del prototipo.
 *
 * Si el GPS entrega una posicion muy lejana (emulador, viaje fuera del municipio)
 * la app no debe afirmar que el "refugio mas cercano" esta a miles de kilometros:
 * en ese caso se usa el centro de la colonia seleccionada como origen de la ruta.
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
