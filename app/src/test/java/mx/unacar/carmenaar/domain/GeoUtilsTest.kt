package mx.unacar.carmenaar.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoUtilsTest {

    @Test
    fun `distancia entre el mismo punto es cero`() {
        val d = GeoUtils.distanceMeters(18.6511, -91.8034, 18.6511, -91.8034)
        assertEquals(0.0, d, 0.0001)
    }

    @Test
    fun `distancia conocida entre dos puntos de Ciudad del Carmen`() {
        // Centro -> UNACAR (aprox. 600 m segun el repositorio de demostracion)
        val d = GeoUtils.distanceMeters(18.6511, -91.8034, 18.6523, -91.8081)
        assertTrue("distancia inesperada: $d", d in 450.0..650.0)
    }

    @Test
    fun `un grado de latitud equivale a unos 111 km`() {
        val d = GeoUtils.distanceMeters(18.0, -91.8, 19.0, -91.8)
        assertTrue("distancia inesperada: $d", d in 110_000.0..112_500.0)
    }

    @Test
    fun `rumbo al norte y al este`() {
        val norte = GeoUtils.bearingDegrees(18.65, -91.80, 18.66, -91.80)
        assertEquals(0.0, norte, 0.5)

        val este = GeoUtils.bearingDegrees(18.65, -91.80, 18.65, -91.79)
        assertEquals(90.0, este, 0.5)

        val sur = GeoUtils.bearingDegrees(18.65, -91.80, 18.64, -91.80)
        assertEquals(180.0, sur, 0.5)

        val oeste = GeoUtils.bearingDegrees(18.65, -91.80, 18.65, -91.81)
        assertEquals(270.0, oeste, 0.5)
    }

    @Test
    fun `normalizacion de angulos`() {
        assertEquals(10.0, GeoUtils.normalizeDegrees(370.0), 0.0001)
        assertEquals(350.0, GeoUtils.normalizeDegrees(-10.0), 0.0001)
        assertEquals(0.0, GeoUtils.normalizeDegrees(720.0), 0.0001)
    }

    @Test
    fun `rumbo relativo en el rango -180 a 180`() {
        assertEquals(15.0, GeoUtils.relativeBearing(15.0, 0.0), 0.0001)
        assertEquals(-15.0, GeoUtils.relativeBearing(345.0, 0.0), 0.0001)
        assertEquals(90.0, GeoUtils.relativeBearing(10.0, 280.0), 0.0001)
        assertEquals(-90.0, GeoUtils.relativeBearing(280.0, 10.0), 0.0001)
        assertEquals(0.0, GeoUtils.relativeBearing(0.0, 0.0), 0.0001)
    }

    @Test
    fun `etiquetas cardinales de ocho direcciones`() {
        assertEquals("N", GeoUtils.compassLabel(0.0))
        assertEquals("NE", GeoUtils.compassLabel(45.0))
        assertEquals("E", GeoUtils.compassLabel(90.0))
        assertEquals("SE", GeoUtils.compassLabel(135.0))
        assertEquals("S", GeoUtils.compassLabel(180.0))
        assertEquals("SO", GeoUtils.compassLabel(225.0))
        assertEquals("O", GeoUtils.compassLabel(270.0))
        assertEquals("NO", GeoUtils.compassLabel(315.0))
        assertEquals("norte", GeoUtils.compassName(359.0))
    }

    @Test
    fun `formato de distancia y tiempo de caminata`() {
        assertEquals("0 m", GeoUtils.formatDistance(0.0))
        assertEquals("480 m", GeoUtils.formatDistance(480.4))
        assertEquals("1.20 km", GeoUtils.formatDistance(1200.0))
        assertEquals(0, GeoUtils.walkingMinutes(0.0))
        assertEquals(1, GeoUtils.walkingMinutes(10.0))
        assertEquals(7, GeoUtils.walkingMinutes(480.0))
    }

    @Test
    fun `verificacion de radio`() {
        assertTrue(GeoUtils.isWithinRadius(18.6511, -91.8034, 18.6512, -91.8034, 50.0))
        assertFalse(GeoUtils.isWithinRadius(18.6511, -91.8034, 18.6600, -91.8034, 50.0))
    }
}
