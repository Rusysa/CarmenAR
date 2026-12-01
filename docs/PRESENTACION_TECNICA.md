# CarmenAR — guion para una presentación técnica

**Título sugerido:** CarmenAR: orientación peatonal sin conexión hacia refugios de referencia en Ciudad del Carmen, Campeche.

**Contexto académico:** Innovación Local para I+D; *Prototipos Tecnológicos para el Desarrollo Sostenible y Urbano de Ciudad del Carmen*. Docente: Dra. Elvia Elvira Morales Turrubiates. Completar portada con nombre, grupo y fecha.

**Cómo usar este documento:** cada sección numerada propone una diapositiva. Usa la frase inicial en pantalla y los párrafos siguientes como notas del expositor. Para 12–15 minutos, combina 06–07 y 09–10, y lleva los fragmentos largos al anexo. Los bloques Kotlin se extraen del repositorio y están recortados; los ejemplos numéricos son ilustrativos, no mediciones de campo.

**Referencias al código:** los enlaces indican archivo y líneas de la revisión `1a9b562`. GitHub abre el rango resaltado; en un editor local, usa los números que aparecen en el texto del enlace. Los rangos pueden desplazarse si se edita el código después de esta revisión.

## Índice de rutas completas

Las rutas son **relativas a la raíz del repositorio**. Puedes copiarlas en el buscador de archivos de Android Studio sin abrir los enlaces. Las secciones numeradas indican qué líneas revisar para cada función.

| Parte | Ruta del archivo |
|---|---|
| Configuración Android | `app/build.gradle.kts` |
| Arranque | `app/src/main/java/mx/unacar/carmenaar/MainActivity.kt` |
| Navegación y estado compartido | `app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt` |
| Tema | `app/src/main/java/mx/unacar/carmenaar/ui/theme/Theme.kt` |
| Inicio | `app/src/main/java/mx/unacar/carmenaar/ui/HomeScreen.kt` |
| Mapa: proyección, capas y gestos | `app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt` |
| Radar y brújula visual | `app/src/main/java/mx/unacar/carmenaar/ui/RadarScreen.kt` |
| Lista de refugios | `app/src/main/java/mx/unacar/carmenaar/ui/SheltersScreen.kt` |
| Avisos, fuentes y privacidad | `app/src/main/java/mx/unacar/carmenaar/ui/AboutScreen.kt` |
| Tarjetas y encabezados | `app/src/main/java/mx/unacar/carmenaar/ui/components/Common.kt` |
| Filas y fichas de refugios | `app/src/main/java/mx/unacar/carmenaar/ui/components/ShelterRow.kt` |
| Carga y validación del mapa | `app/src/main/java/mx/unacar/carmenaar/data/MapRepository.kt` |
| Carga del catálogo | `app/src/main/java/mx/unacar/carmenaar/data/DatasetRepository.kt` |
| Cartografía precargada | `app/src/main/assets/mapa_carmen.json` |
| Catálogo precargado | `app/src/main/assets/refugios_carmen.json` |
| Importador de OpenStreetMap | `tools/Import-CarmenMap.ps1` |
| Ubicación, permisos de lectura y estados GPS | `app/src/main/java/mx/unacar/carmenaar/sensors/LocationSensor.kt` |
| Aceptación y antigüedad de muestras | `app/src/main/java/mx/unacar/carmenaar/domain/LocationFixPolicy.kt` |
| Rumbo del teléfono | `app/src/main/java/mx/unacar/carmenaar/sensors/CompassSensor.kt` |
| Distancia y rumbo geográficos | `app/src/main/java/mx/unacar/carmenaar/domain/GeoUtils.kt` |
| Orden de refugios por proximidad | `app/src/main/java/mx/unacar/carmenaar/domain/ShelterLocator.kt` |
| Grafo, Dijkstra y maniobras | `app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt` |
| Recálculo y guía compartida | `app/src/main/java/mx/unacar/carmenaar/ui/WalkingNavigation.kt` |
| Cámara y flecha 3D | `app/src/main/java/mx/unacar/carmenaar/ui/ArScreen.kt` |
| Calibración y alineación AR | `app/src/main/java/mx/unacar/carmenaar/domain/ArAlignment.kt` |
| Diálogo, reconocimiento y voz | `app/src/main/java/mx/unacar/carmenaar/ui/GemmaAssistantScreen.kt` |
| Peticiones a Google/OpenRouter y cifrado | `app/src/main/java/mx/unacar/carmenaar/data/GemmaRouteAssistant.kt` |
| Sitio y descarga del APK | `website/index.html`, `website/styles.css`, `website/app.js` |

## 01 · Qué es y qué problema aborda

**En pantalla:** «Mapa local, rutas por calles y orientación AR sin depender de una conexión».

CarmenAR es un prototipo Android de orientación hacia refugios de referencia en Ciudad del Carmen. La pregunta de diseño es: si la conectividad falla o resulta difícil interpretar un mapa, ¿puede el teléfono orientar usando datos que ya tiene guardados? La app combina un mapa vectorial, un catálogo, un grafo peatonal y los sensores del dispositivo. La cámara AR y el asistente por voz son ayudas opcionales, no requisitos para consultar el recorrido.

El antecedente académico son las inundaciones, pero **la app no las simula, mide ni predice**. No confirma que una sede esté abierta ni que una calle sea segura. No es una herramienta de evacuación validada: en una contingencia prevalecen las indicaciones de Protección Civil.

**Visual:** tres capturas propias: mapa, lista de pasos y cámara AR. Si todavía no tienes una captura AR con seguimiento real, marca el material como esquema, no como evidencia.

## 02 · Arquitectura: del dato local a la pantalla

**En pantalla:** «La ruta se calcula una vez por estado de navegación y se comparte entre vistas».

```text
APK                                      Dispositivo
mapa_carmen.json → MapRepository         LocationManager → DeviceLocation
refugios_carmen.json → DatasetRepository  Sensores → rumbo del teléfono
                     \                     /
                      CarmenApp: origen, destino y pantalla
                            ↓
           rememberGuiaPeatonal → WalkingGraph.calcular
                            ↓
                  GuiaPeatonal / RutaPeatonal
                      ↙          ↓         ↘
                  Mapa 2D      Radar     Cámara AR
                                            ↓ opcional
                                  Asistente → API en internet
```

**Separación por responsabilidad:**

| Capa | Qué hace |
|---|---|
| `data/` | Carga y convierte JSON en modelos Kotlin; también contiene el cliente del asistente y el almacenamiento de claves. |
| `domain/` | Calcula distancia, rumbo, rutas, política de muestras GPS y alineación de AR. Estas operaciones no dependen de la interfaz. |
| `sensors/` | Conecta las APIs Android de ubicación y orientación con el estado que consume Compose. |
| `ui/` | Coordina pantallas y eventos; dibuja el mapa y radar 2D y compone la escena AR. |
| `website/`, `tools/` | Sitio de descarga independiente y preparación del mapa en desarrollo, respectivamente. |

**Stack:** Kotlin, Jetpack Compose/Material 3, corrutinas, Canvas, Android LocationManager/SensorManager, ARCore + SceneView, Android Keystore. Configuración del proyecto: JVM 21, SDK mínimo 26, compile/target 37. Fuente: [`app/build.gradle.kts`](../app/build.gradle.kts).

**Dónde verlo:** [`app/build.gradle.kts`, L8–23](../app/build.gradle.kts#L8-L23) (SDK y versión), [L47–55](../app/build.gradle.kts#L47-L55) (Java y Compose), [L73–77](../app/build.gradle.kts#L73-L77) (Kotlin/JVM) y [L92–106](../app/build.gradle.kts#L92-L106) (dependencias). [`CarmenApp.kt`, L63–106](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L63-L106) inicia el catálogo, el mapa y el estado; [L204–240](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L204-L240) conecta origen, destino y guía.

## 03 · Interfaz: cómo Compose organiza la navegación

**En pantalla:** «El estado baja a la vista; la interacción vuelve mediante callbacks».

[`MainActivity.kt`](../app/src/main/java/mx/unacar/carmenaar/MainActivity.kt) llama a `setContent`, aplica `CarmenARTheme` y abre `CarmenAppRoot`. El modo sistema/claro/oscuro se guarda en preferencias. [`CarmenApp.kt`](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt) carga el catálogo, conserva la pantalla, el origen manual y el ID de destino con `rememberSaveable`, y elige qué función `@Composable` mostrar mediante `when (pantallaActual)`. Los callbacks de las pantallas actualizan ese estado; Compose recompone las partes afectadas.

| Interfaz | Qué mostrar | Qué hay detrás |
|---|---|---|
| Inicio | Estado de ubicación, refugio cercano si procede, accesos a mapa/AR/brújula/catálogo, tema y activación del asistente. | `HomeScreen` recibe resultados y callbacks; no calcula la ruta. |
| Mapa y mi posición | Posición, origen manual, refugios, ruta, escala, zoom, centrado, **Ficha** y **Pasos**. | `MapScreen`, `MapaCanvas`, `ProyeccionMapa` y la guía compartida. |
| Brújula / radar | Rumbo, referencias radiales, selección de refugio, instrucciones por calles si hay ruta. | `RadarScreen` y `RadarCanvas` combinan dos fuentes: proximidad geográfica y resultado del grafo. |
| Refugios | Lista y detalle de una sede de referencia. | `SheltersScreen` emplea `LazyColumn` con claves por ID. Seleccionar una ficha dentro del catálogo es un estado de esa pantalla, no la selección de ruta del mapa. |
| AR | Cámara, flecha 3D cuando procede, panel compacto/expandido, recalibración y micrófono opcional. | `ArScreen` alimenta la escena con la guía en vivo y la orientación del teléfono. |
| Acerca de | Fuentes, licencia, permisos, privacidad y límites. | `AboutScreen` presenta los avisos y datos del catálogo local. |

Componentes como `CarmenCard`, `ScreenHeader` y `ShelterRow` reutilizan el lenguaje visual. Los estados de error, ausencia de GPS y vista previa se explican con texto: no se sustituye un estado desconocido por una flecha inventada.

**Dónde verlo por pantalla:**

| Parte | Archivo y líneas |
|---|---|
| Arranque y tema persistido | [`MainActivity.kt`, L16–38](../app/src/main/java/mx/unacar/carmenaar/MainActivity.kt#L16-L38); [`Theme.kt`, L179–200](../app/src/main/java/mx/unacar/carmenaar/ui/theme/Theme.kt#L179-L200). |
| Estado y navegación por callbacks | [`CarmenApp.kt`, L90–106](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L90-L106) y [L258–363](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L258-L363). |
| Inicio y activación del asistente | [`HomeScreen.kt`, L42–185](../app/src/main/java/mx/unacar/carmenaar/ui/HomeScreen.kt#L42-L185); persistencia en [`CarmenApp.kt`, L281–309](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L281-L309). |
| Mapa, ficha y pasos | [`MapScreen.kt`, L101 en adelante](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L101); [L419–493](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L419-L493) para los diálogos. |
| Radar y catálogo | [`RadarScreen.kt`, L63–194](../app/src/main/java/mx/unacar/carmenaar/ui/RadarScreen.kt#L63-L194); [`SheltersScreen.kt`, L31–98](../app/src/main/java/mx/unacar/carmenaar/ui/SheltersScreen.kt#L31-L98). |
| HUD de cámara y Acerca de | [`ArScreen.kt`, L224–369](../app/src/main/java/mx/unacar/carmenaar/ui/ArScreen.kt#L224-L369); [`AboutScreen.kt`, L24–64](../app/src/main/java/mx/unacar/carmenaar/ui/AboutScreen.kt#L24-L64). |
| Componentes reutilizables | [`Common.kt`, L45](../app/src/main/java/mx/unacar/carmenaar/ui/components/Common.kt#L45) (`CarmenCard`) y [L102](../app/src/main/java/mx/unacar/carmenaar/ui/components/Common.kt#L102) (`ScreenHeader`); [`ShelterRow.kt`, L34](../app/src/main/java/mx/unacar/carmenaar/ui/components/ShelterRow.kt#L34) (fila) y [L101](../app/src/main/java/mx/unacar/carmenaar/ui/components/ShelterRow.kt#L101) (ficha). |

## 04 · De OpenStreetMap al APK

**En pantalla:** «Descargar datos es tarea de desarrollo, no del usuario».

[`Import-CarmenMap.ps1`](../tools/Import-CarmenMap.ps1) transforma un extracto de Overpass (o un JSON existente indicado por `-SourceFile`) en el asset local. Incluye geometría de vialidades, costa y agua cartográfica; conserva identificadores OSM, nombres, sentido peatonal y ciertas barreras. El importador interpreta etiquetas como `foot`, `access`, `oneway:foot`, `foot:forward` y `foot:backward`. No es una verificación universal de accesibilidad.

| Asset en `app/src/main/assets/` | Qué contiene y cómo se interpreta |
|---|---|
| `mapa_carmen.json` | En el extracto fechado el 26/11/2026 hay 3,380 registros de vialidad, 15 trazos de costa, 21 geometrías de agua y 18 IDs de barrera. Los registros de vialidad no equivalen al número de aristas transitables. Cobertura: lat. `18.61…18.69`, lon. `-91.88…-91.74`. |
| `refugios_carmen.json` | Seis sedes de referencia (entre ellas UNACAR Campus II, Cancha Revolución y DIF Carmen), cuatro referencias de colonia y datos históricos de escenarios. Los campos históricos no se usan para simular inundación en Inicio o AR. |

En una vialidad del JSON, `c` es la clase, `p` guarda puntos `[lat, lon]`, `n` guarda los IDs que corresponden a dichos puntos, `nombre` etiqueta el tramo y `pie` codifica el sentido. `0` permite ambos sentidos; `1` el orden de los nodos; `-1` el inverso. El valor `2` del importador excluye la vía del grafo peatonal, aunque su geometría puede seguir dibujándose. [`MapRepository.kt`, L11–24](../app/src/main/java/mx/unacar/carmenaar/data/MapRepository.kt#L11-L24) lee en `Dispatchers.IO`; [L29–93](../app/src/main/java/mx/unacar/carmenaar/data/MapRepository.kt#L29-L93) valida límites, centro, geometría y coherencia de nodos; [L102–112](../app/src/main/java/mx/unacar/carmenaar/data/MapRepository.kt#L102-L112) valida cada coordenada. No hay teselas, descargas iniciales ni servidor de rutas. Atribución: **© OpenStreetMap contributors · ODbL 1.0**.

**Importador:** [`Import-CarmenMap.ps1`, L13–22](../tools/Import-CarmenMap.ps1#L13-L22) (origen del extracto), [L24–32](../tools/Import-CarmenMap.ps1#L24-L32) (sentidos) y [L39–84](../tools/Import-CarmenMap.ps1#L39-L84) (barreras, geometría y salida JSON). **Catálogo:** [`DatasetRepository.kt`, L15–24](../app/src/main/java/mx/unacar/carmenaar/data/DatasetRepository.kt#L15-L24) (lectura local) y [L38–82](../app/src/main/java/mx/unacar/carmenaar/data/DatasetRepository.kt#L38-L82) (escenarios históricos, colonias y refugios).

## 05 · Ubicación, permisos y brújula

**En pantalla:** «Tener un marcador no significa tener una lectura apta para guiar».

[`LocationSensor.kt`](../app/src/main/java/mx/unacar/carmenaar/sensors/LocationSensor.kt) escucha GPS/red mediante `LocationManager` mientras la app está visible. La política de [`LocationFixPolicy.kt`](../app/src/main/java/mx/unacar/carmenaar/domain/LocationFixPolicy.kt) usa tiempo monotónico: rechaza muestras con tiempo inválido, repetido, anterior o con más de 120 s; una muestra posterior pero menos precisa puede aceptarse si es al menos 10 s más nueva. En API 30+ se añade una adquisición puntual: al pasar 20 s sin nueva lectura, se avisa y la escucha continua puede seguir. No se promete fijar posición en ese plazo.

**Fragmento — `canGuideWalking`:** [`LocationSensor.kt`, L59–63](../app/src/main/java/mx/unacar/carmenaar/sensors/LocationSensor.kt#L59-L63).

```kotlin
val canGuideWalking: Boolean
    get() = hasUsableFix && precisePermissionGranted &&
        ageMillis != null && ageMillis <= WALKING_MAX_AGE_MILLIS &&
        accuracyM != null && accuracyM.isFinite() && accuracyM in 0f..WALKING_MAX_ACCURACY_M
```

- **Posición utilizable:** válida, autorizada, no caducada y sin proveedores explícitamente desactivados. Puede servir como origen de vista previa.
- **Guía en vivo:** además exige permiso preciso, antigüedad de hasta 30 s y precisión reportada de hasta 60 m. Por encima de 35 m se avisa que la posición es estimada.
- **Origen manual:** tocar el mapa permite consultar, no seguir el movimiento. La colonia de respaldo en radar/listado es demostrativa, no GPS. Fuera de cobertura no se fabrica una ruta.
- **Rumbo del teléfono:** [`CompassSensor.kt`](../app/src/main/java/mx/unacar/carmenaar/sensors/CompassSensor.kt) prefiere el vector de rotación y usa acelerómetro/magnetómetro como alternativa; suaviza los valores y aplica una declinación local aproximada de −1°. No es lo mismo que el rumbo de la calle.

**Dónde verlo:** [`LocationFixPolicy.kt`, L3–27](../app/src/main/java/mx/unacar/carmenaar/domain/LocationFixPolicy.kt#L3-L27) (aceptación de muestras); [`LocationSensor.kt`, L235–286](../app/src/main/java/mx/unacar/carmenaar/sensors/LocationSensor.kt#L235-L286) (adquisición), [L302–353](../app/src/main/java/mx/unacar/carmenaar/sensors/LocationSensor.kt#L302-L353) (ciclo de vida y constantes) y [L51–93](../app/src/main/java/mx/unacar/carmenaar/sensors/LocationSensor.kt#L51-L93) (estados y avisos). [`CompassSensor.kt`, L19–94](../app/src/main/java/mx/unacar/carmenaar/sensors/CompassSensor.kt#L19-L94) (sensores y publicación de rumbo). [`CarmenApp.kt`, L103–134](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L103-L134) (permisos) y [L188–240](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L188-L240) (origen manual/GPS y respaldo demostrativo).

## 06 · Render del mapa: de latitud y longitud a píxeles

**En pantalla:** «El mapa es vectorial: los puntos del JSON se convierten en trazos».

En [`MapScreen.kt`](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt), `construirPaths` genera un `Path` por tipo de calle agrupando polilíneas; agrega la costa como trazos y cierra los polígonos de agua. `remember(mapa)` reutiliza esa geometría aunque cambie el zoom o la posición. La proyección local es equirectangular: la relación ancho/alto incorpora `cos(latitud media)` para corregir la escala longitudinal en esta zona. La latitud se invierte porque el eje Y de pantalla crece hacia abajo.

**Fragmento — `ProyeccionMapa.pantalla`:** [`MapScreen.kt`, L1159–1166](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L1159-L1166). Para el contexto: [L526–534](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L526-L534) (caché), [L1038–1072](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L1038-L1072) (construcción de `Path`) y [L1131–1174](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L1131-L1174) (escala, proyección, inversa y relación de aspecto).

```kotlin
fun pantalla(lat: Double, lon: Double): Offset {
    val x = ((lon - meta.minLon) / (meta.maxLon - meta.minLon)) * aspectX
    val y = (meta.maxLat - lat) / (meta.maxLat - meta.minLat)
    return Offset(
        x = origenX + x.toFloat() * escala,
        y = origenY + y.toFloat() * escala,
    )
}
```

`escala` incorpora tamaño del Canvas y zoom; `origenX/Y` coloca el centro geográfico elegido en el centro visual y añade el desplazamiento de la vista. `geografica` invierte esa misma transformación: el toque puede convertirse en un punto real `[lat, lon]`. Esta proyección sirve para dibujar; **no** se usan los píxeles del mapa para pesar las aristas del grafo.

**Visual:** diagrama `[lat, lon] → coordenadas normalizadas → escala y desplazamiento → píxel`; dibuja latitud aumentando hacia arriba, Y aumentando hacia abajo.

## 07 · Capas gráficas y manejo de gestos

**En pantalla:** «Con los mismos datos se dibuja el fondo y se responde al toque».

1. `Canvas` recorta al rectángulo visible, pinta fondo, agua, calles por jerarquía y costa. El grosor de calle en el espacio del mapa se divide por la escala, de modo que escalar la geometría no infla proporcionalmente los trazos en pantalla.
2. Después dibuja etiquetas de colonia, ruta, marcadores, posición y escala. La ruta convierte `ruta.puntos` a píxeles y une puntos consecutivos con `lineTo`; tiene contorno y una línea principal para distinguirla del fondo. El halo de ubicación representa la precisión reportada, no una zona segura.
3. Un toque sin arrastre elige un origen cuando **Elegir mi punto** está activo; en modo normal selecciona el refugio visualmente más cercano al toque si cae dentro de `30 dp`.
4. `MapGestureState` aplica un umbral de movimiento antes de tratar la interacción como gesto. Si hubo dos dedos, aplica zoom y descarta el paneo; con un dedo, arrastra y suspende el seguimiento GPS. El zoom se limita a `0.5×–8×`. El botón **◎** recentra y **C** muestra la vista general de Carmen.

**Visual:** captura del mapa con cuatro llamadas: línea de ruta, halo, marcador de refugio y controles de cámara del mapa (zoom y centrado).

**Dónde verlo en `MapScreen.kt`:** [L558–628](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L558-L628) (toque y detección de gestos), [L641–696](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L641-L696) (capas base y etiquetas), [L699–733](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L699-L733) (trazado de ruta), [L736–825](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L736-L825) (marcadores, posición y escala), [L299–352](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L299-L352) (estado de zoom, paneo y centrado), [L1107–1129](../app/src/main/java/mx/unacar/carmenaar/ui/MapScreen.kt#L1107-L1129) (`MapGestureState`).

## 08 · Dos búsquedas distintas: refugio cercano y camino corto

**En pantalla:** «Cercano en línea recta no es lo mismo que cercano por calles».

[`ShelterLocator.kt`](../app/src/main/java/mx/unacar/carmenaar/domain/ShelterLocator.kt) recorre el catálogo, calcula distancia y rumbo a cada sede y devuelve la lista ordenada por distancia. La función de distancia en [`GeoUtils.kt`](../app/src/main/java/mx/unacar/carmenaar/domain/GeoUtils.kt) es Haversine: convierte diferencias a radianes, calcula el ángulo central y lo multiplica por el radio terrestre medio `6,371,008.8 m`. El rumbo inicial emplea `atan2` y se normaliza a `[0°, 360°)`; `0°` es norte y `90°` este.

El primer resultado puede ser el destino automático; una selección explícita tiene prioridad. **Dijkstra calcula la ruta a ese destino, no compara rutas a todos los refugios**. Ejemplo ilustrativo: A está a 180 m en línea recta pero a 500 m por calles; B está a 250 m en línea recta pero a 330 m por calles. El ranking automático pone A primero. También es posible que A no esté conectada a la red y no se encuentre una ruta.

**Dónde verlo:** [`ShelterLocator.kt`, L14–49](../app/src/main/java/mx/unacar/carmenaar/domain/ShelterLocator.kt#L14-L49) (cálculo y orden); [`GeoUtils.kt`, L15–55](../app/src/main/java/mx/unacar/carmenaar/domain/GeoUtils.kt#L15-L55) (Haversine, rumbo y diferencia angular); [`CarmenApp.kt`, L219–240](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L219-L240) (elección del destino y envío a la guía).

## 09 · Cómo se construye el grafo peatonal

**En pantalla:** «Un nodo compartido conecta calles; un cruce visual no basta».

[`WalkingGraph.kt`](../app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt) distingue los tramos físicos (dos puntos consecutivos) de las aristas de búsqueda (dirección y peso). Por cada par de IDs consecutivos, valida que los puntos estén dentro de cobertura, que no tengan un extremo marcado como barrera y que el tramo no sea degenerado. Cada arista pesa la distancia geográfica en metros.

**Fragmento — creación de aristas dirigidas:** [`WalkingGraph.kt`, L48–49](../app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt#L48-L49). Ver también [L20–53](../app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt#L20-L53) (grafo), [L58–71](../app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt#L58-L71) (radios y aristas virtuales) y [L157–173](../app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt#L157-L173) (proyección al tramo).

```kotlin
if (via.sentidoPeatonal >= 0) agregar(conexiones, Arista(a, b, metros, nombre))
if (via.sentidoPeatonal <= 0) agregar(conexiones, Arista(b, a, metros, nombre))
```

**Ajuste de origen y destino:** las coordenadas del usuario y de la sede normalmente no coinciden con un nodo. `ajustar` recorre los tramos y proyecta cada punto sobre el segmento `A→B` con un producto escalar; limita `t = (P−A)·(B−A)/|B−A|²` a `[0, 1]` y evalúa la distancia al punto proyectado. Usa una aproximación local con `cos(latitud)` en longitud para la proyección; la comparación de candidatos usa distancia geográfica. Solo toma el tramo más cercano de cada extremo, si el origen queda a ≤45 m y la sede a ≤100 m.

Luego añade nodos virtuales `INICIO` y `FIN` con aristas parciales, respetando sentidos. Si los dos ajustes están sobre el mismo tramo y el sentido lo permite, añade una conexión directa entre ambos. El costo final mide la parte **por red**, no el acercamiento desde el punto real ni la búsqueda de la puerta de acceso. Si los tramos elegidos quedan desconectados, no se dibuja un atajo recto.

**Visual:** dibuja un paso elevado sin nodo compartido y, en otro esquema, un GPS desplazado lateralmente cuyo pie de proyección cae a mitad de una arista.

## 10 · Dijkstra y generación de instrucciones

**En pantalla:** «La cola de prioridad siempre procesa primero el menor costo conocido».

1. Inicializa `coste[INICIO] = 0`; la `PriorityQueue` prioriza distancia acumulada. `previas` guarda la arista que permitió alcanzar cada nodo con el menor costo encontrado.
2. Extrae el nodo más barato; descarta entradas antiguas que ya no coincidan con `coste`. Como los pesos son no negativos, al extraer `FIN` se puede terminar.
3. Relaja cada arista normal o virtual. Si el costo nuevo mejora al anterior, actualiza el costo, guarda el predecesor y encola el destino.
4. Si no hay costo para `FIN`, devuelve `null`. Si lo hay, recorre `previas` de fin a inicio, invierte la secuencia y genera la polilínea.

**Fragmento — relajación de aristas:** [`WalkingGraph.kt`, L80–87](../app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt#L80-L87). El bucle y la reconstrucción están en [L72–104](../app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt#L72-L104); las maniobras, el rumbo y la llegada en [L105–154](../app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt#L105-L154).

```kotlin
fun visitar(arista: Arista) {
    val suma = actual.distancia + arista.metros
    if (suma < (coste[arista.b] ?: Double.POSITIVE_INFINITY)) {
        coste[arista.b] = suma
        previas[arista.b] = arista
        cola.add(Entrada(arista.b, suma))
    }
}
```

**Ejemplo de pizarra:** `S→A=50`, `S→B=20`, `B→A=15`, `A→T=30`, `B→T=80`. La cola procesa B antes que A, mejora A de 50 a 35 y después encuentra T con 65. Resultado `S→B→A→T`, 65 m. Este es un grafo ilustrativo, no un recorrido real.

**De aristas a maniobras:** se agrupan segmentos de la misma calle mientras el giro sea menor de 40°. Un cambio de nombre o un giro de al menos 40° abre un paso; los giros relativos positivos son a la derecha, los negativos a la izquierda, y una magnitud de 155° o más indica vuelta. El rumbo de guía apunta hacia un objetivo local de hasta unos 14 m de recorrido o el comienzo de la siguiente maniobra cuando corresponde; si el usuario está a más de 12 m del tramo, apunta primero al punto ajustado. La llegada por red se marca con costo ≤12 m y ajuste del origen ≤15 m. Si el punto ajustado de destino queda a más de 12 m de la sede, el paso final pide confirmar su entrada.

## 11 · Cómo se mantiene actualizada la ruta

**En pantalla:** «El mismo resultado alimenta el trazo, los pasos y el rumbo de guía».

[`WalkingNavigation.kt`](../app/src/main/java/mx/unacar/carmenaar/ui/WalkingNavigation.kt) construye `WalkingGraph` con `produceState` ligado al mapa. La construcción y la búsqueda se hacen en `Dispatchers.Default` para no ocupar el hilo de la interfaz. Recalcula al cambiar la solicitud (red, destino o modo manual) o su origen. Puede conservar el resultado anterior mientras llega el siguiente si sigue siendo la misma solicitud y el desplazamiento no manual es menor de 15 m. No reutiliza la ruta de otro destino o mapa.

`RutaPeatonal` devuelve `puntos`, `pasos`, `metros`, `rumbo` y `llegada`. `GuiaPeatonal` añade estado, aviso de ubicación y la distinción entre vista previa y vivo. `indicacionActual()` puede anunciar «En …, gira …» si el siguiente giro está a 45 m o menos según el paso actual. En AR solo se activa el rumbo de la flecha con `guia.enVivo`; al abrir la cámara se abandona el origen manual.

**Dónde verlo:** [`WalkingGraph.kt`, L10–18](../app/src/main/java/mx/unacar/carmenaar/domain/WalkingGraph.kt#L10-L18) (resultado); [`WalkingNavigation.kt`, L15–31](../app/src/main/java/mx/unacar/carmenaar/ui/WalkingNavigation.kt#L15-L31) (modelo e indicación), [L37–64](../app/src/main/java/mx/unacar/carmenaar/ui/WalkingNavigation.kt#L37-L64) (recálculo) y [L65–89](../app/src/main/java/mx/unacar/carmenaar/ui/WalkingNavigation.kt#L65-L89) (reutilización y errores). [`CarmenApp.kt`, L144–178](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L144-L178) (entrada a AR) y [`ArScreen.kt`, L94–100](../app/src/main/java/mx/unacar/carmenaar/ui/ArScreen.kt#L94-L100) (filtro de guía en vivo).

## 12 · Radar: orientación 2D sin ARCore

**En pantalla:** «La gráfica radial no es el trazado por calles».

[`RadarScreen.kt`](../app/src/main/java/mx/unacar/carmenaar/ui/RadarScreen.kt) dibuja tres anillos, ejes cardinales y los refugios por rumbo y distancia geográfica. Norte queda arriba; convierte coordenadas polares a píxeles y limita los puntos fuera de alcance al borde:

**Fragmento — `puntoEnRadar`:** [`RadarScreen.kt`, L357–370](../app/src/main/java/mx/unacar/carmenaar/ui/RadarScreen.kt#L357-L370). Ver [L101–121](../app/src/main/java/mx/unacar/carmenaar/ui/RadarScreen.kt#L101-L121) (panel de ruta) y [L226–319](../app/src/main/java/mx/unacar/carmenaar/ui/RadarScreen.kt#L226-L319) (toque, anillos, ejes y puntos).

```kotlin
val r = (distanciaM / alcanceM).coerceIn(0.0, 1.0).toFloat() * radius
val rad = Math.toRadians(rumboGrados)
return Offset(
    x = center.x + sin(rad).toFloat() * r,
    y = center.y - cos(rad).toFloat() * r,
)
```

Por separado, el panel de navegación muestra instrucciones y metros **por calles** de la guía compartida. El rumbo relativo compara el rumbo objetivo con el del teléfono: si el tramo va a `90°` y el teléfono apunta a `30°`, queda `60°` a la derecha. La gráfica sigue siendo utilizable como referencia 2D aunque no se pueda abrir la cámara AR.

## 13 · AR: calibrar el norte y dibujar la flecha

**En pantalla:** «La cámara da una pose en ejes locales; la brújula la relaciona con el norte».

1. `CarmenApp` comprueba que Servicios de Google Play para RA esté instalado y habilitado, y solicita permiso de cámara. La sesión todavía puede fallar por incompatibilidad. La app no instala dichos servicios.
2. [`ArScreen.kt`](../app/src/main/java/mx/unacar/carmenaar/ui/ArScreen.kt) abre `ARSceneView`, sin búsqueda ni dibujo de planos. Por fotograma lee `trackingState`, el eje Z de cámara y el rumbo de brújula. [`ArAlignment.kt`](../app/src/main/java/mx/unacar/carmenaar/domain/ArAlignment.kt) toma la proyección horizontal; no calibra mirando casi verticalmente. Cámara y brújula deben permanecer dentro de una ventana de 3° respecto de sus primeras muestras durante al menos 1.2 s.
3. `northOffset` obtiene `ángulo AR de cámara − rumbo geográfico`, normalizado. `targetRotation` convierte el rumbo de la ruta al mundo AR con el signo que corresponde a una flecha que por defecto apunta hacia `−Z`. Se suaviza el giro por fotograma usando la diferencia angular corta; **Recalibrar rumbo** vuelve a estimar la relación con el norte.
4. El centro visual se define en coordenadas locales de cámara: `floatArrayOf(0f, -0.24f, -1.65f)`. La pose orientada al display lo transforma al mundo AR, lo que adapta la posición a la rotación de la pantalla. Un `CubeNode` hace el cuerpo y un `ConeNode` de cuatro lados hace la punta. Es geometría generada por código, no un modelo descargado ni un objeto anclado a la calle.

**Fragmento — posición y giro del indicador:** [`ArScreen.kt`, L173–175](../app/src/main/java/mx/unacar/carmenaar/ui/ArScreen.kt#L173-L175). En el mismo archivo: [L92–107](../app/src/main/java/mx/unacar/carmenaar/ui/ArScreen.kt#L92-L107) (estado y centro visual), [L120–165](../app/src/main/java/mx/unacar/carmenaar/ui/ArScreen.kt#L120-L165) (sesión y calibración), [L168–209](../app/src/main/java/mx/unacar/carmenaar/ui/ArScreen.kt#L168-L209) (suavizado y malla). Las fórmulas y ventanas de estabilidad están en [`ArAlignment.kt`, L6–49](../app/src/main/java/mx/unacar/carmenaar/domain/ArAlignment.kt#L6-L49); el permiso de cámara y la comprobación de ARCore en [`CarmenApp.kt`, L136–178](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L136-L178).

```kotlin
frame.camera.displayOrientedPose.transformPoint(centroVisual, 0, centroMundo, 0)
posicionFlecha = Position(centroMundo[0], centroMundo[1], centroMundo[2])
val objetivo = ArAlignment.targetRotation(norte, rumboPeatonal)
```

La flecha se oculta si falta rumbo de ruta en vivo, calibración, tracking o sesión válida. El HUD y sus avisos explican el estado; mapa y brújula son alternativas cuando no hay AR. **Visual:** esquema con ejes de cámara, norte geográfico y flecha de la próxima calle.

## 14 · Asistente: voz, proveedores y privacidad

**En pantalla:** «La IA explica una indicación existente; no calcula ni modifica la ruta».

```text
Activar en Inicio → micrófono en AR → permiso cuando se solicita voz
        → SpeechRecognizer (es-MX) o pregunta escrita
        → Preguntar → proveedor seleccionado + contexto de ruta textual
        → texto visible → TextToSpeech del teléfono
```

[`GemmaAssistantScreen.kt`](../app/src/main/java/mx/unacar/carmenaar/ui/GemmaAssistantScreen.kt) muestra el diálogo. El reconocimiento usa servicio local si está disponible y, si no, el configurado en Android; este puede depender de internet. La transcripción rellena el campo, pero **Preguntar** envía la solicitud. Al recibir la respuesta, el motor TTS del teléfono intenta leerla si está listo; prioriza voces en español de México y Latinoamérica.

| Proveedor | Petición y lectura de respuesta |
|---|---|
| Google AI Studio | `generateContent`, modelos `gemma-4-31b-it` y `gemma-4-26b-a4b-it`. Lee texto de `candidates[0].content.parts`. |
| OpenRouter | `chat/completions`; permite `openrouter/free` o un modelo textual `:free` del catálogo dinámico filtrado por precio de entrada cero. Lee `choices[0].message.content`. El límite de salida es **512 tokens**: algunos modelos gastan parte del presupuesto en razonamiento. Si llega vacío, se informa el motivo cuando está disponible, por ejemplo `finish_reason: length`. |

[`GemmaRouteAssistant.kt`](../app/src/main/java/mx/unacar/carmenaar/data/GemmaRouteAssistant.kt) autentica cada proveedor con su propia clave; `GemmaApiKeyStore` cifra cada una con AES-GCM y Android Keystore. No se empaquetan claves. La solicitud al proveedor incluye pregunta, nombre de destino, indicación, distancia restante e indicación siguiente cuando existen; no se adjuntan campos de coordenadas GPS, audio ni imágenes. Lo que se escriba o dicte sí puede contener información personal: no introducirla. El prompt pide respuestas de hasta dos frases en español mexicano y prohíbe inventar rutas o condiciones de seguridad; **no garantiza que el modelo obedezca**. Si no hay red o cuota, mapa y ruta local permanecen independientes.

**Dónde verlo:**

| Parte | Archivo y líneas |
|---|---|
| Activar desde Inicio y abrir el diálogo en AR | [`CarmenApp.kt`, L302–306](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L302-L306); [`ArScreen.kt`, L230–253](../app/src/main/java/mx/unacar/carmenaar/ui/ArScreen.kt#L230-L253). |
| Voz, permiso y reproducción | [`GemmaAssistantScreen.kt`, L129–175](../app/src/main/java/mx/unacar/carmenaar/ui/GemmaAssistantScreen.kt#L129-L175) (reconocedor y transcripción), [L178–209](../app/src/main/java/mx/unacar/carmenaar/ui/GemmaAssistantScreen.kt#L178-L209) (elección de voz), [L221–254](../app/src/main/java/mx/unacar/carmenaar/ui/GemmaAssistantScreen.kt#L221-L254) (`es-MX` y permiso) y [L424–478](../app/src/main/java/mx/unacar/carmenaar/ui/GemmaAssistantScreen.kt#L424-L478) (**Preguntar** y reproducción). |
| Selección de proveedor y modelos | [`GemmaAssistantScreen.kt`, L98–127](../app/src/main/java/mx/unacar/carmenaar/ui/GemmaAssistantScreen.kt#L98-L127) (refrescar catálogo) y [L279–346](../app/src/main/java/mx/unacar/carmenaar/ui/GemmaAssistantScreen.kt#L279-L346) (selectores). |
| Claves y catálogo gratuito | [`GemmaRouteAssistant.kt`, L28–90](../app/src/main/java/mx/unacar/carmenaar/data/GemmaRouteAssistant.kt#L28-L90) (cifrado) y [L94–132](../app/src/main/java/mx/unacar/carmenaar/data/GemmaRouteAssistant.kt#L94-L132) (consulta y filtro). |
| Contexto, petición y respuesta | [`CarmenApp.kt`, L241–256](../app/src/main/java/mx/unacar/carmenaar/ui/CarmenApp.kt#L241-L256) (contexto local); [`GemmaRouteAssistant.kt`, L134–213](../app/src/main/java/mx/unacar/carmenaar/data/GemmaRouteAssistant.kt#L134-L213) (prompt, cuerpos y autenticación), [L177–180](../app/src/main/java/mx/unacar/carmenaar/data/GemmaRouteAssistant.kt#L177-L180) (512 tokens) y [L215–278](../app/src/main/java/mx/unacar/carmenaar/data/GemmaRouteAssistant.kt#L215-L278) (respuesta, errores y `finish_reason`). |

## 15 · Página de descarga, release y verificación

**En pantalla:** «GitHub aloja el APK; el sitio solo resuelve el enlace».

[`website/index.html`](../website/index.html) presenta el proyecto; [`website/styles.css`](../website/styles.css) adapta la página a escritorio y móvil; [`website/app.js`](../website/app.js) consulta `GET https://api.github.com/repos/Rusysa/CarmenAR/releases/latest`. Selecciona el primer asset `.apk` y usa su `browser_download_url`; si no puede obtener un APK, deja acceso a la publicación de GitHub. Vercel se configura con `website/` como raíz, framework **Other** y sin build; Gradle no procesa el sitio.

El [release `v1.0.0-debug`](https://github.com/Rusysa/CarmenAR/releases/tag/v1.0.0-debug) ofrece un APK de pruebas con identificador `mx.unacar.carmenaar.debug` y firma Android Debug. Eso demuestra que existe un artefacto distribuido, **no** que cada función esté validada en campo. Una distribución estable requiere gestionar una firma propia y mantenerla para las actualizaciones.

**Dónde verlo:** [`website/index.html`, L30–111](../website/index.html#L30-L111) (portada y botón); [`website/styles.css`, L306–322](../website/styles.css#L306-L322) (diseño móvil y reducción de movimiento); [`website/app.js`, L2–24](../website/app.js#L2-L24) (consulta), [L25–39](../website/app.js#L25-L39) (selección del APK) y [L41–47](../website/app.js#L41-L47) (fallback). La variante debug se configura en [`app/build.gradle.kts`, L8–30](../app/build.gradle.kts#L8-L30).

## 16 · Demostración, límites y cierre

**En pantalla:** «El núcleo es local: datos precargados + búsqueda por calles + presentación».

| Qué mostrar | Cómo prepararlo | Qué verificar o explicar |
|---|---|---|
| Primer uso sin internet | Abre en modo avión y elige un origen manual dentro del mapa. | Se dibujan calles y refugios sin descarga; **Pasos** indica que se trata de una vista previa. No dependas de conseguir un fix GPS en una sala. |
| Ranking frente a ruta | Elige un refugio, consulta **Ficha** y abre **Pasos**. | Diferencia distancia de referencia y longitud por calles. No afirmes que el refugio automático es el más corto por la red. |
| Gestos y 2D | Usa pinza, arrastre, **C** y radar. | Muestra la diferencia entre una proyección de mapa y una visualización radial. |
| Flecha AR | Usa equipo compatible, luz suficiente y un lugar seguro con lectura GPS apta. Prepara capturas de respaldo. | Compara el rumbo con el primer tramo, recalibra y prueba qué ocurre al perder tracking. No hagas la demo en una emergencia ni caminando sin mirar el entorno. |
| Asistente | Actívalo, usa una clave propia ya configurada y formula «¿Qué sigue?». | La voz o el texto explican el paso. Sin red o si el modelo falla, vuelve al mapa. No proyectes claves ni datos personales. |

**Validación a presentar honestamente:** el repo contiene pruebas JVM de `WalkingGraph`, `GeoUtils`, `ShelterLocator`, proyección y gestos de mapa, validación del JSON, política GPS y alineación AR. No se ejecutaron para preparar este guion. El [historial](HISTORIAL_VALIDACION.md) corresponde a revisiones previas; el [protocolo actual](VALIDACION.md) distingue lo pendiente en dispositivo. Faltan comprobaciones de cobertura y precisión en campo, accesibilidad, vigencia de refugios con Protección Civil, y comportamiento de voz/modelos con distintas configuraciones.

**Frase de cierre:** «CarmenAR no conoce el estado real de las calles. Lo que sí hace es calcular en el teléfono un recorrido sobre la red cartográfica incluida y presentar la misma guía como mapa, texto, radar o flecha».

## Preguntas útiles para la exposición

- **¿Por qué Dijkstra y no IA?** Porque el problema del camino es encontrar el menor costo en un grafo con pesos no negativos. La información resultante es reproducible con los mismos datos; la IA solo la explica.
- **¿Por qué no dibujar directo al refugio?** Una línea recta podría atravesar agua, un edificio o vías desconectadas. La polilínea de ruta se forma con aristas peatonales; las distancias rectas se muestran como referencia aparte.
- **¿ARCore usa el mapa para ubicar la flecha en la calle?** No. ARCore estima la pose local de la cámara y la app alinea el rumbo de la ruta con la brújula. La flecha sigue el encuadre, no se ancla geográficamente a una esquina.
- **¿Funciona todo sin internet?** El núcleo sí: datos, cálculos y vistas locales; el fix depende del dispositivo y el entorno. AR requiere componentes instalados y el asistente requiere red y clave.
- **¿Cuál es el cuello de botella al ampliar la cobertura?** El ajuste examina linealmente los tramos para cada extremo y la búsqueda mantiene una cola de prioridad. Para otra escala convendría medir memoria y tiempos antes de valorar un índice espacial o A*; no están implementados.
- **¿Qué hace falta para uso operativo?** Validar datos, catálogo, accesibilidad, rutas y comportamiento físico, además de gestionar firma, privacidad y actualizaciones. La app no sustituye a las autoridades.

**Lecturas complementarias:** [Arquitectura](ARQUITECTURA.md) · [Guía de uso](USO.md) · [Contexto académico](PROYECTO.md) · [Distribución](WEB.md).
