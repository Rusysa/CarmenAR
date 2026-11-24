package mx.unacar.carmenaar.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationFixPolicyTest {
    private fun fix(seconds: Long, accuracy: Float? = 5f) =
        LocationFixPolicy.Fix(seconds * 1_000_000_000L, accuracy)

    private fun accepts(
        candidate: LocationFixPolicy.Fix,
        previous: LocationFixPolicy.Fix? = null,
        nowSeconds: Long = 300L,
    ) = LocationFixPolicy.shouldAccept(candidate, previous, nowSeconds * 1_000_000_000L)

    @Test
    fun `acepta primera muestra reciente incluso sin precision`() {
        assertTrue(accepts(fix(300, null)))
    }

    @Test
    fun `rechaza cache de mas de dos minutos incluso sin posicion anterior`() {
        assertFalse(accepts(fix(179)))
        assertFalse(accepts(fix(179, 1f), fix(170, 10f)))
        assertTrue(accepts(fix(180)))
    }

    @Test
    fun `rechaza timestamps ausentes negativos o futuros`() {
        assertFalse(accepts(fix(0)))
        assertFalse(accepts(fix(-1)))
        assertFalse(accepts(fix(301)))
    }

    @Test
    fun `rechaza muestras fuera de orden aunque mejoren precision`() {
        assertFalse(accepts(fix(290, 1f), fix(291, 20f)))
        assertFalse(accepts(fix(270, 1f), fix(291, 20f)))
    }

    @Test
    fun `rechaza timestamps duplicados aunque cambie proveedor o precision`() {
        assertFalse(accepts(fix(300, 1f), fix(300, 20f)))
    }

    @Test
    fun `acepta muestras nuevas de precision igual o mejor`() {
        assertTrue(accepts(fix(300, 4f), fix(299, 5f)))
        assertTrue(accepts(fix(300, 5f), fix(299, 5f)))
    }

    @Test
    fun `precision peor espera hasta diez segundos desde ultima posicion aceptada`() {
        assertFalse(accepts(fix(299, 50f), fix(290, 5f)))
        assertTrue(accepts(fix(300, 50f), fix(290, 5f)))
        assertTrue(accepts(fix(300, 500f), fix(289, 5f)))
    }

    @Test
    fun `movimiento no se congela con precision progresivamente peor`() {
        var previous = fix(200, 1f)
        for (seconds in 202L..300L step 2L) {
            val candidate = fix(seconds, seconds.toFloat())
            if (accepts(candidate, previous, seconds)) previous = candidate
            assertTrue(seconds - previous.elapsedRealtimeNanos / 1_000_000_000L < 10L)
        }
        assertEquals(fix(300, 300f), previous)
    }

    @Test
    fun `precision desconocida no desplaza inmediatamente una conocida`() {
        assertFalse(accepts(fix(300, null), fix(299, 5f)))
        assertTrue(accepts(fix(300, null), fix(290, 5f)))
        assertTrue(accepts(fix(300, 5f), fix(299, null)))
        assertTrue(accepts(fix(300, null), fix(299, null)))
    }

    @Test
    fun `precision invalida se trata como desconocida`() {
        for (invalid in listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f)) {
            assertFalse(accepts(fix(300, invalid), fix(299, 5f)))
            assertTrue(accepts(fix(300, 5f), fix(299, invalid)))
        }
    }

    @Test
    fun `antiguedad usa exclusivamente reloj monotónico e incluye tiempo dormido`() {
        assertEquals(120_000L, LocationFixPolicy.ageMillis(fix(180), 300_000_000_000L))
        assertEquals(0L, LocationFixPolicy.ageMillis(fix(300), 300_000_000_000L))
        assertNull(LocationFixPolicy.ageMillis(fix(301), 300_000_000_000L))
        assertNull(LocationFixPolicy.ageMillis(fix(0), 300_000_000_000L))
    }

    @Test
    fun `muestra reciente reemplaza posicion ya caducada aunque sea mucho peor`() {
        assertTrue(accepts(fix(300, 1_000f), fix(100, 1f)))
    }

    @Test
    fun `umbral de precision respeta nanosegundos sin redondear hacia arriba`() {
        val previous = fix(290, 5f)
        assertFalse(accepts(LocationFixPolicy.Fix(299_999_999_999L, 50f), previous))
        assertTrue(accepts(fix(300, 50f), previous))
    }
}
