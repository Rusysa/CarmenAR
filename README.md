# CarmenAR

MVP Android nativo para prevención de inundaciones y orientación hacia refugios temporales en Ciudad del Carmen, Campeche.

La aplicación opera sin internet una vez instalada. Incluye un modo de realidad aumentada con ARCore/SceneView y un modo de brújula/radar 2D como respaldo para equipos sin ARCore.

> **Aviso:** los refugios corresponden a lugares reales de referencia pública en Ciudad del Carmen, pero las ubicaciones y capacidades siguen siendo aproximadas y demostrativas. Algunos inmuebles pueden no estar habilitados hoy. Deben validarse con Protección Civil municipal y CONAGUA antes de cualquier uso operativo real.

## Funciones

- Estimación visual de tirante de agua por colonia y escenario.
- Selección manual o automática de colonia, con GPS cuando está disponible.
- Localización del refugio temporal más cercano.
- Brújula y radar 2D sin conexión.
- Vista AR con plano horizontal, volumen azul procedimental, regla graduada cada 25 cm y chevrones hacia el refugio.
- Respaldo para GPS fuera del área de Ciudad del Carmen: usa el centro de la colonia seleccionada.
- Información metodológica y advertencias dentro de la aplicación.

## Estado actual

El proyecto es compilable y contiene:

- Datos locales en `app/src/main/assets/refugios_carmen.json`.
- Cuatro colonias objetivo: Playón, Aviación, Centro y Renovación.
- Seis refugios o sedes reales de referencia pública: UNACAR Campus II, Cancha Revolución, Unidad Deportiva 20 de Noviembre, DIF Carmen, Sección 47 y Centro Cultural Universitario.
- Cinco escenarios de alerta precargados.
- Lógica geodésica Haversine y cálculo de rumbo.
- Motor demostrativo de riesgo/tirante.
- Sensores de ubicación y orientación.
- Inicio, radar, lista de refugios, metodología y vista AR.

## Arquitectura

```text
Android OS
├── Cámara + ARCore
├── GPS / LocationManager
├── Brújula / TYPE_ROTATION_VECTOR
└── Permisos de cámara y ubicación
            ↓
Capa Core (Kotlin)
├── data: org.json + assets/refugios_carmen.json
├── domain: GeoUtils, RiskEngine, ShelterLocator
├── sensors: ubicación y encabezado del dispositivo
└── ui: Jetpack Compose
            ↓
Presentación/renderizado
├── Brújula/radar 2D
├── ARSceneView
└── Mallas procedimentales: CubeNode, PlaneNode, TubeNode y TextNode
```

La aplicación no usa modelos 3D externos ni servicios web. SceneView genera los elementos visuales por código.

## Stack

- Kotlin 2.4.21
- Kotlin Compose plugin 2.4.21
- Android Gradle Plugin 9.4.1
- Gradle 9.9.0
- Compose BOM 2026.09.00
- SceneView / ARSceneView 4.72.0
- ARCore
- `org.json` incluido en Android
- JUnit 4 para pruebas JVM

## SDK y ABI

- `compileSdk`: 37
- `minSdk`: 26
- `targetSdk`: 37
- JVM: 21
- Debug: `arm64-v8a` y `x86_64`
- Release: `arm64-v8a`
- Release firmado con la debug keystore incluida en el entorno de desarrollo

## Compilación

### Windows / PowerShell

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat :app:assembleDebug --no-daemon
.\gradlew.bat :app:assembleRelease --no-daemon
```

### APK generados

- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`

## Modelo de datos

El archivo `app/src/main/assets/refugios_carmen.json` contiene:

- `meta`: procedencia, versión y advertencia.
- `escenarios`: alertas y tirante base.
- `colonias`: coordenadas, cota y factor de exposición.
- `refugios`: nombre, dirección, coordenadas, capacidad, accesibilidad, estado operativo y fuente pública.

### Modelo demostrativo de tirante

```text
tirante = tiranteBase(escenario) × factorRiesgo(colonia) + ajustePorCota

ajustePorCota = (2.30 - cotaTerreno) × 0.15
ajustePorCota limitado a [-0.10, 0.20]
resultado limitado a [0.00, 3.00] metros
```

No sustituye el modelo oficial de Protección Civil, CONAGUA o el programa municipal de protección civil.

### Procedencia de las coordenadas

Durante el desarrollo se contrastaron las ubicaciones con OpenStreetMap/Nominatim y con los mapas públicos de Waze. Los valores quedan embebidos en el APK: la aplicación no consulta OpenStreetMap en tiempo de ejecución.

- Coordenadas de OpenStreetMap: Campus II de UNACAR y Centro Cultural Universitario.
- Coordenadas de Waze: Unidad Deportiva 20 de Noviembre y Cancha Revolución.
- Referencia cartográfica aproximada: DIF Carmen, Sección 47 y las colonias.
- La cota del terreno y los tirantes siguen siendo demostrativos.

Si en el futuro se incrusta cartografía de OpenStreetMap debe mostrarse la atribución **© OpenStreetMap contributors** y respetarse la licencia ODbL y la política de uso de servidores de teselas.

## Permisos

- `CAMERA`: vista AR.
- `ACCESS_FINE_LOCATION` y `ACCESS_COARSE_LOCATION`: posicionamiento y refugio cercano.
- `INTERNET`: retirado del manifiesto resultante para mantener la app offline.

Las funciones de brújula/radar pueden utilizarse aunque ARCore no esté disponible. Si el GPS está fuera del área de CarmenAR, se usa la colonia seleccionada como origen demostrativo.

## Pruebas

Ejecutar en la máquina de desarrollo:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"

.\gradlew.bat :app:testDebugUnitTest --no-daemon
```

La suite cubre cálculo geodésico, clasificación de riesgo, selección de refugio, cobertura geográfica y parseo del JSON.

## Tamaño

En la compilación realizada durante el desarrollo:

| Variante | Tamaño observado |
|---|---:|
| Debug | 33.12 MB |
| Release arm64-v8a | 11.18 MB |

El objetivo original era un APK menor a 15 MB. El release actual cumple ese objetivo en ARM64 después de excluir las bibliotecas nativas `x86_64` usadas por el emulador.

El tamaño real puede variar según la versión de Android Studio, el SDK y las dependencias utilizadas.

## Limitaciones

- ARCore puede estar ausente o no ser compatible.
- ARCore no fue probado en campo con este repositorio.
- La precisión de GPS, brújula y detección de planos depende del dispositivo y del entorno.
- Las coordenadas de los lugares reales pueden ser aproximadas y no prueban que estén habilitados.
- DIF Carmen, Sección 47 y las colonias usan referencias cartográficas aproximadas, no levantamientos de campo.
- No hay datos hidrometeorológicos oficiales en tiempo real.
- La ruta es una dirección geométrica: no implementa navegación vial ni evita calles anegadas.
- No debe usarse para decidir una evacuación real sin validar la información.

## Próximos pasos para operación real

1. Validar refugios, capacidades y accesibilidad con Protección Civil.
2. Sustituir tirantes demostrativos por datos oficiales y actualizables.
3. Incorporar rutas peatonales vialmente transitables.
4. Realizar pruebas en campo con dispositivos gama media y ARCore.
5. Agregar una firma de release gestionada fuera del repositorio.
6. Separar datos civiles y datos sensibles mediante una estrategia de actualización controlada.

## Colores y diseño

Tema oscuro de emergencia optimizado para lluvia y poca luz:

- Fondo: `#06121F`
- Superficie: `#0C1E31`
- Acento: `#2EC4F1`
- Verde de acción: `#7EE787`
- Bajo: `#3DD68C`
- Medio: `#F2CC60`
- Alto: `#FF9F45`
- Muy alto: `#FF6B6B`
- Extremo: `#FF4D6D`
