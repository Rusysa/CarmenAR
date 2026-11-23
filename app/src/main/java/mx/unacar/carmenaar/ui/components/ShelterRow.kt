package mx.unacar.carmenaar.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano
import mx.unacar.carmenaar.ui.formatDistanciaYTiempo
import mx.unacar.carmenaar.ui.formatRumbo
import mx.unacar.carmenaar.ui.theme.CarmenAccent
import mx.unacar.carmenaar.ui.theme.CarmenOutline
import mx.unacar.carmenaar.ui.theme.CarmenPrimary
import mx.unacar.carmenaar.ui.theme.CarmenSurfaceHigh
import mx.unacar.carmenaar.ui.theme.CarmenTextDim

/** Fila reutilizable de refugio con distancia, rumbo y flecha relativa al usuario. */
@Composable
fun ShelterRow(
    item: RefugioCercano,
    heading: Float?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val relativo = heading?.let {
        GeoUtils.relativeBearing(item.rumboGrados, it.toDouble()).toFloat()
    }
    val accent = if (selected) CarmenPrimary else CarmenAccent

    CarmenCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = if (selected) CarmenPrimary.copy(alpha = 0.10f) else CarmenSurfaceHigh.copy(alpha = 0.55f),
        borderColor = if (selected) CarmenPrimary.copy(alpha = 0.55f) else CarmenOutline.copy(alpha = 0.4f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BearingArrow(
                rotationDegrees = relativo ?: item.rumboGrados.toFloat(),
                color = accent,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.refugio.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${GeoUtils.formatDistance(item.distanciaM)} · ${formatRumbo(item.rumboGrados)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                )
                Text(
                    text = formatDistanciaYTiempo(item.distanciaM),
                    style = MaterialTheme.typography.labelSmall,
                    color = CarmenTextDim,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                StatusPill(text = "Cap. ${item.refugio.capacidad}", color = CarmenTextDim, filled = false)
                Spacer(Modifier.height(6.dp))
                if (item.refugio.accesible) {
                    StatusPill(text = "Accesible", color = CarmenAccent, filled = true)
                }
                Spacer(Modifier.height(4.dp))
                StatusPill(
                    text = if (item.refugio.estadoOperativo == "referencia_publica") "Referencia real" else "Conceptual",
                    color = if (item.refugio.estadoOperativo == "referencia_publica") CarmenPrimary else CarmenTextDim,
                    filled = false,
                )
            }
        }
    }
}

/** Detalle extendido del refugio seleccionado. */
@Composable
fun ShelterDetailCard(item: RefugioCercano, modifier: Modifier = Modifier) {
    CarmenCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SectionLabel("Refugio seleccionado")
            Text(item.refugio.nombre, style = MaterialTheme.typography.titleLarge)
            Text(item.refugio.direccion, style = MaterialTheme.typography.bodyMedium, color = CarmenTextDim)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(text = item.refugio.tipo, color = Color(0xFF9CC9FF), filled = false)
                StatusPill(
                    text = "Cap. ${item.refugio.capacidad}",
                    color = CarmenTextDim,
                    filled = false,
                )
                if (item.refugio.accesible) {
                    StatusPill(text = "Accesible", color = CarmenAccent)
                }
            }
            Text(
                text = "${GeoUtils.formatDistance(item.distanciaM)} al ${formatRumbo(item.rumboGrados)}",
                style = MaterialTheme.typography.bodyMedium,
                color = CarmenPrimary,
            )
            if (item.refugio.notas.isNotBlank()) {
                Text(
                    text = item.refugio.notas,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CarmenTextDim,
                )
            }
            if (item.refugio.fuente.isNotBlank()) {
                Text(
                    text = "Fuente: ${item.refugio.fuente}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CarmenPrimary,
                )
            }
        }
    }
}

/** Etiqueta compacta de tipo/dato. */
@Composable
fun MiniTag(text: String, color: Color = CarmenTextDim) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .clickable(enabled = false) { }
            .padding(end = 4.dp),
    )
}
