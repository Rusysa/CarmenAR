# CarmenAR

Prototipo Android nativo de **orientación hacia refugios de referencia de Ciudad del Carmen, Campeche**, mediante mapa vectorial, radar/brújula 2D y cámara con ARCore/SceneView. La vista AR conserva flechas pequeñas y líneas de cota relativas al suelo; **ya no representa agua ni simula una inundación**. Inicio no ofrece escenarios, niveles de riesgo ni controles de altura de agua.

> **No es una herramienta de evacuación validada.** Distancias y flechas indican dirección en línea recta, no rutas transitables ni calles seguras. El catálogo local no confirma que una sede esté abierta, habilitada o sea segura hoy. Seguir las indicaciones de Protección Civil; no tomar decisiones de evacuación con este prototipo.

## Estado y documentación

Documentación revisada el **24 de noviembre de 2026** mediante lectura de las fuentes de trabajo, que siguen en evolución. Referencia previa a estos cambios: commit `46125ef`; no implica que el código descrito esté incluido en él.

- [Validación y protocolo manual](docs/VALIDACION.md): distingue evidencia histórica, comprobaciones documentales y pruebas actuales pendientes.
- [Contexto académico](CarmenAR.md): conserva los antecedentes y adapta el alcance a orientación, no a simulación de agua.
- **Validación ejecutada por el agente:** pruebas JVM, build debug y Lint offline con `BUILD SUCCESSFUL`; **117 pruebas, 0 fallos, 0 errores y 0 omitidas**. Lint confirmado: **0 errores, 9 avisos y 3 sugerencias (`hints`)**. El comando y desglose constan en [VALIDACION.md](docs/VALIDACION.md).
- El agente instaló y lanzó mediante `am start` un debug de esta revisión **antes de los últimos ajustes**. UIAutomator agotó 20 s al obtener el dump; no se validaron GPS ni AR físicamente. Después, **el APK de la compilación final se reinstaló correctamente** (`adb install -r` → `Success`). Su apertura e interacción física siguen pendientes.
- El registro más antiguo de instalación/arranque en M2007J20CG con pantalla bloqueada se conserva como evidencia histórica separada, no como prueba funcional actual.

## Funciones y datos

- Inicio con estado de ubicación, refugio más cercano cuando hay un fix utilizable, dirección orientativa y acceso a mapa, cámara, brújula y catálogo.
- Catálogo local de seis sedes de referencia: UNACAR Campus II, Cancha Revolución, Unidad Deportiva 20 de Noviembre, DIF Carmen, Sección 47 y Centro Cultural Universitario.
- Distancia Haversine y rumbo calculados localmente; no se buscan refugios nuevos por internet.
- Mapa con calles, costa, cuerpos de agua cartográficos, colonias, refugios y posición real. El agua del mapa base no es una simulación AR.
- Preparación offline **automática y obligatoria al entrar a la app con internet**, si falta una descarga válida; no exige abrir primero el mapa.
- AR con fijación explícita del suelo, flechas de escala fija y cotas de referencia; información textual en un panel sobre la cámara.
- Apariencia Auto/Claro/Oscuro, con preferencia persistida y paleta plana sin degradados.

### Procedencia de los datos

| Información | Procedencia y actualización |
|---|---|
| Calles, costa y agua cartográfica | OpenStreetMap vía Overpass; descarga privada persistente y extracto incluido en el APK |
| Refugios, coordenadas, capacidades y accesibilidad | `app/src/main/assets/refugios_carmen.json`; catálogo de referencia, sin actualización operativa en vivo |
| Colonias | JSON local; referencias cartográficas y respaldo demostrativo en vistas que aún lo usan |
| Posición y orientación | `LocationManager` y sensores Android, no Overpass |
| Escenarios y cálculo de riesgo históricos | Permanecen en el JSON y `RiskEngine` por compatibilidad; no alimentan el flujo actual de Inicio/AR |

Descargar cartografía no actualiza refugios ni confirma su disponibilidad. No hay pronóstico meteorológico, medición de agua con la cámara, alerta oficial en vivo ni modelo hidráulico validado. Los campos y pruebas históricos de riesgo no significan que la app siga mostrando una inundación simulada. `AboutScreen` ya está reescrito para explicar orientación, fuentes y preparación offline obligatoria; no presenta el modelo de agua anterior como función vigente.

## Preparación offline obligatoria

1. **Entrada:** el estado compartido de la app lee y valida `filesDir/mapa_carmen_descargado.json`. No basta con que exista o sea JSON interpretable: exige límites finitos en rangos geográficos válidos, mínimos menores que máximos, centro finito dentro de la caja, coordenadas válidas y al menos una calle dibujable. Si falta o falla esa validación, carga `assets/mapa_carmen.json` como respaldo; el archivo corrupto no completa la preparación offline.
2. **Con internet y sin descarga válida:** se consulta Overpass y se guarda automáticamente el mapa. Un modal de **Preparación offline obligatoria** bloquea la interacción; no se puede descartar ni tiene opción de omitir. Avisa que puede usar datos móviles si esa es la conexión activa.
3. **Éxito:** el mapa solo queda listo después de guardarse. Se utiliza un archivo temporal y reemplazo atómico para conservar la copia anterior si falla la escritura. La descarga persiste entre reinicios.
4. **Fallo de red, respuesta o almacenamiento:** se informa el problema y se ofrece **Reintentar descarga**. Mientras siga habiendo internet y no exista copia válida, el paso continúa siendo obligatorio; no hay botón para continuar sin descargar.
5. **Entrada sin internet y sin descarga:** se permite continuar con el mapa básico incluido, indicando que falta preparar la copia offline. No se afirma que se haya completado la descarga.
6. **Al recuperar internet:** la app inicia automáticamente la preparación pendiente, sin exigir volver a entrar al mapa. Si ya existe una descarga válida, no repite consultas automáticas al navegar, reconectar o reiniciar el proceso.
7. **Actualización posterior:** el mapa ofrece **Actualizar** cuando hay copia lista e internet. Consulta datos frescos y los persiste. No hay controles de descarga inicial opcional ni de borrado en la interfaz; no hay refresco periódico garantizado.

El indicador de internet requiere las capacidades Android `INTERNET` y `VALIDATED`, no solo una red conectada. Esa validación no garantiza que Overpass sea alcanzable; un portal cautivo sin validar no debe contarse como internet disponible. La preparación pertenece a la raíz de la app, no a la visita al mapa: cambiar de pantalla no debe interrumpirla. No es un servicio de descarga en segundo plano garantizado si Android termina el proceso.

Se conserva el último mapa válido ante errores DNS, TLS, HTTP (incluido 429), timeout o respuesta inválida. El cliente limita conexión a **10 s**, lectura a **45 s** y operación de red a **55 s**; la consulta declara 40 s de timeout de servidor. No son un SLA ni un límite de todo el procesamiento. La cancelación se propaga y libera los indicadores de actividad; una operación de plataforma puede tardar en terminar internamente. Un mutex serializa la preparación completa: si se reconecta durante un guardado cancelado, el nuevo intento espera al `finally` anterior y revalida la copia antes de continuar. Un test controlado cubre esta carrera para evitar que el bloqueo de preparación quede atascado; no sustituye la prueba de conectividad en dispositivo.

### Origen, costo, licencia y privacidad del mapa

La petición HTTPS POST se dirige a `https://overpass-api.de/api/interpreter` y consulta una **zona fija de Carmen**, aproximadamente 18.610–18.690 N y 91.880–91.740 O: vialidades `trunk`, `primary`, `secondary`, `tertiary`, `residential`, costa y agua. El mapa se dibuja localmente con Compose Canvas y proyección equirectangular, sin teselas, Google Maps ni Nominatim en ejecución.

- **Privacidad:** no se envían coordenadas GPS del usuario ni imágenes de cámara a Overpass. La conexión sí expone la IP al servidor. Los proveedores de ubicación Android funcionan de forma independiente.
- **Consumo:** la descarga obligatoria y las actualizaciones usan red y almacenamiento; pueden consumir datos móviles. No se ha medido el consumo actual ni se promete un tamaño fijo.
- **Costo actual:** la integración pública no configura facturación ni clave de pago; no hay una tarifa por consulta configurada en la app. Esto no significa acceso ilimitado o garantizado.
- **Licencia:** conservar **© OpenStreetMap contributors · ODbL** y cumplir [ODbL 1.0](https://www.openstreetmap.org/copyright), incluidas las condiciones aplicables a bases derivadas.
- **Producción:** el servidor público Overpass tiene cuotas y no es un backend garantizado para distribución masiva. Antes de publicar, revisar su [política de recursos compartidos](https://dev.overpass-api.de/overpass-doc/en/preface/commons.html) y planificar extractos/caché propios, alojamiento o un proveedor; pueden tener costos. La descarga obligatoria no elimina esta limitación.

## Ubicación real y seguimiento del mapa

Con permiso preciso o aproximado y proveedores activos, `LocationSensor` recibe fixes GPS/red mediante `LocationManager`, sin cliente de ubicación de Google Play Services. En API 30 o superior también solicita `getCurrentLocation`; a los **20 s** cancela la adquisición puntual pendiente y, si no llegó una muestra nueva, avisa que la búsqueda continúa mediante actualizaciones continuas. No promete obtener GPS en 20 s. En API 26–29 se usan caché y actualizaciones continuas.

- Solo escucha con la app visible (`Lifecycle.STARTED`), sin permiso ni servicio de seguimiento en segundo plano. Solicita intervalos de 2 s para GPS y 5 s para red, sin garantizar esa frecuencia.
- Rechaza coordenadas inválidas y muestras de más de **2 minutos**, tiempos inválidos/futuros, repetidos o anteriores mediante reloj monotónico.
- Acepta una muestra posterior con igual/mejor precisión; una peor o desconocida puede aceptarse si es al menos **10 s más nueva** que la anterior, para no congelar el movimiento.
- Muestra antigüedad, precisión y diagnósticos de permisos/proveedores; revalida al volver de ajustes. Con permiso aproximado la selección puede ser menos precisa y GPS preciso puede no estar disponible.
- GPS puede funcionar sin internet, pero interiores, ahorro de energía, cielo obstruido o falta de señal pueden impedirlo. La ubicación por red depende del sistema y no se garantiza offline.

### Origen de distancias y destino

**Un fix utilizable es el origen real de los cálculos, también fuera de Carmen.** El radio de cobertura del catálogo (80 km) sirve para advertir sus límites; no sustituye la ubicación por una colonia ni recentra artificialmente a la persona en Carmen. Estar lejos no amplía el catálogo: el más cercano sigue siendo uno de los refugios locales y puede estar a gran distancia.

Inicio/AR no eligen un refugio actual hasta disponer de un fix utilizable. El mapa también espera ese fix para selección automática, distancia y dirección reales; sin él permite consultar manualmente el catálogo sin presentar sus distancias como actuales. **Matiz de las fuentes revisadas:** radar y listado todavía reciben un ranking desde una colonia cuando falta un fix utilizable y lo avisan como demostración. No debe confundirse con cercanía a la persona. No hay selector de escenario/colonia en el nuevo Inicio.

Mapa y radar permiten consulta manual de un refugio y retorno con **Automático**; consultar otro destino allí no cambia el automático de Inicio/AR. Todas las distancias y flechas son geométricas, no navegación vial, ni confirman accesibilidad o apertura.

### Controles y marcador

- El mapa conserva la última posición real aceptada, con permiso, incluso fuera del extracto. Una posición antigua puede seguir dibujada con aviso, pero no debe usarse como ubicación actual para orientar.
- **◎** centra el marcador y activa seguimiento; **C** centra Carmen y lo desactiva. Fuera del extracto puede verse fondo sin calles: el GPS no se ha trasladado a Carmen ni se ha descargado otra ciudad.
- Arrastrar con **un dedo** suspende seguimiento; la pinza de **dos dedos** aplica zoom sin convertir su desplazamiento incidental en paneo. Los botones de zoom tampoco deben detener seguimiento.
- El halo representa precisión reportada, no un límite garantizado de error ni una zona segura.
- Los controles permiten solicitar permisos, abrir permisos de la app y ajustes GPS; diagnostican GPS/red habilitados, precisión y espera de señal.

La brújula usa vector de rotación o acelerómetro/magnetómetro de respaldo y una declinación aproximada local de −1° para Carmen. No garantiza exactitud, especialmente lejos de Carmen o con interferencias; un GPS real fuera de cobertura no convierte esa corrección en válida mundialmente.

## Realidad aumentada: orientación y cotas

Requiere equipo compatible con ARCore, permiso de cámara y Servicios de Google Play para RA preparados. La comprobación es asíncrona; instalación/actualización puede necesitar internet. Si AR no está disponible se ofrece brújula y siguen disponibles las vistas 2D. No se garantiza la primera apertura AR offline en un equipo no preparado.

1. Usar un lugar seguro, con buena luz y piso con textura; evitar imanes, metales y superficies reflectantes. No probar en una contingencia real.
2. Mirar al horizonte y mantener cámara/brújula quietas al menos **1,2 s**, dentro de una ventana de **3°**. Movimiento o pérdida de condiciones reinicia la espera. Mirar verticalmente al suelo/cielo impide calibrar un azimut estable.
3. Apuntar la mira central al **piso real**, no a una mesa, y pulsar **Fijar suelo** cuando esté habilitado. No se fija por toque genérico ni automáticamente. ARCore detecta un plano horizontal, no reconoce semánticamente que sea el suelo.
4. Se generan dos flechas de **25 × 25 cm** cada una, cerca del suelo, y una regla corta de **1 m** con líneas de cota a **0, 0,5 y 1 m respecto al plano elegido**. Son dimensiones nominales de la geometría, pendientes de medición física; no crecen con la distancia GPS al refugio.
5. Las cotas **no son nivel del mar, agua medida, tirante ni predicción de inundación**. No hay volumen azul, superficie de agua ni controles de altura. La geometría se construye con `TubeNode` y nodos de transformación, sin modelos 3D externos ni rótulos 3D gigantes.
6. El HUD de alto contraste sobre la cámara muestra nombre completo del refugio, distancia en línea recta, rumbo, instrucción de giro y estado de tracking. El panel tiene desplazamiento vertical y no limita el nombre con elipsis; la lectura con fuente grande, poca luz y pantallas pequeñas aún debe comprobarse físicamente.
7. **Reubicar suelo** retira el anclaje para fijarlo otra vez; **Recalibrar rumbo** reinicia la orientación mirando al horizonte. Son acciones distintas. Sin destino o rumbo calibrado no aparecen flechas direccionales; las cotas no requieren un destino.
8. Ante falta de luz, pocas referencias, movimiento excesivo o cámara ocupada, seguir los avisos. La geometría se oculta si cámara/ancla pierden tracking o hay error de sesión. Una sesión nueva reinicia ancla y norte; limpiar un aviso al reanudar no certifica recuperación.

Escala percibida, estabilidad, rumbo, contraste, recuperación de sesión y legibilidad **siguen pendientes de validación en dispositivo**.

## Arquitectura y compilación

```text
Android: cámara/ARCore + LocationManager GPS/red + brújula + conectividad validada
  ↓
data/: DatasetRepository → catálogo JSON local
       MapRepository → copia privada válida / asset / Overpass para preparar o actualizar
  ↓
domain/: GeoUtils, ShelterLocator, CarmenCoverage, LocationFixPolicy
         ArAlignment, ArSignLayout (geometría pequeña de escala fija)
  ↓
ui/: CarmenApp → preparación offline al entrar y al recuperar internet
     HomeScreen, MapScreen (Canvas), radar, refugios y ArScreen (ARSceneView)
     MapaEstado → validación local, descarga persistente, errores y cancelación
```

`RiskEngine`, sus pruebas y los escenarios del JSON permanecen como compatibilidad histórica; no son el motor de Inicio/AR actuales.

| Componente | Configuración declarada |
|---|---|
| Kotlin / plugin Compose | 2.4.21 |
| Android Gradle Plugin / wrapper | 9.4.1 / 9.9.0 |
| Compose BOM | 2026.09.00 |
| SceneView / ARSceneView | 4.72.0, con ARCore |
| SDK | `compileSdk` 37, `targetSdk` 37, `minSdk` 26 |
| Java / JVM | 21 |
| ABI debug / release | `arm64-v8a` y `x86_64` / solo `arm64-v8a` |
| Pruebas | JUnit 4.13.2 y `org.json` para JVM |

Con JDK 21 y SDK 37 configurados, desde la raíz en PowerShell:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --offline --no-daemon
.\gradlew.bat :app:assembleRelease --offline --no-daemon
```

`--offline` requiere Gradle y dependencias en caché; la primera preparación puede necesitar internet. Ejecución final realizada por el agente: **`BUILD SUCCESSFUL`, 117 pruebas sin fallos, errores ni omitidas**. Véase el comando exacto y el resultado confirmado de Lint en [VALIDACION.md](docs/VALIDACION.md). Las pruebas con conexiones simuladas no validan Overpass real ni hardware.

APK esperados tras build exitoso: `app/build/outputs/apk/debug/app-debug.apk` y `app/build/outputs/apk/release/app-release.apk`. Identificadores: `mx.unacar.carmenaar.debug` y `mx.unacar.carmenaar`. **Release usa firma debug del entorno**, no firma de producción gestionada.

Permisos: cámara para AR; ubicación precisa/aproximada con consentimiento; `INTERNET` y `ACCESS_NETWORK_STATE` para cartografía/conectividad. Hardware AR/cámara/GPS opcional y sin permiso de ubicación de fondo. Comprobar también el manifiesto fusionado de la variante.

El objetivo académico de APK **< 15 MB** no está revalidado. Los tamaños previos de 33,20 MB debug y 11,24 MB release ARM64 son históricos, no mediciones de estos cambios.

## Límites y pendientes

- Validar primero preparación offline, GPS en movimiento, permisos, gestos, cotas/flechas y legibilidad con el [protocolo manual](docs/VALIDACION.md).
- Validar sedes, coordenadas, capacidad, accesibilidad y operación con Protección Civil. El catálogo y la cartografía pueden estar desactualizados.
- No hay rutas peatonales seguras, detección de calles anegadas ni cobertura de refugios fuera de Carmen.
- Medir tamaño, rendimiento, batería, datos móviles, escala AR y precisión antes de afirmar resultados; resolver firma y distribución cartográfica antes de producción.
