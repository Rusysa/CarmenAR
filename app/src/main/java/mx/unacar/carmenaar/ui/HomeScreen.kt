package mx.unacar.carmenaar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.data.CarmenDataset
import mx.unacar.carmenaar.data.Colonia
import mx.unacar.carmenaar.data.Escenario
import mx.unacar.carmenaar.domain.EvaluacionRiesgo
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano
import mx.unacar.carmenaar.sensors.DeviceLocation
import mx.unacar.carmenaar.ui.components.BearingDial
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.ConexionBadge
import mx.unacar.carmenaar.ui.components.SectionLabel
import mx.unacar.carmenaar.ui.components.StatusPill
import mx.unacar.carmenaar.ui.theme.CarmenAccent
import mx.unacar.carmenaar.ui.theme.CarmenPrimary
import mx.unacar.carmenaar.ui.theme.CarmenTextDim
import mx.unacar.carmenaar.ui.theme.CarmenWarning
import mx.unacar.carmenaar.ui.theme.ModoTema
import mx.unacar.carmenaar.ui.theme.riesgoColor
import mx.unacar.carmenaar.ui.theme.riesgoContainer

@Composable
fun HomeScreen(
    dataset: CarmenDataset,
    riesgo: EvaluacionRiesgo,
    escenario: Escenario,
    colonia: Colonia,
    ubicacion: DeviceLocation,
    usandoOrigenColonia: Boolean,
    fueraDeArea: Boolean,
    heading: Float?,
    cercano: RefugioCercano?,
    permisoUbicacion: Boolean,
    onSolicitarUbicacion: () -> Unit,
    onEscenarioChange: (String) -> Unit,
    onColoniaChange: (String?) -> Unit,
    onAbrirAr: () -> Unit,
    onAbrirMapa: () -> Unit,
    onAbrirRadar: () -> Unit,
    onAbrirRefugios: () -> Unit,
    onAbrirAcerca: () -> Unit,
    enLinea: Boolean,
    modoTema: ModoTema,
    onModoTemaChange: (ModoTema) -> Unit,
) {
    val color = riesgoColor(riesgo.nivel)
    val textoPrincipal = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        // Encabezado ---------------------------------------------------------
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CarmenAR",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "Ciudad del Carmen, Campeche",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CarmenTextDim,
                )
            }
            ConexionBadge(enLinea = enLinea)
        }

        Spacer(Modifier.height(18.dp))

        // Tarjeta principal de riesgo ---------------------------------------
        CarmenCard(borderColor = color.copy(alpha = 0.55f), color = riesgoContainer(riesgo.nivel)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = "Nivel de alerta ${escenario.nivelAlerta}/4",
                        color = color,
                    )
                    Spacer(Modifier.weight(1f))
                    StatusPill(
                        text = "Simulacion",
                        color = CarmenTextDim,
                        filled = false,
                    )
                }

                Spacer(Modifier.height(18.dp))
                SectionLabel("Tirante de agua estimado")
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatTirante(riesgo.tiranteM),
                        style = MaterialTheme.typography.displayLarge,
                        color = color,
                    )
                    Text(
                        text = "m",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CarmenTextDim,
                        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                    )
                }

                Text(
                    text = riesgo.titulo,
                    style = MaterialTheme.typography.titleLarge,
                    color = textoPrincipal,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${colonia.nombre} · ${riesgo.detalle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textoPrincipal.copy(alpha = 0.75f),
                )

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(14.dp))

                SectionLabel("Escenario precargado")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dataset.escenarios.forEach { item ->
                        FilterChip(
                            selected = item.id == escenario.id,
                            onClick = { onEscenarioChange(item.id) },
                            label = { Text(item.nombre) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.Transparent,
                                labelColor = textoPrincipal.copy(alpha = 0.72f),
                                selectedContainerColor = color.copy(alpha = 0.24f),
                                selectedLabelColor = color,
                            ),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(8.dp)
                            .background(color, CircleShape),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = riesgo.recomendacion,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textoPrincipal.copy(alpha = 0.9f),
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Ubicacion y colonia -------------------------------------------------
        CarmenCard {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel(
                        when {
                            fueraDeArea -> "Fuera del area de cobertura"
                            usandoOrigenColonia -> "Ubicacion simulada"
                            else -> "Ubicacion del dispositivo"
                        },
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(
                        text = when {
                            fueraDeArea -> "COLONIA"
                            usandoOrigenColonia -> "DEMO"
                            else -> "GPS"
                        },
                        color = if (usandoOrigenColonia) CarmenWarning else CarmenAccent,
                        filled = false,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        fueraDeArea -> "Tu GPS esta fuera de Ciudad del Carmen. " +
                            "La ruta se calcula desde el centro de la colonia seleccionada."
                        !permisoUbicacion -> "Sin permiso de ubicacion. Puedes elegir la colonia manualmente."
                        ubicacion.isStale || ubicacion.providersEnabled == false -> ubicacion.statusMessage
                        ubicacion.hasFix -> "Precision ±${ubicacion.accuracyM?.toInt() ?: 0} m · ${ubicacion.provider ?: "sensor"}"
                        else -> "Buscando senal GPS. Mientras tanto se usa el centro de la colonia."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CarmenTextDim,
                )
                if (ubicacion.hasFix) {
                    Text(
                        text = formatCoordenadas(ubicacion.lat!!, ubicacion.lon!!),
                        style = MaterialTheme.typography.labelSmall,
                        color = CarmenTextDim,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (heading != null) {
                    Text(
                        text = "Encabezado del telefono: ${formatRumbo(heading.toDouble())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CarmenPrimary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!permisoUbicacion) {
                        Button(
                            onClick = onSolicitarUbicacion,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Permitir ubicacion")
                        }
                    }
                    ColoniaSelector(
                        dataset = dataset,
                        colonia = colonia,
                        onColoniaChange = onColoniaChange,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Refugio mas cercano -------------------------------------------------
        if (cercano != null) {
            CarmenCard {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BearingDial(
                        relativeBearing = heading?.let {
                            GeoUtils.relativeBearing(cercano.rumboGrados, it.toDouble()).toFloat()
                        },
                        modifier = Modifier.size(68.dp),
                        color = CarmenAccent,
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        SectionLabel(if (usandoOrigenColonia) {
                            "Más cercano · demo desde colonia"
                        } else {
                            "Más cercano a tu ubicación"
                        })
                        Text(
                            text = cercano.refugio.nombre,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = GeoUtils.formatDistance(cercano.distanciaM) +
                                " · ${GeoUtils.walkingMinutes(cercano.distanciaM)} min caminando",
                            style = MaterialTheme.typography.labelLarge,
                            color = CarmenAccent,
                        )
                        Text(
                            text = if (usandoOrigenColonia) {
                                "Sin posición GPS válida en cobertura; referencia de demostración."
                            } else {
                                "Selección automática · " + instruccionDeGiro(cercano.rumboGrados, heading)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = CarmenTextDim,
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }

        // Acciones ------------------------------------------------------------
        Button(
            onClick = onAbrirAr,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CarmenPrimary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Text(
                text = "Abrir vista de realidad aumentada",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "Requiere camara y ARCore. Si tu equipo no es compatible, usa la brujula.",
            style = MaterialTheme.typography.labelSmall,
            color = CarmenTextDim,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = onAbrirMapa,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text("Mapa de refugios y calles")
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onAbrirRadar,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Brujula")
            }
            OutlinedButton(
                onClick = onAbrirRefugios,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Refugios")
            }
        }

        Spacer(Modifier.height(22.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Consulta datos en linea cuando hay internet. Descarga el mapa desde la " +
                "pantalla de mapa para usarlo sin conexion.",
            style = MaterialTheme.typography.labelSmall,
            color = CarmenTextDim,
        )
        Spacer(Modifier.height(10.dp))
        SectionLabel("Apariencia")
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModoTema.entries.forEach { modo ->
                FilterChip(
                    selected = modo == modoTema,
                    onClick = { onModoTemaChange(modo) },
                    label = { Text(modo.etiqueta) },
                )
            }
        }
        TextButton(onClick = onAbrirAcerca) {
            Text("Metodologia y aviso importante")
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ColoniaSelector(
    dataset: CarmenDataset,
    colonia: Colonia,
    onColoniaChange: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Colonia: ${colonia.nombre.removePrefix("Col. ")} ▾")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("Automatica (GPS)") },
                onClick = {
                    expanded = false
                    onColoniaChange(null)
                },
            )
            dataset.colonias.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.nombre) },
                    onClick = {
                        expanded = false
                        onColoniaChange(item.id)
                    },
                )
            }
        }
    }
}
