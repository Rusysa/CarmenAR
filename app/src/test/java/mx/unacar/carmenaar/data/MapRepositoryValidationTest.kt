package mx.unacar.carmenaar.data

import mx.unacar.carmenaar.data.LegacyMapRepository as MapRepository

import java.io.File
import kotlinx.coroutines.runBlocking
import mx.unacar.carmenaar.ui.MapaEstado
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MapRepositoryValidationTest {
    @get:Rule val temporary = TemporaryFolder()
    private fun valid() = JSONObject(File("src/main/assets/${MapRepository.ASSET_NAME}").readText())

    private fun rejected(json: JSONObject) {
        assertTrue(runCatching { MapRepository.parse(json.toString()) }.isFailure)
    }

    @Test fun rechazaLimitesSinSuperficie() {
        val json = valid()
        json.getJSONObject("meta").put("bbox", JSONArray("[18.65,-91.88,18.65,-91.74]"))
        rejected(json)
    }

    @Test fun rechazaLimitesInvertidos() {
        val json = valid()
        json.getJSONObject("meta").put("bbox", JSONArray("[18.69,-91.88,18.61,-91.74]"))
        rejected(json)
    }

    @Test fun rechazaLimitesFueraDelPlaneta() {
        val json = valid()
        json.getJSONObject("meta").getJSONArray("bbox").put(0, -100.0)
        rejected(json)
    }

    @Test fun rechazaCentroNoFinito() {
        val json = valid()
        json.getJSONObject("meta").getJSONArray("centro").put(0, "NaN")
        rejected(json)
    }

    @Test fun rechazaCentroFueraDelMapa() {
        val json = valid()
        json.getJSONObject("meta").getJSONArray("centro").put(1, 0.0)
        rejected(json)
    }

    @Test fun rechazaCoordenadaNoValida() {
        val json = valid()
        json.getJSONArray("calles").getJSONObject(0).getJSONArray("p").getJSONArray(0).put(0, 100.0)
        rejected(json)
    }

    @Test fun rechazaMapaSinCallesDibujables() {
        val json = valid()
        json.put("calles", JSONArray("""[{"p":[[18.65,-91.82],[18.65,-91.82]]}]"""))
        rejected(json)
    }

    @Test fun copiaConLimitesDegeneradosNoCompletaPreparacionOffline() = runBlocking {
        val asset = valid().toString()
        val corrupt = valid().apply {
            getJSONObject("meta").put("bbox", JSONArray("[0,0,0,0]"))
        }.toString()
        File(temporary.root, MapRepository.DOWNLOAD_NAME).writeText(corrupt)
        var requests = 0
        val repo = MapRepository(temporary.root, { asset }, { requests++; asset })
        val local = repo.loadLocal().getOrThrow()
        assertEquals(FuenteMapa.INCLUIDO, local.second)
        assertTrue(local.first.calles.isNotEmpty())
        val estado = MapaEstado(repo)
        estado.iniciar()
        assertFalse(estado.hayDescarga)
        estado.prepararOffline(true)
        assertTrue(estado.hayDescarga)
        assertEquals(1, requests)
        assertEquals(FuenteMapa.DESCARGADO, repo.loadLocal().getOrThrow().second)
    }
}
