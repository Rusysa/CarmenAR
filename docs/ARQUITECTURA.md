# Arquitectura técnica de CarmenAR

## Alcance, estado y seguridad

CarmenAR es un prototipo Android nativo para consultar rutas peatonales locales y orientación hacia refugios de referencia en Ciudad del Carmen. El mapa, la red peatonal y el catálogo vienen incluidos en el APK. El flujo básico no necesita internet; el asistente opcional con modelos generativos sí lo necesita.

**No es una herramienta de evacuación validada.** La app no detecta inundaciones, cierres, obstáculos ni apertura de refugios. La geometría de OpenStreetMap no certifica transitabilidad ni accesibilidad. Seguir las indicaciones de Protección Civil.

> Los documentos históricos del proyecto mencionan escenarios de inundación, preparación de mapas por red, cotas de suelo y controles AR que han cambiado. Esta documentación describe el árbol de código actual; consultar [VALIDACION.md](VALIDACION.md) para separar evidencia antigua, comprobaciones y trabajo pendiente.

## Estructura del repositorio

```text
app/src/main/
  assets/
    mapa_carmen.json             # geometría/topología empaquetada
    refugios_carmen.json         # catálogo de referencia
  java/mx/unacar/carmenaar/
    data/                        # parseo de assets y cliente opcional OpenRouter
    domain/                      # geodesia, política de GPS, grafo y alineación
    sensors/                     # LocationManager y sensores de orientación
    ui/                          # Compose, navegación, mapa, radar y AR
website/                         # página estática independiente de Gradle
docs/                            # arquitectura, uso, contexto y validación
tools/                           # importación de extracto OSM durante desarrollo
```

## Capas

### Datos incluidos

- `DatasetRepository` lee el catálogo local de refugios y colonias.
- `MapRepository` lee `mapa_carmen.json` desde assets y valida metadatos, coordenadas y geometría dibujable antes de exponer el mapa.
- La ruta no llama a Overpass ni a un servidor. `tools/Import-CarmenMap.ps1` sirve solo para preparar el asset en desarrollo.
- Los refugios son referencias estáticas: el catálogo no valida operación, acceso ni disponibilidad actual.

### Dominio y navegación

- `GeoUtils` calcula distancia y rumbo geodésicos.
- `ShelterLocator` ordena refugios por distancia en línea recta; la selección automática de cercano no significa que sea el recorrido por calles más corto.
- `WalkingGraph` construye aristas desde vías OSM que tienen listas consistentes de identificadores de nodo y coordenadas. Conecta únicamente nodos OSM compartidos: el cruce visual de dos segmentos no establece conectividad.
- Respeta la direccionalidad peatonal disponible, descarta extremos marcados como barreras y usa Dijkstra con distancia métrica como peso.
- El origen y destino se proyectan a tramos cercanos. La ruta puede comenzar o terminar fuera de la red dibujada; por eso se advierte que el último punto podría no coincidir con la entrada del refugio.
- `WalkingNavigation.rememberGuiaPeatonal` prepara/reutiliza el grafo y calcula fuera del hilo UI. Mapa, radar y AR reciben el mismo `GuiaPeatonal`, refugio seleccionado y pasos. Los puntos manuales dan vista previa; no representan seguimiento GPS.
- Una ruta sin conexión no se reemplaza por una línea recta cuando no hay conexión peatonal encontrada.

### Ubicación y brújula

- `LocationSensor` usa `LocationManager` del sistema para proveedores GPS/red, sujeto a permisos y disponibilidad del dispositivo. No usa una ubicación sustituta de Carmen ni ubicación en segundo plano.
- Las muestras se validan con reloj monotónico, validez geográfica y antigüedad. `DeviceLocation.hasUsableFix` y `canGuideWalking` expresan requisitos distintos: un fix puede ser útil para mostrar el mapa sin ser suficientemente reciente/preciso para guía en vivo.
- Se solicita ubicación precisa para guía en vivo; una ubicación menos precisa o un punto manual pueden servir para consulta previa con sus avisos.
- `CompassSensor` proporciona el rumbo del dispositivo. La declinación es aproximada para Carmen, no una corrección magnética global.
- Los indicadores GPS describen disponibilidad de ubicación y no conexión a internet.

### Presentación y AR

- Compose hospeda las pantallas y navegación. `MapScreen` dibuja calles, agua cartográfica, costa, refugios, posición y ruta con Canvas; no descarga teselas.
- `RadarScreen` muestra información de rumbo y pasos; las referencias radiales pueden ser distancias rectas y no sustituyen la ruta calculada.
- `ArScreen` abre ARCore/SceneView y crea proceduralmente la flecha 3D. La pose sigue el encuadre de cámara, compensado para orientación del display, y el giro se calcula respecto al norte calibrado y al rumbo del tramo activo.
- La flecha requiere sesión y tracking ARCore, rumbo válido de la ruta y calibración de brújula. No requiere detectar planos ni fijar el suelo. Si falla el tracking, la guía 2D sigue siendo alternativa.
- La sesión AR puede requerir que Google Play Services for AR ya esté instalado/actualizado. CarmenAR no descarga esos componentes.

## Flujo principal

```text
assets locales
    ↓
CarmenApp: ubicación + destino seleccionado + estado del mapa
    ↓
rememberGuiaPeatonal: WalkingGraph + cálculo local
    ├── MapScreen: Canvas, selección de destino y trazado
    ├── RadarScreen: rumbo/pasos
    └── ArScreen: cámara AR + flecha del segmento activo
```

1. La app acepta GPS utilizable o un origen manual de consulta.
2. El catálogo sugiere un refugio por proximidad recta; la persona puede seleccionar otro.
3. El grafo local calcula una ruta por vías conectadas y genera pasos, metros y rumbo del tramo inicial/activo.
4. Conforme llega un fix apto para guía, el origen y la ruta se actualizan. La ruta mostrada es una guía cartográfica aproximada, no una evaluación de seguridad.

## Asistente opcional (OpenRouter)

- Se activa desde **Función opcional** en Inicio. Solo entonces aparece el botón de micrófono dentro de AR.
- Usa únicamente OpenRouter (`chat/completions`). Google AI Studio se retiró en la fase de pruebas.
- En OpenRouter, descarga dinámicamente el catálogo desde `/api/v1/models?max_price=0&endpoints=/api/v1/chat/completions`, filtra modelos de salida textual cuyo ID termina en `:free` y cuya tarifa prompt es cero. Añade el modelo agregador `openrouter/free`, que elige un modelo gratuito disponible. El catálogo y límites pueden cambiar.
- Las solicitudes OpenRouter permiten hasta 512 tokens de salida, para dejar margen a modelos gratuitos que consumen parte del límite en razonamiento. Si la respuesta llega vacía, la app muestra el motivo reportado (por ejemplo, límite de tokens) y sugiere probar otro modelo.
- Fase de pruebas: la clave de OpenRouter se integra en el APK mediante `BuildConfig.OPENROUTER_API_KEY`, leída en compilación de `local.properties` (`OPENROUTER_API_KEY=...`, ignorado por git) o de la variable de entorno del mismo nombre. **Cualquiera con el APK puede extraerla**; antes de distribuir ampliamente conviene un backend propio y rotar la clave.
- La selección del reconocedor pide `es-MX`: usa el reconocedor on-device si Android lo ofrece, o el servicio configurado en el dispositivo como fallback. El procesamiento de voz puede requerir red y seguir las condiciones de ese servicio.
- `TextToSpeech` busca una voz española instalada, priorizando México y otros locales latinoamericanos. La voz es del motor del teléfono, no del modelo.
- La petición al modelo contiene la pregunta transcrita y contexto textual limitado a la ruta. No envía coordenadas, audio ni imágenes de cámara a la API de texto.
- El prompt restringe al modelo a explicar los datos ya calculados: no puede elegir destinos, alterar rutas ni declarar refugios/calles seguros. Es una instrucción del modelo, no una garantía formal.
- OpenRouter y cada proveedor de modelo tienen límites, disponibilidad y políticas de tratamiento de datos propios. Modelos OpenRouter `:free` son de capacidad/cupo variable, no disponibilidad garantizada. No mandar información personal; revisar las condiciones de los proveedores.

## Privacidad y permisos

- Ubicación y cámara se procesan para las funciones locales. No existe seguimiento GPS de fondo.
- `RECORD_AUDIO` se declara, pero Android solicita permiso solo cuando se toca el micrófono.
- `INTERNET` se necesita para la llamada opcional a OpenRouter. Si se desactiva el asistente, mapa, refugios, brújula, ruta local y AR continúan sin consumir esa API.
- Las llamadas de reconocimiento de voz pueden dirigirse al servicio del sistema elegido por Android. La llamada a OpenRouter es independiente.
- No incluir API keys en commits, builds públicos o capturas. Revocar credenciales expuestas y revisar uso/cuotas.

## Sitio web y distribución

- `website/` contiene HTML/CSS/JavaScript estático, independiente de Android y Gradle.
- `website/app.js` consulta `https://api.github.com/repos/Rusysa/CarmenAR/releases/latest`, busca el primer asset `.apk` y enlaza su `browser_download_url`. Si falta release, asset o API disponible, deja el enlace a la página de Releases.
- Despliegue Vercel: Root Directory `website`, framework Other, build command vacío, output `.`. Consulta [WEB.md](WEB.md).
- Los APK pueden publicarse como assets de GitHub Releases y el sitio obtiene automáticamente el último enlace. La app debe firmarse consistentemente con una clave de distribución real antes de una distribución estable; el firmado debug no sirve para continuidad de actualización.

## Datos cartográficos y licencia

- El extracto fijo corresponde a Ciudad del Carmen y está empaquetado en `app/src/main/assets/mapa_carmen.json`.
- Conserva la atribución **© OpenStreetMap contributors** y cumple la [ODbL 1.0](https://www.openstreetmap.org/copyright). Revisar obligaciones de redistribución para la base de datos concreta.
- Preparar un nuevo extracto es una operación de desarrollo, no una función de actualización de la app. Después de importar, revisar cambios, cobertura, licencia y pruebas.
- El agua dibujada en el mapa son entidades cartográficas; no son una medición AR ni una simulación de inundación.

## Stack y construcción

| Componente | Valor |
|---|---|
| Kotlin / Compose plugin | 2.4.21 |
| Android Gradle Plugin / wrapper | 9.4.1 / 9.9.0 |
| Compose BOM | 2026.09.00 |
| SceneView AR | 4.72.0 |
| SDK | compile 37, target 37, min 26 |
| Java / JVM | 21 |
| ABI | Debug: arm64-v8a y x86_64; release: arm64-v8a |

Comandos usuales desde PowerShell:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --offline --no-daemon
.\gradlew.bat :app:assembleRelease --offline --no-daemon
```

No ejecutar sin considerar el estado solicitado por quien mantiene el proyecto. La evidencia histórica y las pruebas físicas pendientes se documentan por separado en [VALIDACION.md](VALIDACION.md).

## Límites técnicos conocidos

- El extracto cubre una caja fija; fuera de ella no se busca otro mapa o refugio.
- El grafo depende de topología, sentidos y etiquetas de OSM; no incluye una base completa de banquetas, accesibilidad, restricciones temporales ni verificación de pasos seguros.
- El GPS puede ser inexacto o no disponible en interiores; error de ubicación y precisión de rumbo son estados distintos.
- La calibración magnética y AR requieren validación con diferentes orientaciones y dispositivos.
- No hay feed oficial en tiempo real de cierres, inundaciones o refugios abiertos.
- La IA y el reconocimiento/TTS son opcionales y dependen de API/cuotas, internet y servicios/idiomas del teléfono.
- Revisar [VALIDACION.md](VALIDACION.md) antes de afirmar que una característica está comprobada en dispositivo.
