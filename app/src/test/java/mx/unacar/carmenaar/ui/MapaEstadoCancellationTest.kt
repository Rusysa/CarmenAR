package mx.unacar.carmenaar.ui

import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mx.unacar.carmenaar.data.ErrorHttpMapa
import mx.unacar.carmenaar.data.FuenteMapa
import mx.unacar.carmenaar.data.MapRepository
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MapaEstadoCancellationTest {
    @get:Rule val temporal = TemporaryFolder()
    private val raw by lazy { File("src/main/assets/${MapRepository.ASSET_NAME}").readText() }

    private fun repo(red: suspend () -> String) = MapRepository(temporal.root, { raw }, { red() })
    private fun estado(repo: MapRepository) = MapaEstado(repo, Dispatchers.Unconfined)

    @Test(timeout = 10_000)
    fun cancelarConsultaLiberaEstadoYReentradaReintenta() = runBlocking {
        val consultada = CompletableDeferred<Unit>()
        var llamadas = 0
        val estado = estado(repo {
            if (++llamadas == 1) {
                consultada.complete(Unit)
                awaitCancellation()
            }
            raw
        })
        val tarea = launch { estado.iniciar() }
        withTimeout(5_000) { consultada.await() }
        assertTrue(estado.consultando)
        assertNotNull(estado.mapa)
        tarea.cancelAndJoin()
        assertFalse(estado.consultando)
        assertNull(estado.mensaje)
        assertEquals(FuenteMapa.INCLUIDO, estado.fuente)

        estado.iniciar()
        assertEquals(2, llamadas)
        assertEquals(FuenteMapa.EN_LINEA, estado.fuente)
        estado.iniciar()
        assertEquals("Una consulta exitosa no se repite al volver", 2, llamadas)
        estado.reintentar()
        assertEquals(3, llamadas)
    }

    @Test(timeout = 10_000)
    fun cancelarCargaLocalTambienPermiteReentrada() = runBlocking {
        val leyendo = CompletableDeferred<Unit>()
        val liberar = CountDownLatch(1)
        val repo = MapRepository(temporal.root, {
            leyendo.complete(Unit)
            check(liberar.await(5, TimeUnit.SECONDS))
            raw
        }, { raw })
        val estado = MapaEstado(repo, Dispatchers.IO)
        val tarea = launch { estado.iniciar() }
        try {
            withTimeout(5_000) { leyendo.await() }
            tarea.cancel()
        } finally {
            liberar.countDown()
        }
        tarea.join()
        assertFalse(estado.consultando)
        assertNull(estado.mensaje)
        estado.iniciar()
        assertEquals(FuenteMapa.EN_LINEA, estado.fuente)
    }

    @Test(timeout = 10_000)
    fun falloConservaDescargaYPermiteReintentoAlVolver() = runBlocking {
        val repo = repo { throw SocketTimeoutException() }
        repo.guardarDescarga(raw)
        val estado = estado(repo)
        estado.iniciar()
        val mapa = estado.mapa
        assertFalse(estado.consultando)
        assertEquals(FuenteMapa.DESCARGADO, estado.fuente)
        assertTrue(estado.mensaje!!.contains("tiempo de espera"))
        assertTrue(estado.mensaje!!.contains("datos descargados"))
        estado.iniciar()
        assertSame(mapa, estado.mapa)
        assertTrue(estado.hayDescarga)
    }

    @Test(timeout = 10_000)
    fun cancelacionNoSeConvierteEnErrorDeDescarga() = runBlocking {
        val consultada = CompletableDeferred<Unit>()
        var cancelar = true
        val estado = estado(repo {
            if (cancelar) {
                consultada.complete(Unit)
                awaitCancellation()
            }
            raw
        })
        val tarea = launch { estado.descargar() }
        withTimeout(5_000) { consultada.await() }
        assertTrue(estado.descargando)
        tarea.cancelAndJoin()
        assertFalse(estado.descargando)
        assertNull(estado.mensaje)
        assertFalse(estado.hayDescarga)
        cancelar = false
        estado.descargar()
        assertTrue(estado.hayDescarga)
    }

    @Test(timeout = 10_000)
    fun actualizarSiempreObtieneYGuardaDatosFrescos() = runBlocking {
        var version = 0
        val repo = repo {
            JSONObject(raw).apply {
                getJSONObject("meta").put("fecha", "revision-${++version}")
            }.toString()
        }
        val estado = estado(repo)
        estado.iniciar()
        estado.descargar()
        assertEquals(2, version)
        assertEquals("revision-2", repo.loadLocal().getOrThrow().first.meta.fecha)
        estado.descargar()
        assertEquals(3, version)
        assertEquals("revision-3", repo.loadLocal().getOrThrow().first.meta.fecha)
        assertEquals("revision-3", estado.mapa!!.meta.fecha)
    }

    @Test(timeout = 10_000)
    fun actualizarFallidoPreservaMapaYArchivoPrevios() = runBlocking {
        var fallar = false
        val repo = repo { if (fallar) throw ErrorHttpMapa(503) else raw }
        val estado = estado(repo)
        estado.descargar()
        val mapa = estado.mapa
        val archivo = File(temporal.root, MapRepository.DOWNLOAD_NAME)
        val previo = archivo.readText()
        fallar = true
        estado.descargar()
        assertSame(mapa, estado.mapa)
        assertEquals(previo, archivo.readText())
        assertTrue(estado.hayDescarga)
        assertFalse(estado.descargando)
        assertTrue(estado.mensaje!!.contains("HTTP 503"))
        assertTrue(estado.mensaje!!.contains("último mapa"))
    }

    @Test(timeout = 10_000)
    fun operacionActivaRechazaConsultasYDescargasDuplicadas() = runBlocking {
        val consultada = CompletableDeferred<Unit>()
        var llamadas = 0
        val estado = estado(repo {
            llamadas++
            consultada.complete(Unit)
            awaitCancellation()
        })
        val tarea = launch { estado.iniciar() }
        withTimeout(5_000) { consultada.await() }
        estado.iniciar()
        estado.reintentar()
        estado.descargar()
        assertEquals(1, llamadas)
        assertFalse(estado.descargando)
        tarea.cancelAndJoin()
    }

    @Test(timeout = 10_000)
    fun noAfirmaQueHayFallbackSiNoExisteMapa() = runBlocking {
        val repo = MapRepository(temporal.root, { throw IOException("Asset ilegible") }, { raw })
        val estado = estado(repo)
        estado.iniciar()
        assertNull(estado.mapa)
        assertEquals("Asset ilegible", estado.errorLocal)
        assertTrue(estado.mensaje!!.contains("No hay un mapa disponible"))
        assertFalse(estado.consultando)
    }

    @Test(timeout = 10_000)
    fun cancelacionExplicitaDelRepositorioSePropaga() = runBlocking {
        val estado = estado(repo { throw CancellationException("Pantalla cerrada") })
        try {
            estado.iniciar()
            fail("Debe propagar CancellationException")
        } catch (_: CancellationException) {
            assertFalse(estado.consultando)
            assertNull(estado.mensaje)
        }
    }
}
