package mx.unacar.carmenaar.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.ui.theme.CarmenAccent
import mx.unacar.carmenaar.ui.theme.CarmenOutline
import mx.unacar.carmenaar.ui.theme.CarmenPrimary
import mx.unacar.carmenaar.ui.theme.CarmenSurface
import mx.unacar.carmenaar.ui.theme.CarmenTextDim
import kotlin.math.cos
import kotlin.math.sin

/** Tarjeta base con borde sutil, usada en todas las pantallas. */
@Composable
fun CarmenCard(
    modifier: Modifier = Modifier,
    color: Color = CarmenSurface,
    borderColor: Color = CarmenOutline.copy(alpha = 0.6f),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(20.dp)),
        color = color,
        shape = RoundedCornerShape(20.dp),
        content = content,
    )
}

/** Título pequeño en mayúsculas que separa secciones dentro de una tarjeta. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = CarmenTextDim,
    )
}

/** Etiqueta redondeada para datos cortos (capacidad, accesible, estado). */
@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
) {
    Box(
        modifier = modifier
            .background(
                color = if (filled) color.copy(alpha = 0.16f) else Color.Transparent,
                shape = CircleShape,
            )
            .border(
                width = 1.dp,
                color = if (filled) Color.Transparent else color.copy(alpha = 0.7f),
                shape = CircleShape,
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Encabezado con boton de regreso opcional. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack) {
                Text("←", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.width(4.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CarmenTextDim,
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * Brujula compacta: muestra el rumbo relativo al refugio.
 * `relativeBearing` positivo = a la derecha del usuario.
 */
@Composable
fun BearingDial(
    relativeBearing: Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            color = color.copy(alpha = 0.18f),
            radius = radius,
            center = center,
        )
        drawCircle(
            color = color.copy(alpha = 0.45f),
            radius = radius - 1.dp.toPx(),
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
        )
        // Marcas cardinales
        for (i in 0 until 12) {
            val angle = Math.toRadians(i * 30.0)
            val outer = radius - 3.dp.toPx()
            val inner = if (i % 3 == 0) radius - 10.dp.toPx() else radius - 6.dp.toPx()
            drawLine(
                color = color.copy(alpha = if (i % 3 == 0) 0.7f else 0.3f),
                start = Offset(
                    center.x + (sin(angle) * inner).toFloat(),
                    center.y - (cos(angle) * inner).toFloat(),
                ),
                end = Offset(
                    center.x + (sin(angle) * outer).toFloat(),
                    center.y - (cos(angle) * outer).toFloat(),
                ),
                strokeWidth = 1.dp.toPx(),
            )
        }

        if (relativeBearing == null) {
            drawCircle(
                color = color.copy(alpha = 0.5f),
                radius = 3.dp.toPx(),
                center = center,
            )
        } else {
            rotate(degrees = relativeBearing, pivot = center) {
                val arrow = Path().apply {
                    moveTo(center.x, center.y - radius * 0.72f)
                    lineTo(center.x + radius * 0.28f, center.y + radius * 0.30f)
                    lineTo(center.x, center.y + radius * 0.14f)
                    lineTo(center.x - radius * 0.28f, center.y + radius * 0.30f)
                    close()
                }
                drawPath(arrow, color = color)
            }
        }
        drawCircle(color = color, radius = 2.5.dp.toPx(), center = center)
    }
}

/** Flecha pequena para listas; 0 grados = hacia arriba (norte). */
@Composable
fun BearingArrow(
    rotationDegrees: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.rotate(rotationDegrees)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w / 2f, 0f)
            lineTo(w * 0.9f, h * 0.62f)
            lineTo(w / 2f, h * 0.46f)
            lineTo(w * 0.1f, h * 0.62f)
            close()
        }
        drawPath(path, color = color)
        drawLine(
            color = color.copy(alpha = 0.5f),
            start = Offset(w / 2f, h * 0.5f),
            end = Offset(w / 2f, h),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** Describe la disponibilidad de la ubicación del dispositivo, no la red de internet. */
@Composable
fun GpsBadge(ubicacion: mx.unacar.carmenaar.sensors.DeviceLocation, modifier: Modifier = Modifier) {
    val (etiqueta, color) = when {
        ubicacion.hasFix && ubicacion.permissionGranted && ubicacion.providersEnabled != false &&
            !ubicacion.isStale -> "GPS · Conectado" to CarmenAccent
        ubicacion.permissionGranted && ubicacion.providersEnabled != false &&
            ubicacion.isListening && !ubicacion.acquisitionTimedOut && !ubicacion.isStale ->
            "Buscando GPS" to CarmenPrimary
        else -> "GPS · Sin conexión" to CarmenTextDim
    }
    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.12f), CircleShape)
            .border(1.dp, color.copy(alpha = 0.4f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(color, CircleShape),
        )
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Mensaje centrado para listas sin elementos. */
@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = CarmenTextDim,
            textAlign = TextAlign.Center,
        )
    }
}
