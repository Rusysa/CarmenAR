# Validación de CarmenAR

## Estado y alcance

Protocolo actualizado el **23 de noviembre de 2026** mediante lectura del código de trabajo y la evidencia de ejecución comunicada para esta actualización, sin modificar fuentes. Se distinguen los resultados observados/reportados de los resultados esperados de casos aún no ejecutados.

**Evidencia real reportada:** pruebas JVM y build debug offline exitosos; el **agente** instaló el APK debug en un **M2007J20CG** con ARCore instalado, lanzó `MainActivity` y observó el proceso vivo sin cierre en los logs propios durante la observación. El dump de UI mostró **SystemUI/pantalla de bloqueo**: no se logró interactuar con mapa ni AR y no se realizaron pruebas físicas. Es evidencia de instalación y arranque básico, **no de funcionamiento de mapa/AR ni de validación de campo**. No usar este prototipo para una evacuación real.

| Comprobación de esta revisión | Resultado |
|---|---|
| Contraste de documentación con fuentes | Realizado mediante lectura de AR, sensores, mapa/estado/repositorios, tema, configuración y pruebas |
| Pruebas JVM offline y compilación debug | `:app:testDebugUnitTest :app:assembleDebug --offline --console=plain`: `BUILD SUCCESSFUL`, 75 pruebas sin fallos ni errores, con `JAVA_HOME` apuntando al JBR de Android Studio |
| Android Lint debug | `:app:lintDebug`: 0 errores, 9 avisos y 3 sugerencias |
| Compilación release y tamaños actuales | Release no reportado; tamaños no medidos |
| Instalación debug | Agente: `adb install -r` del APK debug → `Success` en M2007J20CG, ARCore instalado |
| Arranque y observación del proceso | `am start` de `MainActivity` exitoso; proceso vivo y sin cierre observado en logs propios durante la observación |
| Interacción con mapa/AR | Bloqueada: dump de UI de SystemUI con pantalla bloqueada; no se interactuó con esas vistas |
| Permisos interactivos y pruebas físicas de hardware | Pendientes; instalación de ARCore no acredita una sesión AR funcional |
| Consulta a Overpass real y pruebas de campo | No realizadas en esta revisión |

Referencia funcional: [README.md](../README.md). El documento académico [CarmenAR.md](../CarmenAR.md) describe contexto y objetivos, no una certificación.

## 1. Preparación y registro

Para cada sesión registrar sin publicar coordenadas personales innecesarias:

- Fecha, persona que prueba, modelo de móvil, versión Android y ABI.
- Variante debug/release, versión de la app y revisión de código/APK usado; si hay cambios sin commit, anotarlo.
- Origen del APK, resultado de instalación y tamaño medido del archivo nuevo.
- Compatibilidad ARCore y versión de Servicios de Google Play para RA.
- Permisos de cámara y ubicación (precisa/aproximada/denegada), proveedores habilitados y ahorro de energía.
- Wi-Fi/datos/sin red, presencia de portal cautivo y estado de la copia descargada del mapa.
- Lugar de prueba seguro, interior/exterior, iluminación, textura del piso e interferencias magnéticas.
- Caso, pasos, resultado observado, duración y evidencia (captura, vídeo o log sin datos sensibles).

Usar los estados **Pendiente / Pasa / Falla / Bloqueado / No aplica**. No marcar «Pasa» solo porque la pantalla abre o porque una prueba JVM pasa. Evitar carreteras, agua real, escaleras y caminar mirando únicamente la cámara.

## 2. Pruebas automatizadas JVM sin conexión

### Requisitos

JDK 21, Android SDK 37 y distribución/dependencias Gradle ya descargadas. `--offline` impide resolver dependencias nuevas; **no convierte por sí solo una prueba de red en offline**. Las pruebas actuales de red inyectan conexiones/datos falsos y no necesitan llamar a Overpass. Si falta caché o SDK, preparar el entorno con conexión antes de repetir offline; no atribuirlo a un fallo de la aplicación.

Desde la raíz del proyecto, PowerShell (ajustar rutas reales y verificar versión del JDK):

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
java -version
.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon
```

Para repetir sin aceptar resultados únicamente `UP-TO-DATE`, añadir `--rerun-tasks`. Informes esperados tras ejecutar las pruebas: `app/build/reports/tests/testDebugUnitTest/index.html` y XML en `app/build/test-results/testDebugUnitTest/`. Un informe antiguo no acredita el código actual: registrar fecha y salida de la ejecución.

Pruebas dirigidas a los cambios actuales:

```powershell
.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon --tests "mx.unacar.carmenaar.domain.LocationFixPolicyTest" --tests "mx.unacar.carmenaar.domain.ArAlignmentTest"
.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon --tests "mx.unacar.carmenaar.data.OverpassClientTest" --tests "mx.unacar.carmenaar.data.OverpassCancellationTest" --tests "mx.unacar.carmenaar.data.MapRepositoryCancellationTest" --tests "mx.unacar.carmenaar.ui.MapaEstadoCancellationTest"
```

### Cobertura existente y límites

| Suite | Qué verifica con datos controlados |
|---|---|
| `GeoUtilsTest`, `RiskEngineTest`, `ShelterLocatorTest`, `CarmenCoverageTest` | Geodesia, clasificación/modelo demostrativo, selección de refugios y cobertura |
| `DatasetRepositoryTest` | Parseo del repositorio y validez del asset de refugios |
| `LocationFixPolicyTest` | Rechazo de muestras de más de 2 min, tiempos inválidos/duplicados/anteriores; mejora de precisión y aceptación de peor precisión con diferencia de al menos 10 s; reloj monotónico |
| `ArAlignmentTest` (8 casos) | Ejes de cámara, offset norte/cámara independiente del plano, giro circular, rechazo de calibración vertical, límite de 3 m, espera estable de 1,2 s, reinicio por movimiento/reset y cruce por norte |
| `MapProjectionTest` (4 casos) | Centrado del marcador GPS, posición real fuera de cobertura, paneo y proyección norte/este |
| `OverpassClientTest` | Conversión de calles/costa/agua y metadatos desde una respuesta simulada |
| `OverpassCancellationTest` | Desconexión tras éxito/error HTTP, cancelación y devolución de control aunque lectura/desconexión bloqueen; timeout total con plazo de prueba reducido; timeout externo sigue siendo cancelación |
| `MapRepositoryCancellationTest` | Propagación de cancelación, preservación del error/copia local, respaldo ante descarga corrupta y preservación de copia anterior ante fallo de escritura |
| `MapaEstadoCancellationTest` | Liberación de flags, cancelación sin mensaje de error, reentrada/reintento, actualización fresca persistida, preservación de datos tras fallo y bloqueo de operaciones duplicadas |

No cubren cámara real, permisos Android interactivos, callbacks reales de GPS/red, precisión del halo, renderizado/gestos Compose ni integración ARCore. Los casos de `ArAlignmentTest` comprueban matemática pura y estabilidad con muestras controladas, no rumbo ni escala medidos en el móvil.

La estabilidad de `ArHeadingCalibration` se comprueba en la suite actual: espera de 1,2 s, reinicio si cámara o brújula superan 3° respecto a la muestra inicial, cruce circular 359°/0° y reinicio explícito. No sustituye una prueba física con sensores ni una medición de deriva.

### Ejecución exitosa reportada

Comando ejecutado según la evidencia comunicada, usando el JBR de Android Studio:

```sh
JAVA_HOME='/c/Program Files/Android/Android Studio/jbr' ./gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --offline --console=plain
```

Resultado: **`BUILD SUCCESSFUL`, 75 pruebas sin fallos ni errores**, incluida la estabilidad AR, proyección del mapa y cuatro nuevos casos de selección de refugio. La revisión de selección automática ejecutó nuevamente el comando combinado tras cambiar mapa, radar, inicio y metodología; no repitió instalación ni pruebas físicas. La repetición final conservó las pruebas `UP-TO-DATE` y recompiló recursos/APK tras corregir los atributos de navegación incompatibles con API 26; su apariencia se gestiona con `WindowCompat`.

Lint terminó con **0 errores, 9 avisos y 3 sugerencias**. Permanecen avisos sobre versión de Compose (limitada por el SDK instalado), orientación fija, ABI de ChromeOS, reglas de copias de seguridad y recursos no usados. No se cambiaron dependencias ni orientación como parte de esta corrección. Informe: `app/build/reports/lint-results-debug.html`.

El APK debug final se reinstaló con `adb install -r`: **Success**. Esa reinstalación no añade validación física a la observación de arranque anterior.

## 3. Compilación e instalación en móvil — evidencia y reproducción

### Evidencia reportada de instalación y arranque

- Equipo: **M2007J20CG**, con **ARCore instalado**; versión Android y versión de ARCore no aportadas en este registro.
- Ejecutor de la instalación: **agente**, no un intento futuro del usuario.
- APK: debug, `app/build/outputs/apk/debug/app-debug.apk`; instalación mediante `adb install -r` con resultado **`Success`**.
- Lanzamiento de `MainActivity` mediante `am start`: **éxito reportado**. Proceso vivo, sin cierre observado en los logs propios durante la observación; no es una garantía de estabilidad prolongada ni de ausencia de todo error.
- El dump de UI correspondía a **SystemUI con la pantalla bloqueada**. **No se logró interactuar con mapa ni AR; no hubo pruebas físicas**, calibración, colocación de suelo ni verificación de la tapa de agua en el móvil.
- Build/instalación/arranque quedan acreditados por la evidencia comunicada; las secciones manuales siguientes siguen pendientes. No se aportó una medición de tamaño ni un build release.

### Pasos para reproducir y continuar

1. Preparar JDK/SDK y ejecutar `:app:assembleDebug` o `:app:assembleRelease` como indica el README. Usar `--offline` solo si están disponibles las dependencias.
2. Identificar el APK nuevo: `app/build/outputs/apk/debug/app-debug.apk` o `app/build/outputs/apk/release/app-release.apk`. Confirmar fecha para no instalar un artefacto histórico.
3. Instalar por el mecanismo habitual del móvil, autorizando ese origen solo si se conoce el APK. Con Android Platform Tools y depuración USB autorizada se puede usar:

   ```powershell
   adb devices
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

4. Registrar instalación/apertura y cualquier error. Debug usa `mx.unacar.carmenaar.debug`; release, `mx.unacar.carmenaar`. Release solo incluye ARM64 y usa firma debug del entorno: no es una firma de producción. No desinstalar ni borrar datos personales automáticamente para resolver incompatibilidades de firma; decidirlo conscientemente.
5. Preparar ARCore con internet antes del caso offline: compatibilidad, instalación/actualización de Servicios de Google Play para RA y primera apertura con permiso de cámara. Si no es compatible, registrar AR como bloqueado/no aplicable y probar el respaldo 2D.

Los tamaños anteriores (33.20 MB debug / 11.24 MB release ARM64) son **históricos no revalidados**. Medir el APK instalado/recién generado antes de afirmar que se cumple el objetivo menor a 15 MB; tamaño de APK y espacio de instalación no son la misma medida.

## 4. Mapa y conectividad — todos los casos pendientes

### M-01. Online-first sin descarga previa

1. En una instalación de pruebas sin copia guardada (o después de usar **Borrar**), disponer de internet y abrir el mapa desde inicio.
2. Observar el extracto local mientras aparece **conectando** y luego el resultado de Overpass.
3. Si la red responde válidamente, debe cambiar a **en línea**. Verificar calles/costa/agua, marcadores, zoom, paneo, selección y ficha de refugio, además de atribución OSM/ODbL.
4. Sin pulsar Descargar, comprobar que sigue ofreciéndose **Descargar**, no Actualizar: consultar en línea no persiste automáticamente.

Esperado: se usan datos en línea cuando están disponibles, sin bloquear la consulta del respaldo local. Descargar cartografía no modifica tirantes, escenarios ni estado de los refugios.

### M-02. Descargar, cerrar y abrir offline

1. Con red operativa y la consulta terminada, pulsar **Descargar**; esperar confirmación de mapa guardado.
2. Cerrar la app, desactivar Wi-Fi y datos y volver a abrirla. No basta con salir de la pantalla: el mapa en línea puede seguir en memoria.
3. Abrir el mapa y comprobar el respaldo **offline · descargado**; el intento de consulta puede mostrar **conectando** transitoriamente antes de fallar.
4. Probar zoom, paneo, fichas, escenarios, radar y refugios sin conexión. GPS y AR se prueban por separado: no dependen solo de los datos cartográficos.

Esperado: se conserva la copia descargada; un fallo de red no la borra. Registrar tiempo hasta abandonar conectando. El mensaje genérico «mapa incluido» del panel de conectividad no basta para identificar la fuente; contrastar con el estado de origen y la descarga guardada.

### M-03. Actualizar siempre consulta y guarda

1. Recuperar red; si una consulta sigue activa, esperar su fin o salir y volver.
2. Con copia guardada, pulsar **Actualizar**. Debe solicitar datos frescos y guardar el resultado, aunque ya hubiese un mapa en línea en memoria.
3. Cerrar y abrir offline para verificar la persistencia. Registrar mensajes; si OSM no cambió, un dibujo idéntico no demuestra que no hubo consulta (las suites con versiones falsas sí prueban ese flujo).
4. Repetir interrumpiendo la red durante la actualización.

Esperado: éxito confirma guardado; ante fallo se preservan mapa válido y copia anterior, se muestra el error y los botones vuelven a quedar disponibles cuando corresponde. No se promete actualización periódica automática.

### M-04. Borrar la copia, no los datos incluidos

1. Con descarga presente y sin operación activa, pulsar **Borrar**.
2. Verificar que deja de ofrecerse Borrar y vuelve **Descargar** (puede estar deshabilitado sin red).
3. Si se veía el origen descargado, debe recargar el incluido; si se veía el origen en línea, ese mapa puede seguir en memoria.
4. Cerrar y abrir offline: comprobar **offline · incluido**, con refugios y escenarios intactos.

Esperado: solo se elimina `mapa_carmen_descargado.json`; no se eliminan assets. No confundir este botón con «Borrar datos» de Android, que también elimina preferencias.

### M-05. Sin internet, red sin salida y timeout

1. Probar sin Wi-Fi/datos y después con una red de prueba sin salida a internet o con portal cautivo. La capacidad Android `INTERNET` puede existir sin conectividad real.
2. Abrir el mapa o pulsar **Reintentar** cuando se ofrezca. Cronometrar consulta y registrar mensaje.
3. Un fallo DNS/HTTP inmediato puede terminar antes: para comprobar el timeout hace falta una conexión que realmente quede pendiente, no solo modo avión.
4. Si se dispone de una red de laboratorio controlada, reproducir conexión/lectura que no responde. No cambiar fuentes ni saturar Overpass para provocar errores.

Esperado: error accionable y conservación del mapa válido. Límites configurados: conexión 10 s, lectura 45 s y **total de red 55 s**, además de timeout Overpass de 40 s. La conversión, guardado y renderizado no forman parte de una garantía total de 55 s de pantalla. DNS/lectura/desconexión pueden tardar en terminar internamente, pero no deberían retener el estado visual de consulta indefinidamente. La prueba JVM usa bloqueo simulado y un timeout corto para aislar esa propiedad.

HTTP 429/otros códigos, TLS y respuestas inválidas/incompletas tienen mensajes específicos. Si no se reproducen de forma controlada, anotarlos como **no probados manualmente**, no como aprobados por observar otro error. Recuperar red y usar Reintentar cuando aparezca; volver al mapa tras una consulta inicial fallida también debe permitir reintento.

### M-06. Salir y volver mientras conecta/descarga

1. Usar una conexión lenta/controlada y entrar al mapa.
2. Mientras indique **conectando**, volver a inicio con la flecha o Atrás; abrir otra pantalla y volver al mapa. Repetir varias veces.
3. Repetir saliendo durante **Descargando mapa…** o Actualizar.
4. Probar también volver después de una consulta exitosa, sin reiniciar el proceso.

Esperado: navegación responsiva; la cancelación no publica un error de red y los flags `consultando`/`descargando` se liberan en `finally`. Volver reintenta la consulta inicial que no logró éxito. Tras éxito previo, `MapaEstado` conserva el resultado y no consulta otra vez solo por reentrar. Si al cancelar ya había terminado el guardado, la descarga puede existir y debe reflejarse; no exigir su ausencia. El último mapa válido no debe perderse ni quedar permanentemente «conectando». Salir de la pantalla cancela sus operaciones; enviarla solo al fondo es un caso distinto, no se promete esa misma cancelación.

## 5. Ubicación GPS/red — todos los casos pendientes

### G-01. Permisos denegados y recuperación

1. En una instalación de pruebas, denegar ubicación al solicitarla; comprobar que inicio, mapa, escenarios, refugios y radar siguen disponibles con origen de colonia demostrativo.
2. En mapa, usar **Permitir GPS**. Probar permiso aproximado y luego preciso en los ajustes de la app; si Android ya no muestra el diálogo, habilitarlo desde esos ajustes.
3. Volver a la app sin reinstalar. Probar también revocación desde ajustes y vuelta (Android puede recrear el proceso).

Esperado: mensaje de permiso, ausencia de cierre inesperado y revalidación al volver. Sin permiso no se presenta el marcador retenido como una posición real autorizada. El permiso aproximado no garantiza GPS preciso; red debe intentarse de forma independiente cuando esté disponible.

### G-02. Nuevos fixes, seguimiento y halo

1. En exterior seguro, habilitar ubicación y permiso. Esperar un fix reciente y anotar precisión mostrada, no solo presencia de punto.
2. Moverse unos metros con seguridad, observar actualización y halo; probar con Wi-Fi/datos y después sin ellos manteniendo GPS habilitado.
3. Arrastrar para desactivar seguimiento; pulsar **◎** para recentrar y reactivarlo. Probar **C** para volver a Carmen.

Esperado: la posición procede de GPS o red, no de Overpass. El halo expresa la precisión reportada, no seguridad ni un límite exacto de error. No exigir precisión métrica ni actualización estricta cada 2/5 s: esos son intervalos solicitados a Android. El GPS offline puede tardar y la ubicación por red no se garantiza sin conexión.

La política pura acepta muestras nuevas de precisión igual/mejor; acepta una peor cuando es al menos 10 s posterior a la última aceptada, y rechaza tiempos repetidos/anteriores. No se demuestra esa regla solo caminando: depende de las muestras reales; su comprobación determinista está en `LocationFixPolicyTest`.

### G-03. Caducidad superior a 2 minutos y proveedores apagados

1. Obtener un fix y registrar la hora de observación.
2. Manteniendo la app visible y permisos concedidos, impedir nuevas muestras en un entorno de prueba; comprobar el aviso después de **más de 120 s** sin fix aceptado.
3. Probar aparte **Ajustes GPS**: apagar todos los proveedores y volver. Puede predominar el aviso «Activa la ubicación» en lugar del de caducidad.
4. Reactivar ubicación, volver y esperar una muestra nueva.

Esperado: no se acepta una caché de más de 2 min como nueva. El fix retenido puede seguir dibujado, con mensaje de desactualización/proveedores apagados, pero refugios/rumbo pasan al origen de colonia demostrativo. El aviso de caducidad requiere que no lleguen muestras nuevas: si red sigue actualizando, no forzar una conclusión falsa. Si no es reproducible con el dispositivo disponible, registrarlo como pendiente y mantener la evidencia JVM separada.

### G-04. Segundo plano y vuelta

1. Obtener ubicación, enviar la app al fondo o bloquear pantalla durante más de 2 min y volver.
2. Repetir cambiando permisos/proveedores en ajustes.

Esperado: suscripciones de ubicación detenidas fuera de `STARTED` y reanudadas al volver visible, con permisos/proveedores/edad revalidados. No hay seguimiento en segundo plano. Verificar la suspensión real con herramientas/logs del sistema si se necesita evidencia: no basta con que un marcador deje de moverse. Una posición nueva puede llegar inmediatamente y evitar que se alcance a ver el aviso antiguo.

### G-05. Posición real fuera de Carmen

1. Si el móvil de prueba está fuera de la caja del mapa, conceder ubicación y esperar fix. En emulador puede usarse una ubicación de prueba fuera de la ciudad para comprobar la UI, pero no acredita GPS real ni AR.
2. Verificar el aviso **«GPS fuera del mapa de Carmen. Pulsa C para ver la ciudad.»** y el marcador en la posición recibida, aunque el fondo local no contenga calles allí.
3. Pulsar **C**: debe verse Carmen sin seguimiento. Pulsar **◎**: debe volver al marcador y seguirlo.
4. Distinguir fuera de caja cartográfica de fuera de cobertura de cálculos: esta última es un radio de **80 km** alrededor de 18.6511, -91.8034.

Esperado: el marcador no se traslada artificialmente a Carmen. Más allá de la cobertura de cálculos, distancias/rumbo/refugio se calculan desde la colonia y se identifican como demo; no se dibuja como real una línea al refugio desde la ubicación lejana. Elegir colonia no cambia la posición GPS.

### G-06. Selección automática y consulta manual — pendiente en dispositivo

1. Con permisos y ubicación activa dentro de la cobertura, abrir Inicio y esperar una posición válida. Debe aparecer **Más cercano a tu ubicación** con **Selección automática**, no una referencia demo.
2. Abrir mapa/radar sin tocar marcadores. El refugio seleccionado debe coincidir con el primero del listado ordenado por distancia desde GPS/red.
3. En un recorrido seguro o con posiciones controladas de emulador, desplazarse cerca de otro refugio registrado. Al aceptarse la nueva muestra, debe actualizarse el refugio seleccionado sin pulsar botones. El emulador prueba el flujo, no precisión de hardware.
4. Tocar otro marcador/fila: debe mostrarse **Consulta manual**, conservando esa consulta aunque cambien las distancias. Pulsar **Automático**: vuelve a seleccionarse el más cercano al fix vigente, no el elegido al abrir la pantalla.
5. Elegir colonia manual en Inicio con GPS válido: cambia la simulación, no el origen GPS de las distancias. Denegar permisos o esperar caducidad: se identifica el respaldo demo, sin prometer cercanía real.
6. Repetir sin internet y con GPS activo. La selección entre los refugios locales no necesita Overpass; adquisición y precisión siguen dependiendo del dispositivo.

La suite `ShelterLocatorTest` contiene cuatro regresiones nuevas de esta selección con datos controlados: cambio de posición, consulta manual/retorno automático, selección retirada del catálogo y lista vacía. No comprueban permisos ni movimiento reales. La app elige entre las seis referencias de Carmen, por distancia en línea recta; no busca refugios nacionales ni confirma disponibilidad operativa.

### G-07. Procedencia, costos y privacidad visibles — pendiente en dispositivo

Abrir **Metodología y aviso** y revisar que explica selección GPS/red, cartografía OSM vía Overpass, atribución/ODbL, ausencia de tarifa/clave de pago en la integración pública actual, posibles costos de datos móviles y necesidad de otra infraestructura para uso masivo. Verificar que ya no dice que nunca consulta servidores. La consulta de mapa es una caja fija de Carmen: no incluye coordenadas GPS del usuario ni imágenes; el servidor sí conoce la IP. Políticas oficiales y detalles en el README.

## 6. AR en móvil — todos los casos pendientes

### A-01. Entrada, permisos y respaldo

1. Con internet para preparar servicios, abrir AR. Anotar comprobación de compatibilidad e instalación/actualización de Servicios de Google Play para RA si se solicita.
2. Denegar cámara y verificar el aviso y la alternativa **Usar brujula**. Volver a intentar concediendo permiso; si está bloqueado, hacerlo en ajustes de la app.
3. En móvil incompatible, comprobar aviso y acceso a mapa/brújula 2D; no marcar AR como aprobada.
4. Si falla la sesión en un equipo compatible, capturar el error mostrado, permisos, versión de servicios y si otra app usa la cámara.

Esperado: sin autorización no hay cámara AR; comprobación desconocida o incompatibilidad se informa y no impide las vistas 2D. Una comprobación de compatibilidad exitosa no prueba tracking ni escala.

### A-02. Calibración de rumbo y fijación explícita de suelo

1. En un lugar seguro, iluminado, con piso texturizado, sostener el móvil en vertical y mirar **al horizonte**, lejos de imanes/estructuras metálicas. Esperar tracking y rumbo; la calibración inicial requiere mantener cámara y brújula estables durante **al menos 1,2 s**, con una ventana de **3°** respecto a sus muestras iniciales.
2. Pulsar **Calibrar rumbo** mirando al horizonte y mantener quietud durante esa ventana. Comprobar que superar 3° en cámara o brújula reinicia la espera y que perder tracking/rumbo/orientación válida reinicia la ventana; mirar casi verticalmente al suelo/cielo impide calibrar. Esta comprobación física sigue pendiente; no queda probada por instalar el APK.
3. Inclinar la cámara para colocar la mira sobre el **piso, no una mesa**. Mover lentamente hasta detectar un plano y habilitar **Fijar suelo**; pulsarlo.
4. Comprobar que el anclaje no se colocó automáticamente al detectar un plano y que el volumen se apoya en la referencia elegida, desplazado hacia delante para poder verlo.
5. Girar lentamente unos 90° y 180° sin cambiar la ubicación de prueba: las señales deben conservar una dirección coherente en el mundo AR hacia el rumbo del refugio, no girar arbitrariamente con el plano detectado.
6. Contrastar rumbo con una referencia independiente razonable, registrar discrepancia y entorno. No afirmar precisión angular sin medirla.

Esperado: se relacionan rumbo cámara/brújula y ejes AR; el yaw arbitrario del plano no se trata como norte. ARCore detecta planos ascendentes, **no sabe distinguir semánticamente mesa y suelo**: si se fija una mesa por error, el nivel cero queda mal. La persona debe elegir el piso correcto. Si no hay sensor de rumbo o calibración, no aparecen las señales direccionales 3D; documentar esa limitación.

### A-03. Reubicar y recalibrar no son lo mismo

1. Con suelo fijado, pulsar **Reubicar**. Volver a apuntar al piso y confirmar **Fijar suelo** en otro punto.
2. Para corregir orientación, levantar la cámara hacia el horizonte y pulsar **Calibrar rumbo** de nuevo.
3. Salir con `✕`/Atrás y abrir AR otra vez; repetir la preparación de la sesión, sin suponer anclaje persistente. El callback de sesión nueva descarta ancla y norte anteriores, reinicia la calibración, solicita calibrar de nuevo y limpia el error de sesión.
4. Probar aparte reanudación de sesión: el callback limpia el error mostrado. Comprobar tracking y contenido real; borrar el mensaje no demuestra recuperación ni equivale a crear una sesión nueva.

Esperado: Reubicar cambia la colocación; Calibrar rumbo reinicia la ventana de estabilidad para ajustar orientación. No se deben confundir con corregir la ubicación GPS ni con recalibrar el modelo de inundación. Los callbacks de sesión se han contrastado por lectura, no validado físicamente.

### A-04. Tirante 0–3 m y señales flotantes

1. Con piso fijado, usar `−` hasta **0.00 m**: no debe generarse volumen ni superficie de agua. Pueden quedar huella, borde, regla y rótulos.
2. Usar `+` en pasos de **0.10 m**, observar 0.10, 0.50, 1.00 y **3.00 m**; no debe rebasar los extremos.
3. Comprobar regla cada **0.25 m** y rótulo de valor manual; **Restablecer al modelo** debe recuperar el escenario/colonia. Con tirante positivo, verificar visualmente que la tapa es horizontal y cubre el volumen: el `PlaneNode` corregido define tamaño en **XZ, Y de tamaño cero**, y posición a `altura + 0.004 m`. La normal por sí sola no cambia los vértices de la geometría. Esta corrección está leída en fuente, no comprobada en cámara.
4. Con dirección calibrada, observar las flechas a **1.15 m** y letrero de refugio a **1.55 m** sobre el plano, no pegados al piso. Distinguir ese letrero del rótulo de altura del agua.
5. Si es posible, usar una referencia física medida y registrar error de escala/deriva. Estas alturas son parámetros del código, no mediciones físicas ya confirmadas.

Esperado: visualización demostrativa, no medición real del agua. La flecha expresa dirección en línea recta, sin rutas viales, detección de obstáculos ni calles anegadas. En origen simulado debe identificarse como demo.

### A-05. Poca luz y pérdida/recuperación de tracking

1. Con sesión funcionando, reducir iluminación de forma segura o apuntar a una superficie con pocas referencias; repetir con movimientos más rápidos sin riesgo de golpear el móvil.
2. Registrar **AR · sin seguimiento** y mensajes: falta de luz, exceso de movimiento, pocas referencias, mal estado o cámara ocupada según lo que ARCore reporte. No todos los dispositivos producen todos los motivos.
3. Volver a buena luz/suelo texturizado y mover lentamente. Si no recupera, salir y abrir AR; cerrar otras apps de cámara cuando corresponda.

Esperado: no confundir geometría retenida con tracking correcto. Mostrar instrucciones útiles; registrar si el anclaje deriva o exige Reubicar/Calibrar rumbo después de recuperar. No dar por probado el error de sesión por observar solo pérdida de tracking: son estados distintos.

### A-06. AR online y offline

1. Completar primero A-01/A-02 con red y servicios AR preparados.
2. Salir de AR, desactivar Wi-Fi/datos, mantener ubicación habilitada si se desea GPS y abrir AR de nuevo.
3. Repetir fijación, calibración, ajustes y reubicación; revisar radar/mapa con respaldo local.
4. Registrar aparte cualquier fallo de comprobación/servicios AR. No prometer primera instalación ni primera sesión AR offline en un equipo sin preparar.

Esperado: la geometría, escenarios, refugios y sensores no necesitan datos de Overpass para renderizarse. Su disponibilidad sigue dependiendo de hardware, permisos, servicios AR y muestras de ubicación/brújula. Una prueba offline satisfactoria en un equipo no certifica todos los modelos.

## 7. Apariencia — pendiente

1. En inicio elegir **Claro**: fondo blanco y texto oscuro; recorrer mapa, radar, refugios y metodología, diálogos y botones.
2. Elegir **Oscuro** (modo AMOLED): fondo negro puro, superficies grises, texto claro y mapa adaptado, sin la antigua base azul ni degradados.
3. Elegir **Auto** y cambiar el tema del sistema; comprobar que lo sigue.
4. Cerrar y abrir la app para verificar la preferencia persistida. Revisar barras del sistema y legibilidad con luz exterior, fuentes grandes y pantalla pequeña.
5. Abrir AR en Claro y Oscuro: el HUD sobre cámara conserva fondos oscuros/translúcidos para legibilidad. Se mantienen acentos/colores de agua y riesgo, no es blanco y negro absoluto.

Esperado: opciones reales de UI **Auto / Claro / Oscuro**, esta última con fondo `#000000`; Claro `#FFFFFF`. No afirmar accesibilidad o legibilidad exterior validada hasta registrar resultados.

## 8. Plantilla de resultados y criterio de cierre

| Caso | Estado registrado | Resultado observado / evidencia | Equipo, fecha y notas |
|---|---|---|---|
| JVM offline y build debug | Pasa (reportado) | Comando combinado de la sección 2 → `BUILD SUCCESSFUL`, con JBR de Android Studio | Registro actualizado 2026-11-23; no extrapolar a cambios posteriores |
| Instalación debug | Pasa (reportado) | Agente: `adb install -r` → `Success` | M2007J20CG, ARCore instalado |
| Lanzamiento/proceso | Pasa, alcance básico (reportado) | `am start MainActivity` exitoso; proceso vivo, sin cierre observado en logs propios | No acredita interacción ni estabilidad prolongada |
| Interacción automatizada con mapa/AR | Bloqueado | Dump de UI de SystemUI/pantalla de bloqueo; no se interactuó | M2007J20CG; sin pruebas físicas |
| Estabilidad AR y proyección del mapa (JVM) | Pasa | 8 casos `ArAlignmentTest` y 4 `MapProjectionTest`, incluidos en las 75 pruebas aprobadas | Datos controlados, no hardware |
| Release y tamaños actuales | Pendiente | No se aportó build release ni medición | Cifras anteriores históricas |
| M-01 a M-06 | Pendiente | Registrar cada caso por separado al ejecutar | — |
| G-01 a G-07 | Pendiente | Registrar cada caso por separado al ejecutar | — |
| A-01 a A-06 | Pendiente | Registrar cada caso por separado al ejecutar | — |
| Apariencia | Pendiente | — | — |

Antes de declarar validada funcionalmente una versión de demostración: conservar la evidencia del build/APK instalado, repetir las suites tras los cambios posteriores (incluidas las nuevas pruebas de estabilidad), desbloquear el móvil y completar o justificar cada caso manual. Mantener fallos y casos no reproducidos explícitos; no extrapolar a otros teléfonos, rendimiento, autonomía o condiciones meteorológicas.

La aprobación de estas pruebas funcionales **no habilita uso operativo**: siguen pendientes validación oficial de refugios/capacidades/accesibilidad, modelo de riesgo y datos hidrometeorológicos oficiales, rutas transitables, firma de producción y pruebas de campo controladas. No se proporciona predicción exacta ni garantía de seguridad.
