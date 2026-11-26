package mx.unacar.carmenaar.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Cliente histórico, preservado solo para las pruebas del flujo anterior.
 * Descarga vialidades, costa y cuerpos de agua desde la API Overpass de
 * OpenStreetMap y los convierte al mismo formato JSON del extracto incluido
 * en `assets/mapa_carmen.json`, para reutilizar `MapRepository.parse`.
 */
object OverpassClient {

    const val ENDPOINT = "https://overpass-api.de/api/interpreter"
    private const val ENDPOINT_ALTERNO = "https://overpass.openstreetmap.fr/api/interpreter"

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 45_000
    private const val TOTAL_TIMEOUT_MS = 55_000L
    private const val CLASES = "motorway|trunk|primary|secondary|tertiary|unclassified|residential|" +
        "living_street|service|pedestrian|footway|path|steps|track|cycleway|trunk_link|" +
        "primary_link|secondary_link|tertiary_link"
    private val clasesVialidad = CLASES.split('|').toSet()
    private val accesosRestringidos = setOf("no", "private", "customers", "permit", "use_sidepath")

    suspend fun descargarMapa(base: MapaMeta): String {
        val bbox = "${base.minLat},${base.minLon},${base.maxLat},${base.maxLon}"
        val consulta = "[out:json][timeout:40];" +
            "way[highway~\"^($CLASES)$\"]($bbox)->.roads;(" +
            ".roads;" +
            "way[natural=coastline]($bbox);" +
            "way[natural=water]($bbox);" +
            ");out geom;node(w.roads)[barrier];out body;"
        val respuesta = try {
            post(consulta)
        } catch (error: IOException) {
            if (error is ErrorHttpMapa && error.codigo !in 500..599) throw error
            post(consulta, URL(ENDPOINT_ALTERNO).openConnection() as HttpURLConnection)
        }
        return convertir(respuesta, base, exigirRed = true)
    }

    internal suspend fun post(
        consulta: String,
        conexion: HttpURLConnection = URL(ENDPOINT).openConnection() as HttpURLConnection,
        timeoutMillis: Long = TOTAL_TIMEOUT_MS,
    ): String = withTimeoutOrNull(timeoutMillis) {
        suspendCancellableCoroutine { continuacion ->
            continuacion.invokeOnCancellation {
                // disconnect tambien puede bloquear: nunca ejecutarlo en el hilo de UI.
                Dispatchers.IO.dispatch(EmptyCoroutineContext, Runnable { conexion.disconnect() })
            }
            // No es un hijo bloqueante de withContext: el timeout puede devolver el control
            // aunque DNS o una lectura de la plataforma tarden en reaccionar a disconnect.
            Dispatchers.IO.dispatch(EmptyCoroutineContext, Runnable {
                try {
                    if (!continuacion.isActive) return@Runnable
                    conexion.requestMethod = "POST"
                    conexion.connectTimeout = CONNECT_TIMEOUT_MS
                    conexion.readTimeout = READ_TIMEOUT_MS
                    conexion.doOutput = true
                    conexion.useCaches = false
                    conexion.setRequestProperty("User-Agent", "CarmenAR/1.0 (mx.unacar.carmenaar)")
                    conexion.setRequestProperty("Accept", "application/json")
                    conexion.setRequestProperty(
                        "Content-Type",
                        "application/x-www-form-urlencoded; charset=UTF-8",
                    )
                    conexion.outputStream.use {
                        it.write("data=${URLEncoder.encode(consulta, "UTF-8")}".toByteArray())
                    }
                    val codigo = conexion.responseCode
                    if (codigo != HttpURLConnection.HTTP_OK) throw ErrorHttpMapa(codigo)
                    val raw = conexion.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                        val text = StringBuilder()
                        val buffer = CharArray(8192)
                        while (true) {
                            val count = reader.read(buffer)
                            if (count < 0) break
                            if (text.length + count > 16_000_000) throw IOException("El mapa excede el tamaño permitido")
                            text.append(buffer, 0, count)
                        }
                        text.toString()
                    }
                    continuacion.resumeWith(Result.success(raw))
                } catch (error: Exception) {
                    continuacion.resumeWith(Result.failure(error))
                } finally {
                    conexion.disconnect()
                }
            })
        }
    } ?: throw SocketTimeoutException("La consulta del mapa superó el límite de 55 segundos")

    internal fun convertir(respuesta: String, base: MapaMeta, exigirRed: Boolean = false): String {
        val root = JSONObject(respuesta)
        require(!root.has("remark")) { "Overpass devolvió un error o una respuesta incompleta" }
        val elementos = root.getJSONArray("elements")
        val calles = JSONArray()
        val costa = JSONArray()
        val agua = JSONArray()
        val barreras = JSONArray()
        var tieneRed = false

        for (i in 0 until elementos.length()) {
            val way = elementos.getJSONObject(i)
            val tags = way.optJSONObject("tags") ?: continue
            if (way.optString("type") == "node") {
                val bloquea = tags.optString("foot") in accesosRestringidos ||
                    (tags.optString("foot").isBlank() &&
                        (tags.optString("access") in accesosRestringidos ||
                            tags.optString("barrier") in setOf("wall", "fence", "block", "chain", "gate", "lift_gate")))
                if (bloquea) barreras.put(way.getLong("id"))
                continue
            }
            val geometria = way.optJSONArray("geometry") ?: continue
            val puntos = JSONArray()
            for (j in 0 until geometria.length()) {
                val nodo = geometria.getJSONObject(j)
                puntos.put(
                    JSONArray()
                        .put(nodo.getDouble("lat"))
                        .put(nodo.getDouble("lon")),
                )
            }
            when {
                tags.optString("highway") in clasesVialidad -> {
                    val ids = way.optJSONArray("nodes")
                    val sentido = sentidoPeatonal(tags)
                    val calle = JSONObject().put("c", tags.getString("highway")).put("p", puntos)
                        .put("nombre", tags.optString("name")).put("pie", sentido)
                    if (ids != null && ids.length() == puntos.length()) {
                        calle.put("n", ids)
                        if (ids.length() >= 2 && sentido != 2) tieneRed = true
                    }
                    calles.put(calle)
                }

                tags.optString("natural") == "coastline" -> costa.put(puntos)
                tags.optString("natural") == "water" -> agua.put(puntos)
            }
        }

        require(!exigirRed || tieneRed) { "La descarga no incluye una red peatonal" }
        val meta = JSONObject()
            .put("fuente", "OpenStreetMap (Overpass API)")
            .put("atribucion", "\u00A9 OpenStreetMap contributors")
            .put("licencia", "ODbL 1.0 (https://www.openstreetmap.org/copyright)")
            .put("fecha", LocalDate.now().toString())
            .put("centro", JSONArray().put(base.centroLat).put(base.centroLon))
            .put(
                "bbox",
                JSONArray().put(base.minLat).put(base.minLon).put(base.maxLat).put(base.maxLon),
            )
            .put("nota", "Datos descargados en linea desde OpenStreetMap.")

        return JSONObject()
            .put("meta", meta)
            .put("calles", calles)
            .put("costa", costa)
            .put("agua", agua)
            .put("barreras", barreras)
            .toString()
    }

    private fun sentidoPeatonal(tags: JSONObject): Int {
        val pie = tags.optString("foot")
        val clase = tags.optString("highway")
        if (pie in accesosRestringidos || tags.optString("area") == "yes" ||
            tags.optString("motorroad") == "yes" || clase == "motorway" ||
            ((pie.isBlank() || pie == "unknown") &&
                (tags.optString("access") in accesosRestringidos ||
                    clase in setOf("trunk", "trunk_link", "cycleway")))
        ) return 2
        val sentido = tags.optString("oneway:foot")
        val avance = sentido != "-1" && tags.optString("foot:forward") !in accesosRestringidos
        val regreso = sentido !in setOf("yes", "1", "true") && tags.optString("foot:backward") !in accesosRestringidos
        return when {
            avance && regreso -> 0
            avance -> 1
            regreso -> -1
            else -> 2
        }
    }
}

internal class ErrorHttpMapa(val codigo: Int) : IOException("El servidor respondió HTTP $codigo")
