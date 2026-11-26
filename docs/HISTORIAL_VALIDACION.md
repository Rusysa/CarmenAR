# Historial de validación de CarmenAR

> **Advertencia de vigencia:** este archivo conserva reportes y procedimientos de una revisión anterior. Incluye casos obsoletos sobre descarga obligatoria del mapa, planos/suelo AR, cotas y pruebas de build que no deben leerse como descripción ni validación de la versión actual. Para el comportamiento actual consulta [ARQUITECTURA.md](ARQUITECTURA.md) y [USO.md](USO.md). Los resultados abajo son registros históricos, no afirmaciones sobre el árbol de trabajo actual.

## Estado y alcance histórico

Protocolo revisado el **24 de noviembre de 2026** mediante revisión de fuentes y registro de la validación ejecutada por el agente sobre los cambios de esta revisión. Alcance actual: orientación a refugios, GPS real, flechas AR pequeñas y cotas relativas al suelo, con preparación offline obligatoria al entrar con internet si falta una copia válida. **Ya no corresponde probar un volumen de agua, tirante 0–3 m, escenarios en Inicio ni borrado/descarga inicial opcional desde el mapa.**

La referencia previa es `46125ef`; el código de trabajo posterior sigue evolucionando. Registrar la revisión y el APK exactos de cada ejecución. No usar un informe antiguo como evidencia del código actual ni este prototipo para una evacuación real.

| Comprobación | Estado de esta revisión documental |
|---|---|
| Lectura de Inicio, AR/geometría, raíz, mapa/estado/repositorio y sensores | Realizada para actualizar estos documentos |
| Pruebas JVM y build debug finales | Agente: `BUILD SUCCESSFUL`; 117 pruebas, 0 fallos, 0 errores y 0 omitidas |
| Lint debug final | Confirmado: 0 errores, 9 avisos y 3 sugerencias/hints |
| Instalación y arranque de un debug de esta revisión | Agente: instalación y `am start` exitosos antes de los últimos ajustes; no corresponde al APK final |
| Interacción de ese intento | Bloqueada: timeout de 20 s al obtener dump con UIAutomator; sin validación de hardware/GPS ni AR |
| Reinstalación del APK final | `adb install -r` → `Success`; apertura e interacción física pendientes |
| Overpass real, GPS/cámara, escala, legibilidad y pruebas de campo | Pendientes |
| Release, tamaños y consumo actuales | No medidos en esta revisión |

### Evidencia histórica, no resultado actual

El registro documental anterior reportó `BUILD SUCCESSFUL` para pruebas JVM/build debug offline y ejecución de Lint. **No se trasladan sus recuentos como cobertura aprobada de estos cambios.** También reportó instalación debug mediante `adb install -r` → `Success` en **M2007J20CG**, con ARCore instalado, y lanzamiento de `MainActivity` con proceso vivo y sin cierre observado en logs propios durante la observación.

El dump de UI mostró **SystemUI/pantalla bloqueada**: no se interactuó con mapa ni AR y no hubo pruebas físicas. Acredita únicamente el build/instalación/arranque histórico reportado, no orientación funcional, permisos, escala o estabilidad actuales. Los tamaños previos de 33,20 MB debug y 11,24 MB release ARM64 son históricos; el objetivo < 15 MB debe medirse de nuevo.

Referencias: [README.md](../README.md), [arquitectura actual](ARQUITECTURA.md) y [contexto académico](PROYECTO.md).

## 1. Preparación y registro

Registrar en cada sesión:

- Fecha, persona, revisión de código y cambios sin commit; variante, versión, fecha/origen del APK y tamaño nuevo medido.
- Modelo de móvil, Android/API, ABI, versión de ARCore y compatibilidad.
- Cámara, ubicación precisa/aproximada/denegada, proveedores GPS/red y ahorro de energía.
- Wi-Fi/datos, validación de internet/portal cautivo y estado de la copia privada: ausente, válida o corrupta.
- Lugar seguro, interior/exterior, iluminación, textura del piso, tamaño de pantalla y escalas de fuente/interfaz.
- Caso, pasos, observado, duración y evidencia sin coordenadas personales innecesarias.

Estados: **Pendiente / Pasa / Falla / Bloqueado / No aplica**. Los casos funcionales manuales de las secciones 4–6 siguen **pendientes**; son resultados esperados, no observaciones. La instalación/arranque parcial y el bloqueo de interacción se registran por separado en la sección 3. Una prueba JVM o abrir una pantalla no equivale a aprobar hardware/interacción.

Usar un equipo o perfil de prueba para primer uso/archivo corrupto. No borrar datos de una instalación personal sin respaldo y decisión explícita. No caminar mirando solo la cámara ni probar cerca de tráfico, escaleras o agua real. Inyectar posiciones lejanas en un entorno de pruebas cuando desplazarse físicamente no sea viable; distinguir esa evidencia de GPS físico.

## 2. Automatización y build — ejecución actual

El agente ejecutó este comando **final**, con resultado **`BUILD SUCCESSFUL`**:

```sh
JAVA_HOME='/c/Program Files/Android/Android Studio/jbr' ./gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --offline --console=plain
```

**Resultado JVM: 117 pruebas, 0 fallos, 0 errores y 0 omitidas.** Resultado confirmado de Lint: **0 errores, 9 avisos y 3 sugerencias (`hints`)**. El build exitoso y las pruebas automatizadas no demuestran funcionamiento físico de GPS, cámara o AR.

Desglose parcial de suites de esta ejecución:

| Suite | Pruebas |
|---|---:|
| `ArAlignmentTest` | 9 |
| `ArSignLayoutTest` | 3 |
| `DeviceLocationTest` | 11 |
| `MapProjectionTest` | 12 |
| `MapaEstadoCancellationTest` | 11 |
| `OfflinePreparationTest` | 9 |
| `MapRepositoryValidationTest` | 8 |

El total de 117 incluye también el resto de suites de geodesia, refugios, repositorios y compatibilidad; la tabla es un desglose parcial, no otro total.

### Reproducción

Requisitos: JDK 21, SDK 37, Gradle y dependencias disponibles. `--offline` evita nuevas resoluciones de dependencias; los tests de red usan datos/conexiones simuladas, no Overpass real. Desde la raíz en PowerShell:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug --offline --no-daemon
```

Para repetir tareas y no basarse solo en `UP-TO-DATE`, añadir `--rerun-tasks`. Conservar salida, fecha e informes nuevos:

- `app/build/reports/tests/testDebugUnitTest/index.html`
- `app/build/test-results/testDebugUnitTest/`
- `app/build/reports/lint-results-debug.html`

Ejecuciones dirigidas al alcance actual:

```powershell
.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon --tests "mx.unacar.carmenaar.ui.OfflinePreparationTest" --tests "mx.unacar.carmenaar.ui.MapaEstadoCancellationTest"
.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon --tests "mx.unacar.carmenaar.sensors.DeviceLocationTest" --tests "mx.unacar.carmenaar.domain.LocationFixPolicyTest" --tests "mx.unacar.carmenaar.ui.MapProjectionTest"
.\gradlew.bat :app:testDebugUnitTest --offline --no-daemon --tests "mx.unacar.carmenaar.domain.ArAlignmentTest" --tests "mx.unacar.carmenaar.domain.ArSignLayoutTest"
```

### Cobertura automatizada y límites

| Suite/área | Qué comprueba con datos controlados |
|---|---|
| `OfflinePreparationTest` | Inicio local sin red; primera preparación persistida; copia válida sin consultas repetidas; copia corrupta; fallo/reintento; reconexión; preparación duplicada; reconexión durante guardado cancelado |
| `MapaEstadoCancellationTest` | Persistencia, fallos, cancelación, liberación de flags, reentrada y bloqueo de operaciones duplicadas |
| `MapRepositoryCancellationTest`, `OverpassCancellationTest` | Respaldo local, preservación de copia, escritura fallida, propagación de cancelación y límites de red |
| `OverpassClientTest`, `DatasetRepositoryTest` | Conversión/parseo de datos de prueba y assets |
| `MapRepositoryValidationTest` | Límites finitos en rangos geográficos válidos, mínimos menores que máximos, centro finito dentro de la caja, coordenadas válidas y calles dibujables; una copia corrupta no completa la preparación |
| `DeviceLocationTest`, `LocationFixPolicyTest` | Fix utilizable/caducado, permiso/proveedores, validez y antigüedad; orden monotónico y aceptación por precisión/tiempo |
| `MapProjectionTest` | Proyección/centrado real, posición fuera de cobertura, ranking/selección y separación paneo/pinza |
| `ArAlignmentTest`, `ArSignLayoutTest` | Matemática de alineación y estabilidad de calibración; geometría nominal pequeña y cotas relativas |
| Geodesia, refugios y cobertura | Distancia/rumbo, orden y selección del catálogo, límites geográficos |
| `RiskEngineTest` | Compatibilidad histórica del modelo conservado; no demuestra una función activa de agua en Inicio/AR |

La preparación completa está serializada por `preparacionMutex`. El caso controlado `reconexionEsperaFinallyDePreparacionCanceladaDuranteGuardado` retiene el guardado, cancela la preparación original e inicia la reconexión: exige esperar al `finally` anterior y revalidar el archivo, para no dejar atascado el bloqueo obligatorio. Es una regresión automatizada de concurrencia, no una prueba de reconexión física.

`MapRepository` no acepta como copia offline lista cualquier JSON existente: valida geometría básica y exige al menos una calle con un tramo entre puntos distintos. Esto no certifica exactitud geográfica, cobertura completa, actualidad de todas las entidades ni seguridad de las calles. `AboutScreen` ya explica orientación, fuentes y preparación obligatoria sin el modelo de agua residual; su legibilidad e interacción siguen pendientes en dispositivo.

Estas pruebas no verifican callbacks Android reales, permisos interactivos, `getCurrentLocation`, cobertura de radio, gestos Compose en pantalla, cámara, contraste, ARCore o escala física. La geometría de 25 cm en código no demuestra 25 cm medidos en el mundo.

## 3. APK final instalado — interacción física pendiente

**Intento realizado por el agente:** instalación debug y lanzamiento mediante `am start` con éxito en el teléfono conectado, usando un APK de esta revisión **anterior a los últimos ajustes**. El dump de UIAutomator agotó el tiempo de espera de **20 s** e impidió la interacción. No se validaron hardware, adquisición/seguimiento GPS, mapa interactivo ni AR. Este bloqueo es distinto de la evidencia histórica de SystemUI/pantalla bloqueada.

**Después de la compilación final, el agente reinstaló `app/build/outputs/apk/debug/app-debug.apk` mediante `adb install -r`, con resultado `Success`.** El teléfono conectado es M2007J20CG, Android API 31, con ARCore instalado. La apertura e interacción con ese APK final siguen pendientes; no atribuirle el arranque del intento anterior.

Pasos para reproducir la instalación y continuar las comprobaciones del APK final (generación e instalación ya realizadas):

1. Generar `:app:assembleDebug` y comprobar fecha/revisión de `app/build/outputs/apk/debug/app-debug.apk`.
2. Con Platform Tools y depuración USB autorizada:

   ```powershell
   adb devices
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

3. Desbloquear el móvil y abrir la app; registrar instalación, inicio, errores y logs. Si SystemUI impide interactuar, marcar **Bloqueado**, no aprobado.
4. Confirmar variante: debug `mx.unacar.carmenaar.debug`, release `mx.unacar.carmenaar`. Release solo ARM64 y firma debug del entorno: no es firma de producción. No resolver una incompatibilidad borrando datos automáticamente.
5. Preparar ARCore con internet para las pruebas AR offline. Compatibilidad/instalación no garantizan una sesión funcional.

## 4. Preparación offline y cartografía — todos pendientes

### O-01. Primer arranque con internet, sin copia

- Preparar un perfil limpio sin descarga y una red con internet validado. Abrir la app y permanecer en Inicio, sin entrar al mapa.
- **Esperado:** preparación automática y modal obligatorio; aviso de consumo de datos móviles si son la conexión activa. Atrás y toque exterior no permiten omitir/descartar; no existe botón Continuar sin descargar.
- El progreso debe terminar solo tras guardar una copia válida en `filesDir/mapa_carmen_descargado.json`, no solo recibir una respuesta o detectar un archivo.
- Tras éxito, debe quedar disponible la app y mostrarse la preparación offline lista. Registrar tiempo, tamaño y tráfico; no fijar un consumo no medido.

### O-02. Primer arranque completamente offline

- Sin copia descargada, desactivar internet antes de abrir.
- **Esperado:** se puede continuar con el mapa incluido; se indica preparación pendiente y no se afirma tener descarga lista. Consultar mapa/catálogo sin red.
- No debe producirse una petición exitosa ficticia ni exigir red para visualizar el respaldo básico. AR se evalúa por separado, con servicios previamente preparados.

### O-03. Reconexión automática sin abrir el mapa

- Partir de O-02; permanecer en Inicio o en otra vista 2D y restablecer internet validado.
- **Esperado:** aparece automáticamente el paso obligatorio y se descarga/persiste, sin botón opcional ni tener que reabrir el mapa.
- Cortar red durante la preparación: al quedar offline debe poder usarse el respaldo; al volver internet, reanudar la preparación pendiente mediante un nuevo intento sin estados atascados. Incluir, si se puede controlar, la reconexión mientras termina un guardado cancelado: debe esperar su limpieza/revalidación sin dejar el modal bloqueado indefinidamente. El test JVM de esa carrera ya está incluido en la ejecución reportada, pero el caso en dispositivo sigue pendiente.

### O-04. Reinicio con copia válida, sin consultas duplicadas

- Tras O-01, cerrar y reiniciar el proceso tanto con internet como sin él. Navegar Inicio/mapa/radar y alternar conectividad varias veces.
- **Esperado:** valida/carga la copia guardada y no repite descargas automáticas ni consultas de arranque. No confundir un posible modal transitorio de comprobación con otra petición: verificar tráfico/contadores además de la UI.
- Sin red, calles y atribución siguen disponibles desde la copia. Las actualizaciones solo se solicitan expresamente con **Actualizar**.

### O-05. Archivo presente pero corrupto

- Solo en perfil de pruebas, sustituir el archivo privado por contenido inválido con la app detenida; conservar evidencia y reiniciar.
- **Esperado offline:** carga el incluido y no declara preparación completada por la mera existencia del archivo. Además del JSON ilegible, probar un JSON sintácticamente correcto con caja degenerada/invertida, centro fuera de límites, coordenadas inválidas o sin calles dibujables; no debe completar la preparación.
- **Esperado al tener internet:** descarga obligatoria y reemplazo por copia válida; después del éxito, otro reinicio offline debe cargarla.
- Si no se puede manipular almacenamiento privado de forma segura, marcar el caso manual bloqueado y registrar el test JVM correspondiente aparte.

### O-06. Fallo remoto o de guardado y reintento obligatorio

- Sin copia válida y con internet validado, provocar de forma controlada timeout, HTTP 429/error, respuesta inválida o fallo de almacenamiento; no saturar el servidor público.
- **Esperado:** mensaje comprensible, fin del indicador de actividad y **Reintentar descarga**; mientras haya internet y falte copia válida, no se puede omitir el modal.
- Corregir la causa y reintentar: se consulta y guarda, desaparece el bloqueo y no se duplica la operación al pulsar repetidamente.
- El límite de red declarado es 55 s (conexión 10 s, lectura 45 s), no un SLA de renderizado/guardado completo.

### O-07. Actualizar y preservar copia anterior

- Con copia válida e internet, abrir mapa y pulsar **Actualizar**; registrar origen/fecha de datos y persistencia tras reinicio offline.
- **Esperado:** consulta fresca y guardado antes de usarla como actualización exitosa. Ante fallo de red/escritura se conserva la copia válida anterior y la app sigue utilizable.
- No deben aparecer controles de **Borrar** ni descarga inicial opcional. Offline, Actualizar debe estar deshabilitado. No debe haber una consulta efímera que se anuncie lista pero no persista.

### O-08. Red conectada sin internet y ciclo de vida

- Probar Wi-Fi con portal cautivo/sin salida y cambio Wi-Fi/datos.
- **Esperado:** solo una red `INTERNET` + `VALIDATED` activa el estado online; la validación Android no evita un posible fallo de Overpass. Perder la red anterior no debe ocultar que la nueva ya tiene internet.
- Con descarga pendiente, comprobar salida/vuelta y recreación de la app en condiciones controladas: no quedarse conectando ni declarar éxito sin archivo válido. Si el proceso muere, reiniciar debe revalidar y preparar lo pendiente.
- La preparación está en la raíz de la app, no en la visita al mapa; no se exige continuar descargando si Android termina el proceso.

### O-09. Procedencia, privacidad y cobertura visibles

- Verificar atribución **© OpenStreetMap contributors · ODbL**, fuente, aviso de consumo y límites del catálogo.
- Contrastar la petición con la caja fija de Carmen: no incluir GPS personal ni imágenes de cámara. El servidor recibe IP/conexión; no afirmar anonimato total.
- Confirmar que descargar calles/costa/agua no se anuncia como actualización de refugios o información oficial. Conservar advertencias de cuotas y límites de Overpass para producción.

## 5. Ubicación y seguimiento — todos pendientes

### G-01. Permisos y recuperación desde ajustes

- Probar precisa, aproximada, denegada y denegación que impide repetir el diálogo. Abrir permisos de la app, conceder y volver.
- **Esperado:** estado fiel, acceso a ajustes y revalidación sin reinstalar. Sin fix utilizable, Inicio/AR no muestran un refugio como cercano real; el mapa permite consulta manual sin distancia actual ficticia.
- Radar/listado todavía tienen respaldo de colonia en las fuentes revisadas: comprobar que esté claramente marcado como demo y no usarlo como evidencia de GPS. Registrar cualquier desalineación de texto heredado.

### G-02. Adquisición actual y espera de 20 s

- En lugar seguro al aire libre, probar API 30+ y, si hay equipo, API 26–29. Registrar proveedores, permisos, tiempo y primera muestra aceptada.
- **Esperado API 30+:** petición puntual además de escucha continua; si no llega muestra nueva en 20 s, aviso de búsqueda que continúa, no posición inventada ni bloqueo definitivo. Al obtener fix desaparece el aviso pertinente.
- En API anterior verificar adquisición por caché/actualizaciones continuas. No se garantiza fix ni precisión en un plazo fijo.

### G-03. Movimiento, pinza y paneo

- Con un fix actual, pulsar **◎** y desplazarse con seguridad; observar coordenadas, precisión, antigüedad, marcador y cambio de distancias/orden del catálogo.
- **Esperado:** seguimiento de fixes reales aceptados. Pinza con dos dedos y botones de zoom no suspenden seguimiento por paneo incidental.
- Arrastrar con un dedo sí suspende seguimiento; posteriores fixes no deben arrastrar la vista consultada. **◎** lo restaura. **C** muestra Carmen y desactiva seguimiento.
- Comparar el halo con la precisión reportada, no con una promesa de error máximo. La frecuencia solicitada no garantiza un fix cada 2/5 s.

### G-04. Caducidad, proveedores y segundo plano

- Desactivar GPS/red, probar interiores/sin señal y dejar envejecer la muestra más de 2 min. Salir al fondo, revocar/cambiar permisos y volver.
- **Esperado:** diagnósticos de proveedores y antigüedad; la última posición puede seguir dibujada con aviso, pero no cuenta como fix actual para orientar. Se revalidan permisos/proveedores al regresar.
- No hay seguimiento de ubicación en segundo plano. Al volver, se retoma escucha sin aceptar muestras inválidas/antiguas como actuales. Una muestra posterior de peor precisión puede aceptarse si es al menos 10 s más nueva.

### G-05. Posición real fuera del extracto y fuera de 80 km

- Probar por separado fuera de la caja cartográfica y fuera del radio de cobertura del catálogo, con ubicación física o inyección identificada. Incluir nuevos fixes en movimiento.
- **Esperado:** marcador/origen siguen la posición real; no se sustituyen por Centro u otra colonia. Con fix utilizable, las distancias se calculan desde allí aunque sean muy grandes.
- Aviso de catálogo limitado a Carmen, sin afirmar refugios cercanos de otra ciudad. No se descargan calles de la nueva zona: puede verse un fondo vacío al seguir GPS.
- **C** permite consultar Carmen y **◎** volver a la posición lejana. La declinación de brújula aproximada para Carmen no acredita rumbo preciso mundial.

### G-06. Automático y consulta manual

- Con fixes que cambien el refugio de menor distancia, comparar Inicio/AR/mapa/radar. En mapa/radar seleccionar otro y volver con **Automático**.
- **Esperado:** la consulta manual queda local a esa vista; no cambia el automático de Inicio/AR. Automático sigue al de menor distancia del catálogo desde la posición utilizable.
- Retirar el fix utilizable: no conservar una distancia como actual sin aviso. Distancia en línea recta y tiempo aproximado no son una ruta segura ni refugio operativo confirmado.

## 6. Cámara AR y legibilidad — todos pendientes

### A-01. Entrada y respaldo 2D

- Probar permiso de cámara denegado/concedido, compatibilidad desconocida, equipo sin ARCore y ARCore preparado.
- **Esperado:** aviso y acceso a brújula/2D si no puede abrir AR; sin bucles ni cierres. No confundir servicios instalados con tracking validado.
- Inicio no debe ofrecer controles de riesgo, escenarios ni altura de agua. AR no debe generar volumen/superficie azul ni controles de tirante.

### A-02. Calibración y fijación del piso

- Mirar al horizonte y mantener cámara/brújula quietas al menos 1,2 s dentro de 3°. Mover durante la espera y probar orientación vertical para verificar que no se da por calibrada indebidamente.
- Apuntar al piso texturizado: la mira y **Fijar suelo** deben reflejar un plano horizontal ascendente válido. No colocar automáticamente ni por toque genérico.
- Una mesa también puede detectarse: el texto debe exigir elegir el piso real. Registrar giro contra una referencia de rumbo independiente, lejos de metales.

### A-03. Flechas pequeñas y cotas, sin agua

- Con suelo fijado y destino/rumbo disponibles, comprobar dos flechas de dimensiones nominales **25 × 25 cm** cada una, próximas al suelo, sin letreros 3D gigantes.
- Medir de forma segura la regla de **1 m** y las cotas **0, 0,5 y 1 m** desde el plano elegido. No son altura de agua ni nivel del mar; el HUD debe explicarlo.
- Cambiar distancia al destino mediante datos de prueba: la geometría no debe crecer por los kilómetros GPS. Verificar desde varias distancias de cámara sin exigir tamaño constante en píxeles.
- Sin destino o sin calibración, no debe aparecer una flecha direccional inventada; las cotas pueden permanecer. No hay ajustes de agua que probar.

### A-04. Nombre completo, fuente ampliada y cámara visible

- Elegir el nombre de refugio más largo del catálogo y probar fuente/interfaz ampliadas, pantalla pequeña y temas Claro/Oscuro/Auto.
- **Esperado:** nombre completo legible sin elipsis ni recorte; distancia, rumbo, instrucción y estados accesibles desplazando el panel. Botones Fijar/Reubicar y Recalibrar alcanzables; respetar barras del sistema.
- El HUD no debe tapar toda la cámara ni cortar contenido sin posibilidad de desplazamiento. Comprobar mira, flechas y regla; texto informativo de alto contraste sobre imágenes claras/oscuras.
- Repetir con poca luz en un entorno seguro: separar legibilidad del panel de tracking degradado. No marcarlo aprobado solo porque el layout existe en código.

### A-05. Reubicar, recalibrar y recuperar tracking

- **Reubicar suelo** debe retirar el anclaje y permitir fijar otro; **Recalibrar rumbo** reinicia orientación mirando al horizonte, no mueve por sí sola el piso.
- Provocar de forma segura falta de luz/textura o movimiento excesivo: mostrar aviso y ocultar geometría si no hay tracking de cámara/ancla. Recuperar condiciones y registrar comportamiento real.
- Probar cámara ocupada/error, salir/volver y sesión nueva. Nueva sesión debe descartar ancla/norte previos. Limpiar un aviso al reanudar no equivale a recuperar tracking.
- Registrar escala medida, error de rumbo, deriva y tiempo de recuperación; no inferir exactitud por la apariencia del ancla.

### A-06. AR offline preparado

- Tras preparar mapa y servicios AR, cerrar y abrir sin red; repetir calibración, suelo, lectura y respaldo 2D.
- **Esperado:** AR/cálculos locales no consultan Overpass para orientar. GPS offline depende de señal/sistema; ARCore no preparado puede bloquear la primera sesión offline y debe registrarse como tal.

## 7. Criterio de cierre y plantilla

La ejecución JVM/build/Lint final y la reinstalación del APK final están realizadas; falta completar, o justificar como bloqueados, los casos manuales relevantes antes de declarar validado el flujo actual. Fallos de archivo/almacenamiento, obligatoriedad, GPS lejano, escala y fuente grande no se sustituyen por el arranque histórico. Ningún resultado de este protocolo certifica seguridad de evacuación.

| Campo | Registro |
|---|---|
| Fecha / responsable | Pendiente |
| Revisión / cambios sin commit / APK | Pendiente |
| Dispositivo / Android / ARCore | Pendiente |
| Caso / red / copia / permisos / fuente e iluminación | Pendiente |
| Esperado / observado / duración | Pendiente |
| Estado / evidencia / incidencia | Pendiente |

**Resumen automatizado actual (ejecutado por el agente el 24 de noviembre de 2026):** comando final JVM/build debug/Lint offline → `BUILD SUCCESSFUL`; 117 pruebas, 0 fallos, 0 errores y 0 omitidas. Lint confirmado: 0 errores, 9 avisos y 3 sugerencias.

**Resumen de instalación/interacción:** instalación y `am start` exitosos antes de los últimos ajustes; UIAutomator bloqueado por timeout de 20 s. APK final reinstalado después con `Success`, sin comprobar su apertura ni interacción física. GPS, AR y casos funcionales manuales/de campo pendientes.
