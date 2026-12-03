package mx.unacar.carmenaar.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.ui.theme.CarmenWarning

/** Texto único para que la advertencia diga lo mismo en todas las pantallas. */
const val AVISO_NIVEL_MAR_TITULO = "Solo funciona a nivel del mar"

const val AVISO_NIVEL_MAR_TEXTO =
    "CarmenAR está diseñada exclusivamente para la zona costera de Ciudad del Carmen, " +
        "que se encuentra a nivel del mar. Los refugios, las rutas peatonales y la orientación " +
        "solo son válidos a nivel del mar: en zonas elevadas, montañosas o fuera de la isla " +
        "la información no aplica y no debe usarse para evacuar."

const val AVISO_NIVEL_MAR_CORTO =
    "Solo funciona a nivel del mar (Ciudad del Carmen). En zonas elevadas la guía no aplica."

/** Tarjeta permanente de advertencia, visible en Inicio y en Acerca de. */
@Composable
fun SeaLevelNoticeCard(modifier: Modifier = Modifier) {
    CarmenCard(
        modifier = modifier,
        color = CarmenWarning.copy(alpha = 0.12f),
        borderColor = CarmenWarning.copy(alpha = 0.7f),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🌊  ", style = MaterialTheme.typography.titleMedium)
                Text(
                    AVISO_NIVEL_MAR_TITULO,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CarmenWarning,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(AVISO_NIVEL_MAR_TEXTO, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Diálogo que se muestra al abrir la app hasta que la persona lo confirma. */
@Composable
fun SeaLevelNoticeDialog(onAceptar: () -> Unit) {
    AlertDialog(
        onDismissRequest = { /* Requiere confirmación explícita. */ },
        icon = { Text("🌊", style = MaterialTheme.typography.headlineMedium) },
        title = { Text(AVISO_NIVEL_MAR_TITULO) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AVISO_NIVEL_MAR_TEXTO)
                Text(
                    "Verifica siempre las indicaciones de Protección Civil.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onAceptar) { Text("Entendido") }
        },
    )
}
