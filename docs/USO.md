# Guía de uso de CarmenAR

## Alcance

CarmenAR permite consultar refugios de referencia y calcular una ruta peatonal aproximada **solo dentro de la cobertura cartográfica de Ciudad del Carmen**. El mapa, la red de calles y los refugios vienen incluidos. El uso básico no necesita internet.

> Prototipo no validado para evacuaciones. No detecta inundaciones, cierres, obstáculos ni si un refugio está abierto. Sigue las indicaciones de Protección Civil.

## Primer recorrido

1. Abre **Mapa y mi posición**. No hace falta descargar o preparar mapas.
2. Concede permiso de ubicación si quieres mostrar tu posición real. Para guía en vivo se requiere permiso preciso y una lectura reciente con precisión suficiente.
3. Toca un refugio del mapa para elegir el destino. La selección automática inicial se basa en distancia en línea recta, no en la distancia de ruta.
4. Consulta la línea de ruta y abre **Pasos** para leer giros, nombres disponibles y distancias por tramo.
5. Desde **Pasos**, usa **Guiar en AR**. La guía por calles comparte el refugio seleccionado con mapa y radar. La ruta puede ser una vista previa si GPS aún no permite seguirla en vivo.

## Modos de ubicación

- **GPS · Conectado** significa que hay una lectura utilizable; no indica conexión a internet.
- **Buscando GPS** significa que la app espera una primera lectura.
- **GPS · Sin conexión** indica que actualmente no hay una ubicación utilizable.
- Una posición elegida manualmente en el mapa sirve para consultar una ruta, pero no se actualiza al caminar.
- Si tienes posición, pero no giros en vivo, revisa precisión y antigüedad, pulsa **Actualizar GPS** o concede ubicación precisa.
- La aplicación conserva la ubicación real fuera de Carmen, pero no amplía la cobertura ni inventa refugios para otras ciudades.

## Pantallas

| Pantalla | Uso |
|---|---|
| Inicio | Estado GPS, referencia de refugio, accesos a mapa, cámara, brújula y catálogo. |
| Mapa | Calles, costa, agua cartográfica, posición, refugios y ruta. Puedes consultar con punto manual. |
| Pasos / radar | Instrucción actual, distancia por calles y orientación. Las distancias radiales del radar son referencias rectas. |
| AR | Cámara con flecha 3D al siguiente tramo. Requiere dispositivo compatible, cámara, tracking ARCore y brújula calibrable. |
| Refugios | Catálogo estático de sedes de referencia; no confirma operación actual. |
| Acerca de | Procedencia de datos, licencias y limitaciones. |

## Realidad aumentada

1. Concede permiso de cámara y abre AR en un lugar seguro, con buena luz.
2. Mantén el teléfono relativamente quieto para que se estabilicen tracking y brújula. La calibración pide apuntar hacia delante; no es necesario detectar ni fijar un plano de suelo.
3. Si la flecha se desvía, usa **Recalibrar rumbo**. Si ARCore pierde tracking, detente y mueve lentamente la cámara hacia una zona con detalles.
4. La flecha representa el rumbo del siguiente tramo de la ruta, no el rumbo directo al refugio. El texto de pasos sigue disponible en 2D.
5. Con **🗺 Mapa** (en el panel inferior) se despliega un minimapa offline con tu ubicación (GPS o punto elegido), la ruta por calles y el refugio. Tócalo para ampliarlo o reducirlo. Sin ruta por calles muestra una línea discontinua en línea recta.
6. No camines mirando solo la pantalla. La ruta no conoce condiciones actuales de la calle.

Servicios de Google Play para RA deben estar instalados y ser compatibles. CarmenAR no los descarga. Sin ARCore se puede seguir usando el mapa y la brújula.

## Asistente opcional

1. En la parte inferior de Inicio, activa **Asistente de ruta (OpenRouter)**.
2. Abre AR y toca el botón de micrófono. En esta fase de pruebas la clave de OpenRouter ya viene integrada en el APK (se toma de `OPENROUTER_API_KEY` en `local.properties` al compilar).
3. Elige el modelo. OpenRouter ofrece `openrouter/free` (elige un modelo gratuito disponible automáticamente) o carga su lista actual de modelos chat gratis y permite elegir uno.
4. Toca **Hablar** y concede el permiso de micrófono cuando Android lo pida, o escribe la pregunta. Se solicita reconocimiento `es-MX`.
5. El modelo recibe la pregunta y el contexto textual de ruta mostrado, no las coordenadas GPS ni audio de cámara. La respuesta puede leerse con una voz española instalada, priorizando locales de México/Latinoamérica.

El asistente requiere internet y no es necesario para el mapa o el cálculo de ruta. El reconocimiento del sistema puede usar el proveedor de voz configurado en Android. No escribas o dictes datos personales; OpenRouter y los proveedores de modelos aplican políticas de tratamiento distintas. Las cuotas gratuitas pueden limitarse o cambiar. La clave integrada en el APK puede extraerse: no subas `local.properties` a GitHub ni compartas el APK fuera del grupo de pruebas. Revoca cualquier clave que se haya expuesto.

## Licencias y avisos

La cartografía incluye atribución **© OpenStreetMap contributors**, bajo [ODbL 1.0](https://www.openstreetmap.org/copyright). Los datos de refugios son estáticos. La ruta puede terminar en la vía cercana y no en la entrada; confirma el acceso y la situación en el lugar.
