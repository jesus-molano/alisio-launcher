# Alisio: revisión de diseño y plan de lavado de cara

## 1. Diagnóstico general

- Hoy Alisio transmite un launcher serio y calmado: oscuro, con una sola tipografía protagonista, un acento muy controlado y placas sobrias. Se nota que tiene mucho oficio detrás.
- Puntos fuertes:
  - Casi no hay colores ni radios fuera de `ui/theme`, y el acento siempre se lee bien.
  - La forma de icono sale de una sola geometría.
  - Hay deshacer en casi todo y vistas previas reales en Ajustes.
  - TalkBack, los 48 dp y los textos en/es están por encima de lo normal.
  - Ranking, Trazo, Zonas y el Interior de app son técnicamente sólidos.
- Lo que impide que se sienta perfecta es que muchas cosas existen pero no se ven. Desinstalar desde la barra ya funciona, pero solo al mantener pulsado. Tocar un icono del dock no da ninguna respuesta. Varias placas de Ahora no tienen ni deshacer ni porqué.
- Hay textos que no dicen la verdad, y eso pesa más que cualquier detalle visual: el acceso a notificaciones dice «nunca las lee», y la bienvenida promete funciones que no enciende.
- La estética se ha quedado plana:
  - iconos rellenos de Material Icons de 2018;
  - acento y hora que cambian de golpe;
  - solo tres formas de icono;
  - un asa de hoja casi invisible (1,15:1);
  - Gemini con márgenes y grises propios.
- Personalizar tiene fondo, pero le faltan las opciones básicas de otros launchers: tamaño de icono, paquetes que tematicen todo, alineación de la hora, estilos guardados y volver a lo de serie.

## 2. Dirección de diseño propuesta

Principio general: **calma por defecto y vistosidad a elección del dueño**. Toda opción nueva se elige viendo una vista previa (`PreviewChoice` o `HomePreview`).

- **Color.** El acento sigue con sus cuatro usos. Ahora se funde al cambiar (`animateColorAsState`) y sale de una sola función para todas las actividades. Lo que más color da va detrás de opciones y lo decide el dueño (punto 5): acento propio con campo hex y colores recientes, acento que sigue al fondo, monocromo con acento y superficies AMOLED.
- **Tipografía.** Ninguna ranura de Material conserva su interletrado. Se crea un token `Caption` de 12/16 sp y `Numeral` lleva cifras tabulares (`tnum`). La hora gana alineación, formato de fecha y, más adelante, un fundido en las cifras que cambian (IDEAS §3.3).
- **Iconos.** Se pasa a Material Symbols Rounded de contorno, peso 300–400, con los mismos nombres de archivo. El relleno queda solo para el estado elegido. Cada concepto tiene su propio icono: la estrella solo para Gemini, uno propio para Ahora, para Escenas y para Permisos.
- **Placas y superficies.** Se mantiene una sola placa sin bordes. El asa usa un token `Handle` visible. Se añade una escala de huecos pequeños con nombre de papel (`IconLabelGap` de 6 dp, tokens de placa) para cambiar la densidad en un solo sitio. Hay placa opcional para el dock y placa de Zonas que sigue la opacidad del Inicio.
- **Movimiento y tacto.** Una sola respuesta de pulsado (`pressScale` a 0,94) en el dock, en Zonas y en Trazo. Las placas de Ahora aparecen con un fundido y reservan su alto, así que nada se mueve bajo el pulgar. Se añade el háptico «elegir» en teselas, chips y colores. Como opción: movimiento «Expresivo» con muelles (decisión 1).
- **Opciones nuevas que sostienen esta dirección:**
  - tamaño de icono;
  - qué hacer con las apps que el paquete de iconos no cubre;
  - formas extra;
  - alineación de la hora y formato de fecha;
  - densidad de las placas;
  - estilos guardados y «Volver a lo de serie»;
  - densidad, placa y orden de Zonas;
  - velo de la barra;
  - contador de no leídos;
  - gestos que se pueden asignar.

## 3. Arreglos que conviene hacer ya (en orden)

1. **Texto de privacidad falso.** «Nunca las lee» es mentira: Alisio lee el título y el texto. Hay que reescribir `settings_notification_access_on` y `_hint` en los dos idiomas (ajustes-textos-1).
2. **«En curso» admite avisos del sistema y no se puede quitar.** Hay que filtrar los paquetes que no tienen icono de inicio y añadir una X con deshacer y el porqué (inicio-1).
3. **La escena Coche puede quedar encendida sin coche elegido.** Al encenderla, abrir el selector de dispositivo, mostrar el aviso y contarla como incompleta en la portada (flujos-secundarios-4).
4. **La bienvenida concede permisos sin encender nada.** Hay que encender la pieza al conceder, con el patrón de `askNowPermissions`. Corregir también el texto de la pausa (flujos-secundarios-1, flujos-secundarios-7).
5. **Apartar el reproductor no tiene deshacer.** Añadir una UndoBar que reanude la música; pausar sigue siendo la decisión del dueño (inicio-2).
6. **El dock no responde al toque.** Crear `pressScale` y comprobar que sigue funcionando con el dock movible (sistema-visual-1).
7. **Una errata muy usada gana a una coincidencia exacta y se queda con Enter.** Ordenar primero por nivel de coincidencia y añadir un test email/gmail (busqueda-6).
8. **La actividad se recrea con cada cambio de modo oscuro.** Añadir `uiMode` a `configChanges` y probarlo en el S26 (accesibilidad-pulido-4).
9. **«Respuestas rápidas» nombra dos funciones** en español. Renombrar `settings_inline_answers` (ajustes-textos-3).
10. **El rechazo del diálogo de inicio no avisa**, y «Saltar» también se salta ese paso. Mostrar «Reintentar» en la UndoBar y hacer que Saltar lleve al paso HOME (flujos-secundarios-3, flujos-secundarios-2).
11. **`animationsOn()` no se entera de los cambios.** Usar un ContentObserver; afecta también al arrastre del dock (sistema-visual-11 = accesibilidad-pulido-5).
12. **Detalles menores:**
    - paquete de iconos desinstalado sin ninguna tesela marcada (personalizacion-13);
    - la pausa salta de sitio al llegar el dato; reservar el sitio solo con `pauseStats` encendido y acceso a uso (flujos-secundarios-5);
    - pieza «Música» y «Reanudar» a la vez (inicio-7);
    - lectura de paquetes de iconos en el hilo principal (personalizacion-12);
    - avisos de lint (accesibilidad-pulido-7).

## 4. Plan por entregas

### E1 · Confianza (arreglos)
- **Objetivo:** que todo lo que la app dice y hace sea verdad y tenga respuesta.
- **Cambios:**
  - textos: ajustes-textos-1, ajustes-textos-3, flujos-secundarios-7, ajustes-textos-12;
  - lógica: inicio-1, inicio-2, flujos-secundarios-4, busqueda-6, accesibilidad-pulido-4, sistema-visual-11 / accesibilidad-pulido-5, personalizacion-13, inicio-7, personalizacion-12, accesibilidad-pulido-7.
  - Pendiente de accesibilidad-pulido-7: el BOM de Compose sigue en 2026.09.00. Con 2026.12.00 (Material 3 1.5.0) ya no existe el `Slider` con `value`, `thumb` y `track` que usa `ui/components/ColorSlider.kt`: solo queda el que recibe un `SliderState`. La subida va aparte, con esa migración y probada en el teléfono.
- **Esfuerzo:** M.
- **Qué se verá distinto:**
  - «En curso» tiene X y porqué;
  - el reproductor ofrece deshacer;
  - Coche avisa de lo que le falta;
  - Enter abre lo que se ha escrito;
  - no hay parpadeo al cambiar el modo del sistema.

### E2 · Acciones de app en todas partes (lo que pidió el dueño)
- **Objetivo:** desde la barra, Trazo y Zonas se puede hacer cualquier cosa con una app, no solo abrirla.
- **Cambios:**
  - botón «Opciones de X» de 48 dp en la fila de app, usando el hueco `actions` de ItemRow; necesita el icono nuevo `ic_more_vert`; opción `Prefs.searchAppOptions` con vista previa (busqueda-1 = accesibilidad-pulido-1);
  - verbos «desinstalar X» e «info X» en la barra (accesibilidad-pulido-1, parte 2);
  - fila de acciones rápidas bajo la cabecera del Interior: Ficha, Play Store, Ocultar, Desinstalar (apps-zonas-1);
  - nuevas filas «Ver en Play Store», «Compartir» y «Notificaciones». Play Store solo si el instalador es Play, según `getInstallSourceInfo` (busqueda-3 = accesibilidad-pulido-2);
  - «Pausa antes de abrir» en el Interior (apps-zonas-10);
  - mantener pulsado un acceso directo abre el Interior de su app (busqueda-4);
  - accesos propios de la app bajo el mejor resultado; hay que sacar `rememberOwnShortcuts` a un sitio común (busqueda-2);
  - mantener en Trazo abre el Interior; `longPressTimeoutMillis` sale de `LocalViewConfiguration` (inicio-4);
  - la acción de TalkBack «Mover a otra isla» abre el paso Isla, y la pista de Zonas dice que mantener también abre las opciones (apps-zonas-11).
- **Esfuerzo:** M.
- **Qué se verá distinto:** un botón ⋮ visible en la barra, Desinstalar y Play Store arriba del Interior, y mantener en Trazo abre el menú.

### E3 · Sistema visual base (el lavado de cara transversal)
- **Objetivo:** un lenguaje visual único, más ligero y actual.
- **Cambios:**
  - iconos Material Symbols de contorno y un solo icono para la noche (sistema-visual-2);
  - acento animado mediante un CompositionLocal. Hay que pasar el color a `highlight()` de SearchScreen. Una sola función de acento para MainActivity y PinShortcutActivity (sistema-visual-3, flujos-secundarios-15);
  - `Caption` y fin del interletrado de Material (sistema-visual-7);
  - Gemini con tokens y un componente `GeminiMark`. Hay que resolver la contradicción entre DISENO §2.5 y :346 (sistema-visual-8);
  - escala de huecos pequeños y tokens de placa. No duplicar `LabelGap` ni `Outset` (sistema-visual-9, inicio-9);
  - asa visible con token `Handle` (sistema-visual-10);
  - `tnum` en `Numeral` (sistema-visual-14);
  - rastro de dibujo suavizado, sin la punta en acento salvo que lo decida el dueño (sistema-visual-12);
  - háptico «elegir» (sistema-visual-13 = accesibilidad-pulido-6, solo la parte de `select`);
  - iconos de portada propios y estrella solo para Gemini. `HomeScreen.kt:2264` también la usa (ajustes-textos-14, ajustes-textos-4);
  - DISENO §6.1 al día con las medidas de las piezas (inicio-8).
- **Esfuerzo:** M–L.
- **Qué se verá distinto:** iconos más finos en todas las pantallas, colores que se funden, Gemini integrado, hojas con asa visible y vibración al elegir.

### E4 · Iconos a medida
- **Objetivo:** el elemento más visible del Inicio, totalmente personalizable.
- **Cambios:**
  - tamaño de icono Compacto, Normal o Grande. Hay que pintar los bitmaps a 52 dp × la escala máxima, redondear a tamaños pares y vaciar la caché al cambiar (personalizacion-1);
  - los paquetes tematizan también las apps que no cubren (iconback, iconmask, iconupon y scale), con la opción «Apps fuera del paquete» (personalizacion-2 = apps-zonas-4);
  - formas nuevas: Cuadrada primero; Gota y Galleta después, con geometría por esquina y una regla para rectángulos no cuadrados, más sus tests (personalizacion-10, sistema-visual-4);
  - fila «Conseguir paquetes de iconos» cuando no hay ninguno instalado (personalizacion-12);
  - insignia del perfil de trabajo o del doble perfil, y desinstalar con `EXTRA_USER` si la prueba en el S26 sale bien (apps-zonas-2);
  - caché de bitmaps por clave para no repintar ni volver a leer el paquete en cada actualización (apps-zonas-3).
- **Esfuerzo:** L.
- **Qué se verá distinto:** iconos más grandes o más pequeños, paquetes coherentes en todo el teléfono, más formas y las copias del perfil de trabajo marcadas.

### E5 · Inicio pulido
- **Objetivo:** las seis placas de Ahora se comportan igual, y la «seña» del Inicio se puede personalizar.
- **Cambios:**
  - placa de respuesta con deshacer, porqué y «No ofrecer respuestas de esta app» (inicio-3);
  - fundido y alto reservado en el sitio de Ahora, sin animar el tamaño (inicio-6);
  - presupuesto de alto para que la hora y el pie no se pisen (inicio-5);
  - deshacer al salir de una escena (inicio-13);
  - formato de fecha y alineación de la hora; centrar depende de la decisión 4 (personalizacion-7 = inicio-12);
  - densidad de las placas (inicio-12);
  - app propia para la hora y la fecha, y aviso si falla (inicio-10);
  - placa opcional para el dock, quitando la sombra de los nombres (personalizacion-15);
  - contador de no leídos; el recuento ya existe y cuenta notificaciones, no mensajes (personalizacion-14);
  - gestos asignables. Hay que tocar `GestureOptions` y la respuesta visual de cada gesto (inicio-11).
- **Esfuerzo:** L.
- **Qué se verá distinto:** el pie no salta, la fecha es corta u oculta, el dock puede llevar placa, los avisos muestran un número y los gestos hacen lo que el dueño elige.

### E6 · Barra y Zonas
- **Objetivo:** la barra como centro de acciones, y Zonas coherente con el Inicio.
- **Cambios:**
  - **Barra:**
    - un número escrito ofrece llamar y encuentra al contacto; vigilar el choque con la calculadora (busqueda-8);
    - «Quitar de Recientes», también para personas (busqueda-5);
    - el teclado se esconde al desplazar (busqueda-10);
    - más ajustes del sistema, solo los que faltan de verdad (busqueda-12);
    - UndoBar en lugar de Toast, nota guardada con deshacer y un aviso de fallo con acción. Hay que ampliar `UndoState` para avisos sin deshacer (busqueda-9, apps-zonas-12);
    - tarjeta de persona con Favorita, Copiar número y Compartir (flujos-secundarios-11);
    - medir el coste por tecla antes de optimizar (busqueda-14).
  - **Zonas:**
    - puntos de no leído (apps-zonas-5);
    - densidad, placa y orden A-Z (apps-zonas-6, apps-zonas-7);
    - reordenar islas: la columna `position` ya existe y no hace falta migración. Renombrar las islas fijas y opción «Mostrar Dev» (apps-zonas-8);
    - aviso al soltar en Diario o en una pila (apps-zonas-9, variante mínima);
    - guardar el nombre de la isla con debounce (apps-zonas-13).
  - **Velo de la barra:** depende de la decisión 4 (busqueda-11).
- **Esfuerzo:** L.
- **Qué se verá distinto:** la barra sirve de marcador, Recientes se limpia, Zonas tiene puntos de no leído y un orden estable, y las islas son translúcidas si se eligen.

### E7 · Ajustes claros y buscables
- **Objetivo:** cada opción se encuentra, se entiende y se puede deshacer.
- **Cambios:**
  - página propia «Ahora», sacada de Inicio (ajustes-textos-8);
  - el grosor y el tamaño de la hora pasan a Aspecto; «Fondos que rotan» entra en el grupo Fondo (personalizacion-8);
  - buscador de ajustes con títulos reales, la opción que coincidió y ancla al grupo (ajustes-textos-9 = busqueda-7 = accesibilidad-pulido-3);
  - Permisos como inventario completo: registro de llamadas, ubicación precisa y el motivo de cada acceso (ajustes-textos-6, flujos-secundarios-12);
  - bienvenida y Permisos con las mismas filas (flujos-secundarios-8);
  - una sola fórmula para los requisitos; nombres del sistema solo tras verlos en el S26 (ajustes-textos-5, ajustes-textos-7);
  - nombres de grupo claros, subtítulos cortos con una Note para la privacidad, y glosario (ajustes-textos-2, ajustes-textos-11, personalizacion-11, ajustes-textos-10);
  - textos con formato en lugar de unir piezas en el código (accesibilidad-pulido-9);
  - estilos guardados, presets y «Volver a lo de serie» por página, con deshacer. Original y Guardar no dependen de ninguna decisión; los presets AMOLED y Vivo dependen de la decisión 2 (personalizacion-9 = ajustes-textos-13);
  - acento con campo hex y colores recientes (personalizacion-4, sin ampliar la paleta).
- **Esfuerzo:** L.
- **Qué se verá distinto:** escribir «teclado» o «acento» lleva a la opción exacta, Inicio cabe en un desplazamiento, aparecen estilos de un toque y Permisos dice qué usa cada cosa.

### E8 · Bienvenida, escenas, pausa y movimiento
- **Objetivo:** pulir los flujos secundarios y, si el dueño lo aprueba, dar más vida al movimiento.
- **Cambios:**
  - «Saltar» lleva al paso HOME y el rechazo del rol avisa (flujos-secundarios-2, flujos-secundarios-3);
  - Color del día en la bienvenida, con su propio degradado (flujos-secundarios-9);
  - paso del asistente sin asistentes, con una Note que remita a Ajustes (flujos-secundarios-10);
  - la pausa reserva su sitio y muestra un anillo de progreso al llegar a cero (flujos-secundarios-5, flujos-secundarios-6);
  - Escenas dice «Activa ahora» (flujos-secundarios-18);
  - copias con fecha y errores distintos para cada caso (flujos-secundarios-13);
  - compartir una nota avisa si se recorta, como mínimo (flujos-secundarios-14);
  - la muestra de «Fijar» deja de ser tocable; hay que ampliar ItemRow (flujos-secundarios-16);
  - fundido de cifras en la hora (sistema-visual-6, parte 1);
  - movimiento Expresivo, según la decisión 1 (sistema-visual-5);
  - nivel de vibración, opcional (accesibilidad-pulido-6);
  - índice de Trazo con letra grande; probarlo primero (accesibilidad-pulido-8);
  - repartir HomeScreen en piezas, como refactorización previa a E5 si se prefiere (accesibilidad-pulido-10).
- **Esfuerzo:** M–L.
- **Qué se verá distinto:** la primera experiencia cumple lo que promete, la pausa tiene un anillo y vibra al terminar, y las hojas aparecen con muelle si se elige Expresivo.

Quedan fuera del plan hasta comprobarlas en el S26: las apps archivadas (busqueda-13) y las horas de noche libres (flujos-secundarios-17, que contradice PLAN:1092).

## 5. Decisiones que solo el dueño puede tomar

1. **Movimiento «Expresivo» con muelles.** Contradice DISENO §2.7 y :261. *Recomendación:* sí, como opción. «Sereno» sigue de serie y se mantiene la regla de no animar en bucle.
2. **Superficies AMOLED y más acentos de serie.** Los dos tocan DISENO:76 («sin cambio»). *Recomendación:* sí a AMOLED como opción (Grafito o Negro), porque encaja con el panel del S26. Convierte `Plate`, `Fill`, `Scrim` y `ZonesVeil` en valores con estado y obliga a revisar el contraste del texto sobre el acento. Mantener los 4 acentos y sumar el campo hex y los recientes, que ya cubren la necesidad.
3. **Acento fuera de sus cuatro usos.** Afecta al monocromo con acento, al acento que sigue al fondo, a la punta del rastro y a la estrella de Gemini (DISENO:10 y :102). *Recomendación:* permitir el acento del fondo como interruptor; hay que fijar su prioridad frente al borrador, la calma y el color del día. Permitir también el monocromo con acento como opción. Declarar la estrella de Gemini como marca permitida. No poner la punta del rastro en acento.
4. **Translucidez y composición.** Incluye el velo en la barra (§6.3), la placa de Zonas que sigue al Inicio (DISENO:83) y la hora centrada (§6.1). *Recomendación:* sí a las tres, como opciones con el valor actual de serie. Dan la vistosidad pedida sin vidrio ni degradados. Hay que anotarlas en DISENO a la vez.
