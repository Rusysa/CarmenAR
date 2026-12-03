package mx.unacar.carmenaar.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import mx.unacar.carmenaar.domain.ShelterLocator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.ScreenHeader
import mx.unacar.carmenaar.ui.components.SectionLabel
import mx.unacar.carmenaar.ui.components.ShelterDetailCard
import mx.unacar.carmenaar.ui.components.ShelterRow
import mx.unacar.carmenaar.ui.components.StatusPill
import mx.unacar.carmenaar.ui.theme.CarmenAccent
import mx.unacar.carmenaar.ui.theme.CarmenBg
import mx.unacar.carmenaar.ui.theme.CarmenOutline
import mx.unacar.carmenaar.ui.theme.CarmenPrimary
import mx.unacar.carmenaar.ui.theme.CarmenSurfaceHigh
import mx.unacar.carmenaar.ui.theme.CarmenText
import mx.unacar.carmenaar.ui.theme.CarmenTextDim
import mx.unacar.carmenaar.ui.theme.CarmenWarning
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * Brújula/radar: dibuja los refugios alrededor del usuario según su distancia y rumbo en línea
 * recta, girando con la brújula del teléfono. Muestra la indicación por calles si hay guía activa.
 */
@Composable
internal fun RadarScreen(
    refugios: List<RefugioCercano>,
    heading: Float?,
    usandoOrigenColonia: Boolean,
    guia: GuiaPeatonal,
    destinoRuta: String?,
    seleccionManualId: String?,
    onSeleccionarRefugio: (String?) -> Unit,
    onBack: () -> Unit,
) {
    val seleccionado = ShelterLocator.seleccionar(refugios, seleccionManualId)
    val alcanceM = remember(refugios) {
        val max = refugios.maxOfOrNull { it.distanciaM } ?: 1000.0
        (ceil(max / 500.0) * 500.0).coerceAtLeast(1000.0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CarmenBg),
    ) {
        ScreenHeader(
            title = "Brujula y mapa",
            subtitle = "Radar local con norte arriba",
            onBack = onBack,
            trailing = {
                StatusPill(
                    text = heading?.let { "${it.toInt()}°" } ?: "sin brujula",
                    color = if (heading != null) CarmenPrimary else CarmenTextDim,
                    filled = false,
                )
            },
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                CarmenCard {
                    Column(Modifier.padding(14.dp)) {
                        SectionLabel("Guía por calles")
                        destinoRuta?.let { Text(it) }
                        val ruta = guia.ruta
                        if (ruta == null) Text(guia.mensaje)
                        else {
                            guia.avisoUbicacion?.let { Text(it, color = CarmenWarning) }
                            if (guia.guiaActiva) {
                                guia.origenDescripcion()?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall, color = CarmenTextDim)
                                }
                                Text(guia.indicacionActual())
                                ruta.rumbo?.let { Text(instruccionDeGiro(it, heading)) }
                                if (!ruta.llegada) Text("${GeoUtils.formatDistance(ruta.metros)} por calles")
                            } else Text("Vista previa · ${GeoUtils.formatDistance(ruta.metros)} por calles")
                        }
                        Text("El radar inferior solo muestra distancias en línea recta.",
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            if (usandoOrigenColonia) {
                item {
                    CarmenCard {
                        Text(
                            text = "Ubicacion simulada: el radar usa el centro de la colonia seleccionada.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CarmenWarning,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            item {
                RadarCanvas(
                    refugios = refugios,
                    heading = heading,
                    seleccionadoId = seleccionado?.refugio?.id,
                    alcanceM = alcanceM,
                    onSelect = onSeleccionarRefugio,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                )
            }

            item {
                Text(
                    text = "Toca un punto para ver el refugio. Anillo exterior: ${GeoUtils.formatDistance(alcanceM)}.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CarmenTextDim,
                )
            }

            item {
                SectionLabel(when {
                    seleccionManualId != null -> "Consulta manual"
                    usandoOrigenColonia -> "Más cercano · demo desde colonia"
                    else -> "Más cercano · ubicación del dispositivo"
                })
                if (seleccionManualId != null) {
                    TextButton(onClick = { onSeleccionarRefugio(null) }) { Text("Automático") }
                }
            }

            if (seleccionado != null) {
                item {
                    ShelterDetailCard(seleccionado)
                }
            }

            item {
                SectionLabel("Refugios ordenados por distancia")
            }

            items(refugios, key = { it.refugio.id }) { item ->
                ShelterRow(
                    item = item,
                    heading = heading,
                    selected = item.refugio.id == seleccionado?.refugio?.id,
                    onClick = { onSeleccionarRefugio(item.refugio.id) },
                )
            }

            item {
                Text(
                    text = "Datos de demostracion. Verifica la ubicacion de los refugios con Proteccion Civil.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CarmenTextDim,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

/** Radar circular con anillos de distancia; cada refugio es un punto que se puede tocar. */
@Composable
private fun RadarCanvas(
    refugios: List<RefugioCercano>,
    heading: Float?,
    seleccionadoId: String?,
    alcanceM: Double,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cOutline = CarmenOutline
    val cDim = CarmenTextDim
    val cPrimary = CarmenPrimary
    val cAccent = CarmenAccent
    val cBg = CarmenBg
    val cText = CarmenText
    val paint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
            typeface = android.graphics.Typeface.create(
                android.graphics.Typeface.DEFAULT,
                android.graphics.Typeface.BOLD,
            )
        }
    }

    Canvas(
        modifier = modifier
            .background(CarmenSurfaceHigh.copy(alpha = 0.35f), CircleShape)
            .padding(10.dp)
            .pointerInput(refugios, alcanceM) {
                detectTapGestures { tap ->
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = minOf(size.width, size.height) / 2f - 20.dp.toPx()
                    val umbral = 34.dp.toPx()
                    val hit = refugios
                        .map { it to puntoEnRadar(center, radius, it.rumboGrados, it.distanciaM, alcanceM) }
                        .minByOrNull { (_, punto) -> (punto - tap).getDistance() }
                    if (hit != null && (hit.second - tap).getDistance() <= umbral) {
                        onSelect(hit.first.refugio.id)
                    }
                }
            },
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) / 2f - 20.dp.toPx()
        val seleccionado = refugios.firstOrNull { it.refugio.id == seleccionadoId }

        // Anillos de distancia
        for (paso in 1..3) {
            val r = radius * paso / 3f
            drawCircle(
                color = cOutline.copy(alpha = 0.55f),
                radius = r,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
            paint.color = cDim.toArgb()
            paint.textSize = 10.sp.toPx()
            paint.textAlign = Paint.Align.LEFT
            val etiqueta = GeoUtils.formatDistance(alcanceM * paso / 3.0)
            drawContext.canvas.nativeCanvas.drawText(
                etiqueta,
                center.x + 5.dp.toPx(),
                center.y - r + 12.sp.toPx(),
                paint,
            )
        }

        // Ejes cardinales
        drawLine(
            color = cOutline.copy(alpha = 0.4f),
            start = Offset(center.x, center.y - radius),
            end = Offset(center.x, center.y + radius),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = cOutline.copy(alpha = 0.4f),
            start = Offset(center.x - radius, center.y),
            end = Offset(center.x + radius, center.y),
            strokeWidth = 1.dp.toPx(),
        )

        paint.textSize = 11.sp.toPx()
        paint.color = cText.copy(alpha = 0.65f).toArgb()
        paint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText("N", center.x, center.y - radius + 14.sp.toPx(), paint)
        drawContext.canvas.nativeCanvas.drawText("S", center.x, center.y + radius - 4.sp.toPx(), paint)
        drawContext.canvas.nativeCanvas.drawText("E", center.x + radius - 4.dp.toPx(), center.y + 4.sp.toPx(), paint)
        drawContext.canvas.nativeCanvas.drawText("O", center.x - radius + 4.dp.toPx(), center.y + 4.sp.toPx(), paint)

        // Linea al refugio seleccionado
        if (seleccionado != null) {
            val punto = puntoEnRadar(
                center,
                radius,
                seleccionado.rumboGrados,
                seleccionado.distanciaM,
                alcanceM,
            )
            drawLine(
                color = cPrimary.copy(alpha = 0.65f),
                start = center,
                end = punto,
                strokeWidth = 2.dp.toPx(),
            )
        }

        // Refugios
        refugios.forEach { item ->
            val punto = puntoEnRadar(center, radius, item.rumboGrados, item.distanciaM, alcanceM)
            val esSeleccionado = item.refugio.id == seleccionadoId
            if (esSeleccionado) {
                drawCircle(
                    color = cPrimary.copy(alpha = 0.30f),
                    radius = 11.dp.toPx(),
                    center = punto,
                )
            }
            drawCircle(
                color = if (esSeleccionado) cPrimary else cAccent,
                radius = if (esSeleccionado) 5.5.dp.toPx() else 4.dp.toPx(),
                center = punto,
            )
            drawCircle(
                color = cText.copy(alpha = 0.75f),
                radius = 1.5.dp.toPx(),
                center = punto,
            )
        }

        // Flecha del dispositivo en el centro
        rotate(degrees = heading ?: 0f, pivot = center) {
            val path = Path().apply {
                moveTo(center.x, center.y - 13.dp.toPx())
                lineTo(center.x + 8.dp.toPx(), center.y + 9.dp.toPx())
                lineTo(center.x, center.y + 4.dp.toPx())
                lineTo(center.x - 8.dp.toPx(), center.y + 9.dp.toPx())
                close()
            }
            drawPath(path, color = cText)
        }
        drawCircle(color = cBg, radius = 2.dp.toPx(), center = center)

        // Etiqueta del refugio seleccionado
        if (seleccionado != null) {
            val punto = puntoEnRadar(center, radius, seleccionado.rumboGrados, seleccionado.distanciaM, alcanceM)
            paint.textSize = 11.sp.toPx()
            paint.textAlign = Paint.Align.CENTER
            paint.color = cText.toArgb()
            val nombre = seleccionado.refugio.nombre.take(22)
            val y = (punto.y - 14.dp.toPx()).coerceAtLeast(14.sp.toPx())
            drawContext.canvas.nativeCanvas.drawText(nombre, punto.x, y, paint)
        }
    }
}

/** Posición en pantalla de un refugio: ángulo = rumbo, radio proporcional a la distancia. */
private fun puntoEnRadar(
    center: Offset,
    radius: Float,
    rumboGrados: Double,
    distanciaM: Double,
    alcanceM: Double,
): Offset {
    val r = (distanciaM / alcanceM).coerceIn(0.0, 1.0).toFloat() * radius
    val rad = Math.toRadians(rumboGrados)
    return Offset(
        x = center.x + sin(rad).toFloat() * r,
        y = center.y - cos(rad).toFloat() * r,
    )
}
