package mx.unacar.carmenaar.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverpassClientTest {

    private val base = MapaMeta(
        fuente = "OpenStreetMap",
        atribucion = "",
        licencia = "",
        fecha = "",
        centroLat = 18.65,
        centroLon = -91.82,
        minLat = 18.61,
        minLon = -91.88,
        maxLat = 18.69,
        maxLon = -91.74,
        nota = "",
    )

    private val respuesta = """
        {"elements":[
          {"type":"way","tags":{"highway":"primary"},
           "geometry":[{"lat":18.65,"lon":-91.8},{"lat":18.651,"lon":-91.801}]},
          {"type":"way","tags":{"highway":"footway"},
           "geometry":[{"lat":18.65,"lon":-91.8},{"lat":18.651,"lon":-91.801}]},
          {"type":"way","tags":{"natural":"coastline"},
           "geometry":[{"lat":18.66,"lon":-91.8},{"lat":18.661,"lon":-91.81}]},
          {"type":"way","tags":{"natural":"water"},
           "geometry":[{"lat":18.6,"lon":-91.7},{"lat":18.6,"lon":-91.71},{"lat":18.61,"lon":-91.71}]}
        ]}
    """.trimIndent()

    @Test
    fun convierteRespuestaAlFormatoDelMapa() {
        val mapa = MapRepository.parse(OverpassClient.convertir(respuesta, base))

        assertEquals(1, mapa.calles.size)
        assertEquals("primary", mapa.calles.first().tipo)
        assertEquals(1, mapa.costa.size)
        assertEquals(1, mapa.agua.size)
        assertTrue(mapa.meta.fuente.contains("Overpass"))
        assertEquals(base.minLat, mapa.meta.minLat, 0.0)
    }
}
