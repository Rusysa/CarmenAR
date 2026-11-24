package mx.unacar.carmenaar.data

import android.content.Context
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Origen de los datos del mapa que se esta mostrando. */
enum class FuenteMapa { EN_LINEA, DESCARGADO, INCLUIDO }

/** Resultado de una consulta en linea; `raw` se conserva para poder guardarlo. */
class DescargaMapa(val mapa: MapaCarmen, val raw: String)

/**
 * Acceso al extracto vectorial del mapa.
 *
 * Orden de prioridad: 1) consulta en linea (Overpass / OpenStreetMap),
 * 2) copia descargada por el usuario en `filesDir`, 3) extracto incluido en el
 * APK (`assets/mapa_carmen.json`). El mapa se dibuja con Canvas, sin teselas.
 */
class MapRepository internal constructor(
    private val filesDir: File,
    private val leerAsset: () -> String,
    private val descargarMapa: suspend (MapaMeta) -> String = OverpassClient::descargarMapa,
) {
    constructor(context: Context) : this(
        context.filesDir,
        { context.assets.open(ASSET_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() } },
    )

    private val archivoDescarga: File
        get() = File(filesDir, DOWNLOAD_NAME)

    /** Carga local: copia descargada si existe y es valida; si no, la incluida. */
    fun loadLocal(): Result<Pair<MapaCarmen, FuenteMapa>> = resultadoCancelable {
        val descargado = if (archivoDescarga.exists()) {
            resultadoCancelable { parse(archivoDescarga.readText(Charsets.UTF_8)) }.getOrNull()
        } else {
            null
        }
        if (descargado != null) {
            descargado to FuenteMapa.DESCARGADO
        } else {
            parse(leerAsset()) to FuenteMapa.INCLUIDO
        }
    }

    fun load(): Result<MapaCarmen> = loadLocal().map { it.first }

    /** La red es cancelable; lectura local y conversion se ejecutan fuera de la UI. */
    suspend fun fetchOnline(): Result<DescargaMapa> = withContext(Dispatchers.IO) {
        resultadoCancelable {
            currentCoroutineContext().ensureActive()
            val base = parse(leerAsset()).meta
            val raw = descargarMapa(base)
            currentCoroutineContext().ensureActive()
            val descarga = DescargaMapa(parse(raw), raw)
            currentCoroutineContext().ensureActive()
            descarga
        }
    }

    fun guardarDescarga(raw: String) {
        val temporal = File(filesDir, "$DOWNLOAD_NAME.tmp")
        try {
            temporal.writeText(raw, Charsets.UTF_8)
            // No eliminar la copia anterior si falla la escritura o el reemplazo.
            Files.move(
                temporal.toPath(),
                archivoDescarga.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } finally {
            temporal.delete()
        }
    }

    fun borrarDescarga() {
        archivoDescarga.delete()
    }

    fun hayDescarga(): Boolean = archivoDescarga.exists()

    private inline fun <T> resultadoCancelable(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelacion: CancellationException) {
        throw cancelacion
    } catch (error: Exception) {
        Result.failure(error)
    }

    companion object {
        const val ASSET_NAME = "mapa_carmen.json"
        const val DOWNLOAD_NAME = "mapa_carmen_descargado.json"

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
                )
            }.filter { linea -> linea.puntos.zipWithNext().any { (a, b) -> a != b } }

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
                val lat = punto.getDouble(0)
                val lon = punto.getDouble(1)
                require(lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0) {
                    "El mapa contiene coordenadas inválidas"
                }
                Coordenada(lat, lon)
            }
    }
}
