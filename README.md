# CarmenAR

Prototipo Android de orientación peatonal hacia refugios de referencia en Ciudad del Carmen. Mapa y rutas locales precargadas; el asistente Gemma es opcional y requiere internet.

> **No es una herramienta de evacuación validada.** No detecta inundaciones, cierres u obstáculos, ni confirma que los refugios estén abiertos. Sigue las indicaciones de Protección Civil.

## Documentación

La documentación del proyecto está centralizada en [`docs/`](docs/):

- [Arquitectura técnica](docs/ARQUITECTURA.md): capas, datos, navegación, GPS, AR, IA, privacidad y stack.
- [Guion para presentación técnica](docs/PRESENTACION_TECNICA.md): diapositivas, diagramas, fragmentos de código y propuesta de demostración.
- [Guía de uso](docs/USO.md): recorrido, permisos, vistas, AR y asistente opcional.
- [Contexto del proyecto](docs/PROYECTO.md): motivación académica y criterios futuros.
- [Sitio web y releases](docs/WEB.md): despliegue estático en Vercel y descarga desde GitHub Releases.
- [Validación actual](docs/VALIDACION.md): comprobaciones de esta revisión y pendientes antes de publicar.
- [Historial de validación](docs/HISTORIAL_VALIDACION.md): registros de una arquitectura anterior, conservados como antecedente.

## Estructura

```text
app/       Aplicación Android nativa y assets offline
docs/      Toda la documentación del proyecto
website/   Sitio estático independiente de Gradle
tools/     Utilidades de desarrollo para preparar el extracto cartográfico
```

El sitio se despliega en Vercel con `website/` como **Root Directory**. Consulta [docs/WEB.md](docs/WEB.md).
