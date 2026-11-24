package mx.unacar.carmenaar.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.unacar.carmenaar.data.ErrorHttpMapa
import mx.unacar.carmenaar.data.FuenteMapa
import mx.unacar.carmenaar.data.MapRepository
import mx.unacar.carmenaar.data.MapaCarmen
import org.json.JSONException

/**
 * Estado compartido entre visitas; sus operaciones se invocan desde el hilo de UI.
 * Muestra primero el fallback local y conserva el ultimo mapa valido si falla la red.
 * La pantalla es dueña de las coroutines: salir cancela sin publicar un error, y
 * volver reintenta la consulta inicial si no llego a completarse con exito.
 */
@Stable
class MapaEstado internal constructor(
    private val repo: MapRepository,
    private val io: CoroutineDispatcher,
) {
    constructor(repo: MapRepository) : this(repo, Dispatchers.IO)

    var mapa by mutableStateOf<MapaCarmen?>(null)
        private set
    var fuente by mutableStateOf(FuenteMapa.INCLUIDO)
        private set
    var consultando by mutableStateOf(false)
        private set
    var descargando by mutableStateOf(false)
        private set
    var hayDescarga by mutableStateOf(repo.hayDescarga())
        private set
    var mensaje by mutableStateOf<String?>(null)
        private set
    var errorLocal by mutableStateOf<String?>(null)
        private set

    private var iniciado = false

    /** Una consulta exitosa se conserva; fallos y cancelaciones permiten reentrada. */
    suspend fun iniciar() {
        if (!iniciado) reintentar()
    }

    suspend fun reintentar() {
        if (consultando || descargando) return
        consultando = true
        mensaje = null
        try {
            if (mapa == null) cargarLocal()
            val descarga = repo.fetchOnline().getOrThrow()
            mapa = descarga.mapa
            fuente = FuenteMapa.EN_LINEA
            errorLocal = null
            iniciado = true
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (error: Exception) {
            mensaje = "${describirError(error)} ${fallbackActual()}"
        } finally {
            consultando = false
        }
    }

    private suspend fun cargarLocal() {
        withContext(io) { repo.loadLocal() }.fold(
            onSuccess = { (datos, origen) ->
                mapa = datos
                fuente = origen
                errorLocal = null
            },
            onFailure = { errorLocal = it.message ?: "Error al leer el mapa local" },
        )
    }

    /** Descargar y Actualizar siempre consultan datos frescos antes de guardar. */
    suspend fun descargar() {
        if (consultando || descargando) return
        descargando = true
        mensaje = null
        var guardando = false
        try {
            val descarga = repo.fetchOnline().getOrThrow()
            guardando = true
            withContext(io) { repo.guardarDescarga(descarga.raw) }
            mapa = descarga.mapa
            fuente = FuenteMapa.EN_LINEA
            errorLocal = null
            iniciado = true
            mensaje = "Mapa guardado: ya está disponible sin conexión."
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (error: Exception) {
            mensaje = if (guardando) {
                "No se pudo guardar el mapa en el dispositivo. ${fallbackActual()}"
            } else {
                "No se pudo descargar: ${describirError(error)} ${fallbackActual()}"
            }
        } finally {
            // Una escritura puede haber terminado justo cuando se cancelo withContext.
            hayDescarga = repo.hayDescarga()
            descargando = false
        }
    }

    suspend fun borrarDescarga() {
        if (consultando || descargando) return
        withContext(io) { repo.borrarDescarga() }
        hayDescarga = repo.hayDescarga()
        mensaje = "Descarga eliminada."
        if (fuente == FuenteMapa.DESCARGADO) cargarLocal()
    }

    private fun fallbackActual(): String = when {
        mapa == null -> "No hay un mapa disponible."
        fuente == FuenteMapa.DESCARGADO -> "Se conservan los datos descargados."
        fuente == FuenteMapa.INCLUIDO -> "Se conservan los datos incluidos en la app."
        else -> "Se conserva el último mapa obtenido en línea."
    }

    private fun describirError(error: Exception): String = when (error) {
        is SocketTimeoutException -> "Se agotó el tiempo de espera del mapa."
        is UnknownHostException -> "No se pudo resolver el servidor; comprueba tu conexión."
        is ErrorHttpMapa -> when (error.codigo) {
            429 -> "El servidor está saturado (HTTP 429); intenta más tarde."
            else -> "El servidor del mapa respondió HTTP ${error.codigo}."
        }
        is SSLException -> "No se pudo establecer una conexión segura con el servidor."
        is JSONException, is IllegalArgumentException -> "La respuesta del mapa no es válida o está incompleta."
        is IOException -> "Falló la comunicación o la lectura de los datos del mapa."
        else -> "No se pudo obtener el mapa: ${error.message ?: "error desconocido"}."
    }
}
