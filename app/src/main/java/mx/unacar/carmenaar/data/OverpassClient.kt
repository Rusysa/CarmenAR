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
 * Descarga vialidades, costa y cuerpos de agua desde la API Overpass de
 * OpenStreetMap y los convierte al mismo formato JSON del extracto incluido
 * en `assets/mapa_carmen.json`, para reutilizar `MapRepository.parse`.
 */
object OverpassClient {

    const val ENDPOINT = "https://overpass-api.de/api/interpreter"

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 45_000
    private const val TOTAL_TIMEOUT_MS = 55_000L
    private val CLASES_VIALIDAD = setOf("trunk", "primary", "secondary", "tertiary", "residential")

    suspend fun descargarMapa(base: MapaMeta): String {
        val bbox = "${base.minLat},${base.minLon},${base.maxLat},${base.maxLon}"
        val consulta = "[out:json][timeout:40];(" +
            "way[highway~\"^(trunk|primary|secondary|tertiary|residential)$\"]($bbox);" +
            "way[natural=coastline]($bbox);" +
            "way[natural=water]($bbox);" +
            ");out geom;"
        return convertir(post(consulta), base)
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
                    val raw = conexion.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    continuacion.resumeWith(Result.success(raw))
                } catch (error: Exception) {
                    continuacion.resumeWith(Result.failure(error))
                } finally {
                    conexion.disconnect()
                }
            })
        }
    } ?: throw SocketTimeoutException("La consulta del mapa superó el límite de 55 segundos")

    internal fun convertir(respuesta: String, base: MapaMeta): String {
        val root = JSONObject(respuesta)
        require(!root.has("remark")) { "Overpass devolvió un error o una respuesta incompleta" }
        val elementos = root.getJSONArray("elements")
        val calles = JSONArray()
        val costa = JSONArray()
        val agua = JSONArray()

        for (i in 0 until elementos.length()) {
            val way = elementos.getJSONObject(i)
            val geometria = way.optJSONArray("geometry") ?: continue
            val tags = way.optJSONObject("tags") ?: continue
            val puntos = JSONArray()
            for (j in 0 until geometria.length()) {
                val nodo = geometria.optJSONObject(j) ?: continue
                puntos.put(
                    JSONArray()
                        .put(redondear(nodo.getDouble("lat")))
                        .put(redondear(nodo.getDouble("lon"))),
                )
            }
            when {
                tags.optString("highway") in CLASES_VIALIDAD ->
                    calles.put(JSONObject().put("c", tags.getString("highway")).put("p", puntos))

                tags.optString("natural") == "coastline" -> costa.put(puntos)
                tags.optString("natural") == "water" -> agua.put(puntos)
            }
        }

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
            .toString()
    }

    private fun redondear(valor: Double): Double = Math.round(valor * 100_000.0) / 100_000.0
}

internal class ErrorHttpMapa(val codigo: Int) : IOException("El servidor respondió HTTP $codigo")
