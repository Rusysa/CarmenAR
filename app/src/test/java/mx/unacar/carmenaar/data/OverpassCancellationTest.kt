package mx.unacar.carmenaar.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class OverpassCancellationTest {
    private class Conexion(
        private val codigo: Int = 200,
        private val bloquear: Boolean = false,
    ) : HttpURLConnection(URL("https://example.invalid/")) {
        val leyendo = CompletableDeferred<Unit>()
        val desconectada = CountDownLatch(1)
        val liberar = CountDownLatch(1)
        private val salida = ByteArrayOutputStream()
        override fun connect() = Unit
        override fun usingProxy() = false
        override fun getOutputStream() = salida
        override fun getResponseCode() = codigo
        override fun getInputStream(): InputStream {
            leyendo.complete(Unit)
            // Simula una lectura que ignora tanto cancelacion como readTimeout.
            if (bloquear) check(liberar.await(5, TimeUnit.SECONDS))
            return ByteArrayInputStream("respuesta".toByteArray())
        }
        override fun disconnect() {
            desconectada.countDown()
            // Algunas implementaciones bloquean tambien al desconectar.
            if (bloquear) liberar.await(5, TimeUnit.SECONDS)
        }
    }

    @Test(timeout = 10_000)
    fun cancelarDevuelveControlSinEsperarALaLecturaBloqueante() = runBlocking {
        val conexion = Conexion(bloquear = true)
        val tarea = launch { OverpassClient.post("consulta", conexion) }
        try {
            withTimeout(5_000) { conexion.leyendo.await() }
            withTimeout(1_000) { tarea.cancelAndJoin() }
            assertTrue(conexion.desconectada.await(1, TimeUnit.SECONDS))
            assertEquals(1L, conexion.liberar.count)
        } finally {
            conexion.liberar.countDown()
        }
    }

    @Test(timeout = 10_000)
    fun limiteTotalNoDependeDelReadTimeoutDeLaConexion() = runBlocking {
        val conexion = Conexion(bloquear = true)
        try {
            try {
                withTimeout(3_000) { OverpassClient.post("consulta", conexion, timeoutMillis = 100) }
                fail("Debe vencer el limite total")
            } catch (_: SocketTimeoutException) {
                assertTrue(conexion.desconectada.await(1, TimeUnit.SECONDS))
                assertEquals(1L, conexion.liberar.count)
            }
        } finally {
            conexion.liberar.countDown()
        }
    }

    @Test(timeout = 10_000)
    fun timeoutDelLlamadorSigueSiendoCancelacion() = runBlocking {
        val conexion = Conexion(bloquear = true)
        try {
            try {
                withTimeout(100) { OverpassClient.post("consulta", conexion, timeoutMillis = 5_000) }
                fail("Debe propagar el timeout externo")
            } catch (_: TimeoutCancellationException) {
                assertTrue(conexion.desconectada.await(1, TimeUnit.SECONDS))
            }
        } finally {
            conexion.liberar.countDown()
        }
    }

    @Test(timeout = 10_000)
    fun errorHttpConservaCodigoYDesconecta() = runBlocking {
        val conexion = Conexion(codigo = 429)
        try {
            OverpassClient.post("consulta", conexion)
            fail("Debe informar HTTP 429")
        } catch (error: ErrorHttpMapa) {
            assertEquals(429, error.codigo)
            assertTrue(conexion.desconectada.await(1, TimeUnit.SECONDS))
        }
    }

    @Test(timeout = 10_000)
    fun exitoDevuelveRespuestaYDesconecta() = runBlocking {
        val conexion = Conexion()
        assertEquals("respuesta", OverpassClient.post("consulta", conexion))
        assertFalse(conexion.useCaches)
        assertTrue(conexion.desconectada.await(1, TimeUnit.SECONDS))
    }
}
