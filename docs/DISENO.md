# Alisio · Guía de diseño («Un solo hilo»)

Guía vigente desde el rediseño de diciembre de 2026. Donde contradiga la §6 de `docs/PLAN.md`, manda esta guía.
Las §1 a §4, §6.7, §6.7b y §10 describen la forma actual. El resto de la §6 cuenta sobre todo comportamiento, que el rediseño no tocó: donde aún diga «placa», «píldora», «tesela», «anillo» o «bloque tonal», el dibujo es el de la §4.1.
Los valores marcados «comprobar» se calcularon sin verlos en pantalla: hay que mirarlos en el emulador con un fondo blanco, una foto cargada y escala de fuente 1,3 antes de darlos por buenos. Si se cambia un valor, se cambia aquí y en el token, en ningún otro sitio.

## 1. Idea: «Un solo hilo»

- **Una línea lo une todo.** En el Inicio, un solo trazo escribe la hora, sale de la última cifra, baja por el borde derecho como índice de Trazo, se comba bajo el pulgar y acaba subrayando la búsqueda. No es un adorno: es el reloj, el índice, el separador y el campo a la vez.
- **La misma línea en todas partes.** Donde otra app pondría una caja, Alisio pone el hilo: el borde de una hoja (cuelga en el centro y ese seno es el asa), las opciones de Ajustes (se hunde bajo la palabra elegida), el interruptor (un nudo que corre por él), las secciones de Hoy, las zonas y la barra de deshacer. Color y grosor los elige el dueño una vez (`Prefs.lineTint`, `lineCustom`, `lineWidth`) y valen para todas.
- **Sin cajas.** Nada flota en tarjetas ni píldoras. Agrupan el espacio, la letra y el hilo; sobre el fondo de pantalla, un velo da la legibilidad.
- **Nada aparece ni desaparece de golpe.** Entre pantallas la línea viaja: se recoge, cambia de recorrido y vuelve a escribirse siguiendo al dedo. Lo que se desplaza se funde en los bordes en vez de cortarse.
- **Un filo.** Todo empieza a 24 dp del borde. El texto de toda fila empieza en un segundo filo, a 84 dp.
- **El acento responde.** Marca cuatro cosas: el foco activo, lo elegido, la acción principal y una señal viva (§2.5). Nunca decora, salvo lo que el dueño elige.
- **Todo crece desde el pulgar.** Campo abajo; encima, las salidas; encima, el mejor resultado; lo secundario, arriba.
- **Se elige mirando el Inicio.** Las opciones se eligen por su nombre y el resultado se ve en la miniatura real de arriba, no en un dibujo de cada valor.

La letra de serie es Hanken Grotesk para todo; las cifras de la hora no son letra, son trazos (`core/time/ClockShape.kt`).

## 2. Tokens

Todos viven en `ui/theme` (`AlisioTokens`, `AlisioTypography`, `AlisioMotion`). Ninguna pantalla define constantes propias de color, alfa, margen, radio ni tamaño de letra.

### 2.1 Tipografía

La familia es la elegida en Ajustes → Aspecto → Letra (`FontChoice`): de serie, Hanken Grotesk. Donde la tabla dice Inter o Space Grotesk, es el papel (texto o título), no la familia.

| Papel | Ranura | Familia y peso | Tamaño / interlineado | Notas |
| --- | --- | --- | --- | --- |
| Hora del Inicio | `ClockShape` | trazos, sin letra | `AlisioTokens.ClockHeight` 104 sp | El grosor lo da `AlisioTokens.clockStrokes` según `Prefs.clockWeight` (Fina, Normal, Gruesa) y el de la línea: la hora nunca queda más fina que la línea que sale de ella. Apilada, las horas pesan más que los minutos |
| Cifra grande | `AlisioTokens.Clock` | Light | 112 / 112 sp | −0,045 em. Solo la cuenta atrás de la pausa |
| Cifra | `AlisioTokens.Numeral` | Space Grotesk Light | 40 / 44 sp | −0,02 em, cifras tabulares (`tnum`). Resultado del cálculo y vista previa del velo. La cuenta atrás de la pausa conserva su tamaño actual |
| Título de pantalla | `headlineLarge` | Space Grotesk Medium | 32 / 38 sp | Ajustes, Zonas, pausa, bienvenida |
| Título de hoja | `headlineSmall` | Space Grotesk Medium | 24 / 30 sp | Todas las hojas y la cabecera de persona. Sustituye cada `.copy(fontSize = 24.sp)` |
| Título de fila | `titleMedium` | Inter Medium | 16 / 22 sp | Hoy SemiBold. Una línea |
| Texto y campo | `bodyLarge` | Inter Regular | 15 / 22 sp | La fecha del Inicio usa este estilo en Medium |
| Secundario | `bodyMedium` | Inter Regular | 13 / 18 sp | `TextSecondary` |
| Acción, botón y chip | `labelLarge` | Inter SemiBold | 14 / 20 sp | |
| Pie pequeño | `bodySmall` | Inter Regular | 12 / 16 sp | Sin interletrado. Avisos de Gemini («Revísalo: …») y horas bajo una franja. En `labelMedium` va en Medium: la etiqueta «Ejemplo» y los títulos cortos de Gemini |
| Etiqueta de sección | `AlisioTokens.SectionLabel` | SemiBold | 13 / 18 sp | Sin interletrado, `Text`, mayúscula solo inicial. Hasta dos líneas |
| Sub-etiqueta | `AlisioTokens.SubLabel` | Inter Medium | 13 / 18 sp | `TextSecondary`. Nombre de un control dentro de un grupo de ajustes: el gris la separa de la etiqueta de sección, que va en claro |
| Nombre bajo icono | `AlisioTokens.DockLabel` | Inter Medium | 11,5 / 14 sp | Dock, Zonas, Trazo y teselas |
| Letra del índice | `AlisioTokens.RailLetter` | Inter SemiBold | 11 / 14 sp | Índice de Trazo y de Resto |

- Las cifras usan `fontFeatureSettings = "tnum"` (`Clock` y `Numeral`): Inter, Space Grotesk y Roboto lo traen (comprobado en su tabla GSUB). Quien parte de `Numeral` no lo repite.
- Ninguna ranura de Material conserva el interletrado de Material 3: las que no tienen papel propio (`titleSmall`, `labelSmall`) van a 0 sp.
- Las mayúsculas nunca se escriben en `strings.xml` ni se aplican con `uppercase()`.
- SemiBold queda para acciones, etiquetas de sección e índice. La jerarquía sale de tamaño, familia y color.

### 2.2 Espaciado (rejilla de 4 dp)

| Token | Valor | Uso |
| --- | --- | --- |
| `Edge` | 24 dp | El filo. Margen de contenido en todas las pantallas |
| `Outset` | 12 dp | Margen exterior de placas, filas, campos y teselas. Con 12 dp de relleno interior, su contenido cae en el filo |
| `IconSlot` | 44 dp | Hueco del icono de fila |
| `IconGap` | 16 dp | Del hueco al texto. Segundo filo: 24 + 44 + 16 = 84 dp |
| `RowMinHeight` | 56 dp | 68 dp con secundario. Entre filas: 0 |
| `GroupGap` | 28 dp | Aire antes de una etiqueta de sección |
| `LabelGap` | 8 dp | Aire después de la etiqueta |
| `SettingsGroupGap` | 36 dp | Aire antes de cada grupo de una página de ajustes |
| `SubGroupGap` | 16 dp | Aire antes de una sub-etiqueta; 4 dp después |
| `TitleGap` | 24 dp | Bajo un título de pantalla; 20 dp bajo un título de hoja |
| `PlateGap` | 12 dp | Entre piezas del pie del Inicio y entre islas |
| `TightGap` | 4 dp | Aire mínimo: bajo una sub-etiqueta, alrededor de una tarjeta de una lista, entre un texto y su pie |
| `IconLabelGap` | 6 dp | Del dibujo a su nombre, debajo: teselas de app, Zonas, Trazo y miniaturas de fondo |
| `InlineGap` | 8 dp | Del icono al texto en la misma línea de un control (botón, chip, cabecera de tarjeta) y entre chips. Mide como `LabelGap`, pero es otro papel |

Placas del Inicio (Ahora, Tu día, respuesta rápida y lo copiado): `PlateMinHeight` 68 dp, `PlatePadding` 12 dp con 4 dp al final (el botón ya trae 48 dp de toque), `PlateIconSize` 20 dp (la X), `ChipRowInset` 8 dp (fila de chips, a los lados y debajo). Con la densidad «Compacta» (opción del dueño en Aspecto → Fondo de la barra y Ahora, `Prefs.plateDensity`), la fila pasa a `RowMinHeight` 56 dp y `PlatePaddingCompact` (`ControlPadding` 8 dp arriba y abajo, mismos lados): una placa de título y motivo queda en unos 60 dp. Las dos medidas viajan en `HomePlate` (`LocalHomePlate`), que fija `MainActivity` y repite la miniatura con sus propias `Prefs`. La hora del Inicio baja `ClockTop` (40 dp) desde la barra de estado; el título de un evento bajo la hora se corta en `GlanceEventTitleMax` (180 dp).

Se borran los `ScreenMargin` locales (Inicio, barra, ajustes, pausa, aviso, Zonas).
Toda altura de una pieza con texto es `heightIn(min = …)`, nunca `height(…)`.
Toque mínimo: 48 dp.

### 2.3 Radios

| Token | Valor | Uso |
| --- | --- | --- |
| `PillShape` | 28 dp | Campos dentro de hojas, botones y chips. Las hojas no llevan esquinas: su borde es el hilo (§4.6). La barra de deshacer usa la curva cuadrática del hilo (`ThreadCorner`, 26 dp, §4.8) |
| `CardShape` | 22 dp | Teselas de icono e imagen, el bloque de una isla nueva y el resalte de una zona al arrastrar |
| `RowShape` | 20 dp | Fila pulsada, relleno del destino de Enter |
| `LocalIconShape` | la forma elegida | Iconos de app, carpeta de pila, hueco vacío, caras de los iconos vivos, carátula del reproductor y anillos de elección de icono |

Avatares en círculo. `Shapes.small` pasa a `RowShape`. No hay un quinto radio.

**Excepción, elegida por el dueño (fase 7, E12):** la forma de los iconos no es un radio fijo. Ajustes → Iconos → Forma ofrece Redondeada (0,33 del lado; 17 dp en el icono de 52 dp, el `DockIconShape` de antes y la de serie), Suave (superelipse de exponente 4), Círculo, Cuadrada (0,12 del lado), Gota (tres esquinas de círculo y la de abajo a la derecha de 0,15) y Galleta (círculo festoneado de 12 lóbulos). En un rectángulo no cuadrado, las formas de esquinas miden los radios con el lado corto (el círculo se vuelve píldora) y Suave y Galleta se estiran con él. La geometría está una sola vez en `core/icons/IconShape.kt`: de ahí salen el recorte de los bitmaps (`AppIcons`) y la `Shape` de Compose (`IconOutlineShape`, que provee `AlisioTheme` como `LocalIconShape`), así que el dibujo, su placa y su anillo casan. Se recortan los iconos a color, monocromos y del sistema, los iconos propios y las imágenes de pila; los dibujos de un paquete de iconos van tal cual, con su silueta. Con «Apps fuera del paquete: Como el paquete», las apps que el paquete no trae tampoco se recortan: la silueta la dan el fondo (`iconback`) y la máscara (`iconmask`) del paquete.

**Tamaño de los iconos (fase 7, E4):** el lado de 52 dp (`DockIconSize`) es el de serie, no un fijo. Ajustes → Iconos → Tamaño ofrece Compacto (×0,88: 46 dp), Normal (52 dp, de serie) y Grande (×1,12: 58 dp), siempre redondeado a par (`core/icons/IconScale.kt`), con una app a su tamaño real en cada tesela. Lo provee `AlisioTheme` como `LocalIconScale`. Cambia el icono del dock (su máximo y, solo con Compacto, su mínimo con muchos huecos, `dockIconSize`: con Grande el mínimo sigue en 36 dp para que 8 huecos quepan en 412 dp), el de Zonas (con él, el ancho de celda y cuántas columnas caben; el aire para el nombre no cambia) y el de Trazo (`appIconSize()`). Las filas de lista (barra, Recientes, `IconSlot` 44) y las teselas de los ajustes no cambian: siguen el ritmo de su fila. Los bitmaps se dibujan al lado de la escala elegida, para que no se amplíen borrosos. Zonas puede llevar su propio tamaño (`Prefs.zonesIconScale`, «Como en Iconos» de serie, §6.4): `ZonesScreen` pone esa escala en `LocalIconScale`, y los bitmaps se dibujan a la mayor de las dos (`AlisioSettings.iconRenderScale`).

### 2.4 Color y superficies

Colores base de serie (tono «Grafito» en rampa mineral Slate-Ink, Instrumento II): `Background` `#090C10`, `Surface` `#1A2230`, `Text` `#EEF1F6`, `TextSecondary` `#9BA5B4`, `TextTertiary` `#848F9E` (solo texto de marcador de campo). Acentos (`AlisioTokens.Accents`; se guardan por índice, así que los nuevos van al final, y se enseñan por tono con `AccentOrder`): `#62D8C9` Turquesa, `#8AB4FF` Azul, `#F2B468` Ámbar, `#C8A6FF` Lila, `#FF917C` Coral, `#FF9CC2` Rosa, `#B4DB74` Lima, `#F1D65E` Amarillo y `#D9D1C3` Arena. El último hueco de cada paleta es el color propio, también en la bienvenida.

**La línea** (`core/theme/LineLook.kt`): blanca de serie, oscura, del acento o de un color propio; fina (1,25 dp), media (2 dp) o gruesa. Una línea oscura (`isDarkLine`) oscurece también el texto de lo alto del Inicio (`WallpaperInk.Dark`) y retira el velo de ahí, que lo haría ilegible. Fuera del fondo de pantalla se usa `AlisioTokens.Line`, donde una línea oscura pasa a clara.

**Portadas de las listas de Hoy** (`core/theme/CoverInks.kt`): cuatro tonos hermanos del acento (±12° de matiz, luminancia entre 0,05 y 0,15) con el dibujo en blanco. Así siguen al tema o al fondo, y el ánimo lo dice la onda, no el color.

**Superficies** (decisión del dueño, Ajustes → Aspecto → Superficies, `Prefs.surfaceTone` y `Prefs.surfaceTint`): `Background`, `Surface`, `Fill`, `Plate`, `ZonesVeil`, `Scrim` y `SearchVeil` no son constantes: salen de `AlisioSurfaces` (`LocalSurfaces`, que fija `AlisioTheme`) y solo se leen al componer. Tonos: «Grafito» (de serie, los colores de arriba) y «Negro» para el panel AMOLED: `Background` `#000000`, `Surface` `#131822` y `Fill` `Text` α 0,08 (con 0,06 un campo casi no se separaba del negro). «Teñir con el acento» (apagado de serie) mezcla un 14 % del acento en `Surface` y un 8 % en el `Background` Grafito; el `Background` Negro sigue negro puro. Con cualquier tono y acento de la paleta, `TextSecondary` pasa de 4,5:1 sobre fondo y superficie y `Text` de 7:1 (`SurfacesTest`). El velo del Inicio (`wallpaperVeil`) sigue siempre en grafito: oscurece para leer, no es superficie. El tinte usa el acento de destino, no el del fundido.

| Token | Valor | Uso |
| --- | --- | --- |
| `Veil` | Degradado vertical de `Background`; ver §3 | Inicio y vista previa de ajustes |
| `ZonesVeil` | `Background` α 0,70 uniforme | Zonas y Hoy |
| `Scrim` | `Background` α 0,92 | Trazo abierto |
| `SearchVeil` | `Background` α 0,88 (`SEARCH_VEIL_ALPHA`) | Barra con velo (§6.3) |
| `Plate` | `Surface` α 0,86 | Carpeta de pila, hueco vacío y placa opcional del dock. El pie del Inicio no lleva placa: la opacidad elegida (`Prefs.plateOpacity`) es la del velo del pie (`footerVeil`: 0,92, 0,74 o 0,50). En Zonas, `Prefs.zonesPlate` es la del fondo entero (`zonesGround`) |
| `PlateHighlight` | `Text` α 0,10 | Micro-filo superior de `0,75 dp` (`Modifier.floatingPlate`), exclusivo de placas sobre el fondo de pantalla |
| `Background` opaco | `#090C10` (Negro: `#000000`) | Barra, ajustes, pausa, bienvenida, aviso |
| `Surface` opaco | `#1A2230` (Negro: `#131822`) | Insignias pequeñas (la cruz sobre un icono) y la bandeja de destinos de Zonas. Hojas, Ajustes y barra de deshacer van en `Background` |
| `OnAccent` | `#090C10` fijo | Texto e iconos sobre el acento y color con que se mide si un acento es legible; no cambia con el tono |
| `Fill` | `Text` α 0,06 (Negro: 0,08) | Único relleno dentro de fondo opaco, hoja o placa: campo, chip sin elegir, botón tonal, avatar sin foto, fondo de tesela, pista del interruptor apagado |
| `AccentSoft` | `Accent` α 0,14 | Relleno del destino de Enter y del chip elegido |
| `OnWallpaperShadow` | Negro α 0,45, desenfoque 10 dp, sin desplazamiento | Texto que va directo sobre el fondo |

- Se borran `SurfaceElevated`, `CardBorder` y `ControlBorder`. En el `colorScheme`, `surfaceContainer`, `outline` y `outlineVariant` apuntan a `Fill` (resuelto sobre `Surface`).
- Texto directo sobre el fondo: siempre `Text` opaco con `OnWallpaperShadow`. Se quitan las alfas 0,82, 0,9 y 0,72.
- Texto sobre acento: `OnAccent` (el grafito de siempre, también con el tono Negro: sobre negro el acento solo gana contraste).
- No hay rojo. Lo destructivo va en `TextSecondary` y se puede deshacer.

### 2.5 Acento: usos permitidos

1. **Destino de Enter y foco activo («La Muesca»):** relleno `AccentSoft` sin borde, barra vertical `ReadingTick` (3 × 20 dp) en acento al borde inicial e `ic_keyboard_return` de acento al final.
2. **Elegido:** anillo de la tesela (2 dp, sin cambiar relleno), `ic_check` en listas, interruptor encendido, chip elegido, muestra de acento marcada.
3. **Acción principal:** relleno de `PrimaryButton` y texto de `TextAction`.
4. **Señal viva:** cursor, letras coincidentes de la búsqueda, punto de no leído, marca de deslizar sobre un icono, pista de música activa y próximo evento en Hoy.

Fuera de esos cuatro usos no hay acento: ni en iconos de fila, ni en etiquetas, ni en bordes de campo, ni en textos informativos, ni en brillos. Excepciones elegidas por el dueño, apagadas de serie: el tinte de las superficies (§2.4), el Monocromo «Con el acento» de los iconos de app (§6.9, Iconos) y el anillo de la cuenta atrás de la pausa (§6.6).

**Excepción, elegida por el dueño (revisión E3): la marca de Gemini.** La estrella que abre una tarjeta de Gemini (`GeminiCard`) y la pieza de ofertas (`GeminiOffers`) va en acento, siempre con el componente `GeminiMark` (`ui/components/GeminiMark.kt`, 18 dp). En filas, chips y hojas la estrella es un icono más, en `Text` o `TextSecondary`.

### 2.6 Estados

| Estado | Dibujo |
| --- | --- |
| Pulsado | `Text` α 0,08 con la forma del elemento (indicación de Material, definida una vez en `AlisioTheme`). Iconos de app sobre el fondo (dock, Zonas y la app bajo el dedo en Trazo): solo el icono encoge a `MotionStyle.pressedScale` (0,94; 0,88 en Expresivo, §2.7) con `Modifier.pressScale`, sin caja; baja con `Fast` y vuelve con `AlisioMotion.release` (`Follow`, o un rebote corto en Expresivo), y sin animaciones del sistema cambia de golpe. Un arrastre que se queda el gesto (deslizar o mover un hueco del dock, coger una app en Zonas) cancela el pulsado |
| Destino de Enter | `ItemRow(enterTarget = true)`: relleno `AccentSoft`, `RowShape`, `ic_keyboard_return` de 20 dp |
| Elegido en lista | `ic_check` de acento al final, sin caja. `selectable(role = RadioButton)` |
| Tesela elegida | `Modifier.selectedTile(true)`: anillo de acento de 2 dp, sin cambiar el relleno. Nombre en `Text`; las demás, en `TextSecondary` |
| Chip elegido | Relleno `AccentSoft`, texto de acento. Sin elegir: `Fill`, texto `Text`. Nunca borde |
| Encendido / apagado | `ThreadSwitch`: un nudo que corre por un trozo de hilo. Apagado, el hilo cuelga flojo y el nudo, hueco, está a la izquierda; encendido, el hilo se tensa y el nudo llega lleno, en acento, al otro extremo. Fila con `toggleable(role = Switch)` |
| Sin requisito | Contenido a α 0,38, `disabled()`, sin estado. El requisito aparece como acción «Permitir» (o «Abrir», si lo que falta es otra opción de Alisio) |
| Ejemplo de una opción | `SettingsExample` (§4.10): piezas reales a α 1, sin `enterTarget`, sin `selected` y sin toque. Nunca α 0,38: esa alfa es solo «sin requisito» |
| Arrastrando | Escala 1,04. Los destinos posibles a α 1; los imposibles, a α 0,38 |
| Destino de arrastre | `selectedTile(true)` sobre la isla bajo el dedo |
| Destructivo | `TextSecondary`, último de su grupo, separado `GroupGap`, con `UndoBar` |

### 2.7 Movimiento (`ui/theme/AlisioMotion.kt`, objeto `AlisioMotion`)

| Token | Valor | Uso |
| --- | --- | --- |
| `Fast` | 120 ms, `LinearOutSlowInEasing` | Pulsado, marcas, anillo |
| `Standard` | 190 ms, `CubicBezierEasing(0.2f, 0f, 0f, 1f)` | Subpáginas de ajustes, ocultar el Inicio, aparecer Ahora y reproductor, cambio de contenido de una hoja |
| `Screen` | 260 ms, la misma curva | Barra, Zonas, ajustes, Hoy |
| `Exit` | 140 ms, `CubicBezierEasing(0.3f, 0f, 1f, 1f)` | Toda salida |
| `Follow` | `spring(dampingRatio = 0.92f, stiffness = 650f)` | Lo que sigue al dedo |

- Solo se animan la alfa y un desplazamiento de 12 dp como máximo: lo que entra sube 12 dp y aparece; lo que sale se desvanece. Dos excepciones, porque siguen al dedo y no son una transición: las letras de Trazo, que se abren desde el dedo y llevan la lupa (crecen y se apartan del pulgar), y el arrastre de un hueco del dock (§6, «Mover un hueco»: sube hasta 14 dp, escala 1,04 y los vecinos se apartan un puesto con `Follow`). El pulsado de un icono de app (escala 0,94, §2.6) es un estado, no una transición.
- Sin rebotes, sin escalonados, sin nada en bucle, con el movimiento de serie.
- **Excepción elegida por el dueño: movimiento «Expresivo»** (`Prefs.motion`, `MotionStyle`; «Sereno» es el de serie y es la tabla de arriba). En Expresivo, `Standard` y `Screen` siguen siendo curvas sin rebote, algo más largas (280 y 380 ms); solo la posición y la escala de lo que entra usan `AlisioMotion.move`, un `spring(dampingRatio = 0.72f, stiffness = 380f)` con un rebote leve. Una alfa, un alto o un relleno con muelle tiemblan y pueden bajar de 0. Lo que entra sube 24 dp (`AlisioMotion.enterRise`). Al abrir una pantalla, su alfa espera 40 ms a que el Inicio se apague, y al cambiar de página lo viejo sale en 90 ms antes de que entre lo nuevo: así no se ven dos relojes ni dos títulos a la vez. El pulsado de un icono baja a 0,88 y vuelve con un rebote corto (`AlisioMotion.release`). `Fast`, `Exit` y `Follow` no cambian, y nada anima en bucle tampoco aquí. El estilo vive en `AlisioMotion.style`, que pone `AlisioTheme`: ninguna pantalla lo lee aparte. Se elige en Ajustes → Aspecto → Movimiento. `MotionScheme.expressive()` de Material 3 no se usa: en la versión del BOM es interna.
- La hora del Inicio puede fundir las cifras que cambian al pasar el minuto (`Prefs.clockAnimate`, apagado de serie; docs/IDEAS.md §3.3): la cifra vieja se va y la nueva aparece con `Standard` Sereno, sin desplazarse; las iguales no se mueven. Solo anima al cambiar el texto y nunca con las animaciones del sistema quitadas.
- El acento se funde con `Screen` Sereno al cambiar (un muelle pasaría un instante por otro color) (elegir otro, el paso del color del día, entrar o salir de la calma de la escena Noche). Mientras se arrastra un color propio o el tono de la noche, sigue al dedo sin fundido.
- Las hojas usan la animación de `ModalBottomSheet` para abrir y cerrar. El gesto atrás no: el de Material escala la hoja, y `AlisioSheet` lo sustituye por el de abajo.
- La vibración se pide por su significado con `AlisioHaptics` (`ui/theme`), nunca con una constante suelta: `step` (paso: cambiar de letra o de app en Trazo, pasar sobre una isla que acepta, cambiar de puesto al reordenar), `done` (hecho: el gesto acaba en una acción, Enter, poner en el dock, soltar en una isla), `limit` (límite: lo pedido no se puede hacer), `threshold` (cruzar o deshacer el umbral de un deslizar), `dragStart` (algo se despega para arrastrarlo), `hold` (mantener sin que nada se despegue: la hoja sale al soltar), `toggle` (un interruptor, distinto al encender y al apagar; también un `Chip` con `multiple`, una casilla como «Ocultar islas en Zonas», que vibra al marcar y al desmarcar) y `select` (elegir: una tesela `PreviewChoice`, un `Chip` con `selected` o una muestra de acento pasa a ser la elegida; tocar la que ya lo está no vibra). El deslizador de tono del acento propio (`ColorSlider` con `steps`) vibra `step` al cruzar cada tramo de 30°, y los de saturación y brillo, cada 10 %. Una `ItemRow` con `multiple` vibra `toggle` al marcar y al desmarcar; una con `selected` sin `multiple`, `select` solo si cambia.
- Cuánto vibra Alisio lo decide `Prefs.haptics` (`HapticLevel`, en `AlisioHaptics.level`), siempre por debajo de la vibración táctil del sistema: «Apagada» no vibra nada; «Suave» solo `step`, `done`, `select` y `toggle`, y el paso con el tic más fino; «Normal» (la de serie) es todo lo de arriba; «Fuerte» cambia el tic de `step` y `select` por un clic firme (`VIRTUAL_KEY`), porque Android no deja subir la fuerza de una vibración táctil. Se elige en Ajustes → Gestos → Vibración: cada tesela vibra con su nivel al tocarla.
- El rastro de dibujar una letra (`DrawTrail`) pasa por los puntos medios entre muestras con curvas cuadráticas y se afina y apaga hacia la cola (35 % del grosor y 25 % de la alfa en el primer punto); la punta, bajo el dedo, mide 3 dp en `Text` α 0,85 con su sombra. Sin acento: el dueño lo descartó (revisión E3), así que no es una señal viva de §2.5.
- Atrás sigue al dedo (`FollowingBackHandler`, `ui/components/BackFollow.kt`): la capa que se va a cerrar baja hasta 12 dp y pierde alfa con el progreso (0,4 una pantalla; 0,1 una hoja, que es opaca); soltar antes la devuelve con `Follow` y acabar la cierra con `Exit`. Toda pantalla que tapa el Inicio va en un `BackFollowLayer`, y toda hoja es un `AlisioSheet`, que ya lo trae. Otro gesto que cierre una capa (deslizar la barra hacia abajo, §6.3) usa el mismo movimiento con `Modifier.followProgress`.
- La hora del Inicio va con `ThreadClock`: la tinta de la primera cifra cae en el filo y, al cambiar el minuto, las cifras se funden si el dueño lo eligió.
- El dedo lleva el paso a Hoy, a la búsqueda y a Zonas (`StageTrack`): sigue uno a uno y al soltar continúa con su velocidad. En la bienvenida, un gesto solo pasa de página si va claramente de lado (`core/gesture/PageSwipe.kt`): el desplazamiento vertical siempre gana y volver a la misma página no bloquea los toques.
- Con las animaciones del sistema desactivadas, las duraciones son 0.

## 3. Legibilidad sobre cualquier fondo

1. **Velo único.** `WallpaperVeil(dim, lightWallpaper)` en `ui/components`, sacado de `HomeScreen.kt`. Lo usan el Inicio y la vista previa de ajustes. Las paradas las calcula una función pura `veilStops(dim, lightWallpaper)` en `core/`, con tests.
2. **Paradas.** Arriba `max(0,38 × dim, suelo)`; al 45 % de la altura `max(0,30 × dim, suelo × 0,9)`; abajo `(valor actual).coerceIn(0,66, 1)`.
3. **Suelo según el fondo.** Se lee `WallpaperManager.getWallpaperColors(FLAG_SYSTEM)` y se escucha `addOnColorsChangedListener`. Con `HINT_SUPPORTS_DARK_TEXT`, `suelo = 0,60`; sin esa pista o con `null`, `suelo = 0`. «Poco», «Medio» y «Mucho» siguen graduando por encima del suelo.
4. **Sombra única.** `OnWallpaperShadow` con `style.copy(shadow = …)` en reloj, fecha, `DockLabel` del dock, título y pista de Zonas y letras del índice. No se aplica dentro de placas ni sobre fondo opaco.
5. **Placas.** `Plate` a 0,86 deja el secundario en torno a 4,6:1 sobre blanco puro (comprobar). No se baja para lucir el fondo: el fondo se ve en los dos tercios libres del Inicio. Excepción elegida por el dueño: las placas del pie pueden ser medias o translúcidas (Ajustes → Aspecto), y entonces su texto secundario se aclara para no bajar de 4,5:1.
6. **Sin texto fantasma.** Con Zonas, Trazo o los ajustes abiertos, el contenido del Inicio (reloj, fecha, Ahora, reproductor, dock, píldora, índice) pasa a alfa 0 con `Standard`. El `drawBehind` del velo no se toca.
7. **Sin brillo radial** en Inicio ni en Zonas.
8. **Texto claro, salvo con la línea oscura.** Alisio no lo cambia solo, porque la pista describe el fondo entero y no la franja: lo elige el dueño con el color de la línea (§2.4). Entonces lo alto del Inicio va en oscuro y sin velo, y el pie sigue claro sobre el suyo.

Medido en el S26 con dos fondos claros y «Medio»: la hora y el día quedan entre 4,3:1 y 4,8:1, y la fecha y las notas, entre 3,7:1 y 4,6:1, además de la sombra. Con el suelo anterior (0,50 y 0,30) las notas bajaban a 2,5:1.

## 4. Reglas de composición

### 4.1 Cuándo hay contenedor

Casi nunca. Lo que antes era una caja es ahora:

| Antes | Ahora |
| --- | --- |
| Píldora de búsqueda | Texto suelto sobre el final del hilo |
| Placas de Ahora, Tu día y reproductor | Filas sueltas sobre el velo del pie |
| Islas de Zonas | Nombre de la zona, un trazo del hilo y sus apps |
| Tesela de opción con su anillo | Una palabra sobre el hilo (`WordChoices`, §4.5) |
| Bloque tonal de Ajustes | Filas sobre la página, con aire entre grupos |
| Hoja con esquinas y asa | El hilo de lado a lado, que cuelga en el centro (§4.6) |

Quedan con forma propia: botones y chips, el campo de una hoja, el lazo de deshacer, las teselas que son una imagen (icono, foto, portada, hueco de pila) y el relleno del destino de Enter.

Normas:

- Ningún contenedor dentro de otro.
- Un icono de app nunca va dentro de otra caja. Un vector de fila va suelto (`RowGlyph`): 24 dp, centrado en `IconSlot`, también en Ahora, Tu día y Hoy.
- Sin divisores: si hace falta separar, separa el hilo, que además dice algo (dónde empieza una zona o una sección).
- Lo que se desplaza se funde en los bordes (`FadingEdges.kt`); nunca se corta contra una cabecera o una barra.

### 4.2 Grupos

- Se separan con `GroupGap` y una `SectionLabel` con `semantics { heading() }`.
- La etiqueta solo existe si el grupo puede tener más de una fila. Un resultado único (cálculo, reloj, gasto, portapapeles) no lleva etiqueta.
- Como máximo tres etiquetas en una hoja.
- **En las páginas de ajustes** (`SettingsGroup`): cada grupo lleva título, también el primero de la página, salvo que sea de una sola fila; es de una sola cosa y no pasa de unas seis filas; lo más usado va arriba y lo avanzado al final. Entre grupos, `SettingsGroupGap`. Dentro de un grupo, el nombre de cada control va en `SubLabel`, no en `Note`.

### 4.3 Fila (`ItemRow`, la única)

- Ancho completo menos `Outset` por lado; relleno interior de 12 dp; alto mínimo `RowMinHeight`.
- **Inicio de la fila**, uno de: icono de app de 44 dp (`icon`), `Avatar` circular de 44 dp (`avatarName`, con foto si la hay), o vector (`leadingIcon`). Se borra `leading: String`.
- **Centro:** título en una línea; secundario opcional con `subtitleLines` (1 en la barra, 2 en hojas). En los interruptores de ajustes (`DependentSwitch` y filas con `checked`) el secundario no se corta nunca (`Int.MAX_VALUE`): es una sola frase de para qué, de 70 caracteres como mucho. Lo demás (privacidad, batería, cuándo trabaja) va en una `Note` bajo el ejemplo.
- **Final**, exactamente uno o ninguno: `checked: Boolean?` (interruptor), `selected: Boolean?` (`ic_check`), `enterTarget` (`ic_keyboard_return`), una acción de texto (`trailing`, solo para «Permitir» y lo que falta por elegir; «Cambiar» o «Abrir» van en `onClickLabel`, que la fila entera ya es el botón), o hasta dos `RoundIconButton`.
- `onLongClick` opcional con `combinedClickable` y `onLongClickLabel`.
- Los secundarios solo dicen un estado o un dato nuevo (dispositivo conectado, permiso que falta, aviso). Se borran los que repiten el título o lo que una vista previa ya enseña.

### 4.4 Botones y chips (`ui/components/Buttons.kt`)

- `PrimaryButton`: 56 dp, `PillShape`, relleno de acento, texto `Background`. Uno por pantalla como máximo. Admite icono inicial.
- `TonalButton`: 48 dp, `PillShape`, relleno `Fill`, icono y texto en `Text`.
- `TextAction`: 48 dp de toque, texto de acento; variante `secondary` en `TextSecondary` para lo destructivo.
- `RoundIconButton`: 48 dp, con `iconSize` (24 dp por defecto) y `container` opcional (`Fill`). Sustituye a `PlayerButton`, al botón de borrar del campo y al de abrir contacto.
- `Chip(icon?, selected: Boolean?)`: 40 dp visibles en 48 dp de toque. `selected = null` es una salida (acción); con valor es elección y lleva `selectable(role = RadioButton)`. Las acciones de una hoja nunca son chips: son filas.
- Varios chips van en `FlowRow`, nunca en una fila con desplazamiento que corte el último. Excepción: dentro de una placa de Ahora, una sola fila de 48 dp que no salta de línea y en la que cada chip encoge con puntos suspensivos (la placa no cambia de alto).
- **Acciones de Gemini sobre lo copiado** (`ClipTools`): siempre `Chip` con icono y verbo corto, el mismo en la barra, en la placa de Ahora y en el ejemplo de Ajustes: Resumir (`ic_summarize`), Corregir (`ic_spellcheck`), Traducir (`ic_translate`), Acortar (`ic_short_text`), Formal (`ic_work`), Describir (`ic_image_search`) y Sacar texto (`ic_document_scanner`). «Formal» es la única etiqueta que no es verbo: «Formalizar» dice otra cosa.

### 4.5 Opciones (`WordChoices`, y `PreviewChoice` solo para imágenes)

- `WordChoices` (`ui/components/WordChoices.kt`): los valores escritos en un renglón sobre el hilo, que se hunde bajo el elegido. Al elegir otro, el hundimiento viaja hasta él mientras una palabra mengua y la otra crece. Sin descripciones ni dibujos: el resultado se ve en la miniatura del Inicio de arriba.
- Las palabras se reparten de filo a filo; si no caben, la fila se desplaza con la elegida a la vista. La geometría es pura y tiene tests (`core/thread/WordRail.kt`).
- Una opción de letra se escribe con su propia letra. Un número suelto lleva `spoken` para TalkBack. Rol `RadioButton`.
- Los colores se eligen tocando el color: `AccentGrid`, 5 por fila, con el propio al final.
- `PreviewChoice` queda para elegir una imagen (el icono de una app o de una pila), donde la imagen es la opción.

### 4.6 Hoja inferior

- `AlisioSheet`: `ModalBottomSheet` en `Background`, sin esquinas. Su borde es el hilo de lado a lado (`AlisioTokens.Line`), que cuelga en el centro: ese seno es el asa. Al entrar, el hilo llega combado hacia arriba, como si tiraran de él, y cae a su sitio.
- Título en `headlineSmall` en el filo; `TitleGap` de 20 dp; contenido en filas.
- Las acciones de una hoja son filas (`ItemRow`); la fila entera es el botón y no repite el verbo escrito al final: lo dice TalkBack (`onClickLabel`).
- Nunca una hoja sobre otra: un segundo paso cambia el contenido de la misma hoja y añade `RoundIconButton(ic_arrow_back)` junto al título.
- **Barrera de scroll (`SheetScrollBarrier`):** el contenido desplazable nunca filtra `onPostScroll`/`onPostFling` al cierre de la hoja. En hojas con lista o campo solo cierran el asa, la cabecera, el velo o atrás (`HANDLE_AND_HEADER_ONLY`). En hojas cortas como el Interior principal (`CONTENT_FROM_TOP`), arrastrar hacia abajo desde el contenido solo cierra si el gesto empezó con la lista ya en el tope.
- Lo destructivo va lo último, con deshacer.

### 4.7 Selector de apps (`AppPicker`, único)

- Lista con `reverseLayout` y `PillTextField` abajo, pegado al teclado, como la barra.
- Modo simple (un toque elige y cierra) o múltiple (cada toque marca o desmarca; no cierra).
- Marca única: `ic_check` de acento. El grupo fijo opcional (`pinned`: crear/editar pila, quitar destino, rellenar, dejar vacío) se emite antes de la lista para quedar justo encima del campo en `reverseLayout`, al alcance del pulgar; al escribir se retira y el mejor resultado queda pegado al campo.
- El editor de pila (`StackEditor`) es único para dock y swipe-up: cabecera arrastrable, fila «Icono» (`ICON` con 4 teselas), destino al deslizar, lista reordenable (`MutableState` estable + auto-scroll con `dtSec` y `settleCrossings`), «Quitar esta pila» al final y pie fijo `TonalButton` «+ Añadir apps» (`ADD_APPS` con `AppPicker` múltiple). Una pila nueva en swipe-up se restaura si se cierra vacía.
- Lo usan: hueco del dock, pila, destino al deslizar, asistente, búsqueda web, apps con pausa e islas.

### 4.8 Deshacer (`UndoBar`, único)

- Lazo cerrado del hilo (`Background` opaco, texto `bodyLarge` y `TextAction` «Deshacer»): alineado con el eje del hilo (`ThreadEdge` 14 dp, `FooterBottom` 16 dp) y sus mismas esquinas Bézier cuadráticas (`ThreadCorner` 26 dp). En Inicio, Búsqueda, Zonas y Hoy se integra en el hilo compartido cediendo el tramo que ocupa para no duplicar trazo ni dejar rabillos; en Ajustes, pausa, aviso o durante transiciones se dibuja autónomo con la misma geometría.
- Se usa en: quitar pila, dejar vacío un hueco, descartar Ahora, quitar una app de la pausa, borrar isla y sustituir una app del dock.
- No hay confirmaciones de dos toques.
- También es el único aviso: la barra, el Inicio y Zonas no usan Toast. Sin nada que deshacer, `UndoState.inform` enseña el mismo lazo sin acción y dura 4 s (6 s con acción; los dos se alargan con la accesibilidad). Una app que no se abre o no se desinstala avisa con la acción «Ficha», que abre su ficha del sistema (también un acceso directo del gesto de un icono, con la ficha de su app, y la música que no arranca). Un fallo tras desbloquear con la huella sale en el mismo lazo sin «Ficha», porque esa petición solo sabe el nombre. Una nota guardada desde la barra avisa «Nota guardada · Deshacer». Copiar no avisa desde Android 13, que ya lo confirma el sistema. Única excepción: «No se ha podido abrir el editor de eventos…» sigue en Toast, porque tiene que verse encima del calendario que se acaba de abrir.

### 4.9 Iconos

- Vectores de Material Symbols Rounded de contorno (peso 400, grado 0, tamaño óptico 24, viewport 960) en `res/drawable`, 24 dp, con la geometría oficial de google/material-design-icons (Apache 2.0, `docs/licenses`). No se dibujan trazados a mano: un icono sin equivalente conserva su dibujo (`ic_dock`, `ic_dot`, `ic_kofi`). Pendientes de pasar a la geometría Rounded de viewport 960: `ic_auto_awesome` e `ic_push_pin` siguen con la exportación antigua de viewport 24 (`ic_push_pin`, además, con esquinas rectas); su comentario lo dice. Con `contentDescription` si no llevan texto al lado.
- La variante rellena solo marca un estado elegido; hoy no la usa ningún icono.
- Un icono por concepto. La estrella (`ic_auto_awesome`) solo marca lo que hace Gemini (o el asistente del teléfono); lo local lleva su propio vector: Ahora `ic_lightbulb`, rellenar el dock `ic_apps`, texto largo copiado `ic_article`. `ic_lock` es bloquear y el candado de las apps ocultas; Permisos lleva `ic_shield`. La noche es siempre `ic_weather_clear_night`.
- Hay que añadir: `ic_close`, `ic_search`, `ic_settings`, `ic_check`, `ic_drag_indicator`, `ic_keyboard_return`, `ic_calculate`, `ic_contacts`, `ic_auto_awesome`, `ic_stacks`, `ic_swap_horiz`, `ic_palette`, `ic_wallpaper`, `ic_open_in_new`, `ic_help`, `ic_visibility_off`, `ic_home`. Antes de crear uno, se busca el existente: ya están, entre otros, `ic_add`, `ic_remove`, `ic_edit`, `ic_arrow_back`, `ic_info`, `ic_person`, `ic_link`, `ic_receipt`, `ic_schedule`, `ic_pinch`, `ic_title`, `ic_zones`, `ic_play`, `ic_pause`, `ic_notifications`, `ic_lock`, `ic_bluetooth`, `ic_swipe_up` e `ic_swipe_down`.
- Ningún carácter hace de icono. La única excepción es el símbolo que el dueño escribe para una pila: es contenido suyo.

### 4.10 Ejemplo de una opción (`SettingsExample`, único)

Todo ejemplo de una opción de Ajustes tiene el mismo aspecto. Así no se confunde con un control ni con una opción apagada.

- `SettingsExample(description, content)` en `feature/settings/SettingsParts.kt`.
- Sin caja: cuelga de un tramo de hilo que lo separa de las opciones, con el margen de las filas.
- Dentro, arriba a la izquierda, la etiqueta «Ejemplo» en `labelMedium` `TextSecondary`; 12 dp arriba, 8 dp abajo.
- Las piezas reales a escala 1 y α 1: sin `enterTarget`, sin `selected`, sin otro `Fill` dentro (la tarjeta de Gemini con `framed = false`). Única excepción: el ejemplo de «Ordenar con Gemini» copia la hoja de revisión de Zonas, que es una lista de casillas, y enseña sus apps marcadas (`selected` con `multiple`) como llegan a ella.
- Sin toque ni ripple. TalkBack lee «Ejemplo: …» con `clearAndSetSemantics`.
- Va siempre bajo su interruptor, encendido o apagado, y no cambia al encender: el interruptor dice el estado.
- Cada función de ajustes es un bloque: interruptor, ejemplo y, si hace falta, una `Note`. Entre dos bloques, `GroupGap`.
- `PreviewChoice` no es un ejemplo: es un selector (§4.5) y sigue igual.

## 5. Prohibido

- Tarjetas dentro de tarjetas. Fondo más borde, o borde más sombra, para decir lo mismo.
- Bordes de contorno, sombras de elevación, divisores. El hilo no es ninguno de los tres: siempre dice algo (qué está elegido, dónde empieza una sección, por dónde se cierra).
- Caracteres como icono: «‹», «›», «✕», «+», «≡», «⋮», «•», flechas Unicode, emojis.
- Etiquetas en mayúsculas, versalitas o con interletrado.
- Acento como decoración. Degradados de color, brillos, desenfoque o vidrio. Excepciones (fase 7): la pista de `ColorSlider`, donde el degradado es lo que se elige, y la franja de 24 h del color del día, que es la vista previa de lo elegido. El anillo de progreso de la app que suena y el arco del temporizador en el dock son acento como señal viva (§2.5, uso 4).
- Color tomado del fondo de pantalla sin pasar por `wallpaperAccent`. Decisión del dueño (revisión E5b): el acento de serie es «Del fondo», un solo color (el primero de los principales del fondo con croma ≥ 0,08, hecho legible con `legibleAccent`), nunca la paleta entera de Material You; con un fondo gris se usa Turquesa. Un acento que el dueño ya guardó se respeta. El editor del acento propio sigue proponiendo los colores del fondo. Fondos animados. Iconos 3D.
- Filas «Sí/No» y cualquier estado escrito como texto al final de una fila.
- Textos que explican lo que ya se ve.
- Chips con desplazamiento horizontal para acciones.
- Dos formas de pintar lo mismo: antes de crear un componente se extiende el que hay.
- Alfas, márgenes, radios o tamaños de letra escritos en una pantalla.
- Texto de interfaz en Kotlin; un texto en un solo `strings.xml`; textos sin uso en cualquiera de los dos.
- Animaciones con rebote (salvo el movimiento «Expresivo» elegido por el dueño, §2.7), escalonadas o en bucle.
- Una tercera familia tipográfica.

## 6. Pantallas

En todas: no se pierde ninguna función ni ningún gesto de los que hay hoy.

### 6.1 Inicio

Arriba:

- Reloj en el filo, 40 dp bajo la barra de estado, `Clock`, con sombra. `maxLines = 1`; si no cabe (12 h o fuente grande), se reduce el tamaño. En el formato apilado (`ClockLayout.STACKED`), horas y minutos mantienen 100 % de opacidad sobre el fondo y se distinguen por contraste de peso tipográfico (`AlisioTokens.stackedWeights`).
- **Posición** (opción del dueño, `Prefs.clockAlign`): de serie, en el filo. Con «Centro», la hora, la fecha, la línea de piezas y las notas se centran en bloque. El margen izquierdo crece hasta igualar el derecho (`Edge` + el hueco del índice de Trazo), la hora pierde la corrección de tinta (`ClockText(inkToEdge = false)`), la fecha lleva 12 dp a los dos lados y la línea de piezas centra cada renglón, movida 2 dp para que la tinta quede en medio (cada pieza lleva 6 dp delante y 10 detrás).
- Fecha 4 dp debajo, `bodyLarge` Medium, `Text` opaco con sombra. **Formato** (opción del dueño, `Prefs.dateStyle`): «Larga» de serie («Lunes, 16 de noviembre»), «Corta» («Lun, 16 nov») u «Oculta». Oculta, la línea de piezas sube bajo la hora con 4 dp de aire.
- Los dos son botones (`role = Button`) con `onClickLabel` «Abrir el reloj» y «Abrir el calendario». Abren la app elegida en Ajustes → Inicio → Hora → Al tocar (`Prefs.clockApp`, `Prefs.calendarApp`) o, sin elegir o si ya no está, la del sistema. Si no hay nada que abrir, un aviso lo dice («No se ha podido abrir el reloj»), como en el resto del Inicio. La alarma y el evento de la línea de piezas usan las mismas apps cuando caen en el reloj o en el calendario. El panel **Hoy** se abre deslizando hacia la derecha en una zona libre del Inicio.
- Las teselas de posición y de formato dibujan la hora y la fecha de ahora; la miniatura de arriba enseña el resultado en su sitio.
- **Línea bajo la hora** (fase 7): con alguna pieza que decir, la fecha abre una línea de texto con las piezas detrás (`GlanceLine`, `feature/home/Glance.kt`), en `labelLarge` Medium sobre el fondo: más pequeña que la fecha y que las notas, para que se lea como un renglón de datos y no como un listado. Cada pieza: vector de `GlancePieceIconSize` (16 dp) en `Text`, `TightGap` (4 dp) y el texto; 16 dp entre piezas (6 dp delante y 10 dp detrás de cada una, para que su toque llegue a la mitad del hueco; la línea se adelanta 6 dp y la primera tinta cae en el filo); renglones de `InfoRow` (32 dp), como la fecha y las notas, más juntos que el toque mínimo por elección del dueño; hasta dos renglones, porque un tercero compite con la hora. Las notas siguen con `GlanceIconSize` (18 dp) porque van en `bodyLarge`: cada renglón lleva el icono de su letra. La seña acaba un `PlateGap` por encima del pie: las notas que no caben en ese alto pasan antes a «+N» (`notesThatFit`), así nunca quedan debajo de las placas; abiertas con «+N», vuelven a ser dos al salir del Inicio. La muestra de batería de Ajustes → Inicio usa las medidas de la pieza. Sin caja, sin acento. Una nota con fecha lleva detrás, pegado al texto, el vector de evento o de alarma (18 dp, en `Text`) en una zona táctil de 48 dp de ancho y alto de `InfoRow`; el texto se corta antes que el icono. Con «Con Gemini si no la entiende», una nota que el lector no saca pero parece llevar fecha lleva en ese hueco `ic_auto_awesome` («Entender con Gemini»); su toque abre una hoja pequeña con el texto de la nota de título: mientras piensa, la rueda de Gemini; con resultado, el icono de evento o alarma (24 dp), el título y cuándo, «Entendido por Gemini · revísalo» en `Note`, `PrimaryButton` «Crear evento» o «Poner alarma» y `TextAction` «Ahora no»; sin resultado, «Gemini no ha visto una fecha en esta nota»; si falla, el motivo y «Reintentar», como en la barra. La hora se escala con `AlisioTokens.clockScale` (tamaño elegido) y sigue el formato elegido.
- ~~**Resumen de avisos**~~ (quitado el 12 de diciembre, PLAN §11; se deja como registro). (G4n, `DigestLine` en `feature/home/Signature.kt`): con «Resumen de avisos» encendido y algo pendiente, un renglón tras las notas que cierra la seña. Sin caja ni acento, con la letra de las notas (`bodyLarge` Medium con sombra): `ic_notifications` de `GlanceIconSize` (18 dp) en `Text`, 6 dp y el texto, hasta 2 renglones con puntos suspensivos; alto mínimo de `InfoRow`, como las notas. Sin Nano dice quién y qué app, con la cuenta si pasa de uno, unidos por « · »: «Sam · Banco (2) · Gmail (3)», y «+N» tras cuatro; con un solo aviso, «Sam: ¿Quedamos esta noche?». Con «Resumir con Gemini», una o dos frases de Nano en el mismo renglón («Sam quiere quedar esta noche. 2 avisos del banco y 3 correos»), solo si resumen justo los avisos de ahora. Un toque baja las notificaciones (sin el gesto disponible, no se toca); mantener, o la acción de TalkBack, «Ocultar hasta que llegue algo nuevo» con `UndoBar` «Resumen oculto hasta que llegue algo nuevo · Deshacer». TalkBack lee «Pendiente: …». No repite la conversación de la placa de respuesta. La miniatura de Ajustes → Inicio lo pinta con una muestra de cada versión.
- **Dock** (fase 7): de 0 a 8 huecos; con 7 u 8 el icono encoge (`dockIconSize`) y, si el dueño no ha elegido, los nombres se ocultan.
- Índice de Trazo a la derecha, centrado a 24 dp del borde, `RailLetter` con sombra. Para TalkBack: nombre «Índice alfabético de apps» y acción «Abrir Zonas». El arrastre continuo y el panel fijado comparten un único árbol y la misma geometría `TraceGrid` (con `FooterReserve` reservado siempre abajo), de modo que soltar sin elegir app no desplaza la rejilla.
- **Escenas** (fase 7, `feature/home/Scenes.kt`): mientras manda una, su motivo es un icono arriba a la derecha, a la altura de la hora (`SceneBadge`: `RoundIconButton` de 48 dp con su vector de 20 dp en `Text` sobre un círculo con el relleno de la placa del Inicio), dentro del margen que deja libre el índice de Trazo. No ocupa renglón: con y sin escena, bajo la hora salen las mismas piezas (elección del dueño). TalkBack lee el motivo («En el coche»). Un toque abre una hoja con el porqué en `Note`, `PrimaryButton` «Salir hasta la próxima vez» (`UndoBar` «Fuera de «En el coche» hasta la próxima vez · Deshacer») y `TextAction` «Ajustes de escenas». Con Coche o Auriculares el reproductor va antes que Ahora (con Auriculares, Ahora puede proponer «Reanudar» con el nombre del dispositivo como motivo); con Coche el dock es el del coche: hasta cuatro iconos con el mismo `DockIcon`, sin hueco vacío ni pilas.

Abajo, de abajo arriba, con `PlateGap` entre piezas:

1. **Píldora:** placa `PillShape`, `heightIn(min = 56.dp)`, `Outset` a cada lado. `ic_search` de 20 dp en `TextSecondary` a 20 dp del borde de la placa, y el texto en `TextSecondary`.
2. **Dock:** seis huecos con `Arrangement.SpaceBetween` dentro del filo. Icono de 52 dp, `LocalIconShape`; `DockLabel` con sombra 6 dp debajo si `dockLabels`.
   - **Placa del dock** (opcional, `dockPlate`, apagada de serie): `DockRow(plate = true)` pone detrás la placa del Inicio (`LocalHomePlate`, con la opacidad de la barra) en `PillShape`, con `Outset` a cada lado como la píldora, sin borde ni sombra. Los iconos no se mueven de lado (el relleno de dentro descuenta el `Outset`), van centrados en alto con `TightGap` arriba y abajo, y los nombres pierden la sombra (§3, regla 4). Vale también para el dock del coche y la miniatura.
   - Punto de no leído y marca de deslizar: como hoy, en acento.
   - **Contador** (opcional, `unreadStyle` = Número; de serie, el punto): en lugar del punto, un círculo de acento de 18 dp de alto mínimo con el número en `labelSmall` y color `Background`, el mismo aro de 2 dp y «9+» por encima de nueve (`unreadBadgeText`). Cuenta notificaciones sin leer por paquete (`unreadByPackage`), no mensajes: un chat con cinco mensajes en una sola notificación da 1. Una pila suma sus apps (`unreadCountFor`). TalkBack lee «WhatsApp, 3 notificaciones sin leer».
   - **Hueco vacío:** placa `LocalIconShape` de 52 dp con `ic_add` de 24 dp en `TextSecondary`. Sin etiqueta. `contentDescription` «Hueco vacío del dock», `onClickLabel` «Elegir una app».
   - **Pila:** placa `LocalIconShape` de 52 dp con rejilla 2 × 2 de iconos de 20 dp y 4 dp de separación, o la primera app, o el símbolo del dueño. Sin borde.
   - **Mover un hueco** (fase 7): mantener vibra `dragStart` y el hueco sube a escala 1,04 con `Follow`; moverlo más de la holgura lo arrastra (sigue al dedo en X y sube como mucho 14 dp). Los demás se apartan un puesto con `Follow` y `step` al cambiar de destino; soltar en otro sitio vibra `done`, el hueco se asienta y sale `UndoBar` «WhatsApp, movida a la posición 3 · Deshacer» («Hueco vacío, movido a la posición 3» en un hueco vacío). Soltar sin mover abre la hoja de siempre (el Interior o la del hueco): sale al levantar el dedo, no al vencer el plazo. Vale para apps, pilas y huecos vacíos; no en el dock del coche. Si el hueco no se puede despegar (un solo hueco, la barra abierta, un soltar aún sin guardar), mantener vibra `hold` y soltar abre la hoja. TalkBack: acciones «Mover a la izquierda» y «Mover a la derecha» (no en los extremos). En Ajustes → Dock, el grupo «Orden» lo explica con una `Note`.
3. **Reproductor** (si suena algo y está encendido): placa `PillShape`, `heightIn(min = 64.dp)`, `Outset`. Carátula de 44 dp `LocalIconShape`, título `titleMedium`, app en `bodyMedium`, y dos `RoundIconButton` (pausa o reproducir, y siguiente; `iconSize` 26 dp). Tocar la placa abre la app. Deslizarla en horizontal la desliza hasta el borde con `Exit`, la oculta (y pausa lo que suena) y anima su alto (`expandVertically`/`shrinkVertically`) hasta que algo vuelva a sonar, con `UndoBar` «En pausa y oculto · Deshacer» («Reproductor oculto» si no sonaba): deshacer lo devuelve y reanuda la misma sesión; acción de TalkBack «Pausar y ocultar reproductor». Mientras Ahora enseña «Reanudar <app>» (o la sugerencia de los auriculares con la app de música), la pieza «Música» bajo la hora calla. El alto real se mide y se pasa al índice de Trazo.
4. **Ahora** (si hay sugerencia): placa `CardShape`, `heightIn(min = 68.dp)`, `Outset`, relleno 12 dp. Icono de la app de 44 dp sin tesela, nombre en `titleMedium`, motivo en `bodyMedium`, `RoundIconButton(ic_close)`. Sin la etiqueta «Ahora»: va en el `contentDescription` del conjunto. Lo que no es una app («Comer cerca», «Gasolinera cerca») lleva el icono de la app de mapas o, sin ella, `VectorTileIcon(ic_place)`; su motivo es el sitio y la distancia («La Tasca, a 250 m») o «Buscar en el mapa». «Devolver la llamada a …» lleva el `Avatar` de la persona (foto o iniciales) en el sitio del icono. Al descartar: `UndoBar` «Oculta 6 h · Deshacer»; al tercer descarte, «No volverá a sugerirse · Deshacer». Al volver al Inicio la placa espera en su sitio con alfa 0 (sus botones no atienden; los gestos del Inicio sí pasan) hasta el cálculo nuevo y entra con `Standard`, solo alfa; si ya no hay sugerencia, se quita.
   - **Respuesta rápida** (G4j, `MessageCard`): en el mismo sitio y con la misma placa (`NowPlate` con su ranura `below`), por delante de la sugerencia y por detrás de En curso. Arriba, la foto del remitente (o el icono de la app, o sus iniciales), quién escribe en `titleMedium` y «App · mensaje» en una línea; `RoundIconButton(ic_close)` «Ocultar este mensaje» (`UndoBar` «Mensaje oculto · Deshacer»; vuelve si llega otro más nuevo de la misma conversación). En la hoja del porqué, «No ofrecer respuestas de WhatsApp» lleva la app a «Apps que Gemini no lee» de Ajustes → Gemini (`UndoBar` «WhatsApp ya no recibe respuestas rápidas · Deshacer»). Debajo, dentro de la placa y fuera de su toque, una sola fila de 48 dp con hasta 3 `Chip` (8 dp entre ellos): no se desplaza ni salta de línea; cada chip encoge con puntos suspensivos y TalkBack lee «Responder a Sam: Vale». La placa mide unos 56 dp más que la de Ahora y sube el pie, y con él el final del índice de Trazo, mientras haya mensaje; su alto no cambia mientras dura. Un chip pone `UndoBar` «Enviando a Sam: «Vale» · Deshacer» 4 s (más con TalkBack) y quita la placa; al vencer, se envía, también si se ha salido del Inicio. Si no sale: «No se ha podido enviar · Abrir».
     - **Con Gemini** (G4k): si la app y Android no dan respuestas y «Sugerir con Gemini» está encendido con el modelo listo, la misma fila lleva un solo `Chip` con `ic_auto_awesome`: «Sugerir respuestas»; al tocarlo, el mismo chip a α 1 con una rueda de 16 dp en lugar del icono y sin toque, y luego sus 2 o 3 respuestas en los mismos chips de siempre, la primera con `ic_auto_awesome` (TalkBack: «Respuesta sugerida por Gemini»). Si no da ninguna que valga, sin chip: «Gemini no ha dado respuestas» en `bodyMedium` `TextSecondary` en la misma fila; con la cuota agotada, igual con «Gemini, en pausa hasta las 14:30»; con otro fallo, «Reintentar». Nunca un chip a α 0,38: parecería desactivado. La fila mide lo mismo en todos los casos, así que el pie y Trazo no saltan al llegar las respuestas; TalkBack lee el cambio sin mover el foco. Sin el modelo o sin la opción, la placa no sale (sería una copia del aviso).
5. **Una sola placa en el sitio de Ahora** (N17, `focusSlot` en `core/now/NowFocus.kt`): En curso, Respuesta rápida, Ruta, Lo copiado, Tu día y la sugerencia comparten el hueco 4 y nunca se apilan. Manda la primera que tenga algo, en ese orden; con la escena Coche no salen Lo copiado ni Tu día. Todas usan `NowPlate` (mismo material, alto mínimo de 68 dp, icono de 44 dp, `titleMedium` y motivo `bodyMedium`, `RoundIconButton(ic_close)`), y mantener cualquiera de ellas (o la acción de TalkBack «Por qué sale») abre la hoja del porqué. Toda X y toda acción de esa hoja dan su `UndoBar`. En curso y la Respuesta rápida llegan por un aviso, no al volver: entran con `Standard`, solo alfa, sin animar el alto. Al irse o cambiar de placa se desvanece una instantánea congelada con `Exit` y toques y TalkBack bloqueados (`Modifier.blockInput()`), sin animar el alto: evita cortes bruscos sin arriesgar toques sobre datos caducados. Solo el reproductor anima su alto. Con Coche o Auriculares (el reproductor encima de Ahora) el sitio guarda el mayor alto que ha tenido mientras el Inicio está a la vista y lo suelta al salir: una placa que se va no baja el reproductor bajo el pulgar.
   - **En curso** (`LiveCard`): el icono de la app (o `ic_schedule`), el título del aviso y «En curso · Maps · quedan 12 min». Solo de apps con icono en la lista de apps, nunca de System UI. La X «Ocultar lo que está en curso» (`UndoBar` «Oculto mientras dure · Deshacer») lo quita hasta que su aviso acaba; si hay otra cosa en curso, sale esa. En la hoja del porqué, «No enseñar lo que está en curso de esta app» (`UndoBar` «Maps ya no sale en En curso · Deshacer»); se devuelve en Ajustes → Inicio → «Apps sin En curso».
   - **Ruta** (`RouteCard`, `feature/home/NowFocusCards.kt`): `VectorTileIcon(ic_car)`, «Dentista a las 10:30» y «Abrir ruta · Calle Mayor 3». Tocarla abre la ruta en el mapa; la X «Ocultar la ruta» (`UndoBar` «Ruta oculta · Deshacer»). Espera invisible con Ahora (`NowFade`).
   - **Lo copiado** (`ClipCard`): `ic_place` con «Ir a Gran Vía 28» y «Lo has copiado · Abrir en el mapa», o `ic_event` con «Crear evento: Cena con Ana» y «sáb 19 dic · 21:00 · Lo has copiado». Tocarla abre el mapa o el editor del calendario; la X «Ocultar lo copiado».
     - **Con Gemini** («Lo copiado en el Inicio», `nowClipTools`, en Ajustes → Gemini → Con lo copiado): una frase o un texto largo copiados hace 10 minutos o menos dan `VectorTileIcon(ic_content_copy)`, «Copiado: «q tal mñn voy a las…»» (40 caracteres, un renglón) y «Gemini te ayuda en el teléfono»; una imagen copiada, `ic_image`, «Imagen copiada» y «Gemini la mira en el teléfono, solo al tocar» (solo se mira la descripción del portapapeles: no se lee la imagen). Debajo, dentro de la placa y fuera de su toque, una sola fila de 48 dp con hasta tres chips con icono (§4.4): frase → Corregir, Traducir, Acortar; texto largo → Resumir, Traducir, Acortar; imagen → Describir, Sacar texto. Un chip abre la barra con la fila de lo copiado y lanza esa acción (el resultado sale en la tarjeta de Gemini de la barra, con «Copiar»); la placa sin chip abre la barra sin lanzar nada. La X «Ocultar lo copiado» con `UndoBar` «Lo copiado, oculto · Deshacer». Nunca sale con un enlace, un teléfono, un código de un solo uso, una cadena de cifras y letras o un contenido marcado como sensible (`EXTRA_IS_SENSITIVE`). Una dirección o una fecha («Ir a…», «Crear evento») ganan a esta placa. Se lee solo con el foco del Inicio, entra solo al volver (`NowFade`) y caduca a los 30 minutos, comprobado solo al volver: nunca aparece ni se va bajo el pulgar.
   - **Tu día de la tarde y de la noche** (`DayLaterCard`): por la tarde, `ic_event`, «Gimnasio a las 19:00» y «En 20 min · 1 más hoy» (o «Lo que queda hoy»); desde las 20:00, `ic_alarm`, «Mañana, alarma a las 7:20» y «Primero: Dentista a las 10:00 · 1 más» (sin alarma, «Mañana: Dentista a las 10:00» y «2 eventos mañana»). La X oculta hasta la noche o hasta mañana. Tocarla abre el calendario.
   - ~~**Lo pendiente en una placa**~~ (quitada con el resumen de avisos): con su opción, la Respuesta rápida lleva bajo los chips un renglón `bodyMedium` en `secondary`, «También: Banco (2) · Gmail (3)», sin toque propio (TalkBack: «También pendiente: …»); el renglón del resumen bajo la hora calla mientras tanto.
   - **Hoja del porqué** (`NowWhySheet`): `AlisioSheet` sin expandir con el título de la placa, el motivo de la regla en `Note` y, con «Por qué, con Gemini», un renglón de 48 dp con `ic_auto_awesome` de 24 dp y la frase de Nano en `bodyLarge` («Gemini lo está pensando…» en `TextSecondary` mientras tanto; región viva para TalkBack). Debajo, «Olvidar esta costumbre» solo en lo aprendido y «Ocultarla por ahora», que hace lo mismo que la X.
6. **Tu día** (G4l, `DayBriefCard` en `feature/home/DayBrief.kt`; decisión D3 del dueño): desde N17 ocupa el sitio de Ahora cuando le toca (ver el punto 5), ya no una segunda placa encima del pie; solo con «Tu día» encendido, la primera vuelta del día desde las 6:00 y hasta mediodía (o dos horas, si se creó más tarde). Mismo material, ancho y alto mínimo que Ahora: `CardShape`, `heightIn(min = 68.dp)`, `Outset`, relleno 12 dp. `VectorTileIcon` de 44 dp con el vector del tiempo de hoy (o `ic_event` sin él), la frase en `bodyLarge` `Text` hasta 3 renglones y `RoundIconButton(ic_close)` «Ocultar hasta mañana» (`UndoBar` «Tu día oculto hasta mañana · Deshacer»). La frase es una plantilla de partes unidas por « · »: «2 eventos; el primero, Dentista a las 10:00 · Nubes y claros, 8–16° · Alarma mañana 7:00»; con uno solo, «Dentista a las 10:00»; los de todo el día, «Cumpleaños de Ana todo el día»; con el calendario vacío y algo más que contar, «Nada en el calendario»; sin nada que contar no hay placa. Con «Frase de Gemini» (G4m), la plantilla deja paso a una frase de Nano con el mismo material, icono y tope de 3 renglones («Dentista a las 10:00 y cena con Laura a las 18:30; lluvia, entre 8 y 14 grados»); sale desde la vuelta siguiente a pedirla, nunca cambia a la vista, y si no casa con los hechos sigue la plantilla. Tocarla abre el calendario, como la fecha. TalkBack lee «Tu día: …». Espera invisible con Ahora (la misma alfa 0 y la misma entrada) y solo cambia al volver o con un toque: nunca se quita sola con el Inicio a la vista, así que el pie y Trazo se mueven una sola vez. La miniatura de Ajustes → Inicio la pinta con datos de muestra.

Píldora, reproductor, Ahora y Tu día tienen el mismo ancho y el mismo material.

Gestos, sin cambio: deslizar arriba o tocar la píldora abre la barra; pellizcar abre Zonas; dos toques bloquea; deslizar abajo baja las notificaciones; mantener una zona vacía abre los ajustes; mantener un hueco abre su hoja o su Interior; deslizar arriba sobre un icono abre su destino.

Gestos asignables (decisión del dueño, diciembre de 2026): dos toques, deslizar abajo, mantener una zona vacía y pellizcar pueden hacer otra cosa: nada, bloquear, bajar las notificaciones, abrir la barra, Zonas, los ajustes de Alisio o una app (no oculta). De serie hacen lo de arriba. Deslizar arriba no se asigna: siempre abre la barra, que es la salida de todo. El árbitro no cambia de reglas; solo escucha los gestos cuya acción puede hacer algo ahora (sin acción, o con bloquear o notificaciones sin el servicio, o con una app que ya no está, el gesto ni se escucha). La respuesta visual sigue al gesto: la hora baja 12 dp al deslizar abajo y mantener o pellizcar atenúan el Inicio, sea cual sea la acción; la persiana propia solo asoma si deslizar abajo baja las notificaciones.

**Trazo abierto (doble modo, Instrumento II):** contenido del Inicio oculto, `Scrim` (α 0,92), rejilla de apps con `DockLabel` (`traceColumns`: 1 hasta tres apps, 2 hasta ocho y 3 después) y franja acotada al alcance del pulgar (`TraceBand`). En modo continuo, la celda bajo el dedo lleva `selectedTile`, la cabecera muestra el icono y el nombre grande de la app elegida sin oclusión (y un anillo de progreso `ProgressOutline` tras 150 ms al mantener) y si no caben todas las apps se indica «+N más». Tocar una letra y soltar (o tirón rápido desde el borde en Inicio) deja el **panel fijado**: rejilla desplazable sin recorte, tocable, índice que cambia de letra y cierre con atrás o tocando fuera. `fingerY` vive en un `MutableFloatState` leído al dibujar.

**Pila abierta:** hoja con el icono, el nombre en `headlineSmall` y botón de editar en la cabecera arrastrable, rejilla de 4 columnas con `DockIcon` (muestra puntos o contadores de avisos igual que el dock). Mantener una app abre su Interior.

### 6.2 Hoja de un hueco del dock y de una pila

**Hueco vacío o con app** (`AppPicker` en modo simple):

- Título «Hueco del dock».
- Grupo fijo: fila `ic_stacks` «Crear una pila». Si todos los huecos están vacíos, fila `ic_apps` «Rellenar con las más usadas».
- Etiqueta «Apps» y la lista; la app actual lleva `ic_check`.
- Si el hueco tenía app: fila `ic_remove` «Dejar vacío» al final, en `TextSecondary`, con `UndoBar`.
- Campo de búsqueda abajo.

**Pila:**

- **Nombre:** es el título. `BasicTextField` con estilo `headlineSmall`, sin píldora, con `ic_edit` de 18 dp en `TextSecondary` a la derecha.
- **Icono:** tres `PreviewChoice` de peso igual: Carpeta, Primera app y Símbolo. Al elegir Símbolo, el carácter se escribe dentro de su tesela.
- **«En esta pila»:** filas con icono, nombre, `RoundIconButton(ic_remove)` «Quitar de la pila» y asa `ic_drag_indicator`. Acciones de TalkBack «Subir» y «Bajar», como hoy. Mantener una fila abre su Interior.
- **«Añadir»:** solo las apps que no están en la pila, cada una con `ic_add` al final. Un toque la añade.
- **Campo «Buscar apps»** abajo, pegado al teclado; filtra «Añadir».
- **«Quitar esta pila»:** `TextAction` secundario al final de la lista, con `UndoBar`.

«Convertir en pila» desde una app deja esa app como primera de la pila nueva.

### 6.3 Barra de búsqueda

- Fondo `Background` opaco (de serie). Sin el reloj atenuado.
  - **Velo (decisión del dueño, `searchVeil`, apagado de serie):** el fondo pasa a `SearchVeil`, el `Background` del tono elegido (Grafito o Negro, con su tinte) a α 0,88, y deja entrever el fondo de pantalla; el Inicio ya se ha desvanecido debajo. El alfa es el mínimo, con margen, con el que `TextSecondary` pasa de 4,5:1 y `Text` de 7:1 sobre un fondo de pantalla blanco con cualquier tono y tinte (`SurfacesTest`): la barra no puede leer el fondo real, así que vale para el peor caso. `ZonesVeil` (0,70) no basta, porque en Zonas el texto va en placas. En Ajustes → Búsqueda, «Fondo de la barra» enseña dos teselas con la barra vacía a escala sobre franjas con los colores del fondo de pantalla: «Opaco» las tapa y «Velo» las deja entrever.
- **Campo** abajo: `PillTextField`, relleno `Fill`, `heightIn(min = 56.dp)`, `Outset`. Sin borde, también al escribir. Con texto, `RoundIconButton(ic_close)` «Borrar».
- **Salidas**, 8 dp sobre el campo, fuera de la lista y ocultas mientras hay una tarjeta de persona abierta: una sola fila compacta de botones circulares de icono (40 dp en toque de 48 dp), agrupados en IA (asistente principal con `AccentSoft` y alternativa) y buscadores (Web, Maps y Play Store) con 12 dp extra de separación entre ambos grupos (20 dp totales). Cada botón usa el icono real de su app o su vector de respaldo y mantiene `contentDescription` completa para TalkBack. Zonas y Ajustes siguen en `emptyActions` dentro del campo vacío.
  - Cuándo salen lo elige el dueño (`searchOutputs`): al escribir (de serie), siempre o solo sin resultados. Con el campo vacío y la opción de serie no hay fila de salidas y las favoritas bajan a su sitio.
  - Ninguna repite la fila de respaldo (`visibleOutputs`, `core/search`): con «Preguntar a Claude» en la lista no sale el icono de Claude; sin asistente, con «Buscar en la web» no sale Web. Si un extra se queda Enter no hay fila de respaldo y el icono vuelve.
  - Con algo escrito, TalkBack lee cada botón con su destino y lo escrito («Buscar en la web: «hola»», «Buscar en Maps: «hola»»).
- **Fila de respaldo** («Preguntar a Claude: «…»»): el título admite dos líneas, para que lo escrito no se corte con la letra grande.
- **Enter accesible:** la fila de Enter dice «Intro hace esto» como estado (el verbo lo dice la fila: abre, copia, añade o pregunta), y el campo lleva la acción de TalkBack «Hacer lo de Intro», que hace lo mismo que Enter.
- **Cerrar deslizando hacia abajo** sigue al dedo como atrás (§2.7): la barra baja hasta 12 dp y llega a α 0,6 en el umbral (64 dp), vibra con `threshold` al cruzarlo y al deshacerlo, se cierra al soltar pasado el umbral y, si no, vuelve con `Follow`.
- **Lista** con `reverseLayout`, 8 dp sobre las salidas, con `contentPadding` superior igual a la barra de estado más 16 dp. El mejor resultado es la fila más baja y lleva `enterTarget`. Solo una fila lo lleva.
  - Cada tecla busca fuera del hilo principal; mientras llega el resultado se sigue viendo el anterior, sin lista vacía. Enter no espera: si el resultado aún no es el de lo escrito, busca en el acto.
  - Con `searchHideKeyboardOnScroll` (apagado de serie), desplazar la lista 32 dp hacia los resultados de arriba esconde el teclado; tocar el campo lo vuelve a sacar. Si la lista no se desplaza (pocos resultados), el mismo gesto sigue siendo el de cerrar y el teclado no se mueve. En Ajustes → Búsqueda, «Teclado al desplazar» enseña dos teselas: «Se queda» (pocas filas sobre el teclado) y «Se esconde» (el doble de filas, sin teclado).
- **Ajustes del sistema:** además de los de siempre, Luz nocturna, Fondo de pantalla, Notificaciones, Uso de la batería, Zona Wi‑Fi y compartir conexión, Enviar pantalla y Cuentas. Cada uno con sinónimos en español e inglés y, si la acción no es pública o One UI puede no atenderla, una acción de respaldo con la pantalla que lo contiene (`SystemSetting.fallback`).
- **Etiquetas** solo en Personas, Apps, Acciones de apps, Ajustes y Recientes.
- **Barra vacía a tu manera:** con el campo vacío salen Recientes (apps) y Personas recientes; el dueño elige apps y personas (de serie), solo personas o nada (`searchRecents`), y si Recientes se salta las apps del dock (`recentsSkipDock`, apagado): su sitio lo ocupan las siguientes. Con `searchKeyboardOnOpen` apagado la barra abre sin foco ni teclado y la lista baja hasta el campo; tocarlo saca el teclado. Las caras favoritas miden 72 dp de ancho con su nombre (antes 52, el del dock), para que «Samuel» o un nombre con emoji no se corten; las cinco caben en 384 dp. En Ajustes → Búsqueda, «Con la barra vacía» enseña tres teselas con la barra a escala (círculos para personas, cuadrados para apps) y «Teclado al abrir», dos teselas con el teclado en miniatura o sin él.
- **Evento y alarma con nombre:** una fila sin etiqueta (`AgendaRow`, `ItemRow`). El evento lleva `ic_event`, «Crear evento: Dentista» y en el subtítulo el día y la hora («Mañana, mié 9 dic · 9:00»; «· todo el día» sin hora; «· Ya ha pasado» si ya empezó). La alarma lleva `ic_alarm`, «Alarma 7:30 · Gimnasio» y «Suena mañana a las 7:30»; sin etiqueta («alarma mañana 7:30»), «Poner una alarma a las 7:30». La hora sigue el formato del sistema (12 o 24 h). Un evento débil (la hora es un número suelto) con resultados no lleva `enterTarget`: sale justo detrás de la primera sección.
- **Entender con Gemini** (G4d): si lo escrito parece una alarma, un evento o un recordatorio que la agenda no lee, se ofrece «Entender con Gemini». **Una sola pieza de ofertas de Gemini** (`GeminiOffers`, clave `gemini-offers`), sin `enterTarget` y en el sitio de siempre (sin resultados, detrás de lo ya pedido; con resultados, arriba del todo): con una sola oferta, su fila de siempre (`GeminiUnderstandRow`, `GeminiFindAppsRow` o `GeminiOfferRow`, con `ic_auto_awesome`, el icono de Gemini y su subtítulo); con dos o tres, el icono `ic_auto_awesome` en acento con «Gemini Nano, en el teléfono, puede…» en secundario y un `FlowRow` de `Chip` «Entender», «Buscar apps» y «Responder», cada uno con la acción entera para TalkBack. «Buscar apps» no se ofrece si lo escrito parece una orden. Lo ya pedido deja de ofrecerse. La fila «Entender con Gemini» dice a TalkBack «Entender» al tocar. Un toque la cambia por la tarjeta de Gemini mientras piensa y luego por la misma `AgendaRow` de arriba, sin `enterTarget`, con «Entendido por Gemini · revísalo» debajo (`Note`). Sin acción, la tarjeta dice «Gemini no ve aquí ninguna acción» con el chip «Responder aquí con Gemini»; si falla, el motivo y «Reintentar», como una respuesta. La alarma entendida abre la pantalla del reloj antes de guardarse. Llamar, escribir y abrir (G4f) también salen como filas de siempre, sin `enterTarget` y con la misma `Note` debajo: una `ItemRow` por persona con su foto o sus iniciales («Llamar a Laura», «Llamar a Laura por WhatsApp» solo si lo escrito nombra WhatsApp (sin teléfono y sin nombrarlo, «WhatsApp a Laura», que abre el chat y no llama), «SMS a Laura», «WhatsApp a Laura» y el texto entre comillas de subtítulo, en dos líneas; si WhatsApp abre el chat sin el texto, el subtítulo lo dice) o una por app con su icono («Abrir Spotify»). Con un nombre ambiguo salen todas las que encajan, hasta cuatro. Sin Contactos, una fila con `ic_contacts` «Concede Contactos para llamar o escribir desde aquí». Sin nadie o nada con ese nombre, la tarjeta dice «No encuentro a «…» en tus contactos» o «No encuentro la app «…»» con el chip de responder. En Ajustes → Gemini → «En la barra de búsqueda», «Entender órdenes» cuelga del general y enseña debajo, en su `SettingsExample`, la oferta y una orden de ejemplo («Crear evento: Llamar a mamá», el viernes a las 19:00). Con «Buscar antes en internet» encendido, la fila «Responder aquí con Gemini» dice «Gemini Nano · antes mira noticias y Wikipedia» en lugar de «en el teléfono»; en la pieza de varios chips, solo el chip «Responder» lo dice a TalkBack.
- **Buscar apps que sirvan** (N8): sin resultados y con dos palabras o más, se ofrece «Buscar apps que sirvan» (`GeminiFindAppsRow`, `ic_auto_awesome` y el icono de Gemini, «Gemini Nano elige entre tus apps. En el teléfono.»; con otras ofertas, el chip «Buscar apps» de la pieza única), sin `enterTarget`. Un toque la cambia por la tarjeta de Gemini mientras piensa y luego por la sección «Apps que sirven»: de una a cinco `ItemRow` de app de siempre (abrir y menú al mantener), sin `enterTarget`, con «Según Gemini» en `Note` debajo. Sin ninguna, la tarjeta dice «Ninguna de tus apps parece servir»; si falla, el motivo y «Reintentar». En Ajustes → Gemini → «En la barra de búsqueda», «Buscar apps por lo que hacen» cuelga del general y enseña la oferta y la sección con tres apps del teléfono.
- **Acciones sobre lo copiado** (G4g; antes «Arreglar lo copiado»): con la opción y el modelo listo, la fila de un texto largo lleva debajo, en la misma pieza de la lista, `ClipTools`: `Chip` con icono y verbo (§4.4) «Resumir», «Corregir», «Traducir», «Acortar» y «Formal» en un `FlowRow` (pasa a otra línea; nunca se desplaza), con 12 dp a los lados como el contenido de la fila; cada uno en un toque. Cada chip dice a TalkBack la acción entera («Corregir lo copiado con Gemini»). Resumir deja de ser el botón redondo de la fila (lo sigue siendo con la opción apagada). Por encima de 1.500 caracteres solo queda «Resumir»: ni chips apagados ni nota. Una frase corta copiada (tres palabras o más, sin códigos) sale solo con la opción y solo si se copió hace 10 minutos o menos (`ClipDescription.getTimestamp`): `ic_text_fields`, «Lo copiado» y la frase de subtítulo, sin `enterTarget` y sin toque propio; sus chips son «Corregir», «Traducir», «Acortar» y «Formal», todos a la vista. El resultado sale encima en la tarjeta de Gemini (`GeminiRewriteCard`): título «Corregido», «Versión formal», «Versión más corta» o «Traducido · español ↔ inglés»; el texto en `bodyLarge`, si falta una cifra, un enlace o un correo «Revísalo: …» en `bodySmall` secundario, y el chip «Copiar». Sin cambios, «Gemini lo deja igual: no hay nada que cambiar.» sin chip; con una salida que no vale, el aviso y «Reintentar». «Copiar» cierra la barra y saca la `UndoBar` «Texto nuevo copiado · Deshacer», que vuelve a copiar lo de antes; sin Toast. En Ajustes → Gemini → «Con lo copiado», «Acciones sobre lo copiado» (`ic_text_fields`) cuelga del general y enseña en su `SettingsExample` la fila de una frase con sus chips; debajo, la sub-etiqueta «Traducir a» con teselas (Automático y español, inglés, francés, alemán, italiano y portugués menos el del sistema). Automático enseña los dos sentidos en dos renglones («Hello → Hola» y «Hola → Hello»), porque traduce al idioma del sistema o desde él; cada idioma fijo enseña un renglón «→ Hola» en el idioma al que llega.
- **Imagen copiada** (G4o): con «Imágenes copiadas», el modelo listo y una imagen en el portapapeles (sin texto copiado), la barra vacía enseña `ClipImageRow`: `ItemRow` con `ic_image`, «Imagen copiada» y «Gemini la mira en el teléfono, solo al tocar» (dos líneas), sin `enterTarget` y **sin miniatura** (pintarla obligaría a leer la imagen al abrir y Android avisaría); debajo, en la misma pieza, los `Chip` con icono «Describir» y «Sacar texto» (§4.4) con 12 dp a los lados, como `ClipTools`. El toque en la fila también describe; el chip lo deja a la vista. El resultado sale encima en la tarjeta de Gemini (`GeminiImageCard`): título «La imagen copiada» o «Texto de la imagen»; el texto en `bodyLarge`, al sacar el texto «Revísalo: Gemini puede leer mal una cifra.» en `bodySmall` secundario, y el chip «Copiar»; sin texto, «Gemini no ve texto en la imagen.» sin chip. Entre la tarjeta y la fila, con texto sacado, la sección «En la imagen» (`SectionLabel`) con hasta seis filas de lo copiado de siempre (llamar, escribir, abrir, envío, mapa; mismo icono y título que la fila del portapapeles), sin `enterTarget`, cada una con un `RoundIconButton` `ic_content_copy` «Copiar …». «Copiar» cierra la barra con la `UndoBar` «Texto nuevo copiado · Deshacer», que devuelve la imagen; si Android no deja, un aviso «No se ha podido devolver la imagen». Si el Nano del teléfono no acepta imágenes (AICore dice «no está» con el modelo listo, o ML Kit rechaza la imagen), la tarjeta lo dice sin «Reintentar» y la fila deja de salir hasta reiniciar Alisio; un fallo pasajero, como salir de Alisio a mitad, no la apaga. En Ajustes → Gemini → «Con lo copiado», «Imágenes copiadas» (`ic_image`, apagada) cuelga del general y del portapapeles (sin este, una fila «Necesita «Portapapeles», en Búsqueda» con «Abrir») y enseña en su `SettingsExample` la tarjeta de un recibo, una fila «Llamar al 600 123 456» y la fila de la imagen.
- **Cálculo:** una fila sin etiqueta con `ic_calculate`, la expresión en secundario y el resultado en `Numeral`, con el decimal y los miles del idioma («1,000,000» en inglés, «1.000.000» en español). Enter copia, como hoy, sin miles.
- **Respuestas al momento:** la misma fila que el cálculo (`AnswerRow`: cifra en `Numeral`, secundario, ↵ y Enter copia sin miles). Unidades («6,21 mi») con `ic_swap_horiz` y lo escrito debajo; porcentaje con `ic_calculate`; días hasta una fecha con `ic_event`, «12 días», «Hoy» o «Hace 3 días» y la fecha larga debajo; hora en otra ciudad con `ic_schedule`, la hora en el formato del sistema y «Hora en Tokio · mié 9 dic». Divisas con `ic_swap_horiz`, «46,10 EUR» (sin céntimos en JPY, KRW y CLP) y siempre el tipo y su fecha: «1 USD = 0,9513 EUR · cambio del BCE del 7 dic».
- **Música por búsqueda** («pon godsmack», `MusicSearchRow`): una fila sin etiqueta con el icono de la app de música por defecto, «Poner «godsmack» en YT Music» (dos líneas) y «Lo busca en la app y lo pone» debajo. A la derecha, un botón de 48 dp por destino instalado (YT Music, Spotify, YouTube) con su icono de app a 28 dp, como el de WhatsApp de las personas; cada uno abre la búsqueda en esa app. Con prefijo lleva `enterTarget`, salvo que el mejor resultado se llame igual que lo escrito («play store»): entonces sale detrás de la primera sección. Sin prefijo y sin ningún resultado, la misma fila sale como oferta encima del respaldo, sin `enterTarget`.
- **Letras coincidentes:** en acento solo los tramos seguidos y las letras sueltas que abren palabra (`highlightRuns`): «ytm» pinta la Y y la M de YouTube Music, no la t de en medio.
- **Reloj, gasto, portapapeles, preguntar al asistente:** una fila sin etiqueta con su vector (`ic_schedule`, `ic_receipt`, `ic_link`, icono de la app del asistente).
- **Portapapeles con la barra vacía:** Enter sigue abriendo el enlace; el título dice el dominio («Abrir example.org»). Un correo sale como «Escribir a …» (`ic_mail`), un envío como «Seguir el envío · UPS» con «Código …» debajo (`ic_package`) y un teléfono como «Llamar al …» con el botón de WhatsApp (`ChannelButton`) a la derecha si se sabe el prefijo del país. Un texto largo sale como «Preguntar a Claude por lo copiado» con el icono del asistente y «N palabras, solo se envía si tocas»; no lleva `enterTarget`, y Enter con la barra vacía da la vibración de límite. En Ajustes → Búsqueda, bajo el interruptor, un `SettingsExample` con tres filas a color normal (enlace, envío, teléfono).
- **Teléfono escrito** («600 12 34 56», con las reglas del teléfono copiado, `dialable` en `core/search`): una fila sin etiqueta con `ic_channel_call`, «Llamar al …» y `enterTarget`; Enter y el toque abren el marcador, nunca llaman solos. A la derecha, `RoundIconButton(ic_channel_sms)` «SMS a …», el `ChannelButton` de WhatsApp si se sabe el prefijo del país y, si el número no es de nadie de la agenda, `RoundIconButton(ic_add)` «Añadir … a contactos» (abre el alta de Contactos con el número puesto). Si es de alguien (se comparan las últimas 9 cifras de todos sus teléfonos, `samePhone`), sale en Personas sin letras en acento y, si es una sola persona, la fila dice «Es el número de Laura». Una resta con guiones («600-12-34-56») sigue siendo una cuenta; un número tecleado tal cual («+34600123456») es un teléfono. Depende de `Prefs.searchDial` (encendida de serie): la fila quita Enter al respaldo «Preguntar/Web», así que apagada un número vuelve a ser una búsqueda más. No cuelga de «Portapapeles», porque esa opción gobierna leer lo copiado y esto es lo tecleado. En Ajustes → Búsqueda → Órdenes, «Teléfono escrito» (`ic_channel_call`) con un `SettingsExample` que enseña la fila que lleva Enter al escribir «600 12 34 56»: «Llamar al …» o «Buscar en la web: …».
- **Quitar de Recientes:** mantener una persona reciente abre una hoja (`RecentPersonSheet`) con «Favorita en la barra» (interruptor), «Copiar número», «Compartir contacto» (`ic_share`), «Abrir contacto» y, aparte, «Quitar de Recientes» («Vuelve cuando la contactes otra vez»). Una app reciente abre su Interior, que desde Recientes añade «Quitar de Recientes» como primera fila de la zona de quitar. Las dos salen con la `UndoBar` «Quitado de Recientes: … · Deshacer» (el nombre al final, para que sirva igual a una app que a una persona). No se borra historial: se esconde hasta la próxima apertura (`Forgotten.KIND_RECENT`, `openedSince`).
- **Persona en la lista:** `Avatar` de 44 dp, nombre y, al final, sus canales. El canal principal es un `RoundIconButton` con `container = Accent` e icono `Background`; los demás, sin fondo. `contentDescription` con el nombre («Llamar a Laura»); el principal añade `stateDescription` «Principal».
- **Mantener una app** abre su Interior (sin la parte de hueco del dock). **Mantener un acceso directo** abre el Interior de su app, donde se puede quitar de fijados.
- **Botón de opciones:** cada fila de app, en los resultados y en Recientes, lleva en su hueco `actions` un `RoundIconButton(ic_more_vert)` de 48 dp, «Opciones de X», que abre el Interior como mantenerla.
- **Accesos de la mejor app:** si lo escrito nombra la app (por su nombre entero o su principio, `namesApp`), debajo de la mejor app salen hasta 3 de sus accesos propios (`AppShortcutChips`: `FlowRow` de `Chip`, con 12 dp a los lados como `ClipTools`), sin conversaciones y sin repetir los que ya salen en su sección. Un toque abre el acceso.
- **Orden sobre una app:** «desinstalar X» (o «uninstall X») e «info X» (o «información de X», «ficha X», «app info X») dejan arriba una fila con `enterTarget` y el icono de la app: «Desinstalar X» con «El teléfono te pedirá confirmarlo» debajo («Desinstalar las actualizaciones de X» si es del sistema), o «Información de X» con «Se abre en los ajustes del teléfono». El verbo solo cuenta seguido de un espacio y algo más: «info» solo o «infojobs» son búsquedas normales.
- El botón ⋮ y las órdenes dependen de `searchAppOptions`; los accesos de la mejor app, de `searchAppShortcuts`. Las dos vienen encendidas. En Ajustes → Búsqueda, «Acciones de app en la barra» y «Accesos directos de la mejor app» comparten un `SettingsExample`: una app real (Chrome si está) como sale con lo elegido, con o sin ⋮ y, solo si la muestra es Chrome, con los chips «Nueva pestaña» y «Nueva pestaña de incógnito».
- Importe y hora se formatean con el idioma y el formato de 12 o 24 h del sistema.

**Persona elegida** (sustituye a la lista, anclada abajo, sin caja ni salidas):

- De arriba abajo, en tres zonas claras:
  1. **Cabecera:** `RoundIconButton(ic_arrow_back)`, `Avatar` de 52 dp, nombre en `headlineSmall` y, si tiene, su teléfono debajo en `bodyMedium` tabular (`tnum`).
  2. **Canales:** 16 dp debajo, `PrimaryButton` de ancho completo con icono y nombre del canal principal, e `ic_keyboard_return` al final. Si es aprendido, justo debajo va una fila limpia con «Canal habitual» a la izquierda y `TextAction` secundaria «Olvidar» a la derecha. Debajo, los demás canales en rejilla simétrica de 2 columnas (o ancho completo si solo hay uno), cada uno en una tesela `RowShape` con relleno `Fill` e icono real (WhatsApp en su icono o verde).
  3. **Utilidades:** 16 dp debajo, una fila uniforme de botones redondos rápidos con etiqueta corta (como `QuickActions` en el Interior de app): «Fijar» (`ic_push_pin`, resaltado en `AccentSoft` si ya es favorita), «Copiar» (`ic_content_copy`), «Compartir» (`ic_share`) y «Ficha» (`ic_person`).
- Después, el campo.

### 6.4 Zonas (dos modos, Instrumento II)

- El contenido del Inicio se oculta. Queda el fondo de pantalla con `ZonesVeil`.
- **Cabecera mínima** en el filo: solo «Zonas» en `headlineLarge` con sombra, sin pista permanente ni botones arriba.
- **Dos modos con pie fijo:** en uso diario (**Usar**) el pie muestra `SearchPill` y el botón «Organizar»; se ocultan lápices e islas vacías. En **Organizar** aparecen lápices, islas vacías y una barra inferior con «Nueva isla», «Ordenar con Gemini» (si está listo), «Ajustes» y «Listo». Mantener y arrastrar funciona siempre en ambos modos.
- **Orden de zonas:** islas propias y `Dev` primero, luego `Daily`, pilas, `System` y `Rest`.
- **Índice A–Z completo y fijo:** incluye todas las apps visibles de Zonas (no solo Resto), anclado bajo el título hasta el pie fijo. Todas las islas reservan `TraceRailWidth` a la derecha (las columnas no cambian porque `zonesColumns` ya lo descuenta).
- **Isla:** placa `CardShape` a ancho completo (`columns` columnas, `floatingPlate` en islas y tramo superior de Resto; `mattePlate` en tramos medios/finales de Resto para evitar cortes) con `Outset` y relleno 12 dp. Título en Space Grotesk (`17 sp` Medium, `Text`), sin lápiz en reposo. El pie fijo y la bandeja de destinos usan `Surface` opaca para que el contenido al desplazarse no transparente detrás.
- **Arrastre con bandeja de destinos:** al coger una app surge abajo una bandeja flotante (`floatingPlate`) con todas las islas válidas, con prioridad sobre el área de scroll en `Geometry.zoneAt`. El auto-scroll usa `dtSec` real de `withFrameNanos` (independiente de 60/120 Hz).
- **Isla nueva de Gemini (`NewIslandCard`):** confirmación en un único paso con casilla «Crear esta isla» marcada de serie (`CREATE`), alineación del campo a 12 dp y `mattePlate` (sin filo superior porque vive dentro de hoja/Ajustes).

### 6.5 Interior de app (hoja)

- **Cabecera:** icono de 56 dp en el filo; nombre en `headlineSmall`; debajo, el uso de hoy en `bodyMedium` `TextSecondary`, o `TextAction` «Ver el uso de hoy» si falta el acceso.
- **Acciones rápidas**, bajo la cabecera y sin etiqueta: una fila de `RoundIconButton` sobre `Fill` con su nombre debajo en `IconLabel` `TextSecondary` (TalkBack lee solo el botón). En orden: `ic_info` «Ficha» («Información de la app»); `ic_open_in_new` «Play Store» («Ver … en Play Store»), solo si la instaló Play Store (`getInstallSourceInfo`); `ic_visibility_off` «Ocultar», si no lo está (cierra la hoja y saca `UndoBar`); y `ic_delete` «Desinstalar», solo si se desinstala entera (la de actualizaciones queda en el pie, con su título).
- Como mucho tres etiquetas: «Accesos directos», «En el dock» o «Poner en el dock», y «Personalizar». Cada segundo paso ocupa la misma hoja con `SheetTitle` y volver; nunca una hoja sobre otra.
- **«Accesos directos»:** hasta seis filas con su icono de 44 dp; las fijadas con «Añadir a inicio» llevan `RoundIconButton(ic_close)` «Quitar … de fijados», con `UndoBar`. Sin el rol de inicio, una sola fila `ic_home` «Aplicación de inicio», secundario «Para ver sus accesos directos» y acción «Permitir».
- **«En el dock»** (solo si se abrió desde un hueco), en este orden:
  1. `ic_swipe_up` «Al deslizar hacia arriba», secundario con el destino (o «Sin destino»), acción «Elegir» o «Cambiar»; abre el paso `TargetPicker` (accesos de la app, apps y «Quitar el destino»). Solo con los gestos del dock encendidos.
  2. `ic_drag_indicator` «Mover», secundario «Posición 3 de 6», acción «Cambiar»; solo con más de un hueco. Abre el paso «Mover en el dock»: los huecos en miniatura, el propio con `selectedTile` y sin acción; tocar otro mueve el hueco como el arrastre (`moveDockSlot`), cierra la hoja y saca `UndoBar` «WhatsApp, movida a la posición 3». TalkBack: la fila tiene las acciones «Mover a la izquierda» y «Mover a la derecha» (no en los extremos).
  3. `ic_swap_horiz` «Cambiar la app».
  4. `ic_stacks` «Convertir en pila».
- **«Poner en el dock»** (si se abrió desde Zonas, la barra o una pila): los huecos en miniatura (iconos de 44 dp, sin nombre) en una fila; un toque sustituye ese hueco (o mete la app en la pila), con `UndoBar`.
- Las miniaturas de los dos casos se leen en TalkBack «Posición 3: WhatsApp».
- **«Personalizar»:** «Icono» (el icono actual, secundario con su origen, «Cambiar»), `ic_edit` «Nombre» (secundario con el original si está renombrada, «Cambiar») y `ic_zones` «Isla» (secundario con la isla actual, «Cambiar»; abre el paso «Isla», una `ItemRow(selected)` por isla; tocar otra la mueve y vuelve). «Isla» no sale con una sola isla posible ni antes de cargar Zonas.
- **Salidas**, sin etiqueta y separadas `GroupGap`: `ic_share` «Compartir» (secundario «Su enlace de Play Store»; selector del sistema con el enlace web de Play), solo si la instaló Play Store; e `ic_notifications` «Notificaciones» (secundario «En los ajustes del teléfono»), no en apps de otro perfil.
- **Zona de quitar**, sin etiqueta y separada `GroupGap`: `ic_visibility_off` «Ocultar la app» con interruptor (secundario con qué hace cuando está oculta); `ic_hourglass` «Pausa antes de abrir» con interruptor (secundario «Solo al abrirla desde Alisio»; quitarla saca `UndoBar`, como en Ajustes → Pausa) y, si se abrió desde un hueco, `ic_close` «Dejar vacío» en `TextSecondary`. Ocultar y dejar vacío también con `UndoBar`; volver a mostrar pide la huella con el candado de ocultas.
- **«Desinstalar»**, lo último y separado `GroupGap`: fila `ic_delete` en `TextSecondary` con el secundario «El teléfono te pedirá confirmarlo». Abre el diálogo del sistema; no hay `UndoBar`. En una app del sistema actualizada dice «Desinstalar actualizaciones». No sale en apps del sistema sin actualizar ni en las de otro perfil.

### 6.6 Pausa

- `Background` opaco. Contenido en el filo, anclado abajo.
- De arriba abajo: icono de la app de 56 dp; 32 dp; cuenta atrás en Space Grotesk Light con el tamaño actual; 16 dp; «Una pausa antes de …» en `headlineLarge`; 40 dp; `TextAction` «Abrir igualmente», centrado, a α 0,38 y desactivado hasta llegar a cero; 8 dp; `PrimaryButton` «No abrir» de ancho completo; 24 dp de margen inferior.
- Al llegar a cero, un anuncio único para TalkBack: «Ya puedes abrir …», y una vibración `AlisioHaptics.done`.
- Con «Uso de hoy» encendido y el acceso a uso concedido, el renglón del dato (8 dp bajo el título, `bodyMedium` en `TextSecondary`) se reserva desde el primer fotograma y el dato entra con un fundido `fast`: nada se mueve cuando llega.
- Con «Con anillo» (`Prefs.pauseRing`, apagado de serie), un anillo alrededor del icono: radio 1,5 veces el semilado del icono (deja fuera la esquina de cualquier forma), trazo del 5 % del icono con punta redonda, pista en `Fill` y arco en el acento que empieza arriba y se vacía en sentido horario con la cuenta. El icono gana arriba y abajo el aire que sobresale el anillo.

### 6.7 Bienvenida

- **El viaje del alisio** (`WelcomeVoyage.kt`, `core/welcome/`): una sola línea se dibuja sin levantar el trazo mientras el dedo pasa de paso en paso. Escribe el nombre, se hace mar y velero, palmera y cascos de música, y acaba escribiendo la hora real, de la que sale la línea del Inicio. Es dibujo vectorial, no vídeo: sigue al dedo en los dos sentidos y usa la línea y el acento elegidos.
- El trazo va siempre por delante de la cámara (`ENTER`), y la línea entre el nombre y la hora no se parte nunca (`VoyageTest`). El viento (`Gust`) mueve lo dibujado y se funde de un tramo a otro.
- Cuatro pasos: estilo en vivo (`STYLE`), apps principales (`APPS`), señales y permisos (`ACCESS`) e inicio (`HOME`). Arriba, «1 de 4» y «Saltar»; abajo, un `PrimaryButton` de ancho completo. Todo se puede cambiar al volver atrás.
- El paso de estilo ofrece doce acentos en dos filas (el del fondo, el del sol, los nueve de la paleta y el propio, que abre su editor en una hoja), «Grafito» o «Negro puro» y «Cambiar el fondo», que abre el selector de fotos y el encuadre de Ajustes (§6.9).
- Sin animaciones del sistema, cada dibujo aparece ya hecho.

### 6.7b Panel Hoy

- Se abre deslizando a la derecha desde el Inicio: las dos pantallas van pegadas al dedo y la línea pasa de un borde al otro (`ThreadStage`), con vibración de umbral al cruzar el cierre.
- El hilo baja por el borde izquierdo y se abre en cada sección para dejar pasar su icono (personas, música, agenda, notas): ese icono es el título, no hay rótulos.
- **Música:** la app con reproducir y «Con Gemini», y cuatro portadas dibujadas. Cada una lleva la onda de su ánimo (`core/today/MoodWave.kt`) sobre un tono hermano del acento (§2.4) y un triángulo de reproducir, para que se entienda que son listas.
- **Agenda:** el próximo evento con su hora en grande y sin caja; `+N más` al final y «Mañana» al cambiar de día. Un botón por fila como mucho.
- **Notas:** el campo va fijo abajo, sobre el final del hilo. Tocar una nota la edita e `ic_close` la tacha con `UndoBar`.

### 6.8 Aviso de accesibilidad

- `Background` opaco, con desplazamiento. `RoundIconButton(ic_arrow_back)` y título «Antes de activarlo» en `headlineLarge`.
- «Qué hace»: fila `ic_lock` «Bloquea con dos toques en el Inicio» y fila `ic_swipe_down` «Baja las notificaciones al deslizar».
- «Qué no hace»: fila `ic_visibility_off` con el texto actual acortado a dos líneas (no lee la pantalla, no escribe, no envía nada). El texto largo dice qué funciones de Alisio usan internet (el tiempo y el cambio de divisas) y que cada una tiene su interruptor: desde la fase 7 ya no es cierto que Alisio no tenga ese permiso.
- Debajo, en `bodyMedium` `TextSecondary`, el aviso de las apps de banco y dónde encontrarlo en el sistema. No se quita ninguna garantía del texto actual.
- Al pie: `PrimaryButton` con la acción actual y `TextAction` «Ahora no».

### 6.9 Ajustes de Alisio

**Requisito del dueño, no negociable:** los ajustes son una portada con su menú de secciones y una subpágina por sección. Nunca un único listado largo con todas las opciones. Si algo de esta sección choca con eso, gana el requisito.

**Estructura.** Una portada y doce subpáginas dentro de `SettingsScreen` (la duodécima, Ahora, sale de Inicio en la fase 7: Ahora, En curso, Tu día, Mensajes, lo que enseña y lo que tiene en cuenta; Inicio se queda con la hora, la fecha, lo de bajo la hora, las notas y la música), con `AnimatedContent` (`Standard`). La undécima, Gemini, junta todo lo de Gemini Nano (decisión del dueño, diciembre de 2026): ninguna otra página lleva opciones de Gemini. Desde la fase 7, Iconos sale de Aspecto y Gestos sale de Inicio: con lo añadido, las dos páginas se habían vuelto listados largos. Escenas es nueva en la fase 7 y lleva la miniatura. Dock también es nueva: junta lo del dock que estaba en Inicio, Iconos y Gestos. Cada página va en grupos titulados según §4.2. Atrás vuelve de la subpágina a la portada y de la portada al Inicio. Cada opción queda a dos toques. La barra indexa la portada y cada subpágina (`Target.AlisioSettings(destino)`, enum `SettingsDestination`) con sinónimos en los dos idiomas.

**Buscar una opción y llegar a ella** (fase 7, AJUSTES §5). Además de las páginas, la barra indexa cada opción y cada grupo del registro (`core/settings/SettingOption.kt`) por su título en los dos idiomas y sus sinónimos. El resultado dice «Página › Grupo» y, si coincidió un sinónimo, «· término» («Búsqueda › Barra · velo»). Tocarlo abre la página y lleva la fila al primer tercio de la pantalla; en las páginas con miniatura la hoja se pliega a la vez. La fila se resalta con el acento al 12 % y se funde en 1,2 s (sin animaciones, se queda ese rato y se quita). Si la opción no está a la vista porque depende de otra, se resalta la madre con una `Note` «X sale con Y». Los enlaces entre páginas («Necesita… · Abrir», «Gemini en…», el tono de la noche, el dock de Gestos, el grosor de Letra) llegan igual.

**Marco común.**

- Cabecera fija: `RoundIconButton(ic_arrow_back)` («Cerrar» en la portada, «Volver» en las subpáginas) y título en `headlineLarge`.
- **Vista previa viva** en las páginas con `hasPreview` (la portada, Aspecto, Iconos, Inicio, Dock y Escenas): una ventana fija de 236 dp (`PreviewFoldedMax = 128 dp` plegada), sin fondo propio, arriba del todo. El Inicio real está oculto (§3, punto 6) y ahí se pinta el Inicio en miniatura con las mismas piezas: `WallpaperVeil`, reloj a 48 sp, Ahora de muestra, reproductor de muestra, dock real y píldora. Cambia en el acto con cada opción. Para ello, `DockItem`, `DockLabel` y `StackSlotIcon` salen de `HomeScreen.kt` a `ui/components` con un parámetro de escala; no se copian.
- Debajo de la ventana, el cuerpo: siempre `Background` opaco con esquinas superiores `PillShape`, desplazable, y cada grupo dentro de un bloque tonal `SettingsBlock` (`Surface`). El asa superior mide 36 × 4 dp. La búsqueda de Ajustes está disponible desde la cabecera en todas las páginas y su campo `PillTextField` queda fijado abajo sobre el teclado. La miniatura sigue `SheetCorner` (28 dp) por debajo del borde del cuerpo, solo fondo y velo (`HomePreview(bleed)`): en la curva de las esquinas se ve la miniatura, también al plegar. Al desplazar, el cuerpo sube primero sobre la miniatura (como una hoja) y baja al volver arriba (`SheetCollapse`). Lo que queda a la vista depende de la página (`SettingsDestination.previewAnchor`): en la portada, Inicio y Escenas, la hora y su primera línea; en Aspecto, Iconos y Dock, el reproductor, el dock y la píldora, con tope `128 dp` plegada. Si el pie cambia de alto (otra letra con la página plegada), lo que queda a la vista se anima con `Standard`, como la ventana.
- En Gemini, Gestos, Búsqueda, Zonas, Pausa y Permisos no hay ventana: el cuerpo ocupa toda la pantalla. Lo que Gemini cambia en el Inicio se ve en sus ejemplos con fondo de Inicio (§4.10).
- Se abran desde donde se abran (barra, mantener el Inicio, Zonas, una sección buscada), debajo de la miniatura solo está el Inicio oculto: Zonas se retira mientras los ajustes están encima y vuelve con atrás.
- Si la ventana transparente no sale limpia, plan B: la misma miniatura sobre `Surface`, sin foto.

**Portada.** Doce filas de 68 dp con vector, título y un resumen de lo elegido como secundario (tres cosas como mucho; dos tras la pieza de la hora), en cuatro grupos (`coverSections`, `CoverGroup`): «Lo que ves» (Aspecto, Iconos, Inicio, Dock), «Lo que hace» (Ahora, Búsqueda, Gestos, Gemini, Escenas), «Apps» (Zonas, Pausa) y «Alisio» (Permisos, Guardar y Cargar la copia). Al pie, sin título, Ver la bienvenida, Ko-fi y los créditos. Las piezas del resumen se unen con `list_separator`, que es traducible. Ahora lleva `ic_lightbulb` y resume «Falta el acceso a notificaciones», «Apagado» o lo encendido (En curso, Tu día, Respuestas rápidas).

**Textos de la fase 7 (AJUSTES §4).** Los requisitos usan una sola fórmula, sin punto final: «Falta el acceso a …» / "Needs … access", con la acción «Permitir». Lo que una opción de Gemini necesita dice «Necesita «Opción» (Página)». El subtítulo de una fila cabe en una línea y no lleva punto; lo que explica la privacidad (qué se envía, a quién, cada cuánto) va en una `Note` debajo, solo con la opción encendida (Sitios cercanos, Tu día, Ruta en el coche, Tipos de cambio). Cada opción sale una sola vez: donde otra página la necesita, va una fila de enlace con «Abrir» (Gestos → Deslizar sobre el dock; Letra → Grosor de la hora; Escenas → Tono de la noche). La tabla de abajo es de antes de la fase 7: los resúmenes vigentes están en `CoverPage.summary`.

| Fila | Vector | Resumen de ejemplo |
| --- | --- | --- |
| Aspecto | `ic_palette` | «Turquesa · Original · Fondos que rotan» (o «Cambia con el sol»; con otro fondo de barra, «Fondo de la barra: Medio») |
| Iconos | `ic_interests` | «A color · Iconos vivos · 2 iconos propios» |
| Inicio | `ic_home` | «Ahora · 4 piezas · Notas · Reproductor» |
| Dock | `ic_dock` | «6 huecos · Nombres · Puntos · Deslizar» o «Sin dock» |
| Gemini | `ic_auto_awesome` | «Listo · 7 encendidas», «Apagado» o el motivo del modelo («Falta bajarlo») |
| Búsqueda | `ic_search` | «Portapapeles · Personas · Órdenes» |
| Gestos | `ic_gesture` | «Dibujar la inicial · Pellizcar · Dos toques» (cuenta los gestos con acción que pueden hacer algo) |
| Escenas | `ic_scene` | «Coche · Noche · Auriculares» o «Apagadas» |
| Zonas | `ic_zones` | «1 isla propia» |
| Pausa | `ic_hourglass` | «2 apps · 5 s» |
| Permisos | `ic_shield` | «Falta 1: calendario para Tu día» (el primer acceso y la primera opción que lo pide), «Lo que usas, permitido» o «Todo permitido» |

Si falta algún permiso que una opción encendida necesita, la fila Permisos va sola arriba del todo, sin título, y no se repite en «Alisio». «Falta N» cuenta solo esos (`blockingAccess`); un acceso opcional sin conceder (Bluetooth, brillo, no molestar, ubicación precisa, registros de llamadas, acceso a todos los archivos) no es un aviso.

**Iconos** (con vista previa): «Estilo» (A color, Monocromo, Del sistema y cada paquete; con un paquete elegido, debajo, «Apps fuera del paquete»; con Monocromo, debajo, «Color del monocromo»: «Blanco», de serie, o «Con el acento», capa en el acento elegido sobre la superficie del icono mezclada con un 15 % de él, `Prefs.monoTint`), «Forma», «Iconos vivos» y, al final, «Icono de una app». Los nombres bajo los iconos están en Dock y en Zonas.

**Dock** (con vista previa, anclada abajo): «Huecos» (las teselas de 0 a 8 y su `Note`), «Orden» (`Note`: el orden se cambia en el propio dock, arrastrando o con «Mover» en el Interior de app), «Nombres» (dos `PreviewChoice` con tres huecos reales, con nombre y sin él), «Puntos de no leído» (la fila que pide las notificaciones, el interruptor y la rejilla de apps del dock con su punto) y «Deslizar hacia arriba» (el interruptor y la rejilla de apps con su destino en la esquina). Con 0 huecos solo sale «Huecos», con una `Note` que dice que el resto sale al elegir alguno: sin dock en la miniatura no hay resultado que ver.

**Gestos** (sin vista previa): «En una zona vacía del Inicio» (la fila que pide el servicio de accesibilidad, solo si algún gesto bloquea o baja las notificaciones y falta; una fila por gesto asignable: Dos toques, Deslizar hacia abajo, Mantener pulsado y Pellizcar, cada una con el icono y el nombre de lo que hace ahora, o el icono y el nombre de la app elegida; al final, el enlace «Deslizar hacia arriba sobre el dock», que abre Dock) y «Trazo» (Dibujar la inicial con su muestra, la sub-etiqueta «Índice de letras» y sus opciones). Tocar la fila de un gesto abre `AppPickerSheet` con las acciones de Alisio fijadas arriba (cada una con su icono) y debajo las apps no ocultas.

**Aspecto** (con vista previa). Orden vigente (fase 7, AJUSTES §3.1): Mis estilos, Acento, Acento de noche (el tono de la noche se ve siempre, con la nota de que lo usan Cambiar con el sol y la escena Noche; la franja y las horas del sol, solo con Cambiar con el sol), Fondo de pantalla, Fondos que rotan, Superficies, Fondo de la barra y Ahora, Letra (con el enlace «Grosor de la hora», que abre Inicio) y Pantalla. Lo que sigue describe el orden anterior. Desde la fase 7: fondo de pantalla con su velo, acento (con el propio), superficies, acento de noche, fondo de la barra y Ahora, tipografía, fondos que rotan y pantalla; lo de iconos y nombres pasa a Iconos, Dock y Zonas. Ocho grupos, en el orden en que se mira el Inicio y con lo avanzado al final: «Fondo» (fondo de pantalla y la sub-etiqueta Oscurecer con el velo), «Acento», «Superficies» (dos `PreviewChoice`, «Grafito» y «Negro», que pintan sobre el fondo de ese tono una fila con su `Fill` y el borde de una hoja con su asa; debajo, la fila con interruptor «Teñir con el acento»), «Acento de noche» (la fila «Cambiar con el sol» y lo de dentro solo encendido, con la sub-etiqueta «Tono de la noche»), «Fondo de la barra y Ahora» (una `Note` con a qué afecta y la opacidad de las placas: «Sólido», «Medio» y «Ligero»), «Tipografía», «Fondos que rotan» y «Pantalla» («Ocultar la barra de estado», con la ayuda en dos líneas). Con los fondos que rotan encendidos, «Fondo de pantalla» lo dice en su secundario.

- «Fondo de la barra y Ahora»: bajo el velo y la píldora real, cada tesela lleva franjas verticales con los colores del fondo de pantalla (o los cuatro acentos sin ellos) alternadas con `TextSecondary`; sobre un fondo liso las tres opacidades no se distinguían.
- «Acento de noche» (el color del día): el tono de la noche igual al acento de día sale con `AlisioTokens.DISABLED_ALPHA`, sin toque y con «Turquesa, el mismo que el de día» para TalkBack. Bajo la franja de 24 h, las horas 0, 6, 12, 18 y 24 en `bodySmall` secundario (la primera y la última pegadas a los bordes) y la nota «Ahora: acento de día hasta las 18:12» (o tono de la noche, o «cambiando de tono» dentro de la hora y media del paso), antes de la de la salida y la puesta. Tras los cuatro tonos va un quinto círculo, «Propio» (`CustomSwatch`), que abre el mismo editor que el acento propio (`CustomAccentEditor`); mientras se arrastra, la franja y todo Alisio se pintan con el tono del dedo, ya legible.
- «Tipografía» e «Iconos»: la fila de teselas abre con la opción elegida a la vista. La hora de las teselas de tipografía va en el grosor elegido para la hora del Inicio (Light de serie); Inter y Space Grotesk llevan los tres pesos.
- «Fondos que rotan» → «Carpeta»: sin `ic_open_in_new`, porque no sale de Alisio a otra app sino al selector de carpetas.
- «Mis estilos» (fase 7, AJUSTES §3.13): una tesela por estilo (`PreviewChoice` en `ChoiceRow`): De serie, Negro puro, Grande y los propios. Cada tesela pinta sobre su superficie la hora con su letra, tamaño y grosor, y tres iconos con su forma, tamaño y color. Tocar aplica el estilo con Deshacer en la barra; mantener uno propio abre su hoja (nombre como título editable, que se guarda al cerrar, y «Borrar el estilo» con Deshacer). Los de serie no responden a mantener. Debajo, la fila `ic_add` «Guardar este aspecto», que pide el nombre en una hoja («Mi estilo N» si se deja en blanco).

**«De serie» en la cabecera** (fase 7, AJUSTES §3.13). Cada página con opciones guardadas lleva al final de la cabecera un `RoundIconButton(ic_restart)`; la portada y Permisos no. Sin nada distinto de lo de serie, se atenúa y no responde; TalkBack oye «Volver a lo de serie: N cambios» o «De serie: no hay nada que cambiar». Tocarlo abre una hoja con la nota «Solo esta página. Tus listas, el dock y las islas no cambian», el antes y el después (solo si la muestra del aspecto cambia), cuántas cosas cambian con sus nombres y el botón principal «Volver a lo de serie». Al confirmar, la barra ofrece Deshacer.

**Portada:** bajo la miniatura, una `Note` dice «Estilo: <nombre>» o «Estilo propio» (`AlisioSettings.styles`).

- Fila `ic_wallpaper` «Fondo de pantalla»: abre el selector de fotos del sistema y, con la foto elegida, el encuadre. Sin `ic_open_in_new`, porque no depende de otra app.
- **Encuadre del fondo** (`feature/wallpaper/WallpaperFrameScreen.kt`, también desde la bienvenida): la foto a pantalla completa con el velo, la hora y la línea del Inicio en su sitio. Se arrastra para moverla y se pellizca para ampliarla, hasta ×4; empieza centrada y nunca deja huecos. Lo de abajo, que en el Inicio son el dock y la búsqueda, son aquí un renglón (cómo se encuadra o qué está pasando), «Cancelar» (`TextAction`) y «Poner fondo» (`PrimaryButton`). Se pone justo lo que se ve; Cancelar y Atrás no cambian nada. TalkBack lo hace con acciones: ampliar, alejar, mover en las cuatro direcciones y centrar.
- Fila `ic_apps` «Fondo desde otra app», con `ic_open_in_new` al final: abre `Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER))`, para fondos animados y colecciones.
- «Velo»: tres `PreviewChoice` de 96 × 120 dp. Cada una es una ventana al fondo real con su `WallpaperVeil` y «9:41» en `Numeral`. Nombres: Poco, Medio, Mucho.
- «Acento»: tres `PreviewChoice` por fuente en un `ChoiceRow`, «Del fondo» (la de serie), «Paleta» y «Propio», cada una con un círculo de 36 dp del color que pinta esa fuente ahora (el propio sin color todavía, `CustomSwatch` con la paleta). Con «Del fondo», una `Note` con el código del color y que cambia con el fondo (o, con un fondo gris, que se usa Turquesa). Con «Paleta», debajo, sus cuatro círculos de 36 dp, separados 16 dp, en 48 dp de toque; el elegido lleva `ic_check` en `OnAccent` y ninguno cambia de tamaño; `contentDescription` con el nombre del color. Con «Propio», el editor. El acento del fondo escucha `addOnColorsChangedListener` solo con la pantalla a la vista (de `ON_START` a `ON_STOP`, `rememberWallpaperColors`) y relee al volver: sin sondeo, y los fondos que rotan lo cambian al ponerse. El cambio se funde como cualquier otro (§2.7); con el color del día es su tono de día.
- «Iconos»: `PreviewChoice` en fila horizontal, una tesela por estilo (A color, Monocromo, Del sistema) y otra por paquete instalado. Cada una enseña las cuatro primeras apps del dock en ese estilo, en 2 × 2 a 40 dp. Los iconos se dibujan en `Dispatchers.IO` con una función de vista previa de `AppsRepository`, con caché en memoria. La lista de paquetes sale de `IconPackCatalog.installed()`, fuera del hilo principal. Si el paquete elegido se ha desinstalado, queda marcada «A color», que es lo que se ve, con la `Note` «El paquete de iconos ya no está; se usan los colores de cada app» (la preferencia se guarda por si vuelve). Sin ningún paquete instalado, debajo va la fila «Conseguir paquetes de iconos» (`ic_download`, marca `ic_open_in_new`), que busca «icon pack» en Play Store. Con un paquete elegido, bajo las teselas va la `SubLabel` «Apps fuera del paquete» con dos `PreviewChoice`: «Como el paquete» y «Iconos originales» (de serie). Cada una dibuja hasta cuatro apps que el paquete no trae; si las trae todas, no sale, y tampoco si el paquete no trae `iconback`, `iconmask` ni `iconupon` (`IconPack.hasFallbackLayers`), porque las dos teselas dibujarían lo mismo.
- «Nombres» (en Dock): dos `PreviewChoice` (tres iconos reales del dock con nombre y sin nombre).
- «Nombres en Zonas» (en Zonas): dos `PreviewChoice` (tres apps de fuera del dock con nombre y sin nombre).

**Inicio** (con vista previa, fase 7): «Hora» (grosor, tamaño, formato, alineación y la app que abre), «Fecha» (estilo y la app de calendario), «Bajo la hora» (la lista ordenable), «Notas» y «Música».

**Ahora** (con vista previa, ancla arriba, fase 7): sin título, el requisito de notificaciones si falta, Ahora, En curso y las apps sin En curso; «Tu día» (con su `Note` de privacidad, Tu día a lo largo del día y el enlace de Gemini); «Mensajes»; «Qué más enseña» (Ruta en el coche con su `Note`, Lo copiado en Ahora y el enlace de Gemini); «Qué tiene en cuenta» (Audio Bluetooth, Apps de cada sitio, Sitios cercanos con su `Note`, Devolver llamadas); «Sugerencias silenciadas», solo si hay alguna. Los enlaces de Gemini a Mensajes y Tu día abren Ahora con `LocalOpenSettingFocus` y el id de su opción (`now.quick_replies`, `now.your_day`); la página la resalta por su `settingAnchor`.

El párrafo siguiente describe Inicio antes de la fase 7. En este orden: «Ahora» (Ahora, En curso y, con En curso encendido o alguna app callada, «Apps sin En curso», que abre la hoja de elegir apps); «Mensajes» (Respuestas rápidas y También en grupos; con la primera, la miniatura pone un mensaje de muestra con tres chips en el sitio de Ahora; al final, el enlace «Gemini en los mensajes»); «Qué tiene en cuenta» (Audio Bluetooth, Apps de cada sitio, Sitios cercanos y Devolver llamadas); «Más en Ahora» (Tu día a lo largo del día, Ruta en el coche —dice si falta el coche o el calendario— y Lo copiado; cada una cambia la placa de muestra de la miniatura, con el mismo orden que el Inicio; al final, el enlace «Gemini en Ahora»); «Sugerencias silenciadas», solo si hay alguna; «Hora» (las sub-etiquetas Grosor, Tamaño y Formato, cada una con tres teselas con la hora así); «Junto a la hora» (excepción a las seis filas: es una lista ordenable; con las sub-etiquetas Batería y Tiempo si su pieza está encendida); «Tu día» (Tu día; encenderlo pide el calendario y, sin él, sale encima «Falta el permiso del calendario»; la miniatura pinta la placa con datos de muestra en el sitio de Ahora; al final, el enlace «Gemini en Tu día»); «Notas» (Notas en el Inicio, Evento o alarma desde una nota y Tachar la nota al convertirla; con la segunda, la nota de muestra de la miniatura lleva fecha y su icono; al final, el enlace «Gemini en las notas»); «Música» (Reproductor y App de música). La fila que pide las notificaciones sale una sola vez, en el primer grupo que la necesita. Huecos y puntos pasan a Dock; Personas en la barra, a Búsqueda; los gestos, a Gestos.

- Fila con interruptor «Ahora» (`ic_lightbulb`: sugiere en local, no es Gemini), en «Ahora» con En curso. La fila «Audio Bluetooth» (`ic_bluetooth`) abre el grupo «Qué tiene en cuenta», antes de Apps de cada sitio, Sitios cercanos y Devolver llamadas: con permiso, el dispositivo conectado como secundario; sin él, acción «Permitir».
- «Sugerencias silenciadas», solo si hay alguna: los iconos de esas apps en una fila; un toque devuelve una.
- Fila con interruptor «Reproductor» (`ic_play`) y, debajo, «App de música» con acción «Cambiar».
- En Dock, grupo «Huecos»: bajo los huecos, la sub-etiqueta «Fondo» con dos `PreviewChoice` («Sin placa» y «Con placa»): tres huecos reales del dock sobre las franjas de muestra con el velo elegido, con la placa de la opacidad elegida en la segunda.
- En Dock, fila con interruptor «Puntos de no leído» (`ic_dot`). Debajo, dos `PreviewChoice` («Punto» y «Número»: tres iconos reales del dock, el primero con su punto o con «3») y la fila de apps del dock con su punto (o su «3»): un toque enciende o apaga el punto de esa app.
- En Dock, fila con interruptor «Deslizar sobre el dock» (`ic_swipe_up`). Debajo, la fila de apps del dock, cada una con el icono de su destino en pequeño en la esquina; un toque abre el `AppPicker` de destino.
- **Requisitos:** si falta el acceso a notificaciones, la primera fila del grupo es «Falta el acceso a notificaciones» con acción «Permitir», y lo que depende de él queda en «sin requisito» (`DependentSwitch`). En Inicio sale en un solo grupo; en Dock, en «Puntos de no leído». Lo mismo con el servicio de accesibilidad para los dos gestos de Gestos (la acción abre el aviso de §6.8).

**Escenas** (con vista previa; fase 7):

- Las opciones de Coche y Noche se ven con la escena encendida o con su tesela elegida (si no, la miniatura enseñaría algo que no se puede cambiar). «Bluetooth del coche» es una fila; «Dock del coche», «Horas», «Tono de la noche» y «Ocultar islas en Zonas» son sub-etiquetas (`SubLabel`).
- Preámbulo sin título: `Note` con lo que hacen («Al volver al Inicio, se adapta…») y una `ChoiceRow` de `PreviewChoice` (Normal, Coche, Noche, Auriculares; la fila se desplaza si no caben) con el vector de cada escena: solo cambian lo que enseña la miniatura, no guardan nada. Encender una escena la enseña en la miniatura.
- «Coche»: fila con interruptor (`ic_car`); «Bluetooth del coche» (`ic_bluetooth`) con el nombre elegido como secundario o «Permitir» sin el permiso; con la escena encendida y sin coche, la fila lleva `ic_info`, el aviso «No se activará hasta elegir el coche» y «Elegir», y la portada la resume como «Coche (falta elegirlo)». Encender la escena sin coche abre ya la hoja (o pide antes el permiso y la abre al concederlo). La hoja con los enlazados (`ItemRow` con `selected`); «Dock del coche»: `Note` y `AppGrid` con las apps elegidas (insignia de quitar, como en Pausa) y la tesela `ic_add`, que abre el `AppPicker` múltiple.
- «Noche»: fila con interruptor (`ic_weather_clear_night`, la luna, el único icono de la noche); «Desde» (21, 22, 23 y 0 h) y «Hasta» (6, 7 y 8 h) como `Chip` de elección con el formato de hora elegido; «Iconos de noche» con tres `PreviewChoice` (En grises, Tenues, A color) que pintan cuatro apps reales, las del dock primero, con su filtro; «Tono de la noche» (desde la fase 7, una fila de enlace con el círculo y el nombre del tono, que abre Aspecto: el tono se elige solo allí); «Acento de noche suave» (interruptor con el círculo del acento de noche); «Atenuar el Inicio» (deslizador con su `Note`); «Sin puntos de no leído de noche» (interruptor); «Ocultar islas en Zonas» con un `Chip` por isla que se puede ocultar (Dev, pilas y propias). Tocar cualquiera de las opciones de aspecto pasa la miniatura a la Noche. La tesela Noche pinta la miniatura en calma (los iconos, el velo y los puntos como se eligió; el acento de la miniatura es el de la actividad, `LocalAccent`, el que fija `AlisioTheme`; como la calma no se aplica dentro de los ajustes, ese acento no pasa al tono de la noche).
- «Auriculares»: fila con interruptor (`ic_headphones`) y, sin el permiso de Bluetooth, una fila `ic_bluetooth` con «Permitir».
- La escena que manda ahora lo dice en el secundario de su interruptor, en un primer renglón: «Activa ahora · ‹dispositivo›» (la Noche, solo «Activa ahora»). Sin acento: es un dato, no una elección.
- **Calma de noche.** Cada efecto se elige en Escenas › Noche (`Prefs.nightLook()`, `NightLook` en `core/scene`); lo de serie es lo de siempre (iconos en grises y acento suave) y lo nuevo va apagado. `LocalCalm` lleva el `NightLook` (o `null` fuera de la Noche) en el Inicio, Zonas y la barra, nunca en los ajustes.
  - «Iconos de noche»: En grises (de serie, filtro de saturación 0), Tenues (40 % de saturación y 70 % de brillo) o A color, con `nightIconMatrix` en `AppIcon`. Es un filtro al pintar: la caché de iconos no cambia.
  - «Acento de noche suave» (encendido de serie): el acento no pasa a gris: es el tono de la noche (`nightAccent`) con un 35 % de su saturación y pasado por `legibleAccent`, así el texto `Background` sobre él sigue en 4,5:1 (§2.5 y §8). Apagado, de noche manda el acento de siempre. Prioridad: borrador del editor > calma (con el acento suave) > color del día > acento elegido. Su fila lleva un círculo de 24 dp con el acento que tendrá Alisio de noche, porque la miniatura de los ajustes no aplica la calma.
  - «Atenuar el Inicio» (0 % de serie, hasta 60 % en pasos de 10): un velo uniforme del grafito del velo (`Modifier.nightDim`) encima del velo y bajo el contenido del Inicio. Entra y sale con el fundido `Screen` Sereno (como el acento); sin animaciones del sistema, de golpe. Se elige con un `ColorSlider` cuya pista va del gris sin velo al más oscuro; la miniatura lo enseña al soltar.
  - «Sin puntos de no leído de noche» (apagado de serie): el dock y Zonas no enseñan puntos ni números; la miniatura tampoco.
  - La hoja de la escena y el secundario de su interruptor cuentan lo elegido (`nightEffectsText`): «De 23:00 a 7:00: iconos en grises y acento más suave.».
- **Noche útil** (todo apagado de serie, bajo «Ocultar islas en Zonas»; cada interruptor pasa la miniatura a la Noche):
  - «Dock de noche» (interruptor) y, encendido, «Apps de la noche»: el mismo `AppGrid` y `AppPicker` que el dock del coche (`SceneApps`), hasta 4 apps. Sin elegir, el reloj, la música y una app de linterna instalada (One UI tiene la linterna en los ajustes rápidos, no como app). De noche sustituye al dock de siempre, de solo lectura como el del coche; la miniatura lo enseña.
  - «Próxima alarma en Ahora» y «Aviso para cargar»: una placa más en el sitio de Ahora (`NowSlot.NIGHT`, tras la ruta), con `ic_alarm` o `ic_battery_alert`: «Alarma a las 7:00 · Pon a cargar: 23 %». La alarma es `AlarmManager.getNextAlarmClock` (sin permiso, solo la del reloj y si suena en 24 h); la batería se lee una vez al volver al Inicio, sin seguirla. Tocarla abre la alarma o el uso de la batería; la X la oculta esta noche. Tocar el interruptor pone esa placa en la miniatura.
  - «Solo mensajes de favoritas»: de noche, la placa de respuesta solo sale con el mensaje de una persona favorita, reconocida por su nombre en la agenda (sin la agenda, una `RequirementRow`).
  - «No molestar y modo descanso»: fila de enlace (`ic_do_not_disturb`, marca de abrir fuera) a los ajustes del sistema, con respaldo a Sonido y a Ajustes.
  - «Activar No molestar de noche»: con el acceso a la política de notificaciones, lo enciende (prioridad) al entrar en la Noche si estaba apagado y lo apaga al salir solo si lo encendió la Noche y sigue igual. Solo al cambiar la escena (al volver al Inicio) o al tocar el interruptor; nunca en segundo plano. Sin el acceso, una `RequirementRow`.

**Gemini** (sin vista previa; `feature/settings/GeminiPage.kt`). Todo lo de Gemini Nano, en secciones según la parte de Alisio con la que tiene relación, con `SettingsGroupGap` entre ellas. Cada función es un bloque (§4.10): interruptor con una frase de para qué, su `SettingsExample` siempre visible y, si hace falta, una `Note`. Con el general apagado, los interruptores quedan en «sin requisito» y los ejemplos siguen a α 1. Si a una función le falta otra opción de Alisio, encima de su bloque va una `RequirementRow` con «Abrir» («Necesita «Tu día», en Inicio»). Se abre arriba o en una sección (`GeminiSection`), desplazada con `Standard`.

1. Sin título: el interruptor general «Gemini Nano» (`ic_auto_awesome`), `GeminiModelRow` con el estado y «Bajar», y una `Note`: trabaja en el teléfono y nada sale de él salvo «Buscar antes en internet»; algunas funciones también trabajan al volver al Inicio y cada una lo dice.
2. «En la barra de búsqueda»: Responder aquí (sin interruptor: `SubLabel`, `Note` y la tarjeta de respuesta de ejemplo), Buscar antes en internet (con su `Note` de red), Entender órdenes y Buscar apps por lo que hacen.
3. «Con lo copiado»: Acciones sobre lo copiado (con la sub-etiqueta «Traducir a»), Imágenes copiadas y Lo copiado en el Inicio (ejemplo con fondo de Inicio: la placa de Ahora con sus chips).
4. «En Ahora y Tu día»: Por qué, con Gemini; Tu día en una frase. Ejemplos con fondo de Inicio.
5. «Mensajes»: Sugerir respuestas y, anidada, Al volver al Inicio. Ejemplos con fondo de Inicio (la placa con «Sugerir respuestas» y con sus tres respuestas).
6. «Notas»: Con Gemini si no la entiende (ejemplo: la nota con la estrella).
7. «Zonas»: Ordenar con Gemini (ejemplo: una `NewIslandCard` de muestra y una fila de movimiento), las sub-etiquetas «Qué apps ordena» y «Islas nuevas» (teselas «Solo mover» y «También crear») y una `Note`: se usa con el botón ✦ de Zonas.
8. «Privacidad»: Apps que Gemini no lee (afecta a respuestas y Ahora).

**Enlaces a Gemini desde otras páginas.** Una fila discreta al final de cada grupo relacionado (`GeminiLink`): `ItemRow` con `ic_auto_awesome`, «Gemini en …» y el estado de subtítulo («2 de 3 encendidas», «Gemini Nano apagado» o el motivo del modelo), sin `trailing`. Abre el panel en su sección. No hay ningún interruptor de Gemini fuera del panel.

**Búsqueda:** seis grupos: «Al abrir», «Buscar fuera», el portapapeles sin título (con el enlace «Gemini con lo copiado»), «Personas», «Órdenes» y «Respuestas» (con el enlace «Gemini en la barra» al final). Cada opción con resultado lleva su `SettingsExample` bajo el interruptor.

- «Al abrir»: las sub-etiquetas «Teclado al abrir» y «Con la barra vacía» (Recientes) con sus teselas, y «Sin las apps del dock».
- «Buscar fuera»: fila «Asistente» y fila «Búsqueda web»: icono y nombre de la app elegida, acción «Cambiar»; abren el `AppPicker` simple (grupo fijo: asistentes conocidos instalados, o «Que elija el sistema»). Debajo, la `Note` de las salidas y sus teselas.
- «Portapapeles»: fila con interruptor (`ic_paste`), con el aviso actual como secundario de dos líneas, y su muestra.
- «Personas»: fila «Contactos» (`ic_contacts`) con acción «Permitir» si falta el permiso. «Fotos de contacto»: dos `PreviewChoice` (un `Avatar` con la foto de la primera persona que tenga una, y otro con iniciales); sin el permiso, en «sin requisito». La sub-etiqueta «Personas en la barra» con las caras elegidas y la fila que abre el selector (atenuada sin el permiso).
- «Órdenes»: Órdenes del teléfono, Eventos y recordatorios y Música desde la barra, cada una con su muestra. «Respuestas»: Respuestas al instante y, al final, Cambio de divisas, lo único de la barra que usa la red.
- **Gasto rápido: eliminado por decisión del dueño** (usa su propia app). No se construye su sección en los ajustes ni se rediseña su fila de la barra. La función está borrada entera (lógica, preferencia, fila de la barra, vector `ic_receipt` y textos); que falte no es una función perdida.

**Zonas:**

- «Zonas»: fila `ic_zones` «Ver Zonas» y las sub-etiquetas «Nombres en Zonas» (dos teselas), «Islas» (Sólido, Medio, Ligero y «Como el Inicio»: una isla real en miniatura sobre las franjas de muestra con `ZonesVeil`), «Tamaño de los iconos en Zonas» («Como en Iconos» y las tres escalas, con una app a su tamaño), «Orden en cada isla» («Por uso» y «De la A a la Z», la misma isla ordenada de las dos formas) e «Isla Dev vacía» («Se ve» y «Se oculta», con una `Note`: con apps dentro, Dev sale siempre).
- «Islas propias»: una fila por isla (`RoundIconButton(ic_arrow_upward)` «Subir …» salvo en la primera, `ic_edit` al final; abre la hoja de isla) y fila `ic_add` «Nueva isla». Detrás, la fila de acción `ic_auto_awesome` «Ordenar con Gemini», que abre Zonas y lanza el orden (atenuada sin la opción o sin modelo). Tras aplicar un orden, la fila `ic_undo` «Deshacer el último orden» («Quita las islas nuevas y devuelve las apps a su sitio») sale media hora. Al final del grupo, el enlace «Gemini en Zonas». El interruptor, «Qué apps ordena», «Islas nuevas» y el ejemplo están en el panel Gemini.
- «Apps ocultas»: con el candado encendido y sin desbloquear, la lista y «Ocultar apps» se sustituyen por la fila `ic_lock` «Ver la lista». Desbloqueada, o con el candado apagado, la lista de siempre: una fila por app con «Mostrar» y la fila `ic_visibility_off` «Ocultar apps».
- «Candado» (fase 7, al final por avanzado): la fila con interruptor `ic_lock` «Abrir con huella» (`DependentSwitch`; sin huella fuerte ni bloqueo de pantalla sale desactivada y lo dice en su secundario), después la fila `ic_play` «Probar», que es su vista previa (el diálogo real del sistema, sin abrir nada), y una `Note` con lo que no cubre.

**Pausa:**

- «Apps con pausa»: una línea de ayuda («Solo al abrirlas desde Alisio») y la fila de teselas de app: icono de 52 dp con `DockLabel`; un toque la quita, con `UndoBar`. La última tesela es `ic_add` «Añadir» y abre el `AppPicker` múltiple.
- «Duración»: chips de elección 3 s, 5 s y 10 s; en la misma línea, a la derecha, `RoundIconButton(ic_play)` «Ver la pausa». Debajo, la sub-etiqueta «Cuenta atrás» con dos `PreviewChoice` («Solo la cifra» y «Con anillo»: la cifra y el icono en pequeño, el segundo con el anillo a medio vaciar).
- «Uso de hoy»: dos `PreviewChoice` con la pausa en pequeño, con el dato de hoy y sin él.

**Permisos:**

- Tres grupos (`accessGroups`): «Hace falta» (lo que algo encendido necesita, `accessNeeds`), «Sin permitir» y «Permitidos». Un grupo vacío no sale.
- Una fila por acceso, con su vector y una línea sobre para qué sirve: Aplicación de inicio, Contactos, Calendario, Ubicación aproximada, Ubicación precisa, Registros de llamadas, Dispositivos cercanos, Acceso a notificaciones, Acceso a datos de uso, Servicio de accesibilidad, Modificar ajustes del sistema, No molestar y Acceso a todos los archivos (solo para leer la imagen del fondo cuando One UI no da sus colores). Los nombres son los de Android, para encontrar lo mismo en la pantalla del sistema.
- En «Hace falta», la línea dice qué opciones encendidas lo piden: «Lo usa: Tu día · Ruta en el coche» (`AccessReason`, con el título de la opción en su página).
- `Access.row()` es la única fuente del nombre y el icono de cada acceso: la bienvenida usa la misma fila (`AccessItem`) para notificaciones y contactos, y el nombre y el icono para sus piezas de calendario, ubicación y uso.
- Concedido: `ic_check` en `TextSecondary`, sin acento, con «Permitido» para TalkBack. Tocar la fila abre el sistema.
- Pendiente: acción «Permitir». Los que se conceden en una pantalla del sistema llevan `ic_open_in_new` de 16 dp junto al título.
- Dentro de cada grupo, el orden de siempre.

## 7. Textos

- Siempre en `res/values/strings.xml` y `res/values-es/strings.xml`. Etiquetas con mayúscula solo inicial.
- Un término por idioma: «Inicio» / «Home screen»; «isla» / «island»; «Zonas» / «Zones» solo para la pantalla.
- Los ajustes tienen sus propios textos de sección; no toman prestados los de la barra ni los de Ahora.
- Al quitar un uso, se busca el recurso en Kotlin y en XML y se borra de los dos archivos: lint no lo detecta hoy.

## 8. Fuera de esta guía

- Elegir tipografía, icono por app e imagen para una pila: hecho en las fases 6 y 7 (ver `docs/PLAN.md` §11). El icono elegido y la imagen van recortados a la forma de iconos elegida (§2.3), sin caja alrededor.
- Acento propio (fase 7): la tesela «Propio» abre el editor bajo las teselas. Texto sobre el acento: `Background`, con aviso por debajo de 4,5:1. Bajo la muestra, un `PillTextField` para el código hex («Código hex: #4FD1C5» como texto de ayuda): el color se aplica solo con seis cifras válidas, y si hay seis que no son hex sale una `Note` bajo los deslizadores. Tras el aviso de contraste, «Recientes»: los últimos 6 colores propios (`Prefs.recentAccents`, compartidos con el tono de noche) en círculos de 36 dp en 48 dp de toque, como las propuestas del fondo. Un toque, un código o una propuesta entran en el acto; los deslizadores, al cerrar el editor. Los cuatro acentos de la paleta no crecen (decisión del dueño, revisión E5b). El tono de noche propio usa el mismo editor sin aviso: su círculo y su muestra enseñan el color ya hecho legible, que es el que se aplica.
- `error += "UnusedResources"` en lint: lo decide el dueño.

## 9. Orden de aplicación

1. Tokens y componentes (`ui/theme`, `ui/components`).
2. Inicio y legibilidad.
3. Barra y personas.
4. Hojas e Interior de app.
5. Zonas.
6. Ajustes.

Cada paso termina con la build en verde y capturas del emulador. Lo que cambie respecto a la §6 de `docs/PLAN.md` se apunta en su §11.

## 10. Componentes

Lo que existe en el código tras el paso 1 (fundamentos). Antes de crear algo, se busca aquí y se extiende.

### 10.1 Tokens (`ui/theme`)

`AlisioTokens` (`Theme.kt`):

| Grupo | Nombres |
| --- | --- |
| Color | `Background`, `Surface` (con `Fill`, `Plate`, `ZonesVeil`, `Scrim` y `SearchVeil`, del tono elegido: `AlisioSurfaces`, `LocalSurfaces`), `OnAccent`, `Text`, `TextSecondary`, `TextTertiary`, `Fill`, `Line`, `Plate`, `ZonesVeil`, `Scrim`, `SearchVeil`, `Accents`, `Accent`, `AccentSoft`, `DISABLED_ALPHA` (0,38). El pulsado de un icono de app es `MotionStyle.pressedScale` (0,94 en Sereno) |
| Espaciado | `Edge` 24, `Outset` 12, `IconSlot` 44, `IconGap` 16, `RowMinHeight` 56, `GroupGap` 28, `LabelGap` 8, `SettingsGroupGap` 36, `SubGroupGap` 16, `TitleGap` 24, `SheetTitleGap` 20, `PlateGap` 12, `TightGap` 4, `IconLabelGap` 6, `InlineGap` 8, `MinTouch` 48, `ControlPadding` 8 (relleno pequeño de botones y de `PreviewChoice`), `PillPadding` 16 (a los lados de un botón secundario y de un chip), `InfoRow` 32 (renglones bajo la hora), `DockIconSize` 52, `GlanceIconSize` 18 (renglones en `bodyLarge`: notas), `GlancePieceIconSize` 16 (piezas de la línea, en `labelLarge`), `ClockTop` 40, `GlanceEventTitleMax` 180 |
| Placas del Inicio | `PlateMinHeight` 68, `PlatePadding` (12, con 4 al final), `PlatePaddingCompact` (8 arriba y abajo), `PlateIconSize` 20, `ChipRowInset` 8 |
| Radios | `PillShape`, `CardShape`, `RowShape`; los iconos, `LocalIconShape` |
| Tipografía propia | `Clock`, `Numeral`, `SectionLabel`, `SubLabel`, `DockLabel`, `RailLetter`. Son propiedades `@Composable`: leen la familia elegida |

- Ranuras de Material (`MaterialTheme.typography`): `headlineLarge` (título de pantalla), `headlineSmall` (título de hoja), `titleMedium` (título de fila), `bodyLarge`, `bodyMedium`, `labelLarge`, y `bodySmall` / `labelMedium` (pie pequeño).
- `Accent` y `AccentSoft` son propiedades `@Composable` que leen `LocalAccent`, el acento ya fundido que da `AlisioTheme` a cada actividad. Una función que no es `@Composable` (como `highlight` de la barra) recibe el color como parámetro. `rememberActivityAccent` (`ActivityAccent.kt`) decide el acento con la prioridad de `accentSource` (`core/theme`) y lo usan `MainActivity` y `PinShortcutActivity`; la hoja de fijar accesos no aplica la calma de la escena Noche, que solo conoce el Inicio.
- `TextStyle.onWallpaper()`: texto directo sobre el fondo de pantalla (claro, opaco, con la sombra única). `OnWallpaperShadow` no es un token suelto porque el desenfoque depende de la densidad.
- Se borraron `SurfaceElevated`, `CardBorder` y `ControlBorder`.
- `AlisioTheme(accent, instantAccent, font, iconShape)`: fija acento (`LocalAccent`, fundido), familias (`LocalAlisioFonts`) y el pulsado (`Text` al 8 %) para toda la app.
- `FontChoice` (`core/theme`): `PAIR`, `INTER`, `GROTESK`, `SYSTEM`. `fontsFor(choice)` da las familias de una elección para dibujar su vista previa. Se guarda en `Prefs.font` (`AlisioSettings.setFont`).
- `AlisioMotion` (`AlisioMotion.kt`): `fast()`, `standard()`, `screen()`, `exit()`, `follow()`, `Rise`, `screenEnter()`, `screenExit()`, `animationsOn()`. `LocalAnimationsOn` lleva `animationsOn()` leído una vez por `AlisioTheme`, para piezas que se repiten (un icono por app) y no deben registrar un observador cada una.
- `AlisioHaptics` (`AlisioHaptics.kt`): `step`, `done`, `limit`, `threshold`, `dragStart`, `hold`, `toggle`, `select` (§2.7).

### 10.2 Componentes (`ui/components`)

| Archivo | Componente | Para qué |
| --- | --- | --- |
| `Rows.kt` | `ItemRow` | La única fila. Inicio: `icon`, `avatarName` (con `icon` como foto) o `leadingIcon`. Final: `checked` (interruptor), `selected` (+ `multiple`), `enterTarget` o `trailing` (verbo). También `subtitleLines`, `enabled`, `secondary` (destructivo), `onLongClick`, `actions` |
| `Rows.kt` | `SectionLabel(text, first, gap)` | Etiqueta de grupo con su aire y `heading()` |
| `Rows.kt` | `SubLabel(text, first)` | Sub-etiqueta dentro de un grupo de ajustes, con `SubGroupGap` y `heading()` |
| `Rows.kt` | `Note`, `AppIcon` | Texto de apoyo alineado con las filas (solo ayuda, nunca subtítulo); icono de app |
| `Avatar.kt` | `Avatar(name, size, photo)` | Persona: foto o iniciales sobre `Fill` |
| `Buttons.kt` | `PrimaryButton`, `TonalButton`, `TextAction(secondary)`, `RoundIconButton(iconSize, container)`, `Chip(icon, appIcon, selected)` | `Chip` con `selected = null` es una salida; con valor, una opción |
| `Fields.kt` | `PillTextField(leadingIcon, maxLines)`, `TitleTextField` | Campo en píldora; nombre editable como título de hoja |
| `Sheet.kt` | `AlisioSheet(onDismiss, expanded)`, `SheetTitle(text, onBack)` | Hoja inferior y su título (con volver en un segundo paso) |
| `PressScale.kt` | `Modifier.pressScale(interactions)`, `Modifier.pressScale(pressed)` | Pulsado de un icono de app sobre el fondo (§2.6): dock, Zonas y Trazo |
| `DrawTrail.kt` | `DrawTrail(points)` | Rastro curvo y afinado del dedo al dibujar una letra (§2.7) |
| `GeminiMark.kt` | `GeminiMark(size)` | La estrella de Gemini en acento, solo en la cabecera de una tarjeta o de la pieza de ofertas (§2.5) |
| `Thread.kt` | `ThreadInk`, `ThreadLine`, `drawThread`, `clockTail` | Pintar el hilo: todas las líneas con una sola sombra, para que no se vean las uniones |
| `WordChoices.kt` | `WordChoices` | Una opción entre varias, escrita sobre el hilo (§4.5) |
| `ThreadSwitch.kt` | `ThreadSwitch` | El interruptor: un nudo en el hilo (§2.6) |
| `FadingEdges.kt` | `fadingTop`, `fadingFoot`, `fadingEdges` | Fundir lo que se desplaza en sus bordes |
| `Preview.kt` | `PreviewChoice`, `Modifier.selectedTile(selected, shape)`, `Modifier.selectedTileSegment(selected, top, bottom)` | Tesela de vista previa; anillo de elegido o de destino; el mismo anillo para una placa pintada por tramos (Resto) |
| `AppPicker.kt` | `AppPicker`, `AppPickerSheet` | Selector de apps genérico (clave, nombre, icono), simple o `multiple`, con grupo fijo `pinned` |
| `UndoBar.kt` | `UndoBar`, `rememberUndoState`, `LocalUndo`, `UndoState.show(message, onUndo)` | Deshacer. La actividad pone una sola barra; las pantallas usan `LocalUndo.current` |
| `Tiles.kt` | `IconLabel(onWallpaper)`, `RowGlyph`, `VectorTileIcon`, `SymbolTileIcon`, `SymbolTileField`, `FolderTileIcon` | Nombre bajo icono; placas con forma de icono (hueco vacío, símbolo y carpeta de pila); el símbolo mientras se escribe |
| `Wallpaper.kt` | `Modifier.wallpaperVeil(dim, lightWallpaper)`, `rememberLightWallpaper()` | Velo único; usa `veilStops` de `core/wallpaper` |
| `UnreadDot.kt`, `Time.kt`, `PinchGesture.kt` | sin cambios | |

En `feature/appmenu`: `AppMenuSheet` es el único Interior de app y lo pinta siempre el Inicio (`HomeScreen(menuRequest)`), también el que piden Zonas y la barra. `DockPlacement` le da los huecos de «Poner en el dock». En `feature/zones`: `ZoneEditSheet(edit, viewModel, onDismiss)` es la hoja de una isla, con su `AppPicker` múltiple; la usan Zonas y los ajustes.

El recorrido del hilo es geometría pura con tests en `core/thread` (`ThreadRoute`, `ThreadBend`, `WordRail`). En `feature/home`, `HomeThread` lo pinta en el Inicio, `ThreadStage` lo lleva de una pantalla a otra y `ClockBlock` coloca la hora y lo que la acompaña.

En `feature/home`: `StackSlotIcon(stack, size)` y `DockSlotIcon(slot, size)` son `internal` y se escalan, para las vistas previas. `HomePreview` es el Inicio en miniatura de los ajustes: compone `NowCard`, `PlayerBar`, `DockRow` y `SearchPill` a tamaño real, y la ventana enseña lo que toca en cada página. La parte visual de un icono del dock es `DockIcon` (`ui/components/Tiles.kt`: icono, punto, marca de deslizar y nombre); `DockItem` solo le añade los gestos.

En `feature/settings`: `SettingsScreen(page, …)` es el marco (ventana con la miniatura, cabecera fija y página); cada página está en su archivo. `DependentSwitch` y `RequirementRow` son la opción que depende de un acceso y la fila que lo pide (con «Permitir» o, si falta otra opción, «Abrir»); `SettingsExample` es el único ejemplo de una opción (§4.10) y `GeminiLink` la fila que abre el panel Gemini en una sección; `AppGrid` y `AppTile`, una rejilla de apps con el aspecto del dock. En `feature/appmenu`, `SwipeTargetSheet` es el selector de destino al deslizar en su propia hoja. `ItemRow` tiene además `titleMark`, `numeral` y `onClickLabel`; `PreviewChoice`, `enabled` y `backdrop`; `Modifier.wallpaperVeil`, `overHome`.

Desviaciones de §6.9 vistas en el emulador: la ventana de la miniatura mide 292 dp (con 220 no caben todas las piezas) y su hora queda en unos 42 sp; la cabecera de cada página va bajo la ventana, sobre el fondo opaco; las teselas del velo pintan el velo sobre un gris de muestra, porque leer el fondo real pide un permiso.

### 10.3 Deshacer ya conectado

`HomeViewModel.clearDockSlot` y `setDockApp` devuelven la orden de deshacer; `dismissNow` devuelve `NowDismissal(silenced, undo)`; `ZonesViewModel.deleteZone` devuelve la orden de deshacer; `AlisioSettings.addPauseFor` repone una pausa.

### 10.4 Vectores

Añadidos en `res/drawable`: `ic_close`, `ic_search`, `ic_settings`, `ic_check`, `ic_drag_indicator`, `ic_keyboard_return`, `ic_calculate`, `ic_contacts`, `ic_auto_awesome`, `ic_stacks`, `ic_swap_horiz`, `ic_palette`, `ic_wallpaper`, `ic_open_in_new`, `ic_help`, `ic_visibility_off`, `ic_home`, `ic_text_fields`, `ic_delete` (borrar isla). «Quitar» (de la pila, dejar vacío un hueco, quitar el destino) usa `ic_close`, la misma cruz que vacía un campo; `ic_delete` queda para lo que se borra de verdad. Se borró `ic_remove`: su guion se leía como el carácter «—». Aún sin uso (y sin ver en pantalla): `ic_wallpaper`, `ic_open_in_new`, `ic_visibility_off`. `ic_home` lo usa el Interior de app cuando falta el rol de inicio (sin ver en pantalla). Fase 7, escenas: `ic_car` e `ic_headphones`; la portada usa `ic_scene` y la Noche `ic_weather_clear_night` (se borraron `ic_bedtime`, duplicado de la luna, e `ic_tune`, sin uso).

### 10.5 Desviaciones de esta guía vistas en el emulador

- Zonas (§6.4): la hoja de una isla no tiene «Guardar»: el nombre se guarda al escribirlo, como el de una pila, y cada app al marcarla. «Crear» solo existe mientras la isla nueva no tiene nombre. «Borrar isla» va en el grupo fijo de arriba del selector, como «Dejar vacío» en el hueco del dock.
- Zonas (§6.4): las celdas de una isla miden 72 dp y se reparten de borde a borde, para que el primer icono caiga en el filo y el último a la misma distancia del otro lado. La lista acaba en la barra de estado: las islas no pasan por debajo de la hora.
- Interior de app (§6.5): con destino elegido, la fila «Al deslizar hacia arriba» enseña el icono del destino en lugar de `ic_swipe_up`. En «Poner en el dock», tocar una pila mete la app en ella en vez de sustituirla; la hoja se cierra y la barra de deshacer dice dónde ha quedado.
- Pausa (§6.6): la cuenta atrás va antes que el icono. Con el icono lo primero, la cuenta apagada dejaba un hueco entre el icono y el título.
- Hoja de una pila (§6.2): mantener una fila de «En esta pila» no abre su Interior (sería una hoja sobre otra). Sí lo abre mantener una app en la pila abierta.
- Hueco del dock (§6.2): «Dejar vacío» va en el grupo fijo de arriba, no al final de la lista: la lista crece desde el buscador y lo que borra queda lejos del pulgar.
- Barra (§6.3): Zonas y los ajustes de Alisio no van a la derecha de las salidas, sino en el extremo del campo mientras está vacío (`PillTextField(emptyActions)`). Tres salidas con icono y dos botones de 48 dp no caben en 384 dp, y las salidas tendrían que pasar a dos líneas.
- Barra (§6.3): el canal principal de WhatsApp va relleno de su verde, no de acento: el dibujo de su llamada es el mismo que el de la llamada normal.
- Barra (§6.3): la lista deja 16 dp arriba y 8 dp abajo, no «la barra de estado más 16 dp»: la pantalla ya descuenta la barra de estado.
- Con escala de fuente 1,3 los nombres del dock se cortan («YouT…»): el hueco mide 60 dp para que el primer icono caiga en el filo.
- Pausa (§6.9): cada app elegida conserva la insignia pequeña con `ic_close` en su esquina. Sin ella, un icono con su nombre parece que abre la app y no que la quita. La ayuda queda en una línea, como pide la guía.
- Interior de app (§6.5): con un acceso directo como destino, la fila enseña el icono propio del acceso si está cargado y, si no, `ic_swipe_up`; nunca el de su app, que repetiría el de la cabecera.
- Zonas (§6.4): las islas usan `Outset` a los dos lados; solo Resto deja a su derecha el ancho del índice. El índice sale solo con Resto a la vista y empieza a su altura; si Resto asoma tan abajo que sus letras no caben a 9 dp, el índice espera a que se desplace (fase 7: antes subía y quedaba encima de las islas de arriba).
