package mx.unacar.carmenaar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.data.CarmenDataset
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.ScreenHeader
import mx.unacar.carmenaar.ui.components.SectionLabel
import mx.unacar.carmenaar.ui.theme.CarmenBg

@Composable
fun AboutScreen(dataset: CarmenDataset, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(CarmenBg)) {
        ScreenHeader(title = "Fuentes y aviso", subtitle = "Orientación, no predicción de inundación", onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            InfoCard("Qué hace la app", "Calcula distancia en línea recta y rumbo a los refugios del catálogo de Carmen " +
                "usando ubicación GPS/red. Inicio y AR esperan una posición válida; no presentan una colonia como tu GPS. " +
                "El mapa muestra tu posición incluso fuera de la ciudad, pero no busca refugios de otras ciudades.")
            InfoCard("Cámara y cotas de referencia", "La cámara muestra flechas compactas de evacuación y líneas a 0, 0,5 y 1 m " +
                "respecto al suelo que seleccionas. No son niveles de agua ni cotas oficiales sobre el nivel del mar. " +
                "No existe volumen azul ni simulación de inundación. El nombre completo, distancia y rumbo se leen en un panel " +
                "de pantalla de alto contraste y desplazable, no en letreros 3D gigantes. Calibra mirando al horizonte " +
                "y mantén el teléfono quieto; fija el piso real, no una mesa.")
            InfoCard("Ubicación", "Se intenta obtener una posición actual y se mantienen actualizaciones GPS/red mientras " +
                "la app está visible. Se informa de permisos, proveedores, precisión y antigüedad. Si tras 20 segundos " +
                "no llega una muestra nueva, la búsqueda continúa y se recomienda salir al aire libre. La señal y la " +
                "brújula dependen del entorno. GPS puede funcionar sin internet; la ubicación por red no se garantiza offline.")
            InfoCard("Preparación offline obligatoria", "Al detectar internet validado, la app descarga y guarda el mapa de Carmen " +
                "si aún no hay una copia válida. Se avisa del consumo de datos móviles y no hay botón Omitir. " +
                "Si falla, se debe reintentar para terminar la preparación. Una copia válida se reutiliza en siguientes arranques. " +
                "Sin conexión y sin copia, puedes usar el extracto básico incluido; al recuperar internet se exige completar la descarga. " +
                "Actualizar renueva la copia sin borrar antes la anterior.")
            InfoCard("Mapas, licencia y costos", "© OpenStreetMap contributors · ODbL 1.0\n\n" +
                "Calles, costa y agua se obtienen de OpenStreetMap mediante HTTPS a Overpass API y se dibujan con Canvas, " +
                "sin teselas ni SDK de Google Maps. El servidor público no requiere clave de pago ni cobra una tarifa " +
                "por consulta en esta integración; sí hay límites y no garantiza disponibilidad. Puede consumir datos móviles. " +
                "Para uso masivo se necesita planificar caché/alojamiento propio o un proveedor, con posibles costos. " +
                "Debe mantenerse la atribución y cumplirse ODbL.\n\n" +
                "La consulta usa una zona fija de Carmen, no envía tu GPS ni imágenes de cámara a Overpass. El servidor recibe la IP.\n\n" +
                "https://www.openstreetmap.org/copyright\n" +
                "https://dev.overpass-api.de/overpass-doc/en/preface/commons.html")
            InfoCard("Catálogo de refugios", "Fuente: ${dataset.meta.fuente}\n" +
                "Versión: ${dataset.meta.version} · actualización: ${dataset.meta.fechaActualizacion}\n" +
                "${dataset.refugios.size} sedes precargadas. No se actualizan al descargar el mapa. " +
                "Las sedes y coordenadas son referencias aproximadas: no confirman que estén habilitadas. " +
                "El radar/listado sin GPS puede mostrar distancias de demostración desde una colonia, siempre identificadas como tales.")
            InfoCard("Aviso de seguridad", "No es navegación peatonal ni garantiza una vía segura. Las flechas no detectan " +
                "calles anegadas, obstáculos o accesos cerrados. Verifica la sede y las instrucciones de Protección Civil. " +
                "No camines mirando únicamente la cámara. La escala, el rumbo y la legibilidad física requieren validación en campo.")
            Text("CarmenAR · Prototipo académico de orientación", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun InfoCard(title: String, text: String) {
    CarmenCard {
        Column(Modifier.padding(16.dp)) {
            SectionLabel(title)
            Spacer(Modifier.height(8.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
