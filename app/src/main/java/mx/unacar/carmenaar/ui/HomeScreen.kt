package mx.unacar.carmenaar.ui

import android.content.Intent
import androidx.core.net.toUri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano
import mx.unacar.carmenaar.sensors.DeviceLocation
import mx.unacar.carmenaar.ui.components.BearingDial
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.GpsBadge
import mx.unacar.carmenaar.ui.components.SectionLabel
import mx.unacar.carmenaar.ui.components.SeaLevelNoticeCard
import mx.unacar.carmenaar.ui.theme.CarmenAccent
import mx.unacar.carmenaar.ui.theme.CarmenTextDim
import mx.unacar.carmenaar.ui.theme.CarmenWarning
import mx.unacar.carmenaar.ui.theme.ModoTema

/**
 * Pantalla de inicio: estado de la ubicación, aviso de nivel del mar, refugio más cercano con
 * su dirección, guía por calles resumida y accesos a cámara AR, mapa, brújula y refugios.
 * También tiene el interruptor del asistente y la elección de tema.
 */
@Composable
internal fun HomeScreen(
    ubicacion: DeviceLocation,
    fueraDeArea: Boolean,
    heading: Float?,
    cercano: RefugioCercano?,
    guia: GuiaPeatonal,
    origenManual: Boolean,
    origenLat: Double,
    origenLon: Double,
    onUsarGps: () -> Unit,
    onSolicitarUbicacion: () -> Unit,
    onActualizarUbicacion: () -> Unit,
    onAbrirAr: () -> Unit,
    onAbrirMapa: () -> Unit,
    onAbrirRadar: () -> Unit,
    onAbrirRefugios: () -> Unit,
    onAbrirAcerca: () -> Unit,
    asistenteActivado: Boolean,
    onAsistenteActivadoChange: (Boolean) -> Unit,
    modoTema: ModoTema,
    onModoTemaChange: (ModoTema) -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("CarmenAR", style = MaterialTheme.typography.headlineMedium)
                Text("Orientación hacia refugios de Carmen", color = CarmenTextDim)
            }
            GpsBadge(ubicacion)
        }
        SeaLevelNoticeCard()
        CarmenCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Tu ubicación")
                if (origenManual) {
                    Text("Posición elegida en el mapa", style = MaterialTheme.typography.bodyLarge)
                    guia.calleOrigen?.let {
                        Text("Cerca de $it", style = MaterialTheme.typography.titleMedium, color = CarmenAccent)
                    }
                    Text(formatCoordenadas(origenLat, origenLon), color = CarmenTextDim)
                    OutlinedButton(onClick = onUsarGps) { Text("Usar GPS en su lugar") }
                    OutlinedButton(onClick = onAbrirMapa) { Text("Cambiar punto en el mapa") }
                } else {
                    Text(
                        "El GPS es opcional: también puedes marcar en el mapa dónde estás.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(onClick = onAbrirMapa) { Text("Elegir mi punto en el mapa") }
                    Text(ubicacion.statusMessage, color = CarmenTextDim)
                }
                if (!origenManual && ubicacion.hasFix && ubicacion.permissionGranted) {
                    Text(formatCoordenadas(ubicacion.lat!!, ubicacion.lon!!), color = CarmenTextDim)
                    Text(
                        "Precisión ±${ubicacion.accuracyM?.toInt() ?: "?"} m · ${ubicacion.provider ?: "sensor"}",
                        color = CarmenTextDim,
                    )
                }
                if (fueraDeArea) {
                    Text(
                        "Estás fuera de la cobertura de Carmen. Tu posición es real, pero el catálogo " +
                            "solo contiene refugios de esta ciudad; no busca refugios en tu zona.",
                        color = CarmenWarning,
                    )
                }
                if (!origenManual && (!ubicacion.permissionGranted || !ubicacion.precisePermissionGranted)) {
                    OutlinedButton(onClick = onSolicitarUbicacion) {
                        Text(if (ubicacion.permissionGranted) "Activar permiso preciso" else "Permitir ubicación")
                    }
                    if (!ubicacion.permissionGranted) {
                        TextButton(onClick = {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                "package:${context.packageName}".toUri()))
                        }) { Text("Permisos de la app") }
                    }
                }
                if (!origenManual) {
                    if (ubicacion.permissionGranted && ubicacion.providersEnabled != false) {
                        TextButton(onClick = onActualizarUbicacion) { Text("Actualizar GPS") }
                    }
                    TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }) { Text("Abrir ajustes GPS") }
                }
            }
        }
        CarmenCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Refugio más cercano a tu posición")
                if (cercano != null) {
                    Text(cercano.refugio.nombre, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${GeoUtils.formatDistance(cercano.distanciaM)} en línea recta",
                        style = MaterialTheme.typography.titleMedium, color = CarmenAccent,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BearingDial(
                            relativeBearing = heading?.let {
                                GeoUtils.relativeBearing(cercano.rumboGrados, it.toDouble()).toFloat()
                            },
                            modifier = Modifier.size(56.dp), color = CarmenAccent,
                        )
                        Text(instruccionDeGiro(cercano.rumboGrados, heading), Modifier.padding(start = 12.dp))
                    }
                    val ruta = guia.ruta
                    if (ruta != null && guia.guiaActiva) {
                        SectionLabel("Guía por calles")
                        guia.origenDescripcion()?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = CarmenTextDim)
                        }
                        Text(guia.indicacionActual(), style = MaterialTheme.typography.bodyLarge)
                        if (!ruta.llegada) {
                            Text(
                                formatDistanciaYTiempo(ruta.metros) + " por calles",
                                style = MaterialTheme.typography.bodyMedium, color = CarmenAccent,
                            )
                        }
                        ruta.rumbo?.let { rumbo ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BearingDial(
                                    relativeBearing = heading?.let {
                                        GeoUtils.relativeBearing(rumbo, it.toDouble()).toFloat()
                                    },
                                    modifier = Modifier.size(40.dp), color = CarmenAccent,
                                )
                                Text(
                                    "Primer tramo: ${instruccionDeGiro(rumbo, heading)}",
                                    Modifier.padding(start = 12.dp),
                                )
                            }
                        }
                        TextButton(onClick = onAbrirMapa) { Text("Ver todos los pasos en el mapa") }
                    } else if (guia.mensaje.isNotBlank() && guia.ruta == null) {
                        Text(guia.mensaje, style = MaterialTheme.typography.bodySmall, color = CarmenTextDim)
                    }
                } else if (fueraDeArea) {
                    Text("El mapa y la guía cubren únicamente Ciudad del Carmen.")
                } else {
                    Text("Activa el GPS o marca tu punto en el mapa para ver el refugio más cercano. No se sustituye tu posición por una colonia.")
                }
                Text("Verifica con Protección Civil que la sede esté habilitada. No es una ruta peatonal segura garantizada.",
                    color = CarmenTextDim, style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(onClick = onAbrirAr, modifier = Modifier.fillMaxWidth()) {
            Text("Orientación con cámara")
        }
        Text("Flechas de evacuación basadas en rutas peatonales. Sin simulación ni volumen de agua.",
            color = CarmenTextDim)
        OutlinedButton(onClick = onAbrirMapa, modifier = Modifier.fillMaxWidth()) { Text("Mapa y mi posición") }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onAbrirRadar, modifier = Modifier.weight(1f)) { Text("Brújula") }
            OutlinedButton(onClick = onAbrirRefugios, modifier = Modifier.weight(1f)) { Text("Refugios") }
        }
        CarmenCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Mapas sin conexión")
                Text("El mapa, las rutas peatonales y los refugios de Ciudad del Carmen están incluidos. No necesitas descargar nada.")
            }
        }
        SectionLabel("Apariencia")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModoTema.entries.forEach { modo ->
                FilterChip(selected = modo == modoTema, onClick = { onModoTemaChange(modo) },
                    label = { Text(modo.etiqueta) })
            }
        }
        CarmenCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Función opcional")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Asistente de ruta (OpenRouter)", style = MaterialTheme.typography.titleMedium)
                        Text("Actívalo para mostrar el micrófono dentro de la vista AR. Requiere Internet; la clave ya viene configurada.",
                            color = CarmenTextDim, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = asistenteActivado,
                        onCheckedChange = onAsistenteActivadoChange,
                    )
                }
            }
        }
        TextButton(onClick = onAbrirAcerca) { Text("Fuentes y aviso importante") }
        Spacer(Modifier.height(8.dp))
    }
}
