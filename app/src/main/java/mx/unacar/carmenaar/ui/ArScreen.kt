package mx.unacar.carmenaar.ui

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Plane
import com.google.ar.core.TrackingFailureReason
import mx.unacar.carmenaar.domain.ArAlignment
import mx.unacar.carmenaar.domain.ArHeadingCalibration
import com.google.ar.core.TrackingState
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import io.github.sceneview.ar.ARSceneView

import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Size
import io.github.sceneview.ar.rememberARCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import mx.unacar.carmenaar.domain.EvaluacionRiesgo
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano
import mx.unacar.carmenaar.ui.components.BearingDial
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.SectionLabel
import mx.unacar.carmenaar.ui.components.StatusPill
import mx.unacar.carmenaar.ui.theme.CarmenAccent
import mx.unacar.carmenaar.ui.theme.CarmenPrimary
import mx.unacar.carmenaar.ui.theme.CarmenTextDim
import mx.unacar.carmenaar.ui.theme.riesgoColor

/** Lado del volumen de agua, en metros. Pequeno para poder verlo completo desde el telefono. */
private const val ANCHO_AGUA = 2.8f

/** Separacion minima respecto al punto tocado, para no quedar dentro del volumen. */
private const val SEPARACION_MINIMA = 1.1f

/** Distancia minima entre la camara y el borde mas cercano del agua. */
private const val DISTANCIA_MINIMA_BORDE = 1.3f

/** Altura maxima representable del tirante. */
private const val TIRANTE_MAX = ArAlignment.MAX_DEPTH_METERS

/** Separacion entre marcas de la regla vertical. */
private const val PASO_REGLA = 0.25f

private val POSICION_CERO = Position(x = 0f, y = 0f, z = 0f)

/**
 * Vista de realidad aumentada.
 *
 * 1. ARCore detecta un plano horizontal.
 * 2. Se ancla un volumen azul translucido cuya altura es el tirante estimado.
 * 3. Se generan chevrones procedurales (TubeNode) que apuntan al refugio.
 * 4. El HUD superpone distancia, rumbo y ajuste manual del tirante.
 */
@Composable
fun ArScreen(
    riesgo: EvaluacionRiesgo,
    cercano: RefugioCercano?,
    heading: Float?,
    origenEsReal: Boolean,
    onBack: () -> Unit,
) {
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val cameraNode = rememberARCameraNode(engine)

    val aguaMaterial = remember(materialLoader) {
        materialLoader.createColorInstance(
            color = Color(0xFF2E7DFF).copy(alpha = 0.32f),
            metallic = 0f,
            roughness = 0.22f,
        )
    }
    val superficieMaterial = remember(materialLoader) {
        materialLoader.createColorInstance(
            color = Color(0xFF4FC3F7).copy(alpha = 0.55f),
            metallic = 0f,
            roughness = 0.12f,
        )
    }
    val bordeMaterial = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(Color(0xFF8FE8FF))
    }
    val huellaMaterial = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(Color(0xFF4FC3F7).copy(alpha = 0.55f))
    }
    val marcaMaterial = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(Color(0xFF4FC3F7))
    }
    val flechaMaterial = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(Color(0xFF7EE787))
    }

    var anchor by remember { mutableStateOf<Anchor?>(null) }
    val calibracion = remember { ArHeadingCalibration() }
    var norteAr by remember { mutableStateOf<Float?>(null) }
    var calibrarSolicitado by remember { mutableStateOf(true) }
    var colocarSolicitado by remember { mutableStateOf(false) }
    var sueloEnMira by remember { mutableStateOf(false) }
    var tracking by remember { mutableStateOf(TrackingState.PAUSED) }
    var falloTracking by remember { mutableStateOf<TrackingFailureReason?>(null) }
    var errorSesion by remember { mutableStateOf<String?>(null) }
    var puedeCalibrar by remember { mutableStateOf(false) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var tiranteManual by remember { mutableStateOf<Float?>(null) }
    var desplazamiento by remember { mutableStateOf(POSICION_CERO) }

    val view: View = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val tirante = (tiranteManual ?: riesgo.tiranteM.toFloat()).coerceIn(0f, TIRANTE_MAX)
    val altura = tirante
    val relativoAlRefugio = if (cercano != null && heading != null) {
        GeoUtils.relativeBearing(cercano.rumboGrados, heading.toDouble()).toFloat()
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        ARSceneView(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { viewSize = it },
            engine = engine,
            materialLoader = materialLoader,
            cameraNode = cameraNode,
            planeRenderer = true,
            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL,
            onSessionCreated = {
                // Una sesión nueva define otro mundo local; las anclas anteriores no sirven.
                anchor = null
                norteAr = null
                calibracion.reset()
                calibrarSolicitado = true
                colocarSolicitado = false
                errorSesion = null
            },
            onSessionResumed = { errorSesion = null },
            onSessionFailed = { error ->
                errorSesion = "No se pudo iniciar la cámara AR: ${error.message ?: error.javaClass.simpleName}. " +
                    "Comprueba el permiso de cámara y actualiza Servicios de Google Play para RA."
            },
            onTrackingFailureChanged = { falloTracking = it },
            onSessionUpdated = { session, frame ->
                tracking = frame.camera.trackingState
                val ejeZ = frame.camera.pose.zAxis
                puedeCalibrar = tracking == TrackingState.TRACKING && heading != null &&
                    ArAlignment.canCalibrate(ejeZ[0], ejeZ[2])
                if (calibrarSolicitado) {
                    if (puedeCalibrar) {
                        calibracion.sample(
                            ArAlignment.cameraBearing(ejeZ[0], ejeZ[2]), heading!!, frame.timestamp,
                        )?.let { norte ->
                            norteAr = norte
                            calibrarSolicitado = false
                        }
                    } else calibracion.reset()
                }
                if (anchor == null && tracking == TrackingState.TRACKING) {
                    val centroX = viewSize.width / 2f
                    val centroY = viewSize.height / 2f
                    val hit = if (viewSize.width > 0 && viewSize.height > 0) {
                        frame.hitTest(centroX, centroY).firstOrNull { result ->
                            val trackable = result.trackable
                            trackable is Plane &&
                                trackable.type == Plane.Type.HORIZONTAL_UPWARD_FACING &&
                                trackable.isPoseInPolygon(result.hitPose)
                        }
                    } else {
                        null
                    }

                    sueloEnMira = hit != null
                    if (colocarSolicitado) {
                        colocarSolicitado = false
                        // Mantiene los ejes del mundo AR: el yaw de un plano detectado
                        // es arbitrario y no representa el norte ni el rumbo de la cámara.
                        val nuevo = runCatching {
                            hit?.hitPose?.let { pose ->
                                session.createAnchor(com.google.ar.core.Pose.makeTranslation(pose.translation))
                            }
                        }.onFailure { errorSesion = "No se pudo fijar el suelo: ${it.message}" }.getOrNull()
                        if (nuevo != null) {
                            anchor = nuevo
                            desplazamiento = desplazamientoDesdeCamara(nuevo, cameraNode.worldPosition)
                        }
                    }
                } else {
                    sueloEnMira = false
                }
            },
        ) {
            anchor?.let { ancla ->
                key(ancla) {
                    AnchorNode(anchor = ancla) {
                        // El grupo se separa del punto tocado para que el telefono no quede
                        // dentro del volumen y se aprecie la altura completa contra el piso.
                        Node(position = desplazamiento) {
                            val mitad = ANCHO_AGUA / 2f

                            // Direccion horizontal desde el centro del agua hacia la camara.
                            val distanciaDesplazamiento = hypot(desplazamiento.x, desplazamiento.z)
                            val haciaCamaraX: Float
                            val haciaCamaraZ: Float
                            if (distanciaDesplazamiento > 0.01f) {
                                haciaCamaraX = -desplazamiento.x / distanciaDesplazamiento
                                haciaCamaraZ = -desplazamiento.z / distanciaDesplazamiento
                            } else {
                                haciaCamaraX = 0f
                                haciaCamaraZ = 1f
                            }

                            // Punto del perimetro mas cercano a la camara: ahi va la regla.
                            val escalaBorde = mitad / max(abs(haciaCamaraX), abs(haciaCamaraZ))
                            val bordeX = haciaCamaraX * escalaBorde
                            val bordeZ = haciaCamaraZ * escalaBorde
                            val tangenteX = -haciaCamaraZ
                            val tangenteZ = haciaCamaraX

                            // Una altura cero no debe visualizarse como inundación de 3 cm.
                            if (altura > 0f) {
                                CubeNode(
                                    size = Size(ANCHO_AGUA, altura, ANCHO_AGUA),
                                    position = Position(0f, altura / 2f, 0f),
                                    materialInstance = aguaMaterial,
                                )

                                // Superficie con un tono mas claro para leer el nivel.
                                PlaneNode(
                                    size = Size(x = ANCHO_AGUA, y = 0f, z = ANCHO_AGUA),
                                    position = Position(0f, altura + 0.004f, 0f),
                                    materialInstance = superficieMaterial,
                                )
                            }

                            // Huella en el piso: da la referencia de "nivel cero" del agua.
                            TubeNode(
                                points = listOf(
                                    Position(-mitad, 0.01f, -mitad),
                                    Position(mitad, 0.01f, -mitad),
                                    Position(mitad, 0.01f, mitad),
                                    Position(-mitad, 0.01f, mitad),
                                ),
                                radius = 0.012f,
                                closed = true,
                                materialInstance = huellaMaterial,
                            )

                            // Borde superior del volumen (cota de agua).
                            TubeNode(
                                points = listOf(
                                    Position(-mitad, altura, -mitad),
                                    Position(mitad, altura, -mitad),
                                    Position(mitad, altura, mitad),
                                    Position(-mitad, altura, mitad),
                                ),
                                radius = 0.018f,
                                closed = true,
                                materialInstance = bordeMaterial,
                            )

                            // Regla vertical graduada cada 25 cm.
                            TubeNode(
                                points = listOf(
                                    Position(bordeX, 0.01f, bordeZ),
                                    Position(bordeX, altura + 0.30f, bordeZ),
                                ),
                                radius = 0.009f,
                                materialInstance = bordeMaterial,
                            )

                            var paso = 1
                            while (paso * PASO_REGLA < altura - 0.001f) {
                                val nivel = paso * PASO_REGLA
                                // Cada 50 cm la marca es mas larga, para leer la escala.
                                val mediaMarca = if (paso % 2 == 0) 0.13f else 0.075f
                                TubeNode(
                                    points = listOf(
                                        Position(
                                            bordeX - tangenteX * mediaMarca,
                                            nivel,
                                            bordeZ - tangenteZ * mediaMarca,
                                        ),
                                        Position(
                                            bordeX + tangenteX * mediaMarca,
                                            nivel,
                                            bordeZ + tangenteZ * mediaMarca,
                                        ),
                                    ),
                                    radius = 0.007f,
                                    materialInstance = marcaMaterial,
                                )
                                paso++
                            }

                            // Marca destacada justo en la altura del agua.
                            TubeNode(
                                points = listOf(
                                    Position(
                                        bordeX - tangenteX * 0.18f,
                                        altura,
                                        bordeZ - tangenteZ * 0.18f,
                                    ),
                                    Position(
                                        bordeX + tangenteX * 0.18f,
                                        altura,
                                        bordeZ + tangenteZ * 0.18f,
                                    ),
                                ),
                                radius = 0.012f,
                                materialInstance = bordeMaterial,
                            )

                            // Etiqueta del tirante con tamano de letrero real (no gigante).
                            TextNode(
                                text = "${if (tiranteManual == null) "ESTIMACIÓN" else "MANUAL"} ${formatTirante(tirante.toDouble())} m",
                                fontSize = 110f,
                                widthMeters = 0.95f,
                                heightMeters = 0.22f,
                                position = Position(bordeX, altura + 0.36f, bordeZ),
                                cameraPositionProvider = { cameraNode.worldPosition },
                            )

                            // Chevrones procedurales hacia el refugio, fuera de la huella.
                            if (cercano != null && norteAr != null) {
                                val rotacion = ArAlignment.targetRotation(norteAr!!, cercano.rumboGrados)
                                val inicio = -(mitad + 0.55f)
                                val refugioZ = inicio - 0.55f

                                Node(rotation = Rotation(y = rotacion)) {
                                    val chevron = listOf(
                                        Position(-0.30f, 1.15f, 0.22f),
                                        Position(0f, 1.15f, -0.22f),
                                        Position(0.30f, 1.15f, 0.22f),
                                    )
                                    listOf(0f, -0.55f, -1.10f).forEach { avance ->
                                        TubeNode(
                                            points = chevron.map { punto ->
                                                Position(punto.x, punto.y, punto.z + inicio + avance)
                                            },
                                            radius = 0.032f,
                                            materialInstance = flechaMaterial,
                                        )
                                    }

                                    TextNode(
                                        text = "${if (origenEsReal) "REFUGIO" else "DEMO"} · " +
                                            "${cercano.refugio.nombre.take(22)} · ${GeoUtils.formatDistance(cercano.distanciaM)}",
                                        fontSize = 96f,
                                        widthMeters = 1.05f,
                                        heightMeters = 0.20f,
                                        position = Position(0f, 1.55f, refugioZ),
                                        cameraPositionProvider = { cameraNode.worldPosition },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (anchor == null && errorSesion == null) {
            Text(
                text = "+",
                modifier = Modifier.align(Alignment.Center),
                color = if (sueloEnMira) Color.Green else Color.White,
                style = MaterialTheme.typography.headlineMedium,
            )
        }

        // ------------------------------------------------------------------
        // HUD
        // ------------------------------------------------------------------
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape),
                ) {
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Text("✕", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }
                Spacer(Modifier.weight(1f))
                StatusPill(
                    text = when {
                        errorSesion != null -> "AR · error"
                        tracking != TrackingState.TRACKING -> "AR · sin seguimiento"
                        anchor != null -> "AR · suelo fijado"
                        sueloEnMira -> "AR · selecciona el suelo"
                        else -> "AR · buscando suelo"
                    },
                    color = if (anchor != null) CarmenAccent else CarmenPrimary,
                )
            }

            Spacer(Modifier.height(10.dp))

            CarmenCard(
                color = Color.Black.copy(alpha = 0.55f),
                borderColor = Color.White.copy(alpha = 0.12f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${if (tiranteManual == null) "Estimación" else "Ajuste manual"} · ${riesgo.colonia.nombre}",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            text = "${formatTirante(tirante.toDouble())} m · ${riesgo.escenario.nombre}",
                            style = MaterialTheme.typography.titleLarge,
                            color = riesgoColor(riesgo.nivel),
                        )
                        Text(
                            text = "Simulación, no predicción oficial. " +
                                if (origenEsReal) riesgo.titulo else "Origen de refugios simulado.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "NIVEL ${riesgo.escenario.nivelAlerta}/4",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.6f),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            if (anchor == null || tracking != TrackingState.TRACKING || errorSesion != null) {
                CarmenCard(
                    color = Color.Black.copy(alpha = 0.7f),
                    borderColor = CarmenPrimary.copy(alpha = 0.5f),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (errorSesion != null) "Cámara AR no disponible" else "Selecciona el suelo real",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Text(
                            text = errorSesion ?: when {
                                tracking != TrackingState.TRACKING -> trackingMensaje(falloTracking)
                                else -> "Apunta la mira al piso, no a una mesa. Muévete lentamente " +
                                    "con buena luz hasta detectar el plano y pulsa Fijar suelo."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.75f),
                        )
                        if (cercano != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Mientras tanto, sigue la brujula inferior hacia " +
                                    "${cercano.refugio.nombre}.",
                                style = MaterialTheme.typography.labelMedium,
                                color = CarmenAccent,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        if (anchor == null) colocarSolicitado = true else anchor = null
                    },
                    enabled = errorSesion == null && (anchor != null || sueloEnMira),
                ) {
                    Text(if (anchor == null) "Fijar suelo" else "Reubicar", color = Color.White)
                }
                OutlinedButton(
                    onClick = {
                        calibracion.reset()
                        calibrarSolicitado = true
                    },
                    enabled = puedeCalibrar,
                ) { Text("Calibrar rumbo", color = Color.White) }
            }
            if (norteAr == null || calibrarSolicitado) {
                Text(
                    "Mira al horizonte y mantén el teléfono quieto al menos 1,2 s para calibrar. Evita metales.",
                    color = Color.White,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.7f)).padding(8.dp),
                    style = MaterialTheme.typography.labelSmall,
                )
            }

            BottomArPanel(
                cercano = cercano,
                relativo = relativoAlRefugio,
                heading = heading,
                tirante = tirante,
                ajustado = tiranteManual != null,
                onMenos = {
                    tiranteManual = (tirante - 0.1f).coerceIn(0f, TIRANTE_MAX)
                },
                onMas = {
                    tiranteManual = (tirante + 0.1f).coerceIn(0f, TIRANTE_MAX)
                },
                onRestablecer = { tiranteManual = null },
            )
        }
    }
}

private fun trackingMensaje(motivo: TrackingFailureReason?): String = when (motivo) {
    TrackingFailureReason.INSUFFICIENT_LIGHT -> "Falta luz. Busca un lugar más iluminado."
    TrackingFailureReason.EXCESSIVE_MOTION -> "Mueve el teléfono más despacio."
    TrackingFailureReason.INSUFFICIENT_FEATURES -> "Apunta a un suelo con textura, no liso ni reflectante."
    TrackingFailureReason.BAD_STATE -> "ARCore necesita recuperar el seguimiento. Reabre la vista si persiste."
    TrackingFailureReason.CAMERA_UNAVAILABLE -> "La cámara está ocupada. Cierra otras aplicaciones que la usen."
    else -> "Mueve lentamente el teléfono con buena luz para que ARCore reconozca el entorno."
}

/**
 * Calcula cuanto hay que alejar el volumen del punto tocado, en la direccion
 * camara -> ancla. Si no hay informacion suficiente devuelve el origen.
 */
private fun desplazamientoDesdeCamara(ancla: Anchor, camara: Position): Position {
    val pose = ancla.pose
    val dx = pose.tx() - camara.x
    val dz = pose.tz() - camara.z
    val distancia = hypot(dx, dz)
    if (distancia < 0.2f) return POSICION_CERO
    // Si el usuario toco el piso muy cerca, se aleja mas para que el borde
    // del agua quede a una distancia legible.
    val separacion = max(
        SEPARACION_MINIMA,
        DISTANCIA_MINIMA_BORDE + ANCHO_AGUA / 2f - distancia,
    )
    val factor = separacion / distancia
    return Position(x = dx * factor, y = 0f, z = dz * factor)
}

@Composable
private fun BottomArPanel(
    cercano: RefugioCercano?,
    relativo: Float?,
    heading: Float?,
    tirante: Float,
    ajustado: Boolean,
    onMenos: () -> Unit,
    onMas: () -> Unit,
    onRestablecer: () -> Unit,
) {
    CarmenCard(
        color = Color.Black.copy(alpha = 0.74f),
        borderColor = Color.White.copy(alpha = 0.14f),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (cercano != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BearingDial(
                        relativeBearing = relativo,
                        modifier = Modifier.size(60.dp),
                        color = CarmenAccent,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        SectionLabel("Refugio mas cercano")
                        Text(
                            text = cercano.refugio.nombre,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${GeoUtils.formatDistance(cercano.distanciaM)} · " +
                                instruccionDeGiro(cercano.rumboGrados, heading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CarmenAccent,
                        )
                    }
                }
            } else {
                Text(
                    text = "Sin datos de ubicacion: activa el GPS para calcular el refugio mas cercano.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ajustar altura del agua",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                    Text(
                        text = if (ajustado) {
                            "Ajuste manual · toca Restablecer para volver al modelo"
                        } else {
                            "Valor del modelo demostrativo"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = CarmenTextDim,
                    )
                }
                OutlinedButton(
                    onClick = onMenos,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                ) {
                    Text("−", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatTirante(tirante.toDouble()),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onMas,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                ) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }
            }

            if (ajustado) {
                TextButton(onClick = onRestablecer) {
                    Text("Restablecer al modelo")
                }
            }

            Row(
                modifier = Modifier.padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(Color(0xFF4FC3F7).copy(alpha = 0.7f), RoundedCornerShape(3.dp)),
                )
                Text(
                    text = "El volumen azul se apoya en el piso; la regla marca cada 25 cm " +
                        "y el letrero indica el tirante estimado.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CarmenTextDim,
                )
            }
        }
    }
}
