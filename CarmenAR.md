# CarmenAR: orientación móvil hacia refugios con realidad aumentada

**Proyecto final:** Innovación Local para I+D, avance semanas 1 y 2

**Subtítulo académico:** Prototipos Tecnológicos para el Desarrollo Sostenible y Urbano de Ciudad del Carmen

**Docente:** Dra. Elvia Elvira Morales Turrubiates

> **Procedencia:** documento adaptado de la conversión de las páginas 1 y 2 de un PDF de tres páginas. La continuación original de arquitectura no fue recibida; las descripciones de implementación siguientes corresponden a la revisión de fuentes, no a una transcripción de esa página faltante.
>
> **Alcance revisado el 24 de noviembre de 2026:** el contexto original de prevención de inundaciones se mantiene como motivación académica, pero el prototipo actual se concentra en **orientación**. Se retiraron del flujo Inicio/AR la visualización volumétrica del agua, los escenarios de riesgo y el ajuste de tirante. Las líneas de cota son referencias al suelo y no predicen inundaciones. La validación final ejecutada por el agente terminó en `BUILD SUCCESSFUL` y 117 pruebas JVM sin fallos, errores ni omitidas. El APK final se reinstaló correctamente; esto no implica validación física de GPS o AR. Véanse [README.md](README.md) y [docs/VALIDACION.md](docs/VALIDACION.md).

## 1. Ficha técnica

| Componente | Alcance actual |
|---|---|
| Nombre | CarmenAR, prototipo Android de orientación hacia refugios de referencia |
| Problemática | Durante contingencias hidrometeorológicas en Ciudad del Carmen puede perderse la orientación y la conectividad; se busca explorar referencias visuales sencillas y cartografía local |
| Solución implementada | Mapa vectorial, ubicación GPS/red real, brújula, catálogo local de refugios y orientación AR con flechas pequeñas y cotas relativas al suelo |
| Preparación sin conexión | Al entrar con internet y sin descarga válida, descarga y guardado obligatorios del mapa; sin internet se permite el respaldo incluido y se prepara automáticamente al reconectar |
| Lo que no hace | No representa agua, no calcula un pronóstico o alerta oficial, no confirma refugios habilitados y no calcula rutas transitables seguras |
| Metas de diseño | Geometría procedural sin modelos 3D externos, legibilidad y uso en gama media; APK < 15 MB, rendimiento y consumo pendientes de revalidar |

**Advertencia:** es un prototipo académico, no una herramienta de evacuación validada. Seguir las indicaciones de Protección Civil. La presencia de un inmueble en el catálogo no prueba disponibilidad, accesibilidad o seguridad actuales.

### Stack y datos

- Kotlin, Android Studio y Jetpack Compose.
- ARCore y SceneView para cámara, planos y geometría procedural mediante `TubeNode` y nodos de transformación.
- `LocationManager` para GPS/red y sensores del dispositivo para rumbo; cálculos locales de distancia y dirección.
- `refugios_carmen.json` como catálogo local de referencia. Colonias objetivo: Playón, Aviación, Centro y Renovación; no hay selector de escenarios en Inicio.
- OpenStreetMap vía Overpass para calles, costa y agua cartográfica; copia privada persistente y `mapa_carmen.json` incluido como respaldo. Renderizado Canvas, sin teselas.
- `RiskEngine` y los escenarios del JSON se conservan por compatibilidad histórica, **no como simulación activa de Inicio/AR**. No deben interpretarse como pronóstico ni como una función vigente de agua.

## 2. Justificación e impacto esperado

La propuesta explora si una dirección visual sencilla puede ayudar a comprender la orientación hacia una sede de referencia cuando interpretar un mapa resulta difícil. Es una hipótesis de diseño: no se ha demostrado que reduzca tiempos de evacuación, errores, batería o costos operativos.

La cartografía incluida permite abrir el prototipo sin red. Si se dispone de internet y falta una copia descargada válida, la app exige prepararla antes de continuar; así la disponibilidad offline no depende de que la persona recuerde pulsar un botón opcional. Una copia válida evita consultas automáticas repetidas en arranques posteriores. Esto no garantiza actualidad permanente del mapa ni elimina las dependencias de batería, GPS, permisos y ARCore.

La señalética AR conserva una escala local pequeña: dos flechas de **25 × 25 cm**, sin ampliarlas según los kilómetros al refugio, y una regla de **1 m** con cotas a **0, 0,5 y 1 m** respecto al plano elegido. No son niveles de agua ni cotas sobre el nivel del mar. El nombre completo, distancia y rumbo se presentan en un HUD de alto contraste y desplazable, en lugar de grandes rótulos 3D. La escala nominal y la legibilidad requieren comprobación física.

## 3. Historias de usuario ajustadas al alcance

### HU-01: Orientación comprensible

Como habitante de Carmen, quiero consultar el estado de mi ubicación y una dirección hacia un refugio del catálogo para comprender dónde está. Inicio/AR deben esperar un fix utilizable antes de presentar un refugio como cercano a mi posición; no deben sustituir mi GPS por una colonia.

### HU-02: Cámara y referencias pequeñas

Como usuario del prototipo, quiero ver flechas pequeñas hacia el refugio y leer su nombre completo, distancia y rumbo sin que la geometría o el texto tapen toda la cámara. Quiero poder fijar/reubicar el suelo y recalibrar el rumbo. Las cotas solo me dan una referencia geométrica; no representan una inundación ni una ruta segura.

### HU-03: Preparación offline obligatoria

Como usuario, quiero que al entrar con internet la app descargue y guarde automáticamente el mapa si falta una copia válida. El modal no debe permitir omitir el paso; ante fallo debe ofrecer reintento. Si entro sin internet, quiero poder usar el mapa incluido y que la preparación pendiente se active al recuperar conexión. El aviso debe informar del posible consumo de datos móviles.

### HU-04: Posición real y cobertura limitada

Como usuario en movimiento, quiero que el marcador y las distancias sigan mis fixes reales, incluso fuera de Carmen. Quiero distinguir entre seguir GPS, consultar Carmen y mover el mapa manualmente. Un aviso debe explicar que el catálogo solo contiene refugios de Carmen; no debe fingir que estoy allí ni que existen refugios de mi ciudad actual en ese catálogo.

### HU-05: Evaluación institucional futura

Como personal de Protección Civil, quiero evaluar procedencia, límites, legibilidad y precisión del prototipo antes de considerar cualquier uso. La gratuidad del código/datos no certifica operación ni infraestructura de producción sin costo.

## 4. Arquitectura y funcionamiento

### Capa 1: sensores y conectividad Android

- Cámara y planos horizontales mediante ARCore; la persona debe confirmar el piso real, porque una mesa también puede detectarse como plano.
- GPS/red solo con la app visible. En API 30+ se añade adquisición puntual con `getCurrentLocation` y espera de 20 s, sin detener las actualizaciones continuas disponibles. No es una garantía de fix en ese plazo.
- Política de muestras: reloj monotónico, rechazo de muestras de más de 2 min y aceptación de menor precisión si la muestra es al menos 10 s posterior a la anterior aceptada.
- Estado de permisos, precisión, antigüedad y proveedores visible; acceso a ajustes GPS/permisos y revalidación al volver.
- Internet requiere `INTERNET` y `VALIDATED`; una red conectada o un portal cautivo no bastan. No certifica disponibilidad de Overpass.

### Capa 2: datos y lógica local

- `DatasetRepository` carga refugios y colonias locales. `ShelterLocator` ordena por distancia Haversine y calcula rumbo, no ruta vial.
- Con un fix utilizable se usa la posición real, también fuera del radio de cobertura de 80 km. Ese radio solo motiva una advertencia sobre el catálogo.
- Inicio/AR no ofrecen destino actual sin fix utilizable; el mapa admite consulta manual sin fingir distancia actual. **En las fuentes revisadas, radar/listado todavía conservan un ranking de colonia sin fix y lo etiquetan como demostración.** No equivale a ubicación real; no hay selector de colonia en el nuevo Inicio.
- `MapaEstado.iniciar` valida la copia privada local y usa el asset si falta o está corrupta. `MapRepository` exige límites finitos en rangos geográficos válidos, mínimos menores que máximos, centro finito dentro de la caja, coordenadas válidas y calles dibujables. La existencia del archivo o un JSON sintácticamente correcto no acreditan preparación.
- La raíz llama a `prepararOffline` al entrar y al cambiar la conectividad. Con internet y sin copia válida, se consulta y persiste antes de declarar el mapa listo. Fallar en guardar tampoco completa el paso.
- El modal es obligatorio, sin omitir ni descartar; ante fallo muestra reintento. Sin internet se permite el mapa incluido; al reconectar vuelve la preparación pendiente. Una descarga válida persiste y evita consultas automáticas repetidas tras reiniciar.
- La interfaz del mapa solo ofrece **Actualizar** cuando hay copia lista, no descarga inicial opcional ni borrado. La actualización consulta datos frescos y reemplaza la copia mediante temporal/movimiento atómico, preservando la anterior ante fallo.
- La preparación pertenece a la app, no a la visita al mapa. Un mutex cubre la preparación completa: la reconexión durante un guardado cancelado espera al `finally` anterior y revalida el archivo, evitando dejar atascado el bloqueo obligatorio; hay un test controlado para esa carrera. No es un servicio garantizado si Android mata el proceso. La cancelación libera estados; la operación de red tiene límite total de 55 s, no un SLA de todo el flujo.

### Capa 3: presentación y AR

- Inicio orientado a ubicación/refugio, mapa, radar, catálogo, información de fuentes y cámara; temas Auto, Claro y Oscuro AMOLED. `AboutScreen` está reescrito para orientación, fuentes y preparación offline obligatoria, sin la explicación residual del modelo de agua.
- Mapa con marcador real incluso fuera del extracto, precisión y avisos de antigüedad. **◎** sigue GPS, **C** muestra Carmen; paneo con un dedo suspende seguimiento y pinza con dos dedos aplica zoom sin paneo incidental.
- AR: mirar al horizonte y mantener rumbo/cámara estables al menos 1,2 s dentro de 3° para calibrar; apuntar la mira al piso y confirmar **Fijar suelo**.
- Geometría ligera de escala fija: flechas y cotas celestes relativas al anclaje. Sin volumen/superficie de agua, ajuste de tirante ni letreros 3D gigantes.
- HUD desplazable de alto contraste con nombre completo, distancia en línea recta, rumbo, giro y estado de tracking. **Reubicar suelo** y **Recalibrar rumbo** son acciones distintas.
- Se oculta la geometría al perder tracking de cámara/ancla o ante error. Una sesión nueva reinicia ancla y norte. Equipos sin ARCore o sin permiso de cámara conservan las vistas 2D.

## 5. Fuentes, costos y privacidad

**© OpenStreetMap contributors · ODbL.** La consulta HTTPS a Overpass usa una caja fija de Carmen, no envía el GPS del usuario ni imágenes de cámara. El servidor sí recibe IP/conexión. La descarga obligatoria puede consumir datos móviles y almacenamiento; el aviso no ofrece omitirla mientras se detecta internet y falta una copia válida.

La integración pública no configura clave de pago ni facturación por consulta, pero no es ilimitada ni garantizada. Overpass público tiene cuotas y restricciones para uso masivo: antes de producción se necesitan decisiones de caché/distribución propia, alojamiento o proveedor, con posibles costos. La cartografía no actualiza sedes ni datos oficiales.

Referencias: [licencia OSM/ODbL](https://www.openstreetmap.org/copyright), [política Overpass](https://dev.overpass-api.de/overpass-doc/en/preface/commons.html). Revisarlas antes de publicar; no se ha cotizado infraestructura de producción.

## 6. Evidencia y pendientes

El registro anterior informa pruebas JVM/build debug exitosos e instalación/arranque básico en M2007J20CG con ARCore. El dump mostró SystemUI/pantalla bloqueada: **no se interactuó con mapa/AR ni se hicieron pruebas físicas**. Es evidencia histórica anterior a la retirada del agua y a los cambios de GPS/preparación offline, no validación actual.

**Validación ejecutada por el agente:** el comando final `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug --offline --console=plain`, con el JBR de Android Studio, terminó en **`BUILD SUCCESSFUL`: 117 pruebas, 0 fallos, 0 errores y 0 omitidas**. Incluye casos de alineación/geometría AR, fix utilizable, proyección/gestos del mapa, preparación/cancelación y validación cartográfica. Resultado confirmado de Lint: **0 errores, 9 avisos y 3 sugerencias**. Desglose y comando exacto en [VALIDACION.md](docs/VALIDACION.md).

El agente instaló un debug de esta revisión **antes de los últimos ajustes** y lo lanzó mediante `am start` con éxito en el teléfono conectado. UIAutomator agotó 20 s al obtener el dump y no permitió interacción. Posteriormente, **el APK de la compilación final se reinstaló con éxito mediante `adb install -r`**. No se verificaron la apertura de ese APK final ni el funcionamiento físico de GPS/AR. No confundir el timeout de este intento con el registro histórico de pantalla bloqueada.

Release, tamaños y consumos actuales siguen pendientes de medir. La variante release usa firma debug y no es una publicación operativa preparada.

Antes de cualquier uso real deben completarse [las pruebas manuales](docs/VALIDACION.md), validar el catálogo con Protección Civil, medir escala/rumbo AR, seguimiento GPS, accesibilidad y consumos, y resolver distribución cartográfica y firma de producción. Las historias anteriores son criterios de evaluación, no capacidades certificadas.
