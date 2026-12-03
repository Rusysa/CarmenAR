package mx.unacar.carmenaar.domain

import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import mx.unacar.carmenaar.data.Coordenada
import mx.unacar.carmenaar.data.MapaCarmen

data class PasoPeatonal(val indicacion: String, val metros: Double)

data class RutaPeatonal(
    val puntos: List<Coordenada>,
    val pasos: List<PasoPeatonal>,
    val metros: Double,
    val rumbo: Double?,
    val llegada: Boolean,
)

/** Solo los nodos OSM compartidos conectan calles: un cruce dibujado no basta. */
internal class WalkingGraph(mapa: MapaCarmen) {
    private data class Tramo(
        val a: Long, val b: Long, val inicio: Coordenada, val fin: Coordenada,
        val metros: Double, val nombre: String, val sentido: Int,
    )
    private data class Arista(val a: Long, val b: Long, val metros: Double, val nombre: String)
    private data class Ajuste(val tramo: Tramo, val t: Double, val punto: Coordenada, val distancia: Double)
    private data class Entrada(val id: Long, val distancia: Double)
    private val meta = mapa.meta
    private val puntos = HashMap<Long, Coordenada>()
    private val conexiones = HashMap<Long, MutableList<Arista>>()
    private val tramos = buildList {
        for (via in mapa.calles) {
            if (via.nodos.size != via.puntos.size || via.sentidoPeatonal !in -1..1) continue
            for (i in 1 until via.nodos.size) {
                val a = via.nodos[i - 1]
                val b = via.nodos[i]
                val inicio = via.puntos[i - 1]
                val fin = via.puntos[i]
                if (a == b || a in mapa.barrerasPeatonales || b in mapa.barrerasPeatonales ||
                    !contiene(inicio) || !contiene(fin)
                ) continue
                val metros = distancia(inicio, fin)
                if (metros < 0.1) continue
                puntos[a] = inicio
                puntos[b] = fin
                val nombre = via.nombre.ifBlank { if (via.tipo == "steps") "las escaleras" else SIN_NOMBRE }
                if (via.sentidoPeatonal >= 0) agregar(conexiones, Arista(a, b, metros, nombre))
                if (via.sentidoPeatonal <= 0) agregar(conexiones, Arista(b, a, metros, nombre))
                add(Tramo(a, b, inicio, fin, metros, nombre, via.sentidoPeatonal))
            }
        }
    }

    val disponible: Boolean get() = tramos.isNotEmpty()
    fun contiene(p: Coordenada) = meta.contiene(p.lat, p.lon)

    /** Nombre de la calle más cercana al punto y distancia en metros, si hay alguna con nombre. */
    fun calleCercana(punto: Coordenada, maxMetros: Double = 250.0): Pair<String, Double>? {
        if (!contiene(punto)) return null
        val ajuste = ajustar(punto)?.takeIf { it.distancia <= maxMetros } ?: return null
        val nombre = ajuste.tramo.nombre.takeUnless { it == SIN_NOMBRE } ?: return null
        return nombre to ajuste.distancia
    }

    /**
     * @param maxAjusteOrigen distancia máxima del origen a la red. Con GPS se mantiene estricta;
     * un punto elegido a mano puede caer dentro de una manzana y se acepta más lejos.
     */
    fun calcular(origen: Coordenada, destino: Coordenada, maxAjusteOrigen: Double = 45.0): RutaPeatonal? {
        if (!contiene(origen) || !contiene(destino)) return null
        val inicio = ajustar(origen)?.takeIf { it.distancia <= maxAjusteOrigen } ?: return null
        val fin = ajustar(destino)?.takeIf { it.distancia <= 100 } ?: return null
        val extras = HashMap<Long, MutableList<Arista>>()
        val a = inicio.tramo
        val b = fin.tramo
        if (a.sentido >= 0 || inicio.t == 1.0) agregar(extras, Arista(INICIO, a.b, a.metros * (1 - inicio.t), a.nombre))
        if (a.sentido <= 0 || inicio.t == 0.0) agregar(extras, Arista(INICIO, a.a, a.metros * inicio.t, a.nombre))
        if (b.sentido >= 0 || fin.t == 0.0) agregar(extras, Arista(b.a, FIN, b.metros * fin.t, b.nombre))
        if (b.sentido <= 0 || fin.t == 1.0) agregar(extras, Arista(b.b, FIN, b.metros * (1 - fin.t), b.nombre))
        if (a === b && ((fin.t >= inicio.t && a.sentido >= 0) || (fin.t <= inicio.t && a.sentido <= 0))) {
            agregar(extras, Arista(INICIO, FIN, abs(fin.t - inicio.t) * a.metros, a.nombre))
        }
        val cola = PriorityQueue(compareBy<Entrada> { it.distancia })
        val coste = hashMapOf(INICIO to 0.0)
        val previas = HashMap<Long, Arista>()
        cola.add(Entrada(INICIO, 0.0))
        while (cola.isNotEmpty()) {
            val actual = cola.remove()
            if (actual.distancia != coste[actual.id]) continue
            if (actual.id == FIN) break
            fun visitar(arista: Arista) {
                val suma = actual.distancia + arista.metros
                if (suma < (coste[arista.b] ?: Double.POSITIVE_INFINITY)) {
                    coste[arista.b] = suma
                    previas[arista.b] = arista
                    cola.add(Entrada(arista.b, suma))
                }
            }
            conexiones[actual.id]?.forEach(::visitar)
            extras[actual.id]?.forEach(::visitar)
        }
        val total = coste[FIN] ?: return null
        fun punto(id: Long) = when (id) {
            INICIO -> inicio.punto
            FIN -> fin.punto
            else -> puntos.getValue(id)
        }
        val aristas = buildList {
            var id = FIN
            while (id != INICIO) {
                val previa = previas.getValue(id)
                if (previa.metros > 0.1) add(previa)
                id = previa.a
            }
        }.asReversed()
        val pasos = mutableListOf<PasoPeatonal>()
        var rumboAnterior: Double? = null
        var nombreAnterior: String? = null
        var objetivo: Coordenada? = null
        var recorrido = 0.0
        for (arista in aristas) {
            val inicioTramo = punto(arista.a)
            val finTramo = punto(arista.b)
            val rumbo = rumbo(inicioTramo, finTramo)
            val giro = rumboAnterior?.let { GeoUtils.relativeBearing(rumbo, it) } ?: 0.0
            val maniobra = pasos.isEmpty() || nombreAnterior != arista.nombre || abs(giro) >= 40
            if (maniobra) {
                val verbo = when {
                    pasos.isEmpty() -> "Avanza por"
                    abs(giro) >= 155 -> "Da la vuelta por"
                    giro >= 40 -> "Gira a la derecha por"
                    giro <= -40 -> "Gira a la izquierda por"
                    else -> "Continúa por"
                }
                pasos += PasoPeatonal("$verbo ${arista.nombre}", arista.metros)
            } else {
                val previo = pasos.last()
                pasos[pasos.lastIndex] = previo.copy(metros = previo.metros + arista.metros)
            }
            if (objetivo == null && (recorrido < 2 || !maniobra)) {
                val t = ((14 - recorrido) / arista.metros).coerceIn(0.0, 1.0)
                if (recorrido + arista.metros >= 14) objetivo = interpolar(inicioTramo, finTramo, t)
            } else if (objetivo == null) objetivo = inicioTramo
            recorrido += arista.metros
            rumboAnterior = rumbo
            nombreAnterior = arista.nombre
        }
        val cerca = total <= 12 && inicio.distancia <= 15
        val direccion = when {
            cerca -> null
            inicio.distancia > 12 -> rumbo(origen, inicio.punto)
            else -> rumbo(inicio.punto, objetivo ?: fin.punto)
        }
        val guia = buildList {
            if (inicio.distancia > 12) add(PasoPeatonal(
                if (inicio.tramo.nombre == SIN_NOMBRE) "Acércate al tramo peatonal si puedes hacerlo con seguridad"
                else "Dirígete hacia ${inicio.tramo.nombre} si puedes hacerlo con seguridad",
                inicio.distancia,
            ))
            if (!cerca) addAll(pasos)
            add(PasoPeatonal(
                if (fin.distancia > 12) "Fin de la ruta por calles. Confirma la entrada del refugio" else "Llegada al punto del refugio",
                0.0,
            ))
        }
        return RutaPeatonal(
            listOf(inicio.punto) + aristas.map { punto(it.b) } + fin.punto,
            guia, total, direccion, cerca,
        )
    }

    private fun ajustar(punto: Coordenada): Ajuste? {
        val factor = cos(Math.toRadians(punto.lat))
        var mejor: Ajuste? = null
        for (tramo in tramos) {
            val dx = (tramo.fin.lon - tramo.inicio.lon) * factor
            val dy = tramo.fin.lat - tramo.inicio.lat
            val x = (punto.lon - tramo.inicio.lon) * factor
            val y = punto.lat - tramo.inicio.lat
            val t = ((x * dx + y * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
            val proyeccion = interpolar(tramo.inicio, tramo.fin, t)
            val distancia = distancia(punto, proyeccion)
            if (distancia < (mejor?.distancia ?: Double.POSITIVE_INFINITY)) {
                mejor = Ajuste(tramo, t, proyeccion, distancia)
            }
        }
        return mejor
    }

    private companion object {
        const val INICIO = -1L
        const val FIN = -2L
        const val SIN_NOMBRE = "el tramo sin nombre"
        fun agregar(grafo: MutableMap<Long, MutableList<Arista>>, arista: Arista) {
            grafo.getOrPut(arista.a) { mutableListOf() }.add(arista)
        }
        fun interpolar(a: Coordenada, b: Coordenada, t: Double) =
            Coordenada(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t)
        fun distancia(a: Coordenada, b: Coordenada) = GeoUtils.distanceMeters(a.lat, a.lon, b.lat, b.lon)
        fun rumbo(a: Coordenada, b: Coordenada) = GeoUtils.bearingDegrees(a.lat, a.lon, b.lat, b.lon)
    }
}
