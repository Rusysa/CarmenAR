package mx.unacar.carmenaar.domain

import mx.unacar.carmenaar.data.Refugio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelterLocatorTest {

    private fun refugio(id: String, lat: Double, lon: Double) = Refugio(
        id = id,
        nombre = "Refugio $id",
        direccion = "",
        lat = lat,
        lon = lon,
        capacidad = 100,
        tipo = "Escuela",
        coloniaId = "centro",
        accesible = true,
        notas = "",
        estadoOperativo = "conceptual",
        fuente = "",
    )

    private val refugios = listOf(
        refugio("lejos", 18.6800, -91.8034),
        refugio("cerca", 18.6514, -91.8034),
        refugio("medio", 18.6600, -91.8034),
    )

    @Test
    fun `ordena los refugios por distancia`() {
        val ordenados = ShelterLocator.ordenar(18.6511, -91.8034, refugios)
        assertEquals(listOf("cerca", "medio", "lejos"), ordenados.map { it.refugio.id })
    }

    @Test
    fun `el mas cercano queda primero`() {
        val cercano = ShelterLocator.masCercano(18.6511, -91.8034, refugios)
        assertEquals("cerca", cercano?.refugio?.id)
        assertTrue(cercano!!.distanciaM in 0.0..600.0)
    }

    @Test
    fun `seleccion automatica cambia con la posicion GPS`() {
        val antes = ShelterLocator.ordenar(18.6511, -91.8034, refugios)
        val despues = ShelterLocator.ordenar(18.6800, -91.8034, refugios)
        assertEquals("cerca", ShelterLocator.seleccionar(antes, null)?.refugio?.id)
        assertEquals("lejos", ShelterLocator.seleccionar(despues, null)?.refugio?.id)
        assertEquals(0.0, ShelterLocator.seleccionar(despues, null)!!.distanciaM, 0.001)
    }

    @Test
    fun `consulta manual se mantiene pero automatico vuelve al mas cercano`() {
        val ordenados = ShelterLocator.ordenar(18.6800, -91.8034, refugios)
        assertEquals("cerca", ShelterLocator.seleccionar(ordenados, "cerca")?.refugio?.id)
        assertEquals("lejos", ShelterLocator.seleccionar(ordenados, null)?.refugio?.id)
    }

    @Test
    fun `seleccion eliminada vuelve al mas cercano disponible`() {
        val ordenados = ShelterLocator.ordenar(18.6511, -91.8034, refugios)
        assertEquals("cerca", ShelterLocator.seleccionar(ordenados, "ya_no_existe")?.refugio?.id)
    }

    @Test
    fun `seleccion espera datos si todavia no hay refugios`() {
        assertNull(ShelterLocator.seleccionar(emptyList(), null))
        assertNull(ShelterLocator.seleccionar(emptyList(), "cerca"))
    }

    @Test
    fun `sin refugios devuelve null`() {
        assertNull(ShelterLocator.masCercano(18.6511, -91.8034, emptyList()))
    }
}
