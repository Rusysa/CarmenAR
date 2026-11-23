package mx.unacar.carmenaar.domain

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Calculos geodesicos locales. Todo se ejecuta en el dispositivo, sin red.
 */
object GeoUtils {

    private const val EARTH_RADIUS_M = 6_371_008.8
    private const val DEG_TO_RAD = Math.PI / 180.0
    private const val RAD_TO_DEG = 180.0 / Math.PI

    /** Distancia en metros entre dos coordenadas (formula de Haversine). */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = (lat2 - lat1) * DEG_TO_RAD
        val dLon = (lon2 - lon1) * DEG_TO_RAD
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1 * DEG_TO_RAD) * cos(lat2 * DEG_TO_RAD) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_M * c
    }

    /** Rumbo inicial en grados (0 = norte, 90 = este, 180 = sur, 270 = oeste). */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = lat1 * DEG_TO_RAD
        val phi2 = lat2 * DEG_TO_RAD
        val dLon = (lon2 - lon1) * DEG_TO_RAD
        val y = sin(dLon) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
        return normalizeDegrees(atan2(y, x) * RAD_TO_DEG)
    }

    /** Normaliza un angulo al rango [0, 360). */
    fun normalizeDegrees(degrees: Double): Double {
        val mod = degrees % 360.0
        return if (mod < 0) mod + 360.0 else mod
    }

    /**
     * Diferencia angular entre un rumbo y el encabezado del dispositivo,
     * en el rango (-180, 180]. Positivo = el objetivo queda a la derecha.
     */
    fun relativeBearing(targetBearing: Double, deviceHeading: Double): Double {
        var delta = (targetBearing - deviceHeading) % 360.0
        if (delta > 180.0) delta -= 360.0
        if (delta <= -180.0) delta += 360.0
        return delta
    }

    /** Punto cardinal de 8 direcciones para un rumbo. */
    fun compassLabel(degrees: Double): String {
        val labels = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
        val index = (((normalizeDegrees(degrees) + 22.5) % 360.0) / 45.0).toInt() % 8
        return labels[index]
    }

    /** Nombre largo del punto cardinal, para lecturas accesibles. */
    fun compassName(degrees: Double): String = when (compassLabel(degrees)) {
        "N" -> "norte"
        "NE" -> "noreste"
        "E" -> "este"
        "SE" -> "sureste"
        "S" -> "sur"
        "SO" -> "suroeste"
        "O" -> "oeste"
        else -> "noroeste"
    }

    /** "850 m" o "1.24 km". */
    fun formatDistance(meters: Double): String = when {
        meters.isNaN() -> "sin datos"
        meters < 950.0 -> "${meters.toInt()} m"
        else -> String.format(java.util.Locale.US, "%.2f km", meters / 1000.0)
    }

    /**
     * Tiempo caminando a 1.2 m/s (72 m/min), redondeado hacia arriba.
     * Referencia conservadora para personas con movilidad reducida.
     */
    fun walkingMinutes(meters: Double): Int =
        if (meters <= 0.0) 0 else kotlin.math.ceil(meters / 72.0).toInt()

    /** Indica si dos coordenadas estan dentro de un radio. */
    fun isWithinRadius(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
        radiusMeters: Double,
    ): Boolean = distanceMeters(lat1, lon1, lat2, lon2) <= abs(radiusMeters)
}
