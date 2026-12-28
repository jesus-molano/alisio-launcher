# Ajustes de Alisio: estructura final

Este documento fija el orden, los grupos y los nombres de Ajustes de Alisio. Sale de la propuesta «por frecuencia de uso» (la mejor puntuada por los jueces) con los injertos que ellos recomiendan. Manda sobre §6.9 de `docs/DISENO.md` en lo que toca a la estructura. Al implementarlo, §6.9 se actualiza y lo descubierto va a §11 de `docs/PLAN.md`.

Petición del dueño: «Que quede todo bien ordenado y legible y entendible» y «no que sean opcionales. Sino customizables. Que yo lo pueda poner como quiera».

Leyenda de las tablas:

- **[M]**: la opción cambia de sitio.
- **[R]**: la opción o el grupo cambia de nombre.
- **[N]**: opción, grupo o página nueva.
- **EN**: texto de `res/values/strings.xml`. En las filas sin [R] ni [N] manda el texto que ya existe en `strings.xml`; la columna solo lo orienta.
- **Prefs**: campo de `Prefs` (`data/settings/AlisioSettings.kt`). «—» quiere decir que la fila no guarda nada en `Prefs` (acción, enlace, requisito o dato de Room).

---

## 1. Principios

1. **Lo más usado, arriba.** La portada empieza por lo que el dueño personaliza a menudo (Aspecto, Iconos, Inicio, Dock). Lo que se configura una vez va debajo. Lo raro (Permisos, copia, bienvenida) va al final. Dentro de cada página rige la misma regla.
2. **Dos niveles como mucho.** Portada → página → grupos. No hay subpáginas. Las hojas solo eligen un valor (una app, un lugar, un color).
3. **Grupos cortos con nombres claros.** De 2 a 6 filas. Solo pasan de 6 las listas que crecen con los datos (piezas de Bajo la hora, islas propias, iconos propios, Permisos). Ninguna etiqueta de grupo repite el título de su única fila ni el nombre de la página.
4. **Cada opción en un solo sitio.** Un enlace a otra página no es una opción: es una fila de enlace que lleva a la fila real y la resalta. Una fila de requisito tampoco es una opción.
5. **Textos breves, en el lenguaje del dueño, en español y en inglés.** Una palabra tiene un solo sentido. «Fondo» se usa siempre como «el fondo de una pieza»: Fondo de pantalla, Fondo de la barra, Fondo del dock, Fondo de las islas. Lo que se pinta detrás de la barra abierta se llama «Detrás de la barra». El verbo de los accesos es «permitir», no «conceder».
6. **Elegir viendo el resultado.** Toda opción de aspecto se elige por su nombre, sobre el hilo, y su efecto se ve en la miniatura del Inicio (§8). Solo se elige sobre un dibujo lo que es una imagen.
7. **Personalizable, no opcional.** Cada página con valores de serie tiene «De serie» en la cabecera, con Deshacer. Aspecto tiene «Mis estilos» para guardar y recuperar un aspecto completo.
8. **El buscador lleva a la opción exacta.** Abre la página, desplaza hasta la fila y la resalta.
9. **La portada resume el estado.** Cada fila de página dice en una línea lo que no es de serie. Bajo la miniatura, una línea dice el estilo actual.
10. **Batería y permisos como hasta ahora.** Nada de esta estructura añade trabajo en segundo plano. Los accesos siguen detrás de su interruptor.

---

## 2. Portada

Miniatura del Inicio arriba (COVER, `hasPreview`, ancla TOP). Bajo la miniatura, una línea **[N]**: «Estilo: <nombre>» si el aspecto coincide con un estilo guardado o de serie, y si no, «Estilo propio» (EN «Style: <name>» / «Custom style»).

Regla general de resumen: una línea, piezas unidas con `list_separator` (traducible, no `joinToString(" · ")`), como mucho 3 piezas, solo lo que difiere de lo de serie salvo que se diga otra cosa. Si nada difiere, el texto de serie que dice cada fila.

| Orden | Grupo (ES / EN) | Página (ES / EN) | Icono | Regla de resumen |
|---|---|---|---|---|
| 0 | (sin título, solo si falta un acceso que una opción encendida necesita) | Permisos / Permissions | `ic_shield` | «Falta N: <acceso> para <función>» del primero (p. ej. «Falta 1: calendario para Tu día»). Con esta fila arriba, Permisos no sale en el grupo Alisio. |
| 1 | **Lo que ves / What you see** [R, antes «Pantalla de inicio»] | Aspecto / Look | `ic_palette` | Acento («Del fondo», nombre de la paleta, «Propio») o «Cambia con el sol» · «Negro» (con «teñido» si `surfaceTint`) · «Fondos que rotan». La letra solo si no es la de serie. «Fondo de la barra: Medio/Ligero» solo si queda hueco. |
| 2 | | Iconos / Icons | `ic_interests` | Estilo (A color / Monocromo / Del sistema / nombre del paquete) · forma si no es Redondeada · tamaño si no es Normal. Si queda hueco: «Vivos», «N propios». |
| 3 | | Inicio / Home [R EN, antes «Home screen»] | `ic_home` | Hora («Fina · 24 h», solo lo que no es de serie; si todo es de serie, «Hora») · «N bajo la hora» · «Notas» o «Reproductor» (este solo con acceso a notificaciones). |
| 4 | | Dock / Dock | `ic_dock` | «Sin dock» o «N huecos» · «Nombres» · «Puntos» o «Números» (solo con acceso) · «Deslizar». |
| 5 | **Lo que hace / What it does** [R, antes «Funciones»] | Ahora / Now [N] | `ic_lightbulb` | «Apagado», o «En curso» · «Tu día» · «Respuestas rápidas», solo lo encendido. Si falta el acceso a notificaciones y Ahora está encendido: «Falta el acceso a notificaciones». |
| 6 | | Búsqueda / Search | `ic_search` | Solo opciones reales: «Teclado al momento» o «Teclado al tocar» · lo que enseña vacía («Apps y personas» / «Personas» / «Nada») · nombre del asistente. Ya no nombra «Personas» por tener el permiso de contactos. |
| 7 | | Gestos / Gestures | `ic_gesture` | «Dibujar la inicial» · «N gestos» (cuenta los cuatro, también Mantener pulsado, con acción distinta de «Nada») · «Índice siempre / al tocar / nunca» si no es el de serie. Vacío: «Sin gestos». |
| 8 | | Gemini / Gemini | `ic_auto_awesome` | «Apagado», el estado corto del modelo («Falta descargarlo») o «Listo · N encendidas» (`geminiSummary`). |
| 9 | | Escenas / Scenes | `ic_scene` | «Coche» (o «Coche: falta elegirlo») · «Noche 23–7» · «Auriculares». Vacío: «Apagadas». |
| 10 | **Apps / Apps** | Zonas / Zones | `ic_zones` | «N islas propias» · «N ocultas» (con «con huella» si `hiddenLock`). Vacío: «Sin islas propias». |
| 11 | | Pausa / Pause | `ic_hourglass` | «Ninguna» o «N apps · S s» · «con uso de hoy» si `pauseStats`. |
| 12 | **Alisio / Alisio** | Permisos / Permissions (solo si no está arriba) | `ic_shield` | «Todo permitido» / «Lo que usas, permitido». |
| 13 | | Guardar en un archivo / Save to a file | el actual de `BackupRows` | Sin resumen (acción). |
| 14 | | Cargar de un archivo / Load from a file | el actual de `BackupRows` | Subtítulo actual «Sustituye la configuración de ahora. Se puede deshacer.» |
| 15 | (sin título, pie) | Ver la bienvenida otra vez / See the welcome again [M, antes en Alisio] | el actual | Sin resumen (`welcomeDone`, `settings.replayWelcome()`). |
| 16 | | Invítame a un café / Buy me a coffee | `ic_kofi` | Subtítulo «Apoya Alisio en Ko-fi». Debajo, los créditos con la versión. |

`SettingsDestination` gana `NOW("now", hasPreview = true)` con ancla TOP. **No se borra ningún valor**: las claves de historial `setting:alisio:<id>` y los atajos siguen valiendo.

---

## 3. Páginas

Cada página con opciones guardadas lleva en la cabecera la acción **«De serie» / «Defaults»** [N] (`ic_restart`). Ver §3.13. Permisos no la lleva.

### 3.1 Aspecto / Look (miniatura abajo)

| Grupo (ES / EN) | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| **Mis estilos / My styles** [N] | Estilos guardados: teselas con la miniatura del Inicio (De serie, Negro puro, Grande y los del dueño). Tocar aplica con Deshacer; mantener pulsado renombra o borra (los de serie no se borran) / Saved styles | `savedStyles` [N] | [N] |
| | Guardar este aspecto / Save this look | `savedStyles` | [N] |
| **Acento / Accent** | Del fondo / Paleta / Propio / From wallpaper / Palette / Custom | `accent` | |
| | Muestras de la paleta: Turquesa, Azul, Ámbar, Lila / Palette swatches | `accent` | |
| | Editor del color propio: Código hex, Tono, Saturación, Brillo, Hacerlo legible, Recientes, Del fondo de pantalla / Custom color editor | `customAccent`, `recentAccents` | |
| **Acento de noche / Night accent** | Cambiar con el sol / Change with the sun | `dayAccent` | |
| | Tono de la noche / Night tone. Siempre visible, con la nota «Lo usan Cambiar con el sol y la escena Noche». Único sitio de esta opción. | `nightAccent`, `customNightAccent` | Ya no depende de `dayAccent`; sale de Escenas (ahí queda un enlace) |
| **Fondo de pantalla / Wallpaper** [R, antes «Fondo»] | Fondo de pantalla / Wallpaper (abre el selector de fotos y después el encuadre: se mueve y se amplía la foto antes de ponerla) y Fondo desde otra app / Wallpaper from another app (abre las apps que ponen fondos). Sin el aviso «mira Fondos que rotan, más abajo»; si rota, dice «Cambia solo cada día». | — | Subtítulo nuevo |
| | Oscurecer el fondo: Poco / Medio / Mucho / Dim the wallpaper | `wallpaperDim` | |
| **Fondos que rotan / Rotating wallpapers** [M, sube junto al fondo] | Carpeta / Folder | `wallpaperFolder` | [M] |
| | Cambiar cada día / Change every day | `wallpaperRotation` | [M] |
| | Hoy / Mañana / Después y «Pasar al siguiente» / Today / Tomorrow / Next, Skip | — | [M] |
| **Superficies / Surfaces** | Grafito / Negro / Graphite / Black | `surfaceTone` | |
| | Teñir con el acento / Tint with the accent | `surfaceTint` | |
| **Fondo de la barra y Ahora / Bar and Now background** | Sólido / Medio / Ligero, con la nota «Cuánto fondo dejan ver la barra, Ahora y el reproductor» / Solid / Medium / Light | `plateOpacity` | Nombre ya aprobado (PLAN §11, E5b); no vuelve a «Transparencia» |
| | Densidad: Normal / Compacta / Density | `plateDensity` | |
| **Letra / Font** [R, antes «Tipografía»] | Pareja / Inter / Grotesk / Del sistema, con la nota «El grosor de la hora está en Inicio › Hora» y su enlace / Font tiles | `font` | Nota y enlace nuevos |
| **Movimiento / Motion** | Sereno / Expresivo, con la nota «Toca una tesela para ver cómo entran…»; cada tesela hace entrar una hoja de muestra / Serene / Expressive | `motion` | [N] revisión E8; en «Mis estilos» |
| **Pantalla / Screen** | Ocultar la barra de estado / Hide the status bar | `hideStatusBar` | |

### 3.2 Iconos / Icons (miniatura abajo)

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| **Estilo / Style** | A color / Monocromo / Del sistema / cada paquete instalado | `iconStyle` | |
| | Color del monocromo: Blanco / Con el acento / Monochrome color (solo con Monocromo) | `monoTint` | |
| | Apps fuera del paquete: Como el paquete / Iconos originales / Apps outside the pack (solo con paquete) | `packFallback` | |
| | Conseguir paquetes de iconos / Get icon packs (Play Store) | — | |
| **Forma / Shape** | Redondeada / Suave / Círculo / Cuadrada / Gota / Galleta | `iconShape` | |
| **Tamaño / Size** | Compacto / Normal / Grande | `iconScale` | |
| **Iconos vivos / Live icons** | Vivos / Como son / Live / As they are | `liveIcons` | |
| **Icono de una app / An app's icon** | Una fila por app con icono propio («Imagen propia» / «De un paquete de iconos»), «Cambiar» | `AppEntry.customIcon` (Room) | |
| | Cambiar el icono de una app / Change an app's icon | — | |

### 3.3 Inicio / Home (miniatura arriba)

Pasa de diez grupos a cinco. La Hora es el primer grupo.

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| **Hora / Clock** | Grosor: Fina / Normal / Gruesa / Weight | `clockWeight` | |
| | Tamaño: Pequeña / Mediana / Grande / Size | `clockSize` | |
| | Formato: Del sistema / 12 h / 24 h / Format | `clockFormat` | |
| | Posición: Izquierda / Centro / Position | `clockAlign` | |
| | Al cambiar el minuto: Salta / Se funde; tocar adelanta un minuto las dos teselas / When the minute changes: Jumps / Fades | `clockAnimate` | [N] revisión E8; en «Mis estilos» |
| | La hora abre / The clock opens | `clockApp` | [R], sin la subetiqueta «Al tocar» |
| **Fecha / Date** [N] | Fecha: Larga / Corta / Oculta / Date | `dateStyle` | [M] desde Hora |
| | La fecha abre / The date opens | `calendarApp` | [M] [R], sin «Al tocar» |
| **Bajo la hora / Under the clock** [R, antes «Junto a la hora»] | Requisitos (calendario, ubicación aproximada, acceso a uso, notificaciones): solo el que pida una pieza encendida | — | Fórmula nueva (§4.2) |
| | Próxima alarma / Próximo evento / Tiempo / Batería / Salida y puesta del sol / Uso del teléfono hoy / Música, ordenables con Subir | `glance` | |
| | Batería: Siempre / Bajo 20 % / Cargando / Battery (solo con la pieza Batería) | `batteryShow` | |
| | Tiempo › Lugar / Weather › Place | `weatherPlace` | |
| | Tiempo › App del tiempo / Weather › Weather app | `weatherApp` | [R], antes «Al tocar» |
| **Notas / Notes** | Notas en el Inicio / Notes on Home | `homeNotes` | |
| | Evento o alarma desde una nota / Event or alarm from a note | `noteActions` | |
| | Tachar la nota al convertirla / Strike the note when converted | `noteStrikeOnConvert` | |
| | Gemini en las notas (enlace a Gemini › Notas) | — | |
| **Música / Music** | Reproductor / Player | `playerEnabled` | |
| | App de música / Music app (primera opción «La última que sonó») | `musicApp` | |

Los grupos Ahora, Mensajes, Qué tiene en cuenta, Más en Ahora, Sugerencias silenciadas y Tu día pasan a la página Ahora.

### 3.4 Dock / Dock (miniatura abajo; con 0 huecos solo sale Huecos)

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| **Huecos / Slots** | Sin dock / 1…N huecos | `dockSlots` | |
| | Fondo del dock: Con placa / Sin placa / Dock background | `dockPlate` | [R], antes «Fondo» |
| | Nota: «Mantén un icono del dock y arrástralo, o elige Mover» | — | [M] desde el grupo «Orden», que desaparece |
| **Nombres / Labels** | Con nombre / Sin nombre | `dockLabelsChoice` | |
| **Puntos / Dots** [R, antes «Puntos de no leído»] | Requisito de notificaciones | — | Fórmula nueva |
| | Puntos de no leído / Unread dots | `unreadDots` | |
| | Punto / Número / Dot / Number | `unreadStyle` | |
| | Apps del dock con su punto / Dock apps with a dot | `unreadMuted` | |
| **Deslizar hacia arriba / Swipe up** | Deslizar sobre el dock / Swipe on the dock | `dockGestures` | |
| | Destino de cada app / Target for each app | `HomeViewModel.swipeTargets` | |

### 3.5 Ahora / Now [N] (miniatura arriba)

Página nueva. Recibe los seis grupos de Ahora que estaban en Inicio. `HomeAnchor.MESSAGES` y `HomeAnchor.DAY_BRIEF` pasan a esta página; `HomeAnchor.NOTES` sigue en Inicio.

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| (sin título, arriba) [R, antes «Ahora»] | Requisito de notificaciones (una sola vez en la página) | — | [M] |
| | Ahora / Now | `nowEnabled` | [M] |
| | En curso / Ongoing | `liveNow` | [M] |
| | Apps sin En curso / Apps without Ongoing | `liveMuted` | [M] |
| **Tu día / Your day** | Requisito del calendario | — | [M] |
| | Tu día / Your day | `dayBrief` | [M] |
| | Tu día a lo largo del día / Your day through the day | `nowDayPhases` | [M] desde «Más en Ahora» |
| | Gemini en Tu día (enlace a Gemini › En Ahora y Tu día) | — | [M] |
| **Mensajes / Messages** | Respuestas rápidas / Quick replies | `quickReplies` | [M] |
| | También en grupos / Also in groups | `quickRepliesGroups` | [M] |
| | Gemini en los mensajes (enlace a Gemini › Mensajes) | — | [M] |
| **Qué más enseña / What else it shows** [R, antes «Más en Ahora»] | Ruta en el coche / Route in the car | `nowRoute` | [M] |
| | Lo copiado en Ahora / Copied text in Now | `nowClip` | [M] [R], antes «Lo copiado» |
| | Gemini en Ahora (enlace a Gemini › En Ahora y Tu día) | — | [M] |
| **Qué tiene en cuenta / What it takes into account** | Audio Bluetooth (estado o permiso; con permiso dice el dispositivo) | — | [M] |
| | Apps de cada sitio / Apps for each place | `nowPlace` | [M] |
| | Sitios cercanos / Nearby places | `nowNearby` | [M] |
| | Devolver llamadas / Call back | `nowCallBack` | [M] |
| **Sugerencias silenciadas / Muted suggestions** (solo si hay) | Apps silenciadas: toca una para que vuelva a sugerirse | `HomeViewModel.silencedSuggestions` | [M] |

### 3.6 Búsqueda / Search (sin miniatura; cada opción lleva su ejemplo)

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| **Barra / Bar** [N, sale de «Al abrir»] | Detrás de la barra: Velo / Opaco / Behind the bar: Veil / Opaque | `searchVeil` | [M] [R], antes «Fondo de la barra» |
| | Con la barra vacía: Apps y personas / Personas / Nada / With the bar empty | `searchRecents` | [M] |
| | Sin las apps del dock / Without dock apps | `recentsSkipDock` | [M] |
| **Teclado / Keyboard** [N, sale de «Al abrir»] | Al abrir: Al momento / Al tocar el campo / On open | `searchKeyboardOnOpen` | [M] [R], antes «Teclado al abrir» |
| | Al desplazar: Se esconde / Se queda / On scroll | `searchHideKeyboardOnScroll` | [M] [R], antes «Teclado al desplazar» |
| **Buscar fuera / Search elsewhere** | Asistente de IA / AI assistant | `assistantPackage` | |
| | Búsqueda web / Web search | `webSearchPackage` | |
| | Cuándo salen: Al escribir / Siempre / Sin resultados / When they show | `searchOutputs` | [R] subetiqueta nueva |
| **Personas / People** | Requisito de contactos (solo sin permiso) | — | Fórmula nueva |
| | Fotos de contacto: Foto / Iniciales / Contact photos | `contactPhotos` | [R] subetiqueta nueva |
| | Personas favoritas / Favorite people | `favoritePeople` | |
| **Apps / Apps** [N, sale de «Órdenes»] | Acciones de app en la barra / App actions in the bar | `searchAppOptions` | [M] |
| | Accesos directos de la mejor app / Shortcuts of the top app | `searchAppShortcuts` | [M] |
| **Órdenes / Commands** | Teléfono escrito / Typed phone number | `searchDial` | |
| | Órdenes del teléfono / Phone commands | `phoneCommands` | |
| | Eventos y recordatorios / Events and reminders | `naturalAgenda` | |
| | Música desde la barra / Music from the bar | `musicSearch` | |
| **Respuestas y lo copiado / Answers and copied text** [R, antes «Respuestas» y un grupo sin título] | Respuestas al instante / Instant answers | `inlineAnswers` | |
| | Cambio de divisas / Currency rates | `currencyRates` | |
| | Lo copiado en la barra / Copied text in the bar | `clipboardActions` | [M] [R], antes «Portapapeles» |
| | Gemini en la barra (un solo enlace; abre Gemini › En la barra de búsqueda) | — | Une «Gemini con lo copiado» y «Gemini en la barra» |

### 3.7 Gestos / Gestures (sin miniatura)

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| **En una zona vacía del Inicio / On an empty spot of Home** [R, antes «En el Inicio» más una nota] | Requisito de accesibilidad (si un gesto la necesita) | — | Fórmula nueva |
| | Dos toques / Double tap | `gestureActions` | |
| | Deslizar hacia abajo / Swipe down | `gestureActions` | |
| | Mantener pulsado / Long press | `gestureActions` | |
| | Pellizcar / Pinch | `gestureActions` | |
| | Enlace «Deslizar hacia arriba sobre el dock, en Dock» | — | [N] enlace, no opción |
| **Trazo / Trace** [R, antes «Índice de letras»] | Dibujar la inicial / Draw the initial | `drawInitial` | [M] desde «En el Inicio» |
| | Índice de letras: Siempre / Al tocar / Nunca / Letter index | `traceRail` | |
| | Quieto sobre una app al soltar: Abrir la app / Ver opciones | `traceHoldMenu` | |
| **Vibración / Vibration** | Apagada / Suave / Normal / Fuerte, con la nota «Toca una tesela para notarla…»; cada tesela vibra con su nivel / Off / Soft / Normal / Strong | `haptics` | [N] revisión E8; viaja en la copia |

### 3.8 Gemini / Gemini (sin miniatura; secciones `GeminiSection`)

Se respeta la decisión de DISENO §6.9: todo lo de Gemini Nano vive aquí. Las otras páginas solo llevan enlaces «Gemini en…».

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| (sin título, arriba) | Gemini Nano | `geminiAnswers` | |
| | En este teléfono (estado del modelo; acción «Descargar») | — | [R] «Bajar» → «Descargar» / «Download» |
| **En la barra de búsqueda / In the search bar** | Responder aquí (ejemplo, con la nota «Se enciende con Gemini Nano») | — | Nota nueva |
| | Buscar antes en internet / Search the web first | `geminiWeb` | |
| | Entender órdenes / Understand commands | `geminiCommands` | |
| | Buscar apps por lo que hacen / Find apps by what they do | `geminiFindApps` | |
| **Con lo copiado / With copied text** | Requisito «Necesita «Lo copiado en la barra» (Búsqueda) · Abrir» | — | [R] |
| | Acciones sobre lo copiado / Actions on copied text | `geminiClipTools` | |
| | Traducir a: Automático / idiomas / Translate to | `geminiTranslateTo` | |
| | Imágenes copiadas / Copied images | `geminiClipImages` | |
| | Requisito «Necesita «Ahora» (Ahora) · Abrir» | — | [R] destino NOW |
| | Acciones con lo copiado en Ahora / Actions on copied text in Now | `nowClipTools` | [R], antes «Lo copiado en el Inicio» |
| **En Ahora y Tu día / In Now and Your day** | Por qué, con Gemini / Why, with Gemini | `nowWhyGemini` | |
| | Requisito «Necesita «Tu día» (Ahora) · Abrir» | — | [R] destino NOW |
| | Tu día en una frase / Your day in one sentence | `dayBriefGemini` | |
| **Mensajes / Messages** | Requisito «Necesita «Respuestas rápidas» (Ahora) · Abrir» o el de notificaciones | — | [R] destino NOW |
| | Sugerir respuestas / Suggest replies | `quickRepliesGemini` | |
| | Al volver al Inicio / When back on Home | `quickRepliesGeminiAuto` | |
| **Notas / Notes** | Requisito «Necesita «Evento o alarma desde una nota» (Inicio) · Abrir» | — | [R] |
| | Con Gemini si no la entiende / With Gemini if it does not understand | `noteActionsGemini` | |
| **Zonas / Zones** | Gemini ordena Zonas / Gemini sorts Zones | `zonesGemini` | [R], antes «Ordenar con Gemini» |
| | Qué apps ordena: Solo lo de Resto / También las que coloqué | `zonesGeminiManual` | |
| | Islas nuevas: Solo mover / También crear | `zonesGeminiNew` | |
| **Privacidad / Privacy** | Apps que Gemini no lee / Apps Gemini does not read | `notificationAiExcluded` | |

### 3.9 Escenas / Scenes (miniatura arriba)

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| (sin título) | Normal / Coche / Noche / Auriculares (teselas que solo mueven la miniatura) | — | |
| **Coche / Car** | Activar con el coche / Turn on with the car | `sceneCar` | [R], antes «Coche» |
| | Bluetooth del coche / Car Bluetooth | `carDevice`, `carDeviceName` | |
| | Dock del coche / Car dock | `carApps` | |
| **Noche / Night** | Activar de noche / Turn on at night | `sceneNight` | [R], antes «Noche» |
| | Horas: Desde / Hasta / Hours | `nightFrom`, `nightUntil` | |
| | Iconos de noche / Night icons: En grises / Tenues / A color (teselas con apps reales) | `nightIcons` | Nueva (E8b); de serie, En grises |
| | Tono de la noche: fila de enlace con la muestra actual; abre Aspecto › Acento de noche y resalta la fila | — | Ya no es opción aquí |
| | Acento de noche suave / Soft night accent (interruptor con la muestra del acento de noche) | `nightSoftAccent` | Nueva (E8b); encendido de serie |
| | Atenuar el Inicio / Dim the Home (deslizador 0–60 %) | `nightDim` | Nueva (E8b); 0 de serie |
| | Sin puntos de no leído de noche / No unread dots at night (dock y Zonas) | `nightHideDots` | Nueva (E8b); apagado de serie |
| | Ocultar islas en Zonas / Hide islands in Zones | `nightHiddenZones` | |
| | Dock de noche / Night dock (interruptor) | `nightDock` | Nueva (E8b); apagado de serie |
| | Apps de la noche / Night apps (solo con el dock de noche; como el dock del coche) | `nightApps` | Nueva (E8b); sin elegir, reloj, música y una linterna instalada; personal para «De serie» |
| | Próxima alarma en Ahora / Next alarm in Now | `nightAlarm` | Nueva (E8b); apagado de serie |
| | Aviso para cargar / Reminder to charge (bajo el 40 % y sin cargar) | `nightCharge` | Nueva (E8b); apagado de serie |
| | Solo mensajes de favoritas / Only messages from favourites (requisito de la agenda si falta) | `nightFavoriteMessages` | Nueva (E8b); apagado de serie |
| | No molestar y modo descanso / Do Not Disturb and sleep mode (enlace a los ajustes del sistema) | — | Nueva (E8b) |
| | Activar No molestar de noche / Turn on Do Not Disturb at night (requisito del acceso si falta) | `nightDnd` | Nueva (E8b); apagado de serie; del teléfono, no viaja en la copia |
| **Auriculares / Headphones** | Activar con auriculares / Turn on with headphones | `sceneHeadphones` | [R], antes «Auriculares» |
| | Requisito de Bluetooth (solo si falta) | — | Fórmula nueva |

### 3.10 Zonas / Zones (sin miniatura; cada tesela dibuja una isla real)

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| (sin título, arriba) | Ver Zonas / Open Zones | — | Sale del grupo «Zonas», que desaparece |
| **Islas propias / Own islands** | Una fila por isla (N apps, Subir) | Room + `zoneNames` | |
| | Nueva isla / New island | — | |
| | Ordenar ahora / Sort now (acción) | — | [R], antes «Ordenar con Gemini». Apagada dice «Enciende «Gemini ordena Zonas» · Abrir» |
| | Deshacer el último orden / Undo the last sort | — | |
| | Gemini en Zonas (enlace a Gemini › Zonas) | — | |
| **Cómo se ven / How they look** [N] | Nombres / Labels | `zonesLabels` | [R], antes «Nombres en Zonas» |
| | Fondo de las islas: Como el Inicio / Sólido / Medio / Ligero / Island background | `zonesPlate` | [R], antes «Islas» |
| | Tamaño de los iconos: Como en Iconos / Compacto / Normal / Grande / Icon size | `zonesIconScale` | [R], antes «… en Zonas» |
| **Orden / Order** [N] | Orden en cada isla: Por uso / De la A a la Z | `zonesOrder` | [M] |
| | Isla Dev vacía: Se ve / Se oculta | `zonesEmptyDev` | [M] |
| **Apps ocultas / Hidden apps** | Ver la lista / filas con «Mostrar» | `AppEntry.hidden` (Room) | |
| | Ocultar apps / Hide apps | — | |
| | Abrir con huella / Open with fingerprint | `hiddenLock` | [M] desde «Candado», que desaparece |
| | Probar / Try it | — | [M] |

### 3.11 Pausa / Pause (sin miniatura)

| Grupo | Opción (ES / EN) | Prefs | Cambio |
|---|---|---|---|
| **Apps con pausa / Apps with a pause** | Rejilla con quitar y «Añadir» | `pausedApps` | |
| **Duración / Duration** (solo con apps) | 3 s / 5 s / 10 s: teselas que dibujan el anillo de la cuenta atrás | `pauseSeconds` | Teselas en vez de chips |
| | Cuenta atrás / Countdown: Solo la cifra / Con anillo (Number only / With a ring) | `pauseRing` | Nueva (revisión E8) |
| | Ver la pausa / See the pause | — | |
| **Uso de hoy / Today's use** (solo con apps) | Requisito de acceso a uso | — | Fórmula nueva |
| | Solo la pausa / Con el uso de hoy | `pauseStats` | |

### 3.12 Permisos / Permissions (sin miniatura)

Grupos (`accessGroups`; un grupo vacío no sale): **Hace falta / Needed** · **Sin permitir / Not allowed** [R, antes «Sin conceder»] · **Permitidos / Allowed** [R, antes «Concedidos»]. La marca de cada fila permitida es `ic_check` con «Permitido».

En «Hace falta», cada fila dice qué función encendida la pide («Lo usan Tu día y Ruta en el coche»). Para eso `blockingAccess()` devuelve `Map<Access, List<motivo>>` a partir de `AccessUse`, en vez de `Set<Access>`.

Filas, en este orden: Aplicación de inicio · Contactos · Calendario · Ubicación aproximada · **Ubicación precisa** [N, `Access.PRECISE_LOCATION`, la pide Apps de cada sitio] · **Registro de llamadas** [N, `Access.CALL_LOG`, la pide Devolver llamadas] · Audio Bluetooth · Acceso a notificaciones · Acceso a uso · Servicio de accesibilidad (con `AccessibilityNotice`) · Cambiar ajustes del sistema · No molestar.

Subtítulos a corregir: `settings_calendar_hint` nombra también Tu día y la ruta; `settings_bluetooth_hint` nombra también las escenas Coche y Auriculares y la ruta. Los nombres de los accesos («Acceso a uso», «Cambiar ajustes del sistema», «Audio Bluetooth» / «dispositivos cercanos») se comprueban en el S26 con One UI 9 antes de renombrarlos. Bluetooth tendrá un solo nombre en toda la app.

### 3.13 «De serie» y «Mis estilos»

**De serie / Defaults** (cabecera de cada página salvo Permisos):

- Restaura solo las claves de `Prefs` de esa página (`SettingOption.prefsKeys`, §5).
- Solo está activa si algo difiere de lo de serie. Su `contentDescription` dice cuántas cosas cambian.
- Pide confirmación en una hoja. En las páginas con miniatura, la hoja enseña la miniatura antes y después.
- Después deja «Deshacer» en un aviso, como la carga de la copia.
- Nunca toca las listas personales ni datos de Room: dock, islas, apps ocultas, apps con pausa, personas favoritas, iconos propios, destinos de deslizar, dock del coche, silenciadas.

**Mis estilos / My styles** (Aspecto, primer grupo):

- Un estilo es una instantánea con nombre de estas claves: Aspecto (`accent`, `customAccent`, `dayAccent`, `nightAccent`, `customNightAccent`, `wallpaperDim`, `surfaceTone`, `surfaceTint`, `plateOpacity`, `plateDensity`, `font`, `motion`, `hideStatusBar`), Iconos (`iconStyle`, `monoTint`, `packFallback`, `iconShape`, `iconScale`, `liveIcons`), Hora y Fecha (`clockWeight`, `clockSize`, `clockFormat`, `clockAlign`, `clockAnimate`, `dateStyle`), aspecto del Dock (`dockPlate`, `dockLabelsChoice`, `unreadStyle`) y aspecto de Zonas (`zonesLabels`, `zonesPlate`, `zonesIconScale`).
- No guarda funciones, permisos, listas, el fondo de pantalla ni la carpeta de fondos.
- Se guarda como lista JSON en un solo campo de texto, `Prefs.savedStyles` (clave `saved_styles`, `PrefValue.Text`). La copia lo recoge sin cambiar su formato.
- Tres estilos de serie que no se borran: **De serie**, **Negro puro** (Negro, Monocromo, Fondo de la barra Ligero) y **Grande** (hora Grande, iconos Grandes).
- La línea «Estilo: …» de la portada sale de comparar las claves de arriba con cada estilo. Se calcula en el ViewModel a partir del flujo de `Prefs`, no en cada composición.

---

## 4. Renombres

### 4.1 Tabla ES / EN

| Antes | Después (ES) | Después (EN) |
|---|---|---|
| Portada › grupo «Pantalla de inicio» (EN «Home screen») | Lo que ves | What you see |
| Portada › grupo «Funciones» | Lo que hace | What it does |
| Página «Inicio» (EN «Home screen») | Inicio | Home |
| Inicio › grupo «Ahora» (pasa a la página Ahora) | (sin título) | (untitled) |
| Inicio › «Más en Ahora» | Qué más enseña (página Ahora) | What else it shows |
| Inicio › «Junto a la hora» | Bajo la hora | Under the clock |
| Inicio › Hora › «Al tocar › La hora abre» | La hora abre | The clock opens |
| Inicio › Hora › «Al tocar › La fecha abre» | La fecha abre (grupo Fecha) | The date opens |
| Inicio › Junto a la hora › Tiempo › «Al tocar» | App del tiempo | Weather app |
| Inicio › Más en Ahora › «Lo copiado» (`nowClip`) | Lo copiado en Ahora | Copied text in Now |
| Aspecto › grupo «Fondo» | Fondo de pantalla | Wallpaper |
| Aspecto › grupo «Tipografía» | Letra | Font |
| Búsqueda › grupo «Al abrir» | Barra + Teclado (dos grupos) | Bar + Keyboard |
| Búsqueda › «Teclado al abrir» / «Teclado al desplazar» | Al abrir / Al desplazar | On open / On scroll |
| Búsqueda › «Fondo de la barra: Velo / Opaco» (`searchVeil`) | Detrás de la barra: Velo / Opaco | Behind the bar: Veil / Opaque |
| Búsqueda › teselas sin subetiqueta (`searchOutputs`) | Cuándo salen | When they show |
| Búsqueda › teselas sin subetiqueta (`contactPhotos`) | Fotos de contacto | Contact photos |
| Búsqueda › «Portapapeles» (`clipboardActions`) | Lo copiado en la barra | Copied text in the bar |
| Búsqueda › «Órdenes» (seis filas) | Apps (2) + Órdenes (4) | Apps + Commands |
| Búsqueda › «Respuestas» + grupo sin título | Respuestas y lo copiado | Answers and copied text |
| Búsqueda › enlaces «Gemini con lo copiado» y «Gemini en la barra» | Gemini en la barra (uno solo) | Gemini in the search bar |
| Gemini › «Lo copiado en el Inicio» (`nowClipTools`) | Acciones con lo copiado en Ahora | Actions on copied text in Now |
| Gemini › «Ordenar con Gemini» (`zonesGemini`) | Gemini ordena Zonas | Gemini sorts Zones |
| Gemini › «Falta bajarlo» / «Bajar» / «descarga» | Falta descargarlo / Descargar | Not downloaded / Download |
| Zonas › acción «Ordenar con Gemini» | Ordenar ahora | Sort now |
| Zonas › acción apagada «Enciéndelo en Gemini en Zonas, aquí debajo» | Enciende «Gemini ordena Zonas» · Abrir | Turn on “Gemini sorts Zones” · Open |
| Zonas › primer grupo «Zonas» | «Ver Zonas» sin título + Cómo se ven + Orden | Open Zones + How they look + Order |
| Zonas › «Nombres en Zonas» | Nombres | Labels |
| Zonas › subetiqueta «Islas» (`zonesPlate`) | Fondo de las islas | Island background |
| Zonas › «Tamaño de los iconos en Zonas» | Tamaño de los iconos | Icon size |
| Zonas › grupo «Candado» | Se une a Apps ocultas | Merged into Hidden apps |
| Dock › subetiqueta «Fondo» (`dockPlate`) | Fondo del dock | Dock background |
| Dock › grupo «Puntos de no leído» | Puntos | Dots |
| Dock › grupo «Orden» | Nota dentro de Huecos | Note inside Slots |
| Gestos › grupo «En el Inicio» y la nota «En una zona vacía del Inicio» | En una zona vacía del Inicio | On an empty spot of Home |
| Gestos › grupo «Índice de letras» | Trazo | Trace |
| Escenas › interruptor «Coche» | Activar con el coche | Turn on with the car |
| Escenas › interruptor «Noche» | Activar de noche | Turn on at night |
| Escenas › interruptor «Auriculares» | Activar con auriculares | Turn on with headphones |
| «cascos» en los textos | Auriculares | Headphones |
| Permisos › «Sin conceder» | Sin permitir | Not allowed |
| Permisos › «Concedidos» / «Concedido» | Permitidos / Permitido | Allowed |
| Resultado del buscador de Zonas «Islas propias» (`settings_islands`) | Zonas | Zones |

### 4.2 Fórmula única de los requisitos

Dos fórmulas, sin punto final:

- **Falta un acceso:** «Falta el acceso a <acceso>» + botón «Permitir». EN: «Needs <access>» + «Allow». Sustituye a «Faltan las notificaciones», «Falta el permiso del calendario», «Falta la accesibilidad», «Necesita el acceso al registro de llamadas.» y «Permite los dispositivos cercanos…». En inglés desaparecen «… is off».
- **Falta otra opción:** «Necesita «<opción>» (<página>)» + botón «Abrir». EN: «Needs “<option>” (<page>)» + «Open». El botón abre la página y resalta la fila (mismo mecanismo que el buscador, §5).

Cada requisito sale como mucho una vez por página, en el primer grupo que lo necesita.

### 4.3 Otros textos

- Subtítulos largos (`settings_now_nearby_hint`, `settings_day_brief_hint`, `settings_currency_rates_hint`, `settings_now_route_hint`, `settings_now_day_phases_hint`): una línea de para qué, sin punto final. Los datos de red y privacidad (frankfurter.dev, BCE) pasan a una `Note` bajo la fila, que sale con la opción encendida.
- Textos unidos en el código: `MessageExample` y `ZonesSortPreview` pasan a cadenas con plantilla; `list_separator` pasa a traducible.
- Comentario obsoleto de `LOOK_SUMMARY_ITEMS` en `CoverPage.kt` («Color del día», «Translúcidas»): se corrige.

---

## 5. Buscador: llegar a la opción exacta

**Registro único.** Un archivo nuevo, `core/settings/SettingOption.kt` (Kotlin puro, sin Android), describe cada opción y cada grupo:

```kotlin
data class SettingOption(
    val id: String,                    // estable, p. ej. "look.wallpaperDim"
    val destination: SettingsDestination,
    val group: String,                 // id del grupo, p. ej. "look.wallpaper"
    val prefsKeys: Set<String>,        // claves de Prefs que toca; vacío en acciones y enlaces
    val dependsOn: String? = null,     // id de la opción padre si solo sale con ella
)
```

El título y los sinónimos van en recursos: el título `settings_*` que ya existe y un `string-array` `settings_syn_<id>` en `values/strings.xml` y `values-es/strings.xml`. La capa de `feature/` une `id` con sus recursos. El mismo registro sirve para el buscador, para «De serie», para «Mis estilos» y para los resúmenes.

**Índice.**

1. `ALISIO_PAGES` (`SearchViewModel.kt`) deja de tener listas escritas a mano. Cada página sigue siendo un resultado propio (peso `SETTING_WEIGHT` 0,8). Cada opción es un resultado más, con peso 0,75: si una palabra coincide con el nombre de una página, sale antes la página, y apps y personas siguen por delante.
2. Sinónimos corregidos: fuera «clave de la api» y «api key»; «velo» y «veil» van a Búsqueda › Detrás de la barra; «oscurecer» va a Aspecto › Oscurecer el fondo; «tono de la noche» va solo a Aspecto; «ordenar con gemini» va a dos ids distintos (el interruptor y la acción), cada uno con su título. Se añaden los que faltan: teclado, recientes, barra vacía, grafito, negro, AMOLED, densidad, teñir, grosor, posición, fecha, galleta, gota, cuadrada, duración, isla Dev, orden, marcador, accesos directos, acciones de app, destino al deslizar.
3. El resultado enseña el título de la opción, el icono de la página y el subtítulo «Página › Grupo» (por ejemplo «Aspecto › Fondo de pantalla»). Si la coincidencia fue un sinónimo, el subtítulo lo añade: «Búsqueda › Barra · velo». Para eso `search()` (`core/search/SearchIndex.kt`) devuelve el término que coincidió.
4. Clave de historial: `setting:alisio:<page>:<id>`. Las claves de página (`setting:alisio:<page>`) no cambian.

**Llegada.**

1. `Target.AlisioSettings(destination, optionId)` y `onOpenSettings(destination, optionId)`.
2. Cada fila lleva `Modifier.settingAnchor(id)`, que registra un `BringIntoViewRequester`. Es el patrón de `GeminiSection` y `HomeAnchor`, generalizado a todas las filas. `GeminiSection` y `HomeAnchor` pasan a ser ids del registro.
3. La página abre sin animar y lleva la fila al primer tercio de la pantalla (curva Standard).
4. En las páginas con miniatura, la hoja se pliega a la vez lo justo para que se vean la fila y la miniatura.
5. La fila se resalta: fondo de acento al 12 % que se funde en 1,2 s. TalkBack anuncia el título.
6. Si la opción no se compone porque depende de otra (`dependsOn`), se resalta la fila padre y sale una `Note` de una línea: «Elige Monocromo para ver Color del monocromo». Casos: Color del monocromo, Apps fuera del paquete, Batería (sin la pieza), todo el Dock con 0 huecos («Sale al elegir un hueco»), Duración y Uso de hoy de Pausa sin apps, interruptores dependientes de Gemini sin Gemini Nano.
7. Una fila de app (icono propio, isla, app oculta) lleva a su grupo.
8. Los enlaces internos («Necesita… · Abrir», «Gemini en…», Tono de la noche en Escenas, el enlace de Gestos al Dock, la nota de Letra) usan el mismo destino y el mismo id.

**Tests en `core/settings`.**

- Cada `id` es único.
- Cada `id` está en una sola página (regla «un solo sitio»).
- Cada clave de `Prefs`, salvo una lista explícita de internas (`welcomeDone`, `lastMusicApp`, `recentAccents`…), pertenece a exactamente un `SettingOption`.
- Ningún sinónimo lleva a dos páginas distintas, salvo una lista explícita de excepciones.
- Test instrumentado ligero o de recursos (`app/src/test`): cada `id` tiene título y al menos un sinónimo en los dos idiomas.

---

## 6. Comprobación: cada opción del inventario, una sola vez

Cada fila del inventario tiene un único destino. Las filas de requisito, estado y enlace no cuentan como opciones; se listan para que no se pierdan.

| Inventario (página › grupo › opción) | Destino final |
|---|---|
| Portada › Permisos (aviso) | Portada › aviso sin título |
| Portada › Aspecto, Iconos, Inicio, Dock | Portada › Lo que ves |
| Portada › Gemini, Búsqueda, Gestos, Escenas | Portada › Lo que hace (+ Ahora [N]) |
| Portada › Zonas, Pausa | Portada › Apps |
| Portada › Alisio › Permisos | Portada › Alisio |
| Portada › Alisio › Guardar en un archivo | Portada › Alisio |
| Portada › Alisio › Cargar de un archivo | Portada › Alisio |
| Portada › Alisio › Ver la bienvenida otra vez | Portada › pie [M] |
| Portada › pie › Invítame a un café, créditos | Portada › pie |
| Aspecto › Fondo › Fondo de pantalla | Aspecto › Fondo de pantalla |
| Aspecto › Fondo › Oscurecer el fondo (`wallpaperDim`) | Aspecto › Fondo de pantalla |
| Aspecto › Acento › origen (`accent`) | Aspecto › Acento |
| Aspecto › Acento › muestras de la paleta (`accent`) | Aspecto › Acento |
| Aspecto › Acento › editor propio (`customAccent`, `recentAccents`) | Aspecto › Acento |
| Aspecto › Superficies › Grafito / Negro (`surfaceTone`) | Aspecto › Superficies |
| Aspecto › Superficies › Teñir con el acento (`surfaceTint`) | Aspecto › Superficies |
| Aspecto › Acento de noche › Cambiar con el sol (`dayAccent`) | Aspecto › Acento de noche |
| Aspecto › Acento de noche › Tono de la noche (`nightAccent`, `customNightAccent`) | Aspecto › Acento de noche (único) |
| Aspecto › Fondo de la barra y Ahora › Sólido/Medio/Ligero (`plateOpacity`) | Aspecto › Fondo de la barra y Ahora |
| Aspecto › Fondo de la barra y Ahora › Densidad (`plateDensity`) | Aspecto › Fondo de la barra y Ahora |
| Aspecto › Tipografía › teselas de letra (`font`) | Aspecto › Letra |
| Aspecto › Fondos que rotan › Carpeta (`wallpaperFolder`) | Aspecto › Fondos que rotan |
| Aspecto › Fondos que rotan › Cambiar cada día (`wallpaperRotation`) | Aspecto › Fondos que rotan |
| Aspecto › Fondos que rotan › Hoy/Mañana/Después | Aspecto › Fondos que rotan |
| Aspecto › Movimiento (`motion`) [N] | Aspecto › Movimiento |
| Aspecto › Pantalla › Ocultar la barra de estado (`hideStatusBar`) | Aspecto › Pantalla |
| Iconos › Estilo › estilo (`iconStyle`) | Iconos › Estilo |
| Iconos › Estilo › Color del monocromo (`monoTint`) | Iconos › Estilo |
| Iconos › Estilo › Apps fuera del paquete (`packFallback`) | Iconos › Estilo |
| Iconos › Estilo › Conseguir paquetes de iconos | Iconos › Estilo |
| Iconos › Forma (`iconShape`) | Iconos › Forma |
| Iconos › Tamaño (`iconScale`) | Iconos › Tamaño |
| Iconos › Iconos vivos (`liveIcons`) | Iconos › Iconos vivos |
| Iconos › Icono de una app › filas por app (`AppEntry.customIcon`) | Iconos › Icono de una app |
| Iconos › Icono de una app › Cambiar el icono de una app | Iconos › Icono de una app |
| Inicio › Ahora › Faltan las notificaciones (requisito) | Ahora › sin título |
| Inicio › Ahora › Ahora (`nowEnabled`) | Ahora › sin título |
| Inicio › Ahora › En curso (`liveNow`) | Ahora › sin título |
| Inicio › Ahora › Apps sin En curso (`liveMuted`) | Ahora › sin título |
| Inicio › Mensajes › Respuestas rápidas (`quickReplies`) | Ahora › Mensajes |
| Inicio › Mensajes › También en grupos (`quickRepliesGroups`) | Ahora › Mensajes |
| Inicio › Mensajes › Gemini en los mensajes (enlace) | Ahora › Mensajes |
| Inicio › Qué tiene en cuenta › Audio Bluetooth (estado) | Ahora › Qué tiene en cuenta |
| Inicio › Qué tiene en cuenta › Apps de cada sitio (`nowPlace`) | Ahora › Qué tiene en cuenta |
| Inicio › Qué tiene en cuenta › Sitios cercanos (`nowNearby`) | Ahora › Qué tiene en cuenta |
| Inicio › Qué tiene en cuenta › Devolver llamadas (`nowCallBack`) | Ahora › Qué tiene en cuenta |
| Inicio › Más en Ahora › Tu día a lo largo del día (`nowDayPhases`) | Ahora › Tu día |
| Inicio › Más en Ahora › Ruta en el coche (`nowRoute`) | Ahora › Qué más enseña |
| Inicio › Más en Ahora › Lo copiado (`nowClip`) | Ahora › Qué más enseña |
| Inicio › Más en Ahora › Gemini en Ahora (enlace) | Ahora › Qué más enseña |
| Inicio › Sugerencias silenciadas › rejilla | Ahora › Sugerencias silenciadas |
| Inicio › Hora › Grosor (`clockWeight`) | Inicio › Hora |
| Inicio › Hora › Tamaño (`clockSize`) | Inicio › Hora |
| Inicio › Hora › Formato (`clockFormat`) | Inicio › Hora |
| Inicio › Hora › Posición (`clockAlign`) | Inicio › Hora |
| Inicio › Hora › Al cambiar el minuto (`clockAnimate`) [N] | Inicio › Hora |
| Inicio › Hora › Fecha (`dateStyle`) | Inicio › Fecha |
| Inicio › Hora › La hora abre (`clockApp`) | Inicio › Hora |
| Inicio › Hora › La fecha abre (`calendarApp`) | Inicio › Fecha |
| Inicio › Junto a la hora › requisitos | Inicio › Bajo la hora |
| Inicio › Junto a la hora › piezas (`glance`) | Inicio › Bajo la hora |
| Inicio › Junto a la hora › Batería (`batteryShow`) | Inicio › Bajo la hora |
| Inicio › Junto a la hora › Tiempo › Lugar (`weatherPlace`) | Inicio › Bajo la hora |
| Inicio › Junto a la hora › Tiempo › Al tocar (`weatherApp`) | Inicio › Bajo la hora |
| Inicio › Tu día › Falta el permiso del calendario (requisito) | Ahora › Tu día |
| Inicio › Tu día › Tu día (`dayBrief`) | Ahora › Tu día |
| Inicio › Tu día › Gemini en Tu día (enlace) | Ahora › Tu día |
| Inicio › Notas › Notas en el Inicio (`homeNotes`) | Inicio › Notas |
| Inicio › Notas › Evento o alarma desde una nota (`noteActions`) | Inicio › Notas |
| Inicio › Notas › Tachar la nota al convertirla (`noteStrikeOnConvert`) | Inicio › Notas |
| Inicio › Notas › Gemini en las notas (enlace) | Inicio › Notas |
| Inicio › Música › Reproductor (`playerEnabled`) | Inicio › Música |
| Inicio › Música › App de música (`musicApp`) | Inicio › Música |
| Dock › Huecos (`dockSlots`) | Dock › Huecos |
| Dock › Huecos › Fondo (`dockPlate`) | Dock › Huecos |
| Dock › Orden › nota | Dock › Huecos |
| Dock › Nombres (`dockLabelsChoice`) | Dock › Nombres |
| Dock › Puntos de no leído › requisito | Dock › Puntos |
| Dock › Puntos de no leído › interruptor (`unreadDots`) | Dock › Puntos |
| Dock › Puntos de no leído › Punto / Número (`unreadStyle`) | Dock › Puntos |
| Dock › Puntos de no leído › Apps del dock con su punto (`unreadMuted`) | Dock › Puntos |
| Dock › Deslizar hacia arriba › Deslizar sobre el dock (`dockGestures`) | Dock › Deslizar hacia arriba |
| Dock › Deslizar hacia arriba › Destino de cada app (`swipeTargets`) | Dock › Deslizar hacia arriba |
| Gestos › En el Inicio › Dibujar la inicial (`drawInitial`) | Gestos › Trazo |
| Gestos › En el Inicio › Falta la accesibilidad (requisito) | Gestos › En una zona vacía del Inicio |
| Gestos › En el Inicio › cuatro gestos (`gestureActions`) | Gestos › En una zona vacía del Inicio |
| Gestos › Índice de letras › Siempre/Al tocar/Nunca (`traceRail`) | Gestos › Trazo |
| Gestos › Índice de letras › Quieto sobre una app (`traceHoldMenu`) | Gestos › Trazo |
| Gestos › Vibración (`haptics`) [N] | Gestos › Vibración |
| Gemini › arriba › Gemini Nano (`geminiAnswers`) | Gemini › sin título |
| Gemini › arriba › En este teléfono (estado) | Gemini › sin título |
| Gemini › En la barra › Responder aquí (ejemplo) | Gemini › En la barra de búsqueda |
| Gemini › En la barra › Buscar antes en internet (`geminiWeb`) | Gemini › En la barra de búsqueda |
| Gemini › En la barra › Entender órdenes (`geminiCommands`) | Gemini › En la barra de búsqueda |
| Gemini › En la barra › Buscar apps por lo que hacen (`geminiFindApps`) | Gemini › En la barra de búsqueda |
| Gemini › Con lo copiado › Acciones sobre lo copiado (`geminiClipTools`) | Gemini › Con lo copiado |
| Gemini › Con lo copiado › Traducir a (`geminiTranslateTo`) | Gemini › Con lo copiado |
| Gemini › Con lo copiado › requisito Portapapeles | Gemini › Con lo copiado |
| Gemini › Con lo copiado › Imágenes copiadas (`geminiClipImages`) | Gemini › Con lo copiado |
| Gemini › Con lo copiado › requisito Ahora | Gemini › Con lo copiado |
| Gemini › Con lo copiado › Lo copiado en el Inicio (`nowClipTools`) | Gemini › Con lo copiado |
| Gemini › En Ahora y Tu día › Por qué, con Gemini (`nowWhyGemini`) | Gemini › En Ahora y Tu día |
| Gemini › En Ahora y Tu día › requisito Tu día | Gemini › En Ahora y Tu día |
| Gemini › En Ahora y Tu día › Tu día en una frase (`dayBriefGemini`) | Gemini › En Ahora y Tu día |
| Gemini › Mensajes › requisito | Gemini › Mensajes |
| Gemini › Mensajes › Sugerir respuestas (`quickRepliesGemini`) | Gemini › Mensajes |
| Gemini › Mensajes › Al volver al Inicio (`quickRepliesGeminiAuto`) | Gemini › Mensajes |
| Gemini › Notas › requisito | Gemini › Notas |
| Gemini › Notas › Con Gemini si no la entiende (`noteActionsGemini`) | Gemini › Notas |
| Gemini › Zonas › Ordenar con Gemini (`zonesGemini`) | Gemini › Zonas |
| Gemini › Zonas › Qué apps ordena (`zonesGeminiManual`) | Gemini › Zonas |
| Gemini › Zonas › Islas nuevas (`zonesGeminiNew`) | Gemini › Zonas |
| Gemini › Privacidad › Apps que Gemini no lee (`notificationAiExcluded`) | Gemini › Privacidad |
| Búsqueda › Al abrir › Teclado al abrir (`searchKeyboardOnOpen`) | Búsqueda › Teclado |
| Búsqueda › Al abrir › Teclado al desplazar (`searchHideKeyboardOnScroll`) | Búsqueda › Teclado |
| Búsqueda › Al abrir › Fondo de la barra (`searchVeil`) | Búsqueda › Barra |
| Búsqueda › Al abrir › Con la barra vacía (`searchRecents`) | Búsqueda › Barra |
| Búsqueda › Al abrir › Sin las apps del dock (`recentsSkipDock`) | Búsqueda › Barra |
| Búsqueda › Buscar fuera › Asistente de IA (`assistantPackage`) | Búsqueda › Buscar fuera |
| Búsqueda › Buscar fuera › Búsqueda web (`webSearchPackage`) | Búsqueda › Buscar fuera |
| Búsqueda › Buscar fuera › Al escribir/Siempre/Sin resultados (`searchOutputs`) | Búsqueda › Buscar fuera |
| Búsqueda › sin título › Portapapeles (`clipboardActions`) | Búsqueda › Respuestas y lo copiado |
| Búsqueda › sin título › Gemini con lo copiado (enlace) | Búsqueda › Respuestas y lo copiado (unido en «Gemini en la barra») |
| Búsqueda › Personas › Contactos (requisito) | Búsqueda › Personas |
| Búsqueda › Personas › Foto / Iniciales (`contactPhotos`) | Búsqueda › Personas |
| Búsqueda › Personas › Personas favoritas (`favoritePeople`) | Búsqueda › Personas |
| Búsqueda › Órdenes › Acciones de app en la barra (`searchAppOptions`) | Búsqueda › Apps |
| Búsqueda › Órdenes › Accesos directos de la mejor app (`searchAppShortcuts`) | Búsqueda › Apps |
| Búsqueda › Órdenes › Teléfono escrito (`searchDial`) | Búsqueda › Órdenes |
| Búsqueda › Órdenes › Órdenes del teléfono (`phoneCommands`) | Búsqueda › Órdenes |
| Búsqueda › Órdenes › Eventos y recordatorios (`naturalAgenda`) | Búsqueda › Órdenes |
| Búsqueda › Órdenes › Música desde la barra (`musicSearch`) | Búsqueda › Órdenes |
| Búsqueda › Respuestas › Respuestas al instante (`inlineAnswers`) | Búsqueda › Respuestas y lo copiado |
| Búsqueda › Respuestas › Cambio de divisas (`currencyRates`) | Búsqueda › Respuestas y lo copiado |
| Búsqueda › Respuestas › Gemini en la barra (enlace) | Búsqueda › Respuestas y lo copiado |
| Zonas › Zonas › Ver Zonas | Zonas › sin título |
| Zonas › Zonas › Nombres en Zonas (`zonesLabels`) | Zonas › Cómo se ven |
| Zonas › Zonas › Islas (`zonesPlate`) | Zonas › Cómo se ven |
| Zonas › Zonas › Tamaño de los iconos en Zonas (`zonesIconScale`) | Zonas › Cómo se ven |
| Zonas › Zonas › Orden en cada isla (`zonesOrder`) | Zonas › Orden |
| Zonas › Zonas › Isla Dev vacía (`zonesEmptyDev`) | Zonas › Orden |
| Zonas › Islas propias › filas por isla | Zonas › Islas propias |
| Zonas › Islas propias › Nueva isla | Zonas › Islas propias |
| Zonas › Islas propias › Ordenar con Gemini (acción) | Zonas › Islas propias (como «Ordenar ahora») |
| Zonas › Islas propias › Deshacer el último orden | Zonas › Islas propias |
| Zonas › Islas propias › Gemini en Zonas (enlace) | Zonas › Islas propias |
| Zonas › Apps ocultas › lista con Mostrar | Zonas › Apps ocultas |
| Zonas › Apps ocultas › Ocultar apps | Zonas › Apps ocultas |
| Zonas › Candado › Abrir con huella (`hiddenLock`) | Zonas › Apps ocultas |
| Zonas › Candado › Probar | Zonas › Apps ocultas |
| Pausa › Apps con pausa (`pausedApps`) | Pausa › Apps con pausa |
| Pausa › Duración › Segundos (`pauseSeconds`) | Pausa › Duración |
| Pausa › Duración › Ver la pausa | Pausa › Duración |
| Pausa › Duración › Cuenta atrás (`pauseRing`) | Pausa › Duración |
| Pausa › Uso de hoy › requisito | Pausa › Uso de hoy |
| Pausa › Uso de hoy › Solo la pausa / Con el uso de hoy (`pauseStats`) | Pausa › Uso de hoy |
| Permisos › diez filas de acceso | Permisos (+ Ubicación precisa y Registro de llamadas [N]) |
| Escenas › teselas Normal/Coche/Noche/Auriculares | Escenas › sin título |
| Escenas › Coche › Coche (`sceneCar`) | Escenas › Coche |
| Escenas › Coche › Bluetooth del coche (`carDevice`, `carDeviceName`) | Escenas › Coche |
| Escenas › Coche › Dock del coche (`carApps`) | Escenas › Coche |
| Escenas › Noche › Noche (`sceneNight`) | Escenas › Noche |
| Escenas › Noche › Horas (`nightFrom`, `nightUntil`) | Escenas › Noche |
| Escenas › Noche › Tono de la noche (`nightAccent`, `customNightAccent`) | Aspecto › Acento de noche (en Escenas queda solo un enlace) |
| Escenas › Noche › Ocultar islas en Zonas (`nightHiddenZones`) | Escenas › Noche |
| Escenas › Auriculares › Auriculares (`sceneHeadphones`) | Escenas › Auriculares |
| Escenas › Auriculares › Audio Bluetooth (requisito) | Escenas › Auriculares |

Duplicados del inventario y su solución:

| Duplicado | Solución |
|---|---|
| Tono de la noche en Aspecto y en Escenas | Una opción en Aspecto; enlace en Escenas |
| Dos «Ordenar con Gemini» | «Gemini ordena Zonas» (interruptor) y «Ordenar ahora» (acción) |
| Portapapeles / Lo copiado / Lo copiado en el Inicio | «Lo copiado en la barra», «Lo copiado en Ahora», «Acciones con lo copiado en Ahora» |
| Bluetooth, contactos, notificaciones y uso como filas en varias páginas | Son requisitos, no opciones; una fórmula única (§4.2) y una vez por página |
| Tamaño de los iconos (Iconos y Zonas) | Valores distintos; Zonas dice «Como en Iconos» |
| Fondo de las placas (Aspecto y Zonas) | Valores distintos; Zonas dice «Como el Inicio» y se llama «Fondo de las islas» |
| Nombres (Dock y Zonas) | Valores distintos; cada uno en su página |
| Tu día en dos grupos y dos páginas | `dayBrief` y `nowDayPhases` juntos en Ahora › Tu día; `dayBriefGemini` en Gemini |
| Evento desde nota / Eventos y recordatorios | Funciones distintas (nota frente a barra); cada una en su sitio |
| Música en tres sitios | Funciones distintas (reproductor, pieza bajo la hora, barra) |
| Deslizar en Dock y en Gestos | Gestos enlaza a Dock › Deslizar hacia arriba |

---

## 7. Plan de implementación

Cuatro partes en orden. Cada parte deja la app compilando y con `./gradlew spotlessCheck check assembleDebug` en verde, y es un commit propio. Cada parte actualiza §6.9 de `docs/DISENO.md` y §11 de `docs/PLAN.md` con lo que cambie.

### Parte 1. Estructura: página Ahora, grupos, movimientos y textos

- Añadir `SettingsDestination.NOW` (`hasPreview`, ancla TOP), su icono `ic_lightbulb` y su resumen. Mover `HomeAnchor.MESSAGES` y `DAY_BRIEF` a NOW. Cambiar los destinos de `settings_gemini_needs_now` y de quick replies.
- Portada nueva: grupos, orden, bienvenida al pie, resúmenes nuevos, `list_separator` traducible, comentario de `LOOK_SUMMARY_ITEMS`.
- Reordenar y reagrupar todas las páginas según §3. Aplicar los renombres de §4.1 y las fórmulas de §4.2 (textos de requisitos). Tono de la noche solo en Aspecto, con enlace en Escenas. Pausa › Duración con teselas.
- Añadir NOW a `ALISIO_PAGES` con sinónimos y corregir los sinónimos malos (el índice por opción llega en la parte 3).
- Archivos: `core/settings/SettingsDestination.kt`, `test/.../core/settings/SettingsDestinationTest.kt`, `feature/settings/CoverPage.kt`, `HomePage.kt`, `NowPage.kt` [N], `LookPage.kt`, `AccentSettings.kt`, `SignatureSettings.kt`, `GlanceSettings.kt`, `MessagesSettings.kt`, `DockPage.kt`, `SearchPage.kt`, `GeminiSettings.kt`, `GeminiPage.kt`, `ScenesPage.kt`, `ZonesPage.kt`, `ZonesLookChoices.kt`, `PausePage.kt`, `SettingsScreen.kt`, `SettingsParts.kt`, `feature/search/SearchViewModel.kt`, `res/values/strings.xml`, `res/values-es/strings.xml`.

**Hecho en la parte 1, con lo que el código obligó a cambiar:**

- **Pausa › Duración.** La pausa real no dibuja un anillo de cuenta atrás: enseña la cifra de los segundos. Las teselas dibujan esa cifra con la letra de la hora y el icono del reloj de arena, no un anillo. Desde la revisión E8 el anillo es una opción («Cuenta atrás», `pauseRing`, apagada de serie) y las teselas lo dibujan cuando está elegido.
- **Aspecto en inglés.** La página sigue como "Appearance" (`settings_appearance`): la fila de §2 no lleva [R] para su nombre, y "Look" solo aparece en esta tabla.
- **Resumen de Permisos.** «Falta N: <acceso> para <función>» necesita saber qué función pide cada acceso: queda para la parte 2, con el registro de requisitos (hecho en la parte 2).
- **Escenas › Tono de la noche.** Es una fila de enlace con el círculo y el nombre del tono, que abre Aspecto; el selector solo vive en Acento de noche.
- **Tipos de cambio.** El aviso de privacidad pasa a una `Note` bajo la fila, solo con la opción encendida; el subtítulo queda en una línea.
- **Bluetooth y contactos.** Los requisitos de Auriculares y de Personas usan la fórmula de §4.2 (`settings_needs_bluetooth`, `settings_needs_contacts`) con `RequirementRow`.

### Parte 2. Permisos y requisitos

- `Access.CALL_LOG` y `Access.PRECISE_LOCATION`. `blockingAccess()` devuelve los motivos (`Map<Access, List<…>>`). La portada y «Hace falta» dicen qué función pide cada acceso.
- Grupos «Sin permitir» y «Permitidos»; marca `ic_check` «Permitido».
- `Access.row()` como única fuente de icono y texto; `WelcomeScreen` la reutiliza (`ic_schedule`, `ic_check`).
- Subtítulos de calendario y Bluetooth; subtítulos largos a una línea con `Note`. Los nombres de One UI se confirman en el S26 antes de cambiarlos.
- Archivos: `core/settings/SettingsDestination.kt` (`Access`, `AccessUse`, `blockingAccess`), su test, `feature/settings/PermissionsPage.kt`, `AccessibilityNotice.kt`, `CoverPage.kt`, `HomePage.kt`/`NowPage.kt` (filas de requisito), `feature/onboarding/WelcomeScreen.kt`, `res/values*/strings.xml`.

**Hecho en la parte 2, con lo que el código obligó a cambiar:**

- **`blockingAccess` no cambia de tipo.** Los motivos salen de una función nueva, `accessNeeds()` (`Map<Access, List<AccessReason>>`); `blockingAccess` devuelve sus claves y sus usos y tests siguen igual.
- **Ubicación precisa y registros de llamadas no bloquean.** §3.12 dice que la precisa «la pide Apps de cada sitio», pero esa regla funciona con la aproximada (`PlaceSource.granted` acepta las dos); la precisa solo da nombres y distancia a Sitios cercanos, que sin ella abre la búsqueda del mapa. Devolver llamadas se ve apagada sin el permiso y tocarla lo pide: contarla como «hace falta» dejaría un aviso que no se quita sin conceder. Las dos filas salen en «Sin permitir» o «Permitidos».
- **Requisitos como subtítulo.** Apps de cada sitio, Ruta en el coche, Devolver llamadas y el Bluetooth del coche siguen diciendo el requisito en el subtítulo de su fila, ya con la fórmula «Falta el acceso a …»: son interruptores que piden el permiso al encenderse y pasarlos a `RequirementRow` cambiaría ese patrón.
- **Nombres.** Se usan los de AOSP: «Acceso a datos de uso», «Modificar ajustes del sistema», «Dispositivos cercanos», «Registros de llamadas». La regla de Ahora sigue llamándose «Audio Bluetooth», porque nombra lo que mira, no el permiso. Falta confirmarlos en el S26 (PLAN §11).
- **Ubicación precisa con `ic_place`.** No hay un vector propio y es el mismo permiso de Android con más detalle.
- **Motivos sin enlace.** Tocar un motivo de «Hace falta» no lleva todavía a su opción: llega con el mecanismo de la parte 3.
- **`AccessibilityNotice.kt` no cambia**: no nombra ningún acceso de la lista.

### Parte 3. Registro de opciones y buscador a la opción exacta

- `core/settings/SettingOption.kt` [N] con todas las opciones y grupos de §3, y sus tests (id único, una página por id, cada clave de `Prefs` en un solo `SettingOption`, sinónimos sin colisiones).
- `string-array settings_syn_<id>` en los dos idiomas; `ALISIO_PAGES` deja de tener listas a mano.
- `search()` devuelve el término que coincidió; subtítulo «Página › Grupo · término»; peso 0,75 para opciones.
- `Target.AlisioSettings(destination, optionId)`, `Modifier.settingAnchor(id)`, desplazamiento, pliegue de la hoja, resaltado, `Note` de dependencia. `GeminiSection` y `HomeAnchor` pasan a ids del registro. Los enlaces «Necesita… · Abrir» y «Gemini en…» usan el mismo mecanismo.
- Archivos: `core/settings/SettingOption.kt` [N], `test/.../core/settings/SettingOptionTest.kt` [N], `core/search/SearchIndex.kt` y su test, `feature/search/SearchViewModel.kt`, `feature/search/SearchScreen.kt`, `feature/settings/SettingAnchor.kt` [N], `SettingsScreen.kt`, todas las páginas de `feature/settings/` (añadir `settingAnchor`), `res/values*/strings.xml`.

**Hecho en la parte 3, con lo que el código obligó a cambiar:**

- **Registro.** `SETTING_OPTIONS` y `SETTING_GROUPS` (`core/settings/SettingOption.kt`) cubren las doce páginas con ids `<página>.<nombre>` en snake_case, no en camelCase como el ejemplo de §5. Hay una lista de grupos además de la de opciones: el grupo es sitio de llegada y resultado de la barra. Algunas opciones cambian de nombre para no repetir el id de su grupo: `look.accent_color`, `look.night_tone`, `icons.icon_style`, `home.glance_items`, `dock.slot_count`, `now.your_day`, `gemini.zones_sort`, `scenes.car_on`, `pause.paused_apps`…
- **`prefsKeys` son nombres de clave de DataStore** (`dock_slots`, `gemini_answers`), no campos de `Prefs`: es lo que «De serie» y la copia tocan. `AlisioSettings.knownKeys()` los lista y su companion pasa de privado a interno para el test. Las claves internas van en `INTERNAL_PREFS_KEYS`; los interruptores antiguos de los gestos (`lock_double_tap`, `notifications_swipe`, `zones_pinch`) son de la opción de su gesto.
- **Sinónimos.** Los títulos se indexan en los dos idiomas a la vez (`SettingTexts`, un contexto por idioma), así que `settings_syn_<id>` solo existe donde hacen falta términos que el título no dice. El test de recursos (`SettingOptionTextsTest`) comprueba título para cada id, los mismos arrays en los dos idiomas y que ningún término lleve a dos páginas, sin lista de excepciones. Fuera «api key» y «clave de la api»; «velo» y «veil» son de `search.veil`; «islas» deja de ser sinónimo de la página Zonas, porque ya es el título del grupo.
- **Resultado.** «Página › Grupo» (el grupo se omite si se llama como la opción) y «· término» cuando ganó un sinónimo (`SearchHit.matched`). Los grupos con título también son resultado, con el peso de las opciones.
- **Llegada.** `SettingsScreen` recibe `focus` (id de opción o de grupo). La página busca el primer sitio registrado en `settingLandings(id)`: la opción, sus padres por `dependsOn` y su grupo. Lo lleva al primer tercio con `bringIntoView` (curva por defecto de Compose, no Standard), lo resalta al 12 % del acento y lo funde en 1,2 s; sin animaciones, el resalte se queda 1,2 s y se quita. TalkBack lo oye por una región viva con el título. La página entra con su transición de siempre, no sin animar.
- **Sitios de llegada.** Todos los grupos llevan id (`SettingsGroup(..., id)`), y las filas donde cabía sin rehacer el componente (`Modifier.settingAnchor` o `SettingAnchor { }`). Las opciones sin sitio propio (filas dentro de una tesela, duración de Pausa, opciones de isla) llegan a su grupo. La `Note` de dependencia solo sale si se cayó en la opción madre.
- **`HomeAnchor` desaparece; `GeminiSection` lleva su id de grupo.** Los enlaces «Necesita… · Abrir», «Gemini en…», el tono de la noche de Escenas, el dock de Gestos y el grosor de Letra usan `LocalOpenSettingFocus` con el id de su opción.
- **Motivos de Permisos.** Cada `AccessReason` lleva el id de su opción o grupo (`settingId`). En «Hace falta», bajo cada acceso sin conceder, una fila por motivo con su página y «Abrir» lleva allí con `LocalOpenSettingFocus`, para apagar la opción en vez de permitir. Tocar la fila del acceso sigue pidiéndolo.
- **Requisitos de una vez.** En Gemini, «Necesita «Ahora»» sale solo en Con lo copiado, que va antes que Ahora y Tu día. En Zonas, «Ordenar ahora» sin su interruptor lleva encima «Necesita «Gemini ordena Zonas» · Abrir» hacia `gemini.zones_sort`; la vista Zonas y su hoja siguen diciendo «Ordenar con Gemini».
- **Llegadas con nota.** El estilo de icono (`icons.icon_style`) y las apps con pausa (`pause.paused_apps`) son sitio de llegada, como el color del monocromo y las apps fuera del paquete: buscar una de estas sin su madre elegida cae en la madre y la `Note` lo dice.
- **Búsqueda.** «Ruta en el coche» no tiene sinónimos sueltos («ruta», «indicaciones»), y el grupo «Música» de Inicio no es resultado (`SETTING_GROUPS_NOT_SEARCHED`): son búsquedas de mapas o de una canción, y Enter abriría Ajustes. Una opción que se llama como su página («Ahora») no sale aparte: sus sinónimos pasan a la página. El test de textos prohíbe esas palabras en títulos y sinónimos.

### Parte 4. «De serie» y «Mis estilos»

- Acción «De serie» en la cabecera de cada página, con hoja de antes y después y Deshacer. Usa `SettingOption.prefsKeys` de la parte 3. No toca listas ni Room.
- `Prefs.savedStyles` (clave `saved_styles`, texto JSON), con los tres estilos de serie. Grupo «Mis estilos» en Aspecto. Línea «Estilo: …» bajo la miniatura de la portada.
- La copia de ajustes recoge `saved_styles` sin cambiar su formato; comprobar `core/backup/Backup.kt` y su test.
- Archivos: `data/settings/AlisioSettings.kt`, `core/settings/SavedStyles.kt` [N] (lógica pura: aplicar, comparar, serializar) y su test [N], `feature/settings/SettingsParts.kt` (cabecera y hoja), `SettingsScreen.kt`, `LookPage.kt`, `CoverPage.kt`, `core/backup/Backup.kt` (solo si hace falta), `res/values*/strings.xml`.

**Hecho en la parte 4, con lo que el código obligó a cambiar:**

- **Sin valores de serie por opción.** «De serie» borra las claves de DataStore de la página (`defaultsKeys`, `core/settings/PageDefaults.kt`): sin escribir, cada clave vale lo de serie en `AlisioSettings.read`. Una opción «difiere» si quitar sus claves cambia las `Prefs` que se leen (`changedOptions`); así un valor escrito igual al de serie no cuenta. Deshacer vuelve a escribir lo que había en esas claves (`restoreKeys`).
- **Listas personales.** §3.13 nombra las listas; en el código son `PERSONAL_PREFS_KEYS`: `paused_apps`, `favorite_people`, `car_apps`, `unread_muted`, `live_muted` (silenciadas), `notification_ai_excluded`, `night_hidden_zones` y `saved_styles`. Se añaden el coche elegido (`car_device`, `car_device_name`) y la carpeta de fondos (`wallpaper_folder`), que son cosas del teléfono elegidas por el dueño, y **el candado de ocultas (`hidden_lock`)**: apagarlo de paso con «De serie» en Zonas dejaría ver las ocultas sin la huella. Dock, islas, iconos propios y destinos de deslizar viven en Room y ni se nombran.
- **Hoja de antes y después.** La miniatura completa del Inicio no cabe dos veces en una hoja: el antes y el después son dos teselas con la muestra de un estilo (superficie, hora con su letra, tamaño y grosor, y tres iconos con forma, tamaño y color), y solo salen si esa muestra cambia. Para todas las páginas, la hoja dice cuántas cosas cambian y sus nombres.
- **El botón.** Es un `RoundIconButton(ic_restart)` sin texto al final de la cabecera; el nombre «De serie» va en lo que oye TalkBack («Volver a lo de serie: N cambios»).
- **Estilos de serie en el código.** `saved_styles` guarda solo los propios; De serie, Negro puro y Grande están en `BUILT_IN_STYLES` y no se escriben, para que ni una copia ni un estilo propio los cambien. La hora Grande ya es la de serie, así que Grande se distingue solo por los iconos Grandes.
- **«Estilo: …».** No hay ViewModel de ajustes: la línea sale de `AlisioSettings.styles`, un `StateFlow` calculado fuera del hilo principal a partir de lo escrito, no en cada composición.
- **Mantener pulsado.** `PreviewChoice` acepta `onLongClick` con su etiqueta para TalkBack; los estilos de serie no lo llevan. Mantener abre una hoja con el nombre editable (se guarda al cerrar) y «Borrar el estilo», con Deshacer.
- **Registro.** Grupo `look.styles` primero en Aspecto, con `look.my_styles` (clave `saved_styles`) y `look.save_style`; sinónimos «preset», «presets», «aspecto guardado» / «saved look».
- La copia no cambia: `saved_styles` es un texto más de `Backup.prefs`. `PrefValue.encode()` y `decodePref()` pasan de privadas a internas para que los estilos escriban sus valores igual que la copia.

Por probar en el S26 (release), al final de cada parte: que las miniaturas de Inicio y Ahora se distingan; el resaltado y el pliegue de la hoja desde el buscador; «De serie» con Deshacer; los estilos de serie; los nombres de los accesos en One UI 9.

---

## 4. Actualización Instrumento II (26 de diciembre de 2026)

Cambios sobre la estructura anterior (sin modificar claves de DataStore):

- **Bloques tonales y búsqueda universal.** El cuerpo de Ajustes usa siempre `Background` y cada grupo va dentro de un bloque `SettingsBlock` (`Surface`). La búsqueda está disponible desde la cabecera en todas las páginas y su campo `PillTextField` queda fijado abajo, sobre el teclado. La miniatura plegada se limita a 128 dp (`PreviewFoldedMax`).
- **Movimiento de opción.** `search.home_pill` pasa a `dock.home_pill` (grupo `dock.slots`, visible incluso con 0 huecos).
- **Gemini centralizado.** Se retiran los `InlineGeminiToggle` de Inicio, Ahora, Búsqueda, Zonas y Hoy; esas páginas solo muestran `GeminiLink` hacia `GeminiPage`.
- **Nuevos grupos.** `home.clock` se divide en `home.clock` (estilo) y `home.clock_behavior` (`clock_animate`, `clock_app`). `scenes.night` se divide en `scenes.night`, `scenes.night_look`, `scenes.night_dock_islands` y `scenes.night_alerts`; las teselas superiores de Escenas filtran el grupo visible (al llegar por búsqueda se muestran todas). `zones.hidden` separa `zones.protection` (`locked_apps`, `paused_apps`).
- **Hoy (`TodayPage`).** Bloques de Círculo cercano, Música y contexto (sin jerga «2×2»), Agenda, Notas, enlace a `home.music_app` (sin duplicar `MusicAppOption`), app de comida y enlace a Gemini.
- **Poda de teselas binarias y ejemplos.** Las opciones binarias de reproductor, notas, tinte de superficie, placa/nombres/puntos/deslizar del dock, acento suave y dock de noche pasan a filas con interruptor (`ItemRow`/`DependentSwitch`). `PlateChoices` y `PlateDensityChoices` muestran una sola placa compacta. `SearchPage` reordena por uso diario, quita los ejemplos repetidos y deja `ClipboardPreview` (sin texto tachado) como ejemplo protagonista. Se retiran `NightPair`, `DayPhasesSample`, `GroupLeftOutSample` y la franja de 24 h cuando `!dayAccent`. `Permisos` quita las filas repetidas «Abrir» bajo cada acceso pendiente (ya listadas en el subtítulo).

---

## 8. Actualización «Un solo hilo» (28 de diciembre de 2026)

La estructura no cambia; cambia cómo se elige (`docs/DISENO.md` §4.5) y entran estas opciones:

| Página › Grupo | Opción (ES / EN) | Prefs |
|---|---|---|
| Aspecto › Línea / Line [N] | Color de la línea: Blanca / Oscura / Acento / Propia / Line color | `lineTint`, `lineCustom` |
| | Grosor de la línea: Fina / Normal / Gruesa / Line thickness | `lineWidth` |
| Aspecto › Acento | Nueve colores y el propio (`AccentGrid`), los mismos en el tono de la noche | `accent`, `customAccent`, `nightAccent`, `customNightAccent` |
| Aspecto › Sombra del pie [R, antes «Fondo de la barra y Ahora»] / Footer shade | Cuánto se oscurece el fondo bajo Ahora, el dock y la búsqueda: ya no hay placas que hacer translúcidas | `plateOpacity` |
| Dock › Huecos | Línea de búsqueda / Search line [R, antes «Píldora en el Inicio»] | `showSearchPill` |

- Las teselas de ejemplo desaparecen: los valores se escriben sobre el hilo y el resultado se ve en la miniatura del Inicio.
- Donde este documento diga «tesela», léase una palabra de `WordChoices`; donde diga `SettingsBlock`, un grupo de filas sin fondo.
