# CarmenAR

Prototipo Android nativo para visualizar **simulaciones de tirante de inundación** y una dirección orientativa hacia refugios de referencia en Ciudad del Carmen, Campeche. Incluye mapa vectorial, radar/brújula 2D y realidad aumentada con ARCore/SceneView.

> **No es una predicción exacta ni oficial, ni una herramienta de evacuación validada.** Los escenarios, cotas, capacidades y datos de refugios son locales y demostrativos. Las sedes son referencias a lugares reales; no se confirma que estén habilitadas, abiertas o sean seguras hoy. No tomar decisiones de evacuación con este prototipo; contrastar con Protección Civil y CONAGUA.

## Estado y documentación

Documentación contrastada con el código de trabajo el 23 de noviembre de 2026, incluidos sus cambios aún no confirmados en Git. **Evidencia de ejecución reportada:** pruebas JVM y compilación debug offline con `BUILD SUCCESSFUL`; el agente instaló el APK debug en un **M2007J20CG** con ARCore instalado (`adb install -r`: `Success`) y lanzó `MainActivity` mediante `am start` con éxito. El proceso permaneció vivo, sin cierre observado en los logs propios durante la observación. El dump de UI mostró **SystemUI con la pantalla bloqueada**: no se logró interactuar con mapa ni AR y no hubo pruebas físicas. Esto acredita build, instalación y arranque básico, no validación funcional ni de campo. Detalle y límites en [VALIDACION.md](docs/VALIDACION.md).

- [Protocolo de validación y registro de resultados](docs/VALIDACION.md): pruebas JVM offline y pasos manuales de mapa, red, GPS, AR y apariencia.
- [Contexto académico y propuesta](CarmenAR.md): antecedentes y objetivos, no evidencia de funcionamiento operativo.
- La selección de refugio es automática con cada posición válida; mapa y radar permiten consulta manual y retorno con **Automático**.

## Funciones y datos

- Inicio con selección de escenario y colonia, riesgo demostrativo y refugio cercano.
- Cuatro colonias: Playón, Aviación, Centro y Renovación; cinco escenarios precargados.
- Seis sedes de referencia: UNACAR Campus II, Cancha Revolución, Unidad Deportiva 20 de Noviembre, DIF Carmen, Sección 47 y Centro Cultural Universitario.
- Distancia Haversine y rumbo hacia el refugio, radar/brújula, listado y fichas.
- Mapa con calles, costa, cuerpos de agua, colonias y refugios; paneo, zoom, selección y seguimiento de ubicación.
- AR con fijación explícita del suelo, volumen de agua, regla cada 25 cm y señales flotantes.
- Apariencia Auto/Claro/Oscuro, con negro AMOLED en oscuro y blanco en claro, sin degradados.

### Qué se consulta por internet

**El mapa es online-first, con respaldo local.** No toda la aplicación ni todos sus datos se actualizan en línea.

| Información | Procedencia y actualización |
|---|---|
| Calles, costa y agua | OpenStreetMap vía Overpass en tiempo de ejecución; respaldo descargado o incluido en el APK |
| Refugios, coordenadas, capacidades y accesibilidad | `app/src/main/assets/refugios_carmen.json`; no se actualizan con Overpass |
| Colonias, escenarios, cotas y tirante | JSON local y `RiskEngine`; simulación sin datos hidrometeorológicos en vivo |
| Posición y orientación | `LocationManager` y sensores del dispositivo, no Overpass |

Overpass se consulta mediante HTTPS POST a `https://overpass-api.de/api/interpreter`, para la caja geográfica definida en el mapa incluido: aproximadamente 18.610–18.690 N y 91.880–91.740 O. Se solicitan vialidades `trunk`, `primary`, `secondary`, `tertiary`, `residential`, costa y agua. **No se envía la posición GPS del usuario** en esta consulta: se usa una zona fija de Carmen. Como en cualquier servicio remoto, el servidor recibe la conexión y su dirección IP; puede consumir datos móviles y aplicar límites o no estar disponible. No requiere clave API.

El mapa se dibuja localmente con Compose Canvas, sin teselas, mediante una proyección equirectangular local. Muestra **© OpenStreetMap contributors · ODbL**. Tanto el extracto incluido como las descargas son datos de OpenStreetMap, bajo [ODbL 1.0](https://www.openstreetmap.org/copyright); no son cartografía oficial ni una red de navegación transitable.

### ¿De dónde vienen los mapas y cuánto cuestan?

- **Datos:** [OpenStreetMap](https://www.openstreetmap.org/copyright), mantenido por colaboradores. No es Google Maps ni cartografía oficial de Protección Civil.
- **Descarga:** instancia pública de [Overpass API](https://overpass-api.de/api/interpreter); el código de `OverpassClient` solicita calles, costa y agua de una zona fija de Carmen. `MapRepository` convierte/carga el extracto y `MapScreen` lo dibuja con Canvas. No se usan servidores de teselas, SDK de Google Maps ni Nominatim en ejecución.
- **Costo de la integración actual:** no se configura tarjeta, facturación ni clave de pago; la instancia pública no cobra una tarifa por cada consulta. No significa servicio ilimitado o garantizado: puede rechazar peticiones, imponer cuotas o estar caída. Descargar/actualizar puede consumir datos móviles y almacenamiento del dispositivo.
- **Licencia:** los datos abiertos OSM se pueden reutilizar cumpliendo ODbL. Hay que mantener la atribución **© OpenStreetMap contributors** y el acceso a la licencia; al distribuir bases de datos derivadas deben respetarse sus condiciones. No confundir datos abiertos con derecho a uso ilimitado de infraestructura pública.
- **Publicación masiva:** la [política del servidor público Overpass](https://dev.overpass-api.de/overpass-doc/en/preface/commons.html) desaconseja usarlo como backend de una app para público general. Para producción se debe planificar una distribución de extractos/caché propios, una instancia Overpass propia o un proveedor contratado. Alojamiento, ancho de banda, mantenimiento y servicios contratados pueden costar; no hay precio de producción cotizado en este proyecto.
- **Privacidad:** la app calcula la cercanía localmente, sin enviar coordenadas GPS ni imágenes de cámara a Overpass. La petición fija de Carmen sí expone la conexión/IP al servidor. Los proveedores de ubicación de Android tienen su propio funcionamiento, independiente de Overpass.

Fuentes oficiales consultadas para esta explicación: [licencia y atribución OSM](https://www.openstreetmap.org/copyright) y [recursos compartidos/cuotas de Overpass](https://dev.overpass-api.de/overpass-doc/en/preface/commons.html). Las políticas pueden cambiar: revisarlas antes de publicar.

### Consulta, descarga, actualización y borrado del mapa

1. Al entrar al mapa se carga primero la copia descargada válida de `filesDir/mapa_carmen_descargado.json`; si no existe o está corrupta, se usa `assets/mapa_carmen.json`.
2. Se intenta consultar Overpass y aparece **conectando**, manteniendo el mapa local disponible. Si funciona, se muestra **en línea**. La consulta inicial **no guarda** una copia persistente.
3. **Descargar** consulta datos frescos y los guarda para uso sin conexión. Cuando ya hay copia, el botón se llama **Actualizar**: vuelve a consultar y sustituye la descarga, no se limita a guardar el mapa que estaba en memoria. El reemplazo usa un archivo temporal y movimiento atómico para no borrar primero la copia anterior.
4. **Reintentar**, cuando se ofrece, vuelve a consultar el mapa en línea, sin guardar una descarga. Descargar/Actualizar requiere que Android detecte una red y se deshabilita durante otra operación.
5. **Borrar** elimina solo la copia descargada, no los assets, los refugios ni los escenarios. Si se veía la copia descargada, se recarga el respaldo incluido. Si se veía un mapa en línea, este puede permanecer en memoria: para comprobar el respaldo incluido, cerrar y volver a abrir la app sin internet después de borrar.

Ante errores de DNS, TLS, HTTP (incluido 429 por saturación), comunicación, timeout o respuesta inválida/incompleta, se informa el problema y se conserva el último mapa válido. Los estados **offline · descargado** y **offline · incluido** identifican el origen local. **En línea** indica el origen de los datos en memoria, no garantiza conectividad continua ni que exista una copia guardada. El indicador de red usa la capacidad `INTERNET` de Android, no comprueba que Overpass sea alcanzable ni que no haya portal cautivo.

La petición HTTP tiene límites de conexión de **10 s**, lectura de **45 s** y un **límite total de 55 s para la operación de red**; la consulta declara además un timeout de servidor de 40 s. Los 55 s no son un SLA del servicio ni una medida de todo el procesamiento/renderizado. Al vencer el límite se devuelve el control y se solicita la desconexión fuera del hilo de UI; DNS/lecturas de plataforma pueden tardar más en terminar internamente.

Al salir de la pantalla de mapa se cancelan sus coroutines. `CancellationException` se propaga como cancelación, no como error de red, y `finally` libera `consultando`/`descargando` y revalida la existencia de la descarga. Si la escritura acabó justo al cancelar, el archivo puede existir. Al volver se reintenta la consulta inicial si no había terminado con éxito; una consulta ya exitosa se conserva entre visitas mientras siga vivo `MapaEstado`. Reiniciar el proceso vuelve a iniciar ese flujo. No hay una descarga de fondo ni una actualización periódica garantizada al recuperar internet.

## Ubicación y brújula

### Elegir automáticamente el refugio desde el GPS

1. Al abrir la app se solicita acceso a ubicación. Concede ubicación precisa si quieres la mejor precisión disponible y activa la ubicación del teléfono. Con permiso aproximado la selección puede ser menos precisa.
2. `LocationSensor` obtiene posiciones GPS o de red. Al aceptar una posición reciente dentro de la cobertura, `CarmenApp` la usa como origen y `ShelterLocator.ordenar` recalcula las distancias Haversine de **los seis refugios registrados**, ordenándolos de menor a mayor.
3. Inicio y AR usan el primero; mapa y radar también lo seleccionan automáticamente. La selección cambia con los nuevos fixes aceptados, sin tener que escoger colonia ni pulsar un refugio. No se requiere internet para este cálculo.
4. Tocar un marcador/fila de mapa o radar activa **Consulta manual** solo en esa pantalla. **Automático** vuelve a seguir al más cercano según la ubicación. Consultar otro marcador no cambia el destino automático de Inicio/AR.
5. La distancia es **en línea recta**, no el trayecto peatonal más corto ni una garantía de refugio abierto, accesible o seguro. La ubicación aproximada y el error del GPS pueden alterar cuál aparece primero.

Sin permiso, señal reciente o proveedores activos, o fuera de los 80 km de cobertura, se mantiene el respaldo **demo desde colonia**, claramente etiquetado. La app no busca refugios de otras ciudades: hace falta ampliar y validar el catálogo para ello. Elegir colonia manualmente afecta la simulación de riesgo; no sustituye una posición GPS válida para ordenar refugios.


`LocationSensor` escucha **GPS y red** con `LocationManager`, sin cliente de ubicación de Google Play Services. Solicita actualizaciones solo con la app visible (`Lifecycle.STARTED`), no rastrea en segundo plano ni necesita permiso de ubicación de fondo. Los intervalos solicitados son 2 s para GPS y 5 s para red, sin garantía de frecuencia. Se revalidan permisos y proveedores al volver de ajustes.

- Se admite permiso preciso o aproximado; el acceso a GPS preciso puede no estar disponible con permiso aproximado, aunque red sí lo esté.
- Las muestras se ordenan por reloj monotónico: se rechazan tiempos inválidos/futuros, repetidos o anteriores y muestras de más de **2 minutos**.
- Una muestra posterior con precisión igual o mejor se acepta; una peor o de precisión desconocida puede aceptarse cuando es **al menos 10 s más nueva que la última aceptada**, para no congelar el movimiento. No significa esperar 10 s desde el inicio de la app.
- La edad de la última muestra se actualiza cada segundo mientras la app es visible; al superar 2 min se marca desactualizada. La última posición aceptada puede permanecer dibujada con aviso: no equivale a una posición actual.
- GPS puede funcionar sin internet, con adquisición más lenta o fallida según el entorno. La ubicación por red depende de los servicios/proveedores del sistema; no se garantiza offline.

### Marcador del mapa frente a origen de cálculos

El mapa muestra la **última posición real aceptada**, si hay permiso, incluso fuera del extracto local; no la sustituye visualmente por Carmen. Fuera de la caja aparece el aviso **«GPS fuera del mapa de Carmen. Pulsa C para ver la ciudad.»** Puede verse un fondo sin calles si se está siguiendo una posición lejana: no implica que se haya perdido el mapa.

- **C** centra Ciudad del Carmen y desactiva el seguimiento.
- **◎** vuelve a centrar el marcador y activa el seguimiento; arrastrar el mapa lo desactiva.
- El halo representa la precisión reportada en metros, no una zona segura ni una garantía de error máximo.
- **Permitir GPS** solicita permisos; **Ajustes GPS** abre los ajustes de ubicación del sistema. Si Android ya bloquea nuevas solicitudes, habilitar el permiso desde los ajustes de la aplicación.

Los cálculos de refugios/rumbo tienen un respaldo diferente: usan la colonia seleccionada cuando no hay fix, está caducado, falta permiso, están desactivados los proveedores o se está fuera de la cobertura del prototipo (**radio de 80 km** alrededor de 18.6511, -91.8034). Esta cobertura no es la caja del mapa. En ese caso las distancias y señales son **demostrativas desde la colonia**, aunque el mapa conserve la posición GPS real. No se dibuja como real la dirección al refugio calculada desde ese origen simulado.

La colonia manual tiene prioridad sobre la automática (colonia más cercana a las coordenadas disponibles; Centro si no hay coordenadas). Seleccionar colonia cambia el escenario de simulación, no desplaza el GPS. La brújula usa `TYPE_ROTATION_VECTOR` o acelerómetro/magnetómetro de respaldo, suavizado y declinación aproximada local de −1° para Carmen (2026); entrega el rumbo de la cámara trasera con el teléfono en vertical. Si faltan sensores no hay rumbo, y la precisión depende del entorno y de interferencias magnéticas.

## Realidad aumentada: uso y alcance

Requiere móvil compatible con ARCore, cámara autorizada y Servicios de Google Play para RA instalados/actualizados; esa preparación puede requerir internet. La comprobación de compatibilidad es asíncrona. Si no se puede comprobar o no hay compatibilidad/permiso, se ofrece la brújula y siguen disponibles las vistas 2D. No se garantiza la primera apertura AR sin conexión en un equipo no preparado.

1. Abrir la vista AR en un lugar seguro, con buena luz y suelo con textura. Evitar metales, imanes, superficies lisas o reflectantes; no probar en una inundación real.
2. Sostener el móvil en vertical **mirando al horizonte** para orientar las señales. La alineación relaciona el rumbo de cámara/brújula con los ejes del mundo AR, no con la rotación arbitraria del plano detectado. Se intenta una calibración inicial cuando hay tracking y rumbo; **Calibrar rumbo** permite repetirla. Mantener quietos cámara y brújula durante **al menos 1,2 s**, dentro de una ventana angular de **3°** respecto a sus muestras iniciales; superar ese umbral en cualquiera reinicia la espera. Perder las condiciones de tracking/rumbo/orientación reinicia la ventana. Mirar casi verticalmente al suelo/cielo impide calibrar porque el azimut no es estable.
3. Mover lentamente la cámara y apuntar la mira central al **piso real, no a una mesa**. Cuando detecta un plano horizontal ascendente válido, la mira cambia y se habilita **Fijar suelo**. Pulsarlo confirma explícitamente el anclaje: no se coloca por un toque genérico ni automáticamente.
4. ARCore no clasifica semánticamente el suelo: una mesa puede ser un plano válido. La persona debe elegir el piso correcto. El volumen se desplaza respecto al punto fijado para que sea visible sin quedar dentro de él.
5. **Reubicar** retira la colocación actual para volver a apuntar al piso y pulsar **Fijar suelo**. Para corregir la dirección, mirar otra vez al horizonte y usar **Calibrar rumbo**; son acciones distintas.
6. El volumen azul translúcido representa el tirante local simulado; regla cada **0.25 m**. La tapa de agua usa `PlaneNode` con tamaño en **XZ y componente Y de tamaño cero**, situada a la altura del agua más 0.004 m; definir una normal no sustituye colocar sus vértices en el plano horizontal. Las flechas flotan a **1.15 m** y el letrero del refugio a **1.55 m** sobre el plano elegido: no van pegados al pavimento. Su orientación es geométrica hacia el refugio, no una ruta peatonal.
7. `−` y `+` ajustan en pasos de **0.10 m**, limitados a **0–3 m**. A **0 m no se genera volumen ni superficie de agua**; pueden quedar huella, borde, regla y rótulos como referencias. **Restablecer al modelo** quita el ajuste manual.
8. Ante fallos de sesión/cámara se muestra un error; ante pérdida de tracking se indican falta de luz, movimiento excesivo, pocas referencias, estado de ARCore o cámara ocupada según el motivo disponible. Recuperar luz/textura, mover más lento o cerrar otras cámaras; salir y reabrir si persiste. No interpretar un anclaje visible como seguimiento válido cuando se muestra **sin seguimiento**.

Al crearse una sesión AR nueva se descartan ancla y norte previos, se reinicia la calibración y se limpia el error de sesión; al reanudarse una sesión se limpia el error mostrado, sin que eso certifique recuperación del tracking. La escala, estabilidad, rumbo, recuperación de sesión, horizontalidad visible de la tapa y legibilidad **siguen pendientes de medición en dispositivo**. Sin brújula/calibración no se generan las señales 3D direccionales; un origen de colonia se identifica como demo.

## Modelo local demostrativo

`app/src/main/assets/refugios_carmen.json` contiene `meta`, `escenarios`, `colonias` y `refugios` (coordenadas, dirección, capacidad, accesibilidad y referencias de procedencia). Según sus metadatos se usaron referencias de OpenStreetMap/Nominatim, Waze y fuentes institucionales durante el desarrollo; no se revalidaron esas fuentes ni las sedes en esta revisión.

```text
tirante = tiranteBase(escenario) × factorRiesgo(colonia) + ajustePorCota
ajustePorCota = (2.30 − cotaTerreno) × 0.15, limitado a [−0.10, 0.20]
resultado limitado a [0.00, 3.00] metros y redondeado a centímetros
```

Ni el redondeo ni el ajuste manual implican precisión centimétrica real. No hay modelo hidráulico calibrado, medición de agua con la cámara, pronóstico meteorológico ni actualización oficial de alertas. Descargar cartografía no cambia el tirante ni el estado de los refugios.

## Apariencia

El selector de inicio ofrece **Auto**, **Claro** y **Oscuro** (este último es el modo **AMOLED**):

- Auto sigue el tema del sistema; es el valor por defecto.
- Claro usa fondo blanco `#FFFFFF` y texto oscuro.
- Oscuro usa fondo negro puro `#000000`, superficies grises y texto claro.
- Preferencia persistida en `SharedPreferences`; mapa y pantallas adaptan su paleta plana, **sin degradados**. Se conservan acentos de acción, agua y colores de riesgo: no es una interfaz exclusivamente monocroma ni la antigua paleta de fondo azul.
- La cámara AR mantiene HUD oscuro/translúcido para leer sobre la imagen, no un fondo blanco sobre la cámara al elegir Claro. Contraste y legibilidad exterior aún pendientes de validación.

## Arquitectura y archivos relevantes

```text
Android: cámara/ARCore + LocationManager GPS/red + sensores + conectividad
  ↓
data/
  DatasetRepository → refugios_carmen.json (local, demostrativo)
  MapRepository → OverpassClient / descarga privada / mapa_carmen.json
  ↓
domain/
  GeoUtils, RiskEngine, ShelterLocator, CarmenCoverage
  LocationFixPolicy, ArAlignment
  ↓
ui/ (Jetpack Compose)
  CarmenApp → inicio, mapa, radar, refugios, metodología, AR
  MapaEstado → consulta/descarga/fallback y cancelación entre visitas
  MapScreen → Canvas; ArScreen → ARSceneView y geometría procedural
  theme/Theme.kt → Auto/Claro/Oscuro
```

No se usan modelos 3D externos: las mallas se generan con `CubeNode`, `PlaneNode`, `TubeNode`, `TextNode` y `Node`. Sí se usa un servicio web para la cartografía; ARCore puede requerir instalación/actualización de sus componentes.

## Stack, SDK y compilación

Configuración declarada en los archivos Gradle. La evidencia reportada confirma pruebas JVM y build debug offline; no acredita un build release ni las pruebas físicas:

| Componente | Versión/configuración |
|---|---|
| Kotlin / plugin Compose | 2.4.21 |
| Android Gradle Plugin / wrapper Gradle | 9.4.1 / 9.9.0 |
| Compose BOM | 2026.09.00 |
| SceneView / ARSceneView | 4.72.0, con ARCore |
| SDK | `compileSdk` 37, `targetSdk` 37, `minSdk` 26 (Android 8) |
| Java / JVM | 21 |
| ABI debug / release | `arm64-v8a` y `x86_64` / solo `arm64-v8a` |
| Pruebas | JUnit 4.13.2; `org.json` real en JVM, incluido en Android en ejecución |

Configurar JDK 21 y Android SDK 37 en el equipo. Ejemplo PowerShell desde la raíz, ajustando las rutas a la instalación real (el JBR debe corresponder a la versión requerida):

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug --no-daemon
.\gradlew.bat :app:assembleRelease --no-daemon
```

La primera preparación puede descargar Gradle y dependencias. Los APK esperados tras un build exitoso son `app/build/outputs/apk/debug/app-debug.apk` y `app/build/outputs/apk/release/app-release.apk`. El identificador debug es `mx.unacar.carmenaar.debug`; release, `mx.unacar.carmenaar`. La variante release usa actualmente la **firma debug del entorno**, no una firma de producción gestionada; no distribuir como release operativo.

### Permisos

- `CAMERA`: solicitado al abrir AR; comprobar el manifiesto fusionado de la variante, porque lo aporta también la dependencia AR.
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`: ubicación precisa/aproximada con autorización de usuario.
- `INTERNET`: declarado, necesario para Overpass; no está retirado.
- `ACCESS_NETWORK_STATE`: declarado, indicador de conectividad.
- AR/cámara/GPS se declaran opcionales; no hay permiso ni servicio de seguimiento de ubicación en segundo plano.

### Pruebas y estado de ejecución

Con JDK, SDK, distribución Gradle y dependencias ya disponibles en caché:

```powershell
.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon
```

Las pruebas usan datos y conexiones simuladas, sin consultar Overpass real. Cubren geodesia, riesgo, refugios, cobertura, JSON, política de fixes y manejo de mapa/red/cancelación. `ArAlignmentTest` incluye ocho casos: ejes de cámara, offset norte/cámara (no yaw del plano), giro circular, rechazo de calibración vertical, límite de 3 m y estabilidad/reinicio de la calibración. `MapProjectionTest` añade cuatro casos de centrado GPS, posición fuera de cobertura, paneo y ejes cardinales. No prueban hardware AR/GPS ni la interfaz en móvil. Ver [VALIDACION.md](docs/VALIDACION.md) para comandos dirigidos, alcance y casos manuales.

**Ejecución reportada exitosa**, usando el JBR de Android Studio desde una shell compatible con estas rutas:

```sh
JAVA_HOME='/c/Program Files/Android/Android Studio/jbr' ./gradlew.bat :app:testDebugUnitTest :app:assembleDebug --offline --console=plain
```

Resultado de la revisión de selección automática: **`BUILD SUCCESSFUL`, 75 pruebas, sin fallos ni errores**. Incluye cuatro nuevos casos de `ShelterLocatorTest` para cambio de posición, consulta manual/retorno automático, selección desaparecida y catálogo vacío. Esta revisión no repitió la instalación ni las pruebas físicas del registro anterior. También se ejecutó `:app:lintDebug`; los avisos restantes se detallan en [VALIDACION.md](docs/VALIDACION.md), junto a la instalación/arranque y la limitación de pantalla bloqueada.

### Tamaño del APK

El objetivo original de **menos de 15 MB** es una meta, no un resultado revalidado. El README anterior recogía **33.20 MB debug** y **11.24 MB release ARM64**, además de aproximadamente **166 KB** de cartografía comprimida: son **referencias históricas no revalidadas para los cambios actuales**. El build debug reportado no incluyó una medición de tamaño; medir el APK nuevo y recompilar/medir release antes de compararlos con el objetivo. No se afirma que el release actual lo cumpla.

## Limitaciones y siguientes pasos

- Instalación y arranque básico reportados con éxito en M2007J20CG, con ARCore instalado; interacción bloqueada por la pantalla de bloqueo/SystemUI. Mapa, AR, GPS, permisos interactivos, rendimiento, consumo y pruebas físicas/de campo siguen sin validación funcional.
- La cartografía incluida/descargada puede quedar desactualizada; Overpass tiene latencia, cuotas, errores y cobertura limitada. No actualiza refugios ni datos de riesgo.
- El mapa no ofrece navegación vial, red peatonal completa, rutas accesibles ni detección de calles anegadas. Distancias, minutos a pie y flechas son aproximaciones geométricas.
- Permisos, ahorro de energía, interiores, cielo obstruido e interferencias pueden impedir o degradar ubicación/brújula/AR. No hay precisión garantizada.
- La detección de un plano no demuestra que sea el piso; la calibración de rumbo depende de la brújula y puede derivar.
- Deben validarse sedes, coordenadas, accesibilidad, capacidad y operación con Protección Civil; sustituir escenarios/cotas por datos oficiales y un modelo validado antes de cualquier uso real.
- Completar y registrar primero el [protocolo en móvil](docs/VALIDACION.md), después medir APK/rendimiento y gestionar firma de producción. No usar el prototipo para decidir una evacuación.
