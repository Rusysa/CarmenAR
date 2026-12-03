package mx.unacar.carmenaar.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import mx.unacar.carmenaar.data.OPENROUTER_API_KEY
import mx.unacar.carmenaar.data.OPENROUTER_FREE_ROUTER
import mx.unacar.carmenaar.data.OPENROUTER_FREE_ROUTER_LABEL
import mx.unacar.carmenaar.data.OpenRouterModelOption
import mx.unacar.carmenaar.data.GemmaRouteAssistant
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.ScreenHeader
import mx.unacar.carmenaar.ui.theme.CarmenTextDim
import java.util.Locale

/**
 * Chat del asistente de ruta. Escucha la pregunta con `SpeechRecognizer` (es-MX, en el
 * dispositivo si se puede), la envía a OpenRouter junto con [routeContext] y lee la respuesta
 * con `TextToSpeech`. Nunca envía coordenadas.
 *
 * @param routeContext resumen textual de la ruta actual (refugio, indicación, distancia).
 * @param autoListen empieza a escuchar al abrirse (se usa desde la vista AR).
 */
@Composable
internal fun GemmaAssistantScreen(
    routeContext: String,
    onBack: () -> Unit,
    autoListen: Boolean = false,
) {
    val context = LocalContext.current
    val modelPreferences = remember(context) {
        context.getSharedPreferences("gemma_assistant_settings", 0)
    }
    // Fase de pruebas: la clave de OpenRouter viene integrada en la compilación.
    val apiKey = OPENROUTER_API_KEY
    var selectedModelId by remember(modelPreferences) {
        mutableStateOf(
            modelPreferences.getString(PREF_MODELO, OPENROUTER_FREE_ROUTER) ?: OPENROUTER_FREE_ROUTER,
        )
    }
    var modelMenuOpen by remember { mutableStateOf(false) }
    var freeModels by remember { mutableStateOf<List<OpenRouterModelOption>>(emptyList()) }
    var loadingModels by remember { mutableStateOf(false) }
    var autoListenStarted by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var voiceNotice by remember { mutableStateOf("Preparando voz en español…") }
    val scope = rememberCoroutineScope()
    val modelOptions = listOf(OpenRouterModelOption(OPENROUTER_FREE_ROUTER, OPENROUTER_FREE_ROUTER_LABEL)) +
        freeModels

    fun refreshOpenRouterModels() {
        if (apiKey.isBlank() || loadingModels) return
        loadingModels = true
        scope.launch {
            runCatching { GemmaRouteAssistant.loadOpenRouterFreeModels(apiKey) }
                .onSuccess { models ->
                    freeModels = models
                    if (selectedModelId != OPENROUTER_FREE_ROUTER &&
                        models.none { it.id == selectedModelId }
                    ) {
                        selectedModelId = OPENROUTER_FREE_ROUTER
                        modelPreferences.edit().putString(PREF_MODELO, selectedModelId).apply()
                    }
                    status = "${models.size} modelos gratuitos de OpenRouter disponibles."
                }
                .onFailure { status = it.message ?: "No se pudieron cargar los modelos gratuitos." }
            loadingModels = false
        }
    }

    LaunchedEffect(apiKey) {
        if (apiKey.isNotBlank() && freeModels.isEmpty()) {
            refreshOpenRouterModels()
        }
    }

    DisposableEffect(context) {
        var active = true
        val recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        if (recognizerAvailable) {
            recognizer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (active) status = "Te escucho…"
                }
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    if (active) listening = false
                }
                override fun onError(error: Int) {
                    if (!active) return
                    listening = false
                    status = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No entendí. Puedes intentarlo otra vez o escribir."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta permiso para usar el micrófono."
                        else -> "No se pudo reconocer la voz. Intenta de nuevo o escribe tu pregunta."
                    }
                }
                override fun onResults(results: Bundle?) {
                    if (!active) return
                    listening = false
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!text.isNullOrBlank()) {
                        question = text
                        status = "Pregunta reconocida."
                    } else {
                        status = "No entendí. Puedes intentarlo otra vez o escribir."
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }

        tts = TextToSpeech(context) { result ->
            if (!active) return@TextToSpeech
            val engine = tts
            if (result != TextToSpeech.SUCCESS || engine == null) {
                voiceNotice = "La voz no está disponible; puedes leer las respuestas."
                return@TextToSpeech
            }
            val voices = engine.voices.orEmpty()
            val spanishVoice = voices.firstOrNull {
                it.locale.language == "es" && it.locale.country.equals("MX", ignoreCase = true) &&
                    !it.isNetworkConnectionRequired
            } ?: voices.firstOrNull {
                it.locale.language == "es" && isLatinAmerican(it.locale) &&
                    !it.isNetworkConnectionRequired
            } ?: voices.firstOrNull {
                it.locale.language == "es" && it.locale.country.equals("MX", ignoreCase = true)
            } ?: voices.firstOrNull { it.locale.language == "es" }

            if (spanishVoice != null) {
                engine.voice = spanishVoice
                engine.language = spanishVoice.locale
                ttsReady = true
                voiceNotice = when {
                    spanishVoice.locale.country.equals("MX", ignoreCase = true) ->
                        "Voz en español de México lista."
                    isLatinAmerican(spanishVoice.locale) -> "Voz en español latino lista."
                    else -> "No hay voz latina instalada; se usa otra voz en español."
                }
            } else {
                voiceNotice = "Instala una voz española en los ajustes de texto a voz del teléfono."
            }
        }

        onDispose {
            active = false
            recognizer?.destroy()
            recognizer = null
            tts?.stop()
            tts?.shutdown()
            tts = null
        }
    }

    val askMic = {
        val speechRecognizer = recognizer
        if (speechRecognizer == null) {
            status = "El teléfono no tiene reconocimiento de voz disponible; escribe tu pregunta."
        } else {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-MX")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            listening = true
            status = "Solicitando reconocimiento en español de México…"
            runCatching { speechRecognizer.startListening(intent) }
                .onFailure {
                    listening = false
                    status = "No se pudo iniciar el micrófono. Puedes escribir tu pregunta."
                }
        }
    }
    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) askMic() else status = "Sin permiso de micrófono puedes escribir tu pregunta."
    }
    LaunchedEffect(autoListen, apiKey.isNotBlank()) {
        if (autoListen && apiKey.isNotBlank() && !autoListenStarted) {
            autoListenStarted = true
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            ) askMic() else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Dialog(onDismissRequest = onBack) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(max = 680.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Asistente de ruta", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onBack) { Text("Cerrar") }
        }
        Text(
            "El asistente explica la indicación calculada por el mapa. Requiere Internet; la ruta local sigue disponible sin conexión.",
            style = MaterialTheme.typography.bodyMedium,
            color = CarmenTextDim,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Modelo · OpenRouter", style = MaterialTheme.typography.labelLarge)
            val selectedModel = modelOptions.firstOrNull { it.id == selectedModelId }
                ?: modelOptions.first()
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { modelMenuOpen = true }) { Text(selectedModel.label) }
                TextButton(onClick = { refreshOpenRouterModels() }, enabled = !loadingModels) {
                    Text(if (loadingModels) "Cargando…" else "Actualizar lista")
                }
            }
            DropdownMenu(
                expanded = modelMenuOpen,
                onDismissRequest = { modelMenuOpen = false },
            ) {
                modelOptions.forEach { model ->
                    DropdownMenuItem(
                        text = { Text(model.label) },
                        onClick = {
                            selectedModelId = model.id
                            modelPreferences.edit().putString(PREF_MODELO, model.id).apply()
                            modelMenuOpen = false
                            status = "Modelo seleccionado: ${model.label}."
                        },
                    )
                }
            }
            Text(
                "La lista se obtiene del catálogo de OpenRouter y muestra modelos de chat con precio de entrada $0. También puedes usar su router gratuito automático.",
                style = MaterialTheme.typography.bodySmall,
                color = CarmenTextDim,
            )
            if (apiKey.isBlank()) {
                Text(
                    "Esta compilación no incluye la clave de OpenRouter. Agrega OPENROUTER_API_KEY en local.properties y vuelve a compilar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        CarmenCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Indicación disponible", style = MaterialTheme.typography.titleMedium)
                Text(routeContext, style = MaterialTheme.typography.bodyMedium)
            }
        }

        OutlinedTextField(
            value = question,
            onValueChange = { question = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Pregunta sobre el siguiente paso") },
            placeholder = { Text("Por ejemplo: ¿qué sigue?") },
            enabled = !busy && !listening,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    ) askMic() else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                },
                enabled = !busy && !listening,
                modifier = Modifier.weight(1f),
            ) { Text(if (listening) "Escuchando…" else "Hablar") }
            Button(
                onClick = {
                    val prompt = question.trim()
                    if (prompt.isNotEmpty() && apiKey.isNotBlank() && !busy) {
                        busy = true
                        status = "Consultando el modelo…"
                        scope.launch {
                            runCatching {
                                GemmaRouteAssistant.ask(selectedModelId, prompt, routeContext, apiKey)
                            }
                                .onSuccess { text ->
                                    answer = text
                                    status = "Respuesta recibida."
                                    if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gemma-route-answer")
                                }
                                .onFailure { error ->
                                    val detail = error.message
                                        ?.take(220)
                                        ?.takeIf(String::isNotBlank)
                                        ?: "No se pudo contactar al modelo. Revisa la conexión a Internet."
                                    status = if (
                                        detail.contains("404") || detail.contains("not found", ignoreCase = true) ||
                                        detail.contains("model", ignoreCase = true)
                                    ) "$detail Actualiza la lista gratuita o elige otro modelo."
                                    else detail
                                }
                            busy = false
                        }
                    }
                },
                enabled = !busy && !listening && question.isNotBlank() && apiKey.isNotBlank(),
                modifier = Modifier.weight(1f),
            ) {
                if (busy) CircularProgressIndicator()
                else Text("Preguntar")
            }
        }

        if (answer.isNotBlank()) {
            CarmenCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Respuesta", style = MaterialTheme.typography.titleMedium)
                    Text(answer)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                if (ttsReady) tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "gemma-route-answer")
                                else status = "No hay una voz española instalada; puedes leer la respuesta."
                            },
                        ) { Text("Reproducir voz") }
                        TextButton(onClick = { tts?.stop() }) { Text("Detener") }
                    }
                }
            }
        }
        Text(voiceNotice, style = MaterialTheme.typography.bodySmall, color = CarmenTextDim)
        if (status.isNotBlank()) {
            Text(status, style = MaterialTheme.typography.bodySmall, color = CarmenTextDim)
        }
        Text(
            "El reconocimiento puede usar el servicio de voz del teléfono. La pregunta y el contexto se envían a OpenRouter; no se envían coordenadas GPS. Modelos gratis tienen cupos/límites variables y los proveedores pueden tratar prompts según sus políticas: evita datos personales.",
            style = MaterialTheme.typography.bodySmall,
            color = CarmenTextDim,
        )
            }
        }
    }
}

/** Prefiere voces de Latinoamérica para que la respuesta suene más cercana. */
private fun isLatinAmerican(locale: Locale): Boolean =
    locale.country.uppercase(Locale.ROOT) in setOf(
        "MX", "AR", "BO", "BR", "BZ", "CL", "CO", "CR", "CU", "DO", "EC",
        "GT", "HN", "NI", "PA", "PE", "PR", "PY", "SV", "UY", "VE", "419",
    )

/** Se conserva la clave usada antes para OpenRouter, así se respeta el modelo ya elegido. */
private const val PREF_MODELO = "model_id_openrouter"
