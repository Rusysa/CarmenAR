package mx.unacar.carmenaar.domain

import mx.unacar.carmenaar.data.Colonia
import mx.unacar.carmenaar.data.Escenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskEngineTest {

    private val playon = Colonia(
        id = "playon",
        nombre = "Col. Playon",
        lat = 18.6602,
        lon = -91.8238,
        cotaTerreno = 1.7,
        factorRiesgo = 1.45,
        poblacionAprox = 5200,
        descripcion = "",
    )

    private val centro = Colonia(
        id = "centro",
        nombre = "Col. Centro",
        lat = 18.6511,
        lon = -91.8034,
        cotaTerreno = 2.3,
        factorRiesgo = 1.05,
        poblacionAprox = 9400,
        descripcion = "",
    )

    private fun escenario(id: String, nivel: Int, base: Double) = Escenario(
        id = id,
        nombre = id,
        nivelAlerta = nivel,
        tiranteBase = base,
        descripcion = "",
    )

    @Test
    fun `el tirante crece con el escenario`() {
        val monitoreo = RiskEngine.tiranteM(escenario("monitoreo", 0, 0.05), centro)
        val norte = RiskEngine.tiranteM(escenario("norte", 2, 0.35), centro)
        val huracan = RiskEngine.tiranteM(escenario("huracan_3", 4, 1.25), centro)
        assertTrue(monitoreo < norte)
        assertTrue(norte < huracan)
    }

    @Test
    fun `una colonia baja se inunda mas que una alta en el mismo escenario`() {
        val huracan = escenario("huracan_3", 4, 1.25)
        val aguaPlayon = RiskEngine.tiranteM(huracan, playon)
        val aguaCentro = RiskEngine.tiranteM(huracan, centro)
        assertTrue("playon=$aguaPlayon centro=$aguaCentro", aguaPlayon > aguaCentro)
    }

    @Test
    fun `el tirante queda acotado entre 0 y 3 metros`() {
        val extremo = escenario("extremo", 4, 99.0)
        val seco = escenario("seco", 0, 0.0)
        assertEquals(3.0, RiskEngine.tiranteM(extremo, playon), 0.0001)
        assertTrue(RiskEngine.tiranteM(seco, centro) >= 0.0)
    }

    @Test
    fun `clasificacion por rangos de tirante`() {
        assertEquals(NivelRiesgo.BAJO, RiskEngine.clasificar(0.05))
        assertEquals(NivelRiesgo.MEDIO, RiskEngine.clasificar(0.2))
        assertEquals(NivelRiesgo.ALTO, RiskEngine.clasificar(0.45))
        assertEquals(NivelRiesgo.MUY_ALTO, RiskEngine.clasificar(0.8))
        assertEquals(NivelRiesgo.EXTREMO, RiskEngine.clasificar(1.4))
    }

    @Test
    fun `la evaluacion incluye titulo y recomendacion`() {
        val evaluacion = RiskEngine.evaluar(escenario("huracan_3", 4, 1.25), playon)
        assertEquals(NivelRiesgo.EXTREMO, evaluacion.nivel)
        assertTrue(evaluacion.titulo.isNotBlank())
        assertTrue(evaluacion.detalle.isNotBlank())
        assertTrue(evaluacion.recomendacion.contains("Evacuacion", ignoreCase = true))
    }
}
