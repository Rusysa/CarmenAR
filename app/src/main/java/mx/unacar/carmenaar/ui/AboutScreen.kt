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
            InfoCard("Qué hace la app", "Selecciona un refugio de referencia de Carmen por cercanía en línea recta o manualmente. " +
                "Con la red del mapa incluida, calcula el recorrido por calles, muestra sus giros y recalcula al recibir una nueva ubicación. " +
                "Puedes elegir un punto de partida en el mapa para consultar una ruta. Para seguirla en AR se requiere GPS preciso.")
            InfoCard("Cámara y orientación por calles", "Una flecha 3D sigue a la cámara y señala el siguiente tramo de la ruta peatonal. " +
                "No representa niveles de agua ni cotas oficiales. No existe volumen azul ni simulación de inundación. " +
                "El nombre completo, distancia y rumbo se leen en un panel de alto contraste. Calibra mirando al horizonte " +
                "y mantén el teléfono quieto.")
            InfoCard("Ubicación", "Se intenta obtener una posición actual y se mantienen actualizaciones GPS/red mientras " +
                "la app está visible. Se informa de permisos, proveedores, precisión y antigüedad. Si tras 20 segundos " +
                "no llega una muestra nueva, la búsqueda continúa y se recomienda salir al aire libre. La señal y la " +
                "brújula dependen del entorno. GPS puede funcionar sin internet; la ubicación por red no se garantiza offline.")
            InfoCard("Funciona sin conexión", "El mapa, la red peatonal y los refugios de Ciudad del Carmen vienen incluidos. " +
                "No se descargan datos al abrir la app ni se calcula ninguna ruta en un servidor. " +
                "La cámara AR solo funciona si los servicios de RA ya están preparados en un equipo compatible.")
            InfoCard("Mapa y licencia", "© OpenStreetMap contributors · ODbL 1.0\n\n" +
                "La cartografía y la red peatonal se extraen de OpenStreetMap durante el desarrollo y se empaquetan con la app. " +
                "Solo cubren Ciudad del Carmen. Se dibujan con Canvas, sin teselas remotas. " +
                "La app no envía tu posición ni imágenes de cámara. Si activas el asistente, se envían al proveedor " +
                "seleccionado (Google AI Studio u OpenRouter) tu pregunta y la instrucción de ruta visible, pero no las coordenadas.\n\nhttps://www.openstreetmap.org/copyright")
            InfoCard("Asistente opcional", "Puedes elegir Google AI Studio (Gemma) u OpenRouter (router gratuito o modelos de chat gratuitos disponibles) y se requiere Internet y una API key propia del proveedor. " +
                "Las claves se cifran por separado en este dispositivo con Android Keystore. El catálogo gratuito, sus cupos y disponibilidad pueden cambiar. " +
                "El reconocimiento puede depender del servicio de voz instalado; la respuesta usa la voz española disponible en el teléfono. Desactivar " +
                "el asistente no afecta al mapa ni a las rutas offline.")
            InfoCard("Catálogo de refugios", "Fuente: ${dataset.meta.fuente}\n" +
                "Versión: ${dataset.meta.version} · actualización: ${dataset.meta.fechaActualizacion}\n" +
                "${dataset.refugios.size} sedes precargadas. No se actualizan en tiempo real. " +
                "Las sedes y coordenadas son referencias aproximadas: no confirman que estén habilitadas. " +
                "El radar/listado sin GPS puede mostrar distancias de demostración desde una colonia, siempre identificadas como tales.")
            InfoCard("Aviso de seguridad", "La ruta peatonal es aproximada y no garantiza una vía segura. Las flechas no detectan " +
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
