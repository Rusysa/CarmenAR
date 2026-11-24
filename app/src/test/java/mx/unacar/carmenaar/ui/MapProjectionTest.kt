package mx.unacar.carmenaar.ui

import androidx.compose.ui.geometry.Offset
import mx.unacar.carmenaar.data.MapaMeta
import mx.unacar.carmenaar.data.Refugio
import mx.unacar.carmenaar.domain.ShelterLocator
import mx.unacar.carmenaar.sensors.DeviceLocation
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    private fun location(lat: Double = 18.65, lon: Double = -91.81) = DeviceLocation(
        lat = lat, lon = lon, ageMillis = 0L, permissionGranted = true, providersEnabled = true,
    )

    private fun refugio(id: String, lat: Double, lon: Double) = Refugio(
        id = id, nombre = id, direccion = "", lat = lat, lon = lon, capacidad = 100,
        tipo = "Escuela", coloniaId = "centro", accesible = true, notas = "",
        estadoOperativo = "conceptual", fuente = "",
    )

    @Test fun seguimientoUsaCadaFixNuevoSinConservarElPrimerCentro() {
        for (fix in listOf(location(), location(18.66, -91.80), location(18.67, -91.79))) {
            val center = centroMapa(fix, true, 18.62, -91.85, meta)
            val lat = requireNotNull(fix.lat)
            val lon = requireNotNull(fix.lon)
            assertEquals(lat, center.first, 0.0)
            assertEquals(lon, center.second, 0.0)
            val point = projection(center.first, center.second).pantalla(lat, lon)
            assertEquals(400f, point.x, 0.001f)
            assertEquals(300f, point.y, 0.001f)
        }
    }

    @Test fun vistaCiudadNoSeSobrescribeConSiguientesFixesHastaRecentrar() {
        val fix = location(19.4, -99.1)
        assertEquals(meta.centroLat to meta.centroLon,
            centroMapa(fix, false, meta.centroLat, meta.centroLon, meta))
        assertEquals(19.4 to -99.1,
            centroMapa(fix, true, meta.centroLat, meta.centroLon, meta))
    }

    @Test fun sinFixOPermisoElCentroEsCartograficoNoUnaPosicionInventada() {
        assertEquals(meta.centroLat to meta.centroLon,
            centroMapa(DeviceLocation(), true, null, null, meta))
        assertEquals(meta.centroLat to meta.centroLon,
            centroMapa(location().copy(permissionGranted = false), true, null, null, meta))
    }

    @Test fun rankingYDistanciaUsanFixRealAunqueRootEntregueRankingDeColonia() {
        val shelters = listOf(
            refugio("colonia", 18.65, -91.81), refugio("real", 19.4, -99.1),
        )
        val fromColonia = ShelterLocator.ordenar(18.65, -91.81, shelters)
        val real = location(19.4, -99.1)
        val ranked = ordenarRefugiosMapa(fromColonia, real)
        assertEquals("colonia", fromColonia.first().refugio.id)
        assertEquals("real", ranked.first().refugio.id)
        assertEquals(0.0, ranked.first().distanciaM, 0.001)
        assertEquals("real", seleccionarRefugioMapa(ranked, null, real)?.refugio?.id)
        assertEquals("colonia", seleccionarRefugioMapa(ranked, "colonia", real)?.refugio?.id)
        val moved = ordenarRefugiosMapa(ranked, location())
        assertEquals("colonia", seleccionarRefugioMapa(moved, null, location())?.refugio?.id)
    }

    @Test fun sinFixVigenteNoSeAfirmaUnMasCercanoPeroSePuedeSeleccionar() {
        val shelters = ShelterLocator.ordenar(18.65, -91.81,
            listOf(refugio("colonia", 18.65, -91.81)))
        for (unusable in listOf(DeviceLocation(), location().copy(ageMillis = 120_001L),
            location().copy(permissionGranted = false), location().copy(providersEnabled = false))) {
            assertNull(seleccionarRefugioMapa(shelters, null, unusable))
            assertEquals("colonia", seleccionarRefugioMapa(shelters, "colonia", unusable)?.refugio?.id)
        }
    }

    @Test fun pellizcoConTraslacionIncidentalNoDesactivaSeguimiento() {
        val gesture = MapGestureState(8f)
        val pinch = gesture.transform(2, Offset(12f, 7f), 1.2f, 100f)
        assertEquals(1.2f, pinch.zoom, 0f)
        assertEquals(Offset.Zero, pinch.pan)
        val translation = gesture.transform(2, Offset(15f, 3f), 1f, 100f)
        assertEquals(Offset.Zero, translation.pan)
        val fingerLifted = gesture.transform(1, Offset(20f, 0f), 1f, 0f)
        assertEquals(Offset.Zero, fingerLifted.pan)
    }

    @Test fun arrastreDeUnDedoRespetaUmbralYLuegoPermiteExplorar() {
        val gesture = MapGestureState(8f)
        assertEquals(Offset.Zero, gesture.transform(1, Offset(3f, 0f), 1f, 0f).pan)
        assertFalse(gesture.pastSlop)
        assertEquals(Offset(9f, 0f), gesture.transform(1, Offset(9f, 0f), 1f, 0f).pan)
        assertTrue(gesture.pastSlop)
        assertEquals(1f, gesture.transform(1, Offset(3f, 0f), 1f, 0f).zoom, 0f)
    }

    @Test fun nuevoGestoDeUnDedoPermitePanDespuesDeZoom() {
        MapGestureState(8f).transform(2, Offset.Zero, 1.4f, 100f)
        val newGesture = MapGestureState(8f)
        assertEquals(Offset(10f, 0f), newGesture.transform(1, Offset(10f, 0f), 1f, 0f).pan)
    }

    @Test fun norteArribaYEsteALaDerecha() {
        val projection = projection(meta.centroLat, meta.centroLon)
        val center = projection.pantalla(meta.centroLat, meta.centroLon)
        assertTrue(projection.pantalla(meta.centroLat + 0.01, meta.centroLon).y < center.y)
        assertTrue(projection.pantalla(meta.centroLat, meta.centroLon + 0.01).x > center.x)
    }
}
