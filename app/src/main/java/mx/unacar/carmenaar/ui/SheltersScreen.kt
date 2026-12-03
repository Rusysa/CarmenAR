package mx.unacar.carmenaar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.domain.RefugioCercano
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.ScreenHeader
import mx.unacar.carmenaar.ui.components.ShelterDetailCard
import mx.unacar.carmenaar.ui.components.ShelterRow
import mx.unacar.carmenaar.ui.theme.CarmenBg
import mx.unacar.carmenaar.ui.theme.CarmenTextDim

/** Lista de refugios del catálogo ordenada por cercanía, con detalle del seleccionado. */
@Composable
fun SheltersScreen(
    refugios: List<RefugioCercano>,
    heading: Float?,
    usandoOrigenColonia: Boolean,
    onBack: () -> Unit,
) {
    var seleccionadoId by rememberSaveable { mutableStateOf<String?>(null) }
    val seleccionado = refugios.firstOrNull { it.refugio.id == seleccionadoId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CarmenBg),
    ) {
        ScreenHeader(
            title = "Refugios temporales",
            subtitle = "${refugios.size} puntos precargados en el dispositivo",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (usandoOrigenColonia) {
                item {
                    CarmenCard {
                        Text(
                            text = "Distancias calculadas desde el centro de la colonia seleccionada (modo demostracion).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFFD166),
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            if (seleccionado != null) {
                item {
                    ShelterDetailCard(seleccionado)
                }
            }

            items(refugios, key = { it.refugio.id }) { item ->
                ShelterRow(
                    item = item,
                    heading = heading,
                    selected = item.refugio.id == seleccionadoId,
                    onClick = {
                        seleccionadoId = if (seleccionadoId == item.refugio.id) null else item.refugio.id
                    },
                )
            }

            item {
                Text(
                    text = "Los lugares son referencias publicas reales de Ciudad del Carmen, " +
                        "pero sus coordenadas y estado operativo siguen siendo aproximados. " +
                        "Para un uso real deben validarse con Proteccion Civil municipal.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CarmenTextDim,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}
