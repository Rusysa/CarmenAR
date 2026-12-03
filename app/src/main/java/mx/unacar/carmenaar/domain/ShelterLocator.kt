package mx.unacar.carmenaar.domain

import mx.unacar.carmenaar.data.Refugio

/** Refugio con su distancia y rumbo calculados desde la posicion del usuario. */
data class RefugioCercano(
    val refugio: Refugio,
    val distanciaM: Double,
    val rumboGrados: Double,
)

/**
 * Ordena los refugios por cercanía en **línea recta** (Haversine). La ruta por calles se
 * calcula después, solo hacia el refugio elegido (ver `WalkingGraph`).
 */
object ShelterLocator {

    /** Todos los refugios con su distancia y rumbo desde el punto, del más cercano al más lejano. */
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

    /** El refugio más cercano en línea recta, o `null` si el catálogo está vacío. */
    fun masCercano(
        latitud: Double,
        longitud: Double,
        refugios: List<Refugio>,
    ): RefugioCercano? = ordenar(latitud, longitud, refugios).firstOrNull()
}
