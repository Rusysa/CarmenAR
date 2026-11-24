package mx.unacar.carmenaar.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.data.CarmenDataset
import mx.unacar.carmenaar.data.DatasetRepository
import mx.unacar.carmenaar.data.MapRepository
import mx.unacar.carmenaar.sensors.rememberOnline
import mx.unacar.carmenaar.ui.theme.ModoTema
import mx.unacar.carmenaar.domain.CarmenCoverage
import mx.unacar.carmenaar.domain.GeoUtils

import mx.unacar.carmenaar.domain.ShelterLocator
import mx.unacar.carmenaar.sensors.hasLocationPermission
import mx.unacar.carmenaar.sensors.rememberCompassHeading
import mx.unacar.carmenaar.sensors.rememberDeviceLocation
import mx.unacar.carmenaar.ui.theme.CarmenBg
import mx.unacar.carmenaar.ui.theme.CarmenTextDim

private enum class Pantalla {
    INICIO,
    MAPA,
    RADAR,
    REFUGIOS,
    ACERCA,
    AR,
}

@Composable
fun CarmenAppRoot(
    modoTema: ModoTema,
    onModoTemaChange: (ModoTema) -> Unit,
) {
    val context = LocalContext.current
    val resultado = remember { DatasetRepository(context).load() }

    resultado.fold(
        onSuccess = { dataset ->
            CarmenApp(dataset, modoTema, onModoTemaChange)
        },
        onFailure = { error ->
            ErrorScreen(
                mensaje = "No se pudo leer el repositorio local de refugios.",
                detalle = error.message ?: "Error desconocido",
            )
        },
    )
}

@Composable
private fun CarmenApp(
    dataset: CarmenDataset,
    modoTema: ModoTema,
    onModoTemaChange: (ModoTema) -> Unit,
) {
    val context = LocalContext.current
    val mapaEstado = remember { MapaEstado(MapRepository(context)) }
    val enLinea = rememberOnline()

    var pantalla by rememberSaveable { mutableStateOf(Pantalla.INICIO.name) }
    var reintentoPreparacion by remember { mutableIntStateOf(0) }
    LaunchedEffect(enLinea, reintentoPreparacion) {
        mapaEstado.prepararOffline(enLinea)
    }

    var permisoUbicacion by remember { mutableStateOf(hasLocationPermission(context)) }
    val lanzadorPermisos = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { concesiones ->
        permisoUbicacion = hasLocationPermission(context) || concesiones.values.any { it }
    }

    LaunchedEffect(Unit) {
        if (!permisoUbicacion) {
            lanzadorPermisos.launch(
                arrayOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    // --- Realidad aumentada: disponibilidad de ARCore y permiso de camara ---
    var arAviso by remember { mutableStateOf<String?>(null) }
    var permisoCamara by remember {
        mutableStateOf(
            context.checkSelfPermission(android.Manifest.permission.CAMERA) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED,
        )
    }
    val lanzadorCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { concedido ->
        permisoCamara = concedido
        if (concedido) {
            pantalla = Pantalla.AR.name
        } else {
            arAviso = "Sin permiso de camara no es posible mostrar la vista de realidad " +
                "aumentada. Puedes seguir usando la brujula y el mapa 2D."
        }
    }

    fun intentarAbrirAr() {
        // La comprobación síncrona puede devolver UNKNOWN_CHECKING y rechazar
        // por error un teléfono compatible en su primer intento.
        com.google.ar.core.ArCoreApk.getInstance().checkAvailabilityAsync(context) { disponibilidad ->
            when {
                disponibilidad.isSupported -> {
                    permisoCamara = context.checkSelfPermission(android.Manifest.permission.CAMERA) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (permisoCamara) pantalla = Pantalla.AR.name
                    else lanzadorCamara.launch(android.Manifest.permission.CAMERA)
                    // SceneView solicita instalar/actualizar ARCore cuando hace falta.
                }
                disponibilidad.isUnknown -> arAviso =
                    "No se pudo comprobar ARCore. Revisa tu conexión y vuelve a intentar."
                else -> arAviso =
                    "Este dispositivo no es compatible con ARCore. Puedes usar el mapa y la brújula."
            }
        }
    }

    val ubicacion = rememberDeviceLocation(
        enabled = true,
        permissionGranted = permisoUbicacion,
    )
    val heading by rememberCompassHeading()


    // Colonia cercana para etiquetas y consulta demostrativa sin señal; nunca sustituye al marcador GPS.
    val coloniaAuto = remember(ubicacion.lat, ubicacion.lon, dataset) {
        val lat = ubicacion.lat
        val lon = ubicacion.lon
        if (lat == null || lon == null) {
            null
        } else {
            dataset.colonias
                .map { colonia ->
                    colonia to GeoUtils.distanceMeters(lat, lon, colonia.lat, colonia.lon)
                }
                .minByOrNull { it.second }
        }
    }
    val colonia = coloniaAuto?.first ?: dataset.colonia("centro")

    // La cobertura limita el catálogo, nunca debe sustituir una posición GPS real.
    val fueraDeArea = ubicacion.lat != null && ubicacion.lon != null &&
        !CarmenCoverage.dentroDelArea(ubicacion.lat, ubicacion.lon)
    val usandoOrigenColonia = !ubicacion.hasUsableFix
    val origenLat = if (usandoOrigenColonia) colonia.lat else ubicacion.lat!!
    val origenLon = if (usandoOrigenColonia) colonia.lon else ubicacion.lon!!


    val cercanos = remember(origenLat, origenLon, dataset) {
        ShelterLocator.ordenar(origenLat, origenLon, dataset.refugios)
    }
    val cercano = if (ubicacion.hasUsableFix) cercanos.firstOrNull() else null
    val pantallaActual = runCatching { Pantalla.valueOf(pantalla) }.getOrDefault(Pantalla.INICIO)

    BackHandler(enabled = pantallaActual != Pantalla.INICIO) {
        pantalla = Pantalla.INICIO.name
    }

    when (pantallaActual) {
        Pantalla.AR -> ArScreen(
            cercano = cercano,
            heading = heading,
            origenEsReal = !usandoOrigenColonia,
            onBack = { pantalla = Pantalla.INICIO.name },
        )

        else -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CarmenBg)
                .safeDrawingPadding(),
        ) {
            when (pantallaActual) {
                Pantalla.INICIO -> HomeScreen(
                    ubicacion = ubicacion,
                    fueraDeArea = fueraDeArea,
                    heading = heading,
                    cercano = cercano,

                    onSolicitarUbicacion = {
                        lanzadorPermisos.launch(
                            arrayOf(
                                android.Manifest.permission.ACCESS_FINE_LOCATION,
                                android.Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },

                    onAbrirAr = { intentarAbrirAr() },
                    onAbrirMapa = { pantalla = Pantalla.MAPA.name },
                    onAbrirRadar = { pantalla = Pantalla.RADAR.name },
                    onAbrirRefugios = { pantalla = Pantalla.REFUGIOS.name },
                    onAbrirAcerca = { pantalla = Pantalla.ACERCA.name },
                    enLinea = enLinea,
                    mapaOfflineListo = mapaEstado.hayDescarga,
                    modoTema = modoTema,
                    onModoTemaChange = onModoTemaChange,
                )

                Pantalla.MAPA -> MapScreen(
                    refugios = cercanos,
                    colonias = dataset.colonias,
                    coloniaActualId = colonia.id,
                    heading = heading,
                    estado = mapaEstado,
                    ubicacion = ubicacion,
                    onSolicitarUbicacion = {
                        lanzadorPermisos.launch(arrayOf(
                            android.Manifest.permission.ACCESS_FINE_LOCATION,
                            android.Manifest.permission.ACCESS_COARSE_LOCATION,
                        ))
                    },
                    onBack = { pantalla = Pantalla.INICIO.name },
                )

                Pantalla.RADAR -> RadarScreen(
                    refugios = cercanos,
                    heading = heading,
                    usandoOrigenColonia = usandoOrigenColonia,
                    onBack = { pantalla = Pantalla.INICIO.name },
                )

                Pantalla.REFUGIOS -> SheltersScreen(
                    refugios = cercanos,
                    heading = heading,
                    usandoOrigenColonia = usandoOrigenColonia,
                    onBack = { pantalla = Pantalla.INICIO.name },
                )

                Pantalla.ACERCA -> AboutScreen(
                    dataset = dataset,
                    onBack = { pantalla = Pantalla.INICIO.name },
                )

                Pantalla.AR, Pantalla.INICIO -> Unit
            }
        }
    }

    if (enLinea && !mapaEstado.hayDescarga) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Preparación offline obligatoria") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Se ha detectado internet. La app descarga y guarda el mapa de Carmen " +
                        "automáticamente para poder orientarte después sin conexión. " +
                        "Se usarán datos móviles si es tu conexión activa. No se puede omitir este paso.")
                    if (mapaEstado.descargando || !mapaEstado.comprobado && mapaEstado.mensaje == null) {
                        LinearProgressIndicator()
                    }
                    mapaEstado.mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                if (!mapaEstado.descargando && mapaEstado.mensaje != null) {
                    TextButton(onClick = { reintentoPreparacion++ }) { Text("Reintentar descarga") }
                }
            },
        )
    }

    if (arAviso != null) {
        AlertDialog(
            onDismissRequest = { arAviso = null },
            title = { Text("Vista AR no disponible") },
            text = { Text(arAviso!!) },
            confirmButton = {
                TextButton(
                    onClick = {
                        arAviso = null
                        pantalla = Pantalla.RADAR.name
                    },
                ) {
                    Text("Usar brujula")
                }
            },
            dismissButton = {
                TextButton(onClick = { arAviso = null }) {
                    Text("Cerrar")
                }
            },
        )
    }
}

@Composable
private fun ErrorScreen(mensaje: String, detalle: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CarmenBg)
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "CarmenAR",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = mensaje,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = detalle,
            style = MaterialTheme.typography.bodyMedium,
            color = CarmenTextDim,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Reinstala la aplicacion o verifica que el archivo " +
                "assets/refugios_carmen.json exista.",
            style = MaterialTheme.typography.labelSmall,
            color = CarmenTextDim,
            textAlign = TextAlign.Center,
        )
    }
}
