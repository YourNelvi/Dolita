# Feature: USDT compra/venta, countdown, perfiles de pago y moneda favorita

Branch: `stabilize-release-readiness`
Delivery: release 1.31.2 en preparación (commit + tag `v1.31.2` + APK adjunto)
Test runner: `./gradlew testDebugUnitTest`

## Objective

Agregar cuatro cosas a Dolita:

1. Una cuenta regresiva con barra de progreso para la muestra horaria de USDT y
   un botón para refrescar USDT en el momento.
2. Las tasas de compra y venta de USDT, con un selector para elegir cuál usa la
   calculadora, ubicadas debajo de la calculadora.
3. Perfiles de pago (Pago móvil y Cuenta de banco) administrables desde
   Ajustes y seleccionables al compartir un cobro. Zelle se retiró en S8.
4. Una moneda favorita en Ajustes que la app abre por defecto.

## Specs

### S1 — USDT compra y venta

> "que el usdt tenga esos cálculos tanto para la venta como para la compra un
> poco más abajo de la calculadora, por si el usuario quiere elegir cuál va a
> usar"

- `DolarQuote` gana `compra: Double?` y `venta: Double?`, opcionales y con
  default `null` para no romper la caché ni el histórico ya guardado.
- Para USDT, `compra` es la mediana de las ofertas `tradeType: "BUY"` de
  Binance P2P y `venta` la mediana de las ofertas `tradeType: "SELL"`. La
  mediana evita que una oferta atípica (una compra a 1.115,80) arrastre el lado
  y voltee el spread.
- `promedio` sigue siendo el número canónico del hero y del histórico:
  `(compra + venta) / 2` cuando ambos lados existen. Si un lado falla, el quote
  se publica con el lado disponible y `promedio` igual a ese lado; si ambos
  fallan, USDT no se publica y el resto de fuentes sigue funcionando.
- El parseo de ofertas se extrae a una función pura y se cubre con payloads de
  ambos lados, lista vacía y JSON inválido.
- La tarjeta de tasas USDT se muestra solo cuando la fuente seleccionada es
  USDT y la calculadora usa la tasa de hoy. Muestra Compra, Venta y Promedio; el
  valor seleccionado queda resaltado.
- Checks: los tres valores de la referencia (Compra 1.076,65 / Venta 1.073,66 /
  Promedio 1.075,16) se reproducen con un payload equivalente; una caché vieja
  sin `compra`/`venta` sigue decodificando.

### S2 — Selector de tasa USDT para la calculadora

> "por si el usuario quiere elegir cuál va a usar"

- Tocar Compra, Venta o Promedio cambia la tasa que usa la calculadora y el
  texto que se comparte del resultado.
- El valor por defecto es Promedio.
- El selector solo aplica a la tasa de hoy. Si la calculadora está en una tasa
  histórica o futura, la tarjeta se oculta: una muestra histórica no tiene
  compra/venta y fingir que el selector la cambia sería mentir.
- Si la tasa elegida deja de estar disponible tras un refresh (un lado falló),
  la calculadora cae al promedio sin romper el estado.
- Checks: elegir Compra cambia el resultado de la calculadora y el share;
  cambiar de fuente y volver conserva la elección mientras la app vive.

### S3 — Countdown y actualización manual de USDT

> "que salga como una cuenta regresiva con una barra de estado para el usdt que
> se actualiza cada hora, y al lado un botón para actualizarlo en ese mismo
> momento"

- Con USDT seleccionado, arriba de la calculadora aparece una tarjeta con:
  - la cuenta regresiva a la próxima muestra,
  - una barra que se drena desde el slot anterior hasta el próximo,
  - un botón compacto de refresh al lado.
- La próxima muestra respeta la ventana real del worker (08:00–21:59): dentro
  de la ventana es la próxima hora en punto; antes de las 08:00 es hoy a las
  08:00; a las 21:00 o después es mañana a las 08:00.
- La barra representa la fracción restante del ciclo programado (slot anterior →
  próximo slot): arranca llena justo después de una muestra y se drena hasta
  vaciarse justo antes de la próxima. No usa el tiempo transcurrido desde el
  último sample, así que un refresh manual no la reinicia: la próxima muestra
  automática sigue cayendo en la hora en punto.
- De noche el tramo real es 21:00 → 08:00 (11 h); la barra se drena sobre ese
  tramo completo, no finge una hora que no existe.
- La última muestra se lee de `fechaActualizacion` del quote USDT
  (`OffsetDateTime`). Si no se puede parsear, la tarjeta muestra la cadencia
  sin countdown y el botón sigue disponible.
- El botón refresca SOLO USDT (`refreshUsdt`), no vuelve a pedir BCV, actualiza
  el quote en pantalla y la caché, y muestra un spinner mientras corre.
- Si el refresh falla, el quote viejo se queda y la tarjeta muestra un error
  inline; no se blankea la pantalla.
- Checks: la cuenta baja cada segundo; la barra se drena hacia atrás (1.0 al
  inicio del ciclo, 0.5 a la mitad, 0.0 antes del próximo slot); un refresh
  manual no la reinicia; un fallo de red deja el quote anterior y muestra el
  error.

### S4 — Perfiles de pago

> "perfiles de pago (pago móvil, cuenta de banco, zelle) ... cuando lo vaya a
> compartir pueda seleccionar qué tipo de pago le quiere mandar al cliente
> cuando le vaya a cobrar"

- Modelo local `PaymentProfile` con `id`, `type`, y los campos de cada tipo:
  - Pago móvil: nombre, teléfono, documento V/E/J + número, banco.
  - Cuenta de banco: nombre, banco, número de cuenta, documento V/E/J + número.
- Zelle se retiró del modelo y de la UI en S8. El codec descarta las entradas
  Zelle viejas una por una, sin perder los demás perfiles guardados.
- El selector de documento ofrece V (Venezolano), E (Extranjero) y J
  (Jurídico), con la leyenda "V Venezolano · E Extranjero · J Jurídico" debajo
  de la fila.
- Se guardan como JSON en SharedPreferences, solo en el dispositivo. Nunca se
  loguean ni se envían a ningún lado; solo salen cuando el usuario comparte
  explícitamente.
- Ajustes tiene una fila "Perfiles de pago" con el total guardado que abre una
  pantalla completa con pestañas por tipo, lista, agregar, editar y eliminar.
- El formulario valida nombre y los campos obligatorios de cada tipo; muestra
  errores inline y no guarda un perfil incompleto.
- Se pueden tener varios perfiles por tipo.
- Checks: round-trip del codec; un JSON corrupto devuelve lista vacía; agregar,
  editar y borrar persiste tras cerrar y abrir la pantalla.

### S5 — Compartir con datos de pago

> "cuando lo vaya a compartir pueda seleccionar qué tipo de pago le quiere
> mandar al cliente cuando le vaya a cobrar"

- Al tocar compartir (tasa o resultado de la calculadora), si hay perfiles
  guardados aparece un selector con "No incluir" y todos los perfiles,
  agrupados por tipo, cada uno en su fila con marco.
- Sin perfiles guardados, el share actual sigue igual: no aparece un diálogo
  vacío.
- El perfil elegido se agrega **solo al texto**, detrás de "Datos de pago:" y
  separado por una línea en blanco. La imagen PNG nunca lleva datos de pago:
  una tarjeta se reenvía y se re-comparte en lugares que el emisor no eligió,
  y un número de cuenta no vuelve. El texto es la copia que el emisor todavía
  lee antes de enviar.
- El texto cierra en el bloque de pago (o en la cifra cuando no hay perfil):
  no hay línea final que repita el monto.
- Con el switch "Compartir como imagen" apagado se comparte solo el texto.
- Si el usuario cancela el selector, no se comparte nada.
- Checks: el texto con perfil contiene los datos y termina en el bloque; la
  tarjeta conserva título, número y fecha sin bloque de pago; sin perfil el
  payload es idéntico al actual.

### S6 — Moneda favorita al abrir

> "una opción en ajustes para elegir la moneda favorita y que al abrir la app
> salga directamente en esa moneda"

- Ajustes tiene "Moneda favorita" con Dólar, Euro y USDT.
- Se persiste en `SourcePreferences` (`favorite_source`, default `usd`).
- Al arrancar, el ViewModel inicializa `selectedFuente` con la favorita; si esa
  fuente no está disponible en el snapshot, cae al primer quote como hoy.
- Cambiar la favorita también selecciona esa fuente de inmediato.
- Tocar un chip de fuente no cambia la favorita.
- Checks: default `usd`; valor inválido cae a `usd`; cambiar la favorita
  persiste y selecciona la fuente.

### S7 — Verificación y release

- `./gradlew testDebugUnitTest` verde.
- `./gradlew assembleRelease` verde.
- Smoke test en el dispositivo `c3228f2a` de las features.
- El bump de versión (`1.32.0`, `versionCode` +1) y el release se hacen recién
  cuando el usuario lo pida. `app/build.gradle.kts` sigue siendo el único lugar
  donde se escribe una versión.
- El aviso de actualización se muestra **en la pantalla de inicio** de la app y
  **no** como notificación, mientras la app sigue consultando en segundo plano
  para saber si hay una versión nueva. Pedido del usuario:

  > "que solo aparezca en la pagina de inicio, que no mande la notificacion,
  > pero que este consultando para saber si esta actualizando, lo habias puesto
  > cada cuanto tiempo?"

### S8 — Tarjeta compacta, compartir como imagen y retiro de Zelle

Pedido del usuario (resumen del pedido, sin cita textual):

- La tarjeta de compartir salía muy grande; compactarla y mejorar su estética.
- Un switch en Ajustes para elegir si se comparte con imagen o solo texto.
- Borrar Zelle de los métodos y perfiles de pago.
- El dropdown de bancos debe quedar compacto y scrollable.

- La tarjeta usa ancho fijo 1080 y alto dinámico entre 760 y 1080. El bloque de
  datos de pago ya no va en la tarjeta: se retiró por completo (ver L14). El
  número se ajusta al ancho disponible y la fecha queda al pie sobre una línea
  divisoria.
- Ajustes tiene el switch "Compartir como imagen" en PAGOS, después de "Moneda
  favorita", con default activado para conservar el comportamiento anterior.
- `ShareImage.share(..., asImage)` omite el render y el archivo cuando es
  `false`; el chooser queda como "Compartir texto" y el caption sigue siendo
  seleccionable.
- Zelle sale de `PaymentProfileType`, del modelo, del formulario y de las
  etiquetas. `PaymentProfileCodec.decode` decodifica entrada por entrada y
  descarta solo las entradas Zelle viejas; los demás perfiles sobreviven.
- Checks: preferencia default/persistencia; codec con lista mixta; tarjeta de
  1080×760–1080; smoke de imagen y de solo texto en el dispositivo.

### S9 — Animación de apertura

Pedido del usuario (cita textual):

> "puedes hacer algun tipo de animacion cuando abres la aplicacion para ocultar
> los pocos segundos que tarda cargando"

- Al abrir la app en frío se muestra una cortina de marca Dolita que cubre la
  espera: moneda con órbita, wordmark "Dolita", "Actualizando la tasa" y una
  barra con brillo viajero que se mueve mientras la tasa llega.
- La cortina usa los tokens del tema (acento y superficie), así que sigue a
  cada paleta, al color dinámico y a AMOLED, y respeta la opción del sistema
  de quitar animaciones.
- Mínimo 900 ms para que no parpadee un solo frame; máximo 3 s, tras el cual
  el skeleton de carga toma el relevo y la espera larga se muestra con honestidad.
- Solo en arranque en frío: rotar o volver desde segundo plano no repite la
  animación.
- El splash del sistema debe usar la misma superficie que la app, para que no
  haya un destello blanco o gris entre el splash y la cortina.
- Checks: `openingVisible` con warm start, mínimo, máximo y error; suite
  unitaria; `assembleRelease`; captura de la cortina en el dispositivo.

### S10 — Ventana del creador, pie de página y ajuste de la animación

Pedido del usuario (citas textuales):

> "quiero que al final de la pagina de las distintas tasas salga "Hecho por
> @yournelvi" para hacer publicidad a mi perfil de instagram"

> "quiero que salga un boton que muestre una informacion en una ventana
> emergente, con una vista parecida a esta ... sale un circulo como para poner
> una imagen quiero que coloques esta metida en un circulo asi como si fuera de
> instagram"

> "y tambien quiero que este debajo de lo que te dije de "hecho por
> @yournelvi" con un boton que diga conocenos con el mismo estilo de la pantalla
> principal"

> "y quiero que salga una ventana asi despues de que el usuario tenga mas de un
> dia usando la app y que le aparezca de forma aleatoria una sola vez al dia"

> "mejor ponlo que se vea una sola vez al dia la segunda vez que abre la
> aplicacion al dia"

> "recuerda que diga que los siga en el perfil de instagram y en el perfil de
> github y que le den una estrella al proyecto"

> "en vez de proyecto que sea al repositorio"

> "pon en la ventana en vez de "sobre el creador" ponle como algo "apoya al
> creador del Dolita""

> "sobre la animacion cuando abres la aplicacion quiero que la edites y le
> quites la barra de carga y el aro que esta dando vueltas al rededor"

Reglas:

- Al final del board de tasas va "Hecho por @yournelvi" y debajo el botón
  "Conócenos", con la misma voz hairline que el resto de las acciones de la app.
- La ventana se titula "Apoya al creador de Dolita" y lleva: avatar circular,
  "¡Hola! 👋", dos párrafos, una tarjeta con "Mi perfil de Instagram" y "Mi
  perfil de GitHub" (cada uno con su acción "Seguir"), el botón primario
  "Seguirme en Instagram", el botón secundario "Dame una estrella al
  repositorio ⭐" y el cierre "Gracias por utilizar la aplicación ❤️".
- Se abre a mano desde "Conócenos", o sola en la **segunda apertura del día**,
  una sola vez por día, y solo a partir del segundo día de uso (se toma la
  fecha de instalación del paquete, no la de la primera apertura tras la
  actualización). Abrirla a mano también quema el día.
- Los logos son los que ya tenía la app: el de Instagram conserva su color y
  el de GitHub se tiñe con el tema. El de GitHub apunta al perfil
  (https://github.com/YourNelvi); la estrella apunta al repositorio.
- La animación de apertura pierde el aro y la barra de progreso: quedan la
  moneda, el halo, el wordmark y "Actualizando la tasa".
- Checks: `CreatorPromptTest` con primer día, segunda apertura, mismo día y
  día nuevo; suite unitaria; `assembleRelease`; captura en el dispositivo.

### S11 — Marcos visibles del panel de sugerencias con AMOLED

Pedido del usuario (cita textual):

> "sabes que el panel de sugerencias sale como que muy opaco con la opcion de
> amoled sera que le puedes poner como unos marcos asi como los del tema para
> que se logre diferenciar"

Reglas:

- El panel flotante de "Monto rápido" y las pastillas de montos llevan un marco
  visible, con la misma voz visual que el resto de las tarjetas de la app.
- En AMOLED todas las superficies son `#000000`, así que el hairline del tema
  (7% de blanco) no se ve: el marco del panel y el de las pastillas no
  seleccionadas se refuerzan ahí, porque el marco es lo único que separa la
  superficie flotante del fondo.
- Checks: suite unitaria, `assembleRelease` y captura en el dispositivo con la
  variante AMOLED activa.

### S12 — Alta precisión por tasa, aviso de fin de semana y textos de share

Pedido del usuario (citas textuales):

> "que sea seleccionable ... verla en 2 o tenerla en 4"
> "ese aviso en el calendario cuando van a buscar la tasa"
> "cambia el texto de la configuracion para que este a la par"

Reglas:

- "Alta precisión" deja de ser un switch y pasa a ser una elección por tasa:
  Dólar, Euro y USDT, cada una con 4 o 2 decimales. Se guarda como un solo
  scope en texto (`all`, `none` o ids separados por coma) y el booleano viejo
  se migra una vez.
- El diálogo muestra solo las tres tasas con su estado ("4 decimales" /
  "2 decimales"), queda abierto al tocar y cierra con "Listo".
- La elección llega a todo lugar que imprime una tasa: hero, lista de
  Cotizaciones, calculadora, tarjetas USDT y resultado del calendario. El
  histórico y el eje del gráfico quedan a 2 decimales a propósito.
- La fila de Ajustes muestra el valor a la par del título, como "Moneda
  favorita", con la descripción "Cuatro decimales en las tasas que elijas".
- La tarjeta "Consultar por fecha" explica, antes del botón, que un fin de
  semana se consulta eligiendo el lunes, porque es la tasa publicada para ese
  día.
- Checks: `HighPrecisionTest`, suite completa, `lintDebug` sin errores y
  captura en dispositivo con el scope persistido tras reiniciar.

## Tasks

- [x] T1 — Modelo y repositorio USDT compra/venta (S1): quote con
  `compra`/`venta`, dos requests BUY/SELL, parser puro y tests.
  - Evidencia: `UsdtPayloadParsingTest` verde con
    `./gradlew testDebugUnitTest --tests "com.example.erp.data.UsdtPayloadParsingTest"`.
- [x] T2 — Tarjeta de tasas USDT y selector para la calculadora (S1, S2):
  `UsdtRateMode`, derivación del quote de cálculo y UI debajo de la calculadora.
  - Evidencia: `UsdtRateModeTest` + suite completa verde (374 tests).
- [x] T3 — Countdown, progreso y refresh manual (S3): política de próxima
  muestra, `refreshUsdt` en repositorio/ViewModel y tarjeta.
  - Evidencia: `UsdtSchedulePolicyTest` (21 casos) + suite completa verde.
- [x] T4 — Modelo, codec y store de perfiles de pago (S4).
  - Evidencia: `PaymentProfileCodecTest` + `PaymentProfileTest` (14 tests).
- [x] T5 — Pantalla de perfiles: pestañas, lista, formulario, editar y borrar;
  entrada desde Ajustes (S4).
  - Evidencia: suite completa verde (388 tests). Smoke de UI pendiente en T8.
- [x] T6 — Share con datos de pago (S5): `ShareContent`, bloque de pago en
  texto/PNG, selector de perfil y tests.
  - Evidencia: `ShareContentTest` + suite completa verde (396 tests).
  - Nota: el payload sin perfil queda igual salvo un salto de línea final que
    `RateShareText` arrastraba y ningún test fijaba; se normalizó.
- [x] T7 — Moneda favorita (S6): preferencia, init del ViewModel, fila y
  diálogo en Ajustes, tests.
  - Evidencia: `SourcePreferencesTest` + suite completa verde (400 tests).
- [x] T8 — Verificación completa (S7): tests, `assembleRelease`, smoke test en
  dispositivo.
  - Hecho: suite completa 400 tests verde; `assembleRelease` verde; APK
    `app/build/outputs/apk/release/app-release.apk` (49.013.886 bytes,
    SHA-256 `a15d361bfb4f54c8250b9a640ea515aff079e2f1aaf55454b1628ddd53b90c17`).
  - Smoke en el Redmi `c3228f2a`: countdown/tasas/perfiles/moneda favorita
    verificados en sesiones anteriores; en esta sesión se suman Ajustes,
    perfiles y el share.
- [x] T9 — Retirar Zelle (S8): enum/modelo/UI/etiquetas y codec por entrada.
  - Evidencia: `PaymentProfileCodecTest` 7 tests, incluido el caso de lista
    mixta con Zelle omitido; `PaymentProfileTest` sin Zelle; suite 416 tests
    verde.
- [x] T10 — Compartir como imagen opcional (S8): preferencia, switch, ViewModel,
  `ShareImage` condicional.
  - Evidencia: `ShareImagePreferenceTest` 3 tests; share de solo texto
    verificado en el chooser ("Compartir texto", sin miniatura).
- [x] T11 — Tarjeta compacta (S8): renderer 1080 × 760–1080, panel de pago y
  tipografías ajustadas.
  - Evidencia: tarjeta enviada a WhatsApp "Yo (Tú)" a 1080×~980, sin el vacío
    vertical anterior.
- [x] T12 — Verificación en dispositivo y limpieza (S8): release instalado,
  smoke de imagen/texto, perfil de prueba y archivos temporales eliminados.
  - Evidencia: `assembleRelease` verde; APK 49.046.654 bytes, SHA-256
    `954efe510a4d1c9293908bb368d87013638a6ee7c7956ef7fbc86a64342982aa`;
    perfil "Prueba Dolita" borrado; `/sdcard/erp_*` y `/sdcard/wa_*`
    eliminados.
- [x] T13 — Fix del teclado y del handle al abrir Ajustes desde la calculadora:
  limpiar foco y ocultar el IME antes de mostrar el overlay.
  - Evidencia: `DolarScreen` usa `LocalFocusManager` y
    `LocalSoftwareKeyboardController` en `openSettings()`/`openPaymentProfiles()`.
    En el Redmi, con el campo USD enfocado, abrir Ajustes deja
    `mInputShown=false` y sin el handle azul; al volver, tocar el campo vuelve a
    abrir el teclado normalmente. APK nuevo 49.046.654 bytes, SHA-256
    `6c0ebaffe40aea8b6e628e2ef84f82c46aec68d8b57aa0ecad7752aeef727ac3`.
- [x] T14 — Animación de apertura (S9): cortina de marca en el arranque en
  frío, con mínimo, máximo y splash del sistema alineados al tema.
  - Evidencia: `OpeningScreen` (moneda con órbita, wordmark "Dolita" y barra
    de progreso con brillo Viajero), `openingVisible` con 6 casos en
    `OpeningStateTest` (RED observado antes de implementar), suite 422 tests
    con 0 fallos, `assembleRelease` verde. APK 49.063.266 bytes, SHA-256
    `5ff5cd299bdc935fb629cbe703ef01bbacec8bb1ca7f1165d2c3933c1d4d60bc`.
    En el Redmi: el splash del sistema sale oscuro (ya no gris), la cortina se
    ve a opacidad completa con la moneda, el wordmark y la barra de progreso,
    y al volver desde segundo plano NO se repite (el log de Android confirma
    "Activity not started, its current task has been brought to the front",
    o sea que la actividad ni se recrea).
- [x] T15 — Ventana del creador, pie de página y ajuste de la animación (S10):
  "Hecho por @yournelvi" + botón "Conócenos" al final del board, ventana
  "Apoya al creador de Dolita", aviso en la segunda apertura del día y
  cortina sin aro ni barra.
  - Evidencia: `CreatorPrompt.kt` + `CreatorPromptTest` (6 casos, RED
    observado antes de implementar), `CreatorDialog.kt` con los logos que ya
    tenía la app, `MainActivity` cuenta las aperturas en `onStart` (una
    rotación no cuenta), suite 428 tests con 0 fallos, `assembleRelease` verde.
    APK 49.100.130 bytes, SHA-256
    `61e89b553e05aad90e34e64ceca17aa4bd957b520c03cfeadbc63070f3641ab6`.
    En el Redmi: pie de página con "Hecho por @yournelvi" y "Conócenos"; la
    ventana abre con el avatar, las dos filas de perfil y los dos botones; el
    aviso automático aparece solo en una apertura (verificado con un build
    temporal que simula un usuario con más de un día de uso).
  - Avatar real: `app/src/main/res/drawable/creator_avatar.png` (640×640,
    copia de `Escritorio/Nueva carpeta/imagen del perfil.png`). El círculo lo
    recorta solo (`ContentScale.Crop`), sin recorte manual. APK final
    49.563.286 bytes, SHA-256
    `e0c60715a446d436c63777fe5c2a0c07645b98992a9287c14795ae99f2823143`.
- [x] T16 — Release 1.31.1 publicado (S9, S10): versión 1019016 / "1.31.1",
  tag `v1.31.1` sobre el commit de bump, APK adjunto y `digest` publicado.
  - Evidencia: la firma del APK es idéntica a la de la 1.31.0 (certificado
    SHA-256 `2c460f11…efe7c`), así que se instala encima sin desinstalar. El
    release publicado expone `tag_name`, el asset `Dolita-1.31.1.apk` y
    `digest: sha256:ea977e91…22bb945b47`, que es lo que la app necesita para
    habilitar la descarga desde el diálogo. Verificado además en un teléfono
    ajeno: la actualización se descargó y se instaló desde la app.
  - Commits: `7ab691c` (feat) + `5ff564c` (chore: bump version to 1.31.1),
    tag `v1.31.1` sobre `5ff564c`, rama `stabilize-release-readiness` pusheada.
- [x] T17 — El banco de los perfiles de pago ya no se escribe (S10): el campo
  es un selector y el valor sale del catálogo.
  - Evidencia: `isKnownVenezuelanBank` en `VenezuelanBanks.kt` con 5 casos en
    `VenezuelanBanksTest` (label del catálogo, código suelto, texto libre,
    código inexistente y vacío). `BankField` queda deshabilitado con los
    colores normales: sin teclado, sin cursor y sin edición; la flechita es
    la única entrada al catálogo. La validación del formulario ahora exige
    un banco del catálogo, no solo texto no vacío.
  - Verificado en el Redmi: al tocar el texto del campo `mInputShown=false`
    y el teclado no aparece; `input text` no escribe nada en el campo; la
    flechita abre la lista; al elegir "0102 · Banco de Venezuela (BDV)" el
    campo se completa y "Guardar" se habilita.
  - El usuario pidió además que tocar el campo mismo abra la lista (y no solo
    la flechita): el wrapper del campo es clickeable, así que las dos entradas
    funcionan y el teclado sigue sin aparecer.
  - Commits: `820976c` (campo sin escritura) + `50b6d4f` (el campo abre la
    lista), pusheados. Queda para el próximo release.
- [x] T18 — El aviso de actualización aparece sin ir a Ajustes (S7): la
  búsqueda automática mira cada 2 horas y no gasta la cuota de la API.
  - Diagnóstico: la ventana automática era de 24 horas y se quemaba con
    CUALQUIER chequeo exitoso, incluso uno que no encontraba nada. Si el
    usuario abría la app antes de publicarse el release, la app no volvía a
    mirar hasta el día siguiente: el aviso solo aparecía si buscaba a mano
    en Ajustes.
  - Solución: la pregunta barata ("qué versión está publicada") se hace
    contra la página de releases, que responde con un redirect y NO consume
    la cuota de la API (60/hora/IP, compartida por los usuarios del mismo
    operador). La API solo se consulta cuando hay algo nuevo, para traer
    las notas, el APK y su digest. La ventana pasa a 2 horas.
  - "Más tarde" recuerda la versión descartada: la comprobación automática no
    vuelve a mostrar el mismo aviso en cada apertura; la manual sí.
  - El ETag se descartó porque se comprobó contra la API real que ignora
    `If-None-Match` en ese endpoint y responde 200 gastando cuota igual.
  - Evidencia: 444 tests unitarios, 0 fallos (5 casos nuevos de
    `shouldShowUpdateDialog`, 2 de `versionFromReleaseRedirect`, la ventana
    de 2 horas). Verificado en el Redmi con un build temporal en 1.31.0: al
    abrir la app aparece "Actualización disponible · Dolita 1.31.1" sin
    tocar Ajustes; tras descartarla, la búsqueda manual de Ajustes la vuelve
    a mostrar. APK final 49.563.286 bytes, SHA-256
    `8bf1d6d51304a3c689ed82eae77a3f41a9d4d8ac218502071d3675d07b9e576d`.
  - Commit `1957b9b`, pusheado. Queda para el próximo release.
- [x] T18b — El aviso de actualización vive en la pantalla de inicio (S7): la
  búsqueda automática mira cada 2 horas y no gasta la cuota de la API.
  - Reabierta el 2026-11-13 por el cambio de requisito: el aviso se muestra en
    la pantalla de inicio y **no** se manda notificación; la app sigue
    consultando en segundo plano cada 2 horas.
  - Implementado: `UpdateCheckWorker` queda cada 2 horas y solo recuerda la
    versión publicada (`knownNewerVersion`); la home la ofrece al abrir, sin
    esperar la ventana del chequeo; se borran el canal de notificación, el
    extra del tap y el `forceUpdateCheck`. La ventana del chequeo al abrir la
    app sigue en 2 horas (`UpdateCheckInterval.FREQUENT`).
  - Evidencia: suite unitaria 453 tests, 0 fallos (3 casos nuevos de
    `hasNewerVersionKnown`).
  - Verificado en el Redmi `c3228f2a` el 2026-11-19 con un build temporal
    1.31.0 que fuerza el chequeo al abrir (la ventana de 2 h ya estaba
    quemada): el diálogo "Actualización disponible · Dolita 1.31.1" sale en la
    pantalla de inicio sin tocar Ajustes, con "Tenés instalada la versión
    1.31.0", tamaño del APK, aviso de SHA-256 y Play Protect, y las notas del
    release. No se publica ninguna notificación: `dumpsys notification` no
    muestra canal de actualizaciones y el único aviso activo es el horario de
    USDT. El build temporal se revirtió antes de publicar.
  - Sin commit, sin push y sin bump de versión.
- [x] T19 — Marcos visibles del panel de sugerencias con AMOLED (S11): el
  panel flotante de "Monto rápido" y las pastillas llevan un marco visible.
  - Implementado: `floatingFrameColor()` en el tema (hairline del tema, más
    fuerte en AMOLED, donde todas las superficies son `#000000`) y el local
    `LocalIsAmoledTheme`; el panel y las pastillas no seleccionadas lo usan.
  - Evidencia: suite unitaria 453 tests, 0 fallos. Verificado en el Redmi
    `c3228f2a` el 2026-11-19 con Negro puro (AMOLED) activo: el panel "Monto
    rápido" y las pastillas 2/5/10/20/50 se distinguen del fondo negro por su
    marco, que antes desaparecía.
  - Sin commit, sin push y sin bump de versión.

## Log

### L1 — Pedido original

> "que el usdt tenga una cuenta regresiva con una barra de estado que se
> actualiza cada hora y al lado un botón para actualizarlo en ese mismo
> momento"
>
> "que el usdt tenga esos cálculos tanto para la venta como para la compra un
> poco más abajo de la calculadora, por si el usuario quiere elegir cuál va a
> usar"
>
> "perfiles de pago (pago móvil, cuenta de banco, zelle) ... cuando lo vaya a
> compartir pueda seleccionar qué tipo de pago le quiere mandar al cliente
> cuando le vaya a cobrar"
>
> "una opción en ajustes para elegir la moneda favorita y que al abrir la app
> salga directamente en esa moneda"

Referencias visuales: capturas de la app "al cambio" para el countdown, las
tasas USDT y los formularios de Pago móvil / Cuenta de banco / Zelle.

### L2 — Decisiones de diseño

- Compra = `tradeType BUY` (lo que cuesta comprar USDT); Venta = `tradeType
  SELL` (lo que se recibe al vender). Promedio = media de ambos, que reproduce
  la referencia 1.075,16.
- El selector USDT solo aplica a la tasa de hoy. El histórico no guarda
  compra/venta y no se inventa.
- El countdown respeta la ventana 08:00–21:59 del worker; a la noche muestra la
  próxima muestra real (08:00), no un 00:00 que nunca se cumple.
- El refresh manual es solo USDT para no gastar una request de BCV ni resetear
  la fuente seleccionada.
- Los perfiles de pago son locales, sin cuenta ni backend. El share es la única
  salida y siempre requiere una elección explícita.
- La tarjeta PNG conserva su layout: el bloque de pago va en una banda propia
  arriba de la fecha, no dentro del número grande.

### L3 — Implementación y verificación

- T1–T7 implementados en la working tree, sin commits (el usuario no los pidió).
- Suite completa: 400 tests, 0 fallos.
- `assembleRelease`: verde. APK en
  `app/build/outputs/apk/release/app-release.apk` (49.013.886 bytes, SHA-256
  `a15d361bfb4f54c8250b9a640ea515aff079e2f1aaf55454b1628ddd53b90c17`).
- El APK queda en `1.31.0` (`versionCode 1019015`): el bump a `1.32.0` se hace
  recién cuando el usuario pida publicar.
- T8 en curso: smoke visual en el Redmi `c3228f2a`; pendiente cerrar la
  verificación de la barra y limpiar los residuos de prueba.
- Pendientes de decisión del usuario: commitear la feature + README, y
  fast-forward de `master` a `stabilize-release-readiness` + push.

### L4 — Feedback de dispositivo (2026-11-12)

Pedido del usuario, textual:

- "quiero que lo del tiempo restante este un poco mas finito para que no ocupe
  tanto espacio, y que las tasas de venta y compra sean mas reales, auque veo
  que no se aleja demasiado la verdad siento que esta bien mas aparte que se
  actualiza cada hora o en tiempo real si lo desea el usuario"
- "otra cosa en los perfiles de pago tambien esta la opcion de poner la "J" que
  es de juridico en dado caso por favor ya que vi que colocaste la v y la e para
  los extrajeros"
- "oye sabes que parece que la barra de progreso para la actualizacion del usdt
  esta yendo hacia adelante tal parece quiero que vaya para atras haciendo
  referencia a cuento tiempo le queda, y qeu la barra de progreso sea real. ya
  que me parece que habia dicho que se actualice cada hora no?"

Decisiones:

- Tarjeta de countdown compacta: refresh como `FilledTonalIconButton` de 40 dp,
  countdown en `headlineSmall`, padding 16/12 y textos de cadencia en
  `labelSmall`.
- Tasas: la media de la primera página se contaminaba con una oferta atípica de
  1.115,80 y hacía `venta > compra`. `parseUsdtPrice` pasa a mediana; el
  subtítulo de la tarjeta dice "Mediana de ofertas P2P · elige la tasa".
- Documento: se agrega J (Jurídico) a V/E y la leyenda de los tres tipos.
- Barra: en vez de la fracción transcurrida desde el último sample, usa la
  fracción restante del ciclo programado (slot anterior → próximo slot). Se
  agrega `previousUsdtFetchMillis`; un refresh manual no reinicia la barra.
  `UsdtCountdown.progress` se renombra a `remainingFraction`.

Evidencia:

- `UsdtSchedulePolicyTest` nuevo: 1.0 al inicio del ciclo, 0.75/0.5/0.25 en
  :15/:30/:45, 0.5 tras un refresh manual, 9.5/11 y 0.5/11 en el tramo nocturno.
- `UsdtPayloadParsingTest`: mediana y caso de oferta atípica.
- `PaymentProfileTest`: share con prefijo J.
- Suite completa y `assembleRelease` verdes.
- En el Redmi: a las 10:59:28 la barra mostraba 00:32 restantes (casi vacía);
  pendiente confirmar el reinicio lleno a las 11:00 y el pill J.

### L5 — Tarjeta compacta, switch de imagen y retiro de Zelle (2026-11-12)

Pedido del usuario (resumen del pedido, sin cita textual):

- La tarjeta de compartir tasa + monto + datos de pago sale muy grande;
  mejorarla estéticamente y compactarla.
- Agregar un switch en Ajustes para elegir si se comparte con imagen o solo
  texto; el usuario decide.
- Borrar Zelle de los métodos y perfiles de pago.
- El dropdown de bancos ya debe quedar compacto y scrollable.
- No commitear, pushear ni bumpear versión sin aprobación explícita.
- Borrar el perfil de prueba y los archivos temporales del teléfono al terminar.

Decisiones:

- La preferencia se llama `shareAsImageEnabled`, default `true` para conservar
  el comportamiento actual. El switch vive en PAGOS, después de "Moneda
  favorita".
- La tarjeta nueva tiene ancho fijo 1080 y alto dinámico 760–1080, con panel
  propio para los datos de pago. El número se ajusta al ancho disponible.
- Zelle se elimina del enum/modelo/UI. El codec decodifica entrada por entrada
  para descartar solo los perfiles Zelle viejos sin perder los demás.

Evidencia:

- Suite unitaria: 416 tests, 0 fallos. Nuevos: `ShareImagePreferenceTest` (3) y
  el caso de lista mixta con Zelle en `PaymentProfileCodecTest` (7).
- `assembleRelease` verde; APK 49.046.654 bytes, SHA-256
  `954efe510a4d1c9293908bb368d87013638a6ee7c7956ef7fbc86a64342982aa`.
- En el Redmi `c3228f2a`: Ajustes muestra "Pago móvil y cuenta de banco" y el
  switch "Compartir como imagen"; el selector de perfiles solo ofrece Pago
  móvil y Cuenta de banco.
- Tarjeta nueva compartida a WhatsApp "Yo (Tú)" con USD 20,00 / Bs 18.088,97:
  se ve compacta, con panel de datos de pago y sin el vacío vertical anterior.
- Con el switch apagado, el chooser muestra "Compartir texto" y solo el
  caption, sin miniatura.
- Switch devuelto a activado; perfil "Prueba Dolita" eliminado; `/sdcard/erp_*`
  y `/sdcard/wa_*` borrados.
- Sin commits, sin push y sin bump de versión.
- Mirror de Engram pendiente: el servidor rechaza el proyecto detectado como
  ruta (`invalid_project`); el documento local queda como fuente de verdad.

### L6 — Teclado y handle al abrir Ajustes desde la calculadora (2026-11-12)

Reporte del usuario:

> "sabes que el teclado se bugea, cuando estas en la calculadora y le das al
> boton de ajustes el teclado sigue permaneciendo ahi, siquieres mira como esta
> para veas que es cierto"

> "tambien permanece la bolita que muestra donde estas parado, eso lo soluciona
> de la misma manera?"

Diagnóstico:

- La calculadora sigue compuesta debajo del overlay de Ajustes, así que el
  `TextField` de USD conserva el foco y la conexión con el IME. El teclado y el
  handle del cursor (la "bolita" azul) se dibujan sobre Ajustes.

Fix:

- `DolarScreen` obtiene `LocalFocusManager` y
  `LocalSoftwareKeyboardController`. `openSettings()` y
  `openPaymentProfiles()` hacen `clearFocus(force = true)` y `hide()` antes de
  mostrar el overlay.

Evidencia:

- Reproducido antes del fix: teclado abierto y handle azul visibles sobre
  Ajustes.
- Después del fix, en el Redmi `c3228f2a`: `mInputShown=false` y sin handle al
  abrir Ajustes.
- Al volver a la calculadora, tocar el campo USD vuelve a abrir el teclado
  (`mInputShown=true`).
- Suite unitaria y `assembleRelease` verdes. Sin commit, sin push y sin bump.

### L7 — Animación de apertura (2026-11-12)

Pedido del usuario:

> "puedes hacer algun tipo de animacion cuando abres la aplicacion para ocultar
> los pocos segundos que tarda cargando"

Decisiones:

- La cortina cubre el arranque en frío, no "la carga": la tasa cacheada se
  pinta antes del primer frame, así que preguntar por el estado "todavía
  cargando" salteaba la animación justo cuando el usuario está mirando el
  splash del sistema.
- Mínimo 900 ms (para que la marca no parpadee un solo frame) y máximo 3 s
  (pasado ese punto, el skeleton honesto toma el relevo).
- La detección de "app abierta" la da el proceso, no `savedInstanceState`:
  al relanzar una app killada Android restaura el estado de la tarea y un
  arranque en frío llega con bundle no nulo, indistinguible de una rotación.

Implementación:

- `OpeningScreen`: moneda con órbita, wordmark "Dolita", "Actualizando la
  tasa" y barra de progreso con brillo viajero. Todo con los tokens del tema
  (acento, superficie), así que sigue a cada paleta, color dinámico y AMOLED.
  Respeta "quitar animaciones" del sistema.
- `openingVisible` + `OpeningStateTest`: la regla de visibilidad queda fijada
  en 6 casos (RED observado antes de implementar).
- `MainActivity.firstActivityOfProcess`: marca el primer arranque del proceso.
- `Theme.ERP` con `android:windowBackground` = `@color/splash_background`
  (blanco de día, grafito de noche): el splash del sistema deja de salir gris.

Evidencia:

- Suite unitaria 422 tests, 0 fallos.
- `assembleRelease` verde; APK 49.063.266 bytes, SHA-256
  `5ff5cd299bdc935fb629cbe703ef01bbacec8bb1ca7f1165d2c3933c1d4d60bc`.
- En el Redmi: splash del sistema oscuro y cortina visible a opacidad completa
  (moneda con la órbita, "Dolita", "Actualizando la tasa" y la barra con el
  brillo viajero).
- Volver desde segundo plano no repite la animación: la actividad no se
  recrea y las ocho capturas seguidas muestran el contenido directo.
- Temporales de la verificación borrados del teléfono (`/sdcard/*.png` de
  prueba y `start.mp4`); quedó intacto el archivo del usuario
  "pedido movil.mp4".
- Sin commit, sin push y sin bump de versión.

### L8 — Ventana del creador y ajuste de la animación (2026-11-12)

Pedido del usuario:

> "puedes hacer algun tipo de animacion cuando abres la aplicacion para ocultar
> los pocos segundos que tarda cargando" (animación, ya entregada en L7)

> "sobre la animacion cuando abres la aplicacion quiero que la edites y le
> quites la barra de carga y el aro que esta dando vueltas al rededor"

> "quiero que al final de la pagina de las distintas tasas salga "Hecho por
> @yournelvi""

> "quiero que salga un boton que muestre una informacion en una ventana
> emergente ... sale un circulo como para poner una imagen"

> "y tambien quiero que este debajo de lo que te dije de "hecho por
> @yournelvi" con un boton que diga conocenos"

> "y quiero que salga una ventana asi despues de que el usuario tenga mas de un
> dia usando la app y que le aparezca de forma aleatoria una sola vez al dia"

> "mejor ponlo que se vea una sola vez al dia la segunda vez que abre la
> aplicacion al dia"

> "pon en la ventana en vez de "sobre el creador" ponle como algo "apoya al
> creador del Dolita""

> "recuerda que diga que los siga en el perfil de instagram y en el perfil de
> github y que le den una estrella al proyecto" / "en vez de proyecto que sea
> al repositorio"

Decisiones:

- El aviso automático NO es aleatorio: el usuario pidió que salga en la
  segunda apertura del día, así que la regla es determinista. La primera
  apertura del día es el momento en que el lector quiere la tasa; la segunda
  es cuando ya se instaló.
- "Más de un día usando la app" se mide con la **fecha de instalación del
  paquete**, no con la primera apertura tras la actualización: si no, la
  ventana tardaría un día extra en llegarle justamente a quien la merece.
- Una apertura manual ("Conócenos") también quema el día: si el usuario ya
  la vio, que no le vuelva sola un rato después.
- Las aperturas se cuentan en `MainActivity.onStart`, no en la composición:
  volver desde segundo plano es abrir la app; rotar el teléfono no lo es.
- Los logos del diálogo son los que ya tenía la app (`ic_instagram` con su
  color, `ic_github` teñido con el tema). GitHub apunta al perfil y la estrella
  al repositorio.

Evidencia:

- `CreatorPromptTest` con 6 casos (primer día de uso, primera apertura,
  segunda apertura, una vez por día, día nuevo), RED observado antes de
  implementar.
- Suite unitaria 428 tests, 0 fallos. `assembleRelease` verde; APK
  49.100.130 bytes, SHA-256
  `61e89b553e05aad90e34e64ceca17aa4bd957b520c03cfeadbc63070f3641ab6`.
- En el Redmi: pie de página con "Hecho por @yournelvi" y el botón
  "Conócenos"; la ventana muestra el título "Apoya al creador de Dolita",
  "¡Hola! 👋", las filas "Mi perfil de Instagram" y "Mi perfil de GitHub",
  "Seguirme en Instagram", "Dame una estrella al repositorio ⭐" y el cierre.
- El aviso automático se verificó con un build temporal que simulaba un
  usuario con más de un día de uso: la ventana aparece sola en la apertura
  que corresponde, sin que nadie toque nada. El build temporal se revirtió
  antes de publicar.
- Pendiente: el avatar es un marcador de posición. La imagen adjunta en el
  chat no queda guardada ni en disco ni en el almacenamiento de la sesión, así
  que hace falta el archivo original para ponerla.
- Sin commit, sin push y sin bump de versión.

### L9 — Release 1.31.1 publicado (2026-11-12)

Pedido del usuario:

> "ok ahora cambia la version de la aplicacion por la 1.31.1 y en los ajustes
> tambien y sube el release si todo esta bien para que los demas ya actualicen"

> "pero cambia en el codigo la version de la aplicacion tambien"

Publicación:

- `versionCode` 1019015 → 1019016 y `versionName` "1.31.0" → "1.31.1" en
  `app/build.gradle.kts`, el único lugar donde se escribe la versión. Ajustes
  la lee de `BuildConfig.VERSION_NAME`, así que "en los ajustes también"
  sale solo.
- Los previews del diálogo de actualización se dejaron en 1.31.1 para que
  siguan mostrando una actualización coherente y no la versión instalada.
- Commits: `7ab691c` con todo el trabajo de la feature y `5ff564c` con el
  bump, siguiendo la convención del repo (el tag va sobre el commit de bump).
- Tag `v1.31.1` sobre `5ff564c`, rama `stabilize-release-readiness` pusheada.
- Release "Dolita 1.31.1" con el APK adjunto como `Dolita-1.31.1.apk`.

Verificación:

- La firma del APK es la misma que la de la 1.31.0 (certificado SHA-256
  `2c460f11…efe7c`): se instala encima sin desinstalar ni perder datos.
- El release publicado expone `tag_name`, asset y `digest`
  (`sha256:ea977e91…22bb945b47`), que es exactamente lo que el actualizador
  necesita para habilitar la descarga dentro de la app.
- Probado en un teléfono ajeno: la actualización se descargó y se instaló
  desde el propio diálogo.
- Suite unitaria 427 tests, 0 fallos.
- APK final 49.563.286 bytes, SHA-256
  `ea977e91e997afbac6a233de6f963e00ee74f9fa4c23ed94e332af22bb945b47`.
- El avatar real quedó en `app/src/main/res/drawable/creator_avatar.png`
  (copia de `Escritorio/Nueva carpeta/imagen del perfil.png`).

### L10 — Aviso sin notificación y marcos del panel de sugerencias (2026-11-13)

Pedido del usuario:

> "puedes incluir que mande un notificaion?"

> "que solo aparezca en la pagina de inicio, que no mande la notificacion, pero
> que este consultando para saber si esta actualizando, lo habias puesto cada
> cuanto tiempo?"

> "sabes que el panel de sugerencias sale como que muy opaco con la opcion de
> amoled sera que le puedes poner como unos marcos asi como los del tema para
> que se logre diferenciar"

Decisiones:

- La primera idea (una notificación que al tocarla abría la app con el chequeo
  forzado) se descartó: el usuario pidió que el aviso viva en la pantalla de
  inicio. Un aviso de actualización interrumpe a quien no pidió nada, y la app
  es el lugar donde la versión se puede explicar e instalar.
- La consulta en segundo plano se conserva: el worker `UpdateCheckWorker` corre
  cada 2 horas y solo recuerda la versión publicada (`knownNewerVersion`). La
  home la ofrece al abrir, sin esperar la ventana del chequeo. La API de
  GitHub no se toca en el worker: la pregunta barata sigue siendo el redirect
  de la página de releases.
- La ventana del chequeo al abrir la app sigue en 2 horas
  (`UpdateCheckInterval.FREQUENT`); el storage key sigue siendo `"daily"` para
  no resetear la elección ya guardada.
- El marco del panel de sugerencias: en AMOLED todas las superficies son
  `#000000`, así que el hairline del tema (7% de blanco) desaparece. Se agrega
  `floatingFrameColor()` al tema (hairline del tema, reforzado en AMOLED) y se
  aplica al panel flotante y a las pastillas no seleccionadas.

Implementación:

- `UpdateCheckWorker`: consulta y recuerda; ya no notifica.
- `UpdatePreferences`: `notifiedVersion` → `knownNewerVersion`.
- `UpdateChecker`: se saca `shouldNotifyUpdate`; entra `UpdateCheckTrigger`
  (Automatic / Background / Manual) y `hasNewerVersionKnown`.
- `NotificationHelper`: se borran el canal de actualizaciones, la notificación y
  el extra del tap.
- `MainActivity` y `DolarScreen`: se borra el camino de la notificación; el
  diálogo se ofrece desde la home.
- `Theme.kt`: `LocalIsAmoledTheme`, `isAmoledTheme()` y `floatingFrameColor()`.
- `CalculatorCard.kt`: el panel y las pastillas usan el marco visible.

Evidencia:

- Suite unitaria 447 tests, 0 fallos (3 casos nuevos de
  `hasNewerVersionKnown`, 5 de notificación retirados).
- El worker respeta el intervalo elegido en Ajustes: usa el mismo
  `shouldCheckForUpdate` y el mismo timestamp que el chequeo de la app, así que
  "cada semana" se consulta una vez por semana y un chequeo reciente no se
  repite.
- Pendiente: la captura en el dispositivo (el Redmi se desconectó del USB) y
  el release 1.31.2, que sigue sin autorización del usuario.
- El mirror de este documento en Engram sigue pendiente: el servidor resuelve
  el proyecto con la ruta (`invalid_project`) y rechaza las escrituras.
- Sin commit, sin push y sin bump de versión.

### L11 - La alta precisión no llegaba a la calculadora (2026-11-16)
Pedido del usuario: "revisa lo de la alta precision, ya que en la calculadora no
se muestra".

Causa: `CalculatorCard` no recibía `highPrecision` —el call site en
`DolarScreen.kt` lo omitía— y su `formatCalc()` privado fijaba
`setScale(2, RoundingMode.HALF_UP)`. La tarjeta destacada, las filas de
cotización y los dos textos de compartir ya respetaban el ajuste; la calculadora
no. Por eso en la misma pantalla se leía `Bs 914,0218` arriba y
`1 USD = 914,02 Bs` en la calculadora.

Implementación:

- `CalculatorCard.kt`: `formatCalc(value, fracDigits)` (ahora `internal`) usa
  los decimales que recibe; `CalculatorCard` acepta `highPrecision` y calcula
  `rateDigits = if (highPrecision) 4 else 2`.
- `DolarScreen.kt`: la llamada pasa `highPrecision = highPrecision`.
- `CalculatorRateFormatTest.kt`: 4 tests nuevos (2 decimales por defecto, 4 con
  alta precisión, redondeo desde el quinto decimal, separador de miles).

Evidencia:

- RED observado: el test no compilaba contra la API anterior ("Cannot access
  'fun formatCalc(value: Double)': it is private in file").
- GREEN: 453 tests, 0 fallos.
- `assembleRelease` verde (1.31.1, versionCode 1019016); el APK quedó instalado
  en el Redmi.
- Confirmado en el Redmi `c3228f2a` el 2026-11-19: con "Alta precisión" activa
  la tarjeta muestra `Bs 917,7751`, promedio `Bs 917,7751`, anterior
  `Bs 916,6477`, cambio `+1,1274 Bs` y la calculadora `1 USD = 917,7751 Bs`.
  Con el switch apagado vuelve a dos decimales.
- Sin commit, sin push y sin bump de versión.

### L12 - Verificación en dispositivo pendiente y entorno de Gradle (2026-11-19)

Pedido del usuario: "continua lo de la sesion anterior".

Hecho:

- Confirmado en el Redmi `c3228f2a` el arreglo de alta precisión (L11) y los
  marcos AMOLED del panel "Monto rápido" (T19).
- Suite unitaria: 453 tests, 0 fallos.
- Build temporal 1.31.0 (`versionCode 1019015`) compilado para forzar el aviso
  de actualización en la home, porque el teléfono ya corre la 1.31.1 y no hay
  nada más nuevo publicado. Antes de instalarlo el teléfono se desconectó del
  USB. El APK temporal quedó en
  `%TEMP%\opencode\Dolita-1.31.0-temp.apk` y `app/build.gradle.kts` volvió a
  `1019016` / `"1.31.1"` sin commitear.
- El entorno de Gradle de esta máquina no arranca con el JBR del kotlin-lsp
  (`jlink` no existe ahí): el daemon lo elige porque
  `gradle/gradle-daemon-jvm.properties` pide Java 25 y ese JBR es el único
  detectado. La forma que funciona:

  ```powershell
  $env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
  .\gradlew.bat "-Porg.gradle.java.installations.auto-detect=false" `
    "-Porg.gradle.java.installations.paths=C:\Program Files\Android\Android Studio\jbr" `
    testDebugUnitTest
  ```

Pendiente:

- Decisión del usuario: commit, push y bump a 1.32.0.

### L13 - Aviso capturado en la home y release 1.31.2 (2026-11-19)

Pedido del usuario:

> "pero ya la app estara en la 1.31.2 para hacer el git de github revisa antes
> de publicar"

Captura de T18b:

- El build temporal de 1.31.0 con la versión real del repo como versionCode
  (1019016) entra como actualización, sin el bloqueo de downgrade de Android.
- La ventana de 2 horas ya estaba quemada por el chequeo de las 12:34, así que
  el build temporal forzó el chequeo al abrir (una línea, revertida después).
- En el Redmi el diálogo "Actualización disponible · Dolita 1.31.1" aparece
  sobre la pantalla de inicio sin tocar Ajustes: "Tenés instalada la versión
  1.31.0", tamaño del APK, aviso de SHA-256 y Play Protect, notas del release,
  "Ver release", "Descargar" y "Más tarde".
- Ninguna notificación: `dumpsys notification` no tiene canal de
  actualizaciones y el único aviso activo es el horario de USDT.

Publicación 1.31.2:

- `versionCode` 1019016 → 1019017 y `versionName` "1.31.1" → "1.31.2" en
  `app/build.gradle.kts`, el único lugar donde se escribe la versión.
- Esta versión arrastra: el aviso de actualización en la home sin notificación
  (T18b), los marcos AMOLED del panel de sugerencias (T19) y la alta precisión
  en la calculadora (L11).
- Verificación: suite 453 tests, 0 fallos; `assembleRelease` verde; APK
  49.579.670 bytes, SHA-256
  `a0b38cb3e683edc61b80ec72e04478b9410f2c2d1eb22e27695102872f13a9fd`;
  firmado con el mismo certificado que la 1.31.1 (`2c460f11…efe7c`), así que se
  instala encima. En el Redmi: Ajustes muestra "Versión 1.31.2" y el aviso de
  actualización ya no aparece porque no hay nada más nuevo.

Release publicado:

- `798c867` feat: aviso de actualizacion en la home, marcos AMOLED y alta
  precision (12 archivos, +561/−17).
- `16c2de7` chore: bump version to 1.31.2, con el tag `v1.31.2` encima.
- Rama `stabilize-release-readiness` y tag pusheados a `github`.
- Release público: https://github.com/YourNelvi/Dolita/releases/tag/v1.31.2
  con el asset `Dolita-1.31.2.apk` (49.579.670 bytes, `digest`
  `sha256:a0b38cb3…3a9fd`, igual al APK local).
- El asset se subió primero como `app-release.apk` porque `gh` con
  `archivo#etiqueta` cambia la etiqueta pero no el nombre; se reemplazó por
  `Dolita-1.31.2.apk` para que coincida con las versiones anteriores.
- `master` sigue en `a4478de`: el fast-forward de la rama y la limpieza del APK
  temporal quedan a decisión del usuario.

### L14 — Compartir sin datos de pago, alta precisión por tasa y aviso de fin de semana (2026-12-01)

Pedido del usuario:

> "que te hace falta terminar"

y antes:

> "ok actualiza la version a la 1.31.3 y cambia el texto de la configuracion
> para que este a la par y crea el release"
> "me das el apk para colocarlo de vez en el mega"

Cambios:

- La tarjeta PNG ya no lleva datos de pago. `ShareCard.payment` se eliminó junto
  con la banda del renderer y `ShareContent.closing` desapareció: el caption
  termina en el bloque de pago (o en la cifra cuando no hay perfil).
- `PaymentProfile.shareLines()` imprime hechos etiquetados (CI/Documento,
  Teléfono/Cuenta) y deja fuera el nombre del titular.
- El selector de perfiles muestra cada cuenta en una fila con marco, agrupada
  por tipo; en AMOLED el marco es lo único que separa una fila de otra.
- "Alta precisión" pasó de switch a elección por tasa (Dólar, Euro, USDT) con
  scope persistido en texto y migración del booleano viejo. Diálogo de tres
  casillas, "Listo" para cerrar.
- La elección de precisión ahora llega a la lista de Cotizaciones, que tenía el
  parámetro pero imprimía siempre 2 decimales.
- Se agregó el aviso de fin de semana en "Consultar por fecha".
- La fila de Ajustes muestra el valor a la par del título y la descripción
  quedó en "Cuatro decimales en las tasas que elijas".
- Los dos errores de `lintDebug` eran de `@Preview` preexistentes
  (`ViewModelConstructorInComposable`): se silenciaron en las previews.

Verificación:

- `HighPrecisionTest` (15 tests), suite completa 476 tests, 0 fallos.
- `lintDebug` sin errores (0 errors, 91 warnings, 1 hint); `assembleRelease`
  verde.
- En el Redmi `c3228f2a`: scope "Dólar, USDT" persiste tras reiniciar; Dólar
  `Bs 930,0032`, Euro `Bs 1.012,51`, USDT `Bs 1.068,2000`; el aviso del
  calendario se ve completo; Ajustes muestra "Versión 1.31.3".
- APK de release firmado con el mismo certificado `2c460f11…efe7c`.

Defectos conocidos corregidos:

- El campo de umbral de alertas pierde la coma decimal al tipear: helper puro
  `AlertThresholdText` (sanitize/parse/format); la coma es el separador visible
  y el punto se acepta al tipear. `AlertThresholdTextTest`, 13 tests.
- Dos instancias de `FileHistoryStore` comparten el mismo `.tmp`: un `Mutex` por
  directorio (process-wide) y un `createTempFile` por escritura. La prueba de
  concurrencia era RED con `AccessDeniedException` sobre `rates-2026.json.tmp`.
- Un fallo de `applyQuotes` deja `loading = true` para siempre: devuelve
  `Boolean` y `load()` trata `false` como fallo. Sin test JVM: el ViewModel
  necesita `Application`.
- Suite completa 491 tests y `lintDebug` en verde.

Aviso de "próxima tasa" (defecto reportado el 2026-12-01):

- Síntoma: el aviso solo aparecía al abrir la app.
- Causa: `DolarViewModel.applyQuotes` también posteaba el aviso, y
  `NotificationState.markIfChanged` graba antes de postear. Abrir la app después
  de que BCV publica marcaba la tasa como avisada, así que el worker de las
  19:00 la encontraba "already announced" y la saltaba.
- Fix: el aviso queda solo en `FetchQuotesWorker`; la pantalla ya muestra la
  tasa futura. En el Redmi, forzar el job de la mañana lo reencoló a las 08:00
  (job 296 -> 300): el camino JobScheduler -> WorkManager -> worker funciona, y
  el job de las 19:00 sigue armado. La notificación horaria de USDT en la
  bandeja confirma que los workers entregan avisos con la app cerrada.
- Suite completa y `lintDebug` en verde.

Release publicado:

- `4f096de` feat: compartir sin datos de pago, alta precision por tasa y aviso
  de fin de semana (25 archivos, +1171/−364), con L14.
- Commit `chore: bump version to 1.31.3` con el tag `v1.31.3` encima.
- Rama `stabilize-release-readiness` y tag pusheados a `github`.
- Release público: https://github.com/YourNelvi/Dolita/releases/tag/v1.31.3
  con el asset `Dolita-1.31.3.apk` (49.597.982 bytes, `digest`
  `sha256:811b8538…d8d0`, igual al APK local).
- `master` sigue en `d3dca89`: el fast-forward de la rama queda a decisión del
  usuario.

Release publicado 1.31.4 (2026-12-02):

- `f74f663` fix: umbral con coma, historico concurrente, carga fallida y aviso
  de proxima tasa (6 archivos, +290/−40).
- Commit `edfe1ef` chore: bump version to 1.31.4 con el tag `v1.31.4` encima.
- Rama y tag pusheados a `github`.
- Release público: https://github.com/YourNelvi/Dolita/releases/tag/v1.31.4
  con el asset `Dolita-1.31.4.apk` (49.597.986 bytes, `digest`
  `sha256:56570f7e…3095`, igual al APK local).
- `master` sigue en `d3dca89`: el fast-forward de la rama queda a decisión del
  usuario.


