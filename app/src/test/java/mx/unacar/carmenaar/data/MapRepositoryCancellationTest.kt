package mx.unacar.carmenaar.data

import mx.unacar.carmenaar.data.LegacyMapRepository as MapRepository

import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MapRepositoryCancellationTest {
    @get:Rule val temporal = TemporaryFolder()
    private val raw by lazy { File("src/main/assets/${MapRepository.ASSET_NAME}").readText() }

    @Test(timeout = 10_000)
    fun fetchOnlineNoEnvuelveCancelacionEnResult() = runBlocking {
        val repo = MapRepository(temporal.root, { raw }, { throw CancellationException("cancelada") })
        try {
            repo.fetchOnline()
            fail("Debe propagar CancellationException")
        } catch (error: CancellationException) {
            assertEquals("cancelada", error.message)
        }
    }

    @Test
    fun cargaLocalNoEnvuelveCancelacionEnResult() {
        val repo = MapRepository(temporal.root, { throw CancellationException("cancelada") })
        try {
            repo.loadLocal()
            fail("Debe propagar CancellationException")
        } catch (error: CancellationException) {
            assertEquals("cancelada", error.message)
        }
    }

    @Test(timeout = 10_000)
    fun errorDeRedConservaTipoYArchivoLocal() = runBlocking {
        val error = IOException("Conexion interrumpida")
        val repo = MapRepository(temporal.root, { raw }, { throw error })
        repo.guardarDescarga(raw)
        assertSame(error, repo.fetchOnline().exceptionOrNull())
        assertEquals(FuenteMapa.DESCARGADO, repo.loadLocal().getOrThrow().second)
        assertEquals(raw, File(temporal.root, MapRepository.DOWNLOAD_NAME).readText())
    }

    @Test
    fun descargaCorruptaRecurreAlMapaIncluido() {
        File(temporal.root, MapRepository.DOWNLOAD_NAME).writeText("invalido")
        val repo = MapRepository(temporal.root, { raw })
        assertEquals(FuenteMapa.INCLUIDO, repo.loadLocal().getOrThrow().second)
    }

    @Test
    fun falloDeEscrituraNoBorraLaDescargaAnterior() {
        val repo = MapRepository(temporal.root, { raw })
        repo.guardarDescarga(raw)
        // Una carpeta en el temporal fuerza fallo antes del reemplazo atomico.
        val bloqueo = File(temporal.root, "${MapRepository.DOWNLOAD_NAME}.tmp")
        assertTrue(bloqueo.mkdir())
        try {
            repo.guardarDescarga("nuevo")
            fail("La escritura debe fallar")
        } catch (_: IOException) {
            assertEquals(raw, File(temporal.root, MapRepository.DOWNLOAD_NAME).readText())
            assertEquals(FuenteMapa.DESCARGADO, repo.loadLocal().getOrThrow().second)
        }
    }

    @Test
    fun rechazaRespuestaParcialDeOverpassAunqueContengaVialidades() {
        val base = MapRepository.parse(raw).meta
        try {
            OverpassClient.convertir("""{"remark":"runtime error: Query timed out","elements":[]}""", base)
            fail("No debe publicar una respuesta parcial como valida")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message!!.contains("incompleta"))
        }
    }
}
