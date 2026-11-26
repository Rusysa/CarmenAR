package mx.unacar.carmenaar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.ar.core.Config
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.rememberARCameraNode
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import kotlin.math.abs
import kotlin.math.roundToInt
import mx.unacar.carmenaar.domain.ArAlignment
import mx.unacar.carmenaar.domain.ArHeadingCalibration
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano

private val HudBackground = Color(0xFF101820)
private val ArrowColor = Color(0xFF7EE787)

/** Orientación por calles al refugio en Realidad Aumentada. */
@Composable
internal fun ArScreen(
    cercano: RefugioCercano?,
    guia: GuiaPeatonal,
    heading: Float?,
    asistenteActivado: Boolean,
    contextoAsistente: String,
    onActualizarUbicacion: () -> Unit,
    onSolicitarUbicacion: (() -> Unit)?,
    onBack: () -> Unit,
) {
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val cameraNode = rememberARCameraNode(engine)
    val arrowMaterial = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(ArrowColor)
    }
    val shaftMaterial = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(Color(0xFF25984F))
    }
    var posicionFlecha by remember { mutableStateOf<Position?>(null) }
    var giroFlecha by remember { mutableStateOf<Float?>(null) }
    // Posición en el campo visual; no requiere detectar ni fijar el suelo.
    val centroVisual = remember { floatArrayOf(0f, -0.24f, -1.65f) }
    val centroMundo = remember { FloatArray(3) }
    val rutaEnVivo = guia.ruta.takeIf { guia.enVivo }
    val rumboRuta = rutaEnVivo?.rumbo
    val rumboRutaActual by rememberUpdatedState(rumboRuta)
    val headingActual by rememberUpdatedState(heading)
    val pasoActual = if (guia.ruta != null && !guia.enVivo) {
        guia.avisoUbicacion ?: "Usa el GPS para seguir la ruta en vivo."
    } else guia.indicacionActual()
    val calibracion = remember { ArHeadingCalibration() }
    var norteAr by remember { mutableStateOf<Float?>(null) }
    var calibrarSolicitado by remember { mutableStateOf(true) }
    var tracking by remember { mutableStateOf(TrackingState.PAUSED) }
    var falloTracking by remember { mutableStateOf<TrackingFailureReason?>(null) }
    var errorSesion by remember { mutableStateOf<String?>(null) }
    var puedeCalibrar by remember { mutableStateOf(false) }

    // Control de menú compactado dentro de la vista de cámara
    var panelCompacto by remember { mutableStateOf(true) }
    var asistenteAbierto by remember { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(view) {
        val keepScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = keepScreenOn }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val panelMaxHeight = maxHeight * 0.48f
        ARSceneView(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            // CarmenApp concede cámara. ARSceneView no busca ni instala servicios en red.
            permissionHandler = null,
            arCoreAvailabilityOverlay = null,
            materialLoader = materialLoader,
            cameraNode = cameraNode,
            planeRenderer = false,
            planeFindingMode = Config.PlaneFindingMode.DISABLED,
            onSessionCreated = {
                norteAr = null
                posicionFlecha = null
                giroFlecha = null
                tracking = TrackingState.PAUSED
                falloTracking = null
                puedeCalibrar = false
                calibracion.reset()
                calibrarSolicitado = true
                errorSesion = null
            },
            onSessionResumed = { errorSesion = null },
            onSessionFailed = { error ->
                errorSesion = "No se pudo iniciar la cámara AR: ${error.message ?: error.javaClass.simpleName}. " +
                    "Se requiere un equipo compatible con Servicios de Google Play para RA ya preparados. " +
                    "El mapa y la brújula siguen disponibles sin conexión."
            },
            onTrackingFailureChanged = { falloTracking = it },
            onSessionUpdated = { _, frame ->
                tracking = frame.camera.trackingState
                val ejeZ = frame.camera.pose.zAxis
                val rumbo = headingActual?.takeIf { it.isFinite() }
                puedeCalibrar = tracking == TrackingState.TRACKING && rumbo != null &&
                    ArAlignment.canCalibrate(ejeZ[0], ejeZ[2])
                if (calibrarSolicitado) {
                    if (puedeCalibrar) {
                        calibracion.sample(
                            ArAlignment.cameraBearing(ejeZ[0], ejeZ[2]), rumbo!!, frame.timestamp,
                        )?.let { norte ->
                            norteAr = norte
                            calibrarSolicitado = false
                        }
                    } else calibracion.reset()
                }
                val norte = norteAr
                val rumboPeatonal = rumboRutaActual
                if (tracking == TrackingState.TRACKING && norte != null && !calibrarSolicitado &&
                    rumboPeatonal != null
                ) {
                    // La pose orientada al display compensa el giro físico del teléfono
                    // y mantiene el indicador dentro del encuadre también en horizontal.
                    frame.camera.displayOrientedPose.transformPoint(centroVisual, 0, centroMundo, 0)
                    posicionFlecha = Position(centroMundo[0], centroMundo[1], centroMundo[2])
                    val objetivo = ArAlignment.targetRotation(norte, rumboPeatonal)
                    val giro = giroFlecha
                    if (giro == null) giroFlecha = objetivo
                    else {
                        val delta = GeoUtils.relativeBearing(objetivo.toDouble(), giro.toDouble()).toFloat()
                        if (abs(delta) > 0.4f) giroFlecha = giro + delta * 0.22f
                    }
                } else {
                    posicionFlecha = null
                    giroFlecha = null
                }
            },
        ) {
            val posicion = posicionFlecha
            val giro = giroFlecha
            // Mantener la malla en escena incluso durante un recálculo o pausa de tracking.
            Node(
                position = posicion ?: Position(0f, 0f, 0f),
                rotation = Rotation(y = giro ?: 0f),
                isVisible = posicion != null && giro != null && rumboRuta != null &&
                    norteAr != null && !calibrarSolicitado && tracking == TrackingState.TRACKING && errorSesion == null,
            ) {
                CubeNode(
                    size = Size(0.16f, 0.095f, 0.38f),
                    position = Position(z = 0.09f),
                    materialInstance = shaftMaterial,
                )
                ConeNode(
                    radius = 0.16f,
                    height = 0.30f,
                    sideCount = 4,
                    position = Position(z = -0.245f),
                    rotation = Rotation(x = -90f),
                    materialInstance = arrowMaterial,
                )
            }
        }

        Button(
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HudBackground, contentColor = Color.White),
        ) { Text("Volver") }

        if (rumboRuta != null && heading != null && errorSesion == null) {
            FlechaRefugioOverlay(
                rumbo = rumboRuta,
                paso = pasoActual,
                heading = heading,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 88.dp, end = 12.dp)
                    .fillMaxWidth(),
            )
        }
        if (asistenteActivado) {
            OutlinedButton(
                onClick = { asistenteAbierto = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(
                        top = if (rumboRuta != null && heading != null) 86.dp else 12.dp,
                        end = 12.dp,
                    )
                    .semantics { contentDescription = "Preguntar al asistente por voz" },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ArrowColor),
            ) {
                Text("🎙")
            }
            if (asistenteAbierto) {
                GemmaAssistantScreen(
                    routeContext = contextoAsistente,
                    onBack = { asistenteAbierto = false },
                    autoListen = true,
                )
            }
        }

        // Panel inferior compactable dentro de la propia vista de cámara
        Surface(
            modifier = Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding().padding(12.dp).fillMaxWidth()
                .then(if (!panelCompacto) Modifier.heightIn(max = panelMaxHeight) else Modifier),
            shape = RoundedCornerShape(12.dp),
            color = HudBackground,
            contentColor = Color.White,
        ) {
            if (panelCompacto) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cercano?.refugio?.nombre ?: "Sin refugio cercano",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(pasoActual, style = MaterialTheme.typography.bodyMedium, color = ArrowColor)
                        if (errorSesion != null) {
                            Text(errorSesion!!, style = MaterialTheme.typography.bodySmall)
                        } else if (rumboRuta != null && tracking != TrackingState.TRACKING) {
                            Text(trackingMensaje(falloTracking), style = MaterialTheme.typography.bodySmall)
                        } else if (rumboRuta != null && (norteAr == null || calibrarSolicitado)) {
                            Text(
                                if (heading == null) "Brújula no disponible."
                                else "Mira al horizonte y mantén el teléfono quieto para activar la flecha 3D.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        rutaEnVivo?.takeUnless { it.llegada }?.let {
                            Text("${GeoUtils.formatDistance(it.metros)} por calles", style = MaterialTheme.typography.bodySmall)
                        }
                        if (guia.enVivo) guia.avisoUbicacion?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    TextButton(
                        onClick = { panelCompacto = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = ArrowColor),
                    ) {
                        Text("Opciones ▲")
                    }
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (guia.enVivo) "Orientación al refugio" else "Guía en pausa",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                        TextButton(
                            onClick = { panelCompacto = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = ArrowColor),
                        ) {
                            Text("Compactar ▼")
                        }
                    }
                    cercano?.let { Text(it.refugio.nombre, style = MaterialTheme.typography.titleMedium) }
                    Text(pasoActual, color = ArrowColor)
                    if (!guia.enVivo) {
                        TextButton(onClick = onSolicitarUbicacion ?: onActualizarUbicacion) {
                            Text(if (onSolicitarUbicacion != null) "Permisos de ubicación" else "Actualizar GPS")
                        }
                    }
                    rumboRuta?.let { Text(instruccionDeGiro(it, heading)) }
                    Text("La ruta no detecta inundaciones ni cierres. Sigue las indicaciones de Protección Civil.",
                        style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = when {
                            errorSesion != null -> errorSesion!!
                            tracking != TrackingState.TRACKING -> trackingMensaje(falloTracking)
                            norteAr != null && !calibrarSolicitado -> "Rumbo AR calibrado."
                            heading == null -> "La brújula no está disponible; comprueba los sensores del dispositivo."
                            else -> "Mantén el teléfono quieto un momento para alinear la flecha con la brújula."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = when {
                            heading == null -> "Brújula no disponible: no se puede alinear el rumbo AR."
                            norteAr == null || calibrarSolicitado -> "Apunta hacia adelante y mantén el teléfono quieto al menos 1,2 s. Evita metales."
                            else -> "Rumbo AR calibrado. Recalibra si la dirección parece desviada."
                        },
                    )
                    Button(
                        onClick = {
                            norteAr = null
                            calibracion.reset()
                            calibrarSolicitado = true
                        },
                        enabled = errorSesion == null && puedeCalibrar,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (norteAr == null) "Alinear rumbo" else "Recalibrar rumbo") }
                    Text(
                        "La flecha 3D indica el rumbo del siguiente tramo peatonal del mapa. " +
                            "La ruta no detecta inundaciones ni cierres.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.padding(bottom = 4.dp))
                }
            }
        }
    }
}

private fun trackingMensaje(motivo: TrackingFailureReason?): String = when (motivo) {
    TrackingFailureReason.INSUFFICIENT_LIGHT -> "Falta luz. Busca un lugar más iluminado."
    TrackingFailureReason.EXCESSIVE_MOTION -> "Mueve el teléfono más despacio."
    TrackingFailureReason.INSUFFICIENT_FEATURES -> "Apunta a una zona con detalles y textura para recuperar el seguimiento."
    TrackingFailureReason.BAD_STATE -> "ARCore necesita recuperar el seguimiento. Reabre la vista si persiste."
    TrackingFailureReason.CAMERA_UNAVAILABLE -> "La cámara está ocupada. Cierra otras aplicaciones que la usen."
    else -> "Mueve lentamente el teléfono con buena luz para que ARCore reconozca el entorno."
}

@Composable
private fun FlechaRefugioOverlay(
    rumbo: Double,
    paso: String,
    heading: Float?,
    modifier: Modifier = Modifier,
) {
    val relativo = remember(rumbo, heading) {
        if (heading != null && heading.isFinite()) {
            GeoUtils.relativeBearing(rumbo, heading.toDouble()).toFloat()
        } else 0f
    }
    val esDeFrente = abs(relativo) <= 15f
    val colorFlecha = if (esDeFrente) Color(0xFF00FF66) else Color(0xFFFFD700)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xEC101820),
        border = BorderStroke(1.5.dp, colorFlecha.copy(alpha = 0.8f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xFF1E293B), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(
                    modifier = Modifier
                        .size(28.dp)
                        .graphicsLayer { rotationZ = relativo },
                ) {
                    val w = size.width
                    val h = size.height
                    val path = Path().apply {
                        moveTo(w / 2f, 0f)
                        lineTo(w * 0.85f, h * 0.70f)
                        lineTo(w * 0.55f, h * 0.55f)
                        lineTo(w * 0.55f, h)
                        lineTo(w * 0.45f, h)
                        lineTo(w * 0.45f, h * 0.55f)
                        lineTo(w * 0.15f, h * 0.70f)
                        close()
                    }
                    drawPath(path, color = colorFlecha)
                }
            }

            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = paso,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = instruccionDeGiro(rumbo, heading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorFlecha,
                )
            }
        }
    }
}
