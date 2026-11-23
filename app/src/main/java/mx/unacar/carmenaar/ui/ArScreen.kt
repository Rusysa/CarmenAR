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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.google.ar.core.TrackingState
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.arcore.createAnchorOrNull
import io.github.sceneview.ar.arcore.getUpdatedPlanes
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

private const val ANCHO_AGUA = 9f
private const val TIRANTE_MAX = 2.5f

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
    val flechaMaterial = remember(materialLoader) {
        materialLoader.createUnlitColorInstance(Color(0xFF7EE787))
    }

    var anchor by remember { mutableStateOf<Anchor?>(null) }
    var headingAlAnclar by remember { mutableFloatStateOf(heading ?: 0f) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var tiranteManual by remember { mutableStateOf<Float?>(null) }

    val view: View = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val tirante = (tiranteManual ?: riesgo.tiranteM.toFloat()).coerceIn(0f, TIRANTE_MAX)
    val altura = tirante.coerceAtLeast(0.03f)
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
            onSessionUpdated = { _, frame ->
                if (anchor == null) {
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

                    val nuevo = runCatching { hit?.createAnchor() }.getOrNull()
                        ?: frame.getUpdatedPlanes()
                            .firstOrNull { plane ->
                                plane.type == Plane.Type.HORIZONTAL_UPWARD_FACING &&
                                    plane.trackingState == TrackingState.TRACKING
                            }
                            ?.let { plane -> plane.createAnchorOrNull(plane.centerPose) }

                    if (nuevo != null) {
                        anchor = nuevo
                        headingAlAnclar = heading ?: 0f
                    }
                }
            },
        ) {
            anchor?.let { ancla ->
                AnchorNode(anchor = ancla) {
                    // Volumen de agua: caja translucida apoyada en el piso.
                    CubeNode(
                        size = Size(ANCHO_AGUA, altura, ANCHO_AGUA),
                        position = Position(0f, altura / 2f, 0f),
                        materialInstance = aguaMaterial,
                    )

                    // Superficie con un tono mas claro para leer el nivel.
                    PlaneNode(
                        size = Size(ANCHO_AGUA, ANCHO_AGUA),
                        position = Position(0f, altura + 0.004f, 0f),
                        materialInstance = superficieMaterial,
                    )

                    // Borde superior del volumen (cota de agua).
                    val mitad = ANCHO_AGUA / 2f
                    TubeNode(
                        points = listOf(
                            Position(-mitad, altura, -mitad),
                            Position(mitad, altura, -mitad),
                            Position(mitad, altura, mitad),
                            Position(-mitad, altura, mitad),
                        ),
                        radius = 0.025f,
                        closed = true,
                        materialInstance = bordeMaterial,
                    )

                    // Postes de cota en las esquinas.
                    listOf(
                        -mitad to -mitad,
                        mitad to -mitad,
                        mitad to mitad,
                        -mitad to mitad,
                    ).forEach { (x, z) ->
                        CubeNode(
                            size = Size(0.05f, altura, 0.05f),
                            position = Position(x, altura / 2f, z),
                            materialInstance = bordeMaterial,
                        )
                    }

                    // Etiqueta flotante del tirante.
                    TextNode(
                        text = "TIRANTE ${formatTirante(tirante.toDouble())} m · " +
                            riesgo.escenario.nombre.uppercase(),
                        widthMeters = 2.4f,
                        heightMeters = 0.5f,
                        position = Position(0f, altura + 0.42f, 0f),
                        cameraPositionProvider = { cameraNode.worldPosition },
                    )

                    // Chevrones procedurales hacia el refugio.
                    if (cercano != null) {
                        val relativo = GeoUtils.relativeBearing(
                            cercano.rumboGrados,
                            headingAlAnclar.toDouble(),
                        ).toFloat()

                        // Rotacion Y positiva gira hacia la izquierda; se invierte el signo.
                        Node(rotation = Rotation(y = -relativo)) {
                            val chevron = listOf(
                                Position(-0.38f, 0.03f, 0.28f),
                                Position(0f, 0.03f, -0.28f),
                                Position(0.38f, 0.03f, 0.28f),
                            )
                            listOf(-1.3f, -2.5f, -3.7f).forEach { z ->
                                TubeNode(
                                    points = chevron.map { punto ->
                                        Position(punto.x, punto.y, punto.z + z)
                                    },
                                    radius = 0.055f,
                                    materialInstance = flechaMaterial,
                                )
                            }

                            TextNode(
                                text = "REFUGIO · ${cercano.refugio.nombre.take(20)}",
                                widthMeters = 2.0f,
                                heightMeters = 0.38f,
                                position = Position(0f, 0.45f, -2.4f),
                                cameraPositionProvider = { cameraNode.worldPosition },
                            )
                        }
                    }
                }
            }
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
                    text = if (anchor != null) "AR · plano detectado" else "AR · buscando plano",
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
                        SectionLabel("Tirante en ${riesgo.colonia.nombre}")
                        Text(
                            text = "${formatTirante(tirante.toDouble())} m · ${riesgo.escenario.nombre}",
                            style = MaterialTheme.typography.titleLarge,
                            color = riesgoColor(riesgo.nivel),
                        )
                        Text(
                            text = riesgo.titulo,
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

            // Flecha visible en pantalla mientras se busca el plano AR.
            // Evita que el usuario quede sin indicaciones solo por esperar un plano.
            if (anchor == null && cercano != null) {
                CarmenCard(
                    color = Color.Black.copy(alpha = 0.72f),
                    borderColor = CarmenAccent.copy(alpha = 0.45f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BearingDial(
                            relativeBearing = relativoAlRefugio,
                            modifier = Modifier.size(72.dp),
                            color = CarmenAccent,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            SectionLabel("Direccion al refugio")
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
                }
                Spacer(Modifier.height(10.dp))
            }

            if (anchor == null) {
                CarmenCard(
                    color = Color.Black.copy(alpha = 0.7f),
                    borderColor = CarmenPrimary.copy(alpha = 0.5f),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Apunta la camara al piso",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Text(
                            text = "Mueve lentamente el telefono frente a ti, a unos 2 metros, " +
                                "hasta que ARCore detecte una superficie horizontal. " +
                                "El volumen de agua se colocara donde apuntes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.75f),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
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
                    text = "El volumen azul representa la altura estimada del agua sobre el piso.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CarmenTextDim,
                )
            }
        }
    }
}
