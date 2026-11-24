package mx.unacar.carmenaar.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Valida el repositorio embebido. `org.json` se agrega como dependencia de
 * pruebas para poder ejecutar el parser en la JVM (Android lo trae de fabrica).
 */
class DatasetRepositoryTest {

    private val json = """
        {
          "meta": {
            "nombre": "prueba",
            "version": "1.0",
            "fecha_actualizacion": "2026-11-23",
            "fuente": "test",
            "advertencia": "datos de prueba"
          },
          "escenarios": [
            { "id": "monitoreo", "nombre": "Monitoreo", "nivel_alerta": 0, "tirante_base": 0.05, "descripcion": "" }
          ],
          "colonias": [
            { "id": "centro", "nombre": "Col. Centro", "lat": 18.6511, "lon": -91.8034,
              "cota_terreno": 2.3, "factor_riesgo": 1.05, "poblacion_aprox": 9400, "descripcion": "" }
          ],
          "refugios": [
            { "id": "ref-01", "nombre": "UNACAR", "direccion": "Av. Concordia",
              "lat": 18.6523, "lon": -91.8081, "capacidad": 380, "tipo": "Universidad",
              "colonia": "centro", "accesible": true, "notas": "" }
          ]
        }
    """.trimIndent()

    @Test
    fun `parsea el contenido minimo`() {
        val dataset = DatasetRepository.parse(json)
        assertEquals("prueba", dataset.meta.nombre)
        assertEquals(1, dataset.escenarios.size)
        assertEquals(1, dataset.colonias.size)
        assertEquals(1, dataset.refugios.size)
        assertEquals("UNACAR", dataset.refugios.first().nombre)
        assertEquals(380, dataset.refugios.first().capacidad)
        assertTrue(dataset.refugios.first().accesible)
    }

    @Test
    fun `buscar por id devuelve elementos existentes`() {
        val dataset = DatasetRepository.parse(json)
        assertEquals("Centro", dataset.colonia("centro").nombre.removePrefix("Col. "))
        assertEquals("Monitoreo", dataset.escenario("monitoreo").nombre)
    }

    @Test
    fun `un id desconocido usa el primer elemento`() {
        val dataset = DatasetRepository.parse(json)
        assertEquals("centro", dataset.colonia("no-existe").id)
        assertEquals("ref-01", dataset.refugio("no-existe").id)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza un repositorio sin refugios`() {
        val sinRefugios = json.replace(Regex("\"refugios\"\\s*:\\s*\\[[\\s\\S]*?\\]"), "\"refugios\": []")
        DatasetRepository.parse(sinRefugios)
    }

    @Test
    fun `el asset real del APK es valido`() {
        val asset = java.io.File("src/main/assets/${DatasetRepository.ASSET_NAME}")
        assertTrue("No se encontro ${asset.absolutePath}", asset.exists())
        val dataset = DatasetRepository.parse(asset.readText(Charsets.UTF_8))
        assertTrue(dataset.escenarios.size >= 5)
        assertEquals(4, dataset.colonias.size)
        assertTrue(dataset.refugios.size >= 6)
        assertTrue(dataset.meta.advertencia.contains("PROTOTIPO", ignoreCase = true))
        dataset.refugios.forEach { refugio ->
            assertTrue(
                "Coordenada fuera del area urbana de Carmen: ${refugio.nombre}",
                refugio.lat in 18.55..18.72 && refugio.lon in -91.89..-91.72,
            )
            assertEquals("referencia_publica", refugio.estadoOperativo)
            assertTrue("Falta la fuente de ${refugio.nombre}", refugio.fuente.isNotBlank())
        }
    }
}
