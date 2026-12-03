package mx.unacar.carmenaar.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * El mapa y la topología peatonal se leen únicamente del APK (`assets/mapa_carmen.json`).
 * No hay descarga, caché ni base de datos: el archivo se lee entero una vez por sesión.
 */
class MapRepository(private val context: Context) {
    /**
     * Lee y valida el mapa en un hilo de E/S. Devuelve un fallo (en lugar de lanzar) si el
     * archivo está dañado o no trae red peatonal, para que la UI muestre un aviso.
     * La cancelación de la corrutina sí se propaga.
     */
    suspend fun load(): Result<MapaCarmen> = withContext(Dispatchers.IO) {
        try {
            val mapa = context.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { parse(it.readText()) }
            require(mapa.calles.any { it.nodos.isNotEmpty() && it.sentidoPeatonal in -1..1 }) {
                "El mapa incluido no tiene red peatonal"
            }
            Result.success(mapa)
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    companion object {
        const val ASSET_NAME = "mapa_carmen.json"

        /**
         * Convierte el JSON compacto del extracto en [MapaCarmen] usando `org.json` (incluido en
         * Android). Comprueba límites, centro y coordenadas, y que cada vía tenga tantos ids de
         * nodo como puntos. Descarta las vías cuyos puntos son todos iguales.
         *
         * @throws IllegalArgumentException si el archivo no es un mapa válido.
         */
        fun parse(raw: String): MapaCarmen {
            val root = JSONObject(raw)
            val metaJson = root.getJSONObject("meta")
            val bbox = metaJson.getJSONArray("bbox")
            require(bbox.length() == 4) { "El mapa no contiene un bbox valido" }
            val centro = metaJson.getJSONArray("centro")
            require(centro.length() == 2) { "El mapa no contiene un centro válido" }

            val meta = MapaMeta(
                fuente = metaJson.optString("fuente", "OpenStreetMap"),
                atribucion = metaJson.optString(
                    "atribucion",
                    "\u00A9 OpenStreetMap contributors",
                ),
                licencia = metaJson.optString("licencia"),
                fecha = metaJson.optString("fecha"),
                centroLat = centro.getDouble(0),
                centroLon = centro.getDouble(1),
                minLat = bbox.getDouble(0),
                minLon = bbox.getDouble(1),
                maxLat = bbox.getDouble(2),
                maxLon = bbox.getDouble(3),
                nota = metaJson.optString("nota"),
            )

            require(meta.minLat.isFinite() && meta.maxLat.isFinite() &&
                meta.minLat in -90.0..90.0 && meta.maxLat in -90.0..90.0 &&
                meta.minLat < meta.maxLat &&
                meta.minLon.isFinite() && meta.maxLon.isFinite() &&
                meta.minLon in -180.0..180.0 && meta.maxLon in -180.0..180.0 &&
                meta.minLon < meta.maxLon
            ) { "Los límites del mapa son inválidos o no tienen superficie" }
            require(meta.centroLat.isFinite() && meta.centroLon.isFinite() &&
                meta.centroLat in meta.minLat..meta.maxLat && meta.centroLon in meta.minLon..meta.maxLon
            ) { "El centro del mapa está fuera de sus límites" }

            val callesJson = requireNotNull(root.optJSONArray("calles")) {
                "El mapa no contiene el arreglo de vialidades"
            }
            val calles = callesJson.mapObjects { obj ->
                LineaMapa(
                    tipo = obj.optString("c", "residential"),
                    puntos = obj.getJSONArray("p").mapPoints(),
                    nodos = obj.optJSONArray("n")?.let { ids ->
                        List(ids.length()) { ids.getLong(it) }
                    }.orEmpty(),
                    nombre = obj.optString("nombre"),
                    sentidoPeatonal = obj.optInt("pie"),
                )
            }.filter { linea -> linea.puntos.zipWithNext().any { (a, b) -> a != b } }

            val costa = root.optJSONArray("costa")?.mapLines().orEmpty()
                .filter { it.size >= 2 }
            val agua = root.optJSONArray("agua")?.mapLines().orEmpty()
                .filter { it.size >= 3 }

            require(calles.isNotEmpty()) { "El mapa no contiene vialidades" }

            require(calles.all { it.nodos.isEmpty() || it.nodos.size == it.puntos.size }) {
                "La topología vial no coincide con la geometría"
            }
            val barreras = root.optJSONArray("barreras")?.let { ids ->
                List(ids.length()) { ids.getLong(it) }.toSet()
            }.orEmpty()
            return MapaCarmen(meta, calles, costa, agua, barreras)
        }

        private inline fun <T> JSONArray.mapObjects(block: (JSONObject) -> T): List<T> =
            List(length()) { index -> block(getJSONObject(index)) }

        private fun JSONArray.mapLines(): List<List<Coordenada>> =
            List(length()) { index -> getJSONArray(index).mapPoints() }

        /** Cada punto llega como `[lat, lon]` para ahorrar espacio. */
        private fun JSONArray.mapPoints(): List<Coordenada> =
            List(length()) { index ->
                val punto = getJSONArray(index)
                val lat = punto.getDouble(0)
                val lon = punto.getDouble(1)
                require(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) {
                    "El mapa contiene coordenadas inválidas"
                }
                Coordenada(lat, lon)
            }
    }
}
