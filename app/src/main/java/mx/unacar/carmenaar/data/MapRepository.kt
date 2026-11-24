package mx.unacar.carmenaar.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lee el extracto vectorial `assets/mapa_carmen.json`.
 *
 * El archivo viaja dentro del APK y se dibuja con Canvas, por lo que el mapa
 * funciona sin internet ni teselas remotas. La fuente es OpenStreetMap.
 */
class MapRepository(private val context: Context) {

    fun load(): Result<MapaCarmen> = runCatching {
        val raw = context.assets
            .open(ASSET_NAME)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        parse(raw)
    }

    companion object {
        const val ASSET_NAME = "mapa_carmen.json"

        fun parse(raw: String): MapaCarmen {
            val root = JSONObject(raw)
            val metaJson = root.getJSONObject("meta")
            val bbox = metaJson.getJSONArray("bbox")
            require(bbox.length() == 4) { "El mapa no contiene un bbox valido" }

            val meta = MapaMeta(
                fuente = metaJson.optString("fuente", "OpenStreetMap"),
                atribucion = metaJson.optString(
                    "atribucion",
                    "\u00A9 OpenStreetMap contributors",
                ),
                licencia = metaJson.optString("licencia"),
                fecha = metaJson.optString("fecha"),
                centroLat = metaJson.optJSONArray("centro")?.optDouble(0, 0.0) ?: 0.0,
                centroLon = metaJson.optJSONArray("centro")?.optDouble(1, 0.0) ?: 0.0,
                minLat = bbox.getDouble(0),
                minLon = bbox.getDouble(1),
                maxLat = bbox.getDouble(2),
                maxLon = bbox.getDouble(3),
                nota = metaJson.optString("nota"),
            )

            val callesJson = requireNotNull(root.optJSONArray("calles")) {
                "El mapa no contiene el arreglo de vialidades"
            }
            val calles = callesJson.mapObjects { obj ->
                LineaMapa(
                    tipo = obj.optString("c", "residential"),
                    puntos = obj.getJSONArray("p").mapPoints(),
                )
            }.filter { it.puntos.size >= 2 }

            val costa = root.optJSONArray("costa")?.mapLines().orEmpty()
                .filter { it.size >= 2 }
            val agua = root.optJSONArray("agua")?.mapLines().orEmpty()
                .filter { it.size >= 3 }

            require(calles.isNotEmpty()) { "El mapa no contiene vialidades" }

            return MapaCarmen(meta, calles, costa, agua)
        }

        private inline fun <T> JSONArray.mapObjects(block: (JSONObject) -> T): List<T> =
            List(length()) { index -> block(getJSONObject(index)) }

        private fun JSONArray.mapLines(): List<List<Coordenada>> =
            List(length()) { index -> getJSONArray(index).mapPoints() }

        /** Cada punto llega como `[lat, lon]` para ahorrar espacio. */
        private fun JSONArray.mapPoints(): List<Coordenada> =
            List(length()) { index ->
                val punto = getJSONArray(index)
                Coordenada(punto.getDouble(0), punto.getDouble(1))
            }
    }
}
