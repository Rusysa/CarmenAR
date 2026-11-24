# CarmenAR: Sistema Móvil de Realidad Aumentada para Prevención de Inundaciones y Evacuación

**Proyecto final:** Innovación Local para I+D, avance semanas 1 y 2
**Subtítulo:** Prototipos Tecnológicos para el Desarrollo Sostenible y Urbano de Ciudad del Carmen
**Docente:** Dra. Elvia Elvira Morales Turrubiates

> Nota de procedencia: este archivo es una conversión del PDF original. Solo se recibieron las páginas 1 y 2 de 3. El contenido de la página 3 (continuación de la sección 4, Arquitectura de Software, desde la Capa 3) no está incluido.

> **Alcance actual (23 de noviembre de 2026):** se conserva el contexto académico, corrigiendo las afirmaciones incompatibles con la implementación. El mapa es online-first (OpenStreetMap vía Overpass) con descarga y respaldo incluido; los refugios y el tirante son datos/simulaciones locales, no una predicción exacta ni oficial. Se reportó `BUILD SUCCESSFUL` al ejecutar pruebas JVM y build debug offline con el JBR de Android Studio. El agente instaló el APK debug en M2007J20CG con ARCore instalado (`adb install -r`: `Success`) y lanzó `MainActivity` con éxito; proceso vivo sin cierre observado en logs propios. El dump de UI mostró SystemUI/pantalla bloqueada: no se interactuó con mapa ni AR y no hubo pruebas físicas. La instalación y el arranque básico no equivalen a validación funcional o de campo. Las historias expresan objetivos, no capacidades operativas certificadas. Consultar [README.md](README.md) y [docs/VALIDACION.md](docs/VALIDACION.md) para funcionamiento, límites y pruebas pendientes.

---

## 1. Ficha técnica del sistema

| Componente | Especificación |
|---|---|
| Nombre del proyecto | CarmenAR: aplicación nativa de realidad aumentada procedural para gestión de riesgos hidrometeorológicos y rutas a refugios temporales |
| Problemática local | Ciudad del Carmen es una isla al nivel del mar, vulnerable a huracanes, marejadas ciclónicas y frentes fríos ("nortes"). Durante contingencias, la población desconoce el tirante de agua esperado en su calle y pierde orientación hacia los refugios temporales cuando colapsan el suministro eléctrico y las telecomunicaciones. |
| Solución propuesta (MVP) | Prototipo Android que usa la cámara para representar un tirante local simulado mediante un volumen azul y señalética direccional flotante hacia refugios de referencia. El mapa consulta Overpass en tiempo de ejecución y permite descargar cartografía; cuenta con respaldo incluido. Escenarios y refugios son locales, sin actualización oficial en vivo. No es una predicción ni una herramienta validada para evacuación. |
| Enfoque de desarrollo | Renderizado procedural por código, sin modelos 3D externos. Paquete menor a 15 MB y rendimiento en gama media son objetivos de diseño; tamaños actuales, consumo y rendimiento no revalidados. |

### Stack tecnológico (gratuito / open source)

- **Lenguaje y SDK:** Kotlin + Android Studio
- **Motor AR:** Google ARCore + librería SceneView
- **Datos y sensores locales:** JSON embebido (`refugios_carmen.json`) para refugios/escenarios demostrativos; ubicación GPS/red y brújula del dispositivo.
- **Cartografía online-first:** OpenStreetMap mediante Overpass, copia descargable y extracto incluido (`mapa_carmen.json`), renderizados con Canvas y atribución ODbL. La consulta de cartografía no actualiza los refugios ni el tirante.
- **Control de versiones:** GitHub

---

## 2. Justificación e impacto social y urbano

A diferencia de las aplicaciones web tradicionales o los mapas estáticos, que requieren conexión de datos activa y capacidad de interpretación cartográfica bajo estrés, CarmenAR traduce datos técnicos de riesgo en referencias visuales inmediatas sobre el mundo real.

El respaldo cartográfico incluido o descargado y los escenarios/refugios locales permiten explorar el prototipo sin conexión, mientras que el mapa prioriza datos en línea cuando los obtiene. GPS, brújula y AR dependen del equipo, permisos y entorno; la preparación de ARCore puede requerir internet. Se propone apoyar la comprensión del riesgo en Playón, Aviación, Centro y Renovación, sin afirmar que resuelva una contingencia real ni sustituya indicaciones de Protección Civil.

### Ventaja técnica del renderizado procedural

Al generar las mallas geométricas (nivel de agua, líneas de cota y flechas orientativas) mediante Kotlin sobre ARCore se evita cargar modelos 3D externos. El ahorro de batería, memoria y tiempo de arranque es una motivación de diseño, no un resultado medido para los cambios actuales.

---

## 3. Historias de usuario (metodología ágil)

### HU-01: Habitante de zona vulnerable
Como habitante de una colonia con riesgo de inundación (ej. Col. Playón o Aviación), quiero visualizar con la cámara una altura de agua simulada para comprender escenarios. En el prototipo este valor no permite decidir una evacuación real; deben seguirse las indicaciones oficiales.

### HU-02: Ciudadano en evacuación
Como usuario del prototipo, quiero ver indicadores direccionales flotantes y distancia al refugio de referencia más cercano. La implementación muestra flechas a 1.15 m y letrero a 1.55 m sobre el plano fijado; no calcula una ruta transitable ni evita calles anegadas.

### HU-03: Usuario sin conectividad
Como usuario sin conectividad, quiero consultar el mapa incluido o previamente descargado, refugios locales y escenarios demostrativos. La actualización de cartografía necesita internet; la dirección al refugio no es una ruta vial segura. El móvil necesita batería y, para AR, servicios compatibles previamente preparados.

### HU-04: Personal de Protección Civil
Como elemento de Protección Civil municipal, quiero contar con una herramienta móvil gratuita, ligera y distribuible vía APK, para agilizar la evacuación preventiva y reducir costos operativos en rescates.

---

## 4. Arquitectura de software (nativa, mapa online-first con respaldo local)

El sistema sigue una arquitectura modular de tres capas. El renderizado y los cálculos demostrativos son locales; la consulta de cartografía depende de Overpass y de la red, con respaldo descargado o incluido ante fallos. No elimina toda latencia ni dependencia externa.

### Capa 1: Sensores y entrada de hardware (Android OS)
Captura de vídeo (cámara), planos horizontales (ARCore), rumbo de cámara/brújula y ubicación GPS/red. La ubicación se escucha solo con la app visible; muestras de más de 2 min no se aceptan como nuevas, y una muestra de peor precisión puede aceptarse si es al menos 10 s posterior a la última aceptada. El mapa conserva la posición real incluso fuera del extracto, con aviso y controles C/◎; los cálculos pueden usar una colonia como origen demostrativo.

↓ *Procesamiento local en Kotlin*

### Capa 2: Lógica de negocio y datos embebidos (Core App)
- Consulta a `refugios_carmen.json` (escenarios, cotas y refugios de referencia locales y demostrativos, no vigencia operativa).
- Cartografía desde Overpass, descarga privada o asset incluido; Descargar/Actualizar consulta y guarda datos frescos, Borrar elimina solo la descarga. La red tiene un límite total de 55 s; la cancelación al salir del mapa se propaga y los flags se liberan en `finally` para permitir volver sin quedar conectando.
- Selección automática del refugio del catálogo local más cercano a cada posición GPS/red válida: distancia Haversine en línea recta y rumbo. Inicio/AR se actualizan; mapa/radar siguen al más cercano salvo consulta manual, que se abandona con Automático. Sin fix válido en cobertura, la referencia se etiqueta como demo desde colonia.
- Parametrización de la altura del tirante de agua.

↓ *Generación procedural de geometría*

### Capa 3: Presentación y renderizado local (Android UI + SceneView)

- Interfaz Jetpack Compose con Auto, Claro (blanco) y Oscuro (negro AMOLED), preferencia persistida y paleta plana sin degradados; no es la antigua base azul.
- Pantallas: riesgo/escenarios, mapa vectorial, refugios cercanos, radar-brújula 2D, metodología y AR.
- Vista `ARSceneView`: calibración entre rumbo de cámara/brújula y mundo AR mirando al horizonte, con quietud de al menos 1,2 s y ventana angular de 3° en ambos; superar el umbral reinicia la espera. Mira central y botón Fijar suelo explícito. ARCore no distingue una mesa del piso: debe elegirse el suelo real. Reubicar cambia la colocación y Calibrar rumbo reinicia la calibración de orientación; se informan errores de sesión y seguimiento. Una sesión nueva reinicia ancla/norte/calibración; al reanudar sesión se limpia el error mostrado, sin garantizar recuperación del tracking.
- Geometría procedural mediante `CubeNode`, `PlaneNode`, `TubeNode`, `TextNode` y `Node`; no se cargan modelos 3D externos.
- Volumen azul, superficie y línea de cota según tirante simulado, ajustable entre 0 y 3 m; a cero no se generan volumen ni superficie de agua, aunque permanecen referencias. La tapa usa `PlaneNode` con tamaño XZ y componente Y de tamaño cero: la normal no modifica por sí sola los vértices. Horizontalidad y escala aún no comprobadas físicamente.
- Chevrones de evacuación y etiquetas flotantes orientadas hacia el refugio temporal más cercano.
- HUD de composición sobre la cámara con distancia, rumbo, nivel de alerta y ajuste visual del tirante.
- Modo alternativo 2D para equipos sin ARCore o sin permisos de cámara.

---

## Resumen para contexto rápido

- **Qué es:** prototipo Android de AR con tirante simulado local, refugios de referencia y mapa online-first con respaldo offline. Pruebas JVM/build debug e instalación/arranque básico reportados con éxito; mapa/AR sin interacción por pantalla bloqueada, pruebas físicas pendientes. Sin predicción exacta ni validación operativa.
- **Pruebas:** 75 pruebas JVM aprobadas, incluidos ocho casos de alineación/estabilidad AR y cuatro de proyección del mapa; no prueban hardware. Lint debug: 0 errores, 9 avisos y 3 sugerencias. Detalle en [docs/VALIDACION.md](docs/VALIDACION.md).
- **Tecnología:** Kotlin, Android Studio, ARCore, SceneView, Compose Canvas, Overpass/OpenStreetMap, JSON local, GPS/red y brújula, GitHub.
- **Datos clave:** `refugios_carmen.json` (escenarios/cotas/refugios demostrativos), `mapa_carmen.json` y copia cartográfica descargable. Overpass actualiza únicamente calles, costa y agua.
- **Costos y condiciones:** la integración pública actual no requiere clave de pago ni cobra por consulta; puede consumir datos móviles. OSM exige atribución/ODbL. Overpass público tiene cuotas y no es backend garantizado para una app masiva: producción requiere planificar caché/distribución/alojamiento o proveedor con posibles costos. Fuentes oficiales y privacidad en [README.md](README.md).
- **Colonias objetivo:** Playón, Aviación, Centro, Renovación.
- **Usuarios:** habitantes de zonas vulnerables y personal de Protección Civil.
- **Objetivos de diseño:** APK < 15 MB y gama media, pendientes de revalidación; renderizado procedural sin modelos 3D externos. Los resultados de instalación, hardware y pruebas deben registrarse en [docs/VALIDACION.md](docs/VALIDACION.md).
