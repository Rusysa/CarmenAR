# CarmenAR

Prototipo Android nativo de **orientación hacia refugios de referencia de Ciudad del Carmen, Campeche**, con mapa vectorial y red peatonal precargados, brújula y flecha 3D con ARCore/SceneView. El mapa y las rutas funcionan sin internet desde la primera apertura. La vista AR conserva las cotas relativas al suelo; **no simula inundaciones**.

> **No es una herramienta de evacuación validada.** Las rutas siguen la red disponible en OpenStreetMap, pero no detectan inundaciones, cierres u obstáculos en tiempo real. El catálogo no confirma que las sedes estén abiertas o habilitadas. Sigue las indicaciones de Protección Civil.

## Estado y documentación

Documentación de la versión con rutas peatonales y guía AR, **25 de noviembre de 2026**.

- [Validación y protocolo manual](docs/VALIDACION.md): distingue evidencia histórica, comprobaciones documentales y pruebas actuales pendientes.
- [Guía de uso](GUIA_CARMENAR.md): pasos para consultar y seguir una ruta sin conexión.
- [Contexto académico](CarmenAR.md): conserva los antecedentes y adapta el alcance a orientación, no a simulación de agua.
- La evidencia de pruebas, Lint y arranque en [VALIDACION.md](docs/VALIDACION.md) pertenece a revisiones anteriores. No valida las rutas nuevas ni el comportamiento de la flecha 3D en campo.

## Funciones y datos

- Inicio con estado de ubicación, refugio más cercano cuando hay un fix utilizable, dirección orientativa y acceso a mapa, cámara, brújula y catálogo.
- Catálogo local de seis sedes de referencia: UNACAR Campus II, Cancha Revolución, Unidad Deportiva 20 de Noviembre, DIF Carmen, Sección 47 y Centro Cultural Universitario.
- Distancia Haversine y rumbo calculados localmente; no se buscan refugios nuevos por internet.
- Mapa con calles, costa, cuerpos de agua cartográficos, colonias, refugios y posición real. El agua del mapa base no es una simulación AR.
- El mapa, la red peatonal y los refugios vienen incluidos. La app no solicita permisos de internet, ni restaura mapas descargados por versiones anteriores.
- La ruta se traza sobre las calles. **Pasos** muestra giros, nombres disponibles y distancias por tramo.
- La flecha 3D en AR acompaña el movimiento de la cámara y apunta al tramo activo que se actualiza con la ubicación.
- Apariencia Auto/Claro/Oscuro, con preferencia persistida y paleta plana sin degradados.

### Procedencia de los datos

| Información | Procedencia y actualización |
|---|---|
| Calles, costa, agua y red peatonal | Extracto de OpenStreetMap incluido en `app/src/main/assets/mapa_carmen.json` |
| Refugios, coordenadas, capacidades y accesibilidad | `app/src/main/assets/refugios_carmen.json`; catálogo de referencia, sin actualización operativa en vivo |
| Colonias | JSON local; referencias cartográficas y respaldo demostrativo en vistas que aún lo usan |
| Posición y orientación | `LocationManager` y sensores Android, no Overpass |
| Escenarios y cálculo de riesgo históricos | Permanecen en el JSON y `RiskEngine` por compatibilidad; no alimentan el flujo actual de Inicio/AR |

El catálogo no confirma la disponibilidad de los refugios. No hay pronóstico meteorológico, medición de agua con la cámara, alerta oficial en vivo ni modelo hidráulico validado. Los campos históricos de riesgo no significan que la app siga mostrando una inundación simulada.

## Usar la ruta sin internet

1. Abre **Mapa y mi posición**. La app lee el mapa y su red peatonal del APK. No hay descargas, caché remota ni controles para actualizar cartografía desde la app.
2. Concede ubicación precisa y espera una señal reciente o elige manualmente un origen para consultar una ruta. Toca un refugio para seleccionarlo; si no lo haces, la selección automática usa la menor distancia **en línea recta**, no la menor distancia por calles.
3. La ruta se dibuja como línea continua sobre las vías del mapa. Abre **Pasos** para leer las indicaciones; desde allí **Guiar en AR** mantiene el mismo refugio y usa el GPS real. El radar comparte el destino y muestra el siguiente paso; su gráfico conserva las distancias en línea recta como referencia.
4. Con GPS se recalcula al recibir nuevas coordenadas, incluso si te apartas del recorrido. Si falta precisión, cobertura o una conexión peatonal entre los puntos, no se presenta una línea recta como ruta.

### Origen, cobertura y licencia del mapa

El extracto precargado cubre una **zona fija de Ciudad del Carmen**, 18.610–18.690 N y 91.880–91.740 O. Conserva geometría, identificadores de nodo, nombres, accesos peatonales y barreras seleccionadas. La app conecta vías por nodos compartidos, no por intersecciones visuales, y usa Dijkstra para calcular el recorrido por distancia. El mapa se dibuja con Compose Canvas, sin teselas. La posición y el refugio se ajustan a tramos cercanos; el último punto de la ruta puede no coincidir con la entrada.

- **Privacidad:** CarmenAR no realiza peticiones de red ni envía coordenadas GPS o imágenes de cámara. Los proveedores de ubicación de Android son independientes.
- **Licencia:** conservar **© OpenStreetMap contributors · ODbL** y cumplir [ODbL 1.0](https://www.openstreetmap.org/copyright), incluidas las condiciones aplicables a bases derivadas.
- **Actualización del extracto:** solo durante el desarrollo, usar [`tools/Import-CarmenMap.ps1`](tools/Import-CarmenMap.ps1), revisar el asset y generar otro APK. El script admite `-SourceFile` con la respuesta JSON de Overpass, o consulta la zona fija cuando no se proporciona el archivo. No forma parte del APK.

## Ubicación real y seguimiento del mapa

Con permiso preciso o aproximado y proveedores activos, `LocationSensor` recibe fixes GPS/red mediante `LocationManager`, sin cliente de ubicación de Google Play Services. En API 30 o superior también solicita `getCurrentLocation`; a los **20 s** cancela la adquisición puntual pendiente y, si no llegó una muestra nueva, avisa que la búsqueda continúa mediante actualizaciones continuas. No promete obtener GPS en 20 s. En API 26–29 se usan caché y actualizaciones continuas.

- Solo escucha con la app visible (`Lifecycle.STARTED`), sin permiso ni servicio de seguimiento en segundo plano. Solicita intervalos de 2 s para GPS y 5 s para red, sin garantizar esa frecuencia.
- Rechaza coordenadas inválidas y muestras de más de **2 minutos**, tiempos inválidos/futuros, repetidos o anteriores mediante reloj monotónico.
- Acepta una muestra posterior con igual/mejor precisión; una peor o desconocida puede aceptarse si es al menos **10 s más nueva** que la anterior, para no congelar el movimiento.
- Muestra antigüedad, precisión y diagnósticos de permisos/proveedores; revalida al volver de ajustes. Con permiso aproximado la selección puede ser menos precisa y GPS preciso puede no estar disponible.
- GPS puede funcionar sin internet, pero interiores, ahorro de energía, cielo obstruido o falta de señal pueden impedirlo. La ubicación por red depende del sistema y no se garantiza offline.

### Origen de distancias y destino

**El GPS conserva tu posición real aunque estés fuera de Carmen**, pero la guía y el mapa no se amplían a otra ciudad. Fuera del extracto no se genera una ruta ni se muestra un refugio como destino automático de Inicio.

Inicio/AR no eligen un refugio actual hasta disponer de un fix utilizable. El mapa también espera ese fix para selección automática, distancia y dirección reales; sin él permite consultar manualmente el catálogo sin presentar sus distancias como actuales. **Matiz de las fuentes revisadas:** radar y listado todavía reciben un ranking desde una colonia cuando falta un fix utilizable y lo avisan como demostración. No debe confundirse con cercanía a la persona. No hay selector de escenario/colonia en el nuevo Inicio.

Mapa y radar comparten la selección de refugio para la guía. Inicio y las fichas conservan la distancia en línea recta como referencia. La guía en vivo requiere el permiso preciso y una lectura de hasta 30 segundos, con margen reportado de hasta 60 m; si supera los 35 m, muestra un aviso de estimación. Una lectura utilizable pero menos fiable puede usarse para una vista previa, al igual que un punto manual. **Actualizar GPS** solicita una nueva lectura sin internet ni descartar el marcador actual.

### Controles y marcador

- El mapa conserva la última posición real aceptada, con permiso, incluso fuera del extracto. Una posición antigua puede seguir dibujada con aviso, pero no debe usarse como ubicación actual para orientar.
- **◎** centra el marcador y activa seguimiento; **C** centra Carmen y lo desactiva. Fuera del extracto puede verse fondo sin calles: el GPS no se ha trasladado a Carmen ni se ha descargado otra ciudad.
- Arrastrar con **un dedo** suspende seguimiento; la pinza de **dos dedos** aplica zoom sin convertir su desplazamiento incidental en paneo. Los botones de zoom tampoco deben detener seguimiento.
- El halo representa precisión reportada, no un límite garantizado de error ni una zona segura.
- Los controles permiten solicitar permisos, abrir permisos de la app y ajustes GPS; diagnostican GPS/red habilitados, precisión y espera de señal.

La brújula usa vector de rotación o acelerómetro/magnetómetro de respaldo y una declinación aproximada local de −1° para Carmen. No garantiza exactitud, especialmente lejos de Carmen o con interferencias; un GPS real fuera de cobertura no convierte esa corrección en válida mundialmente.

## Realidad aumentada: orientación y cotas

Requiere equipo compatible con ARCore, permiso de cámara y Servicios de Google Play para RA previamente instalados y compatibles. La app solo comprueba el paquete instalado y abre la sesión local; no inicia la instalación ni la actualización. El mapa, las rutas y la brújula no dependen de ARCore.

1. Usar un lugar seguro, con buena luz y piso con textura; evitar imanes, metales y superficies reflectantes. No probar en una contingencia real.
2. Mirar al horizonte y mantener cámara/brújula quietas al menos **1,2 s**, dentro de una ventana de **3°**. Movimiento o pérdida de condiciones reinicia la espera. Mirar verticalmente al suelo/cielo impide calibrar un azimut estable.
3. La flecha 3D se genera con un cuerpo rectangular y una punta piramidal de colores contrastantes. Su posición sigue el encuadre de la cámara a 1,65 m, incluso al inclinar el teléfono después de calibrar. Su rotación se suaviza en las coordenadas del mundo para indicar el siguiente tramo. Solo la regla depende del plano detectado.
4. La flecha de la interfaz y el panel muestran el siguiente paso, distancia restante y orientación del teléfono. Sin ruta, calibración o seguimiento de cámara no se muestra la flecha 3D.
5. **Fijar/Reubicar suelo** ajusta el plano de la regla de **1 m**, cuyas referencias son **0, 0,5 y 1 m**. No representan nivel del mar ni agua. La flecha puede mostrarse aunque no haya un plano de suelo; **Recalibrar rumbo** vuelve a alinear la vista con la brújula.

Escala percibida, estabilidad, rumbo, contraste, recuperación de sesión y legibilidad **siguen pendientes de validación en dispositivo**.

## Arquitectura y compilación

```text
Android: cámara/ARCore + LocationManager GPS/red + brújula
  ↓
data/: DatasetRepository → catálogo JSON local
       MapRepository → asset con calles y topología peatonal
  ↓
domain/: GeoUtils, ShelterLocator, CarmenCoverage, LocationFixPolicy, WalkingGraph
         ArAlignment, ArSignLayout (geometría pequeña de escala fija)
  ↓
ui/: CarmenApp → selección compartida y recálculo local con WalkingNavigation
     HomeScreen, MapScreen (Canvas), radar, refugios y ArScreen (ARSceneView)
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

`--offline` es una opción de compilación que requiere Gradle y dependencias en caché; no cambia el funcionamiento offline del APK. Los resultados históricos se conservan en [VALIDACION.md](docs/VALIDACION.md). Queda pendiente comprobar el primer uso en modo avión, el GPS y la cámara en dispositivo.

APK esperados tras build exitoso: `app/build/outputs/apk/debug/app-debug.apk` y `app/build/outputs/apk/release/app-release.apk`. Identificadores: `mx.unacar.carmenaar.debug` y `mx.unacar.carmenaar`. **Release usa firma debug del entorno**, no firma de producción gestionada.

Permisos: cámara para AR y ubicación precisa/aproximada con consentimiento. El manifiesto elimina `INTERNET` y `ACCESS_NETWORK_STATE`, incluso si una dependencia los declara. No se solicita ubicación de fondo.

El límite original de 15 MB ya no es un requisito. El mapa comprimido viaja dentro del APK.

## Límites y pendientes

- Validar el primer uso en modo avión: abrir el mapa, consultar una ruta desde un punto elegido y luego comprobar el GPS, las cotas y la flecha en un dispositivo compatible. El [protocolo histórico](docs/VALIDACION.md) documenta versiones anteriores.
- Validar sedes, coordenadas, capacidad, accesibilidad y operación con Protección Civil. El catálogo y la cartografía pueden estar desactualizados.
- La ruta no modela restricciones condicionales, rampas o accesibilidad universal, ni infiere pasos o aceras que falten en el mapa. No detecta calles anegadas ni cubre refugios fuera de Carmen.
- Medir tamaño, rendimiento, batería, datos móviles, escala AR y precisión antes de afirmar resultados; resolver firma y distribución cartográfica antes de producción.
