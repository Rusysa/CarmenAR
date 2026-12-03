package mx.unacar.carmenaar.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.unacar.carmenaar.data.Coordenada
import mx.unacar.carmenaar.data.MapaCarmen
import mx.unacar.carmenaar.data.Refugio
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RutaPeatonal
import mx.unacar.carmenaar.domain.WalkingGraph

/**
 * @property enVivo la ruta parte de un fix GPS fresco y se recalcula al caminar.
 * @property manual la ruta parte de un punto elegido en el mapa: indica dirección y giros
 * desde ese punto, pero no sigue a la persona mientras camina.
 * @property calleOrigen calle con nombre más cercana al origen, para orientarse sin GPS.
 * @property calculando la ruta se está (re)calculando; la anterior puede seguir mostrándose.
 */
internal data class GuiaPeatonal(
    val ruta: RutaPeatonal? = null,
    val mensaje: String = "",
    val enVivo: Boolean = false,
    val avisoUbicacion: String? = null,
    val manual: Boolean = false,
    val calleOrigen: String? = null,
    val calculando: Boolean = false,
)

/** Hay dirección e instrucciones utilizables (GPS en vivo o punto elegido en el mapa). */
internal val GuiaPeatonal.guiaActiva: Boolean get() = ruta != null && (enVivo || manual)

/**
 * Instrucción para mostrar ahora. Si el paso actual mide ≤ 45 m y le sigue un giro, anticipa:
 * "En 30 m, gira a la derecha por…". Sin ruta devuelve el mensaje de estado.
 */
internal fun GuiaPeatonal.indicacionActual(): String {
    val recorrido = ruta ?: return mensaje
    if (recorrido.llegada) return recorrido.pasos.lastOrNull()?.indicacion.orEmpty()
    val actual = recorrido.pasos.firstOrNull() ?: return ""
    val siguiente = recorrido.pasos.getOrNull(1)
    return if (actual.metros <= 45 && siguiente != null && siguiente.metros > 0 &&
        siguiente.indicacion.startsWith("Gira")
    ) "En ${GeoUtils.formatDistance(actual.metros)}, ${siguiente.indicacion.replaceFirstChar { it.lowercaseChar() }}"
    else actual.indicacion
}

/** Texto breve que describe de dónde parte la guía. */
internal fun GuiaPeatonal.origenDescripcion(): String? = when {
    manual && calleOrigen != null -> "Desde tu punto elegido · cerca de $calleOrigen"
    manual -> "Desde tu punto elegido en el mapa"
    enVivo && calleOrigen != null -> "Cerca de $calleOrigen"
    else -> null
}

/** Grafo ya construido junto con el mapa del que salió, para no usar uno de otro mapa. */
private class RedCargada(val mapa: MapaCarmen, val red: WalkingGraph)

/** Lo que define una ruta, salvo el origen: si cambia, el cálculo anterior deja de valer. */
private data class SolicitudRuta(val red: WalkingGraph, val destino: Refugio, val manual: Boolean)

/** Resultado de un cálculo y el origen exacto con el que se hizo. */
private data class CalculoRuta(
    val solicitud: SolicitudRuta,
    val origen: Coordenada,
    val ruta: RutaPeatonal?,
    val calle: String?,
)

/** Un punto manual puede caer dentro de una manzana o un patio; se acepta más lejos de la red. */
private const val MAX_AJUSTE_MANUAL_M = 400.0

/**
 * Un fix GPS de hasta ±60 m puede caer dentro de una manzana. Con 45 m la ruta solía faltar
 * y solo quedaba la línea recta; el primer paso ya indica acercarse a la calle con seguridad.
 */
private const val MAX_AJUSTE_GPS_M = 120.0

/**
 * Calcula la guía por calles y la mantiene al día.
 *
 * El grafo se construye una vez por mapa y cada ruta se calcula en `Dispatchers.Default`, fuera
 * del hilo de la interfaz. Al cambiar el origen (cada lectura GPS) se recalcula. Mientras
 * tanto, con GPS se sigue mostrando la ruta anterior si el origen se movió menos de 15 m.
 *
 * @param origen punto de partida real (GPS o punto elegido); `null` si no hay.
 * @param manual el origen es un punto elegido en el mapa, no el GPS.
 * @param activo solo se calcula en las pantallas que muestran la guía.
 * @param gpsEnVivo el GPS es lo bastante preciso y reciente para dar giros en vivo.
 */
@Composable
internal fun rememberGuiaPeatonal(
    mapa: MapaCarmen?,
    origen: Coordenada?,
    destino: Refugio?,
    manual: Boolean,
    activo: Boolean,
    mapaInvalido: Boolean,
    gpsEnVivo: Boolean,
    avisoUbicacion: String?,
): GuiaPeatonal {
    val cargada by produceState<RedCargada?>(null, mapa) {
        value = mapa?.let { RedCargada(it, withContext(Dispatchers.Default) { WalkingGraph(it) }) }
    }
    val red = cargada?.takeIf { it.mapa === mapa }?.red
    val solicitud = if (red?.disponible == true && origen != null && red.contiene(origen) &&
        destino != null && activo
    ) SolicitudRuta(red, destino, manual) else null
    val calculo by produceState<CalculoRuta?>(null, solicitud, origen.takeIf { solicitud != null }) {
        if (solicitud == null || origen == null) {
            value = null
        } else {
            value = withContext(Dispatchers.Default) {
                val nueva = solicitud.red.calcular(
                    origen,
                    Coordenada(solicitud.destino.lat, solicitud.destino.lon),
                    maxAjusteOrigen = if (solicitud.manual) MAX_AJUSTE_MANUAL_M else MAX_AJUSTE_GPS_M,
                )
                CalculoRuta(solicitud, origen, nueva, solicitud.red.calleCercana(origen)?.first)
            }
        }
    }
    // Nunca mostrar una ruta de otro refugio, mapa o modo de origen. En GPS se
    // tolera un desplazamiento pequeño mientras se procesa la siguiente muestra.
    val actual = calculo?.takeIf {
        it.solicitud == solicitud && origen != null &&
            (it.origen == origen || (!manual &&
                GeoUtils.distanceMeters(
                    it.origen.lat, it.origen.lon, origen.lat, origen.lon,
                ) < 15))
    }
    return when {
        !activo -> GuiaPeatonal()
        mapaInvalido -> GuiaPeatonal(mensaje = "No se pudo abrir el mapa incluido. Reinstala la app.")
        mapa == null || red == null -> GuiaPeatonal(mensaje = "Cargando la red peatonal…")
        !red.disponible -> GuiaPeatonal(mensaje = "La red peatonal incluida no está disponible.")
        origen != null && !red.contiene(origen) -> GuiaPeatonal(mensaje = "Tu punto está fuera de la cobertura de Ciudad del Carmen.")
        origen == null -> GuiaPeatonal(mensaje = avisoUbicacion ?: "Elige un punto de partida o activa el GPS.")
        destino == null -> GuiaPeatonal(mensaje = "Selecciona un refugio para ver la ruta.")
        actual == null -> GuiaPeatonal(
            mensaje = "Calculando ruta peatonal…", avisoUbicacion = avisoUbicacion, manual = manual, calculando = true,
        )
        actual.ruta == null -> GuiaPeatonal(
            mensaje = if (manual) {
                "Tu punto está lejos de las calles del mapa. Sigue la dirección en línea recta al refugio " +
                    "o elige un punto sobre una calle."
            } else "No hay una ruta peatonal conectada cerca de estos puntos.",
            avisoUbicacion = avisoUbicacion,
            manual = manual,
            calleOrigen = actual.calle,
        )
        else -> GuiaPeatonal(
            ruta = actual.ruta,
            enVivo = gpsEnVivo,
            avisoUbicacion = avisoUbicacion,
            manual = manual,
            calleOrigen = actual.calle,
        )
    }
}
