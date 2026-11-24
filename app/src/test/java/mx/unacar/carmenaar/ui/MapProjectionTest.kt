package mx.unacar.carmenaar.ui

import androidx.compose.ui.geometry.Offset
import mx.unacar.carmenaar.data.MapaMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapProjectionTest {
    private val meta = MapaMeta(
        fuente = "OpenStreetMap", atribucion = "", licencia = "", fecha = "",
        centroLat = 18.65, centroLon = -91.81,
        minLat = 18.61, maxLat = 18.69, minLon = -91.88, maxLon = -91.74, nota = "",
    )

    private fun projection(lat: Double, lon: Double, pan: Offset = Offset.Zero) = ProyeccionMapa(
        width = 800f, height = 600f, meta = meta, zoom = 1f, pan = pan,
        centroLat = lat, centroLon = lon,
    )

    @Test fun centraGpsEnPantallaSinCambiarLaCoordenadaReal() {
        val point = projection(18.6525, -91.8096).pantalla(18.6525, -91.8096)
        assertEquals(400f, point.x, 0.001f)
        assertEquals(300f, point.y, 0.001f)
    }

    @Test fun mantieneMarcadorRealFueraDeCobertura() {
        val point = projection(19.4, -99.1).pantalla(19.4, -99.1)
        assertEquals(400f, point.x, 0.01f)
        assertEquals(300f, point.y, 0.01f)
    }

    @Test fun paneoDesplazaMarcadoresYMapaIgualmente() {
        val point = projection(18.65, -91.81, Offset(35f, -20f)).pantalla(18.65, -91.81)
        assertEquals(435f, point.x, 0.001f)
        assertEquals(280f, point.y, 0.001f)
    }

    @Test fun norteArribaYEsteALaDerecha() {
        val projection = projection(meta.centroLat, meta.centroLon)
        val center = projection.pantalla(meta.centroLat, meta.centroLon)
        assertTrue(projection.pantalla(meta.centroLat + 0.01, meta.centroLon).y < center.y)
        assertTrue(projection.pantalla(meta.centroLat, meta.centroLon + 0.01).x > center.x)
    }
}
