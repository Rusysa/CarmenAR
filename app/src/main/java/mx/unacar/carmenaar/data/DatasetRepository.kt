package mx.unacar.carmenaar.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lee el repositorio local `assets/refugios_carmen.json`.
 *
 * No hay red: el archivo viaja dentro del APK y se parsea con `org.json`
 * (incluido en Android), por lo que no se agregan dependencias de serializacion.
 */
class DatasetRepository(private val context: Context) {

    /** Lee el catálogo de forma síncrona (son unos pocos KB); un error se devuelve como fallo. */
    fun load(): Result<CarmenDataset> = runCatching {
        val raw = context.assets
            .open(ASSET_NAME)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        parse(raw)
    }

    companion object {
        const val ASSET_NAME = "refugios_carmen.json"

        fun parse(raw: String): CarmenDataset {
            val root = JSONObject(raw)

            val metaJson = root.getJSONObject("meta")
            val meta = DatasetMeta(
                nombre = metaJson.optString("nombre"),
                version = metaJson.optString("version"),
                fechaActualizacion = metaJson.optString("fecha_actualizacion"),
                fuente = metaJson.optString("fuente"),
                advertencia = metaJson.optString("advertencia"),
            )

            val escenarios = root.getJSONArray("escenarios").mapObjects { obj ->
                Escenario(
                    id = obj.getString("id"),
                    nombre = obj.getString("nombre"),
                    nivelAlerta = obj.optInt("nivel_alerta", 0),
                    tiranteBase = obj.optDouble("tirante_base", 0.0),
                    descripcion = obj.optString("descripcion"),
                )
            }

            val colonias = root.getJSONArray("colonias").mapObjects { obj ->
                Colonia(
                    id = obj.getString("id"),
                    nombre = obj.getString("nombre"),
                    lat = obj.getDouble("lat"),
                    lon = obj.getDouble("lon"),
                    cotaTerreno = obj.optDouble("cota_terreno", 0.0),
                    factorRiesgo = obj.optDouble("factor_riesgo", 1.0),
                    poblacionAprox = obj.optInt("poblacion_aprox", 0),
                    descripcion = obj.optString("descripcion"),
                )
            }

            val refugios = root.getJSONArray("refugios").mapObjects { obj ->
                Refugio(
                    id = obj.getString("id"),
                    nombre = obj.getString("nombre"),
                    direccion = obj.optString("direccion"),
                    lat = obj.getDouble("lat"),
                    lon = obj.getDouble("lon"),
                    capacidad = obj.optInt("capacidad", 0),
                    tipo = obj.optString("tipo"),
                    coloniaId = obj.optString("colonia"),
                    accesible = obj.optBoolean("accesible", false),
                    notas = obj.optString("notas"),
                    estadoOperativo = obj.optString("estado_operativo", "conceptual"),
                    fuente = obj.optString("fuente", ""),
                )
            }

            require(escenarios.isNotEmpty()) { "El repositorio no contiene escenarios" }
            require(colonias.isNotEmpty()) { "El repositorio no contiene colonias" }
            require(refugios.isNotEmpty()) { "El repositorio no contiene refugios" }

            return CarmenDataset(meta, escenarios, colonias, refugios)
        }

        private inline fun <T> JSONArray.mapObjects(block: (JSONObject) -> T): List<T> =
            List(length()) { index -> block(getJSONObject(index)) }
    }
}
