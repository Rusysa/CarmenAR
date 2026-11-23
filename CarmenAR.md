# CarmenAR: Sistema Móvil de Realidad Aumentada para Prevención de Inundaciones y Evacuación

**Proyecto final:** Innovación Local para I+D, avance semanas 1 y 2
**Subtítulo:** Prototipos Tecnológicos para el Desarrollo Sostenible y Urbano de Ciudad del Carmen
**Docente:** Dra. Elvia Elvira Morales Turrubiates

> Nota de procedencia: este archivo es una conversión del PDF original. Solo se recibieron las páginas 1 y 2 de 3. El contenido de la página 3 (continuación de la sección 4, Arquitectura de Software, desde la Capa 3) no está incluido.

---

## 1. Ficha técnica del sistema

| Componente | Especificación |
|---|---|
| Nombre del proyecto | CarmenAR: aplicación nativa de realidad aumentada procedural para gestión de riesgos hidrometeorológicos y rutas a refugios temporales |
| Problemática local | Ciudad del Carmen es una isla al nivel del mar, vulnerable a huracanes, marejadas ciclónicas y frentes fríos ("nortes"). Durante contingencias, la población desconoce el tirante de agua esperado en su calle y pierde orientación hacia los refugios temporales cuando colapsan el suministro eléctrico y las telecomunicaciones. |
| Solución propuesta (MVP) | Aplicación móvil nativa para Android (`CarmenAR.apk`) que usa la cámara del dispositivo para proyectar en tiempo real sobre el entorno físico: (1) un plano volumétrico azul que indica la altura de inundación esperada en la zona y (2) señalética direccional flotante hacia el refugio temporal más cercano. Opera 100% sin conexión a internet. |
| Enfoque de desarrollo | Renderizado procedural por código (cero dependencias de modelos 3D externos). Objetivo: paquete instalable ligero (< 15 MB) y alto rendimiento en dispositivos móviles de gama media. |

### Stack tecnológico (gratuito / open source)

- **Lenguaje y SDK:** Kotlin + Android Studio
- **Motor AR:** Google ARCore + librería SceneView
- **Almacenamiento offline:** base de datos local en JSON embebido (`refugios_carmen.json`) y GPS/brújula del dispositivo
- **Control de versiones:** GitHub

---

## 2. Justificación e impacto social y urbano

A diferencia de las aplicaciones web tradicionales o los mapas estáticos, que requieren conexión de datos activa y capacidad de interpretación cartográfica bajo estrés, CarmenAR traduce datos técnicos de riesgo en referencias visuales inmediatas sobre el mundo real.

Al funcionar de manera completamente autónoma (offline-first) una vez instalada, resuelve la falla crítica de caída de redes celulares durante el impacto de ciclones tropicales en la isla. Apoya tanto a los habitantes de colonias vulnerables (Playón, Aviación, Centro, Renovación) como a las brigadas municipales de Protección Civil.

### Ventaja técnica del renderizado procedural

Al generar las mallas geométricas (nivel de agua, líneas de cota y flechas de evacuación) directamente mediante código en Kotlin sobre ARCore, se elimina la carga de archivos 3D pesados. Esto reduce el consumo de batería, la memoria RAM y el tiempo de arranque en situaciones de emergencia.

---

## 3. Historias de usuario (metodología ágil)

### HU-01: Habitante de zona vulnerable
Como habitante de una colonia con riesgo de inundación (ej. Col. Playón o Aviación), quiero apuntar la cámara de mi celular hacia la calle para visualizar una barrera virtual con la altura estimada del agua, para decidir a tiempo si debo evacuar o resguardar mis bienes.

### HU-02: Ciudadano en evacuación
Como persona que necesita trasladarse a un lugar seguro, quiero ver indicadores direccionales en realidad aumentada sobre el pavimento junto con la distancia al refugio más cercano, para no desorientarme en calles anegadas o sin señalización visible.

### HU-03: Usuario sin conectividad
Como usuario en medio de una contingencia donde fallan los datos móviles y la energía eléctrica, quiero que la aplicación opere de forma 100% offline con información precargada, para consultar rutas y niveles de riesgo sin depender de internet.

### HU-04: Personal de Protección Civil
Como elemento de Protección Civil municipal, quiero contar con una herramienta móvil gratuita, ligera y distribuible vía APK, para agilizar la evacuación preventiva y reducir costos operativos en rescates.

---

## 4. Arquitectura de software (diseño nativo offline)

El sistema sigue una arquitectura modular de tres capas, ejecutada localmente en el dispositivo Android. Esto elimina latencias de red y puntos únicos de fallo externos.

### Capa 1: Sensores y entrada de hardware (Android OS)
Captura del flujo de video en tiempo real (cámara), detección de planos horizontales (ARCore), orientación magnética (brújula/giroscopio) y coordenadas locales (GPS).

↓ *Procesamiento local en Kotlin*

### Capa 2: Lógica de negocio y datos embebidos (Core App)
- Consulta al repositorio local `refugios_carmen.json` (cotas de inundación por colonia y ubicación de refugios temporales).
- Cálculo de distancia y rumbo hacia el refugio más cercano.
- Parametrización de la altura del tirante de agua.

↓ *Generación procedural de geometría*

### Capa 3: Presentación y renderizado local (Android UI + SceneView)

- Interfaz nativa declarativa con Jetpack Compose y tema oscuro de emergencia.
- Pantallas: riesgo/escenarios, refugios cercanos, radar-brújula 2D, metodología y vista AR.
- Vista AR basada en `ARSceneView`, con detección de planos horizontales y anclaje en el entorno físico.
- Geometría procedural mediante `CubeNode`, `PlaneNode`, `TubeNode`, `TextNode` y `Node`; no se cargan modelos 3D externos.
- Renderizado del plano volumétrico azul, su superficie y línea de cota según el tirante estimado.
- Chevrones de evacuación y etiquetas flotantes orientadas hacia el refugio temporal más cercano.
- HUD de composición sobre la cámara con distancia, rumbo, nivel de alerta y ajuste visual del tirante.
- Modo alternativo 2D para equipos sin ARCore o sin permisos de cámara.

---

## Resumen para contexto rápido

- **Qué es:** app Android nativa de realidad aumentada, 100% offline, para visualizar la altura estimada de inundación y la dirección al refugio más cercano en Ciudad del Carmen.
- **Tecnología:** Kotlin, Android Studio, ARCore, SceneView, JSON local, GPS y brújula, GitHub.
- **Datos clave:** `refugios_carmen.json` (cotas por colonia y refugios).
- **Colonias objetivo:** Playón, Aviación, Centro, Renovación.
- **Usuarios:** habitantes de zonas vulnerables y personal de Protección Civil.
- **Restricciones de diseño:** APK < 15 MB, renderizado procedural sin modelos 3D externos, gama media.
