# Guía de CarmenAR

CarmenAR muestra refugios de referencia y calcula recorridos peatonales **solo en Ciudad del Carmen**, con todos los datos incluidos en el APK. No recibe reportes de inundaciones, cierres ni confirmaciones de apertura. En una emergencia, sigue a Protección Civil.

## Primer uso

1. Abre **Mapa y mi posición**. El mapa y la red de calles ya vienen incluidos; no hay descargas ni preparación con internet.
2. Concede el permiso de ubicación precisa para recibir indicaciones durante el recorrido. Si solo quieres consultar, pulsa **Elegir mi punto** y toca el mapa; esa posición no cambia al caminar.
3. Selecciona un refugio en el mapa. La línea de color indica el recorrido calculado por las vías registradas y **Pasos** muestra los giros y la distancia por tramo.
4. Usa **Guiar en AR** desde **Pasos**, o abre la cámara desde Inicio. En un dispositivo compatible con ARCore, concede permiso de cámara y apunta hacia el horizonte con el teléfono quieto hasta calibrar. Mantén la atención en el entorno mientras caminas.

## Qué muestra cada pantalla

| Pantalla | Contenido |
|---|---|
| Inicio | Estado de ubicación, refugio más cercano en línea recta y acceso a las demás vistas. |
| Mapa de refugios | Calles, costa, posición, refugios y ruta. Los controles permiten acercar, volver a tu posición o centrar la ciudad. |
| Brújula y radar | Siguiente indicación de la ruta si está disponible. El radar inferior muestra posiciones relativas en línea recta, no trayectos por calles. |
| Realidad aumentada | Flecha 3D delante de la cámara, distancia e indicación de marcha. **Opciones** permite recalibrar y fijar o reubicar la regla relativa al suelo. La regla no indica altura de inundación. |
| Refugios | Fichas de las sedes del catálogo local. Coordenadas, capacidad y accesibilidad son referencias, no confirmaciones operativas. |
| Fuentes y aviso | Procedencia de los datos y limitaciones de uso. |

## Sin internet o sin GPS

En Inicio y Mapa, **GPS · Conectado** indica que hay una lectura de ubicación utilizable, aunque no tengas internet. **Buscando GPS** indica que se intenta obtener la primera lectura, y **GPS · Sin conexión**, que no hay una disponible. La precisión necesaria para mostrar giros en vivo se indica por separado.

- **Sin internet:** mapa, refugios y cálculo de rutas funcionan desde la primera apertura. Si no hay señal GPS, aún puedes consultar una ruta desde un punto elegido en la zona.
- **Si ves tu posición pero no puedes seguir la ruta en vivo:** pulsa **Actualizar GPS** para solicitar una lectura nueva, o **Permiso preciso** si Android solo comparte ubicación aproximada. En los permisos de CarmenAR, activa **Usar ubicación precisa**. La app conserva la última posición mientras espera y permite consultar la ruta como vista previa si la señal no basta para guiar. La guía en vivo necesita una lectura de hasta 30 segundos y un margen reportado de hasta 60 m. Por encima de 35 m se advierte que la posición es estimada; confirma la calle antes de seguir un giro.
- **Sin ARCore, cámara o calibración:** usa el mapa y la brújula. La cámara AR requiere que Servicios de Google Play para RA ya estén instalados y sean compatibles. CarmenAR no los descarga ni los actualiza.
- **Sin ruta:** puede que el origen esté fuera de Ciudad del Carmen o que no haya una conexión peatonal cercana entre ambos puntos. La app no reemplaza una ruta faltante por una línea recta.

La ruta puede terminar en la calle más próxima a la sede; confirma la entrada y las condiciones del camino en sitio. Los datos cartográficos proceden de **© OpenStreetMap contributors**, bajo [ODbL 1.0](https://www.openstreetmap.org/copyright). Para arquitectura, compilación y más detalles, consulta [README.md](README.md).
