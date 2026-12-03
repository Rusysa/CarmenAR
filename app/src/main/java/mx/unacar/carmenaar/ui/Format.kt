package mx.unacar.carmenaar.ui

import mx.unacar.carmenaar.data.Escenario
import mx.unacar.carmenaar.domain.GeoUtils
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Tirante de agua con dos decimales. Sin uso en la interfaz actual (ver `RiskEngine`). */
fun formatTirante(metros: Double): String = String.format(Locale.US, "%.2f", metros)

/** Latitud y longitud con 5 decimales (~1 m). */
fun formatCoordenadas(lat: Double, lon: Double): String =
    String.format(Locale.US, "%.5f, %.5f", lat, lon)

/** Rumbo con punto cardinal, p. ej. "NE 45°". */
fun formatRumbo(grados: Double): String =
    "${GeoUtils.compassLabel(grados)} ${grados.roundToInt() % 360}°"

/** "850 m · 12 min caminando", con la velocidad conservadora de [GeoUtils.walkingMinutes]. */
fun formatDistanciaYTiempo(metros: Double): String {
    val minutos = GeoUtils.walkingMinutes(metros)
    val tiempo = if (minutos <= 1) "menos de 1 min" else "$minutos min"
    return "${GeoUtils.formatDistance(metros)} · $tiempo caminando"
}

/** Nombre del nivel de alerta de un escenario. Sin uso en la interfaz actual (ver `RiskEngine`). */
fun nombreAlerta(nivel: Int): String = when (nivel) {
    0 -> "Monitoreo"
    1 -> "Alerta azul"
    2 -> "Alerta verde"
    3 -> "Alerta amarilla"
    else -> "Alerta roja"
}

/**
 * Instruccion de giro a partir del rumbo absoluto y el encabezado del telefono.
 * A ≤ 12° se considera "De frente"; sin brújula se da el punto cardinal.
 */
fun instruccionDeGiro(rumbo: Double, heading: Float?): String {
    if (heading == null) {
        return "Rumbo ${GeoUtils.compassName(rumbo)} (${rumbo.roundToInt() % 360}°)"
    }
    val relativo = GeoUtils.relativeBearing(rumbo, heading.toDouble())
    val magnitud = abs(relativo).roundToInt()
    return when {
        magnitud <= 12 -> "De frente"
        relativo > 0 -> "Gira $magnitud° a la derecha"
        else -> "Gira $magnitud° a la izquierda"
    }
}

/** Resumen de un escenario precargado. Sin uso en la interfaz actual (ver `RiskEngine`). */
fun descripcionEscenario(escenario: Escenario): String =
    "${escenario.nombre} · ${escenario.descripcion}"
