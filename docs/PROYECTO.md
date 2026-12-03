# CarmenAR: orientación móvil hacia refugios

## Contexto académico

**Proyecto:** Innovación Local para I+D, avance semanas 1 y 2.

**Subtítulo:** Prototipos Tecnológicos para el Desarrollo Sostenible y Urbano de Ciudad del Carmen.

**Docente:** Dra. Elvia Elvira Morales Turrubiates.

Este documento conserva el propósito académico: explorar si una guía móvil offline, mapa local y señal visual AR pueden ayudar a orientarse hacia sedes de referencia durante una contingencia. La idea es una hipótesis de diseño; no hay evidencia de que el prototipo reduzca tiempos de evacuación, errores o costos.

El proyecto original se relacionaba con prevención de inundaciones. El producto de software actual se limita a **orientación hacia refugios**: no muestra un volumen de agua, no mide el nivel del agua y no predice inundaciones. La motivación académica no debe confundirse con una función implementada.

## Problema y propuesta

Durante una contingencia, interpretar mapas o conservar conectividad puede ser difícil. CarmenAR intenta ofrecer:

- cartografía y red peatonal de Carmen precargadas;
- posicionamiento y rumbo del teléfono cuando los sensores están disponibles;
- selección de refugios estáticos de referencia;
- rutas y pasos calculados localmente;
- brújula, radar y una flecha 3D opcional;
- consultas básicas sin internet, con asistente de IA opcional que requiere red.

La aplicación no es servicio de emergencia, despacho ni fuente oficial de condiciones de tránsito. La presencia de una sede en el catálogo no demuestra que esté abierta, habilitada, accesible o segura.

## Usuarios y criterios de diseño

### Orientación comprensible

La persona necesita distinguir su ubicación real de una consulta manual o de referencias demostrativas. Inicio y mapa no deben presentar una colonia de respaldo como ubicación GPS.

### Continuidad local

El mapa, la red y refugios deben venir empaquetados para que la función básica abra sin una descarga inicial. Una conexión puede ser necesaria para funciones externas opcionales, como el asistente de OpenRouter, pero su fallo no debe bloquear la navegación local.

### Cámara y legibilidad

La flecha AR debe representar el tramo activo de la ruta y no tapar la cámara. Las indicaciones textuales, el mapa y el radar son alternativas si no hay ARCore, tracking o brújula fiable.

### Evaluación institucional

Antes de cualquier consideración operativa se deben validar catálogo, cobertura, accesibilidad, actualizaciones, seguridad, privacidad y legibilidad con las instituciones competentes, incluyendo Protección Civil.

## Criterios de evaluación futuros

- ¿La persona comprende cuándo la ubicación es GPS, manual, aproximada o desactualizada?
- ¿Puede seguir la instrucción y reconocer el giro correspondiente en la red cartográfica?
- ¿La flecha coincide con el rumbo del siguiente segmento al rotar el teléfono?
- ¿Puede usar mapa y ruta sin red, y entiende cuándo el asistente de IA sí necesita internet?
- ¿Las advertencias evitan presentar un refugio o calle como seguro sin verificación?
- ¿El catálogo y el grafo tienen información suficiente para el contexto de uso?

Estos son criterios para estudiar, no resultados demostrados. El protocolo, las evidencias históricas y las pruebas pendientes están en [VALIDACION.md](VALIDACION.md). La arquitectura implementada está documentada en [ARQUITECTURA.md](ARQUITECTURA.md), y el flujo de la persona usuaria en [USO.md](USO.md).
