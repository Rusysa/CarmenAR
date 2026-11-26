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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import mx.unacar.carmenaar.data.ErrorHttpMapa
import mx.unacar.carmenaar.data.FuenteMapa
import mx.unacar.carmenaar.data.LegacyMapRepository as MapRepository
import mx.unacar.carmenaar.data.MapaCarmen
import org.json.JSONException

/**
 * Estado compartido entre visitas; sus operaciones se invocan desde el hilo de UI.
 * Carga el mapa local (copia guardada o el incluido en la app, que ya funciona
 * sin conexión). Descargar/Actualizar es opcional y toda consulta remota se
 * persiste antes de usarla. `prepararOffline` ya no se invoca desde la UI.
 */
@Stable
internal class MapaEstado internal constructor(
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
    var hayDescarga by mutableStateOf(false)
        private set
    var mensaje by mutableStateOf<String?>(null)
        private set
    var errorLocal by mutableStateOf<String?>(null)
        private set

    var comprobado by mutableStateOf(false)
        private set
    private val inicioMutex = Mutex()
    private val preparacionMutex = Mutex()

    /** Lee y valida el archivo privado, no basta con que exista un nombre de archivo. */
    suspend fun iniciar() = inicioMutex.withLock {
        if (!comprobado) {
            cargarLocal()
            comprobado = true
        }
    }

    suspend fun prepararOffline(hayInternet: Boolean) = preparacionMutex.withLock {
        // Una reconexión espera el finally de la preparación cancelada y vuelve a
        // validar el archivo: el guardado IO puede acabar después de perder la red.
        iniciar()
        if (comprobado && hayInternet && !hayDescarga) descargar()
    }

    /** No existe consulta efímera: reintentar también guarda para uso offline. */
    suspend fun reintentar() = descargar()

    private suspend fun cargarLocal() {
        withContext(io) { repo.loadLocal() }.fold(
            onSuccess = { (datos, origen) ->
                mapa = datos
                fuente = origen
                hayDescarga = origen == FuenteMapa.DESCARGADO
                errorLocal = null
            },
            onFailure = { errorLocal = it.message ?: "Error al leer el mapa local" },
        )
    }

    /** Descargar y Actualizar siempre consultan datos frescos antes de guardar. */
    suspend fun descargar() {
        iniciar()
        if (consultando || descargando) return
        descargando = true
        consultando = true
        mensaje = null
        var guardando = false
        try {
            val descarga = repo.fetchOnline().getOrThrow()
            guardando = true
            withContext(io) { repo.guardarDescarga(descarga.raw) }
            mapa = descarga.mapa
            fuente = FuenteMapa.EN_LINEA
            errorLocal = null
            comprobado = true
            hayDescarga = true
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
            // Si se canceló durante el guardado, volver a validar al reentrar.
            if (!hayDescarga) comprobado = false
            consultando = false
            descargando = false
        }
    }

    suspend fun borrarDescarga() {
        if (consultando || descargando) return
        withContext(io) { repo.borrarDescarga() }
        hayDescarga = false
        mensaje = "Descarga eliminada."
        if (fuente != FuenteMapa.INCLUIDO) cargarLocal()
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
