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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Plane
import com.google.ar.core.Pose
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.rememberARCameraNode
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import kotlin.math.abs
import kotlin.math.roundToInt
import mx.unacar.carmenaar.domain.ArAlignment
import mx.unacar.carmenaar.domain.ArHeadingCalibration
import mx.unacar.carmenaar.domain.ArSignLayout
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano

private val HudBackground = Color(0xFF101820)
private val ArrowColor = Color(0xFF7EE787)
private val ReferenceColor = Color(0xFF8FE8FF)

/** Orientación al refugio y cotas relativas al suelo en Realidad Aumentada. */
@Composable
fun ArScreen(
    cercano: RefugioCercano?,
    heading: Float?,
    origenEsReal: Boolean,
    onBack: () -> Unit,
) {
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val cameraNode = rememberARCameraNode(engine)
    val referenceMaterial = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(ReferenceColor)
    }
    val arrowMaterial = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(ArrowColor)
    }
    var anchor by remember { mutableStateOf<Anchor?>(null) }
    val calibracion = remember { ArHeadingCalibration() }
    var norteAr by remember { mutableStateOf<Float?>(null) }
    var calibrarSolicitado by remember { mutableStateOf(true) }
    var colocarSolicitado by remember { mutableStateOf(false) }
    var autoColocado by remember { mutableStateOf(false) }
    var sueloEnMira by remember { mutableStateOf(false) }
    var tracking by remember { mutableStateOf(TrackingState.PAUSED) }
    var trackingAncla by remember { mutableStateOf(TrackingState.PAUSED) }
    var falloTracking by remember { mutableStateOf<TrackingFailureReason?>(null) }
    var errorSesion by remember { mutableStateOf<String?>(null) }
    var puedeCalibrar by remember { mutableStateOf(false) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    // Control de menú compactado dentro de la vista de cámara
    var panelCompacto by remember { mutableStateOf(true) }

    val view = LocalView.current
    DisposableEffect(view) {
        val keepScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = keepScreenOn }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val panelMaxHeight = maxHeight * 0.48f
        ARSceneView(
            modifier = Modifier.fillMaxSize().onSizeChanged { viewSize = it },
            engine = engine,
            materialLoader = materialLoader,
            cameraNode = cameraNode,
            planeRenderer = anchor == null,
            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL,
            onSessionCreated = {
                anchor = null
                norteAr = null
                tracking = TrackingState.PAUSED
                trackingAncla = TrackingState.PAUSED
                falloTracking = null
                puedeCalibrar = false
                sueloEnMira = false
                autoColocado = false
                calibracion.reset()
                calibrarSolicitado = true
                colocarSolicitado = false
                errorSesion = null
            },
            onSessionResumed = { errorSesion = null },
            onSessionFailed = { error ->
                colocarSolicitado = false
                errorSesion = "No se pudo iniciar la cámara AR: ${error.message ?: error.javaClass.simpleName}. " +
                    "Comprueba el permiso de cámara y actualiza Servicios de Google Play para RA."
            },
            onTrackingFailureChanged = { falloTracking = it },
            onSessionUpdated = { session, frame ->
                tracking = frame.camera.trackingState
                trackingAncla = anchor?.trackingState ?: TrackingState.PAUSED
                val ejeZ = frame.camera.pose.zAxis
                val rumbo = heading?.takeIf { it.isFinite() }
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
                if (anchor == null && tracking == TrackingState.TRACKING) {
                    val hit = if (viewSize.width > 0 && viewSize.height > 0) {
                        frame.hitTest(viewSize.width / 2f, viewSize.height / 2f).firstOrNull { result ->
                            val plano = result.trackable
                            plano is Plane && plano.trackingState == TrackingState.TRACKING &&
                                plano.type == Plane.Type.HORIZONTAL_UPWARD_FACING &&
                                plano.isPoseInPolygon(result.hitPose)
                        }
                    } else null
                    sueloEnMira = hit != null
                    if (colocarSolicitado || (!autoColocado && hit != null)) {
                        colocarSolicitado = false
                        autoColocado = true
                        runCatching {
                            hit?.hitPose?.let { session.createAnchor(Pose.makeTranslation(it.translation)) }
                        }.onSuccess { anchor = it }
                            .onFailure { errorSesion = "No se pudo fijar el suelo: ${it.message}" }
                    }
                } else {
                    sueloEnMira = false
                    colocarSolicitado = false
                }
            },
        ) {
            anchor?.let { ancla ->
                key(ancla) {
                    AnchorNode(anchor = ancla) {
                        if (tracking == TrackingState.TRACKING && trackingAncla == TrackingState.TRACKING &&
                            errorSesion == null
                        ) {
                            TubeNode(
                                points = ArSignLayout.referenceStem.map { it.toPosition() },
                                radius = ArSignLayout.REFERENCE_RADIUS_METERS,
                                materialInstance = referenceMaterial,
                            )
                            ArSignLayout.referenceTicks.forEach { tick ->
                                TubeNode(
                                    points = tick.map { it.toPosition() },
                                    radius = ArSignLayout.REFERENCE_RADIUS_METERS,
                                    materialInstance = referenceMaterial,
                                )
                            }
                            val norte = norteAr
                            if (cercano != null && norte != null && !calibrarSolicitado) {
                                Node(rotation = Rotation(y = ArAlignment.targetRotation(norte, cercano.rumboGrados))) {
                                    ArSignLayout.arrowPaths.forEach { path ->
                                        TubeNode(
                                            points = path.map { it.toPosition() },
                                            radius = ArSignLayout.ARROW_RADIUS_METERS,
                                            materialInstance = arrowMaterial,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (anchor == null && errorSesion == null) {
            Box(
                modifier = Modifier.align(Alignment.Center)
                    .background(HudBackground, RoundedCornerShape(4.dp))
                    .padding(4.dp)
                    .semantics { contentDescription = if (sueloEnMira) "Suelo detectado en la mira" else "Mira de selección del suelo" },
            ) {
                Text("+", color = if (sueloEnMira) ArrowColor else Color.White,
                    style = MaterialTheme.typography.titleLarge)
            }
        }

        Button(
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HudBackground, contentColor = Color.White),
        ) { Text("Volver") }

        if (cercano != null && errorSesion == null) {
            FlechaRefugioOverlay(
                cercano = cercano,
                heading = heading,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 88.dp, end = 12.dp)
                    .fillMaxWidth(),
            )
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
                        if (cercano != null) {
                            Text(
                                text = "${GeoUtils.formatDistance(cercano.distanciaM)} · ${instruccionDeGiro(cercano.rumboGrados, heading)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ArrowColor,
                            )
                        }
                    }
                    TextButton(
                        onClick = { panelCompacto = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = ReferenceColor),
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
                            text = if (origenEsReal) "Orientación al refugio" else "Demostración · ubicación simulada",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                        TextButton(
                            onClick = { panelCompacto = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = ReferenceColor),
                        ) {
                            Text("Compactar ▼")
                        }
                    }
                    if (cercano != null) {
                        Text(cercano.refugio.nombre, style = MaterialTheme.typography.titleMedium)
                        Text("Distancia en línea recta: ${GeoUtils.formatDistance(cercano.distanciaM)}", color = ArrowColor)
                        Text(
                            "Rumbo al refugio: ${GeoUtils.compassName(cercano.rumboGrados)} " +
                                "(${cercano.rumboGrados.roundToInt() % 360}°)",
                        )
                        Text(instruccionDeGiro(cercano.rumboGrados, heading))
                        Text("La flecha indica dirección, no una ruta transitable. Sigue las indicaciones de Protección Civil.",
                            style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Sin refugio disponible. Activa la ubicación para calcular distancia y rumbo.")
                    }
                    Text(
                        text = when {
                            errorSesion != null -> errorSesion!!
                            tracking != TrackingState.TRACKING -> trackingMensaje(falloTracking)
                            anchor != null && trackingAncla == TrackingState.STOPPED -> "Se perdió el ancla. Pulsa Reubicar suelo."
                            anchor != null && trackingAncla != TrackingState.TRACKING -> "Recuperando el seguimiento del suelo. Muévete despacio con buena luz."
                            anchor != null -> "Suelo fijado."
                            sueloEnMira -> "Suelo detectado. Comprueba que sea el piso y pulsa Fijar suelo."
                            else -> "Apunta la mira al piso, no a una mesa. Muévete lentamente con buena luz hasta detectar el suelo."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = {
                            if (anchor == null) colocarSolicitado = true else {
                                anchor = null
                                sueloEnMira = false
                                colocarSolicitado = false
                            }
                        },
                        enabled = errorSesion == null && (anchor != null || sueloEnMira),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (anchor == null) "Fijar suelo" else "Reubicar suelo") }
                    Text(
                        text = when {
                            heading == null -> "Brújula no disponible: no se puede calibrar el rumbo AR."
                            norteAr == null || calibrarSolicitado -> "Para calibrar, mira al horizonte y mantén el teléfono quieto al menos 1,2 s. Evita metales."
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
                    ) { Text("Recalibrar rumbo") }
                    Text(
                        "Cotas de referencia (líneas celestes): 0, 0,5 y 1 m respecto al suelo elegido, " +
                            "de abajo hacia arriba. No representan agua ni una predicción de inundación.",
                        color = ReferenceColor,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Cada flecha mide 25 cm; la regla mide 1 m. La geometría no crece con la distancia al refugio. " +
                            "Desliza este panel para consultar todo el contenido.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.padding(bottom = 4.dp))
                }
            }
        }
    }
}

private fun ArSignLayout.Point.toPosition() = Position(x, y, z)

private fun trackingMensaje(motivo: TrackingFailureReason?): String = when (motivo) {
    TrackingFailureReason.INSUFFICIENT_LIGHT -> "Falta luz. Busca un lugar más iluminado."
    TrackingFailureReason.EXCESSIVE_MOTION -> "Mueve el teléfono más despacio."
    TrackingFailureReason.INSUFFICIENT_FEATURES -> "Apunta a un suelo con textura, no liso ni reflectante."
    TrackingFailureReason.BAD_STATE -> "ARCore necesita recuperar el seguimiento. Reabre la vista si persiste."
    TrackingFailureReason.CAMERA_UNAVAILABLE -> "La cámara está ocupada. Cierra otras aplicaciones que la usen."
    else -> "Mueve lentamente el teléfono con buena luz para que ARCore reconozca el entorno."
}

@Composable
private fun FlechaRefugioOverlay(
    cercano: RefugioCercano,
    heading: Float?,
    modifier: Modifier = Modifier,
) {
    val relativo = remember(cercano.rumboGrados, heading) {
        if (heading != null && heading.isFinite()) {
            GeoUtils.relativeBearing(cercano.rumboGrados, heading.toDouble()).toFloat()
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
                    text = "Refugio: ${cercano.refugio.nombre}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${GeoUtils.formatDistance(cercano.distanciaM)} · ${instruccionDeGiro(cercano.rumboGrados, heading)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorFlecha,
                )
            }
        }
    }
}
