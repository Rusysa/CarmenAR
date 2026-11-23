package mx.unacar.carmenaar.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarmenCoverageTest {

    @Test
    fun `el centro de la ciudad esta dentro del area`() {
        assertTrue(CarmenCoverage.dentroDelArea(CarmenCoverage.CENTRO_LAT, CarmenCoverage.CENTRO_LON))
    }

    @Test
    fun `las colonias del repositorio estan dentro del area`() {
        assertTrue(CarmenCoverage.dentroDelArea(18.6602, -91.8238)) // Playon
        assertTrue(CarmenCoverage.dentroDelArea(18.6409, -91.7893)) // Aviacion
        assertTrue(CarmenCoverage.dentroDelArea(18.6476, -91.8142)) // Renovacion
    }

    @Test
    fun `una coordenada en el extranjero queda fuera`() {
        assertFalse(CarmenCoverage.dentroDelArea(37.4220, -122.0840)) // Mountain View
        assertTrue(CarmenCoverage.distanciaAlCentro(37.4220, -122.0840) > 1_000_000.0)
    }
}
