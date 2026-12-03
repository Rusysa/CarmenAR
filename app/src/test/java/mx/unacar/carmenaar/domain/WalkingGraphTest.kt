package mx.unacar.carmenaar.domain

import mx.unacar.carmenaar.data.Coordenada
import mx.unacar.carmenaar.data.LineaMapa
import mx.unacar.carmenaar.data.MapaCarmen
import mx.unacar.carmenaar.data.MapaMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkingGraphTest {
    private val sur = Coordenada(18.640, -91.820)
    private val cruce = Coordenada(18.641, -91.820)
    private val norte = Coordenada(18.642, -91.820)
    private val este = Coordenada(18.641, -91.819)

    @Test
    fun `gira en un nodo compartido y recalcula el tramo pendiente`() {
        val red = red(
            via("Avenida Norte", listOf(1, 2, 3), listOf(sur, cruce, norte)),
            via("Calle Este", listOf(2, 4), listOf(cruce, este)),
        )
        val inicial = requireNotNull(red.calcular(sur, este))
        assertTrue(inicial.pasos[1].indicacion.contains("derecha"))
        assertTrue(cruce in inicial.puntos)
        val enCalleEste = Coordenada(18.641, -91.8195)
        val pendiente = requireNotNull(red.calcular(enCalleEste, este))
        assertTrue(pendiente.metros < inicial.metros)
        assertEquals(90.0, requireNotNull(pendiente.rumbo), 1.0)
    }

    @Test
    fun `no conecta vias con la misma coordenada si no comparten nodo OSM`() {
        val red = red(
            via("Avenida Norte", listOf(1, 2, 3), listOf(sur, cruce, norte)),
            via("Puente", listOf(5, 4), listOf(cruce, este)),
        )
        assertNull(red.calcular(sur, este))
    }

    @Test
    fun `respeta sentido peatonal aun dentro del mismo tramo`() {
        val red = red(via("Paso", listOf(1, 2), listOf(sur, cruce), sentido = 1))
        val inferior = Coordenada(18.6402, -91.820)
        val superior = Coordenada(18.6408, -91.820)
        assertTrue(requireNotNull(red.calcular(inferior, superior)).metros in 60.0..75.0)
        assertNull(red.calcular(superior, inferior))
    }

    @Test
    fun `punto manual lejos de la calle obtiene direccion e instrucciones`() {
        val red = red(via("Avenida Norte", listOf(1, 2, 3), listOf(sur, cruce, norte)))
        // ~150 m al oeste de la avenida: fuera del margen GPS, dentro del margen manual.
        val enManzana = Coordenada(18.6405, -91.8214)
        assertNull(red.calcular(enManzana, norte))
        val ruta = requireNotNull(red.calcular(enManzana, norte, maxAjusteOrigen = 400.0))
        assertTrue(ruta.pasos.first().indicacion.contains("Avenida Norte"))
        assertEquals(90.0, requireNotNull(ruta.rumbo), 5.0)
        assertEquals("Avenida Norte", red.calleCercana(enManzana)?.first)
    }

    @Test
    fun `no habilita rutas con el extracto antiguo sin nodos`() {
        val red = red(LineaMapa("residential", listOf(sur, cruce)))
        assertTrue(!red.disponible)
        assertNull(red.calcular(sur, cruce))
    }

    private fun via(nombre: String, ids: List<Long>, puntos: List<Coordenada>, sentido: Int = 0) =
        LineaMapa("residential", puntos, ids, nombre, sentido)

    private fun red(vararg lineas: LineaMapa) = WalkingGraph(
        MapaCarmen(
            meta = MapaMeta("OSM", "", "", "", 18.64, -91.82, 18.60, -91.88, 18.69, -91.74, ""),
            calles = lineas.toList(), costa = emptyList(), agua = emptyList(),
        ),
    )
}
