package mx.unacar.carmenaar.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.unacar.carmenaar.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class OpenRouterModelOption(val id: String, val label: String)

internal const val OPENROUTER_FREE_ROUTER = "openrouter/free"
internal const val OPENROUTER_FREE_ROUTER_LABEL = "OpenRouter · Router gratuito (automático)"

/**
 * Clave de OpenRouter integrada en el APK para la fase de pruebas. Proviene de
 * local.properties en tiempo de compilación; no se guarda en el repositorio.
 */
internal val OPENROUTER_API_KEY: String get() = BuildConfig.OPENROUTER_API_KEY

/** Asistente de ruta vía OpenRouter: el contexto se limita a la indicación local de la ruta. */
internal object GemmaRouteAssistant {
    /**
     * Lista los modelos de chat gratuitos (`:free`, precio 0 y salida de texto) que OpenRouter
     * publica en ese momento, ordenados por nombre. El catálogo cambia sin aviso.
     */
    suspend fun loadOpenRouterFreeModels(apiKey: String = OPENROUTER_API_KEY): List<OpenRouterModelOption> =
        withContext(Dispatchers.IO) {
            val connection = URL(
                "https://openrouter.ai/api/v1/models?max_price=0" +
                    "&endpoints=%2Fapi%2Fv1%2Fchat%2Fcompletions",
            ).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 10_000
                connection.readTimeout = 15_000
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("Authorization", "Bearer $apiKey")
                val status = connection.responseCode
                val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    throw IllegalStateException("OpenRouter no pudo cargar modelos (HTTP $status).")
                }
                val data = JSONObject(response).optJSONArray("data") ?: JSONArray()
                val models = (0 until data.length()).mapNotNull { index ->
                    val model = data.optJSONObject(index) ?: return@mapNotNull null
                    val id = model.optString("id")
                    val price = model.optJSONObject("pricing")?.optString("prompt")
                        ?.toDoubleOrNull()
                    val output = model.optJSONObject("architecture")
                        ?.optJSONArray("output_modalities")
                    val textOutput = output != null && (0 until output.length()).any {
                        output.optString(it) == "text"
                    }
                    if (id.endsWith(":free") && price == 0.0 && textOutput) {
                        OpenRouterModelOption(id, model.optString("name", id))
                    } else null
                }.distinctBy { it.id }.sortedBy { it.label.lowercase() }
                if (models.isEmpty()) throw IllegalStateException("OpenRouter no publicó modelos gratuitos de chat.")
                models
            } finally {
                connection.disconnect()
            }
        }

    /**
     * Envía la pregunta y el contexto de la ruta a `chat/completions` y devuelve el texto de la
     * respuesta. El prompt prohíbe inventar calles o cambiar la ruta y pide máximo dos frases.
     *
     * @param modelId `openrouter/free` o un modelo terminado en `:free`.
     * @param routeContext resumen de la ruta ya calculada en el teléfono; no incluye coordenadas.
     * @throws IllegalStateException si OpenRouter responde con error o sin texto.
     */
    suspend fun ask(
        modelId: String,
        question: String,
        routeContext: String,
        apiKey: String = OPENROUTER_API_KEY,
    ): String =
        withContext(Dispatchers.IO) {
            require(apiKey.isNotBlank()) {
                "Esta compilación no incluye la clave de OpenRouter (OPENROUTER_API_KEY en local.properties)."
            }
            require(modelId == OPENROUTER_FREE_ROUTER || modelId.endsWith(":free")) {
                "Selecciona un modelo gratuito de OpenRouter."
            }
            val prompt = """
                Eres el asistente de orientación peatonal de CarmenAR para Ciudad del Carmen.
                Contesta en español mexicano, con una respuesta oral breve (máximo dos frases).
                Usa exclusivamente la pregunta y los datos de ruta proporcionados.
                No inventes calles, distancias, refugios, cierres ni condiciones de seguridad.
                No cambies ni calcules rutas: la ruta ya la calculó la aplicación.
                Si falta información, dilo claramente. Recuerda que CarmenAR no confirma que
                un refugio esté abierto ni detecta inundaciones.

                DATOS DE LA RUTA:
                $routeContext

                PREGUNTA:
                $question
            """.trimIndent()
            val connection = URL("https://openrouter.ai/api/v1/chat/completions")
                .openConnection() as HttpURLConnection
            val body = JSONObject()
                .put("model", modelId)
                .put(
                    "messages",
                    JSONArray().put(
                        JSONObject().put("role", "user").put("content", prompt),
                    ),
                )
                .put("temperature", 0.2)
                // El router gratuito puede elegir un modelo de razonamiento; sus tokens de
                // pensamiento también cuentan en max_tokens, así que se deja margen.
                .put("max_tokens", 512)
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 12_000
                connection.readTimeout = 20_000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setRequestProperty("Authorization", "Bearer $apiKey")
                connection.setRequestProperty("HTTP-Referer", "https://github.com/Rusysa/CarmenAR")
                connection.setRequestProperty("X-Title", "CarmenAR")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()
                if (status !in 200..299) {
                    val message = runCatching {
                        val error = JSONObject(response).opt("error")
                        if (error is JSONObject) error.optString("message")
                        else error?.toString().orEmpty()
                    }.getOrNull().orEmpty()
                    throw IllegalStateException(
                        message.ifBlank { "OpenRouter respondió con código HTTP $status." },
                    )
                }
                val root = JSONObject(response)
                val choice = root.optJSONArray("choices")?.optJSONObject(0)
                val choiceError = choice?.optJSONObject("error")
                if (choiceError != null) {
                    throw IllegalStateException(
                        choiceError.optString("message").ifBlank {
                            "OpenRouter no pudo generar una respuesta."
                        },
                    )
                }
                val message = choice?.optJSONObject("message")
                val text = when (val content = message?.opt("content")) {
                    is String -> content
                    is JSONArray -> (0 until content.length()).mapNotNull {
                        content.optJSONObject(it)?.optString("text")
                    }.joinToString(" ")
                    else -> message?.optString("refusal").orEmpty()
                }.ifBlank {
                    val finishReason = choice?.optString("finish_reason").orEmpty()
                    if (finishReason == "length") {
                        throw IllegalStateException(
                            "OpenRouter agotó el límite de tokens antes de generar texto visible. " +
                                "Prueba otro modelo gratuito o vuelve a intentarlo.",
                        )
                    }
                    val apiError = root.optJSONObject("error")
                    throw IllegalStateException(
                        apiError?.optString("message")
                            ?.takeIf(String::isNotBlank)
                            ?: "OpenRouter respondió sin texto (motivo: ${finishReason.ifBlank { "no indicado" }}).",
                    )
                }
                text
                    .trim()
                    .takeIf(String::isNotBlank)
                    ?: throw IllegalStateException("El modelo devolvió una respuesta vacía.")
            } finally {
                connection.disconnect()
            }
        }
}
