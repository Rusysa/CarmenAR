package mx.unacar.carmenaar.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class OpenRouterModelOption(val id: String, val label: String)

internal val GEMMA_API_MODELS = listOf(
    OpenRouterModelOption("gemma-4-31b-it", "Gemma 4 · 31B"),
    OpenRouterModelOption("gemma-4-26b-a4b-it", "Gemma 4 · 26B A4B"),
)
internal const val OPENROUTER_FREE_ROUTER = "openrouter/free"
internal const val OPENROUTER_FREE_ROUTER_LABEL = "OpenRouter · Router gratuito (automático)"

/** Clave proporcionada por la persona y protegida con una clave no exportable de Android Keystore. */
internal class GemmaApiKeyStore(context: Context, provider: String = "google") {
    private val preferences = context.applicationContext
        .getSharedPreferences(
            if (provider == "google") "gemma_assistant_secret" else "assistant_secret_$provider",
            Context.MODE_PRIVATE,
        )
    private val keyAlias = if (provider == "google") {
        "carmenar_gemma_api_key"
    } else {
        "carmenar_${provider}_api_key"
    }

    fun read(): String? = runCatching {
        val iv = preferences.getString(KEY_IV, null)?.let { Base64.decode(it, Base64.NO_WRAP) }
            ?: return null
        val encrypted = preferences.getString(KEY_VALUE, null)?.let { Base64.decode(it, Base64.NO_WRAP) }
            ?: return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        cipher.doFinal(encrypted).toString(Charsets.UTF_8).takeIf(String::isNotBlank)
    }.getOrNull()

    fun save(apiKey: String) {
        require(apiKey.isNotBlank())
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(apiKey.trim().toByteArray(Charsets.UTF_8))
        preferences.edit()
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(KEY_VALUE, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }

    fun clear() {
        preferences.edit().remove(KEY_IV).remove(KEY_VALUE).apply()
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(
                    keyAlias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_IV = "iv"
        const val KEY_VALUE = "encrypted_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

/** Llamada corta a Gemma: el contexto se limita a la indicación local de la ruta. */
internal object GemmaRouteAssistant {
    suspend fun loadOpenRouterFreeModels(apiKey: String): List<OpenRouterModelOption> =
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

    suspend fun ask(
        provider: String,
        apiKey: String,
        modelId: String,
        question: String,
        routeContext: String,
    ): String =
        withContext(Dispatchers.IO) {
            require(
                if (provider == "openrouter") {
                    modelId == OPENROUTER_FREE_ROUTER || modelId.endsWith(":free")
                } else {
                    GEMMA_API_MODELS.any { it.id == modelId }
                },
            ) { "Selecciona un modelo disponible para el proveedor." }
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
            val connection: HttpURLConnection
            val body: JSONObject
            if (provider == "openrouter") {
                connection = URL("https://openrouter.ai/api/v1/chat/completions")
                    .openConnection() as HttpURLConnection
                body = JSONObject()
                    .put("model", modelId)
                    .put(
                        "messages",
                        JSONArray().put(
                            JSONObject().put("role", "user").put("content", prompt),
                        ),
                    )
                    .put("temperature", 0.2)
                    // Free router may choose a reasoning model; its thinking tokens
                    // also count toward max_tokens, so leave room for visible text.
                    .put("max_tokens", 512)
            } else {
                connection = URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/" +
                        "$modelId:generateContent",
                ).openConnection() as HttpURLConnection
                body = JSONObject()
                    .put(
                        "contents",
                        JSONArray().put(
                            JSONObject().put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", prompt)),
                            ),
                        ),
                    )
                    .put(
                        "generationConfig",
                        JSONObject().put("temperature", 0.2).put("maxOutputTokens", 160),
                    )
            }
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 12_000
                connection.readTimeout = 20_000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (provider == "openrouter") {
                    connection.setRequestProperty("Authorization", "Bearer $apiKey")
                    connection.setRequestProperty("HTTP-Referer", "https://github.com/Rusysa/CarmenAR")
                    connection.setRequestProperty("X-Title", "CarmenAR")
                } else {
                    connection.setRequestProperty("x-goog-api-key", apiKey)
                }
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
                        message.ifBlank { "Gemma respondió con código HTTP $status." },
                    )
                }
                val root = JSONObject(response)
                val text = if (provider == "openrouter") {
                    val choices = root.optJSONArray("choices")
                    val choice = choices?.optJSONObject(0)
                    val choiceError = choice?.optJSONObject("error")
                    if (choiceError != null) {
                        throw IllegalStateException(
                            choiceError.optString("message").ifBlank {
                                "OpenRouter no pudo generar una respuesta."
                            },
                        )
                    }
                    val message = choice?.optJSONObject("message")
                    val content = message?.opt("content")
                    when (content) {
                        is String -> content
                        is JSONArray -> (0 until content.length()).mapNotNull {
                            content.optJSONObject(it)?.optString("text")
                        }.joinToString(" ")
                        else -> message?.optString("refusal").orEmpty()
                    }
                        .ifBlank {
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
                } else {
                    val parts = root.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?: throw IllegalStateException("Gemma no devolvió una respuesta.")
                    (0 until parts.length()).mapNotNull {
                        parts.optJSONObject(it)?.optString("text")
                    }.joinToString(" ")
                }
                text
                    .trim()
                    .takeIf(String::isNotBlank)
                    ?: throw IllegalStateException("Gemma devolvió una respuesta vacía.")
            } finally {
                connection.disconnect()
            }
        }
}
