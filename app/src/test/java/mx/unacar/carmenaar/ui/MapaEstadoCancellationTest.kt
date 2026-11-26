package mx.unacar.carmenaar.ui

import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import mx.unacar.carmenaar.data.ErrorHttpMapa
import mx.unacar.carmenaar.data.FuenteMapa
import mx.unacar.carmenaar.data.LegacyMapRepository as MapRepository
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
        val tarea = launch { estado.prepararOffline(hayInternet = true) }
        try {
            withTimeout(5_000) { consultada.await() }
            assertTrue(estado.consultando)
            assertTrue(estado.descargando)
            assertNotNull(estado.mapa)
        } finally {
            tarea.cancelAndJoin()
        }
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertFalse(estado.comprobado)
        assertFalse(estado.hayDescarga)
        assertNull(estado.mensaje)
        assertEquals(FuenteMapa.INCLUIDO, estado.fuente)

        estado.prepararOffline(hayInternet = true)
        assertEquals(2, llamadas)
        assertEquals(FuenteMapa.EN_LINEA, estado.fuente)
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertEquals(raw, File(temporal.root, MapRepository.DOWNLOAD_NAME).readText())
        estado.prepararOffline(hayInternet = true)
        assertEquals("Una preparación exitosa no se repite al volver", 2, llamadas)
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
        assertFalse(estado.descargando)
        assertFalse(estado.comprobado)
        assertNull(estado.mensaje)
        estado.iniciar()
        assertTrue(estado.comprobado)
        assertFalse(estado.hayDescarga)
        assertEquals(FuenteMapa.INCLUIDO, estado.fuente)
    }

    @Test(timeout = 10_000)
    fun timeoutConservaDescargaYPermiteReintentoExplicito() = runBlocking {
        var llamadas = 0
        val repo = repo { llamadas++; throw SocketTimeoutException() }
        repo.guardarDescarga(raw)
        val estado = estado(repo)
        estado.iniciar()
        val mapa = estado.mapa
        estado.reintentar()
        assertEquals(1, llamadas)
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertTrue(estado.comprobado)
        assertEquals(FuenteMapa.DESCARGADO, estado.fuente)
        assertTrue(estado.mensaje!!.contains("tiempo de espera"))
        assertTrue(estado.mensaje!!.contains("datos descargados"))
        estado.prepararOffline(hayInternet = true)
        assertEquals(1, llamadas)
        assertSame(mapa, estado.mapa)
        assertTrue(estado.hayDescarga)
        assertEquals(raw, File(temporal.root, MapRepository.DOWNLOAD_NAME).readText())
        estado.reintentar()
        assertEquals(2, llamadas)
        assertSame(mapa, estado.mapa)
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
        val tarea = launch { estado.reintentar() }
        try {
            withTimeout(5_000) { consultada.await() }
            assertTrue(estado.consultando)
            assertTrue(estado.descargando)
        } finally {
            tarea.cancelAndJoin()
        }
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertFalse(estado.comprobado)
        assertNull(estado.mensaje)
        assertFalse(estado.hayDescarga)
        assertFalse(File(temporal.root, MapRepository.DOWNLOAD_NAME).exists())
        cancelar = false
        estado.reintentar()
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertEquals(raw, File(temporal.root, MapRepository.DOWNLOAD_NAME).readText())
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
        estado.prepararOffline(hayInternet = true)
        assertEquals(1, version)
        assertEquals("revision-1", repo.loadLocal().getOrThrow().first.meta.fecha)
        estado.reintentar()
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
        assertTrue(estado.comprobado)
        assertFalse(estado.consultando)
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
        val tarea = launch { estado.prepararOffline(hayInternet = true) }
        val duplicada = launch(start = CoroutineStart.LAZY) {
            estado.prepararOffline(hayInternet = true)
        }
        try {
            withTimeout(5_000) { consultada.await() }
            estado.iniciar()
            duplicada.start()
            yield()
            assertTrue(duplicada.isActive)
            assertFalse(duplicada.isCompleted)
            estado.reintentar()
            estado.descargar()
            assertEquals(1, llamadas)
            assertTrue(estado.consultando)
            assertTrue(estado.descargando)
        } finally {
            duplicada.cancelAndJoin()
            tarea.cancelAndJoin()
        }
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertFalse(estado.comprobado)
    }

    @Test(timeout = 10_000)
    fun noAfirmaQueHayFallbackSiNoExisteMapa() = runBlocking {
        val repo = MapRepository(temporal.root, { throw IOException("Asset ilegible") }, { raw })
        val estado = estado(repo)
        estado.prepararOffline(hayInternet = true)
        assertNull(estado.mapa)
        assertFalse(estado.hayDescarga)
        assertFalse(estado.comprobado)
        assertEquals("Asset ilegible", estado.errorLocal)
        assertTrue(estado.mensaje!!.contains("No hay un mapa disponible"))
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
    }

    @Test(timeout = 10_000)
    fun cancelacionExplicitaDelRepositorioSePropaga() = runBlocking {
        val estado = estado(repo { throw CancellationException("Pantalla cerrada") })
        try {
            estado.prepararOffline(hayInternet = true)
            fail("Debe propagar CancellationException")
        } catch (error: CancellationException) {
            assertEquals("Pantalla cerrada", error.message)
            assertFalse(estado.consultando)
            assertFalse(estado.descargando)
            assertFalse(estado.comprobado)
            assertFalse(estado.hayDescarga)
            assertNull(estado.mensaje)
        }
    }

    @Test(timeout = 10_000)
    fun falloDeEscrituraNoMarcaPreparacionYPermiteReintentar() = runBlocking {
        var llamadas = 0
        val repo = repo { llamadas++; raw }
        val estado = estado(repo)
        val bloqueo = File(temporal.root, "${MapRepository.DOWNLOAD_NAME}.tmp")
        assertTrue(bloqueo.mkdir())
        estado.prepararOffline(hayInternet = true)
        assertEquals(1, llamadas)
        assertNotNull(estado.mapa)
        assertEquals(FuenteMapa.INCLUIDO, estado.fuente)
        assertFalse(estado.hayDescarga)
        assertFalse(estado.comprobado)
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertFalse(File(temporal.root, MapRepository.DOWNLOAD_NAME).exists())
        assertTrue(estado.mensaje!!.contains("No se pudo guardar"))
        assertTrue(estado.mensaje!!.contains("datos incluidos"))

        if (bloqueo.exists()) assertTrue(bloqueo.delete())
        estado.reintentar()
        assertEquals(2, llamadas)
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertEquals(raw, File(temporal.root, MapRepository.DOWNLOAD_NAME).readText())
    }

    @Test(timeout = 10_000)
    fun falloDeEscrituraPreservaMapaYArchivoDescargados() = runBlocking {
        val nuevo = JSONObject(raw).apply {
            getJSONObject("meta").put("fecha", "no-persistida")
        }.toString()
        var llamadas = 0
        val repo = repo { llamadas++; nuevo }
        repo.guardarDescarga(raw)
        val estado = estado(repo)
        estado.iniciar()
        val mapa = estado.mapa
        val bloqueo = File(temporal.root, "${MapRepository.DOWNLOAD_NAME}.tmp")
        assertTrue(bloqueo.mkdir())

        estado.reintentar()
        assertEquals(1, llamadas)
        assertSame(mapa, estado.mapa)
        assertEquals(FuenteMapa.DESCARGADO, estado.fuente)
        assertEquals(raw, File(temporal.root, MapRepository.DOWNLOAD_NAME).readText())
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertTrue(estado.mensaje!!.contains("No se pudo guardar"))
        assertTrue(estado.mensaje!!.contains("datos descargados"))
    }
}
