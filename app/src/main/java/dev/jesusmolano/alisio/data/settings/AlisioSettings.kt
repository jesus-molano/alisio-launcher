package dev.jesusmolano.alisio.data.settings

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.jesusmolano.alisio.core.backup.PrefValue
import dev.jesusmolano.alisio.core.backup.acceptedPrefs
import dev.jesusmolano.alisio.core.backup.mergeRestored
import dev.jesusmolano.alisio.core.dock.DEFAULT_DOCK_SLOTS
import dev.jesusmolano.alisio.core.dock.dockLabelsShown
import dev.jesusmolano.alisio.core.dock.normalizeDockSlots
import dev.jesusmolano.alisio.core.gesture.GestureAction
import dev.jesusmolano.alisio.core.gesture.HomeGesture
import dev.jesusmolano.alisio.core.gesture.HomeGestureActions
import dev.jesusmolano.alisio.core.glance.BatteryShow
import dev.jesusmolano.alisio.core.glance.DEFAULT_GLANCE
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.glance.Place
import dev.jesusmolano.alisio.core.glance.formatGlance
import dev.jesusmolano.alisio.core.glance.parseGlance
import dev.jesusmolano.alisio.core.glance.raiseGlance as raisedGlance
import dev.jesusmolano.alisio.core.glance.setGlance as withGlance
import dev.jesusmolano.alisio.core.glance.toggleGlance as toggledGlance
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.icons.PackFallback
import dev.jesusmolano.alisio.core.lock.HIDDEN_LOCK_KEY
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.pause.DEFAULT_PAUSE_SECONDS
import dev.jesusmolano.alisio.core.pause.normalizePauseSeconds
import dev.jesusmolano.alisio.core.people.formatFavorites
import dev.jesusmolano.alisio.core.people.parseFavorites
import dev.jesusmolano.alisio.core.people.toggleFavorite as toggledFavorites
import dev.jesusmolano.alisio.core.scene.MINUTES_PER_DAY
import dev.jesusmolano.alisio.core.scene.NIGHT_DOCK_MAX
import dev.jesusmolano.alisio.core.scene.NightExtras
import dev.jesusmolano.alisio.core.scene.NightIcons
import dev.jesusmolano.alisio.core.scene.NightLook
import dev.jesusmolano.alisio.core.scene.formatCarApps
import dev.jesusmolano.alisio.core.scene.normalizeNightDim
import dev.jesusmolano.alisio.core.scene.parseCarApps
import dev.jesusmolano.alisio.core.scene.reordered
import dev.jesusmolano.alisio.core.scene.toggleCarApp as toggledCarApps
import dev.jesusmolano.alisio.core.search.SearchOutputs
import dev.jesusmolano.alisio.core.search.SearchRecents
import dev.jesusmolano.alisio.core.settings.BUILT_IN_STYLES
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.STYLE_KEYS
import dev.jesusmolano.alisio.core.settings.SavedStyle
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.settings.addStyle as withAddedStyle
import dev.jesusmolano.alisio.core.settings.changedOptions
import dev.jesusmolano.alisio.core.settings.decodeStyles
import dev.jesusmolano.alisio.core.settings.defaultsKeys
import dev.jesusmolano.alisio.core.settings.encodeStyles
import dev.jesusmolano.alisio.core.settings.matchingStyle
import dev.jesusmolano.alisio.core.settings.removeStyle as withoutStyle
import dev.jesusmolano.alisio.core.settings.renameStyle as renamedStyles
import dev.jesusmolano.alisio.core.settings.withStyle
import dev.jesusmolano.alisio.core.settings.withoutKeys
import dev.jesusmolano.alisio.core.theme.CUSTOM_ACCENT
import dev.jesusmolano.alisio.core.theme.DEFAULT_NIGHT_ACCENT
import dev.jesusmolano.alisio.core.theme.FontChoice
import dev.jesusmolano.alisio.core.theme.HapticLevel
import dev.jesusmolano.alisio.core.theme.MonoTint
import dev.jesusmolano.alisio.core.theme.MotionStyle
import dev.jesusmolano.alisio.core.theme.PlateDensity
import dev.jesusmolano.alisio.core.theme.PlateOpacity
import dev.jesusmolano.alisio.core.theme.RECENT_ACCENTS_LIMIT
import dev.jesusmolano.alisio.core.theme.SurfaceTone
import dev.jesusmolano.alisio.core.theme.WALLPAPER_ACCENT
import dev.jesusmolano.alisio.core.theme.formatRecentAccents
import dev.jesusmolano.alisio.core.theme.parseRecentAccents
import dev.jesusmolano.alisio.core.theme.rememberRecentAccent
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.core.time.ClockSize
import dev.jesusmolano.alisio.core.time.ClockWeight
import dev.jesusmolano.alisio.core.time.DateStyle
import dev.jesusmolano.alisio.core.trace.TraceRail
import dev.jesusmolano.alisio.core.zones.RENAMABLE_ZONES
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.core.zones.ZoneOrder
import java.io.IOException
import kotlin.reflect.KClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.dataStore by preferencesDataStore("settings")

/**
 * Lo que se elige en los ajustes de Alisio. Cada función nueva añade aquí sus opciones.
 *
 * @param accent índice del color de acento en la paleta del tema, [CUSTOM_ACCENT] para [customAccent] o
 *   [WALLPAPER_ACCENT] (el de serie) para el que sale del fondo de pantalla.
 * @param customAccent el color propio (ARGB) elegido a mano; se recuerda aunque se vuelva a la paleta.
 * @param recentAccents los últimos colores propios elegidos (de día o de noche), del más nuevo al más
 *   viejo, como mucho [RECENT_ACCENTS_LIMIT].
 * @param font familias de letra de toda la interfaz.
 * @param plateOpacity cuánto tapan el fondo las placas del pie del Inicio.
 * @param assistantPackage app de IA a la que la barra manda las preguntas.
 * @param webSearchPackage app que hace la búsqueda web; `null` es la que elija el sistema.
 * @param nowEnabled si el Inicio enseña la sugerencia de Ahora.
 * @param playerEnabled si el Inicio enseña el reproductor cuando hay algo sonando o en pausa.
 * @param unreadDots si el dock marca con un punto las apps con notificaciones sin leer.
 * @param unreadMuted paquetes cuyo punto está apagado.
 * @param unreadStyle si lo sin leer del dock es un punto o el número de avisos.
 * @param dockPlate si el dock lleva detrás una placa como la de la barra, con su misma opacidad.
 * @param dockGestures si deslizar hacia arriba sobre un icono del dock abre su destino secundario.
 * @param gestureActions qué hace cada gesto asignable del Inicio (dos toques, deslizar abajo,
 *   mantener, pellizcar). De serie, lo de siempre: bloquear, notificaciones, ajustes y Zonas. Bloquear
 *   y notificaciones solo tienen efecto con el servicio de accesibilidad activado.
 * @param zonesLabels si Zonas enseña el nombre debajo de cada icono.
 * @param zonesPlate la opacidad de las islas de Zonas; `null` sigue a la de las placas del Inicio
 *   ([plateOpacity]). De serie, sólida, como siempre.
 * @param zonesIconScale el tamaño de los iconos en Zonas; `null` es el de [iconScale].
 * @param zonesOrder cómo se ordenan las apps dentro de cada isla: por uso (de serie) o de la A a la Z.
 * @param zonesEmptyDev si Dev sale en Zonas aunque esté vacía; con apps sale siempre.
 * @param zoneNames el nombre propio de las islas fijas que el dueño ha renombrado (`RENAMABLE_ZONES`).
 * @param zonesGemini si Zonas ofrece «Ordenar con Gemini»: Nano propone una isla para cada app de
 *   Resto y nada cambia hasta revisarlo y aplicarlo. Depende de [geminiAnswers]; apagado de serie
 *   porque cambia dónde están las apps, aunque solo con un toque y sin salir del teléfono.
 * @param zonesGeminiManual si «Ordenar con Gemini» manda también las apps que el dueño colocó a mano;
 *   entran en la revisión sin marcar.
 * @param zonesGeminiNew si «Ordenar con Gemini» busca además islas nuevas para las apps que no encajan
 *   en ninguna; cada una se acepta o no en la revisión. Encendido de serie: nada se crea sin aceptarlo.
 * @param clipboardActions si la barra mira el portapapeles al abrirse para ofrecer su acción.
 * @param pausedApps paquetes que Alisio abre tras una pausa; vacío, la pausa está apagada.
 * @param pauseSeconds cuánto dura esa pausa.
 * @param contactPhotos si el avatar de una persona es su foto de la agenda; apagado, o si no tiene
 *   foto, son sus iniciales.
 * @param traceRail cuándo se ve el índice de Trazo; con [TraceRail.NEVER] no hay índice.
 * @param traceHoldMenu si en Trazo quedarse quieto sobre una app y soltar abre su Interior; apagado,
 *   soltar siempre abre la app.
 * @param dockSlots cuántos huecos enseña el dock (0 a 8). Los que quedan fuera no se borran.
 * @param dockLabelsChoice lo elegido para los nombres del dock; `null` si nunca se eligió, y
 *   entonces [dockLabels] depende del número de huecos.
 * @param clockFormat 12 o 24 h, o lo que diga el sistema; [clockSize] el tamaño de la hora y
 *   [clockWeight] su grosor.
 * @param clockAlign si la seña del Inicio va en el filo o centrada; [dateStyle] cómo se escribe la
 *   fecha, o si no sale.
 * @param clockApp app que abre tocar la hora; `null` es el reloj que diga el sistema.
 * @param calendarApp app que abre tocar la fecha; `null` es el calendario que diga el sistema.
 * @param plateDensity cuánto aire llevan dentro las placas de Ahora.
 * @param surfaceTone el tono de hojas, ajustes, barra y placas: Grafito (el de siempre) o Negro.
 * @param surfaceTint si placas y superficies llevan un poco del acento elegido.
 * @param monoTint el color de los iconos en estilo Monocromo: blanco (el de siempre) o el acento.
 * @param glance las piezas de la línea bajo la hora, en su orden.
 * @param batteryShow cuándo tiene algo que decir la batería de esa línea.
 * @param weatherPlace la ciudad elegida para el tiempo; `null` es la ubicación aproximada.
 * @param weatherApp app que abre tocar el tiempo; `null` lo busca en la web.
 * @param onboardingSkipped la bienvenida se descartó con «Ahora no»: Alisio se usa sin ser la app de inicio.
 * @param welcomeDone el recorrido de bienvenida ya se vio (o se saltó); se repite desde los ajustes.
 * @param lastBackupAt cuándo se guardó la última copia en un archivo (milisegundos); `null`, nunca.
 *   Es de este teléfono: ni viaja en la copia ni la copia lo pisa.
 * @param liveNow si Ahora enseña lo que está en curso (un viaje, un temporizador) antes que su
 *   sugerencia (docs/IDEAS.md §2.7). Apagado de serie: no se ha probado en el S26.
 * @param liveMuted paquetes cuyo «En curso» no sale nunca en Ahora («No enseñar lo que está en curso
 *   de esta app», desde la hoja del porqué). Viaja en la copia, como la lista de apps que Gemini no lee.
 * @param quickReplies si Ahora ofrece contestar al último mensaje con las respuestas que dan la app
 *   o Android, en chips con plazo para deshacer. Lee el texto del mensaje, en memoria y solo al
 *   volver al Inicio: apagado de serie y no viaja en la copia.
 * @param quickRepliesGroups si también se ofrece en grupos; apagado, contestar a un grupo por error
 *   sale caro. No viaja en la copia.
 * @param quickRepliesGemini si, cuando la app y Android no dan respuestas, la placa ofrece «Sugerir
 *   respuestas»: con un toque, Gemini Nano lee los últimos mensajes en el teléfono y propone tres.
 *   Depende de [quickReplies] y del general [geminiAnswers]; apagado de serie y no viaja en la copia.
 * @param quickRepliesGeminiAuto si las sugiere solo al volver al Inicio, sin toque (decisión D1 del
 *   dueño): siempre en primer plano y una vez por mensaje. Depende de [quickRepliesGemini]; apagado de
 *   serie y no viaja en la copia.
 * @param notificationAiExcluded paquetes cuyos avisos Alisio no lee nunca (respuestas rápidas y lo
 *   que venga con Gemini). Va por paquete: la copia de una app en el perfil de trabajo cuenta igual.
 * @param pauseStats si la pausa dice cuántas veces se ha abierto la app hoy y cuánto tiempo
 *   (docs/IDEAS.md §2.4). Necesita el acceso a uso.
 * @param pauseRing si la cuenta atrás de la pausa lleva, alrededor del icono, un anillo en el acento
 *   que se vacía con ella. Apagado de serie: la pausa de siempre solo enseña la cifra.
 * @param homeNotes si las notas («+ texto» en la barra o compartidas desde otra app) salen bajo la hora.
 * @param noteActions si una nota que lleva fecha («dentista viernes 10») ofrece crear su evento o
 *   poner su alarma con un icono detrás. Solo usa el lector local de la agenda, sin permisos.
 * @param noteActionsGemini si una nota que el lector no entiende pero parece llevar fecha («dentista
 *   el viernes por la mañana») ofrece «Entender con Gemini». Nano solo corre al tocarla, en el
 *   teléfono. Depende de [noteActions] y del general [geminiAnswers]: apagado de serie.
 * @param noteStrikeOnConvert si la nota se tacha (con deshacer) tras abrir su evento o su alarma.
 * @param dayBrief «Tu día»: la primera vuelta al Inicio del día desde las 6:00, una placa con los
 *   eventos de hoy, el tiempo (si su pieza está encendida) y la alarma. Lee el calendario solo en el
 *   teléfono: apagado de serie y no viaja en la copia.
 * @param dayBriefGemini si, al volver al Inicio, Gemini Nano escribe la placa de Tu día en una frase
 *   (decisión D1 del dueño): en primer plano, una vez al día, y sale en la vuelta siguiente; hasta
 *   entonces, o si la frase no casa con los hechos, la plantilla. Depende de [dayBrief] y del general
 *   [geminiAnswers]; apagado de serie y no viaja en la copia.
 * @param phoneCommands si la barra entiende órdenes para el teléfono («linterna», «brillo 40»).
 * @param naturalAgenda si la barra entiende eventos y alarmas con nombre («mañana 9 dentista»,
 *   «alarma 7:30 gimnasio»).
 * @param inlineAnswers si la barra responde al momento unidades, porcentajes, días hasta una fecha y
 *   la hora en otra ciudad («10 km en millas», «hora en tokio»), sin red.
 * @param currencyRates si la barra convierte divisas («50 usd en euros»). Usa la red:
 *   usa la red: pide los tipos del BCE a frankfurter.app, como mucho una vez al día. Apagado de serie
 *   (docs/PLAN.md §7), y sin [inlineAnswers] no hace nada.
 * @param musicSearch si «pon godsmack» busca y pone eso en la app de música, y si se ofrece ponerlo
 *   cuando la barra no encuentra nada. No usa la red de Alisio: lo hace la app de música.
 * @param geminiAnswers si la barra ofrece «Responder aquí con Gemini» y «Resumir con Gemini» para lo
 *   copiado, con Gemini Nano en el propio teléfono: sin red ni clave. Apagado por defecto, y aun
 *   encendido solo pregunta con un toque.
 * @param geminiWeb si antes de responder se busca lo escrito en Google Noticias y en Wikipedia y se le
 *   pasa a Nano con la fecha, para lo que pasa hoy. Es lo único de Gemini que usa la red: apagado por
 *   defecto.
 * @param geminiCommands si la barra ofrece «Entender con Gemini» cuando lo escrito parece una orden que
 *   la agenda no lee: una alarma, un evento o un recordatorio, y también llamar o escribir a alguien o
 *   abrir una app (`intentPrompt(actions = true)`). Depende de [geminiAnswers]; encendido de serie
 *   porque no usa la red ni otros datos, y solo pregunta con un toque.
 * @param geminiClipTools si lo copiado lleva los chips de Nano «Resumir», «Corregir», «Traducir» y
 *   «Reescribir», y si una frase corta copiada da fila (solo para ellos). Depende de [geminiAnswers];
 *   encendido de serie porque es local, como el resumen.
 * @param geminiFindApps si la barra, cuando no encuentra nada, ofrece «Buscar apps que sirvan»: Nano
 *   elige entre las apps instaladas (sin las ocultas) por lo que hacen. Depende de [geminiAnswers];
 *   encendido de serie porque es local, y solo pregunta con un toque: no hay modo automático.
 * @param geminiClipImages si una imagen copiada da la fila «Imagen copiada» con «Describir» y «Sacar
 *   el texto»: Nano la mira en el teléfono, solo al tocar. Depende de [geminiAnswers] y de
 *   [clipboardActions]; apagado de serie porque lee una imagen del dueño, y no viaja en la copia.
 * @param geminiTranslateTo el idioma al que «Traducir» lleva lo que está en el del sistema, como
 *   «fr»; vacío es Automático (`translateTarget`: inglés, o español con el sistema en inglés).
 * @param searchOutputs cuándo enseña la barra sus salidas (el asistente, Web y Play Store).
 * @param searchRecents qué recientes enseña la barra con el campo vacío.
 * @param recentsSkipDock si las apps del dock no salen en esos recientes: ya están a un toque.
 * @param searchKeyboardOnOpen si la barra pide el teclado al abrirse; apagado, lo saca tocar el campo.
 * @param searchHideKeyboardOnScroll si desplazar los resultados hacia los de arriba esconde el
 *   teclado, para ver más; tocar el campo lo vuelve a sacar.
 * @param searchVeil si la barra deja ver el fondo de pantalla a través de un velo
 *   (`AlisioTokens.SearchVeil`); apagado, su fondo es opaco.
 * @param searchAppOptions si la barra hace más que abrir una app: el botón ⋮ de cada fila de app, que
 *   abre su Interior, y las órdenes «desinstalar X» e «info X».
 * @param searchAppShortcuts si bajo la mejor app salen sus accesos propios en chips; aparte del botón
 *   ⋮ para poder quitar uno y dejar el otro.
 * @param searchDial si un teléfono escrito en la barra sale como fila «Llamar al …» con Enter, que
 *   abre el marcador; apagada, Enter vuelve a ser preguntar o buscar en la web.
 * @param drawInitial si dibujar una letra en una zona vacía del Inicio abre la app o la persona más
 *   usada con esa inicial.
 * @param hideStatusBar si Alisio oculta la barra de estado; se ve un momento al deslizar desde arriba.
 * @param motion cómo se mueve Alisio: Sereno (el de siempre) o Expresivo, con muelles.
 * @param clockAnimate si las cifras de la hora que cambian se funden al pasar el minuto; apagado, la
 *   hora salta como siempre.
 * @param haptics cuánto vibra Alisio; se aplica además del ajuste de vibración táctil del sistema,
 *   que manda siempre.
 * @param liveIcons si el calendario, el reloj y la app que suena enseñan en el dock su dato vivo.
 *   Apagado de serie: cambia el icono de marca solo en el dock, y la app debe reconocerse igual en
 *   Zonas, Trazo y la barra; se enciende viéndolo en su tesela.
 * @param dayAccent si el acento pasa del elegido de día a [nightAccent] de noche, con el sol.
 * @param nightAccent el tono de la noche: un índice de la paleta o [CUSTOM_ACCENT] para [customNightAccent].
 * @param customNightAccent el color propio de la noche (ARGB); `null` si nunca se eligió.
 * @param wallpaperRotation si el fondo cambia cada día con una imagen de [wallpaperFolder].
 * @param wallpaperFolder la carpeta elegida (URI de árbol con permiso persistente); `null` sin elegir.
 * @param favoritePeople las personas que salen al abrir la barra, por su clave de persona y en su orden.
 * @param musicApp la app de música elegida (paquete); `null` es «la última que sonó», [lastMusicApp].
 * @param lastMusicApp la última app de música que sonó. No se elige: Alisio la apunta al verla sonar.
 * @param hiddenLock si las apps ocultas y su lista piden la huella o el PIN al abrirse desde Alisio
 *   (`data/lock/AppLock`). Es del teléfono: la copia ni lo lleva ni lo cambia.
 * @param sceneCar si el Inicio pasa a la escena Coche al volver a él con [carDevice] conectado
 *   (`core/scene`). Las escenas vienen apagadas: cambian el Inicio solas, y eso es una excepción a
 *   «Nada cambia de sitio solo» que el dueño enciende a sabiendas (PLAN §3).
 * @param carDevice la dirección Bluetooth del coche; se guarda la dirección y no el nombre, que
 *   cambia si se renombra. [carDeviceName] es solo para enseñarlo, también si ya no está enlazado.
 * @param carApps las apps del dock del coche (claves de app, hasta cuatro); vacío es Maps y la música.
 * @param sceneNight si de [nightFrom] a [nightUntil] (minutos del día; el rango puede cruzar la
 *   medianoche) el Inicio entra en calma, con el aspecto de [nightLook] y [nightHiddenZones] ocultas.
 * @param nightHiddenZones las islas que no se ven en Zonas de noche (`ZoneId.encode()`). Solo cuentan
 *   Dev, las pilas y las propias (`hideableAtNight`).
 * @param nightIcons cómo van los iconos de app de noche; de serie, en grises.
 * @param nightSoftAccent si de noche el acento pasa al tono de la noche apagado; de serie, sí.
 * @param nightDim cuánto oscurece la Noche el fondo de pantalla del Inicio, en % (0…`NIGHT_DIM_MAX`).
 * @param nightHideDots si de noche el dock y Zonas no enseñan los puntos de no leído.
 * @param nightDock si de noche el dock de siempre deja sitio al de la noche ([nightApps]).
 * @param nightApps las apps del dock de la noche (claves de app, hasta cuatro); vacío es el reloj, la
 *   música y una linterna instalada, si las hay.
 * @param nightAlarm si de noche la placa de Ahora enseña la próxima alarma del reloj (sin permiso).
 * @param nightCharge si de noche la placa de Ahora propone «Pon a cargar» con poca batería.
 * @param nightFavoriteMessages si de noche la placa de respuesta solo enseña mensajes de favoritas.
 * @param nightDnd si la Noche enciende «No molestar» al entrar y lo apaga al salir. Usa el acceso a
 *   la política de notificaciones de este teléfono: no viaja en la copia.
 * @param nightDndOurs si el «No molestar» encendido ahora lo encendió la Noche: solo entonces lo apaga
 *   al salir, para no quitar uno que el dueño puso a mano. Estado del teléfono, no una opción.
 * @param sceneHeadphones si, con cualquier audio conectado que no es el coche, el reproductor va
 *   primero y Ahora propone «Reanudar» al poco de conectarlo, sin costumbre previa.
 * @param nowPlace «Sueles abrirla aquí»: cada apertura guarda la celda aproximada (~300 m) donde se
 *   hizo y Ahora sugiere lo que se suele abrir en ese sitio.
 * @param nowNearby «Sitios cercanos»: en la franja de comida o de cena (o con el coche) Ahora propone
 *   dónde comer (o repostar). Para dar el nombre pregunta a OpenStreetMap por la zona de ~300 m.
 * @param nowCallBack «Devolver llamadas»: Ahora lee el registro de llamadas al abrir el Inicio y
 *   propone llamar a un contacto con una llamada perdida o rechazada de las últimas dos horas.
 * @param nowDayPhases «Tu día a lo largo del día»: pasada la mañana, la placa cuenta lo que queda hoy
 *   y, desde las 20:00, lo de mañana. Cuelga de [dayBrief] y lee el calendario al volver al Inicio.
 * @param nowRoute «Ruta al conectar el coche»: con el coche elegido conectado y un evento con lugar en
 *   las próximas tres horas, Ahora ofrece abrir la ruta. Lee el lugar de los eventos del calendario.
 * @param nowClip «Lo copiado»: una dirección o una fecha copiadas salen en Ahora como «Ir a…» o «Crear
 *   evento». Lee el portapapeles al volver al Inicio, una vez por copia (Android lo avisa).
 * @param nowWhyGemini si, al mantener la placa, Gemini Nano dice en una frase por qué la propone.
 *   Cuelga del general [geminiAnswers]; sin el modelo, el motivo de la regla.
 * @param nowClipTools «Lo copiado en el Inicio»: una frase, un texto o una imagen copiados hace poco
 *   salen en Ahora con los chips de Nano, que abren la barra con la tarea. Cuelga de Ahora y de
 *   [geminiClipTools] ([nowClipToolsOn]); lee el portapapeles al volver al Inicio, una vez por copia.
 * @param savedStyles los estilos propios de Aspecto › Mis estilos, sin los de serie ([BUILT_IN_STYLES]).
 */
data class Prefs(
    val iconStyle: IconStyle = IconStyle.Color,
    val accent: Int = WALLPAPER_ACCENT,
    val customAccent: Int? = null,
    val recentAccents: List<Int> = emptyList(),
    val font: FontChoice = FontChoice.PAIR,
    val wallpaperDim: WallpaperDim = WallpaperDim.MEDIUM,
    val plateOpacity: PlateOpacity = PlateOpacity.SOLID,
    val assistantPackage: String = DEFAULT_ASSISTANT,
    val webSearchPackage: String? = null,
    val nowEnabled: Boolean = true,
    val playerEnabled: Boolean = true,
    val unreadDots: Boolean = true,
    val unreadMuted: Set<String> = DEFAULT_UNREAD_MUTED,
    val unreadStyle: UnreadStyle = UnreadStyle.DOT,
    val dockPlate: Boolean = false,
    val dockGestures: Boolean = true,
    val gestureActions: HomeGestureActions = HomeGestureActions(),
    val zonesLabels: Boolean = true,
    val zonesPlate: PlateOpacity? = PlateOpacity.SOLID,
    val zonesIconScale: IconScale? = null,
    val zonesOrder: ZoneOrder = ZoneOrder.USAGE,
    val zonesEmptyDev: Boolean = true,
    val zoneNames: Map<ZoneId, String> = emptyMap(),
    val zonesGemini: Boolean = false,
    val zonesGeminiManual: Boolean = false,
    val zonesGeminiNew: Boolean = true,
    val clipboardActions: Boolean = true,
    val pausedApps: Set<String> = DEFAULT_PAUSED_APPS,
    val pauseSeconds: Int = DEFAULT_PAUSE_SECONDS,
    val contactPhotos: Boolean = true,
    val traceRail: TraceRail = TraceRail.ALWAYS,
    val traceHoldMenu: Boolean = true,
    val dockSlots: Int = DEFAULT_DOCK_SLOTS,
    val dockLabelsChoice: Boolean? = null,
    val clockFormat: ClockFormat = ClockFormat.SYSTEM,
    val clockSize: ClockSize = ClockSize.LARGE,
    val clockWeight: ClockWeight = ClockWeight.LIGHT,
    val clockAlign: ClockAlign = ClockAlign.START,
    val dateStyle: DateStyle = DateStyle.LONG,
    val clockApp: String? = null,
    val calendarApp: String? = null,
    val plateDensity: PlateDensity = PlateDensity.NORMAL,
    val surfaceTone: SurfaceTone = SurfaceTone.GRAPHITE,
    val surfaceTint: Boolean = false,
    val monoTint: MonoTint = MonoTint.LIGHT,
    val glance: List<GlanceItem> = DEFAULT_GLANCE,
    val batteryShow: BatteryShow = BatteryShow.LOW,
    val weatherPlace: Place? = null,
    val weatherApp: String? = null,
    val onboardingSkipped: Boolean = false,
    val welcomeDone: Boolean = false,
    val lastBackupAt: Long? = null,
    val liveNow: Boolean = false,
    val liveMuted: Set<String> = emptySet(),
    val quickReplies: Boolean = false,
    val quickRepliesGroups: Boolean = false,
    val quickRepliesGemini: Boolean = false,
    val quickRepliesGeminiAuto: Boolean = false,
    val notificationAiExcluded: Set<String> = emptySet(),
    val pauseStats: Boolean = true,
    val pauseRing: Boolean = false,
    val homeNotes: Boolean = true,
    val noteActions: Boolean = true,
    val noteActionsGemini: Boolean = false,
    val noteStrikeOnConvert: Boolean = false,
    val dayBrief: Boolean = false,
    val dayBriefGemini: Boolean = false,
    val phoneCommands: Boolean = true,
    val naturalAgenda: Boolean = true,
    val inlineAnswers: Boolean = true,
    val currencyRates: Boolean = false,
    val geminiAnswers: Boolean = false,
    val geminiWeb: Boolean = false,
    val geminiCommands: Boolean = true,
    val geminiClipTools: Boolean = true,
    val geminiFindApps: Boolean = true,
    val geminiClipImages: Boolean = false,
    val geminiTranslateTo: String = "",
    val musicSearch: Boolean = true,
    val searchOutputs: SearchOutputs = SearchOutputs.WHILE_TYPING,
    val searchRecents: SearchRecents = SearchRecents.APPS_AND_PEOPLE,
    val recentsSkipDock: Boolean = false,
    val searchKeyboardOnOpen: Boolean = true,
    val searchHideKeyboardOnScroll: Boolean = false,
    val searchVeil: Boolean = false,
    val searchAppOptions: Boolean = true,
    val searchAppShortcuts: Boolean = true,
    val searchDial: Boolean = true,
    // Apagado de serie: reconocer una letra abre una app al momento, y un arco o un deslizar curvo
    // podría tomarse por letra (IDEAS §0, que no se abra nada sin querer).
    val drawInitial: Boolean = false,
    val liveIcons: Boolean = false,
    val hideStatusBar: Boolean = false,
    val motion: MotionStyle = MotionStyle.SERENE,
    val clockAnimate: Boolean = false,
    val haptics: HapticLevel = HapticLevel.NORMAL,
    val dayAccent: Boolean = false,
    val nightAccent: Int = DEFAULT_NIGHT_ACCENT,
    val customNightAccent: Int? = null,
    val wallpaperRotation: Boolean = false,
    val wallpaperFolder: String? = null,
    val favoritePeople: List<String> = emptyList(),
    val musicApp: String? = null,
    val lastMusicApp: String? = null,
    // Candado de apps ocultas (E11).
    val hiddenLock: Boolean = false,
    // Forma de los iconos (fase 7, E12).
    val iconShape: IconShape = IconShape.ROUNDED,
    val iconScale: IconScale = IconScale.NORMAL,
    // Apps que el paquete de iconos elegido no trae.
    val packFallback: PackFallback = PackFallback.ORIGINAL,
    // Escenas (fase 7).
    val sceneCar: Boolean = false,
    val carDevice: String? = null,
    val carDeviceName: String? = null,
    val carApps: List<String> = emptyList(),
    val sceneNight: Boolean = false,
    val nightFrom: Int = DEFAULT_NIGHT_FROM,
    val nightUntil: Int = DEFAULT_NIGHT_UNTIL,
    val nightHiddenZones: Set<String> = emptySet(),
    val nightIcons: NightIcons = NightIcons.GRAY,
    val nightSoftAccent: Boolean = true,
    val nightDim: Int = 0,
    val nightHideDots: Boolean = false,
    val nightDock: Boolean = false,
    val nightApps: List<String> = emptyList(),
    val nightAlarm: Boolean = false,
    val nightCharge: Boolean = false,
    val nightFavoriteMessages: Boolean = false,
    val nightDnd: Boolean = false,
    val nightDndOurs: Boolean = false,
    val sceneHeadphones: Boolean = false,
    // Reglas de Ahora que usan el sitio o las llamadas. Apagadas de serie: cada una pide su permiso
    // al encenderse y explica qué usa (docs/PLAN.md §7).
    val nowPlace: Boolean = false,
    val nowNearby: Boolean = false,
    val nowCallBack: Boolean = false,
    // Ahora con más vida (N17): cada idea con su interruptor, apagada de serie.
    val nowDayPhases: Boolean = false,
    val nowRoute: Boolean = false,
    val nowClip: Boolean = false,
    val nowWhyGemini: Boolean = false,
    val nowClipTools: Boolean = false,
    val savedStyles: List<SavedStyle> = emptyList()
) {
    /** Si el dock enseña los nombres bajo los iconos ([dockLabelsShown]). */
    val dockLabels: Boolean get() = dockLabelsShown(dockLabelsChoice, dockSlots)

    /** El tiempo o el sol están encendidos sin una ciudad fijada: dependen de la ubicación aproximada. */
    fun usesDeviceLocation(): Boolean =
        weatherPlace == null && (GlanceItem.WEATHER in glance || GlanceItem.SUN in glance)

    /** Hay encendida una escena que depende del audio Bluetooth conectado: sin su permiso no actúa. */
    fun usesBluetoothScene(): Boolean = sceneCar || sceneHeadphones

    /**
     * Alguna opción del Inicio usa Gemini Nano al volver (docs/PLAN.md §8, G4, decisión D1): entonces
     * `onResume` mira si el modelo está, porque sin abrir la barra ni los ajustes su estado sigue en
     * UNKNOWN. Cada una se suma aquí detrás del interruptor general. Las notas no llaman a Nano al
     * volver (solo con un toque), pero necesitan saber si está para enseñar «Entender con Gemini»; las
     * respuestas rápidas, para ofrecer «Sugerir respuestas» y, con su opción, pedirlas al volver; Tu
     * día, para pedir su frase al volver; el porqué de Ahora, para saber si
     * puede pedirlo al mantener la placa (nunca al volver); lo copiado en el Inicio, para ofrecer sus
     * chips solo con el modelo listo.
     */
    fun usesNanoOnHome(): Boolean =
        noteGemini() || quickRepliesNano() || dayBriefNano() || nowWhyNano() || nowClipToolsOn()

    /**
     * Si Tu día pide su frase a Gemini Nano al volver al Inicio: cuelga de Tu día y del general de
     * Gemini. Falta, además, que el modelo esté en el teléfono.
     */
    fun dayBriefNano(): Boolean = dayBrief && geminiAnswers && dayBriefGemini

    /**
     * Si mantener la placa de Ahora pide a Gemini Nano la frase del porqué: cuelga de Ahora y del
     * general de Gemini. Solo con un toque, nunca al volver al Inicio. Falta, además, el modelo.
     */
    fun nowWhyNano(): Boolean = nowEnabled && geminiAnswers && nowWhyGemini

    /** Si Tu día cambia con la franja del día: cuelga de Tu día, que sale aunque Ahora esté apagado. */
    fun dayPhasesOn(): Boolean = dayBrief && nowDayPhases

    /** El aspecto elegido para la escena Noche (Escenas › Noche), junto. */
    fun nightLook(): NightLook = NightLook(nightIcons, nightSoftAccent, nightDim, nightHideDots)

    /** Lo que la Noche hace además del aspecto, para contarlo junto a él (`nightEffects`). */
    fun nightExtras(): NightExtras = NightExtras(nightDock, nightAlarm, nightCharge, nightFavoriteMessages, nightDnd)

    /**
     * Si una nota que el lector no entiende ofrece «Entender con Gemini»: cuelga de las notas, de su
     * icono y del general de Gemini. Falta, además, que el modelo esté en el teléfono.
     */
    fun noteGemini(): Boolean = geminiAnswers && homeNotes && noteActions && noteActionsGemini

    /** Si lo copiado lleva los chips de Nano: cuelgan del general. Falta, además, que el modelo esté. */
    fun clipTools(): Boolean = geminiAnswers && geminiClipTools

    /** Si Ahora ofrece lo copiado con los chips de Nano: cuelga de Ahora y de [clipTools]. */
    fun nowClipToolsOn(): Boolean = nowEnabled && clipTools() && nowClipTools

    /** Si la barra ofrece «Buscar apps que sirvan»: cuelga del general. Falta, además, que el modelo esté. */
    fun findApps(): Boolean = geminiAnswers && geminiFindApps

    /**
     * Si una imagen copiada da su fila en la barra: cuelga del general y de mirar el portapapeles.
     * Falta, además, que el modelo esté y que acepte imágenes (`GeminiNano.imageInput`).
     */
    fun clipImages(): Boolean = geminiAnswers && clipboardActions && geminiClipImages

    /** Si Zonas ofrece «Ordenar con Gemini»: cuelga del general. Falta, además, que el modelo esté. */
    fun zonesSort(): Boolean = geminiAnswers && zonesGemini

    /** La opacidad con la que se pintan las islas de Zonas: la suya o, sin ella, la del Inicio. */
    fun zonesPlateOpacity(): PlateOpacity = zonesPlate ?: plateOpacity

    /** El tamaño de los iconos en Zonas: el suyo o, sin él, el de todos. */
    fun zonesIconSize(): IconScale = zonesIconScale ?: iconScale

    /**
     * Si se ofrecen respuestas rápidas: van en el sitio de Ahora, así que sin Ahora no tienen dónde
     * salir. No cuelgan de Gemini: las respuestas sin Nano salen de la app o de Android.
     */
    fun quickRepliesOn(): Boolean = nowEnabled && quickReplies

    /**
     * Si la placa del mensaje puede pedir respuestas a Gemini Nano: cuelga de las respuestas rápidas y
     * del general de Gemini. Falta, además, que el modelo esté en el teléfono.
     */
    fun quickRepliesNano(): Boolean = quickRepliesOn() && geminiAnswers && quickRepliesGemini

    /** Si las pide solo al volver al Inicio (D1), sin esperar al toque. */
    fun quickRepliesNanoAuto(): Boolean = quickRepliesNano() && quickRepliesGeminiAuto

    /**
     * Las funciones de Gemini Nano que trabajan con lo elegido ahora: su interruptor y todo aquello de
     * lo que cuelga. Una encendida a la que le falta un requisito (Ahora, Tu día…) no cuenta, porque
     * no hace nada. Las cuentan la portada y los enlaces al panel (`geminiCount`).
     */
    fun geminiFeatures(): Set<GeminiFeature> = buildSet {
        if (geminiAnswers && geminiWeb) add(GeminiFeature.WEB)
        if (geminiAnswers && geminiCommands) add(GeminiFeature.COMMANDS)
        if (findApps()) add(GeminiFeature.FIND_APPS)
        if (clipTools()) add(GeminiFeature.CLIP_TOOLS)
        if (clipImages()) add(GeminiFeature.CLIP_IMAGES)
        if (nowClipToolsOn()) add(GeminiFeature.NOW_CLIP_TOOLS)
        if (nowWhyNano()) add(GeminiFeature.NOW_WHY)
        if (dayBriefNano()) add(GeminiFeature.DAY_BRIEF)
        if (quickRepliesNano()) add(GeminiFeature.QUICK_REPLIES)
        if (quickRepliesNanoAuto()) add(GeminiFeature.QUICK_REPLIES_AUTO)
        if (noteGemini()) add(GeminiFeature.NOTES)
        if (zonesSort()) add(GeminiFeature.ZONES)
    }
}

/** X y YouTube llevan pausa de entrada (§3 «Opcional»); si no están instaladas, no pintan nada. */
val DEFAULT_PAUSED_APPS: Set<String> = setOf("com.twitter.android", "com.google.android.youtube")

/** X viene con el punto apagado (§5.5): lo suyo rara vez es algo pendiente de leer. */
val DEFAULT_UNREAD_MUTED: Set<String> = setOf("com.twitter.android")

/** La noche de la escena Noche, de serie: de 23:00 a 7:00. */
const val DEFAULT_NIGHT_FROM = 23 * 60
const val DEFAULT_NIGHT_UNTIL = 7 * 60

/** Claude, el asistente por defecto (§5.3). */
const val DEFAULT_ASSISTANT = "com.anthropic.claude"

/** Cuánto se oscurece el fondo de pantalla en el Inicio: [factor] multiplica la opacidad del velo. */
enum class WallpaperDim(val factor: Float) {
    LIGHT(0.45f),
    MEDIUM(1f),

    // El doble de Medio: arriba 0,76 y en medio 0,60, para que se distinga de Medio a simple vista.
    STRONG(2.0f)
}

/**
 * Los estilos de Aspecto › Mis estilos, cada uno con las [Prefs] que daría aplicarlo (sus teselas lo
 * dibujan), y el que coincide con lo de ahora: `null` es «Estilo propio».
 */
data class StyleChoices(val options: List<Pair<SavedStyle, Prefs>>, val current: SavedStyle?)

/**
 * Lo que haría «De serie» en una página: las opciones que cambiarían (ids del registro, en su orden) y
 * las [Prefs] de antes y de después, para enseñarlas en la hoja que lo confirma.
 */
data class PageDefaults(val changed: List<String>, val before: Prefs, val after: Prefs)

/** Preferencias simples de Alisio (DataStore, §4 del plan). */
class AlisioSettings(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.dataStore

    /** `null` hasta que se lee del disco, para no pintar el Inicio con opciones que no son las elegidas. */
    val prefs: StateFlow<Prefs?> =
        store.data
            // Un archivo de preferencias ilegible no puede dejar el Inicio sin iconos: se usan los valores por defecto.
            .catch { emit(emptyPreferences()) }
            .map { stored ->
                try {
                    read(stored)
                } catch (e: ClassCastException) {
                    // Un valor con otro tipo del que se lee (de un archivo de otra versión) cerraría
                    // Alisio en cada arranque: se borra y, mientras, valen los valores por defecto.
                    Log.w(TAG, "Hay preferencias con un tipo que no es el suyo", e)
                    dropMistyped()
                    read(emptyPreferences())
                }
            }
            .stateIn(scope, SharingStarted.Eagerly, null)

    private fun read(stored: Preferences): Prefs = Prefs(
        iconStyle = IconStyle.parse(stored[ICON_STYLE]),
        // Sin acento guardado, el del fondo de pantalla; uno que el dueño ya eligió se respeta.
        accent = stored[ACCENT] ?: WALLPAPER_ACCENT,
        customAccent = stored[CUSTOM_ACCENT_COLOR],
        recentAccents = parseRecentAccents(stored[RECENT_ACCENTS]),
        font = FontChoice.parse(stored[FONT]),
        dockLabelsChoice = stored[DOCK_LABELS],
        wallpaperDim =
            WallpaperDim.entries.getOrElse(stored[WALLPAPER_DIM] ?: WallpaperDim.MEDIUM.ordinal) {
                WallpaperDim.MEDIUM
            },
        plateOpacity = PlateOpacity.entries.getOrElse(stored[PLATE_OPACITY] ?: 0) { PlateOpacity.SOLID },
        assistantPackage = stored[ASSISTANT] ?: DEFAULT_ASSISTANT,
        webSearchPackage = stored[WEB_SEARCH],
        nowEnabled = stored[NOW_ENABLED] ?: true,
        playerEnabled = stored[PLAYER_ENABLED] ?: true,
        unreadDots = stored[UNREAD_DOTS] ?: true,
        unreadMuted = stored[UNREAD_MUTED] ?: DEFAULT_UNREAD_MUTED,
        unreadStyle = UnreadStyle.parse(stored[UNREAD_STYLE]),
        dockPlate = stored[DOCK_PLATE] ?: false,
        dockGestures = stored[DOCK_GESTURES] ?: true,
        gestureActions = storedGestureActions(stored),
        zonesLabels = stored[ZONES_LABELS] ?: true,
        // Sin valor, sólida (lo de siempre); FOLLOW_HOME_PLATE es seguir al Inicio.
        zonesPlate =
            when (val plate = stored[ZONES_PLATE]) {
                null -> PlateOpacity.SOLID
                FOLLOW_HOME_PLATE -> null
                else -> PlateOpacity.entries.getOrElse(plate) { PlateOpacity.SOLID }
            },
        zonesIconScale = stored[ZONES_ICON_SCALE]?.let { id -> IconScale.entries.firstOrNull { it.id == id } },
        zonesOrder = ZoneOrder.parse(stored[ZONES_ORDER]),
        zonesEmptyDev = stored[ZONES_EMPTY_DEV] ?: true,
        zoneNames =
            RENAMABLE_ZONES.mapNotNull { zone ->
                stored[zoneNameKey(zone)]?.takeIf { it.isNotBlank() }?.let { zone to it }
            }
                .toMap(),
        zonesGemini = stored[ZONES_GEMINI] ?: false,
        zonesGeminiManual = stored[ZONES_GEMINI_MANUAL] ?: false,
        zonesGeminiNew = stored[ZONES_GEMINI_NEW] ?: true,
        clipboardActions = stored[CLIPBOARD_ACTIONS] ?: true,
        pausedApps = stored[PAUSED_APPS] ?: DEFAULT_PAUSED_APPS,
        pauseSeconds = normalizePauseSeconds(stored[PAUSE_SECONDS_KEY]),
        contactPhotos = stored[CONTACT_PHOTOS] ?: true,
        traceRail = TraceRail.parse(stored[TRACE_RAIL]),
        traceHoldMenu = stored[TRACE_HOLD_MENU] ?: true,
        dockSlots = normalizeDockSlots(stored[DOCK_SLOTS]),
        clockFormat = ClockFormat.parse(stored[CLOCK_FORMAT]),
        clockSize = ClockSize.parse(stored[CLOCK_SIZE]),
        clockWeight = ClockWeight.parse(stored[CLOCK_WEIGHT]),
        clockAlign = ClockAlign.parse(stored[CLOCK_ALIGN]),
        dateStyle = DateStyle.parse(stored[DATE_STYLE]),
        clockApp = stored[CLOCK_APP],
        calendarApp = stored[CALENDAR_APP],
        plateDensity = PlateDensity.parse(stored[PLATE_DENSITY]),
        surfaceTone = SurfaceTone.parse(stored[SURFACE_TONE]),
        surfaceTint = stored[SURFACE_TINT] ?: false,
        monoTint = MonoTint.parse(stored[MONO_TINT]),
        glance = parseGlance(stored[GLANCE]),
        batteryShow = BatteryShow.parse(stored[BATTERY_SHOW]),
        weatherPlace = storedPlace(stored),
        weatherApp = stored[WEATHER_APP],
        onboardingSkipped = stored[ONBOARDING_SKIPPED] ?: false,
        welcomeDone = stored[WELCOME_DONE] ?: false,
        lastBackupAt = stored[LAST_BACKUP],
        liveNow = stored[LIVE_NOW] ?: false,
        liveMuted = stored[LIVE_MUTED] ?: emptySet(),
        quickReplies = stored[QUICK_REPLIES] ?: false,
        quickRepliesGroups = stored[QUICK_REPLIES_GROUPS] ?: false,
        quickRepliesGemini = stored[QUICK_REPLIES_GEMINI] ?: false,
        quickRepliesGeminiAuto = stored[QUICK_REPLIES_GEMINI_AUTO] ?: false,
        notificationAiExcluded = stored[NOTIFICATION_AI_EXCLUDED] ?: emptySet(),
        pauseStats = stored[PAUSE_STATS] ?: true,
        pauseRing = stored[PAUSE_RING] ?: false,
        homeNotes = stored[HOME_NOTES] ?: true,
        noteActions = stored[NOTE_ACTIONS] ?: true,
        noteActionsGemini = stored[NOTE_ACTIONS_GEMINI] ?: false,
        noteStrikeOnConvert = stored[NOTE_STRIKE_ON_CONVERT] ?: false,
        dayBrief = stored[DAY_BRIEF] ?: false,
        dayBriefGemini = stored[DAY_BRIEF_GEMINI] ?: false,
        phoneCommands = stored[PHONE_COMMANDS] ?: true,
        naturalAgenda = stored[NATURAL_AGENDA] ?: true,
        inlineAnswers = stored[INLINE_ANSWERS] ?: true,
        currencyRates = stored[CURRENCY_RATES] ?: false,
        geminiAnswers = stored[GEMINI_ANSWERS] ?: false,
        geminiWeb = stored[GEMINI_WEB] ?: false,
        geminiCommands = stored[GEMINI_COMMANDS] ?: true,
        geminiClipTools = stored[GEMINI_CLIP_TOOLS] ?: true,
        geminiFindApps = stored[GEMINI_FIND_APPS] ?: true,
        geminiClipImages = stored[GEMINI_CLIP_IMAGES] ?: false,
        geminiTranslateTo = stored[GEMINI_TRANSLATE_TO] ?: "",
        musicSearch = stored[MUSIC_SEARCH] ?: true,
        searchOutputs = SearchOutputs.parse(stored[SEARCH_OUTPUTS]),
        searchRecents = SearchRecents.parse(stored[SEARCH_RECENTS]),
        recentsSkipDock = stored[RECENTS_SKIP_DOCK] ?: false,
        searchKeyboardOnOpen = stored[SEARCH_KEYBOARD_ON_OPEN] ?: true,
        searchHideKeyboardOnScroll = stored[SEARCH_HIDE_KEYBOARD_ON_SCROLL] ?: false,
        searchVeil = stored[SEARCH_VEIL] ?: false,
        searchAppOptions = stored[SEARCH_APP_OPTIONS] ?: true,
        searchAppShortcuts = stored[SEARCH_APP_SHORTCUTS] ?: true,
        searchDial = stored[SEARCH_DIAL] ?: true,
        drawInitial = stored[DRAW_INITIAL] ?: false,
        liveIcons = stored[LIVE_ICONS] ?: false,
        hideStatusBar = stored[HIDE_STATUS_BAR] ?: false,
        motion = MotionStyle.parse(stored[MOTION]),
        clockAnimate = stored[CLOCK_ANIMATE] ?: false,
        haptics = HapticLevel.parse(stored[HAPTICS]),
        dayAccent = stored[DAY_ACCENT] ?: false,
        nightAccent = stored[NIGHT_ACCENT] ?: DEFAULT_NIGHT_ACCENT,
        customNightAccent = stored[CUSTOM_NIGHT_ACCENT],
        wallpaperRotation = stored[WALLPAPER_ROTATION] ?: false,
        wallpaperFolder = stored[WALLPAPER_FOLDER],
        favoritePeople = parseFavorites(stored[FAVORITE_PEOPLE]),
        musicApp = stored[MUSIC_APP],
        lastMusicApp = stored[LAST_MUSIC_APP],
        // Candado de apps ocultas (E11).
        hiddenLock = stored[HIDDEN_LOCK] ?: false,
        iconShape = IconShape.parse(stored[ICON_SHAPE]),
        iconScale = IconScale.parse(stored[ICON_SCALE]),
        packFallback = PackFallback.parse(stored[PACK_FALLBACK]),
        // Escenas.
        sceneCar = stored[SCENE_CAR] ?: false,
        carDevice = stored[CAR_DEVICE],
        carDeviceName = stored[CAR_DEVICE_NAME],
        carApps = parseCarApps(stored[CAR_APPS]),
        sceneNight = stored[SCENE_NIGHT] ?: false,
        nightFrom = stored[NIGHT_FROM]?.takeIf { it in 0 until MINUTES_PER_DAY } ?: DEFAULT_NIGHT_FROM,
        nightUntil = stored[NIGHT_UNTIL]?.takeIf { it in 0 until MINUTES_PER_DAY } ?: DEFAULT_NIGHT_UNTIL,
        nightHiddenZones = stored[NIGHT_HIDDEN_ZONES].orEmpty(),
        nightIcons = NightIcons.parse(stored[NIGHT_ICONS]),
        nightSoftAccent = stored[NIGHT_SOFT_ACCENT] ?: true,
        nightDim = normalizeNightDim(stored[NIGHT_DIM]),
        nightHideDots = stored[NIGHT_HIDE_DOTS] ?: false,
        nightDock = stored[NIGHT_DOCK] ?: false,
        nightApps = parseCarApps(stored[NIGHT_APPS]),
        nightAlarm = stored[NIGHT_ALARM] ?: false,
        nightCharge = stored[NIGHT_CHARGE] ?: false,
        nightFavoriteMessages = stored[NIGHT_FAVORITE_MESSAGES] ?: false,
        nightDnd = stored[NIGHT_DND] ?: false,
        nightDndOurs = stored[NIGHT_DND_OURS] ?: false,
        sceneHeadphones = stored[SCENE_HEADPHONES] ?: false,
        nowPlace = stored[NOW_PLACE] ?: false,
        nowNearby = stored[NOW_NEARBY] ?: false,
        nowCallBack = stored[NOW_CALL_BACK] ?: false,
        nowDayPhases = stored[NOW_DAY_PHASES] ?: false,
        nowRoute = stored[NOW_ROUTE] ?: false,
        nowClip = stored[NOW_CLIP] ?: false,
        nowWhyGemini = stored[NOW_WHY_GEMINI] ?: false,
        nowClipTools = stored[NOW_CLIP_TOOLS] ?: false,
        savedStyles = decodeStyles(stored[SAVED_STYLES])
    )

    /** Borra las claves guardadas con un tipo distinto del que Alisio espera para ellas. */
    private fun dropMistyped() = write { prefs ->
        prefs.asMap()
            .filter { (key, value) -> !hasExpectedType(key.name, value.toPrefValue()) }
            .keys
            .forEach { prefs.remove(it) }
    }

    /** Aparte de [prefs] para que los iconos solo se vuelvan a dibujar cuando cambia su estilo. */
    val iconStyle: StateFlow<IconStyle?> =
        prefs.map { it?.iconStyle }.stateIn(scope, SharingStarted.Eagerly, null)

    /**
     * Aparte de [prefs] para el dock: cuántos huecos se enseñan. Hasta leer el disco, los de por
     * defecto; el Inicio no se pinta antes de tener las preferencias.
     */
    val dockSlots: StateFlow<Int> =
        prefs.map { it?.dockSlots ?: DEFAULT_DOCK_SLOTS }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, DEFAULT_DOCK_SLOTS)

    /**
     * Aparte de [prefs] para las sesiones multimedia: si hay que escucharlas; `null` hasta leer el
     * disco, para que `MediaSessions.ready` distinga «aún no se sabe» de «no hay que escuchar». Las
     * escucha el reproductor y también la pieza «Música», que solo sale cuando no suena nada.
     */
    val mediaWanted: StateFlow<Boolean?> =
        prefs.map { it?.let { prefs -> prefs.playerEnabled || GlanceItem.MUSIC in prefs.glance } }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, null)

    /** Si el Inicio enseña el reproductor; `null` hasta leer el disco. Lo usa Ahora para no repetirlo. */
    val playerEnabled: StateFlow<Boolean?> =
        prefs.map { it?.playerEnabled }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    /** Si el Inicio enseña Ahora; `null` hasta leer el disco. Lo usa el tic de minuto de la placa. */
    val nowEnabled: StateFlow<Boolean?> =
        prefs.map { it?.nowEnabled }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    /** Si Ahora enseña lo que está en curso antes que la sugerencia; `null` hasta leer el disco. */
    val liveNowEnabled: StateFlow<Boolean?> =
        prefs.map { it?.liveNow }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    /** La app de música elegida a mano: solo esa gana a otros audios en el reproductor. */
    val chosenMusicApp: StateFlow<String?> =
        prefs.map { it?.musicApp }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    fun setIconStyle(style: IconStyle) = write { it[ICON_STYLE] = style.id }

    // Forma de los iconos (E12). Aparte de [prefs], como [iconStyle]: los iconos solo se vuelven a
    // dibujar cuando cambia la forma, no con cada preferencia.
    val iconShape: StateFlow<IconShape?> =
        prefs.map { it?.iconShape }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    fun setIconShape(shape: IconShape) = write { it[ICON_SHAPE] = shape.id }

    fun setIconScale(scale: IconScale) = write { it[ICON_SCALE] = scale.id }

    /**
     * La escala a la que se dibujan los bitmaps de las apps: la mayor entre la de todos y la de Zonas
     * (`Prefs.zonesIconSize`), para que Zonas con iconos más grandes no los amplíe borrosos. Aparte de
     * [prefs], como la forma: cambiarla vuelve a dibujar las apps, y nada más debe hacerlo.
     */
    val iconRenderScale: StateFlow<IconScale?> =
        prefs
            .map { prefs -> prefs?.let { maxOf(it.iconScale, it.zonesIconSize(), compareBy(IconScale::factor)) } }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, null)

    // Apps fuera del paquete de iconos. Aparte de [prefs] por lo mismo: cambia el dibujo de las apps.
    val packFallback: StateFlow<PackFallback?> =
        prefs.map { it?.packFallback }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    fun setPackFallback(fallback: PackFallback) = write { it[PACK_FALLBACK] = fallback.id }

    fun setAccent(index: Int) {
        accentDraft.value = null
        write { it[ACCENT] = index }
    }

    /**
     * Elige un acento fijo y apaga el del día, en una sola escritura: con el del día encendido, el
     * acento elegido no se vería. Repetirla no cambia nada (no conmuta).
     */
    fun chooseFixedAccent(index: Int) {
        accentDraft.value = null
        write {
            it[ACCENT] = index
            it[DAY_ACCENT] = false
        }
    }

    /**
     * El color que se está eligiendo a mano y aún no se ha soltado: el tema lo pinta en el acto (la
     * miniatura del Inicio y la página cambian con el dedo) sin escribir en el disco a cada paso.
     * Solo en memoria; `null` es «lo guardado».
     */
    val accentDraft = MutableStateFlow<Int?>(null)

    /** Guarda el color propio y lo elige como acento. */
    fun setCustomAccent(argb: Int) = write {
        it[CUSTOM_ACCENT_COLOR] = argb
        it[ACCENT] = CUSTOM_ACCENT
    }

    /** Pone [argb] el primero de los colores recientes del editor del acento. */
    fun rememberAccent(argb: Int) = write {
        it[RECENT_ACCENTS] = formatRecentAccents(rememberRecentAccent(parseRecentAccents(it[RECENT_ACCENTS]), argb))
    }

    fun setFont(font: FontChoice) = write { it[FONT] = font.id }

    fun setTraceRail(rail: TraceRail) = write { it[TRACE_RAIL] = rail.id }

    fun setTraceHoldMenu(on: Boolean) = write { it[TRACE_HOLD_MENU] = on }

    /** Vuelve a poner la pausa a una app, al deshacer haberla quitado. */
    fun addPauseFor(packageName: String) = write {
        it[PAUSED_APPS] =
            (it[PAUSED_APPS] ?: DEFAULT_PAUSED_APPS) + packageName
    }

    /** Desde aquí los nombres del dock no dependen del número de huecos: los ha elegido el dueño. */
    fun setDockLabels(shown: Boolean) = write { it[DOCK_LABELS] = shown }

    fun setDockSlots(count: Int) = write { it[DOCK_SLOTS] = normalizeDockSlots(count) }

    fun setDockPlate(on: Boolean) = write { it[DOCK_PLATE] = on }

    fun setUnreadStyle(style: UnreadStyle) = write { it[UNREAD_STYLE] = style.id }

    fun setClockFormat(format: ClockFormat) = write { it[CLOCK_FORMAT] = format.id }

    fun setClockSize(size: ClockSize) = write { it[CLOCK_SIZE] = size.id }

    fun setClockWeight(weight: ClockWeight) = write { it[CLOCK_WEIGHT] = weight.id }

    fun setClockAlign(align: ClockAlign) = write { it[CLOCK_ALIGN] = align.id }

    fun setDateStyle(style: DateStyle) = write { it[DATE_STYLE] = style.id }

    /** `null` vuelve al reloj que diga el sistema. */
    fun setClockApp(packageName: String?) = write {
        if (packageName == null) it.remove(CLOCK_APP) else it[CLOCK_APP] = packageName
    }

    /** `null` vuelve al calendario que diga el sistema. */
    fun setCalendarApp(packageName: String?) = write {
        if (packageName == null) it.remove(CALENDAR_APP) else it[CALENDAR_APP] = packageName
    }

    fun setPlateDensity(density: PlateDensity) = write { it[PLATE_DENSITY] = density.id }

    fun setSurfaceTone(tone: SurfaceTone) = write { it[SURFACE_TONE] = tone.id }

    fun toggleSurfaceTint() = write { it[SURFACE_TINT] = !(it[SURFACE_TINT] ?: false) }

    // Aparte de [prefs], como [iconStyle]: cambiarlo vuelve a dibujar los iconos, y nada más debe hacerlo.
    val monoTint: StateFlow<MonoTint?> =
        prefs.map { it?.monoTint }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, null)

    fun setMonoTint(tint: MonoTint) = write { it[MONO_TINT] = tint.id }

    /** El orden nuevo se decide dentro de la escritura: dos toques seguidos no pisan el mismo valor. */
    fun toggleGlance(item: GlanceItem) = write {
        it[GLANCE] = formatGlance(toggledGlance(parseGlance(it[GLANCE]), item))
    }

    /** Como [toggleGlance], para varias piezas a la vez y con el estado final dado (la bienvenida). */
    fun setGlance(targets: List<GlanceItem>, on: Boolean) = write {
        it[GLANCE] = formatGlance(withGlance(parseGlance(it[GLANCE]), targets, on))
    }

    fun raiseGlance(item: GlanceItem) = write { it[GLANCE] = formatGlance(raisedGlance(parseGlance(it[GLANCE]), item)) }

    fun setBatteryShow(show: BatteryShow) = write { it[BATTERY_SHOW] = show.id }

    /** `null` vuelve a la ubicación aproximada. */
    fun setWeatherPlace(place: Place?) = write {
        if (place == null) {
            it.remove(WEATHER_CITY)
            it.remove(WEATHER_REGION)
            it.remove(WEATHER_LATITUDE)
            it.remove(WEATHER_LONGITUDE)
        } else {
            it[WEATHER_CITY] = place.name
            if (place.region == null) it.remove(WEATHER_REGION) else it[WEATHER_REGION] = place.region
            it[WEATHER_LATITUDE] = place.latitude
            it[WEATHER_LONGITUDE] = place.longitude
        }
    }

    /** `null` vuelve a «la última que sonó». */
    fun setMusicApp(packageName: String?) = write {
        if (packageName == null) it.remove(MUSIC_APP) else it[MUSIC_APP] = packageName
    }

    /** Solo escribe si cambia: se llama cada vez que una app de música empieza a sonar. */
    fun setLastMusicApp(packageName: String) = write {
        if (it[LAST_MUSIC_APP] != packageName) it[LAST_MUSIC_APP] = packageName
    }

    fun setWeatherApp(packageName: String?) = write {
        if (packageName == null) it.remove(WEATHER_APP) else it[WEATHER_APP] = packageName
    }

    fun toggleDockGestures() = write { it[DOCK_GESTURES] = !(it[DOCK_GESTURES] ?: true) }

    /** Elige lo que hace [gesture] en el Inicio. */
    fun setGestureAction(gesture: HomeGesture, action: GestureAction) = write { it[gestureKey(gesture)] = action.id }

    fun toggleZonesLabels() = write { it[ZONES_LABELS] = !(it[ZONES_LABELS] ?: true) }

    /** La opacidad de las islas; `null` las hace seguir a las placas del Inicio. */
    fun setZonesPlate(opacity: PlateOpacity?) = write { it[ZONES_PLATE] = opacity?.ordinal ?: FOLLOW_HOME_PLATE }

    /** El tamaño de los iconos en Zonas; `null` vuelve al de todos. */
    fun setZonesIconScale(scale: IconScale?) = write {
        if (scale == null) it.remove(ZONES_ICON_SCALE) else it[ZONES_ICON_SCALE] = scale.id
    }

    fun setZonesOrder(order: ZoneOrder) = write { it[ZONES_ORDER] = order.id }

    fun setZonesEmptyDev(shown: Boolean) = write { it[ZONES_EMPTY_DEV] = shown }

    /** Renombra una isla fija; un nombre en blanco le devuelve el de serie. Las demás islas no se tocan. */
    fun setZoneName(zone: ZoneId, name: String) {
        if (zone !in RENAMABLE_ZONES) return
        val clean = name.trim()
        write { if (clean.isEmpty()) it.remove(zoneNameKey(zone)) else it[zoneNameKey(zone)] = clean }
    }

    fun toggleZonesGemini() = write { it[ZONES_GEMINI] = !(it[ZONES_GEMINI] ?: false) }

    fun setZonesGeminiManual(on: Boolean) = write { it[ZONES_GEMINI_MANUAL] = on }

    fun setZonesGeminiNew(on: Boolean) = write { it[ZONES_GEMINI_NEW] = on }

    fun toggleClipboardActions() = write { it[CLIPBOARD_ACTIONS] = !(it[CLIPBOARD_ACTIONS] ?: true) }

    fun setWallpaperDim(dim: WallpaperDim) = write { it[WALLPAPER_DIM] = dim.ordinal }

    fun setPlateOpacity(opacity: PlateOpacity) = write { it[PLATE_OPACITY] = opacity.ordinal }

    fun toggleNow() = write { it[NOW_ENABLED] = !(it[NOW_ENABLED] ?: true) }

    fun togglePlayer() = write { it[PLAYER_ENABLED] = !(it[PLAYER_ENABLED] ?: true) }

    fun toggleUnreadDots() = write { it[UNREAD_DOTS] = !(it[UNREAD_DOTS] ?: true) }

    /** Enciende o apaga el punto de una app. Mientras no se toque ninguno valen los apagados por defecto. */
    fun toggleUnreadFor(packageName: String) = write {
        val muted = it[UNREAD_MUTED] ?: DEFAULT_UNREAD_MUTED
        it[UNREAD_MUTED] = if (packageName in muted) muted - packageName else muted + packageName
    }

    /** Pone o quita la pausa de una app. Mientras no se toque ninguna valen las de por defecto. */
    fun togglePauseFor(packageName: String) = write {
        val paused = it[PAUSED_APPS] ?: DEFAULT_PAUSED_APPS
        it[PAUSED_APPS] = if (packageName in paused) paused - packageName else paused + packageName
    }

    fun setPauseSeconds(seconds: Int) = write { it[PAUSE_SECONDS_KEY] = seconds }

    fun toggleContactPhotos() = write { it[CONTACT_PHOTOS] = !(it[CONTACT_PHOTOS] ?: true) }

    fun toggleLiveNow() = write { it[LIVE_NOW] = !(it[LIVE_NOW] ?: false) }

    /** Deja de enseñar en Ahora lo que está en curso de una app ([muted]), o vuelve a enseñarlo. */
    fun setLiveMuted(packageName: String, muted: Boolean) = write {
        val current = it[LIVE_MUTED] ?: emptySet()
        it[LIVE_MUTED] = if (muted) current + packageName else current - packageName
    }

    fun toggleQuickReplies() = write { it[QUICK_REPLIES] = !(it[QUICK_REPLIES] ?: false) }

    fun toggleQuickRepliesGroups() = write { it[QUICK_REPLIES_GROUPS] = !(it[QUICK_REPLIES_GROUPS] ?: false) }

    fun toggleQuickRepliesGemini() = write { it[QUICK_REPLIES_GEMINI] = !(it[QUICK_REPLIES_GEMINI] ?: false) }

    fun toggleQuickRepliesGeminiAuto() = write {
        it[QUICK_REPLIES_GEMINI_AUTO] = !(it[QUICK_REPLIES_GEMINI_AUTO] ?: false)
    }

    /** Deja de leer los avisos de una app, o vuelve a leerlos. */
    fun toggleNotificationAiExcluded(packageName: String) = write {
        val excluded = it[NOTIFICATION_AI_EXCLUDED] ?: emptySet()
        it[NOTIFICATION_AI_EXCLUDED] = if (packageName in excluded) excluded - packageName else excluded + packageName
    }

    /** Lo mismo con el valor explícito: el deshacer de la hoja del porqué no puede depender del estado. */
    fun setNotificationAiExcluded(packageName: String, excluded: Boolean) = write {
        val current = it[NOTIFICATION_AI_EXCLUDED] ?: emptySet()
        it[NOTIFICATION_AI_EXCLUDED] = if (excluded) current + packageName else current - packageName
    }

    fun toggleHideStatusBar() = write { it[HIDE_STATUS_BAR] = !(it[HIDE_STATUS_BAR] ?: false) }

    fun setMotion(style: MotionStyle) = write { it[MOTION] = style.id }

    fun setClockAnimate(animate: Boolean) = write { it[CLOCK_ANIMATE] = animate }

    fun setHaptics(level: HapticLevel) = write { it[HAPTICS] = level.id }

    fun setPauseStats(shown: Boolean) = write { it[PAUSE_STATS] = shown }

    fun setPauseRing(shown: Boolean) = write { it[PAUSE_RING] = shown }

    fun toggleHomeNotes() = write { it[HOME_NOTES] = !(it[HOME_NOTES] ?: true) }

    fun toggleNoteActions() = write { it[NOTE_ACTIONS] = !(it[NOTE_ACTIONS] ?: true) }

    fun toggleNoteActionsGemini() = write { it[NOTE_ACTIONS_GEMINI] = !(it[NOTE_ACTIONS_GEMINI] ?: false) }

    fun toggleNoteStrikeOnConvert() = write { it[NOTE_STRIKE_ON_CONVERT] = !(it[NOTE_STRIKE_ON_CONVERT] ?: false) }

    /** Enciende o apaga Tu día. Al apagarlo, `HomeViewModel` borra la placa guardada. */
    fun setDayBrief(on: Boolean) = write { it[DAY_BRIEF] = on }

    fun toggleDayBriefGemini() = write { it[DAY_BRIEF_GEMINI] = !(it[DAY_BRIEF_GEMINI] ?: false) }

    fun toggleNowDayPhases() = write { it[NOW_DAY_PHASES] = !(it[NOW_DAY_PHASES] ?: false) }

    fun setNowRoute(on: Boolean) = write { it[NOW_ROUTE] = on }

    fun toggleNowClip() = write { it[NOW_CLIP] = !(it[NOW_CLIP] ?: false) }

    fun toggleNowWhyGemini() = write { it[NOW_WHY_GEMINI] = !(it[NOW_WHY_GEMINI] ?: false) }

    fun toggleNowClipTools() = write { it[NOW_CLIP_TOOLS] = !(it[NOW_CLIP_TOOLS] ?: false) }

    fun togglePhoneCommands() = write { it[PHONE_COMMANDS] = !(it[PHONE_COMMANDS] ?: true) }

    fun toggleNaturalAgenda() = write { it[NATURAL_AGENDA] = !(it[NATURAL_AGENDA] ?: true) }

    fun toggleInlineAnswers() = write { it[INLINE_ANSWERS] = !(it[INLINE_ANSWERS] ?: true) }

    fun toggleCurrencyRates() = write { it[CURRENCY_RATES] = !(it[CURRENCY_RATES] ?: false) }

    fun toggleGeminiAnswers() = write { it[GEMINI_ANSWERS] = !(it[GEMINI_ANSWERS] ?: false) }

    fun toggleGeminiWeb() = write { it[GEMINI_WEB] = !(it[GEMINI_WEB] ?: false) }

    fun toggleGeminiCommands() = write { it[GEMINI_COMMANDS] = !(it[GEMINI_COMMANDS] ?: true) }

    fun toggleGeminiClipTools() = write { it[GEMINI_CLIP_TOOLS] = !(it[GEMINI_CLIP_TOOLS] ?: true) }

    fun toggleGeminiFindApps() = write { it[GEMINI_FIND_APPS] = !(it[GEMINI_FIND_APPS] ?: true) }

    fun toggleGeminiClipImages() = write { it[GEMINI_CLIP_IMAGES] = !(it[GEMINI_CLIP_IMAGES] ?: false) }

    fun setGeminiTranslateTo(language: String) = write {
        if (language.isEmpty()) it.remove(GEMINI_TRANSLATE_TO) else it[GEMINI_TRANSLATE_TO] = language
    }

    fun toggleMusicSearch() = write { it[MUSIC_SEARCH] = !(it[MUSIC_SEARCH] ?: true) }

    fun setSearchOutputs(outputs: SearchOutputs) = write { it[SEARCH_OUTPUTS] = outputs.id }

    fun setSearchRecents(recents: SearchRecents) = write { it[SEARCH_RECENTS] = recents.id }

    fun toggleRecentsSkipDock() = write { it[RECENTS_SKIP_DOCK] = !(it[RECENTS_SKIP_DOCK] ?: false) }

    fun toggleSearchKeyboardOnOpen() = write { it[SEARCH_KEYBOARD_ON_OPEN] = !(it[SEARCH_KEYBOARD_ON_OPEN] ?: true) }

    fun toggleSearchHideKeyboardOnScroll() = write {
        it[SEARCH_HIDE_KEYBOARD_ON_SCROLL] = !(it[SEARCH_HIDE_KEYBOARD_ON_SCROLL] ?: false)
    }

    fun toggleSearchVeil() = write { it[SEARCH_VEIL] = !(it[SEARCH_VEIL] ?: false) }

    fun toggleSearchAppOptions() = write { it[SEARCH_APP_OPTIONS] = !(it[SEARCH_APP_OPTIONS] ?: true) }

    fun toggleSearchAppShortcuts() = write { it[SEARCH_APP_SHORTCUTS] = !(it[SEARCH_APP_SHORTCUTS] ?: true) }

    fun toggleSearchDial() = write { it[SEARCH_DIAL] = !(it[SEARCH_DIAL] ?: true) }

    // Sin guardar vale apagado, como al leerlo: con «?: true» el primer toque no la encendía.
    fun toggleDrawInitial() = write { it[DRAW_INITIAL] = !(it[DRAW_INITIAL] ?: false) }

    fun setLiveIcons(on: Boolean) = write { it[LIVE_ICONS] = on }

    fun toggleDayAccent() = write { it[DAY_ACCENT] = !(it[DAY_ACCENT] ?: false) }

    /** Enciende o apaga el color del día sin conmutar: tocar dos veces el mismo círculo no lo apaga. */
    fun setDayAccent(on: Boolean) {
        accentDraft.value = null
        write { it[DAY_ACCENT] = on }
    }

    fun setNightAccent(index: Int) {
        nightDraft.value = null
        write { it[NIGHT_ACCENT] = index }
    }

    /**
     * El tono de noche propio que se está eligiendo y aún no se ha soltado, como [accentDraft]: el tema
     * lo pinta en el acto y la franja del color del día lo enseña. Solo en memoria; `null` es «lo guardado».
     */
    val nightDraft = MutableStateFlow<Int?>(null)

    /** Guarda el tono de noche propio y lo elige para la noche. */
    fun setCustomNightAccent(argb: Int) = write {
        it[CUSTOM_NIGHT_ACCENT] = argb
        it[NIGHT_ACCENT] = CUSTOM_ACCENT
    }

    fun toggleWallpaperRotation() = write { it[WALLPAPER_ROTATION] = !(it[WALLPAPER_ROTATION] ?: false) }

    /** Fija la carpeta de fondos y enciende el cambio diario: elegir una carpeta es pedirlo. */
    fun setWallpaperFolder(uri: String) = write {
        it[WALLPAPER_FOLDER] = uri
        it[WALLPAPER_ROTATION] = true
    }

    // Candado de apps ocultas (E11). Solo se llama tras autenticarse (AppLock, LockAction.TOGGLE_LOCK).
    fun toggleHiddenLock() = write { it[HIDDEN_LOCK] = !(it[HIDDEN_LOCK] ?: false) }

    /**
     * Pone o quita una persona de las favoritas. Devuelve `false` si ya hay cinco y se pide otra; la
     * comprobación se hace con lo que hay ahora, y la escritura vuelve a mirarlo por si cambió.
     */
    fun toggleFavorite(key: String): Boolean {
        val now = prefs.value?.favoritePeople.orEmpty()
        if (toggledFavorites(now, key) == null) return false
        write { stored ->
            toggledFavorites(parseFavorites(stored[FAVORITE_PEOPLE]), key)?.let {
                stored[FAVORITE_PEOPLE] = formatFavorites(it)
            }
        }
        return true
    }

    /**
     * Todas las preferencias guardadas, con su tipo, para la copia de la configuración. Solo lo que
     * está escrito: lo que nunca se tocó sigue con su valor por defecto también al cargarla.
     */
    suspend fun snapshot(): Map<String, PrefValue> = try {
        store.data.first().asMap()
            // Una clave que ya nadie lee (la del gasto rápido, borrado) no se lleva a otro teléfono.
            .filterKeys { it.name !in RETIRED_KEYS && it.name !in DEVICE_KEYS }
            .mapNotNull { (key, value) -> value.toPrefValue()?.let { key.name to it } }
            .toMap()
    } catch (e: IOException) {
        Log.w(TAG, "No se han podido leer las preferencias para la copia", e)
        emptyMap()
    }

    /**
     * Sustituye las preferencias por las de una copia, en una sola escritura: lo que no venga en ella
     * vuelve a su valor por defecto. Devuelve `false` si no se ha podido escribir.
     */
    suspend fun restore(values: Map<String, PrefValue>): Boolean = try {
        val accepted = acceptedPrefs(values, ::expectedType)
        (values.keys - accepted.keys).forEach { Log.w(TAG, "Preferencia de la copia descartada: $it") }
        store.edit { prefs ->
            // Haber visto la bienvenida es de este teléfono: una copia (sobre todo una anterior a la
            // bienvenida) no debe volver a enseñarla ni ocultar el Inicio tras cargarse.
            // Con su tipo, sea cual sea: también la hora de la última copia, que no es un interruptor.
            val device =
                prefs.asMap()
                    .filterKeys { it.name in DEVICE_KEYS }
                    .mapNotNull { (key, value) -> value.toPrefValue()?.let { key.name to it } }
                    .toMap()
            val merged = mergeRestored(device, accepted, DEVICE_KEYS)
            prefs.clear()
            merged.forEach { (name, value) -> prefs.put(name, value) }
        }
        accentDraft.value = null
        nightDraft.value = null
        true
    } catch (e: IOException) {
        Log.w(TAG, "No se han podido cargar las preferencias de la copia", e)
        false
    }

    private fun Any.toPrefValue(): PrefValue? = when (this) {
        is Boolean -> PrefValue.Bool(this)
        is Int -> PrefValue.Whole(this)
        is Long -> PrefValue.Big(this)
        is Double -> PrefValue.Real(this)
        is Float -> PrefValue.Small(this)
        is String -> PrefValue.Text(this)
        is Set<*> -> PrefValue.Texts(filterIsInstance<String>().toSet())
        else -> null
    }

    private fun MutablePreferences.put(name: String, value: PrefValue) {
        when (value) {
            is PrefValue.Bool -> this[booleanPreferencesKey(name)] = value.value
            is PrefValue.Whole -> this[intPreferencesKey(name)] = value.value
            is PrefValue.Big -> this[longPreferencesKey(name)] = value.value
            is PrefValue.Real -> this[doublePreferencesKey(name)] = value.value
            is PrefValue.Small -> this[floatPreferencesKey(name)] = value.value
            is PrefValue.Text -> this[stringPreferencesKey(name)] = value.value
            is PrefValue.Texts -> this[stringSetPreferencesKey(name)] = value.value
        }
    }

    /**
     * Acaba el recorrido de bienvenida. También cuenta como «Ahora no» de la bienvenida antigua: sin
     * ser la app de inicio, Alisio se usa igual y lo pide desde los ajustes.
     */
    fun finishWelcome() = write {
        it[WELCOME_DONE] = true
        it[ONBOARDING_SKIPPED] = true
    }

    /** Vuelve a enseñar el recorrido de bienvenida (Ajustes → «Ver la bienvenida»). */
    fun replayWelcome() = write { it[WELCOME_DONE] = false }

    /** Apunta que la copia se acaba de guardar en un archivo, a la hora [at] en milisegundos. */
    fun markBackupSaved(at: Long) = write { it[LAST_BACKUP] = at }

    /** Enciende o apaga «Sueles abrirla aquí». Al apagarla, `AppContainer` borra las celdas guardadas. */
    fun setNowPlace(on: Boolean) = write { it[NOW_PLACE] = on }

    fun setNowNearby(on: Boolean) = write { it[NOW_NEARBY] = on }

    fun setNowCallBack(on: Boolean) = write { it[NOW_CALL_BACK] = on }

    /** Aparte de [prefs]: si hay que leer el registro de llamadas al volver al Inicio. */
    val callBackWanted: StateFlow<Boolean> =
        prefs.map { it != null && it.nowEnabled && it.nowCallBack }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, false)

    /** Aparte de [prefs]: si alguna regla de Ahora necesita saber dónde está el teléfono. */
    val placeWanted: StateFlow<Boolean> =
        prefs.map { it != null && it.nowEnabled && (it.nowPlace || it.nowNearby) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, false)

    fun setAssistant(packageName: String) = write { it[ASSISTANT] = packageName }

    fun setWebSearch(packageName: String?) = write {
        if (packageName == null) it.remove(WEB_SEARCH) else it[WEB_SEARCH] = packageName
    }

    // Escenas.

    fun toggleSceneCar() = write { it[SCENE_CAR] = !(it[SCENE_CAR] ?: false) }

    /** El coche se elige en la lista de enlazados: se guarda su dirección y, para enseñarlo, su nombre. */
    fun setCarDevice(address: String, name: String) = write {
        it[CAR_DEVICE] = address
        it[CAR_DEVICE_NAME] = name
    }

    /**
     * Pone o quita una app del dock del coche. Devuelve `false` si ya hay cuatro y se pide otra; como
     * en [toggleFavorite], la escritura vuelve a mirar lo guardado por si cambió.
     */
    fun toggleCarApp(key: String): Boolean {
        if (toggledCarApps(prefs.value?.carApps.orEmpty(), key) == null) return false
        write { stored ->
            toggledCarApps(parseCarApps(stored[CAR_APPS]), key)?.let { stored[CAR_APPS] = formatCarApps(it) }
        }
        return true
    }

    fun toggleSceneNight() = write { it[SCENE_NIGHT] = !(it[SCENE_NIGHT] ?: false) }

    fun setNightFrom(minute: Int) = write { it[NIGHT_FROM] = minute.coerceIn(0, MINUTES_PER_DAY - 1) }

    fun setNightUntil(minute: Int) = write { it[NIGHT_UNTIL] = minute.coerceIn(0, MINUTES_PER_DAY - 1) }

    /** Oculta de noche la isla [zone] (`ZoneId.encode()`) o la vuelve a enseñar. */
    fun toggleNightHidden(zone: String) = write {
        val hidden = it[NIGHT_HIDDEN_ZONES].orEmpty()
        it[NIGHT_HIDDEN_ZONES] = if (zone in hidden) hidden - zone else hidden + zone
    }

    fun setNightIcons(icons: NightIcons) = write { it[NIGHT_ICONS] = icons.id }

    fun toggleNightSoftAccent() = write { it[NIGHT_SOFT_ACCENT] = !(it[NIGHT_SOFT_ACCENT] ?: true) }

    fun setNightDim(percent: Int) = write { it[NIGHT_DIM] = normalizeNightDim(percent) }

    fun toggleNightHideDots() = write { it[NIGHT_HIDE_DOTS] = !(it[NIGHT_HIDE_DOTS] ?: false) }

    fun toggleNightDock() = write { it[NIGHT_DOCK] = !(it[NIGHT_DOCK] ?: false) }

    /** Pone o quita una app del dock de la noche; `false` si ya está lleno, como [toggleCarApp]. */
    fun toggleNightApp(key: String): Boolean {
        if (toggledCarApps(prefs.value?.nightApps.orEmpty(), key, NIGHT_DOCK_MAX) == null) return false
        write { stored ->
            toggledCarApps(parseCarApps(stored[NIGHT_APPS]), key, NIGHT_DOCK_MAX)
                ?.let { stored[NIGHT_APPS] = formatCarApps(it) }
        }
        return true
    }

    /**
     * Guarda el dock del coche en un orden nuevo. Solo cambia el orden: las que ya no estén guardadas
     * (quitadas mientras se arrastraba) no vuelven, y no entra ninguna nueva.
     */
    fun reorderCarApps(keys: List<String>) = write { stored ->
        stored[CAR_APPS] = formatCarApps(reordered(parseCarApps(stored[CAR_APPS]), keys))
    }

    /** Como [reorderCarApps], con el dock de la noche. */
    fun reorderNightApps(keys: List<String>) = write { stored ->
        stored[NIGHT_APPS] = formatCarApps(reordered(parseCarApps(stored[NIGHT_APPS]), keys))
    }

    fun toggleNightAlarm() = write { it[NIGHT_ALARM] = !(it[NIGHT_ALARM] ?: false) }

    fun toggleNightCharge() = write { it[NIGHT_CHARGE] = !(it[NIGHT_CHARGE] ?: false) }

    fun toggleNightFavoriteMessages() = write { it[NIGHT_FAVORITE_MESSAGES] = !(it[NIGHT_FAVORITE_MESSAGES] ?: false) }

    fun toggleNightDnd() = write { it[NIGHT_DND] = !(it[NIGHT_DND] ?: false) }

    /** Apunta si el «No molestar» de ahora lo encendió la Noche (`Prefs.nightDndOurs`). */
    fun setNightDndOurs(ours: Boolean) = write { if (ours) it[NIGHT_DND_OURS] = true else it.remove(NIGHT_DND_OURS) }

    fun toggleSceneHeadphones() = write { it[SCENE_HEADPHONES] = !(it[SCENE_HEADPHONES] ?: false) }

    // «De serie» y Mis estilos (docs/AJUSTES.md §3.13). Trabajan con lo escrito, clave a clave: una
    // clave borrada vuelve a su valor de serie, y así no hace falta saber el de cada una.

    /** Lo escrito, con su tipo. */
    private fun Preferences.values(): Map<String, PrefValue> =
        asMap().mapNotNull { (key, value) -> value.toPrefValue()?.let { key.name to it } }.toMap()

    /**
     * Las [Prefs] que darían [values], sin escribir nada. Solo pasan los valores con el tipo que Alisio
     * lee: uno distinto (de un estilo editado a mano) haría fallar la lectura.
     */
    private fun readValues(values: Map<String, PrefValue>): Prefs = read(
        mutablePreferencesOf().apply {
            values.forEach { (name, value) -> if (hasExpectedType(name, value)) put(name, value) }
        }
    )

    private val storedValues =
        store.data
            .catch { emit(emptyPreferences()) }
            .map { it.values() }

    /** Los estilos para Mis estilos y la línea «Estilo: …» de la portada; `null` hasta leerlos. */
    val styles: StateFlow<StyleChoices?> =
        storedValues
            .map { values ->
                val all = BUILT_IN_STYLES + decodeStyles((values[SAVED_STYLES.name] as? PrefValue.Text)?.value)
                StyleChoices(
                    options = all.map { it to readValues(withStyle(values, it)) },
                    current = matchingStyle(values, all, ::readValues)
                )
            }
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.WhileSubscribed(STYLES_KEEP_MILLIS), null)

    /** Lo que haría «De serie» en [page], al día con cada cambio. */
    fun pageDefaults(page: SettingsDestination): Flow<PageDefaults> = storedValues
        .map { values ->
            PageDefaults(
                changed = changedOptions(page, values, ::readValues).map { it.id },
                before = readValues(values),
                after = readValues(withoutKeys(values, defaultsKeys(page)))
            )
        }
        .flowOn(Dispatchers.Default)

    /**
     * Pone [values] en lugar de lo escrito en [keys], en una sola escritura, y devuelve lo que había en
     * [keys] para deshacerlo; `null` si no se pudo escribir. Lo que no esté en [keys] no cambia.
     */
    private suspend fun replaceKeys(keys: Set<String>, values: Map<String, PrefValue>): Map<String, PrefValue>? = try {
        var before = emptyMap<String, PrefValue>()
        store.edit { prefs ->
            before = prefs.values().filterKeys { it in keys }
            prefs.asMap().keys.filter { it.name in keys }.forEach { prefs.remove(it) }
            values.forEach { (name, value) -> if (name in keys && hasExpectedType(name, value)) prefs.put(name, value) }
        }
        // Un color a medio arrastrar taparía el que se acaba de poner.
        accentDraft.value = null
        nightDraft.value = null
        before
    } catch (e: IOException) {
        Log.w(TAG, "No se han podido cambiar las preferencias", e)
        null
    }

    /**
     * Vuelve a lo de serie las opciones de [page] ([defaultsKeys]): nunca las listas personales ni lo
     * que vive en Room. Devuelve lo que había, para [restoreKeys]; `null` si no se pudo escribir.
     */
    suspend fun resetPage(page: SettingsDestination): Map<String, PrefValue>? =
        replaceKeys(defaultsKeys(page), emptyMap())

    /** Aplica [style] a todo el aspecto ([STYLE_KEYS]); devuelve el de antes, para [restoreKeys]. */
    suspend fun applyStyle(style: SavedStyle): Map<String, PrefValue>? = replaceKeys(STYLE_KEYS, style.values)

    /** Deshace [resetPage] o [applyStyle]: vuelve a poner en [keys] lo que devolvieron. */
    fun restoreKeys(keys: Set<String>, previous: Map<String, PrefValue>) {
        scope.launch { replaceKeys(keys, previous) }
    }

    /** Guarda el aspecto de ahora como un estilo propio con [name]; en blanco no guarda nada. */
    fun saveStyle(name: String) = write { stored ->
        val styles = withAddedStyle(decodeStyles(stored[SAVED_STYLES]), name, stored.values())
        stored[SAVED_STYLES] = encodeStyles(styles)
    }

    fun renameStyle(id: String, name: String) = write { stored ->
        stored[SAVED_STYLES] = encodeStyles(renamedStyles(decodeStyles(stored[SAVED_STYLES]), id, name))
    }

    fun deleteStyle(id: String) = write { stored ->
        stored[SAVED_STYLES] = encodeStyles(withoutStyle(decodeStyles(stored[SAVED_STYLES]), id))
    }

    /** Vuelve a poner la lista de estilos propios [styles]: el deshacer de [deleteStyle]. */
    fun setStyles(styles: List<SavedStyle>) = write { stored ->
        if (styles.isEmpty()) stored.remove(SAVED_STYLES) else stored[SAVED_STYLES] = encodeStyles(styles)
    }

    private fun write(change: (MutablePreferences) -> Unit) {
        scope.launch {
            try {
                store.edit { change(it) }
            } catch (e: IOException) {
                // Disco lleno o archivo dañado: la opción no se guarda, pero Alisio no se cierra.
                Log.w(TAG, "No se ha podido guardar una preferencia", e)
            }
        }
    }

    // Interno y no privado: el test del registro de opciones lee [knownKeys].
    internal companion object {
        const val TAG = "AlisioSettings"

        // Lo que sigue vivo el cálculo de los estilos sin nadie que lo mire: al volver de una
        // página a otra no se repite.
        private const val STYLES_KEEP_MILLIS = 5_000L

        /** La ciudad elegida, si están las tres piezas que la forman. */
        fun storedPlace(stored: Preferences): Place? {
            val name = stored[WEATHER_CITY] ?: return null
            val latitude = stored[WEATHER_LATITUDE] ?: return null
            val longitude = stored[WEATHER_LONGITUDE] ?: return null
            return Place(name, stored[WEATHER_REGION], latitude, longitude)
        }

        fun gestureKey(gesture: HomeGesture) = when (gesture) {
            HomeGesture.DOUBLE_TAP -> GESTURE_DOUBLE_TAP
            HomeGesture.SWIPE_DOWN -> GESTURE_SWIPE_DOWN
            HomeGesture.LONG_PRESS -> GESTURE_LONG_PRESS
            HomeGesture.PINCH -> GESTURE_PINCH
        }

        /**
         * Lo que hace cada gesto. Mientras no se elija, vale el interruptor antiguo de ese gesto
         * (apagado es «nada»), para que nadie pierda lo que tenía; mantener nunca lo tuvo.
         */
        fun storedGestureActions(stored: Preferences): HomeGestureActions {
            fun read(gesture: HomeGesture, legacyOn: Boolean?) =
                GestureAction.parse(stored[gestureKey(gesture)], GestureAction.legacy(gesture, legacyOn))
            return HomeGestureActions(
                doubleTap = read(HomeGesture.DOUBLE_TAP, stored[LOCK_DOUBLE_TAP]),
                swipeDown = read(HomeGesture.SWIPE_DOWN, stored[NOTIFICATIONS_SWIPE]),
                longPress = read(HomeGesture.LONG_PRESS, null),
                pinch = read(HomeGesture.PINCH, stored[ZONES_PINCH])
            )
        }

        // El tipo que Alisio lee en cada clave. `Preferences.Key` no lo guarda (compara solo el
        // nombre), así que cada clave lo apunta aquí al declararse: no hay lista aparte que olvidar.
        private val expected = HashMap<String, KClass<out PrefValue>>()

        /** El tipo con el que Alisio lee la clave [name]; `null` si no la conoce. */
        fun expectedType(name: String): KClass<out PrefValue>? = expected[name]

        fun hasExpectedType(name: String, value: PrefValue?): Boolean = expected[name]?.isInstance(value) == true

        /** Los nombres de todas las claves que Alisio lee; el registro de opciones los reparte. */
        fun knownKeys(): Set<String> = expected.keys.toSet()

        private fun text(name: String) = stringPreferencesKey(name).also { expected[name] = PrefValue.Text::class }

        private fun whole(name: String) = intPreferencesKey(name).also { expected[name] = PrefValue.Whole::class }

        private fun bool(name: String) = booleanPreferencesKey(name).also { expected[name] = PrefValue.Bool::class }

        private fun real(name: String) = doublePreferencesKey(name).also { expected[name] = PrefValue.Real::class }

        private fun texts(name: String) = stringSetPreferencesKey(name).also { expected[name] = PrefValue.Texts::class }

        private fun big(name: String) = longPreferencesKey(name).also { expected[name] = PrefValue.Big::class }

        val ICON_STYLE = text("icon_style")
        val ACCENT = whole("accent")
        val CUSTOM_ACCENT_COLOR = whole("custom_accent")
        val RECENT_ACCENTS = text("recent_accents")
        val FONT = text("font")
        val DOCK_LABELS = bool("dock_labels")
        val WALLPAPER_DIM = whole("wallpaper_dim")
        val PLATE_OPACITY = whole("plate_opacity")
        val ASSISTANT = text("assistant")
        val WEB_SEARCH = text("web_search")
        val NOW_ENABLED = bool("now_enabled")
        val PLAYER_ENABLED = bool("player_enabled")
        val UNREAD_DOTS = bool("unread_dots")
        val UNREAD_MUTED = texts("unread_muted")
        val DOCK_GESTURES = bool("dock_gestures")
        val ZONES_PINCH = bool("zones_pinch")
        val ZONES_LABELS = bool("zones_labels")
        val ZONES_PLATE = whole("zones_plate")
        val ZONES_ICON_SCALE = text("zones_icon_scale")
        val ZONES_ORDER = text("zones_order")
        val ZONES_EMPTY_DEV = bool("zones_empty_dev")
        private val ZONE_NAME_DAILY = text("zone_name_daily")
        private val ZONE_NAME_DEV = text("zone_name_dev")
        private val ZONE_NAME_SYSTEM = text("zone_name_system")
        private val ZONE_NAME_REST = text("zone_name_rest")

        // Lo que guarda ZONES_PLATE cuando las islas siguen a las placas del Inicio.
        private const val FOLLOW_HOME_PLATE = -1

        /** La clave del nombre propio de una isla fija; solo se llama con una de `RENAMABLE_ZONES`. */
        private fun zoneNameKey(zone: ZoneId) = when (zone) {
            ZoneId.Daily -> ZONE_NAME_DAILY
            ZoneId.Dev -> ZONE_NAME_DEV
            ZoneId.System -> ZONE_NAME_SYSTEM
            else -> ZONE_NAME_REST
        }
        val ZONES_GEMINI = bool("zones_gemini")
        val ZONES_GEMINI_MANUAL = bool("zones_gemini_manual")
        val ZONES_GEMINI_NEW = bool("zones_gemini_new")
        val CLIPBOARD_ACTIONS = bool("clipboard_actions")
        val LOCK_DOUBLE_TAP = bool("lock_double_tap")
        val NOTIFICATIONS_SWIPE = bool("notifications_swipe")
        val PAUSED_APPS = texts("paused_apps")
        val PAUSE_SECONDS_KEY = whole("pause_seconds")
        val CONTACT_PHOTOS = bool("contact_photos")
        val TRACE_RAIL = text("trace_rail")
        val TRACE_HOLD_MENU = bool("trace_hold_menu")
        val ONBOARDING_SKIPPED = bool("onboarding_skipped")
        val WELCOME_DONE = bool("welcome_done")
        val LAST_BACKUP = big("last_backup")

        // Opciones quitadas: lo guardado en el teléfono se queda sin leer, pero no sale en la copia.
        val RETIRED_KEYS =
            setOf("expense_template", "notification_digest", "notification_digest_gemini", "now_pending")

        val LIVE_NOW = bool("live_now")
        val LIVE_MUTED = texts("live_muted")
        val QUICK_REPLIES = bool("quick_replies")
        val QUICK_REPLIES_GROUPS = bool("quick_replies_groups")
        val QUICK_REPLIES_GEMINI = bool("quick_replies_gemini")
        val QUICK_REPLIES_GEMINI_AUTO = bool("quick_replies_gemini_auto")
        val NOTIFICATION_AI_EXCLUDED = texts("notification_ai_excluded")
        val PAUSE_STATS = bool("pause_stats")
        val PAUSE_RING = bool("pause_ring")
        val DOCK_SLOTS = whole("dock_slots")
        val CLOCK_FORMAT = text("clock_format")
        val CLOCK_SIZE = text("clock_size")
        val CLOCK_WEIGHT = text("clock_weight")
        val CLOCK_ALIGN = text("clock_align")
        val DATE_STYLE = text("date_style")
        val CLOCK_APP = text("clock_app")
        val CALENDAR_APP = text("calendar_app")
        val PLATE_DENSITY = text("plate_density")
        val SURFACE_TONE = text("surface_tone")
        val SURFACE_TINT = bool("surface_tint")
        val MONO_TINT = text("mono_tint")
        val UNREAD_STYLE = text("unread_style")
        val DOCK_PLATE = bool("dock_plate")

        // Gestos asignables. Viajan en la copia, como los interruptores que sustituyen; esos
        // (ZONES_PINCH, LOCK_DOUBLE_TAP, NOTIFICATIONS_SWIPE) se siguen leyendo mientras no se elija.
        val GESTURE_DOUBLE_TAP = text("gesture_double_tap")
        val GESTURE_SWIPE_DOWN = text("gesture_swipe_down")
        val GESTURE_LONG_PRESS = text("gesture_long_press")
        val GESTURE_PINCH = text("gesture_pinch")
        val GLANCE = text("glance")
        val BATTERY_SHOW = text("battery_show")
        val WEATHER_CITY = text("weather_city")
        val WEATHER_REGION = text("weather_region")
        val WEATHER_LATITUDE = real("weather_latitude")
        val WEATHER_LONGITUDE = real("weather_longitude")
        val WEATHER_APP = text("weather_app")
        val HOME_NOTES = bool("home_notes")
        val NOTE_ACTIONS = bool("note_actions")
        val NOTE_ACTIONS_GEMINI = bool("note_actions_gemini")
        val NOTE_STRIKE_ON_CONVERT = bool("note_strike_on_convert")
        val DAY_BRIEF = bool("day_brief")
        val DAY_BRIEF_GEMINI = bool("day_brief_gemini")
        val PHONE_COMMANDS = bool("phone_commands")
        val NATURAL_AGENDA = bool("natural_agenda")
        val INLINE_ANSWERS = bool("inline_answers")
        val CURRENCY_RATES = bool("currency_rates")
        val GEMINI_ANSWERS = bool("gemini_answers")
        val GEMINI_WEB = bool("gemini_web")
        val GEMINI_COMMANDS = bool("gemini_commands")
        val GEMINI_CLIP_TOOLS = bool("gemini_clip_tools")
        val GEMINI_FIND_APPS = bool("gemini_find_apps")
        val GEMINI_CLIP_IMAGES = bool("gemini_clip_images")
        val GEMINI_TRANSLATE_TO = text("gemini_translate_to")
        val MUSIC_SEARCH = bool("music_search")
        val SEARCH_OUTPUTS = text("search_outputs")
        val SEARCH_RECENTS = text("search_recents")
        val RECENTS_SKIP_DOCK = bool("recents_skip_dock")
        val SEARCH_KEYBOARD_ON_OPEN = bool("search_keyboard_on_open")
        val SEARCH_HIDE_KEYBOARD_ON_SCROLL = bool("search_hide_keyboard_on_scroll")
        val SEARCH_VEIL = bool("search_veil")
        val SEARCH_APP_OPTIONS = bool("search_app_options")
        val SEARCH_APP_SHORTCUTS = bool("search_app_shortcuts")
        val SEARCH_DIAL = bool("search_dial")
        val DRAW_INITIAL = bool("draw_initial")
        val LIVE_ICONS = bool("live_icons")
        val HIDE_STATUS_BAR = bool("hide_status_bar")
        val MOTION = text("motion")
        val CLOCK_ANIMATE = bool("clock_animate")
        val HAPTICS = text("haptics")
        val DAY_ACCENT = bool("day_accent")
        val NIGHT_ACCENT = whole("night_accent")
        val CUSTOM_NIGHT_ACCENT = whole("custom_night_accent")
        val WALLPAPER_ROTATION = bool("wallpaper_rotation")
        val WALLPAPER_FOLDER = text("wallpaper_folder")
        val FAVORITE_PEOPLE = text("favorite_people")
        val MUSIC_APP = text("music_app")
        val LAST_MUSIC_APP = text("last_music_app")

        // Candado de apps ocultas (E11).
        val HIDDEN_LOCK = bool(HIDDEN_LOCK_KEY)

        // Forma de los iconos (E12).
        val ICON_SHAPE = text("icon_shape")

        // Tamaño de los iconos. Viaja en la copia, como la forma.
        val ICON_SCALE = text("icon_scale")

        // Apps fuera del paquete de iconos. Viaja en la copia, como el estilo.
        val PACK_FALLBACK = text("pack_fallback")

        // Escenas. Viajan en la copia: el coche es el mismo con otro teléfono.
        val SCENE_CAR = bool("scene_car")
        val CAR_DEVICE = text("car_device")
        val CAR_DEVICE_NAME = text("car_device_name")
        val CAR_APPS = text("car_apps")
        val SCENE_NIGHT = bool("scene_night")
        val NIGHT_FROM = whole("night_from")
        val NIGHT_UNTIL = whole("night_until")
        val NIGHT_HIDDEN_ZONES = texts("night_hidden_zones")
        val NIGHT_ICONS = text("night_icons")
        val NIGHT_SOFT_ACCENT = bool("night_soft_accent")
        val NIGHT_DIM = whole("night_dim")
        val NIGHT_HIDE_DOTS = bool("night_hide_dots")
        val NIGHT_DOCK = bool("night_dock")
        val NIGHT_APPS = text("night_apps")
        val NIGHT_ALARM = bool("night_alarm")
        val NIGHT_CHARGE = bool("night_charge")
        val NIGHT_FAVORITE_MESSAGES = bool("night_favorite_messages")
        val NIGHT_DND = bool("night_dnd")
        val NIGHT_DND_OURS = bool("night_dnd_ours")
        val SCENE_HEADPHONES = bool("scene_headphones")

        // Reglas de Ahora con el sitio y las llamadas.
        val NOW_PLACE = bool("now_place")
        val NOW_NEARBY = bool("now_nearby")
        val NOW_CALL_BACK = bool("now_call_back")

        // Ahora con más vida (N17).
        val NOW_DAY_PHASES = bool("now_day_phases")
        val NOW_ROUTE = bool("now_route")
        val NOW_CLIP = bool("now_clip")
        val NOW_WHY_GEMINI = bool("now_why_gemini")
        val NOW_CLIP_TOOLS = bool("now_clip_tools")

        // Los estilos propios, en JSON (encodeStyles). Viajan en la copia como un texto más.
        val SAVED_STYLES = text("saved_styles")

        // Estado del teléfono, no configuración: ni viaja en la copia ni la copia lo pisa. Va tras las
        // claves que nombra (se inicializan en orden).
        // El candado también: una copia que lo apagara se saltaría la huella (HIDDEN_LOCK_KEY). Y las
        // reglas de Ahora que usan ubicación o llamadas: cada una se enciende en este teléfono con su
        // interruptor (PLAN §7), y una copia las encendería sin tocarlo si el permiso ya está dado.
        // Las respuestas rápidas leen el texto de los mensajes: igual. La lista de excluidas sí viaja.
        // Tu día lee el calendario: igual. Y las imágenes
        // copiadas, que Nano mira en este teléfono.
        val DEVICE_KEYS =
            setOf(
                GEMINI_CLIP_IMAGES.name,
                DAY_BRIEF.name,
                DAY_BRIEF_GEMINI.name,
                WELCOME_DONE.name,
                ONBOARDING_SKIPPED.name,
                // Cuándo se guardó la última copia: lo de otro teléfono no dice nada de este.
                LAST_BACKUP.name,
                HIDDEN_LOCK_KEY,
                NOW_PLACE.name,
                NOW_NEARBY.name,
                NOW_CALL_BACK.name,
                // La ruta lee el lugar de los eventos y lo copiado se lee del portapapeles: igual.
                NOW_DAY_PHASES.name,
                NOW_ROUTE.name,
                NOW_CLIP.name,
                NOW_CLIP_TOOLS.name,
                NOW_WHY_GEMINI.name,
                QUICK_REPLIES.name,
                QUICK_REPLIES_GROUPS.name,
                QUICK_REPLIES_GEMINI.name,
                QUICK_REPLIES_GEMINI_AUTO.name,
                // «No molestar» de noche usa el acceso a su política de este teléfono, y quién lo
                // encendió solo vale aquí: una copia no los enciende ni los pisa.
                NIGHT_DND.name,
                NIGHT_DND_OURS.name
            )
    }
}
