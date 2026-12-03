package mx.unacar.carmenaar.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculateCentroidSize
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
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.unacar.carmenaar.data.Colonia
import mx.unacar.carmenaar.data.Coordenada
import mx.unacar.carmenaar.data.MapaCarmen
import mx.unacar.carmenaar.data.MapaMeta
import mx.unacar.carmenaar.sensors.DeviceLocation
import mx.unacar.carmenaar.domain.ShelterLocator
import android.content.Intent
import androidx.core.net.toUri
import java.util.Locale
import android.provider.Settings
import mx.unacar.carmenaar.ui.theme.CarmenWarning
import mx.unacar.carmenaar.ui.theme.LocalCarmenPalette
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RefugioCercano
import mx.unacar.carmenaar.domain.RutaPeatonal
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.ScreenHeader
import mx.unacar.carmenaar.ui.components.SectionLabel
import mx.unacar.carmenaar.ui.components.ShelterDetailCard
import mx.unacar.carmenaar.ui.components.GpsBadge
import mx.unacar.carmenaar.ui.components.BearingDial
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
 * Mapa vectorial y red peatonal incluidos en el APK.
 * Marcador y ranking usan exclusivamente el fix del dispositivo, nunca una colonia.
 * La cartografía de OpenStreetMap se dibuja sin teselas.
 *
 * Muestra la ruta por calles, los pasos y la dirección del primer tramo. En modo "Elegir mi
 * punto" un toque fija el origen manual (útil sin GPS).
 */
@Composable
internal fun MapScreen(
    refugios: List<RefugioCercano>,
    colonias: List<Colonia>,
    coloniaActualId: String,
    heading: Float?,
    mapaResultado: Result<MapaCarmen>?,
    ubicacion: DeviceLocation,
    origenManualLat: Double?,
    origenManualLon: Double?,
    seleccionManualId: String?,
    onSeleccionarRefugio: (String?) -> Unit,
    guia: GuiaPeatonal,
    onAbrirAr: () -> Unit,
    onElegirOrigen: (Double, Double) -> Unit,
    onUsarGps: () -> Unit,
    onSolicitarUbicacion: () -> Unit,
    onActualizarUbicacion: () -> Unit,
    onBack: () -> Unit,
) {
    val mapa = mapaResultado?.getOrNull()
    val context = LocalContext.current
    // La posición elegida en el mapa tiene prioridad; el GPS es opcional.
    val origenManual = origenManualLat != null && origenManualLon != null
    val mostrarGps = !origenManual && ubicacion.hasFix && ubicacion.permissionGranted
    val mostrarOrigen = origenManual || mostrarGps
    val hayOrigen = origenManual || ubicacion.hasUsableFix
    val marcadorLat = if (origenManual) origenManualLat else ubicacion.lat ?: 0.0
    val marcadorLon = if (origenManual) origenManualLon else ubicacion.lon ?: 0.0
    val refugiosMapa = remember(
        refugios, origenManualLat, origenManualLon, ubicacion.lat, ubicacion.lon, ubicacion.hasUsableFix,
    ) {
        if (origenManual) {
            ShelterLocator.ordenar(marcadorLat, marcadorLon, refugios.map { it.refugio })
        } else {
            ordenarRefugiosMapa(refugios, ubicacion)
        }
    }


    var pasosAbiertos by rememberSaveable { mutableStateOf(false) }
    var modoElegir by rememberSaveable { mutableStateOf(false) }
    val seleccionado = if (origenManual) {
        ShelterLocator.seleccionar(refugiosMapa, seleccionManualId)
    } else {
        seleccionarRefugioMapa(refugiosMapa, seleccionManualId, ubicacion)
    }
    val seleccionadoId = seleccionado?.refugio?.id
    var fichaAbierta by remember { mutableStateOf(false) }

    var zoom by rememberSaveable { mutableStateOf(1f) }
    var panX by rememberSaveable { mutableStateOf(0f) }
    var panY by rememberSaveable { mutableStateOf(0f) }
    var seguirGps by rememberSaveable { mutableStateOf(true) }
    var centroLat by rememberSaveable { mutableStateOf<Double?>(null) }
    var centroLon by rememberSaveable { mutableStateOf<Double?>(null) }



    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CarmenBg),
    ) {
        ScreenHeader(
            title = "Mapa de refugios",
            subtitle = "Calles y costa de Ciudad del Carmen",
            onBack = onBack,
            trailing = {
                GpsBadge(ubicacion)
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (origenManual) {
                    Text(
                        text = "Posición elegida en el mapa",
                        style = MaterialTheme.typography.labelMedium,
                        color = CarmenPrimary,
                    )
                    guia.calleOrigen?.let {
                        Text(
                            text = "Cerca de $it",
                            style = MaterialTheme.typography.labelLarge,
                            color = CarmenText,
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.6f, %.6f", marcadorLat, marcadorLon),
                        style = MaterialTheme.typography.labelSmall,
                        color = CarmenTextDim,
                    )
                } else Text(
                    text = ubicacion.statusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = CarmenTextDim,
                )
                if (mostrarGps) {
                    Text(
                        text = String.format(Locale.US, "%.6f, %.6f", marcadorLat, marcadorLon) +
                            " · ${ubicacion.provider ?: "proveedor desconocido"}" +
                            " · ±${ubicacion.accuracyM?.toInt() ?: "?"} m" +
                            " · ${ubicacion.ageMillis?.div(1000) ?: "?"} s",
                        style = MaterialTheme.typography.labelSmall,
                        color = CarmenTextDim,
                    )
                }
                if (!origenManual) Text(
                    text = "GPS: ${estadoProveedor(ubicacion.gpsEnabled)} · " +
                        "Red: ${estadoProveedor(ubicacion.networkEnabled)}" +
                        if (ubicacion.permissionGranted && !ubicacion.precisePermissionGranted) {
                            " · permiso aproximado"
                        } else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = CarmenTextDim,
                )
                if (mostrarGps && mapa != null &&
                    (marcadorLat !in mapa.meta.minLat..mapa.meta.maxLat ||
                        marcadorLon !in mapa.meta.minLon..mapa.meta.maxLon)
                ) {
                    Text(
                        "Ubicación fuera del mapa de Carmen. Pulsa C para ver la ciudad.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CarmenWarning,
                    )
                }
            }
            if (origenManual) {
                TextButton(onClick = onUsarGps) { Text("Usar GPS") }
            } else Column {
                when {
                    !ubicacion.permissionGranted -> {
                        TextButton(onClick = onSolicitarUbicacion) {
                            Text("Permitir ubicación")
                        }
                        TextButton(onClick = {
                            context.startActivity(Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                "package:${context.packageName}".toUri(),
                            ))
                        }) { Text("Permisos app") }
                    }
                    !ubicacion.precisePermissionGranted ->
                        TextButton(onClick = onSolicitarUbicacion) { Text("Permiso preciso") }
                }
                if (ubicacion.permissionGranted && ubicacion.providersEnabled != false) {
                    TextButton(onClick = onActualizarUbicacion) { Text("Actualizar GPS") }
                } else if (ubicacion.permissionGranted) {
                    TextButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }) { Text("Activar GPS") }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = { modoElegir = !modoElegir }) {
                Text(if (modoElegir) "Cancelar" else if (origenManual) "Cambiar mi punto" else "Elegir mi punto")
            }
            Text(
                text = if (modoElegir) {
                    "Toca el mapa donde estás."
                } else if (!hayOrigen) {
                    "Marca dónde estás para ver el refugio más cercano."
                } else "",
                style = MaterialTheme.typography.labelMedium,
                color = if (modoElegir) CarmenPrimary else CarmenTextDim,
                modifier = Modifier.padding(start = 10.dp),
            )
        }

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
                        SectionLabel(if (mapaResultado == null) "Cargando mapa local" else "Mapa no disponible")
                        Text(
                            text = if (mapaResultado == null) {
                                "Abriendo el mapa incluido en la app…"
                            } else {
                                "No se pudo abrir el mapa incluido. Reinstala la app. Puedes seguir consultando el catálogo."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = CarmenTextDim,
                        )
                    }
                }
            }
            return@Column
        }

        // Derivado del fix, sin depender de reiniciar efectos o callbacks de gestos.
        val centro = centroMapa(ubicacion, seguirGps && !origenManual, centroLat, centroLon, mapa.meta)
        MapaCanvas(
            mapa = mapa,
            refugios = refugiosMapa,
            colonias = colonias,
            coloniaActualId = coloniaActualId,
            origenLat = marcadorLat,
            origenLon = marcadorLon,
            mostrarUbicacion = mostrarOrigen,
            ubicacionActual = hayOrigen,
            precisionM = if (mostrarGps) ubicacion.accuracyM else null,
            ruta = guia.ruta,
            modoElegir = modoElegir,
            onElegirPunto = { lat, lon ->
                onElegirOrigen(lat, lon)
                onSeleccionarRefugio(null)
                seguirGps = false
                modoElegir = false
            },
            centroLat = centro.first,
            centroLon = centro.second,
            heading = heading,
            seleccionadoId = seleccionadoId,
            zoom = zoom,
            pan = Offset(panX, panY),
            onSelect = onSeleccionarRefugio,
            onZoom = { factor ->
                zoom = (zoom * factor).coerceIn(0.5f, 8f)
            },
            onPan = { desplazamiento ->
                centroLat = centro.first
                centroLon = centro.second
                seguirGps = false
                panX = (panX + desplazamiento.x).coerceIn(-1600f, 1600f)
                panY = (panY + desplazamiento.y).coerceIn(-1600f, 1600f)
            },
            onRecenter = {
                seguirGps = !origenManual
                if (origenManual) {
                    centroLat = marcadorLat
                    centroLon = marcadorLon
                } else if (mostrarGps) {
                    centroLat = marcadorLat
                    centroLon = marcadorLon
                }
                zoom = 1f
                panX = 0f
                panY = 0f
            },
            onOverview = {
                seguirGps = false
                centroLat = mapa.meta.centroLat
                centroLon = mapa.meta.centroLon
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
                    SectionLabel(when {
                        seleccionManualId != null -> "Consulta manual"
                        origenManual -> "Más cercano · tu punto elegido"
                        ubicacion.hasUsableFix -> "Más cercano · ubicación del dispositivo"
                        else -> "Sin ubicación · elige tu punto o activa el GPS"
                    })
                    Text(
                        text = seleccionado?.refugio?.nombre
                            ?: "Toca un marcador para seleccionarlo",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val ruta = guia.ruta
                    if (ruta != null) {
                        Text(
                            text = when {
                                ruta.llegada -> "Fin de la guía por calles"
                                guia.manual -> "Desde tu punto · ${formatDistanciaYTiempo(ruta.metros)}"
                                !guia.enVivo -> "Vista previa · ${GeoUtils.formatDistance(ruta.metros)} por calles"
                                else -> "${formatDistanciaYTiempo(ruta.metros)} por calles"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = CarmenAccent,
                        )
                        Text(
                            text = if (guia.manual) guia.indicacionActual()
                            else guia.avisoUbicacion ?: guia.indicacionActual(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CarmenText,
                        )
                        if (guia.guiaActiva) ruta.rumbo?.let { rumbo ->
                            DireccionCompacta(rumbo, heading, "Dirección del primer tramo")
                        }
                    } else {
                        if (origenManual && seleccionado != null) {
                            DireccionCompacta(
                                seleccionado.rumboGrados, heading,
                                "En línea recta · ${GeoUtils.formatDistance(seleccionado.distanciaM)}",
                            )
                        }
                        Text(
                            text = guia.mensaje,
                            style = MaterialTheme.typography.labelSmall,
                            color = CarmenTextDim,
                        )
                        guia.avisoUbicacion?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = CarmenWarning)
                        }
                    }
                }
                Column {
                    if (seleccionado != null) {
                        TextButton(onClick = { fichaAbierta = true }) { Text("Ficha") }
                    }
                    if (guia.ruta != null) {
                        TextButton(onClick = { pasosAbiertos = true }) { Text("Pasos") }
                    } else if (seleccionManualId != null) {
                        TextButton(onClick = { onSeleccionarRefugio(null) }) { Text("Automático") }
                    }
                }
            }
        }

        Text(
            text = "OpenStreetMap no informa calles inundadas ni refugios abiertos. Sigue a Protección Civil.",
            style = MaterialTheme.typography.labelSmall,
            color = CarmenTextDim,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }

    if (pasosAbiertos) {
        AlertDialog(
            onDismissRequest = { pasosAbiertos = false },
            title = { Text("Indicaciones peatonales") },
            text = {
                Column(
                    Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val ruta = guia.ruta
                    if (ruta == null) Text(guia.mensaje)
                    guia.origenDescripcion()?.let { Text(it, color = CarmenAccent) }
                    if (ruta != null && guia.manual) {
                        Text("Calculada desde tu punto elegido. Si te mueves, vuelve a marcar tu punto o activa el GPS.")
                    } else if (ruta != null && !guia.enVivo) Text("Vista previa; no indica giros en vivo.")
                    ruta?.takeUnless { it.llegada }?.let {
                        Text(formatDistanciaYTiempo(it.metros) + " por calles", color = CarmenAccent)
                    }
                    guia.avisoUbicacion?.let { Text(it, color = CarmenWarning) }
                    ruta?.pasos?.forEachIndexed { i, paso ->
                        Text("${i + 1}. ${paso.indicacion}" +
                            if (paso.metros > 0) " · ${GeoUtils.formatDistance(paso.metros)}" else "")
                    }
                    if (seleccionManualId != null) {
                        TextButton(onClick = { onSeleccionarRefugio(null); pasosAbiertos = false }) {
                            Text("Elegir el más cercano")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pasosAbiertos = false }) { Text("Cerrar") }
            },
            dismissButton = {
                if (guia.guiaActiva) {
                    TextButton(onClick = { pasosAbiertos = false; onAbrirAr() }) { Text("Guiar en AR") }
                }
            },
        )
    }

    if (fichaAbierta && seleccionado != null) {
        AlertDialog(
            onDismissRequest = { fichaAbierta = false },
            title = { Text("Refugio") },
            text = {
                if (hayOrigen) ShelterDetailCard(seleccionado)
                else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val refugio = seleccionado.refugio
                    Text(refugio.nombre, style = MaterialTheme.typography.titleMedium)
                    Text(refugio.direccion)
                    Text("${refugio.tipo} · Cap. ${refugio.capacidad}" +
                        if (refugio.accesible) " · Accesible" else "")
                    Text("Sin ubicación actual: distancia y rumbo no disponibles.", color = CarmenWarning)
                    if (refugio.notas.isNotBlank()) Text(refugio.notas)
                    if (refugio.fuente.isNotBlank()) Text("Fuente: ${refugio.fuente}")
                }
            },
            confirmButton = {
                TextButton(onClick = { fichaAbierta = false }) {
                    Text("Cerrar")
                }
            },
        )
    }
}

/** Esfera de rumbo pequeña con la instrucción de giro según la brújula. */
@Composable
private fun DireccionCompacta(rumbo: Double, heading: Float?, etiqueta: String) {
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BearingDial(
            relativeBearing = heading?.let { GeoUtils.relativeBearing(rumbo, it.toDouble()).toFloat() },
            modifier = Modifier.size(34.dp),
            color = CarmenAccent,
        )
        Column(Modifier.padding(start = 10.dp)) {
            Text(etiqueta, style = MaterialTheme.typography.labelSmall, color = CarmenTextDim)
            Text(
                instruccionDeGiro(rumbo, heading) + " · hacia el ${GeoUtils.compassName(rumbo)}",
                style = MaterialTheme.typography.labelLarge,
                color = CarmenAccent,
            )
        }
    }
}

/**
 * Dibuja el mapa con Canvas: agua, calles por jerarquía, costa, colonias, ruta, refugios,
 * tu posición (con su precisión y rumbo) y la escala. Las calles se convierten a `Path` una
 * sola vez; el zoom y el desplazamiento solo cambian la transformación al dibujar.
 *
 * Gestos: un toque selecciona el refugio más cercano al dedo (o elige tu punto en modo
 * elegir), un dedo desplaza y dos dedos hacen zoom.
 */
@Composable
private fun MapaCanvas(
    mapa: MapaCarmen,
    refugios: List<RefugioCercano>,
    colonias: List<Colonia>,
    coloniaActualId: String,
    origenLat: Double,
    origenLon: Double,
    mostrarUbicacion: Boolean,
    ubicacionActual: Boolean,
    precisionM: Float?,
    ruta: RutaPeatonal?,
    modoElegir: Boolean,
    onElegirPunto: (Double, Double) -> Unit,
    centroLat: Double,
    centroLon: Double,
    heading: Float?,
    seleccionadoId: String?,
    zoom: Float,
    pan: Offset,
    onSelect: (String) -> Unit,
    onZoom: (Float) -> Unit,
    onPan: (Offset) -> Unit,
    onRecenter: () -> Unit,
    onOverview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val forma = RoundedCornerShape(20.dp)
    val paleta = LocalCarmenPalette.current
    val colores = remember(paleta.oscuro) { coloresMapa(paleta.oscuro) }
    val colorPrimario = paleta.primary
    val colorFondoMarcador = paleta.bg
    val colorTextoDim = paleta.textDim

    val paths = remember(mapa) { construirPaths(mapa) }
    val meta = mapa.meta
    val zoomActual by rememberUpdatedState(zoom)
    val panActual by rememberUpdatedState(pan)
    val centroLatActual by rememberUpdatedState(centroLat)
    val centroLonActual by rememberUpdatedState(centroLon)
    val zoomCallback by rememberUpdatedState(onZoom)
    val panCallback by rememberUpdatedState(onPan)
    val selectCallback by rememberUpdatedState(onSelect)
    val modoElegirActual by rememberUpdatedState(modoElegir)
    val elegirPuntoCallback by rememberUpdatedState(onElegirPunto)
    val refugiosActuales by rememberUpdatedState(refugios)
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
            .background(colores.fondo),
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
                            if (evento.changes.size > 1 || evento.changes.any { it.isConsumed }) movido = true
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
                                centroLat = centroLatActual,
                                centroLon = centroLonActual,
                            )
                            if (modoElegirActual) {
                                val (lat, lon) = proyeccion.geografica(inicio)
                                elegirPuntoCallback(lat, lon)
                                return@awaitEachGesture
                            }
                            val golpe = refugiosActuales
                                .map { it to proyeccion.pantalla(it.refugio.lat, it.refugio.lon) }
                                .minByOrNull { (_, punto) -> (punto - inicio).getDistance() }
                            if (golpe != null &&
                                (golpe.second - inicio).getDistance() <= 30.dp.toPx()
                            ) {
                                selectCallback(golpe.first.refugio.id)
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        val gesture = MapGestureState(viewConfiguration.touchSlop)
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.any { it.isConsumed }) break
                            val transform = gesture.transform(
                                pointers = event.changes.size,
                                pan = event.calculatePan(),
                                zoom = event.calculateZoom(),
                                centroidSize = event.calculateCentroidSize(useCurrent = false),
                            )
                            if (transform.zoom != 1f) zoomCallback(transform.zoom)
                            if (transform.pan != Offset.Zero) panCallback(transform.pan)
                            if (gesture.pastSlop) {
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        ) {
            val proyeccion = ProyeccionMapa(
                width = size.width,
                height = size.height,
                meta = meta,
                zoom = zoom,
                pan = pan,
                centroLat = centroLat,
                centroLon = centroLon,
            )

            clipRect(0f, 0f, size.width, size.height) {
                drawRect(color = colores.fondo)

                withTransform({
                    translate(proyeccion.origenX, proyeccion.origenY)
                    scale(proyeccion.escala, proyeccion.escala, pivot = Offset.Zero)
                    clipRect(0f, 0f, proyeccion.aspectX, 1f)
                }) {
                    // Cuerpos de agua y laguna.
                    paths.agua.forEach { agua ->
                        drawPath(agua, color = colores.agua)
                    }

                    // Vialidades, de menor a mayor jerarquia.
                    ORDEN_VIALIDAD.forEach { tipo ->
                        val path = paths.porTipo[tipo] ?: return@forEach
                        drawPath(
                            path = path,
                            color = colores.vialidad(tipo),
                            style = Stroke(
                                width = anchoVialidad(tipo).dp.toPx() / proyeccion.escala,
                            ),
                        )
                    }

                    // Linea de costa.
                    drawPath(
                        path = paths.costa,
                        color = colores.costa,
                        style = Stroke(width = 1.3.dp.toPx() / proyeccion.escala),
                    )
                }

                // Etiquetas de colonias.
                etiquetaPaint.textAlign = Paint.Align.CENTER
                etiquetaPaint.textSize = 11.sp.toPx()
                etiquetaPaint.color = colores.etiqueta.toArgb()
                etiquetaPaint.setShadowLayer(4f, 0f, 1.5f, colores.sombraEtiqueta.toArgb())
                colonias.forEach { colonia ->
                    val punto = proyeccion.pantalla(colonia.lat, colonia.lon)
                    if (punto.x in -80f..size.width + 80f &&
                        punto.y in -40f..size.height + 40f
                    ) {
                        val activa = colonia.id == coloniaActualId
                        drawCircle(
                            color = if (activa) colorPrimario else colorTextoDim.copy(alpha = 0.6f),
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

                if (ruta != null && ruta.puntos.size >= 2) {
                    val puntosRuta = ruta.puntos.map { proyeccion.pantalla(it.lat, it.lon) }
                    val trazado = Path().apply {
                        puntosRuta.forEachIndexed { i, punto ->
                            if (i == 0) moveTo(punto.x, punto.y) else lineTo(punto.x, punto.y)
                        }
                    }
                    drawPath(trazado, colorFondoMarcador, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(trazado, colorPrimario, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    var restante = 24.dp.toPx()
                    for (i in 1 until puntosRuta.size) {
                        val a = puntosRuta[i - 1]
                        val vector = puntosRuta[i] - a
                        val largo = vector.getDistance()
                        if (largo < restante) {
                            restante -= largo
                            continue
                        }
                        if (largo <= 0f || ruta.llegada) break
                        val direccion = vector / largo
                        val centroFlecha = a + direccion * restante
                        val lado = Offset(-direccion.y, direccion.x) * 5.dp.toPx()
                        val punta = centroFlecha + direccion * 7.dp.toPx()
                        val base = centroFlecha - direccion * 5.dp.toPx()
                        val flecha = Path().apply {
                            moveTo(punta.x, punta.y)
                            lineTo(base.x + lado.x, base.y + lado.y)
                            lineTo(base.x - lado.x, base.y - lado.y)
                            close()
                        }
                        drawPath(flecha, colorFondoMarcador, style = Stroke(3.dp.toPx()))
                        drawPath(flecha, color = colorPrimario)
                        break
                    }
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
                            color = colorPrimario.copy(alpha = 0.24f),
                            radius = 19.dp.toPx(),
                            center = punto,
                        )
                    }
                    drawCircle(
                        color = colorFondoMarcador,
                        radius = 9.dp.toPx(),
                        center = punto,
                    )
                    drawCircle(
                        color = if (activo) colorPrimario else Color(0xFFFF9F45),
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
                        etiquetaPaint.color = colores.etiquetaFuerte.toArgb()
                        etiquetaPaint.textAlign = Paint.Align.CENTER
                        val nombre = item.refugio.nombre.take(24)
                        val y = (punto.y - 15.dp.toPx()).coerceAtLeast(14.sp.toPx())
                        drawContext.canvas.nativeCanvas.drawText(nombre, punto.x, y, etiquetaPaint)
                    }
                }

                // Precisión en metros convertida a la escala local; no representa una zona segura.
                if (mostrarUbicacion && precisionM != null && precisionM.isFinite()) {
                    val alturaMetros = GeoUtils.distanceMeters(
                        meta.minLat, meta.centroLon, meta.maxLat, meta.centroLon,
                    ).toFloat()
                    val radio = (precisionM * proyeccion.escala / alturaMetros).coerceIn(0f, 4000f)
                    drawCircle(colorPrimario.copy(alpha = 0.12f), radius = radio, center = origen)
                    drawCircle(colorPrimario.copy(alpha = 0.4f), radius = radio,
                        center = origen, style = Stroke(width = 1.dp.toPx()))
                }
                // Sin fix no se dibuja ningun usuario en el centro de una colonia.
                if (mostrarUbicacion) {
                    drawCircle(
                        color = colores.usuarioBorde,
                        radius = 6.dp.toPx(),
                        center = origen,
                    )
                    drawCircle(
                        color = if (ubicacionActual) colorPrimario else paleta.warning,
                        radius = 3.5.dp.toPx(),
                        center = origen,
                    )
                    if (heading != null && ubicacionActual) {
                        rotate(degrees = heading, pivot = origen) {
                            val flecha = Path().apply {
                                moveTo(origen.x, origen.y - 17.dp.toPx())
                                lineTo(origen.x + 6.dp.toPx(), origen.y - 6.dp.toPx())
                                lineTo(origen.x, origen.y - 9.dp.toPx())
                                lineTo(origen.x - 6.dp.toPx(), origen.y - 6.dp.toPx())
                                close()
                            }
                            drawPath(flecha, color = colores.usuarioBorde)
                        }
                    }
                }

                dibujarEscala(
                    proyeccion = proyeccion,
                    ancho = size.width,
                    alto = size.height,
                    paint = etiquetaPaint,
                    color = colores.etiqueta,
                    sombra = colores.sombraEtiqueta,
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
            MapControlButton("C", onClick = onOverview)
        }

        // Atribucion obligatoria de OpenStreetMap.
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .background(CarmenSurface.copy(alpha = 0.92f), RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 4.dp),
        ) {
            Text(
                text = "\u00A9 OpenStreetMap contributors · ODbL",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                color = CarmenText,
                fontSize = 9.sp,
            )
        }

        if (!ubicacionActual) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(CarmenSurface.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (mostrarUbicacion) "Última ubicación · no actual" else "Sin ubicación · toca Elegir mi punto",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = CarmenWarning,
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
    color: Color,
    sombra: Color,
) {
    val alturaMetros = GeoUtils.distanceMeters(
        proyeccion.meta.minLat,
        proyeccion.meta.centroLon,
        proyeccion.meta.maxLat,
        proyeccion.meta.centroLon,
    )
    if (alturaMetros <= 0.0 || proyeccion.escala <= 0f) return

    val pxPorMetro = proyeccion.escala / alturaMetros.toFloat()
    val objetivo = 96.dp.toPx() / pxPorMetro
    val opciones = listOf(100, 200, 250, 500, 1000, 2000, 5000, 10000)
    val metros = opciones.lastOrNull { it <= objetivo } ?: opciones.first()
    val largo = metros * pxPorMetro
    val y = alto - 14.dp.toPx()
    val xFin = ancho - 14.dp.toPx()
    val xInicio = xFin - largo

    drawLine(
        color = color,
        start = Offset(xInicio, y),
        end = Offset(xFin, y),
        strokeWidth = 2f,
    )
    drawLine(
        color = color,
        start = Offset(xInicio, y - 4.dp.toPx()),
        end = Offset(xInicio, y + 4.dp.toPx()),
        strokeWidth = 2f,
    )
    drawLine(
        color = color,
        start = Offset(xFin, y - 4.dp.toPx()),
        end = Offset(xFin, y + 4.dp.toPx()),
        strokeWidth = 2f,
    )
    paint.color = color.toArgb()
    paint.textAlign = Paint.Align.RIGHT
    paint.textSize = 9.sp.toPx()
    paint.setShadowLayer(3f, 0f, 1f, sombra.toArgb())
    drawContext.canvas.nativeCanvas.drawText(
        if (metros >= 1000) "${metros / 1000} km" else "$metros m",
        xFin,
        y - 6.dp.toPx(),
        paint,
    )
    paint.setShadowLayer(0f, 0f, 0f, 0)
}

/** Orden de dibujo: las calles locales quedan debajo de las avenidas. */
internal val ORDEN_VIALIDAD = listOf(
    "path", "footway", "steps", "cycleway", "track", "pedestrian", "service", "living_street",
    "unclassified", "residential", "tertiary_link", "tertiary", "secondary_link", "secondary",
    "primary_link", "primary", "trunk_link", "trunk", "motorway",
)

/** Colores planos del mapa: negro AMOLED en oscuro y blanco en claro. */
internal class ColoresMapa(
    val fondo: Color,
    val agua: Color,
    val costa: Color,
    val etiqueta: Color,
    val etiquetaFuerte: Color,
    val sombraEtiqueta: Color,
    val usuarioBorde: Color,
    private val calles: Map<String, Color>,
    private val callesLocales: Color,
) {
    fun vialidad(tipo: String): Color = calles[tipo] ?: callesLocales
}

internal fun coloresMapa(oscuro: Boolean): ColoresMapa = if (oscuro) {
    ColoresMapa(
        fondo = Color(0xFF000000),
        agua = Color(0xFF0A1F2E),
        costa = Color(0xFF3E8FB8),
        etiqueta = Color(0xFFD9D9D9),
        etiquetaFuerte = Color.White,
        sombraEtiqueta = Color.Black,
        usuarioBorde = Color.White,
        calles = mapOf(
            "trunk" to Color(0xFFE8B45E),
            "primary" to Color(0xFFD8A458),
            "secondary" to Color(0xFF9A9A9A),
            "tertiary" to Color(0xFF777777),
        ),
        callesLocales = Color(0xFF444444),
    )
} else {
    ColoresMapa(
        fondo = Color(0xFFFFFFFF),
        agua = Color(0xFFCFE6F5),
        costa = Color(0xFF4A93BD),
        etiqueta = Color(0xFF2A2F35),
        etiquetaFuerte = Color(0xFF111418),
        sombraEtiqueta = Color.White,
        usuarioBorde = Color(0xFF111418),
        calles = mapOf(
            "trunk" to Color(0xFFE09A2B),
            "primary" to Color(0xFFEBB45E),
            "secondary" to Color(0xFF8A9199),
            "tertiary" to Color(0xFFA9AFB6),
        ),
        callesLocales = Color(0xFFD0D4D8),
    )
}

/** Grosor de la línea en dp según el tipo de vía; también lo usa el minimapa de la vista AR. */
internal fun anchoVialidad(tipo: String): Float = when (tipo) {
    "trunk" -> 3.4f
    "primary" -> 2.8f
    "secondary" -> 2.0f
    "tertiary" -> 1.5f
    else -> 1.0f
}

/** Geometría del mapa ya convertida a `Path`, en coordenadas normalizadas (alto = 1). */
private class MapPaths(
    val porTipo: Map<String, Path>,
    val agua: List<Path>,
    val costa: Path,
)

/**
 * Convierte todo el mapa a `Path` una vez: x de 0 a la relación de aspecto, y de 0 a 1 (norte
 * arriba). Agrupa las calles por tipo para dibujar cada grupo con su color y grosor.
 */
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

private fun estadoProveedor(enabled: Boolean?): String = when (enabled) {
    true -> "habilitado"
    false -> "apagado"
    null -> "desconocido"
}

/** Con GPS utilizable reordena los refugios desde tu posición; sin GPS conserva el orden recibido. */
internal fun ordenarRefugiosMapa(
    refugios: List<RefugioCercano>,
    ubicacion: DeviceLocation,
): List<RefugioCercano> = if (ubicacion.hasUsableFix) {
    ShelterLocator.ordenar(ubicacion.lat!!, ubicacion.lon!!, refugios.map { it.refugio })
} else refugios

/**
 * Refugio resaltado en el mapa: el elegido a mano o, con GPS, el más cercano.
 * Sin GPS no se presupone ninguno.
 */
internal fun seleccionarRefugioMapa(
    refugios: List<RefugioCercano>,
    seleccionManualId: String?,
    ubicacion: DeviceLocation,
): RefugioCercano? = if (ubicacion.hasUsableFix) {
    ShelterLocator.seleccionar(refugios, seleccionManualId)
} else refugios.firstOrNull { it.refugio.id == seleccionManualId }

/** Centro de la vista: sigue al GPS si está activado "seguir"; si no, el último centro elegido. */
internal fun centroMapa(
    ubicacion: DeviceLocation,
    seguirGps: Boolean,
    centroLat: Double?,
    centroLon: Double?,
    meta: MapaMeta,
): Pair<Double, Double> = if (seguirGps && ubicacion.hasFix && ubicacion.permissionGranted) {
    ubicacion.lat!! to ubicacion.lon!!
} else (centroLat ?: meta.centroLat) to (centroLon ?: meta.centroLon)

/** Cambio que un gesto aplica al mapa: desplazamiento en píxeles y factor de zoom. */
internal data class MapTransform(val pan: Offset = Offset.Zero, val zoom: Float = 1f)

/** Un gesto que haya usado dos dedos solo hace zoom; arrastrar con uno suspende seguir GPS. */
internal class MapGestureState(private val touchSlop: Float) {
    private var multiTouch = false
    private var accumulatedPan = Offset.Zero
    private var accumulatedZoom = 1f
    var pastSlop = false
        private set

    fun transform(pointers: Int, pan: Offset, zoom: Float, centroidSize: Float): MapTransform {
        multiTouch = multiTouch || pointers > 1
        accumulatedPan += pan
        accumulatedZoom *= zoom
        if (!pastSlop) {
            val motion = if (multiTouch) kotlin.math.abs(1f - accumulatedZoom) * centroidSize
                else accumulatedPan.getDistance()
            pastSlop = motion > touchSlop
        }
        return if (pastSlop) MapTransform(
            pan = if (multiTouch) Offset.Zero else pan,
            zoom = if (multiTouch) zoom else 1f,
        ) else MapTransform()
    }
}

/** Proyeccion local equirectangular: suficiente para ~10 km urbanos. */
internal class ProyeccionMapa(
    val width: Float,
    val height: Float,
    val meta: MapaMeta,
    val zoom: Float,
    val pan: Offset,
    val centroLat: Double = meta.centroLat,
    val centroLon: Double = meta.centroLon,
) {
    val aspectX: Float = relacionAspecto(meta)
    // Escala "cover": el mapa llena el recuadro y recorta los extremos.
    // En vertical se evita que la isla quede como una franja pequena.
    val escala: Float = max(width / aspectX, height * 0.94f) * zoom
    val origenX: Float = width / 2f -
        (((centroLon - meta.minLon) / (meta.maxLon - meta.minLon)) * aspectX).toFloat() * escala + pan.x
    val origenY: Float = height / 2f -
        ((meta.maxLat - centroLat) / (meta.maxLat - meta.minLat)).toFloat() * escala + pan.y

    /** Inversa de [pantalla]: convierte un punto de la pantalla a (lat, lon). */
    fun geografica(punto: Offset): Pair<Double, Double> {
        val x = (punto.x - origenX) / escala / aspectX
        val y = (punto.y - origenY) / escala
        val lon = meta.minLon + x * (meta.maxLon - meta.minLon)
        val lat = meta.maxLat - y * (meta.maxLat - meta.minLat)
        return lat.coerceIn(-90.0, 90.0) to lon.coerceIn(-180.0, 180.0)
    }

    fun pantalla(lat: Double, lon: Double): Offset {
        val x = ((lon - meta.minLon) / (meta.maxLon - meta.minLon)) * aspectX
        val y = (meta.maxLat - lat) / (meta.maxLat - meta.minLat)
        return Offset(
            x = origenX + x.toFloat() * escala,
            y = origenY + y.toFloat() * escala,
        )
    }
}

/**
 * Ancho/alto real del recuadro del mapa. Un grado de longitud mide cos(latitud) veces un grado
 * de latitud, así que sin esta corrección la ciudad se vería estirada.
 */
private fun relacionAspecto(meta: MapaMeta): Float {
    val latMedia = Math.toRadians((meta.minLat + meta.maxLat) / 2.0)
    val anchoMetros = (meta.maxLon - meta.minLon) * cos(latMedia)
    val altoMetros = meta.maxLat - meta.minLat
    return (anchoMetros / altoMetros).toFloat().coerceAtLeast(0.01f)
}
