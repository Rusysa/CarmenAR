package mx.unacar.carmenaar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.google.android.filament.MaterialInstance
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.rememberARCameraNode
import io.github.sceneview.material.setColor
import io.github.sceneview.math.Position
import io.github.sceneview.math.Rotation
import io.github.sceneview.math.Scale
import io.github.sceneview.math.Size
import io.github.sceneview.node.Node as SceneNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import mx.unacar.carmenaar.data.Coordenada
import mx.unacar.carmenaar.data.MapaCarmen
import mx.unacar.carmenaar.domain.ArAlignment
import mx.unacar.carmenaar.domain.ArHeadingCalibration
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano
import mx.unacar.carmenaar.domain.RutaPeatonal
import mx.unacar.carmenaar.ui.components.AVISO_NIVEL_MAR_CORTO

private val HudBackground = Color(0xFF101820)
private val ColorAlineado = Color(0xFF39FF88)
private val ColorAlineadoBase = Color(0xFF16B862)
private val ColorGiro = Color(0xFFFFC233)
private val ColorGiroBase = Color(0xFFE08A00)
private val ColorLlegada = Color(0xFF4FD8FF)
private val ColorLlegadaBase = Color(0xFF1C8FC4)

/** Qué representa la flecha 3D en cada momento. */
private enum class ModoFlecha { RUTA, LINEA_RECTA, LLEGADA }

/** Grados de diferencia con el rumbo dentro de los cuales se considera que vas de frente. */
private const val TOLERANCIA_ALINEADO = 20f

/**
 * Orientación por calles al refugio en Realidad Aumentada.
 *
 * En cada cuadro de ARCore (`onSessionUpdated`):
 * 1. Lee la pose de la cámara y calcula su rumbo dentro del mundo AR.
 * 2. Si falta, calibra el norte con la brújula ([ArHeadingCalibration]).
 * 3. Deriva el rumbo geográfico solo de la pose: la brújula 2D y la flecha 3D comparten dato.
 * 4. Coloca y anima la flecha 3D ([Flecha3d]) directamente en los nodos, sin pasar por Compose.
 *
 * Encima de la cámara: panel con la indicación, minimapa opcional y asistente de voz. Con el
 * chat abierto la sesión AR se pausa para liberar cámara y GPU.
 *
 * @param cercano refugio de destino, con distancia y rumbo en línea recta.
 * @param guia ruta por calles y su estado (en vivo, manual, vista previa…).
 * @param heading rumbo de la brújula del teléfono; solo se usa para calibrar.
 * @param origen posición real (GPS o punto elegido) para el minimapa; `null` si no hay.
 * @param precisionM precisión del GPS para el círculo del minimapa; `null` en modo manual.
 */
@Composable
internal fun ArScreen(
    cercano: RefugioCercano?,
    guia: GuiaPeatonal,
    heading: Float?,
    asistenteActivado: Boolean,
    contextoAsistente: String,
    onActualizarUbicacion: () -> Unit,
    onSolicitarUbicacion: (() -> Unit)?,
    onUsarGps: (() -> Unit)?,
    mapa: MapaCarmen?,
    origen: Coordenada?,
    precisionM: Float?,
    onBack: () -> Unit,
) {
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val cameraNode = rememberARCameraNode(engine)
    val materiales = remember(materialLoader) {
        MaterialesFlecha(
            punta = materialLoader.createUnlitColorInstance(ColorAlineado),
            cuerpo = materialLoader.createUnlitColorInstance(ColorAlineadoBase),
            halo = materialLoader.createUnlitColorInstance(ColorAlineado.copy(alpha = 0.26f)),
            chevron = materialLoader.createUnlitColorInstance(ColorAlineado),
            anillo = materialLoader.createUnlitColorInstance(ColorAlineado.copy(alpha = 0.5f)),
            meta = materialLoader.createUnlitColorInstance(ColorLlegada),
        )
    }
    val flecha3d = remember { Flecha3d() }

    // Qué debe señalar la flecha. La ruta por calles tiene prioridad; si no hay ruta
    // utilizable se apunta en línea recta al refugio para que la flecha nunca desaparezca.
    val ruta = guia.ruta
    // El minimapa muestra la ruta por calles aunque solo sea una vista previa (GPS impreciso).
    // Mientras se recalcula conserva la anterior para no parpadear a la línea recta.
    val ultimaRutaMapa = remember(cercano?.refugio?.id, guia.manual) { arrayOfNulls<RutaPeatonal>(1) }
    if (ruta != null) ultimaRutaMapa[0] = ruta else if (!guia.calculando) ultimaRutaMapa[0] = null
    val rutaMapa = ruta ?: ultimaRutaMapa[0]
    val (modo, rumboObjetivo) = when {
        ruta != null && guia.guiaActiva && ruta.llegada -> ModoFlecha.LLEGADA to null
        ruta != null && guia.guiaActiva && ruta.rumbo != null -> ModoFlecha.RUTA to ruta.rumbo
        cercano != null && cercano.distanciaM <= 15.0 -> ModoFlecha.LLEGADA to null
        cercano != null -> ModoFlecha.LINEA_RECTA to cercano.rumboGrados
        else -> null to null
    }
    val modoActual by rememberUpdatedState(modo)
    val rumboActual by rememberUpdatedState(rumboObjetivo)
    val headingActual by rememberUpdatedState(heading)
    val pasoActual = when {
        guia.guiaActiva -> guia.indicacionActual()
        modo == ModoFlecha.LINEA_RECTA && cercano != null ->
            "Sigue la flecha · ${GeoUtils.formatDistance(cercano.distanciaM)} en línea recta"
        modo == ModoFlecha.LLEGADA -> "Estás junto al refugio"
        else -> guia.avisoUbicacion ?: guia.mensaje.ifBlank { "Elige tu punto en el mapa o activa el GPS." }
    }
    val calibracion = remember { ArHeadingCalibration() }
    var norteAr by remember { mutableStateOf<Float?>(null) }
    var calibrarSolicitado by remember { mutableStateOf(true) }
    var tracking by remember { mutableStateOf(TrackingState.PAUSED) }
    var falloTracking by remember { mutableStateOf<TrackingFailureReason?>(null) }
    var errorSesion by remember { mutableStateOf<String?>(null) }
    var puedeCalibrar by remember { mutableStateOf(false) }
    // Rumbo derivado de la pose de ARCore: el mismo dato que orienta la flecha 3D.
    var headingAr by remember { mutableStateOf<Float?>(null) }
    val calibrado = norteAr != null && !calibrarSolicitado && tracking == TrackingState.TRACKING
    // Brújula 2D y flecha 3D comparten la misma fuente una vez calibrado el rumbo.
    val headingVista = headingAr ?: heading
    // El minimapa lee el rumbo dentro de su capa de dibujo: girar no recalcula sus calles.
    val headingVistaEstado = rememberUpdatedState(headingVista)
    val leerHeadingVista = remember { { headingVistaEstado.value } }

    // Control de menú compactado dentro de la vista de cámara
    var panelCompacto by remember { mutableStateOf(true) }
    var asistenteAbierto by remember { mutableStateOf(false) }
    var minimapaVisible by rememberSaveable { mutableStateOf(false) }
    var minimapaGrande by rememberSaveable { mutableStateOf(false) }
    // Con el chat del asistente abierto se pausa la sesión ARCore: libera la cámara y el
    // bucle de render deja de dibujar. La escena y la calibración se conservan.
    val arLifecycle = rememberLifecyclePausable(pausado = asistenteAbierto)
    // Tras una pausa ARCore puede relocalizarse con otro origen; se comprueba el norte.
    var verificarTrasPausa by remember { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(view) {
        val keepScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = keepScreenOn }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val panelMaxHeight = maxHeight * 0.48f
        val alturaPantalla = maxHeight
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
            lifecycle = arLifecycle,
            onSessionCreated = {
                norteAr = null
                headingAr = null
                flecha3d.ocultar()
                tracking = TrackingState.PAUSED
                falloTracking = null
                puedeCalibrar = false
                calibracion.reset()
                calibrarSolicitado = true
                errorSesion = null
            },
            onSessionResumed = {
                errorSesion = null
                verificarTrasPausa = true
            },
            onSessionPaused = { flecha3d.ocultar() },
            onSessionFailed = { error ->
                flecha3d.ocultar()
                errorSesion = "No se pudo iniciar la cámara AR: ${error.message ?: error.javaClass.simpleName}. " +
                    "Se requiere un equipo compatible con Servicios de Google Play para RA ya preparados. " +
                    "El mapa y la brújula siguen disponibles sin conexión."
            },
            onTrackingFailureChanged = { falloTracking = it },
            onSessionUpdated = actualizar@{ _, frame ->
                val estado = frame.camera.trackingState
                tracking = estado
                val rastreando = estado == TrackingState.TRACKING
                val ejeZ = frame.camera.pose.zAxis
                val horizontal = ArAlignment.canCalibrate(ejeZ[0], ejeZ[2])
                val rumboCamara = ArAlignment.cameraBearing(ejeZ[0], ejeZ[2])
                val brujula = headingActual?.takeIf { it.isFinite() }
                puedeCalibrar = rastreando && brujula != null && horizontal
                if (calibrarSolicitado) {
                    if (puedeCalibrar) {
                        calibracion.sample(rumboCamara, brujula!!, frame.timestamp)?.let { norte ->
                            norteAr = norte
                            calibrarSolicitado = false
                        }
                    } else calibracion.reset()
                }
                val norte = norteAr
                if (!rastreando || norte == null || calibrarSolicitado) {
                    if (norte == null || calibrarSolicitado) verificarTrasPausa = false
                    headingAr = null
                    flecha3d.ocultar()
                    return@actualizar
                }
                // Rumbo de la vista desde la pose de ARCore, sin el retraso del magnetómetro.
                // Mirando al suelo se usa el borde superior de la pantalla como "adelante".
                val rumboVista = if (horizontal) rumboCamara else {
                    val ejeY = frame.camera.displayOrientedPose.yAxis
                    if (ArAlignment.canCalibrate(-ejeY[0], -ejeY[2])) {
                        ArAlignment.cameraBearing(-ejeY[0], -ejeY[2])
                    } else null
                }
                val nuevo = rumboVista?.let { ArAlignment.geographicHeading(it, norte) }
                if (verificarTrasPausa && horizontal && nuevo != null && brujula != null) {
                    verificarTrasPausa = false
                    if (abs(diferenciaAngular(nuevo, brujula)) > 25f) {
                        // El mundo AR cambió durante la pausa: recalibrar en lugar de mentir.
                        norteAr = null
                        headingAr = null
                        calibracion.reset()
                        calibrarSolicitado = true
                        flecha3d.ocultar()
                        return@actualizar
                    }
                }
                val previo = headingAr
                if (nuevo == null || previo == null || abs(diferenciaAngular(nuevo, previo)) >= 0.5f) {
                    headingAr = nuevo
                }
                flecha3d.actualizar(frame, norte, modoActual, rumboActual, nuevo ?: brujula, materiales)
            },
        ) {
            // Los nodos se crean una sola vez; su transformación se escribe en cada cuadro
            // desde onSessionUpdated, antes de renderizar, para que nunca se retrasen
            // respecto a la cámara aunque el teléfono se mueva rápido.
            Node(isVisible = false, apply = { flecha3d.raiz = this }) {
                Node(apply = { flecha3d.halo = this }) {
                    CubeNode(
                        size = Size(0.20f, 0.11f, 0.44f),
                        position = Position(z = 0.10f),
                        materialInstance = materiales.halo,
                    )
                    ConeNode(
                        radius = 0.23f, height = 0.42f, sideCount = 4,
                        position = Position(z = -0.25f),
                        rotation = Rotation(x = -90f),
                        scale = Scale(1f, 1f, 0.55f),
                        materialInstance = materiales.halo,
                    )
                }
                Node(apply = { flecha3d.flecha = this }) {
                    CubeNode(
                        size = Size(0.13f, 0.065f, 0.36f),
                        position = Position(z = 0.10f),
                        materialInstance = materiales.cuerpo,
                    )
                    ConeNode(
                        radius = 0.17f, height = 0.32f, sideCount = 4,
                        position = Position(z = -0.24f),
                        rotation = Rotation(x = -90f),
                        scale = Scale(1f, 1f, 0.45f),
                        materialInstance = materiales.punta,
                    )
                }
                for (i in flecha3d.chevrones.indices) {
                    ConeNode(
                        radius = 0.075f, height = 0.10f, sideCount = 4,
                        rotation = Rotation(x = -90f),
                        scale = Scale(1f, 1f, 0.35f),
                        materialInstance = materiales.chevron,
                        apply = { flecha3d.chevrones[i] = this },
                    )
                }
                TorusNode(
                    majorRadius = 0.28f, minorRadius = 0.012f,
                    position = Position(y = -0.07f),
                    materialInstance = materiales.anillo,
                    apply = { flecha3d.anillo = this },
                )
                Node(apply = { flecha3d.meta = this }) {
                    ConeNode(
                        radius = 0.13f, height = 0.20f, sideCount = 4,
                        position = Position(y = 0.10f),
                        materialInstance = materiales.meta,
                    )
                    ConeNode(
                        radius = 0.13f, height = 0.20f, sideCount = 4,
                        position = Position(y = -0.10f),
                        rotation = Rotation(x = 180f),
                        materialInstance = materiales.meta,
                    )
                }
            }
        }

        Button(
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HudBackground, contentColor = Color.White),
        ) { Text("Volver") }

        // Bajo el chat no se ve el HUD: sin él no corren sus animaciones infinitas.
        val mostrarOverlay = !asistenteAbierto && errorSesion == null && headingVista != null &&
            (rumboObjetivo != null || modo == ModoFlecha.LLEGADA)
        if (mostrarOverlay) {
            FlechaRefugioOverlay(
                rumbo = rumboObjetivo,
                paso = pasoActual,
                heading = headingVista,
                sincronizadaAr = headingAr != null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 96.dp, end = 12.dp)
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
                        top = if (mostrarOverlay) 96.dp else 12.dp,
                        end = 12.dp,
                    )
                    .semantics { contentDescription = "Preguntar al asistente por voz" },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ColorAlineado),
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

        if (!asistenteAbierto && errorSesion == null && !calibrado && rumboObjetivo != null) {
            CalibracionIndicador(
                mensaje = when {
                    heading == null -> "Brújula no disponible"
                    tracking != TrackingState.TRACKING -> trackingMensaje(falloTracking)
                    else -> "Mira al horizonte y mantén el teléfono quieto…"
                },
                modifier = Modifier.align(Alignment.Center),
            )
        }

        val textoModo = when {
            guia.guiaActiva && guia.manual -> "Guía desde tu punto elegido · sin seguimiento GPS"
            guia.guiaActiva -> "Guía GPS en vivo"
            modo == ModoFlecha.LINEA_RECTA -> "Dirección en línea recta al refugio"
            else -> null
        }

        // Minimapa y panel inferior compactable dentro de la propia vista de cámara.
        Column(
            modifier = Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding().padding(12.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Bajo el chat no se dibuja: así no compite con nada mientras la cámara está en pausa.
            AnimatedVisibility(
                visible = minimapaVisible && !asistenteAbierto,
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
            ) {
                MiniMapaRuta(
                    mapa = mapa,
                    origen = origen,
                    destino = cercano?.refugio?.let { Coordenada(it.lat, it.lon) },
                    ruta = rutaMapa,
                    rutaAproximada = !guia.guiaActiva,
                    origenManual = guia.manual,
                    precisionM = precisionM,
                    heading = leerHeadingVista,
                    colorRuta = ColorAlineado,
                    colorOrigenManual = ColorGiro,
                    grande = minimapaGrande,
                    onCambiarTamano = { minimapaGrande = !minimapaGrande },
                    modifier = Modifier
                        .animateContentSize()
                        .then(
                            if (minimapaGrande) {
                                Modifier.fillMaxWidth()
                                    .height(alturaPantalla * if (panelCompacto) 0.42f else 0.3f)
                            } else Modifier.size(168.dp),
                        ),
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth()
                    .then(if (!panelCompacto) Modifier.heightIn(max = panelMaxHeight) else Modifier),
                shape = RoundedCornerShape(16.dp),
                color = HudBackground.copy(alpha = 0.92f),
                contentColor = Color.White,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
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
                            Text(pasoActual, style = MaterialTheme.typography.bodyMedium, color = ColorAlineado)
                            textoModo?.let {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                            }
                            if (errorSesion != null) {
                                Text(errorSesion!!, style = MaterialTheme.typography.bodySmall)
                            }
                            ruta?.takeIf { guia.guiaActiva && !it.llegada }?.let {
                                Text("${formatDistanciaYTiempo(it.metros)} por calles", style = MaterialTheme.typography.bodySmall)
                            }
                            if (guia.enVivo) guia.avisoUbicacion?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            BotonMinimapa(visible = minimapaVisible, onClick = { minimapaVisible = !minimapaVisible })
                            TextButton(
                                onClick = { panelCompacto = false },
                                colors = ButtonDefaults.textButtonColors(contentColor = ColorAlineado),
                            ) {
                                Text("Opciones ▲")
                            }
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
                                text = if (guia.guiaActiva || modo != null) "Orientación al refugio" else "Guía en pausa",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.semantics { heading() },
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BotonMinimapa(visible = minimapaVisible, onClick = { minimapaVisible = !minimapaVisible })
                                TextButton(
                                    onClick = { panelCompacto = true },
                                    colors = ButtonDefaults.textButtonColors(contentColor = ColorAlineado),
                                ) {
                                    Text("Compactar ▼")
                                }
                            }
                        }
                        cercano?.let { Text(it.refugio.nombre, style = MaterialTheme.typography.titleMedium) }
                        Text(pasoActual, color = ColorAlineado)
                        textoModo?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        guia.calleOrigen?.let {
                            Text("Punto de partida cerca de $it", style = MaterialTheme.typography.bodySmall)
                        }
                        ruta?.takeIf { guia.guiaActiva }?.pasos?.getOrNull(1)?.let {
                            Text("Después: ${it.indicacion}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (guia.manual) {
                            Text(
                                "La flecha parte del punto que marcaste en el mapa. Si caminas, vuelve a marcar " +
                                    "tu punto o activa el GPS para actualizar la guía.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            onUsarGps?.let { TextButton(onClick = it) { Text("Usar GPS en vivo") } }
                        } else if (!guia.enVivo) {
                            TextButton(onClick = onSolicitarUbicacion ?: onActualizarUbicacion) {
                                Text(if (onSolicitarUbicacion != null) "Permisos de ubicación" else "Actualizar GPS")
                            }
                        }
                        rumboObjetivo?.let { Text(instruccionDeGiro(it, headingVista)) }
                        Text(
                            text = when {
                                errorSesion != null -> errorSesion!!
                                tracking != TrackingState.TRACKING -> trackingMensaje(falloTracking)
                                calibrado -> "Rumbo AR calibrado. La brújula superior y la flecha 3D usan la misma referencia."
                                heading == null -> "La brújula no está disponible; comprueba los sensores del dispositivo."
                                else -> "Apunta hacia adelante y mantén el teléfono quieto al menos 1,2 s. Evita metales."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = {
                                norteAr = null
                                headingAr = null
                                flecha3d.ocultar()
                                calibracion.reset()
                                calibrarSolicitado = true
                            },
                            enabled = errorSesion == null && puedeCalibrar,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (norteAr == null) "Alinear rumbo" else "Recalibrar rumbo") }
                        Text(
                            "Verde: vas en la dirección correcta. Ámbar: gira hasta que la flecha se ponga verde. " +
                                "Azul: llegaste al refugio.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "La ruta no detecta inundaciones ni cierres. Sigue las indicaciones de Protección Civil.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(AVISO_NIVEL_MAR_CORTO, style = MaterialTheme.typography.bodySmall, color = ColorGiro)
                        Spacer(Modifier.padding(bottom = 4.dp))
                    }
                }
            }
        }
    }
}

/** Muestra u oculta el minimapa con tu ubicación y la ruta. */
@Composable
private fun BotonMinimapa(visible: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = ColorAlineado),
        modifier = Modifier.semantics {
            contentDescription = if (visible) "Ocultar minimapa" else "Mostrar minimapa con la ruta"
        },
    ) {
        Text(if (visible) "🗺 Ocultar" else "🗺 Mapa")
    }
}

/** LifecycleOwner propio para la vista AR, independiente del de la actividad. */
private class ArLifecycleOwner : LifecycleOwner {
    val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry
}

/**
 * Ciclo de vida que sigue al de la actividad pero se queda en STARTED cuando [pausado]:
 * ARSceneView pausa la sesión ARCore (libera la cámara) y detiene el render, conservando
 * la misma sesión, la escena y la calibración para reanudar al instante.
 */
@Composable
private fun rememberLifecyclePausable(pausado: Boolean): Lifecycle {
    val host = LocalLifecycleOwner.current.lifecycle
    val owner = remember { ArLifecycleOwner() }
    val pausadoActual by rememberUpdatedState(pausado)
    val sincronizar = remember(host, owner) {
        {
            val tope = if (pausadoActual) Lifecycle.State.STARTED else Lifecycle.State.RESUMED
            // Nunca DESTROYED: el registro debe poder reanudarse; al salir de la
            // composición ARSceneView cierra la sesión por su cuenta.
            val destino = minOf(host.currentState, tope).coerceAtLeast(Lifecycle.State.CREATED)
            if (owner.registry.currentState != destino) owner.registry.currentState = destino
        }
    }
    DisposableEffect(host, owner) {
        val observador = LifecycleEventObserver { _, _ -> sincronizar() }
        host.addObserver(observador)
        onDispose { host.removeObserver(observador) }
    }
    LaunchedEffect(pausado) { sincronizar() }
    return owner.lifecycle
}

/**
 * Materiales *unlit* (color plano, sin iluminación) de cada pieza de la flecha. Se crean una vez
 * y se recolorean con `setColor` al cambiar de verde a ámbar o azul.
 */
private class MaterialesFlecha(
    val punta: MaterialInstance,
    val cuerpo: MaterialInstance,
    val halo: MaterialInstance,
    val chevron: MaterialInstance,
    val anillo: MaterialInstance,
    val meta: MaterialInstance,
)

/**
 * Nodos de la flecha 3D y su animación. Se actualizan directamente en el bucle de ARCore,
 * sin pasar por el estado de Compose, para que posición y giro correspondan siempre al
 * cuadro de cámara que se está dibujando.
 */
private class Flecha3d {
    var raiz: SceneNode? = null
    var flecha: SceneNode? = null
    var halo: SceneNode? = null
    val chevrones = arrayOfNulls<SceneNode>(3)
    var anillo: SceneNode? = null
    var meta: SceneNode? = null

    /** Giro Y aplicado en el cuadro anterior; se interpola hacia el nuevo cuando cambia el tramo. */
    private var giro: Float? = null
    private var paleta: Int = -1

    /** Dónde flota la flecha respecto a la cámara: 1,7 m adelante y un poco abajo del centro. */
    private val centroVisual = floatArrayOf(0f, -0.26f, -1.7f)
    private val centroMundo = FloatArray(3)

    /** Oculta la flecha (sin tracking, sin calibrar o sin destino) y olvida el giro previo. */
    fun ocultar() {
        raiz?.isVisible = false
        giro = null
    }

    /**
     * Se llama una vez por cuadro, antes de dibujarlo. Coloca la flecha delante de la cámara,
     * la gira hacia [rumbo] y anima latido, halo, chevrones y onda. Elige el color según si
     * [headingVista] está a ≤ 20° del rumbo (verde) o no (ámbar). En [ModoFlecha.LLEGADA]
     * muestra el marcador azul girando.
     *
     * @param norte `northOffset` calibrado.
     * @param rumbo rumbo geográfico a señalar; `null` solo en llegada.
     */
    fun actualizar(
        frame: Frame,
        norte: Float,
        modo: ModoFlecha?,
        rumbo: Double?,
        headingVista: Float?,
        materiales: MaterialesFlecha,
    ) {
        val raiz = raiz ?: return
        if (modo == null || (modo != ModoFlecha.LLEGADA && rumbo == null)) {
            ocultar()
            return
        }
        // Segundos con precisión suficiente para animar (el timestamp de ARCore es grande).
        val t = (frame.timestamp % 3_600_000_000_000L) / 1_000_000_000.0
        // La pose orientada al display compensa el giro físico del teléfono
        // y mantiene el indicador dentro del encuadre también en horizontal.
        frame.camera.displayOrientedPose.transformPoint(centroVisual, 0, centroMundo, 0)
        val flotacion = (sin(t * 2.4) * 0.03).toFloat()
        raiz.position = Position(centroMundo[0], centroMundo[1] + flotacion, centroMundo[2])
        raiz.isVisible = true

        val llegada = modo == ModoFlecha.LLEGADA
        flecha?.isVisible = !llegada
        halo?.isVisible = !llegada
        chevrones.forEach { it?.isVisible = !llegada }
        meta?.isVisible = llegada

        if (llegada) {
            raiz.rotation = Rotation(y = ((t * 90.0) % 360.0).toFloat())
            val pulso = (1.0 + 0.08 * sin(t * 4.0)).toFloat()
            meta?.scale = Scale(pulso)
            animarAnillo(t, materiales, ColorLlegada)
            aplicarPaleta(PALETA_LLEGADA, materiales)
            return
        }

        val objetivo = ArAlignment.targetRotation(norte, rumbo!!)
        val actual = giro
        giro = if (actual == null) objetivo else {
            val delta = GeoUtils.relativeBearing(objetivo.toDouble(), actual.toDouble()).toFloat()
            // Interpolación suave solo cuando cambia el tramo; el giro del teléfono no la afecta.
            if (abs(delta) > 0.3f) actual + delta * 0.25f else actual
        }
        raiz.rotation = Rotation(y = giro!!)

        val alineado = headingVista == null ||
            abs(GeoUtils.relativeBearing(rumbo, headingVista.toDouble())) <= TOLERANCIA_ALINEADO
        aplicarPaleta(if (alineado) PALETA_ALINEADO else PALETA_GIRO, materiales)

        // Latido de la flecha y halo que respira alrededor.
        val latido = sin(t * 4.2)
        flecha?.scale = Scale((1.0 + 0.05 * latido).toFloat())
        halo?.scale = Scale((1.16 + 0.10 * latido).toFloat())

        // Chevrones que fluyen hacia adelante indicando el sentido de la marcha.
        val velocidad = if (alineado) 0.9 else 0.5
        chevrones.forEachIndexed { i, chevron ->
            chevron ?: return@forEachIndexed
            val fase = ((t * velocidad + i / chevrones.size.toDouble()) % 1.0)
            val z = (-0.46 - fase * 0.8).toFloat()
            val s = (0.15 + 0.85 * sin(fase * PI)).toFloat()
            chevron.position = Position(0f, 0f, z)
            chevron.scale = Scale(s, s, s * 0.35f)
        }
        animarAnillo(t, materiales, if (alineado) ColorAlineado else ColorGiro)
    }

    /** Onda que se expande desde la base de la flecha y se desvanece. */
    private fun animarAnillo(t: Double, materiales: MaterialesFlecha, color: Color) {
        val fase = (t * 0.7) % 1.0
        anillo?.scale = Scale((0.45 + fase * 1.2).toFloat())
        materiales.anillo.setColor(color.copy(alpha = ((1.0 - fase) * 0.6).toFloat()))
    }

    private fun aplicarPaleta(nueva: Int, materiales: MaterialesFlecha) {
        if (nueva == paleta) return
        paleta = nueva
        val (principal, base) = when (nueva) {
            PALETA_GIRO -> ColorGiro to ColorGiroBase
            PALETA_LLEGADA -> ColorLlegada to ColorLlegadaBase
            else -> ColorAlineado to ColorAlineadoBase
        }
        materiales.punta.setColor(principal)
        materiales.cuerpo.setColor(base)
        materiales.chevron.setColor(principal)
        materiales.halo.setColor(principal.copy(alpha = 0.26f))
        materiales.meta.setColor(ColorLlegada)
    }

    private companion object {
        const val PALETA_ALINEADO = 0
        const val PALETA_GIRO = 1
        const val PALETA_LLEGADA = 2
    }
}

private fun diferenciaAngular(a: Float, b: Float): Float = ((a - b + 540f) % 360f) - 180f

private fun trackingMensaje(motivo: TrackingFailureReason?): String = when (motivo) {
    TrackingFailureReason.INSUFFICIENT_LIGHT -> "Falta luz. Busca un lugar más iluminado."
    TrackingFailureReason.EXCESSIVE_MOTION -> "Mueve el teléfono más despacio."
    TrackingFailureReason.INSUFFICIENT_FEATURES -> "Apunta a una zona con detalles y textura para recuperar el seguimiento."
    TrackingFailureReason.BAD_STATE -> "ARCore necesita recuperar el seguimiento. Reabre la vista si persiste."
    TrackingFailureReason.CAMERA_UNAVAILABLE -> "La cámara está ocupada. Cierra otras aplicaciones que la usen."
    else -> "Mueve lentamente el teléfono con buena luz para que ARCore reconozca el entorno."
}

/** Retícula animada mientras se alinea el rumbo AR con la brújula. */
@Composable
private fun CalibracionIndicador(mensaje: String, modifier: Modifier = Modifier) {
    val transicion = rememberInfiniteTransition(label = "calibracion")
    val giro by transicion.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
        label = "giro",
    )
    val pulso by transicion.animateFloat(
        initialValue = 0.85f, targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulso",
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(96.dp).graphicsLayer { scaleX = pulso; scaleY = pulso }) {
            val r = size.minDimension / 2f
            drawCircle(Color.White.copy(alpha = 0.25f), r - 2.dp.toPx(), style = Stroke(2.dp.toPx()))
            drawArc(
                color = ColorAlineado, startAngle = giro, sweepAngle = 100f, useCenter = false,
                style = Stroke(4.dp.toPx()),
            )
            drawArc(
                color = ColorLlegada, startAngle = giro + 180f, sweepAngle = 60f, useCenter = false,
                style = Stroke(4.dp.toPx()),
            )
            drawCircle(Color.White, 3.dp.toPx())
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = HudBackground.copy(alpha = 0.85f),
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Text(
                mensaje,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun FlechaRefugioOverlay(
    rumbo: Double?,
    paso: String,
    heading: Float?,
    sincronizadaAr: Boolean,
    modifier: Modifier = Modifier,
) {
    // Sin animación de rotación: debe seguir exactamente a la flecha 3D, cuadro a cuadro.
    val relativo = if (rumbo != null && heading != null && heading.isFinite()) {
        GeoUtils.relativeBearing(rumbo, heading.toDouble()).toFloat()
    } else 0f
    val llegada = rumbo == null
    val esDeFrente = abs(relativo) <= TOLERANCIA_ALINEADO
    val colorObjetivo = when {
        llegada -> ColorLlegada
        esDeFrente -> ColorAlineado
        else -> ColorGiro
    }
    val colorFlecha by animateColorAsState(colorObjetivo, label = "colorFlecha")
    val transicion = rememberInfiniteTransition(label = "brujula")
    val brillo by transicion.animateFloat(
        initialValue = 0.25f, targetValue = 0.6f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "brillo",
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xE6101820),
        border = BorderStroke(1.5.dp, colorFlecha.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(colorFlecha.copy(alpha = brillo), Color(0xFF1E293B)),
                        ),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(56.dp)) {
                    val r = size.minDimension / 2f
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(colorFlecha.copy(alpha = 0.6f), r - 1.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
                    // Marca fija "adelante" en la parte superior del dial.
                    drawLine(
                        Color.White.copy(alpha = 0.8f),
                        Offset(c.x, 3.dp.toPx()), Offset(c.x, 9.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
                if (llegada) {
                    Text("✓", color = colorFlecha, style = MaterialTheme.typography.headlineSmall)
                } else {
                    Canvas(
                        modifier = Modifier
                            .size(32.dp)
                            .graphicsLayer { rotationZ = relativo },
                    ) {
                        val w = size.width
                        val h = size.height
                        val path = Path().apply {
                            moveTo(w / 2f, 0f)
                            lineTo(w * 0.92f, h * 0.62f)
                            lineTo(w * 0.62f, h * 0.55f)
                            lineTo(w * 0.62f, h)
                            lineTo(w * 0.38f, h)
                            lineTo(w * 0.38f, h * 0.55f)
                            lineTo(w * 0.08f, h * 0.62f)
                            close()
                        }
                        drawPath(path, color = colorFlecha)
                    }
                }
            }

            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = paso,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        llegada -> "Llegaste a la zona del refugio"
                        esDeFrente -> "✓ De frente · sigue así"
                        else -> instruccionDeGiro(rumbo, heading)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colorFlecha,
                )
                if (!sincronizadaAr) {
                    Text(
                        "Brújula del teléfono",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}
