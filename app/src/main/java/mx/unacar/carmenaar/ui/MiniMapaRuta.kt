package mx.unacar.carmenaar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import mx.unacar.carmenaar.data.Coordenada
import mx.unacar.carmenaar.data.MapaCarmen
import mx.unacar.carmenaar.data.MapaMeta
import mx.unacar.carmenaar.domain.GeoUtils
import mx.unacar.carmenaar.domain.RutaPeatonal
import kotlin.math.max
import kotlin.math.min

/** Lo mínimo que abarca el minimapa, para que al llegar no se acerque de más. */
private const val MINIMAPA_SPAN_MINIMO_M = 260.0

/** Fracción del recuadro que ocupan origen, ruta y refugio; el resto queda de margen. */
private const val MINIMAPA_MARGEN = 0.72f

private val ColorRefugioMini = Color(0xFFFF9F45)

/**
 * Minimapa offline para la vista AR, siempre con el norte arriba. Muestra tu posición
 * (GPS o el punto elegido), la ruta por calles y el refugio, y se encuadra solo.
 *
 * Para no competir con el render AR, solo se dibujan las calles visibles. Esa geometría
 * se calcula una vez por ruta o tamaño. El rumbo se dibuja en una capa aparte: girar el
 * teléfono redibuja solo la flecha, no las calles.
 */
@Composable
internal fun MiniMapaRuta(
    mapa: MapaCarmen?,
    origen: Coordenada?,
    destino: Coordenada?,
    ruta: RutaPeatonal?,
    rutaAproximada: Boolean,
    origenManual: Boolean,
    precisionM: Float?,
    heading: () -> Float?,
    colorRuta: Color,
    colorOrigenManual: Color,
    grande: Boolean,
    onCambiarTamano: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val forma = RoundedCornerShape(16.dp)
    val colores = remember { coloresMapa(oscuro = true) }
    Box(
        modifier
            .clip(forma)
            .background(colores.fondo)
            .border(1.dp, Color.White.copy(alpha = 0.2f), forma)
            .clickable(
                onClickLabel = if (grande) "Reducir minimapa" else "Ampliar minimapa",
                onClick = onCambiarTamano,
            )
            .semantics { contentDescription = "Minimapa con tu ubicación y la ruta al refugio" },
    ) {
        if (mapa == null || origen == null) {
            Text(
                text = if (mapa == null) "Mapa no disponible" else
                    "Sin ubicación. Activa el GPS o marca tu punto en el mapa.",
                modifier = Modifier.align(Alignment.Center).padding(12.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            return@Box
        }
        val meta = mapa.meta
        val encuadre = remember(origen, destino, ruta) {
            buildList {
                add(origen)
                destino?.let(::add)
                ruta?.puntos?.let(::addAll)
            }
        }
        val altoMetros = remember(meta) {
            GeoUtils.distanceMeters(meta.minLat, meta.centroLon, meta.maxLat, meta.centroLon)
        }
        val cache = remember { CacheMiniMapa() }
        val colorOrigen = if (origenManual) colorOrigenManual else colorRuta

        // Capa base: calles, ruta y marcadores. Solo se reconstruye si cambia la ruta o el tamaño.
        Spacer(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val capa = cache.obtener(mapa, encuadre, size, altoMetros)
                    val proy = capa.proyeccion
                    val estilosCalle = capa.calles.map { (tipo, _) ->
                        Stroke(width = anchoVialidad(tipo).dp.toPx() * 0.85f)
                    }
                    val estiloCosta = Stroke(width = 1.dp.toPx())
                    val pOrigen = proy.pantalla(origen.lat, origen.lon)
                    val pDestino = destino?.let { proy.pantalla(it.lat, it.lon) }
                    val puntosRuta = ruta?.puntos?.takeIf { it.size >= 2 && !ruta.llegada }
                        ?.map { proy.pantalla(it.lat, it.lon) }
                    val trazadoRuta = puntosRuta?.let { puntos ->
                        Path().apply {
                            puntos.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
                        }
                    }
                    // La ruta empieza y termina en la calle más cercana: se une con tu posición
                    // y con el refugio mediante tramos punteados, que no son calles.
                    val umbralUnion = 4.dp.toPx()
                    val uniones = buildList {
                        if (puntosRuta != null) {
                            val primero = puntosRuta.first()
                            if ((primero - pOrigen).getDistance() > umbralUnion) add(pOrigen to primero)
                            val ultimo = puntosRuta.last()
                            if (pDestino != null && (pDestino - ultimo).getDistance() > umbralUnion) add(ultimo to pDestino)
                        }
                    }
                    val punteado = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 4.dp.toPx()))
                    // Vista previa (GPS impreciso): misma ruta, algo más tenue.
                    val colorTrazado = if (rutaAproximada) colorRuta.copy(alpha = 0.7f) else colorRuta
                    val casing = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val linea = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    // Sin ruta por calles: línea recta discontinua, igual que la flecha AR.
                    val rectaDiscontinua = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx())),
                    )
                    val radioPrecision = precisionM?.takeIf { it.isFinite() && it > 0f }?.let {
                        (it * proy.escala / altoMetros.toFloat()).coerceIn(0f, size.maxDimension)
                    }
                    onDrawBehind {
                        capa.agua.forEach { drawPath(it, colores.agua) }
                        capa.calles.forEachIndexed { i, (tipo, path) ->
                            drawPath(path, colores.vialidad(tipo), style = estilosCalle[i])
                        }
                        drawPath(capa.costa, colores.costa, style = estiloCosta)

                        if (trazadoRuta != null) {
                            uniones.forEach { (a, b) ->
                                drawLine(
                                    color = Color.White.copy(alpha = 0.85f),
                                    start = a,
                                    end = b,
                                    strokeWidth = 2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    pathEffect = punteado,
                                )
                            }
                            drawPath(trazadoRuta, Color.Black.copy(alpha = 0.85f), style = casing)
                            drawPath(trazadoRuta, colorTrazado, style = linea)
                        } else if (pDestino != null && ruta?.llegada != true) {
                            drawLine(
                                color = colorRuta.copy(alpha = 0.9f),
                                start = pOrigen,
                                end = pDestino,
                                strokeWidth = rectaDiscontinua.width,
                                cap = StrokeCap.Round,
                                pathEffect = rectaDiscontinua.pathEffect,
                            )
                        }

                        if (pDestino != null) {
                            drawCircle(ColorRefugioMini.copy(alpha = 0.25f), 13.dp.toPx(), pDestino)
                            drawCircle(Color.Black, 8.dp.toPx(), pDestino)
                            drawCircle(ColorRefugioMini, 6.dp.toPx(), pDestino)
                            drawCircle(Color.White, 2.dp.toPx(), pDestino)
                        }

                        if (radioPrecision != null) {
                            drawCircle(colorOrigen.copy(alpha = 0.14f), radioPrecision, pOrigen)
                            drawCircle(
                                colorOrigen.copy(alpha = 0.45f), radioPrecision, pOrigen,
                                style = Stroke(1.dp.toPx()),
                            )
                        }
                        drawCircle(Color.White, 6.5.dp.toPx(), pOrigen)
                        drawCircle(colorOrigen, 4.5.dp.toPx(), pOrigen)
                    }
                },
        )

        // Capa de rumbo: es lo único que se redibuja al girar el teléfono.
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val rumbo = heading()?.takeIf { it.isFinite() } ?: return@Canvas
            val proy = cache.capa?.proyeccion ?: return@Canvas
            val centro = proy.pantalla(origen.lat, origen.lon)
            val radio = 26.dp.toPx()
            rotate(degrees = rumbo, pivot = centro) {
                // Cono de visión: hacia dónde mira la cámara.
                drawArc(
                    color = Color.White.copy(alpha = 0.16f),
                    startAngle = -90f - 28f,
                    sweepAngle = 56f,
                    useCenter = true,
                    topLeft = Offset(centro.x - radio, centro.y - radio),
                    size = Size(radio * 2, radio * 2),
                )
                val flecha = Path().apply {
                    moveTo(centro.x, centro.y - 15.dp.toPx())
                    lineTo(centro.x + 5.dp.toPx(), centro.y - 7.dp.toPx())
                    lineTo(centro.x, centro.y - 9.dp.toPx())
                    lineTo(centro.x - 5.dp.toPx(), centro.y - 7.dp.toPx())
                    close()
                }
                drawPath(flecha, Color.White)
            }
        }

        EtiquetaMini(
            texto = if (origenManual) "Punto elegido" else "Tu ubicación",
            color = colorOrigen,
            modifier = Modifier.align(Alignment.TopStart),
        )
        EtiquetaMini(texto = "N ↑", color = Color.White, modifier = Modifier.align(Alignment.TopEnd))
        val avisoRuta = when {
            ruta == null && destino != null -> "Sin ruta por calles · línea recta"
            ruta != null && rutaAproximada && !ruta.llegada -> "Ruta aproximada · GPS impreciso"
            else -> null
        }
        if (avisoRuta != null) {
            EtiquetaMini(
                texto = avisoRuta,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
            )
        }
        Text(
            text = "© OpenStreetMap",
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(5.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 8.sp,
        )
        Text(
            text = if (grande) "⤡" else "⤢",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(5.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
            color = Color.White,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun EtiquetaMini(texto: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = texto,
        modifier = modifier
            .padding(5.dp)
            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = color,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** Geometría ya proyectada a píxeles del minimapa, limitada a lo que se ve. */
private class CapaMiniMapa(
    val proyeccion: ProyeccionMapa,
    val calles: List<Pair<String, Path>>,
    val agua: List<Path>,
    val costa: Path,
)

/**
 * Recuerda la última capa calculada. La clave se compara a mano porque `drawWithCache`
 * puede reconstruirse en cada recomposición, y recorrer todo el mapa en cada cuadro es caro.
 */
private class CacheMiniMapa {
    private var mapa: MapaCarmen? = null
    private var encuadre: List<Coordenada>? = null
    private var tamano: Size? = null
    var capa: CapaMiniMapa? = null
        private set

    fun obtener(mapa: MapaCarmen, encuadre: List<Coordenada>, tamano: Size, altoMetros: Double): CapaMiniMapa {
        capa?.let { previa ->
            if (this.mapa === mapa && this.tamano == tamano && this.encuadre == encuadre) return previa
        }
        val proyeccion = proyeccionMiniMapa(tamano.width, tamano.height, mapa.meta, encuadre, altoMetros)
        return construirCapaMiniMapa(mapa, proyeccion).also {
            this.mapa = mapa
            this.encuadre = encuadre
            this.tamano = tamano
            capa = it
        }
    }
}

/** Encuadra origen, ruta y refugio, con norte arriba y una escala mínima legible. */
private fun proyeccionMiniMapa(
    ancho: Float,
    alto: Float,
    meta: MapaMeta,
    puntos: List<Coordenada>,
    altoMetros: Double,
): ProyeccionMapa {
    val base = ProyeccionMapa(ancho, alto, meta, zoom = 1f, pan = Offset.Zero)
    val minLat = puntos.minOf { it.lat }
    val maxLat = puntos.maxOf { it.lat }
    val minLon = puntos.minOf { it.lon }
    val maxLon = puntos.maxOf { it.lon }
    // En la proyección normalizada una unidad equivale a la altura del mapa en metros.
    val spanX = ((maxLon - minLon) / (meta.maxLon - meta.minLon) * base.aspectX).toFloat()
    val spanY = ((maxLat - minLat) / (meta.maxLat - meta.minLat)).toFloat()
    val minimo = (MINIMAPA_SPAN_MINIMO_M / altoMetros).toFloat()
    val escala = min(
        ancho * MINIMAPA_MARGEN / max(spanX, minimo),
        alto * MINIMAPA_MARGEN / max(spanY, minimo),
    )
    return ProyeccionMapa(
        width = ancho,
        height = alto,
        meta = meta,
        zoom = (escala / base.escala).coerceAtLeast(0.05f),
        pan = Offset.Zero,
        centroLat = (minLat + maxLat) / 2.0,
        centroLon = (minLon + maxLon) / 2.0,
    )
}

private fun construirCapaMiniMapa(mapa: MapaCarmen, proy: ProyeccionMapa): CapaMiniMapa {
    val (latSup, lonIzq) = proy.geografica(Offset(0f, 0f))
    val (latInf, lonDer) = proy.geografica(Offset(proy.width, proy.height))
    // Margen para que las calles que cruzan el borde no se corten antes de tiempo.
    val margenLat = (latSup - latInf) * 0.1
    val margenLon = (lonDer - lonIzq) * 0.1
    val minLat = min(latSup, latInf) - margenLat
    val maxLat = max(latSup, latInf) + margenLat
    val minLon = min(lonIzq, lonDer) - margenLon
    val maxLon = max(lonIzq, lonDer) + margenLon

    fun visible(puntos: List<Coordenada>): Boolean {
        var aLat = Double.POSITIVE_INFINITY
        var bLat = Double.NEGATIVE_INFINITY
        var aLon = Double.POSITIVE_INFINITY
        var bLon = Double.NEGATIVE_INFINITY
        for (p in puntos) {
            if (p.lat < aLat) aLat = p.lat
            if (p.lat > bLat) bLat = p.lat
            if (p.lon < aLon) aLon = p.lon
            if (p.lon > bLon) bLon = p.lon
        }
        return bLat >= minLat && aLat <= maxLat && bLon >= minLon && aLon <= maxLon
    }

    fun Path.agregar(puntos: List<Coordenada>, cerrar: Boolean = false) {
        puntos.forEachIndexed { i, p ->
            val o = proy.pantalla(p.lat, p.lon)
            if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
        }
        if (cerrar) close()
    }

    val porTipo = LinkedHashMap<String, Path>()
    for (calle in mapa.calles) {
        if (calle.puntos.size < 2 || !visible(calle.puntos)) continue
        porTipo.getOrPut(calle.tipo) { Path() }.agregar(calle.puntos)
    }
    // Tipos desconocidos primero (debajo); luego de menor a mayor jerarquía.
    val ordenadas = ORDEN_VIALIDAD.mapNotNull { tipo -> porTipo.remove(tipo)?.let { tipo to it } }
    val calles = porTipo.map { (tipo, path) -> tipo to path } + ordenadas

    val agua = mapa.agua.filter { it.size >= 3 && visible(it) }.map { Path().apply { agregar(it, cerrar = true) } }
    val costa = Path().apply {
        mapa.costa.filter { it.size >= 2 && visible(it) }.forEach { agregar(it) }
    }
    return CapaMiniMapa(proy, calles, agua, costa)
}
