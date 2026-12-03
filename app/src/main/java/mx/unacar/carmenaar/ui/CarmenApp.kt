package mx.unacar.carmenaar.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState

import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.data.CarmenDataset
import mx.unacar.carmenaar.data.Coordenada
import mx.unacar.carmenaar.data.DatasetRepository
import mx.unacar.carmenaar.data.MapRepository
import mx.unacar.carmenaar.data.MapaCarmen
import mx.unacar.carmenaar.ui.theme.ModoTema
import mx.unacar.carmenaar.domain.GeoUtils

import mx.unacar.carmenaar.domain.ShelterLocator
import mx.unacar.carmenaar.sensors.hasLocationPermission
import mx.unacar.carmenaar.sensors.hasPreciseLocationPermission
import mx.unacar.carmenaar.sensors.rememberCompassHeading
import mx.unacar.carmenaar.sensors.rememberDeviceLocation
import mx.unacar.carmenaar.ui.components.SeaLevelNoticeDialog
import mx.unacar.carmenaar.ui.theme.CarmenBg
import mx.unacar.carmenaar.ui.theme.CarmenTextDim

private const val PREF_AVISO_NIVEL_MAR = "aviso_nivel_mar_aceptado"

/** Pantallas de la app. Se guardan por nombre para sobrevivir a la rotación. */
private enum class Pantalla {
    INICIO,
    MAPA,
    RADAR,
    REFUGIOS,
    ACERCA,
    AR,
}

/**
 * Raíz de la interfaz: lee el catálogo de refugios incluido en el APK. Sin catálogo no hay
 * nada que orientar, así que muestra un error en lugar de la app.
 */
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

/**
 * Orquestador de la app: concentra el estado compartido y decide qué pantalla mostrar.
 *
 * - Carga el mapa ([MapRepository]) en segundo plano.
 * - Escucha ubicación ([rememberDeviceLocation]) y brújula ([rememberCompassHeading]).
 * - Elige el origen: punto elegido en el mapa > GPS utilizable > colonia de demostración.
 * - Ordena los refugios por cercanía y fija el destino.
 * - Calcula la guía por calles ([rememberGuiaPeatonal]) y la pasa a cada pantalla.
 * - Gestiona permisos de ubicación y cámara, y el aviso de nivel del mar.
 */
@Composable
private fun CarmenApp(
    dataset: CarmenDataset,
    modoTema: ModoTema,
    onModoTemaChange: (ModoTema) -> Unit,
) {
    val context = LocalContext.current
    val mapaResultado by produceState<Result<MapaCarmen>?>(null, context) {
        value = MapRepository(context).load()
    }
    val mapa = mapaResultado?.getOrNull()

    var pantalla by rememberSaveable { mutableStateOf(Pantalla.INICIO.name) }
    var asistenteActivado by rememberSaveable {
        mutableStateOf(
            context.getSharedPreferences("carmen_settings", android.content.Context.MODE_PRIVATE)
                .getBoolean("gemma_assistant_enabled", false),
        )
    }

    // Posición elegida por la persona en el mapa; tiene prioridad sobre el GPS.
    var manualLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var manualLon by rememberSaveable { mutableStateOf<Double?>(null) }
    var destinoId by rememberSaveable { mutableStateOf<String?>(null) }

    var permisoUbicacion by remember { mutableStateOf(hasLocationPermission(context)) }
    var solicitudGps by remember { mutableStateOf(0) }
    val lanzadorPermisos = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { concesiones ->
        permisoUbicacion = hasLocationPermission(context) || concesiones.values.any { it }
    }

    fun solicitarUbicacion() {
        if (hasLocationPermission(context) && !hasPreciseLocationPermission(context)) {
            context.startActivity(Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ))
            return
        }
        lanzadorPermisos.launch(
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    fun actualizarUbicacion() {
        if (hasLocationPermission(context)) solicitudGps++ else solicitarUbicacion()
    }

    // Advertencia de nivel del mar: se muestra al abrir hasta que la persona la confirma.
    val preferencias = remember(context) {
        context.getSharedPreferences("carmen_settings", android.content.Context.MODE_PRIVATE)
    }
    var avisoNivelMarPendiente by rememberSaveable {
        mutableStateOf(!preferencias.getBoolean(PREF_AVISO_NIVEL_MAR, false))
    }

    // Sin GPS utilizable, abrir AR conserva el punto elegido en el mapa para no perder la guía.
    val gpsGuiaDisponible = remember { booleanArrayOf(false) }
    fun prepararOrigenParaAr() {
        if (gpsGuiaDisponible[0]) {
            manualLat = null
            manualLon = null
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
            prepararOrigenParaAr()
            pantalla = Pantalla.AR.name
        } else {
            arAviso = "Sin permiso de camara no es posible mostrar la vista de realidad " +
                "aumentada. Puedes seguir usando la brujula y el mapa 2D."
        }
    }

    fun intentarAbrirAr() {
        // Consultar solo los paquetes instalados, sin comprobación remota de ARCore.
        val arInstalado = try {
            @Suppress("DEPRECATION")
            context.packageManager.getApplicationInfo("com.google.ar.core", 0).enabled
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            false
        }
        if (!arInstalado) {
            arAviso = "La cámara AR requiere Servicios de Google Play para RA ya instalados. " +
                "Esta app no los descarga. Puedes usar el mapa y la brújula sin conexión."
            return
        }
        permisoCamara = context.checkSelfPermission(android.Manifest.permission.CAMERA) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (permisoCamara) {
            prepararOrigenParaAr()
            pantalla = Pantalla.AR.name
        } else lanzadorCamara.launch(android.Manifest.permission.CAMERA)
    }

    val ubicacion = rememberDeviceLocation(
        enabled = true,
        permissionGranted = permisoUbicacion,
        refreshRequest = solicitudGps,
    )
    val heading by rememberCompassHeading()
    gpsGuiaDisponible[0] = ubicacion.canGuideWalking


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

    // Origen real: punto elegido en el mapa o, si no hay, un fix GPS utilizable.
    // Sin ninguno solo se usa la colonia como demostración etiquetada.
    val origenManual = manualLat != null && manualLon != null
    val origenReal = origenManual || ubicacion.hasUsableFix
    val usandoOrigenColonia = !origenReal
    val origenLat = when {
        origenManual -> manualLat!!
        ubicacion.hasUsableFix -> ubicacion.lat!!
        else -> colonia.lat
    }
    val origenLon = when {
        origenManual -> manualLon!!
        ubicacion.hasUsableFix -> ubicacion.lon!!
        else -> colonia.lon
    }
    // La cobertura limita el catálogo, nunca debe sustituir la posición real.
    val fueraDeArea = origenReal && mapa?.meta?.contiene(origenLat, origenLon) == false

    val cercanos = remember(origenLat, origenLon, dataset) {
        ShelterLocator.ordenar(origenLat, origenLon, dataset.refugios)
    }
    val cercano = if (origenReal && !fueraDeArea) cercanos.firstOrNull() else null
    val pantallaActual = runCatching { Pantalla.valueOf(pantalla) }.getOrDefault(Pantalla.INICIO)
    val destino = cercanos.firstOrNull { it.refugio.id == destinoId } ?: cercano
    LaunchedEffect(pantallaActual, destino?.refugio?.id) {
        if (pantallaActual == Pantalla.AR && destinoId == null) destinoId = destino?.refugio?.id
    }
    val guia = rememberGuiaPeatonal(
        mapa = mapa,
        origen = if (origenReal) Coordenada(origenLat, origenLon) else null,
        destino = destino?.refugio,
        manual = origenManual,
        activo = pantallaActual in listOf(Pantalla.INICIO, Pantalla.MAPA, Pantalla.AR, Pantalla.RADAR),
        mapaInvalido = mapaResultado?.isFailure == true,
        gpsEnVivo = !origenManual && ubicacion.canGuideWalking,
        avisoUbicacion = if (origenManual) null else ubicacion.walkingLocationNotice,
    )
    val contextoAsistente = buildString {
        appendLine("Refugio seleccionado: ${destino?.refugio?.nombre ?: "ninguno"}.")
        val ruta = guia.ruta
        if (ruta == null) {
            appendLine("No hay una ruta peatonal calculada. Estado: ${guia.mensaje}")
        } else {
            appendLine("Indicación actual: ${guia.indicacionActual()}")
            if (!ruta.llegada) {
                appendLine("Distancia restante por calles: ${GeoUtils.formatDistance(ruta.metros)}.")
            }
            ruta.pasos.getOrNull(1)?.let {
                appendLine("Indicación posterior: ${it.indicacion}.")
            }
            appendLine(when {
                guia.enVivo -> "Guía calculada con GPS."
                guia.manual -> "Guía calculada desde el punto elegido en el mapa, sin seguimiento GPS."
                else -> "Ruta en vista previa, no es seguimiento GPS."
            })
            guia.calleOrigen?.let { appendLine("Calle más cercana al origen: $it.") }
        }
    }.trim()

    BackHandler(enabled = pantallaActual != Pantalla.INICIO) {
        pantalla = Pantalla.INICIO.name
    }

    when (pantallaActual) {
        Pantalla.AR -> ArScreen(
            cercano = destino,
            guia = guia,
            heading = heading,
            asistenteActivado = asistenteActivado,
            contextoAsistente = contextoAsistente,
            onActualizarUbicacion = { actualizarUbicacion() },
            onSolicitarUbicacion = if (!ubicacion.precisePermissionGranted) ({ solicitarUbicacion() }) else null,
            onUsarGps = if (origenManual && ubicacion.canGuideWalking) ({
                manualLat = null
                manualLon = null
            }) else null,
            mapa = mapa,
            // Solo una posición real (GPS o punto elegido): nunca la colonia de demostración.
            origen = if (origenReal && !fueraDeArea) Coordenada(origenLat, origenLon) else null,
            precisionM = if (origenManual) null else ubicacion.accuracyM,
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
                    guia = guia,
                    origenManual = origenManual,
                    origenLat = origenLat,
                    origenLon = origenLon,
                    onUsarGps = {
                        manualLat = null
                        manualLon = null
                        actualizarUbicacion()
                    },
                    onSolicitarUbicacion = { solicitarUbicacion() },
                    onActualizarUbicacion = { actualizarUbicacion() },

                    onAbrirAr = { intentarAbrirAr() },
                    onAbrirMapa = { pantalla = Pantalla.MAPA.name },
                    onAbrirRadar = { pantalla = Pantalla.RADAR.name },
                    onAbrirRefugios = { pantalla = Pantalla.REFUGIOS.name },
                    onAbrirAcerca = { pantalla = Pantalla.ACERCA.name },
                    asistenteActivado = asistenteActivado,
                    onAsistenteActivadoChange = { activado ->
                        asistenteActivado = activado
                        context.getSharedPreferences("carmen_settings", android.content.Context.MODE_PRIVATE)
                            .edit().putBoolean("gemma_assistant_enabled", activado).apply()
                    },
                    modoTema = modoTema,
                    onModoTemaChange = onModoTemaChange,
                )

                Pantalla.MAPA -> MapScreen(
                    refugios = cercanos,
                    colonias = dataset.colonias,
                    coloniaActualId = colonia.id,
                    heading = heading,
                    mapaResultado = mapaResultado,
                    ubicacion = ubicacion,
                    origenManualLat = manualLat,
                    origenManualLon = manualLon,
                    seleccionManualId = destinoId,
                    onSeleccionarRefugio = { destinoId = it },
                    guia = guia,
                    onAbrirAr = {
                        destinoId = destino?.refugio?.id
                        intentarAbrirAr()
                    },
                    onElegirOrigen = { lat, lon ->
                        manualLat = lat
                        manualLon = lon
                    },
                    onUsarGps = {
                        manualLat = null
                        manualLon = null
                        actualizarUbicacion()
                    },
                    onSolicitarUbicacion = { solicitarUbicacion() },
                    onActualizarUbicacion = { actualizarUbicacion() },
                    onBack = { pantalla = Pantalla.INICIO.name },
                )

                Pantalla.RADAR -> RadarScreen(
                    refugios = cercanos,
                    heading = heading,
                    usandoOrigenColonia = usandoOrigenColonia,
                    guia = guia,
                    destinoRuta = destino?.refugio?.nombre,
                    seleccionManualId = destinoId,
                    onSeleccionarRefugio = { destinoId = it },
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


    if (avisoNivelMarPendiente) {
        SeaLevelNoticeDialog(onAceptar = {
            avisoNivelMarPendiente = false
            preferencias.edit().putBoolean(PREF_AVISO_NIVEL_MAR, true).apply()
        })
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
