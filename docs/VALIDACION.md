# Validación de la revisión actual

Este registro se inicia al centralizar la documentación y añadir el sitio Vercel y el asistente opcional por voz. **No se compiló Android ni se ejecutaron pruebas en esta revisión**, por lo que el código Android reciente no debe considerarse validado.

## Comprobaciones realizadas en esta revisión

| Área | Resultado |
|---|---|
| Centralización de Markdown en `docs/` | Revisada estáticamente |
| Enlaces relativos internos y referencias antiguas | Revisados con búsqueda estática |
| Sitio web separado del proyecto Gradle | Estructura estática revisada |
| Descarga dinámica | Implementación consulta GitHub Releases; sin prueba de navegador |
| App Android/asistente/voz/AR/GPS | No compilada ni ejecutada en esta revisión |
| APK o release publicado con los cambios recientes | No generado |

## Antes de publicar el sitio

- Configurar Vercel con `website/` como **Root Directory**, framework **Other**, sin comando de build y `.` como output.
- Revisar en navegador escritorio/móvil y comprobar la consola.
- Confirmar que GitHub Releases tiene una versión pública y adjuntar un APK `.apk`.
- Probar tanto la descarga de APK como el estado sin releases y el fallback ante error de la API.
- Publicar un APK firmado para distribución con una clave de release persistente; no usar la firma debug para actualizaciones públicas.
- No publicar el APK de pruebas: incluye la clave de OpenRouter. Nunca subir `local.properties`.

## Antes de validar la app

- Compilar y ejecutar las pruebas/lint deliberadamente cuando la persona mantenedora lo autorice.
- Instalar el APK resultante y registrar versión, hash, dispositivo y firma.
- Probar el flujo completo offline (asset del mapa, refugios, GPS y ruta manual) y el asistente online (permisos de micrófono, reconocimiento `es-MX`, OpenRouter con clave integrada, catálogo gratuito dinámico, router `openrouter/free`, límite de salida de 512 tokens, respuesta vacía/límite de tokens, manejo de cuota/error y voz TTS).
- En AR probar orientación vertical y horizontal, calibración, tracking, pérdida/recuperación, flecha contra ruta calculada y fallback 2D.
- Confirmar que una compilación sin `OPENROUTER_API_KEY` no afecta al mapa/rutas y que el permiso de micrófono solo se pide al activar voz.
- Verificar políticas actuales de OpenRouter, uso gratuito y cuotas; no enviar datos personales.
- Validar catálogo, cartografía, accesibilidad y cualquier uso potencial con Protección Civil. CarmenAR sigue siendo un prototipo y no está validado para evacuación.

## Evidencia histórica

Los informes previos, su recuento de pruebas y procedimientos de una arquitectura antigua se conservan en [HISTORIAL_VALIDACION.md](HISTORIAL_VALIDACION.md). No son resultados de la implementación actual.
