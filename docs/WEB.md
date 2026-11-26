# Sitio web y distribución del APK

## Organización

`website/` contiene el sitio estático de CarmenAR, separado del proyecto Android: no tiene dependencias npm, `package.json` ni tareas Gradle.

## Despliegue en Vercel

1. Importar `Rusysa/CarmenAR` en Vercel.
2. Configurar **Root Directory** como `website`.
3. Elegir framework **Other**.
4. Dejar vacío **Build Command** y usar `.` como **Output Directory**.
5. Desplegar.

No se requieren variables de entorno ni cambios a Gradle/Android.

## Descarga desde GitHub Releases

`website/app.js` consulta la API pública `https://api.github.com/repos/Rusysa/CarmenAR/releases/latest`. Si hay un asset terminado en `.apk`, el botón principal enlaza a su URL. Si no hay release/APK o GitHub no responde, conserva el enlace estable:

`https://github.com/Rusysa/CarmenAR/releases/latest`

Para anunciar una descarga, publica un release público con el APK adjunto. Los builds de distribución deben firmarse siempre con la misma clave de release; la firma debug es solo para pruebas y no sirve para una cadena estable de actualizaciones.

## Prueba local

Abrir `website/index.html` permite revisar el diseño. Para probar la consulta a GitHub, servir `website/` por HTTP con cualquier servidor estático local.
