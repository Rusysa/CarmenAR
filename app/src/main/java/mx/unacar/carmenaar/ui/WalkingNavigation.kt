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

internal data class GuiaPeatonal(
    val ruta: RutaPeatonal? = null,
    val mensaje: String = "",
    val enVivo: Boolean = false,
    val avisoUbicacion: String? = null,
)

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

private class RedCargada(val mapa: MapaCarmen, val red: WalkingGraph)
private data class SolicitudRuta(val red: WalkingGraph, val destino: Refugio, val manual: Boolean)
private data class CalculoRuta(val solicitud: SolicitudRuta, val origen: Coordenada, val ruta: RutaPeatonal?)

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
            val nueva = withContext(Dispatchers.Default) {
                solicitud.red.calcular(origen, Coordenada(solicitud.destino.lat, solicitud.destino.lon))
            }
            value = CalculoRuta(solicitud, origen, nueva)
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
        actual == null -> GuiaPeatonal(mensaje = "Calculando ruta peatonal…", avisoUbicacion = avisoUbicacion)
        actual.ruta == null -> GuiaPeatonal(
            mensaje = "No hay una ruta peatonal conectada cerca de estos puntos.",
            avisoUbicacion = avisoUbicacion,
        )
        else -> GuiaPeatonal(ruta = actual.ruta, enVivo = gpsEnVivo, avisoUbicacion = avisoUbicacion)
    }
}
