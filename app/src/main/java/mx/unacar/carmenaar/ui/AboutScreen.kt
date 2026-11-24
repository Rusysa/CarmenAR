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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import mx.unacar.carmenaar.data.CarmenDataset
import mx.unacar.carmenaar.ui.components.CarmenCard
import mx.unacar.carmenaar.ui.components.ScreenHeader
import mx.unacar.carmenaar.ui.components.SectionLabel
import mx.unacar.carmenaar.ui.theme.CarmenAccent
import mx.unacar.carmenaar.ui.theme.CarmenBg
import mx.unacar.carmenaar.ui.theme.CarmenPrimary
import mx.unacar.carmenaar.ui.theme.CarmenTextDim

@Composable
fun AboutScreen(
    dataset: CarmenDataset,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CarmenBg),
    ) {
        ScreenHeader(
            title = "Metodologia y aviso",
            subtitle = "Como funciona el prototipo",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CarmenCard(borderColor = Color(0xFFFF6B6B).copy(alpha = 0.6f)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel("Aviso importante")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = dataset.meta.advertencia,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            CarmenCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel("Que hace la app")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "CarmenAR proyecta sobre la camara un volumen azul con la altura " +
                            "estimada del agua y una ruta direccional hacia el refugio temporal mas " +
                            "cercano. Incluye un mapa vectorial con calles, costa y refugios (en linea o descargado) " +
                            "georreferenciados. Con permiso de ubicación y GPS/red activos, el refugio " +
                            "más cercano se recalcula al recibir posiciones válidas. Sin ubicación válida " +
                            "en cobertura se muestra una demo desde la colonia, no tu posición actual.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            CarmenCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel("Modelo de tirante (demostrativo)")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "tirante = tiranteBase(escenario) x factorRiesgo(colonia) + ajustePorCota\n\n" +
                            "ajustePorCota = (2.30 m - cotaTerreno) x 0.15, acotado a [-0.10, +0.20]\n\n" +
                            "El resultado se limita a 0.00-3.00 m. Los escenarios (monitoreo, lluvias, " +
                            "norte, huracan categoria 1 y 3) son precargados y sustituyen la falta de " +
                            "datos oficiales en tiempo real.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CarmenTextDim,
                    )
                }
            }

            CarmenCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel("Selección automática del refugio")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Se comparan los refugios del catálogo local con tu posición GPS/red y " +
                            "se elige el de menor distancia en línea recta. No es una búsqueda de " +
                            "refugios nuevos ni confirma que estén habilitados. Funciona sin internet " +
                            "si el dispositivo obtiene ubicación. En mapa y radar, Automático vuelve " +
                            "al más cercano tras consultar otro marcador.\n\n" +
                            "La distancia al refugio se calcula con la formula de Haversine y el " +
                            "rumbo inicial con trigonometria esferica. La brujula usa el sensor de " +
                            "rotacion del telefono y se corrige con la declinacion magnetica local " +
                            "(-1 grado). El tiempo de caminata se estima a 72 metros por minuto.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CarmenTextDim,
                    )
                }
            }

            CarmenCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel("Mapa base y licencia")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "\u00A9 OpenStreetMap contributors\n\n" +
                            "El mapa de calles, costa y cuerpos de agua es un extracto simplificado " +
                            "de OpenStreetMap distribuido bajo la licencia Open Database License " +
                            "(ODbL 1.0). Se consulta por HTTPS a Overpass API y se dibuja localmente " +
                            "con Canvas, sin teselas ni SDK de Google Maps. Si falla la red, se usa " +
                            "el mapa descargado o el incluido en el APK.\n\n" +
                            "El extracto cubre aproximadamente 18.610-18.690 N y 91.880-91.740 O. " +
                            "Los refugios se dibujan con sus coordenadas del repositorio local y no " +
                            "forman parte del mapa base de OpenStreetMap.\n\n" +
                            "Licencia: https://www.openstreetmap.org/copyright\n\n" +
                            "Costo actual: sin tarifa por consulta ni clave de pago en esta " +
                            "integración pública. Puede consumir datos móviles. Overpass tiene cuotas " +
                            "y no garantiza disponibilidad; una publicación masiva requiere planificar " +
                            "alojamiento/caché o un proveedor, que puede tener costo. Se debe mantener " +
                            "la atribución OSM y cumplir ODbL.\n\n" +
                            "La consulta pide una zona fija de Carmen, no envía tu ubicación GPS " +
                            "ni imágenes de cámara a Overpass; el servidor sí recibe tu IP.\n\n" +
                            "Política: https://dev.overpass-api.de/overpass-doc/en/preface/commons.html",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CarmenTextDim,
                    )
                }
            }

            CarmenCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel("Datos y trazabilidad")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Fuente: ${dataset.meta.fuente}\n\n" +
                        "Referencias públicas consultadas: La Jornada Maya (27-jun-2024), UNACAR Campus II, " +
                        "DIF Carmen, Waze/Google Maps y el registro público de Protección Civil. " +
                        "Las coordenadas aproximadas no prueban que un inmueble esté abierto o habilitado.\n\n" +
                            "Version del repositorio: ${dataset.meta.version}\n" +
                            "Actualizacion: ${dataset.meta.fechaActualizacion}\n" +
                            "Colonias: ${dataset.colonias.size} · Refugios: ${dataset.refugios.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CarmenTextDim,
                    )
                }
            }

            CarmenCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel("Pendientes antes de un uso real")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "1. Validar cotas, tirantes y refugios con Proteccion Civil y CONAGUA.\n" +
                            "2. Incorporar el modelo oficial de marejada ciclonica.\n" +
                            "3. Probar la precision de ARCore y la brujula en campo.\n" +
                            "4. Firmar el APK de release y revisar el permiso de ubicacion.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CarmenTextDim,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = "CarmenAR · Prototipo academico",
                style = MaterialTheme.typography.labelLarge,
                color = CarmenPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Proyecto final: Innovacion Local para I+D · Semanas 1 y 2\n" +
                    "Ciudad del Carmen, Campeche",
                style = MaterialTheme.typography.labelSmall,
                color = CarmenTextDim,
            )
            Text(
                text = "Construido con Kotlin, Jetpack Compose, ARCore y SceneView. " +
                    "Renderizado procedural: sin modelos 3D externos.",
                style = MaterialTheme.typography.labelSmall,
                color = CarmenAccent,
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}
