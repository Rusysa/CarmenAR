package mx.unacar.carmenaar.domain

import mx.unacar.carmenaar.data.Refugio

/** Refugio con su distancia y rumbo calculados desde la posicion del usuario. */
data class RefugioCercano(
    val refugio: Refugio,
    val distanciaM: Double,
    val rumboGrados: Double,
)

object ShelterLocator {

    fun ordenar(
        latitud: Double,
        longitud: Double,
        refugios: List<Refugio>,
    ): List<RefugioCercano> = refugios
        .map { refugio ->
            RefugioCercano(
                refugio = refugio,
                distanciaM = GeoUtils.distanceMeters(
                    latitud,
                    longitud,
                    refugio.lat,
                    refugio.lon,
                ),
                rumboGrados = GeoUtils.bearingDegrees(
                    latitud,
                    longitud,
                    refugio.lat,
                    refugio.lon,
                ),
            )
        }
        .sortedBy { it.distanciaM }

    /** Una selección nula sigue al primero de la lista ordenada con cada nuevo fix GPS. */
    fun seleccionar(
        ordenados: List<RefugioCercano>,
        seleccionManualId: String?,
    ): RefugioCercano? = ordenados.firstOrNull { it.refugio.id == seleccionManualId }
        ?: ordenados.firstOrNull()

    fun masCercano(
        latitud: Double,
        longitud: Double,
        refugios: List<Refugio>,
    ): RefugioCercano? = ordenar(latitud, longitud, refugios).firstOrNull()
}
