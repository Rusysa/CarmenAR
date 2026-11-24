package mx.unacar.carmenaar.domain

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArSignLayoutTest {
    @Test fun flechasCompactasDeVeinticincoCentimetros() {
        assertEquals(2, ArSignLayout.arrowPaths.size)
        ArSignLayout.arrowPaths.forEach { path ->
            assertEquals(3, path.size)
            assertEquals(0.25f, path.maxOf { it.x } - path.minOf { it.x }, 0.0001f)
            assertEquals(0.25f, path.maxOf { it.z } - path.minOf { it.z }, 0.0001f)
            assertTrue(path.all { it.y == 0.03f })
            // La punta debe mirar hacia -Z para coincidir con ArAlignment.targetRotation.
            assertTrue(path[1].z < path[0].z && path[1].z < path[2].z)
        }
        assertTrue(ArSignLayout.ARROW_RADIUS_METERS in 0.001f..0.01f)
    }

    @Test fun cotasRelativasAlSueloHastaUnMetroNoAlModeloDeRiesgo() {
        val ticks = ArSignLayout.referenceTicks
        assertEquals(listOf(0f, 0.5f, 1f), ticks.map { it.first().y })
        ticks.forEach { tick ->
            assertEquals(2, tick.size)
            assertEquals(tick[0].y, tick[1].y, 0f)
            assertEquals(0.25f, tick[1].x - tick[0].x, 0.0001f)
            assertTrue(tick.all { it.z == 0f })
        }
        val stem = ArSignLayout.referenceStem
        assertEquals(0f, stem.first().y, 0f)
        assertEquals(1f, stem.last().y, 0f)
        assertEquals(stem.first().x, stem.last().x, 0f)
        assertTrue(ArSignLayout.REFERENCE_RADIUS_METERS in 0.001f..0.01f)
    }

    @Test fun escenaAcotadaEnMetrosYReglaFueraDelGiroDeFlechas() {
        val arrows = ArSignLayout.arrowPaths.flatten()
        val reference = ArSignLayout.referenceTicks.flatten() + ArSignLayout.referenceStem
        val maxArrowRadius = arrows.maxOf { hypot(it.x, it.z) } + ArSignLayout.ARROW_RADIUS_METERS
        val minReferenceRadius = reference.minOf { hypot(it.x, it.z) } - ArSignLayout.REFERENCE_RADIUS_METERS
        assertTrue(maxArrowRadius < minReferenceRadius)
        (arrows + reference).forEach { point ->
            assertTrue(point.x.isFinite() && point.y.isFinite() && point.z.isFinite())
            assertTrue(abs(point.x) <= 1f && point.y in 0f..1f && abs(point.z) <= 1f)
        }
        assertTrue(arrows.maxOf { it.z } - arrows.minOf { it.z } < 1f)
    }
}
