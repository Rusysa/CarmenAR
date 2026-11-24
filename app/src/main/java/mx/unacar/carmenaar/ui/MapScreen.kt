package mx.unacar.carmenaar.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.unacar.carmenaar.data.Colonia
import mx.unacar.carmenaar.data.Coordenada
import mx.unacar.carmenaar.data.MapaCarmen
import mx.unacar.carmenaar.data.MapaMeta
import mx.unacar.carmenaar.data.MapRepository
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.ScreenHeader
import mx.unacar.carmenaar.ui.components.SectionLabel
import mx.unacar.carmenaar.ui.components.ShelterDetailCard
import mx.unacar.carmenaar.ui.components.StatusPill
import mx.unacar.carmenaar.ui.theme.CarmenAccent
import mx.unacar.carmenaar.ui.theme.CarmenBg
import mx.unacar.carmenaar.ui.theme.CarmenOutline
import mx.unacar.carmenaar.ui.theme.CarmenPrimary
import mx.unacar.carmenaar.ui.theme.CarmenSurface
import mx.unacar.carmenaar.ui.theme.CarmenSurfaceHigh
import mx.unacar.carmenaar.ui.theme.CarmenText
import mx.unacar.carmenaar.ui.theme.CarmenTextDim
import kotlin.math.cos
import kotlin.math.max

/**
 * Mapa vectorial offline con los refugios georreferenciados.
 *
 * La geometria (calles, costa y cuerpos de agua) viene de OpenStreetMap y
 * viaja dentro del APK. No se descargan teselas: todo se dibuja con Canvas.
 */
@Composable
fun MapScreen(
    refugios: List<RefugioCercano>,
    colonias: List<Colonia>,
    coloniaActualId: String,
    origenLat: Double,
    origenLon: Double,
    origenEsReal: Boolean,
    heading: Float?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resultado = remember(context) { MapRepository(context).load() }
    val mapa = resultado.getOrNull()

    var seleccionadoId by rememberSaveable {
        mutableStateOf(refugios.firstOrNull()?.refugio?.id)
    }
    val seleccionado = refugios.firstOrNull { it.refugio.id == seleccionadoId }
    var fichaAbierta by remember { mutableStateOf(false) }

    var zoom by rememberSaveable { mutableStateOf(1f) }
    var panX by rememberSaveable { mutableStateOf(0f) }
    var panY by rememberSaveable { mutableStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CarmenBg),
    ) {
        ScreenHeader(
            title = "Mapa de refugios",
            subtitle = "Calles y costa de Ciudad del Carmen · sin conexión",
            onBack = onBack,
            trailing = {
                StatusPill(
                    text = if (mapa != null) "OSM offline" else "sin mapa",
                    color = if (mapa != null) CarmenAccent else CarmenTextDim,
                    filled = false,
                )
            },
        )

        if (mapa == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
            ) {
                CarmenCard(borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SectionLabel("Mapa no disponible")
                        Text(
                            text = "No se pudo leer assets/mapa_carmen.json. " +
                                "La app sigue funcionando con la brújula y el radar 2D.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CarmenTextDim,
                        )
                        Text(
                            text = resultado.exceptionOrNull()?.message ?: "Error desconocido",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            return@Column
        }

        MapaCanvas(
            mapa = mapa,
            refugios = refugios,
            colonias = colonias,
            coloniaActualId = coloniaActualId,
            origenLat = origenLat,
            origenLon = origenLon,
            origenEsReal = origenEsReal,
            heading = heading,
            seleccionadoId = seleccionadoId,
            zoom = zoom,
            pan = Offset(panX, panY),
            onSelect = { seleccionadoId = it },
            onZoom = { factor ->
                zoom = (zoom * factor).coerceIn(0.5f, 8f)
            },
            onPan = { desplazamiento ->
                panX = (panX + desplazamiento.x).coerceIn(-1600f, 1600f)
                panY = (panY + desplazamiento.y).coerceIn(-1600f, 1600f)
            },
            onRecenter = {
                zoom = 1f
                panX = 0f
                panY = 0f
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(10.dp))

        CarmenCard(
            modifier = Modifier.padding(horizontal = 16.dp),
            borderColor = if (seleccionado != null) {
                CarmenPrimary.copy(alpha = 0.5f)
            } else {
                CarmenOutline.copy(alpha = 0.6f)
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    SectionLabel("Refugio en el mapa")
                    Text(
                        text = seleccionado?.refugio?.nombre
                            ?: "Toca un marcador para seleccionarlo",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (seleccionado != null) {
                        Text(
                            text = "${GeoUtils.formatDistance(seleccionado.distanciaM)} · " +
                                "${GeoUtils.walkingMinutes(seleccionado.distanciaM)} min caminando",
                            style = MaterialTheme.typography.labelLarge,
                            color = CarmenAccent,
                        )
                        Text(
                            text = "Pellizca para acercar · arrastra para mover",
                            style = MaterialTheme.typography.labelSmall,
                            color = CarmenTextDim,
                        )
                    } else {
                        Text(
                            text = "Pellizca para acercar y arrastra para mover el mapa.",
                            style = MaterialTheme.typography.labelSmall,
                            color = CarmenTextDim,
                        )
                    }
                }
                if (seleccionado != null) {
                    TextButton(onClick = { fichaAbierta = true }) {
                        Text("Ficha")
                    }
                }
            }
        }

        Text(
            text = "Geometria demostrativa simplificada. No usar para navegacion " +
                "maritima ni para calcular rutas peatonales exactas.",
            style = MaterialTheme.typography.labelSmall,
            color = CarmenTextDim,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }

    if (fichaAbierta && seleccionado != null) {
        AlertDialog(
            onDismissRequest = { fichaAbierta = false },
            title = { Text("Refugio") },
            text = { ShelterDetailCard(seleccionado) },
            confirmButton = {
                TextButton(onClick = { fichaAbierta = false }) {
                    Text("Cerrar")
                }
            },
        )
    }
}

@Composable
private fun MapaCanvas(
    mapa: MapaCarmen,
    refugios: List<RefugioCercano>,
    colonias: List<Colonia>,
    coloniaActualId: String,
    origenLat: Double,
    origenLon: Double,
    origenEsReal: Boolean,
    heading: Float?,
    seleccionadoId: String?,
    zoom: Float,
    pan: Offset,
    onSelect: (String) -> Unit,
    onZoom: (Float) -> Unit,
    onPan: (Offset) -> Unit,
    onRecenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val forma = RoundedCornerShape(20.dp)
    val paths = remember(mapa) { construirPaths(mapa) }
    val meta = mapa.meta
    val zoomActual by rememberUpdatedState(zoom)
    val panActual by rememberUpdatedState(pan)
    val etiquetaPaint = remember {
        Paint().apply {
            isAntiAlias = true
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .clip(forma)
            .border(1.dp, CarmenOutline, forma)
            .background(Color(0xFF08131E)),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(mapa) {
                    // Toque simple: selecciona el refugio mas cercano al dedo.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val inicio = down.position
                        var movido = false
                        var terminado = false
                        while (!terminado) {
                            val evento = awaitPointerEvent()
                            val cambio = evento.changes.firstOrNull { it.id == down.id }
                            if (cambio == null) {
                                terminado = true
                            } else {
                                if ((cambio.position - inicio).getDistance() >
                                    22.dp.toPx()
                                ) {
                                    movido = true
                                }
                                if (!cambio.pressed) terminado = true
                            }
                        }
                        if (!movido) {
                            val proyeccion = ProyeccionMapa(
                                width = size.width.toFloat(),
                                height = size.height.toFloat(),
                                meta = meta,
                                zoom = zoomActual,
                                pan = panActual,
                            )
                            val golpe = refugios
                                .map { it to proyeccion.pantalla(it.refugio.lat, it.refugio.lon) }
                                .minByOrNull { (_, punto) -> (punto - inicio).getDistance() }
                            if (golpe != null &&
                                (golpe.second - inicio).getDistance() <= 30.dp.toPx()
                            ) {
                                onSelect(golpe.first.refugio.id)
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, desplazamiento, factor, _ ->
                        onZoom(factor)
                        if (desplazamiento != Offset.Zero) {
                            onPan(desplazamiento)
                        }
                    }
                },
        ) {
            val proyeccion = ProyeccionMapa(
                width = size.width,
                height = size.height,
                meta = meta,
                zoom = zoom,
                pan = pan,
            )

            clipRect(0f, 0f, size.width, size.height) {
                drawRect(color = Color(0xFF08131E))

                withTransform({
                    translate(proyeccion.origenX, proyeccion.origenY)
                    scale(proyeccion.escala, proyeccion.escala, pivot = Offset.Zero)
                }) {
                    // Cuerpos de agua y laguna.
                    paths.agua.forEach { agua ->
                        drawPath(agua, color = Color(0xFF0B2C46))
                    }

                    // Vialidades, de menor a mayor jerarquia.
                    ORDEN_VIALIDAD.forEach { tipo ->
                        val path = paths.porTipo[tipo] ?: return@forEach
                        drawPath(
                            path = path,
                            color = colorVialidad(tipo),
                            style = Stroke(
                                width = anchoVialidad(tipo).dp.toPx() / proyeccion.escala,
                            ),
                        )
                    }

                    // Linea de costa.
                    drawPath(
                        path = paths.costa,
                        color = Color(0xFF3E8FB8),
                        style = Stroke(width = 1.3.dp.toPx() / proyeccion.escala),
                    )
                }

                // Etiquetas de colonias.
                etiquetaPaint.textAlign = Paint.Align.CENTER
                etiquetaPaint.textSize = 11.sp.toPx()
                etiquetaPaint.color = Color.White.copy(alpha = 0.85f).toArgb()
                etiquetaPaint.setShadowLayer(4f, 0f, 1.5f, Color.Black.toArgb())
                colonias.forEach { colonia ->
                    val punto = proyeccion.pantalla(colonia.lat, colonia.lon)
                    if (punto.x in -80f..size.width + 80f &&
                        punto.y in -40f..size.height + 40f
                    ) {
                        val activa = colonia.id == coloniaActualId
                        drawCircle(
                            color = if (activa) CarmenPrimary else CarmenTextDim.copy(alpha = 0.6f),
                            radius = 2.5.dp.toPx(),
                            center = Offset(punto.x, punto.y - 9.sp.toPx()),
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            colonia.nombre.removePrefix("Col. "),
                            punto.x,
                            punto.y - 13.sp.toPx(),
                            etiquetaPaint,
                        )
                    }
                }

                val seleccionado = refugios.firstOrNull { it.refugio.id == seleccionadoId }
                val origen = proyeccion.pantalla(origenLat, origenLon)

                // Linea punteada hacia el refugio seleccionado.
                if (seleccionado != null) {
                    val destino = proyeccion.pantalla(
                        seleccionado.refugio.lat,
                        seleccionado.refugio.lon,
                    )
                    drawLine(
                        color = CarmenPrimary.copy(alpha = 0.8f),
                        start = origen,
                        end = destino,
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(9.dp.toPx(), 7.dp.toPx()),
                        ),
                    )
                }

                // Marcadores de refugios.
                refugios.forEach { item ->
                    val punto = proyeccion.pantalla(item.refugio.lat, item.refugio.lon)
                    if (punto.x !in -60f..size.width + 60f ||
                        punto.y !in -60f..size.height + 60f
                    ) {
                        return@forEach
                    }
                    val activo = item.refugio.id == seleccionadoId
                    if (activo) {
                        drawCircle(
                            color = CarmenPrimary.copy(alpha = 0.24f),
                            radius = 19.dp.toPx(),
                            center = punto,
                        )
                    }
                    drawCircle(
                        color = CarmenBg,
                        radius = 9.dp.toPx(),
                        center = punto,
                    )
                    drawCircle(
                        color = if (activo) CarmenPrimary else Color(0xFFFF9F45),
                        radius = if (activo) 7.5.dp.toPx() else 6.dp.toPx(),
                        center = punto,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f),
                        radius = 2.2.dp.toPx(),
                        center = punto,
                    )
                    if (activo) {
                        etiquetaPaint.textSize = 11.sp.toPx()
                        etiquetaPaint.color = Color.White.toArgb()
                        etiquetaPaint.textAlign = Paint.Align.CENTER
                        val nombre = item.refugio.nombre.take(24)
                        val y = (punto.y - 15.dp.toPx()).coerceAtLeast(14.sp.toPx())
                        drawContext.canvas.nativeCanvas.drawText(nombre, punto.x, y, etiquetaPaint)
                    }
                }

                // Posicion del usuario (o centro de colonia simulado).
                drawCircle(
                    color = Color.White.copy(alpha = 0.95f),
                    radius = 6.dp.toPx(),
                    center = origen,
                )
                drawCircle(
                    color = if (origenEsReal) CarmenPrimary else Color(0xFFFFD166),
                    radius = 3.5.dp.toPx(),
                    center = origen,
                )
                if (heading != null) {
                    rotate(degrees = heading, pivot = origen) {
                        val flecha = Path().apply {
                            moveTo(origen.x, origen.y - 17.dp.toPx())
                            lineTo(origen.x + 6.dp.toPx(), origen.y - 6.dp.toPx())
                            lineTo(origen.x, origen.y - 9.dp.toPx())
                            lineTo(origen.x - 6.dp.toPx(), origen.y - 6.dp.toPx())
                            close()
                        }
                        drawPath(flecha, color = Color.White)
                    }
                }

                dibujarEscala(
                    proyeccion = proyeccion,
                    ancho = size.width,
                    alto = size.height,
                    paint = etiquetaPaint,
                )
            }
        }

        // Chip de orientacion.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .background(CarmenSurface.copy(alpha = 0.92f), CircleShape)
                .border(1.dp, CarmenOutline, CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = "N ↑",
                style = MaterialTheme.typography.labelSmall,
                color = CarmenText,
                fontWeight = FontWeight.Bold,
            )
        }

        // Controles de zoom.
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MapControlButton("+") { onZoom(1.35f) }
            MapControlButton("−") { onZoom(1f / 1.35f) }
            MapControlButton("◎", onClick = onRecenter)
        }

        // Atribucion obligatoria de OpenStreetMap.
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 4.dp),
        ) {
            Text(
                text = "\u00A9 OpenStreetMap contributors · ODbL",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 9.sp,
            )
        }

        // Aviso de origen simulado.
        if (!origenEsReal) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(Color(0xFF3A2D05).copy(alpha = 0.88f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Origen simulado: centro de colonia",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = Color(0xFFFFD166),
                    fontSize = 9.sp,
                )
            }
        }
    }
}

@Composable
private fun MapControlButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(CarmenSurfaceHigh.copy(alpha = 0.95f), CircleShape)
            .border(1.dp, CarmenOutline, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = CarmenText,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun DrawScope.dibujarEscala(
    proyeccion: ProyeccionMapa,
    ancho: Float,
    alto: Float,
    paint: Paint,
) {
    val alturaMetros = GeoUtils.distanceMeters(
        proyeccion.meta.minLat,
        proyeccion.meta.centroLon,
        proyeccion.meta.maxLat,
        proyeccion.meta.centroLon,
    )
    if (alturaMetros <= 0.0 || proyeccion.escala <= 0f) return

    val pxPorMetro = proyeccion.escala / alturaMetros.toFloat()
    val objetivo = 96.dp.toPx() * pxPorMetro
    val opciones = listOf(100, 200, 250, 500, 1000, 2000, 5000, 10000)
    val metros = opciones.lastOrNull { it <= objetivo } ?: opciones.first()
    val largo = metros * pxPorMetro
    val y = alto - 14.dp.toPx()
    val xFin = ancho - 14.dp.toPx()
    val xInicio = xFin - largo

    drawLine(
        color = Color.White.copy(alpha = 0.9f),
        start = Offset(xInicio, y),
        end = Offset(xFin, y),
        strokeWidth = 2f,
    )
    drawLine(
        color = Color.White.copy(alpha = 0.9f),
        start = Offset(xInicio, y - 4.dp.toPx()),
        end = Offset(xInicio, y + 4.dp.toPx()),
        strokeWidth = 2f,
    )
    drawLine(
        color = Color.White.copy(alpha = 0.9f),
        start = Offset(xFin, y - 4.dp.toPx()),
        end = Offset(xFin, y + 4.dp.toPx()),
        strokeWidth = 2f,
    )
    paint.color = Color.White.copy(alpha = 0.92f).toArgb()
    paint.textAlign = Paint.Align.RIGHT
    paint.textSize = 9.sp.toPx()
    paint.setShadowLayer(3f, 0f, 1f, Color.Black.toArgb())
    drawContext.canvas.nativeCanvas.drawText(
        if (metros >= 1000) "${metros / 1000} km" else "$metros m",
        xFin,
        y - 6.dp.toPx(),
        paint,
    )
    paint.setShadowLayer(0f, 0f, 0f, 0)
}

/** Orden de dibujo: las calles locales quedan debajo de las avenidas. */
private val ORDEN_VIALIDAD = listOf("residential", "tertiary", "secondary", "primary", "trunk")

private fun colorVialidad(tipo: String): Color = when (tipo) {
    "trunk" -> Color(0xFFE8B45E)
    "primary" -> Color(0xFFD8A458)
    "secondary" -> Color(0xFF9FB6C6)
    "tertiary" -> Color(0xFF7C9BB2)
    else -> Color(0xFF486176)
}

private fun anchoVialidad(tipo: String): Float = when (tipo) {
    "trunk" -> 3.4f
    "primary" -> 2.8f
    "secondary" -> 2.0f
    "tertiary" -> 1.5f
    else -> 1.0f
}

private class MapPaths(
    val porTipo: Map<String, Path>,
    val agua: List<Path>,
    val costa: Path,
)

private fun construirPaths(mapa: MapaCarmen): MapPaths {
    val meta = mapa.meta
    val ancho = relacionAspecto(meta)

    fun normalX(lon: Double): Float =
        (((lon - meta.minLon) / (meta.maxLon - meta.minLon)) * ancho).toFloat()

    fun normalY(lat: Double): Float =
        (((meta.maxLat - lat) / (meta.maxLat - meta.minLat))).toFloat()

    fun linea(puntos: List<Coordenada>, cerrar: Boolean = false): Path = Path().apply {
        puntos.forEachIndexed { indice, punto ->
            val x = normalX(punto.lon)
            val y = normalY(punto.lat)
            if (indice == 0) moveTo(x, y) else lineTo(x, y)
        }
        if (cerrar) close()
    }

    val porTipo = mapa.calles
        .groupBy { it.tipo }
        .mapValues { (_, calles) ->
            Path().apply {
                calles.forEach { calle -> addPath(linea(calle.puntos)) }
            }
        }

    return MapPaths(
        porTipo = porTipo,
        agua = mapa.agua.map { linea(it, cerrar = true) },
        costa = Path().apply {
            mapa.costa.forEach { tramo -> addPath(linea(tramo)) }
        },
    )
}

/** Proyeccion local equirectangular: suficiente para ~10 km urbanos. */
private class ProyeccionMapa(
    val width: Float,
    val height: Float,
    val meta: MapaMeta,
    val zoom: Float,
    val pan: Offset,
) {
    val aspectX: Float = relacionAspecto(meta)
    // Escala "cover": el mapa llena el recuadro y recorta los extremos.
    // En vertical se evita que la isla quede como una franja pequena.
    val escala: Float = max(width / aspectX, height * 0.94f) * zoom
    val origenX: Float = width / 2f - (aspectX / 2f) * escala + pan.x
    val origenY: Float = height / 2f - 0.5f * escala + pan.y

    fun pantalla(lat: Double, lon: Double): Offset {
        val x = ((lon - meta.minLon) / (meta.maxLon - meta.minLon)) * aspectX
        val y = (meta.maxLat - lat) / (meta.maxLat - meta.minLat)
        return Offset(
            x = origenX + x.toFloat() * escala,
            y = origenY + y.toFloat() * escala,
        )
    }
}

private fun relacionAspecto(meta: MapaMeta): Float {
    val latMedia = Math.toRadians((meta.minLat + meta.maxLat) / 2.0)
    val anchoMetros = (meta.maxLon - meta.minLon) * cos(latMedia)
    val altoMetros = meta.maxLat - meta.minLat
    return (anchoMetros / altoMetros).toFloat().coerceAtLeast(0.01f)
}
