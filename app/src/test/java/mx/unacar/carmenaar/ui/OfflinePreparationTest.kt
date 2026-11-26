package mx.unacar.carmenaar.ui

import java.io.File
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import mx.unacar.carmenaar.data.FuenteMapa
import mx.unacar.carmenaar.data.LegacyMapRepository as MapRepository
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflinePreparationTest {
    @get:Rule val temporal = TemporaryFolder()
    private val raw by lazy { File("src/main/assets/${MapRepository.ASSET_NAME}").readText() }
    private val archivo get() = File(temporal.root, MapRepository.DOWNLOAD_NAME)

    private fun repo(red: suspend () -> String) = MapRepository(temporal.root, { raw }, { red() })
    private fun estado(repo: MapRepository) = MapaEstado(repo, Dispatchers.Unconfined)

    @Test(timeout = 10_000)
    fun iniciarSoloCargaLocalSinConsultarNiPersistir() = runBlocking {
        var lecturas = 0
        var llamadas = 0
        val repo = MapRepository(temporal.root, { lecturas++; raw }, { llamadas++; raw })
        val estado = estado(repo)

        estado.iniciar()
        val mapa = estado.mapa
        estado.iniciar()

        assertEquals(1, lecturas)
        assertEquals(0, llamadas)
        assertNotNull(mapa)
        assertSame(mapa, estado.mapa)
        assertEquals(FuenteMapa.INCLUIDO, estado.fuente)
        assertTrue(estado.comprobado)
        assertFalse(estado.hayDescarga)
        assertFalse(archivo.exists())
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertNull(estado.mensaje)
    }

    @Test(timeout = 10_000)
    fun startupOfflineCargaIncluidoConCeroLlamadasDeRed() = runBlocking {
        var llamadas = 0
        val estado = estado(repo { llamadas++; raw })

        estado.prepararOffline(hayInternet = false)
        estado.prepararOffline(hayInternet = false)

        assertEquals(0, llamadas)
        assertNotNull(estado.mapa)
        assertEquals(FuenteMapa.INCLUIDO, estado.fuente)
        assertTrue(estado.comprobado)
        assertFalse(estado.hayDescarga)
        assertFalse(archivo.exists())
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertNull(estado.mensaje)
    }

    @Test(timeout = 10_000)
    fun primerUsoOnlineDescargaYPersisteAntesDeQuedarListo() = runBlocking {
        val consultada = CompletableDeferred<Unit>()
        val respuesta = CompletableDeferred<String>()
        val nuevo = JSONObject(raw).apply {
            getJSONObject("meta").put("fecha", "primera-preparacion")
        }.toString()
        var llamadas = 0
        val repo = repo {
            llamadas++
            consultada.complete(Unit)
            respuesta.await()
        }
        val estado = estado(repo)
        val tarea = launch { estado.prepararOffline(hayInternet = true) }
        try {
            withTimeout(5_000) { consultada.await() }
            assertNotNull(estado.mapa)
            assertEquals(FuenteMapa.INCLUIDO, estado.fuente)
            assertTrue(estado.consultando)
            assertTrue(estado.descargando)
            assertFalse(estado.hayDescarga)
            assertFalse(archivo.exists())
            respuesta.complete(nuevo)
            withTimeout(5_000) { tarea.join() }
        } finally {
            tarea.cancelAndJoin()
        }

        assertEquals(1, llamadas)
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertEquals(FuenteMapa.EN_LINEA, estado.fuente)
        assertEquals("primera-preparacion", estado.mapa!!.meta.fecha)
        assertEquals(nuevo, archivo.readText())
        val reiniciado = estado(repo)
        reiniciado.prepararOffline(hayInternet = false)
        assertEquals(FuenteMapa.DESCARGADO, reiniciado.fuente)
        assertEquals("primera-preparacion", reiniciado.mapa!!.meta.fecha)
        assertTrue(reiniciado.hayDescarga)
        assertEquals(1, llamadas)
    }

    @Test(timeout = 10_000)
    fun copiaValidaExistenteNoSeVuelveADescargar() = runBlocking {
        var llamadas = 0
        val repo = repo { llamadas++; raw }
        repo.guardarDescarga(raw)
        val estado = estado(repo)

        estado.prepararOffline(hayInternet = true)
        val mapa = estado.mapa
        estado.prepararOffline(hayInternet = true)
        estado.prepararOffline(hayInternet = false)
        estado.prepararOffline(hayInternet = true)

        assertEquals(0, llamadas)
        assertNotNull(mapa)
        assertSame(mapa, estado.mapa)
        assertEquals(FuenteMapa.DESCARGADO, estado.fuente)
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertEquals(raw, archivo.readText())
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertNull(estado.mensaje)
    }

    @Test(timeout = 10_000)
    fun copiaCorruptaNoCumplePreparacionYSeReemplaza() = runBlocking {
        archivo.writeText("copia corrupta")
        var llamadas = 0
        val repo = repo { llamadas++; raw }
        val estado = estado(repo)

        estado.prepararOffline(hayInternet = false)
        assertTrue(archivo.exists())
        assertFalse(estado.hayDescarga)
        assertEquals(FuenteMapa.INCLUIDO, estado.fuente)
        assertEquals(0, llamadas)

        estado.prepararOffline(hayInternet = true)
        assertEquals(1, llamadas)
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertEquals(FuenteMapa.EN_LINEA, estado.fuente)
        assertEquals(raw, archivo.readText())
        assertEquals(FuenteMapa.DESCARGADO, repo.loadLocal().getOrThrow().second)
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
    }

    @Test(timeout = 10_000)
    fun falloSinCopiaValidaNoQuedaListoYReintentoPersiste() = runBlocking {
        var llamadas = 0
        val estado = estado(repo {
            if (++llamadas == 1) throw SocketTimeoutException()
            raw
        })

        estado.prepararOffline(hayInternet = true)
        assertEquals(1, llamadas)
        assertNotNull(estado.mapa)
        assertEquals(FuenteMapa.INCLUIDO, estado.fuente)
        assertFalse(estado.hayDescarga)
        assertFalse(estado.comprobado)
        assertFalse(archivo.exists())
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertTrue(estado.mensaje!!.contains("tiempo de espera"))
        assertTrue(estado.mensaje!!.contains("datos incluidos"))

        estado.reintentar()
        assertEquals(2, llamadas)
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertEquals(FuenteMapa.EN_LINEA, estado.fuente)
        assertEquals(raw, archivo.readText())
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
        assertFalse(estado.mensaje!!.contains("No se pudo"))
        estado.prepararOffline(hayInternet = true)
        assertEquals(2, llamadas)
    }

    @Test(timeout = 10_000)
    fun transicionOfflineAOnlinePreparaSinRecrearEstado() = runBlocking {
        var llamadas = 0
        val estado = estado(repo { llamadas++; raw })

        estado.prepararOffline(hayInternet = false)
        assertEquals(0, llamadas)
        assertFalse(estado.hayDescarga)
        assertEquals(FuenteMapa.INCLUIDO, estado.fuente)

        estado.prepararOffline(hayInternet = true)
        assertEquals(1, llamadas)
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertEquals(FuenteMapa.EN_LINEA, estado.fuente)
        assertEquals(raw, archivo.readText())
        estado.prepararOffline(hayInternet = false)
        estado.prepararOffline(hayInternet = true)
        assertEquals(1, llamadas)
        assertTrue(estado.hayDescarga)
    }

    @Test(timeout = 10_000)
    fun preparacionDuplicadaDuranteDescargaNoDuplicaRed() = runBlocking {
        val consultada = CompletableDeferred<Unit>()
        val respuesta = CompletableDeferred<String>()
        var llamadas = 0
        val estado = estado(repo {
            llamadas++
            consultada.complete(Unit)
            respuesta.await()
        })
        val tarea = launch { estado.prepararOffline(hayInternet = true) }
        val duplicada = launch(start = CoroutineStart.LAZY) {
            estado.prepararOffline(hayInternet = true)
        }
        try {
            withTimeout(5_000) { consultada.await() }
            duplicada.start()
            yield()
            assertTrue(duplicada.isActive)
            assertFalse(duplicada.isCompleted)
            assertEquals(1, llamadas)
            assertTrue(estado.consultando)
            assertTrue(estado.descargando)
            assertFalse(estado.hayDescarga)
            respuesta.complete(raw)
            withTimeout(5_000) {
                tarea.join()
                duplicada.join()
            }
        } finally {
            tarea.cancelAndJoin()
            duplicada.cancelAndJoin()
        }

        estado.prepararOffline(hayInternet = true)
        assertEquals(1, llamadas)
        assertTrue(estado.hayDescarga)
        assertTrue(estado.comprobado)
        assertEquals(raw, archivo.readText())
        assertFalse(estado.consultando)
        assertFalse(estado.descargando)
    }

    @Test(timeout = 15_000)
    fun reconexionEsperaFinallyDePreparacionCanceladaDuranteGuardado() = runBlocking {
        val guardadoBloqueado = CountDownLatch(1)
        val liberarGuardado = CountDownLatch(1)
        val bloqueoAgotado = AtomicBoolean(false)
        val despachos = AtomicInteger()
        val io = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                val despacho = despachos.incrementAndGet()
                Dispatchers.IO.dispatch(context, Runnable {
                    try {
                        // fetchOnline usa su propio IO: #1 carga local, #2 guardado.
                        if (despacho == 2) {
                            guardadoBloqueado.countDown()
                            bloqueoAgotado.set(!liberarGuardado.await(5, TimeUnit.SECONDS))
                        }
                    } finally {
                        // Ejecutar incluso al agotar la espera para no perder la continuación.
                        block.run()
                    }
                })
            }
        }
        var llamadas = 0
        val estado = MapaEstado(repo { llamadas++; raw }, io)
        val original = launch { estado.prepararOffline(hayInternet = true) }
        val reconectada = launch(start = CoroutineStart.LAZY) {
            estado.prepararOffline(hayInternet = true)
        }
        try {
            assertTrue(withContext(Dispatchers.IO) {
                guardadoBloqueado.await(5, TimeUnit.SECONDS)
            })
            assertEquals(2, despachos.get())
            assertEquals(1, llamadas)
            assertTrue(estado.consultando)
            assertTrue(estado.descargando)
            assertFalse(estado.hayDescarga)
            assertFalse(archivo.exists())

            original.cancel()
            reconectada.start()
            // Cede a la reconexión sin permitir que termine el guardado original.
            yield()
            assertFalse(original.isCompleted)
            assertTrue("La reconexión debe esperar el finally anterior", reconectada.isActive)
            assertFalse(reconectada.isCompleted)
            assertTrue(estado.consultando)
            assertTrue(estado.descargando)
            assertEquals(1, llamadas)
            assertEquals(2, despachos.get())

            liberarGuardado.countDown()
            withTimeout(5_000) {
                original.join()
                reconectada.join()
            }
            assertFalse("El bloqueo debe liberarse desde el test", bloqueoAgotado.get())
            assertTrue(original.isCancelled)
            assertFalse(reconectada.isCancelled)
            assertEquals(2, llamadas)
            assertTrue(estado.hayDescarga)
            assertTrue(estado.comprobado)
            assertFalse(estado.consultando)
            assertFalse(estado.descargando)
            assertEquals(raw, archivo.readText())
            assertNotNull(estado.mensaje)
        } finally {
            liberarGuardado.countDown()
            original.cancelAndJoin()
            reconectada.cancelAndJoin()
        }
    }
}
