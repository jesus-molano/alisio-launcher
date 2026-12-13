package dev.jesusmolano.alisio.core.settings

/**
 * Las páginas de los ajustes de Alisio: la portada y una subpágina por sección. La barra abre los
 * ajustes directamente en una de ellas.
 *
 * @param id lo que distingue a cada página en el historial de la barra; no cambia aunque cambie
 *   el nombre del valor.
 * @param hasPreview la página enseña arriba el Inicio en miniatura, porque sus opciones lo cambian.
 * @param previewAnchor la parte de la miniatura que sigue a la vista al plegarla: la que cambian sus
 *   opciones.
 */
enum class SettingsDestination(
    val id: String,
    val hasPreview: Boolean,
    val previewAnchor: PreviewAnchor = PreviewAnchor.TOP
) {
    COVER("cover", hasPreview = true),

    // Las placas, el acento y la letra se ven en Ahora, el reproductor, el dock y la píldora.
    LOOK("look", hasPreview = true, previewAnchor = PreviewAnchor.BOTTOM),

    // Iconos y Gestos salen de Aspecto y de Inicio, que con la fase 7 ya no cabían en una página.
    // Los iconos se ven en el dock de la miniatura; los gestos no tienen nada que enseñar en ella.
    ICONS("icons", hasPreview = true, previewAnchor = PreviewAnchor.BOTTOM),
    HOME("home", hasPreview = true),

    // Todo lo del dock junto (huecos, orden, nombres, puntos y deslizar), antes repartido entre Inicio,
    // Iconos y Gestos. Anclada abajo como Iconos: plegada, el dock sigue a la vista.
    DOCK("dock", hasPreview = true, previewAnchor = PreviewAnchor.BOTTOM),
    GESTURES("gestures", hasPreview = false),

    // Todo lo de Gemini Nano en un solo panel, por secciones según la parte de Alisio que usa cada
    // función: las páginas de origen solo llevan un enlace a su sección (GeminiSection).
    GEMINI("gemini", hasPreview = false),
    SEARCH("search", hasPreview = false),
    ZONES("zones", hasPreview = false),
    PAUSE("pause", hasPreview = false),
    PERMISSIONS("permissions", hasPreview = false),

    // Las escenas cambian el Inicio: sus teselas eligen qué escena enseña la miniatura. Anclada abajo:
    // la placa de la noche, el reproductor y el dock de cada escena siguen a la vista al plegar.
    SCENES("scenes", hasPreview = true, previewAnchor = PreviewAnchor.BOTTOM),

    // Ahora sale de Inicio, que con sus reglas pasaba de diez grupos. Va al final del enum para no
    // mover a nadie: el orden de la portada lo fija coverSections, no el enum. Anclada abajo: plegada,
    // la placa de Ahora sigue entera a la vista.
    NOW("now", hasPreview = true, previewAnchor = PreviewAnchor.BOTTOM)
}

/**
 * Las secciones del panel de Gemini, cada una por la parte de Alisio con la que tiene relación. Los
 * enlaces de las otras páginas abren el panel en la suya.
 *
 * @param group su grupo en el registro ([SETTING_GROUPS]): el enlace lleva a él y lo resalta.
 */
enum class GeminiSection(val group: String) {
    TOP("gemini.top"),
    BAR("gemini.bar"),
    CLIP("gemini.clip"),
    NOW("gemini.now"),
    MESSAGES("gemini.messages"),
    NOTES("gemini.notes"),
    ZONES("gemini.zones"),
    PRIVACY("gemini.privacy")
}

/** Cada función de Gemini Nano con interruptor propio, en la sección del panel donde va. */
enum class GeminiFeature(val section: GeminiSection) {
    WEB(GeminiSection.BAR),
    COMMANDS(GeminiSection.BAR),
    FIND_APPS(GeminiSection.BAR),
    CLIP_TOOLS(GeminiSection.CLIP),
    CLIP_IMAGES(GeminiSection.CLIP),
    NOW_CLIP_TOOLS(GeminiSection.CLIP),
    NOW_WHY(GeminiSection.NOW),
    DAY_BRIEF(GeminiSection.NOW),
    QUICK_REPLIES(GeminiSection.MESSAGES),
    QUICK_REPLIES_AUTO(GeminiSection.MESSAGES),
    NOTES(GeminiSection.NOTES),
    ZONES(GeminiSection.ZONES)
}

/** Cuántas de unas funciones están encendidas ([on]) de las que son ([total]). */
data class GeminiCount(val on: Int, val total: Int)

/**
 * Cuenta [features] y cuántas de ellas están en [on]: el secundario «N de M encendidas» de los
 * enlaces al panel y el resumen de la portada.
 */
fun geminiCount(on: Set<GeminiFeature>, features: Collection<GeminiFeature> = GeminiFeature.entries): GeminiCount =
    GeminiCount(on = features.distinct().count { it in on }, total = features.distinct().size)

/** Lo que dice la fila «Gemini» de la portada. */
sealed interface GeminiSummary {
    /** El interruptor general está apagado: nada más importa. */
    data object Off : GeminiSummary

    /** Encendido, pero el modelo no está listo en el teléfono: se dice por qué. */
    data object NotReady : GeminiSummary

    /** Encendido y con el modelo listo: cuántas funciones están encendidas. */
    data class Ready(val on: Int) : GeminiSummary
}

/**
 * El resumen de la fila «Gemini» de la portada. El general apagado gana a todo, porque sin él no
 * trabaja ninguna función; después, el modelo sin preparar.
 */
fun geminiSummary(enabled: Boolean, ready: Boolean, on: Set<GeminiFeature>): GeminiSummary = when {
    !enabled -> GeminiSummary.Off
    !ready -> GeminiSummary.NotReady
    else -> GeminiSummary.Ready(geminiCount(on).on)
}

/**
 * Lo que Alisio necesita que el sistema le conceda, sea un permiso, un rol o un servicio. El orden de
 * los valores es el de las filas de Permisos ([accessGroups]); no se guarda en ningún sitio.
 */
enum class Access {
    HOME_ROLE,
    CONTACTS,
    CALENDAR,
    LOCATION,

    /**
     * La ubicación precisa: nombres y distancia en Sitios cercanos. Nunca bloquea: sin ella, Sitios
     * cercanos abre la búsqueda del mapa y Apps de cada sitio usa la aproximada.
     */
    PRECISE_LOCATION,

    /**
     * El registro de llamadas de Devolver llamadas. No cuenta como necesario: esa fila se ve apagada
     * sin el permiso y tocarla lo pide, así que no hay nada encendido que no haga nada.
     */
    CALL_LOG,
    BLUETOOTH,
    NOTIFICATIONS,
    USAGE,
    ACCESSIBILITY,

    /** Cambiar ajustes del sistema: el brillo y la rotación desde la barra. */
    SYSTEM_SETTINGS,

    /** La política de notificaciones: «no molestar» desde la barra. */
    DO_NOT_DISTURB,

    /**
     * Leer la imagen del fondo («Acceso a todos los archivos»): el acento del fondo cuando One UI, con
     * una paleta fija, no da los colores. Nunca bloquea: sin él, el acento del fondo sale gris.
     */
    WALLPAPER_IMAGE
}

/**
 * Las opciones encendidas que piden un acceso, para decir en Permisos y en la portada por qué hace
 * falta. Cada una sale de un campo de [AccessUse].
 *
 * @param settingId la opción o el grupo del registro ([SETTING_OPTIONS]) donde se apaga o se cambia:
 *   Permisos lleva allí para elegir entre permitir y apagar. Los gestos y las escenas son varias
 *   opciones, así que van a su grupo.
 */
enum class AccessReason(val settingId: String) {
    PLAYER("home.player"),
    UNREAD_DOTS("dock.unread_dots"),
    HOME_GESTURES("gestures.home"),
    CONTACT_PHOTOS("search.contact_photos"),
    FAVORITE_PEOPLE("search.favorites"),
    NEXT_EVENT("home.glance_items"),
    DAY_BRIEF("now.your_day"),
    NOW_ROUTE("now.route"),
    DEVICE_LOCATION("home.weather_place"),
    SCREEN_TIME("home.glance_items"),
    BLUETOOTH_SCENE("scenes.top")
}

/**
 * Las opciones encendidas que no hacen nada sin un acceso.
 *
 * @param player el reproductor del Inicio; [unreadDots] los puntos de no leído.
 * @param lockGesture y [notificationsGesture] algún gesto del Inicio bloquea o baja las notificaciones:
 *   lo ejecuta el servicio de accesibilidad.
 * @param contactPhotos las fotos de la agenda en los avatares.
 * @param nextEvent el próximo evento en la línea bajo la hora.
 * @param deviceLocation el tiempo o la salida del sol sin una ciudad fijada: van por la ubicación.
 * @param screenTime el uso del teléfono de hoy en la línea bajo la hora.
 * @param favoritePeople hay caras favoritas elegidas: sin la agenda no se pueden pintar ni abrir.
 * @param bluetoothScene una escena que depende del audio conectado (Coche o Auriculares) está
 *   encendida: sin el permiso de Bluetooth no se entera de nada y no actúa nunca.
 * @param dayBrief Tu día: sin el calendario solo cuenta el tiempo y la alarma, que no es lo que el
 *   dueño encendió, así que el permiso cuenta como necesario.
 * @param nowRoute la ruta de Ahora con el coche: sin el calendario no ve el lugar del evento y sin el
 *   Bluetooth no sabe que el coche está conectado; sin cualquiera de los dos no sale nunca.
 */
data class AccessUse(
    val player: Boolean,
    val unreadDots: Boolean,
    val lockGesture: Boolean,
    val notificationsGesture: Boolean,
    val contactPhotos: Boolean,
    val nextEvent: Boolean = false,
    val deviceLocation: Boolean = false,
    val screenTime: Boolean = false,
    val favoritePeople: Boolean = false,
    val bluetoothScene: Boolean = false,
    val dayBrief: Boolean = false,
    val nowRoute: Boolean = false
)

/**
 * Los accesos que faltan y que algo encendido necesita: mientras falten, esa opción está encendida
 * y no hace nada. Ser la app de inicio cuenta siempre, porque sin serlo no hay accesos directos.
 * El audio Bluetooth no cuenta para Ahora, donde solo añade un dato a algo que ya funciona; sí para
 * las escenas Coche y Auriculares, que sin él no actúan. El acceso a uso, lo
 * mismo, salvo para el uso del teléfono bajo la hora, que sin él no tiene nada que enseñar. Cambiar
 * ajustes del sistema y «No molestar» tampoco: sin ellos, las órdenes de la barra abren el ajuste.
 * Ni la ubicación precisa ni el registro de llamadas (ver sus valores en [Access]).
 */
fun blockingAccess(granted: Set<Access>, use: AccessUse): Set<Access> = accessNeeds(granted, use).keys

/**
 * Lo mismo que [blockingAccess], con las opciones encendidas que piden cada acceso, en el orden de
 * [Access] y de [AccessReason]. Ser la app de inicio no tiene motivo: hace falta siempre.
 */
fun accessNeeds(granted: Set<Access>, use: AccessUse): Map<Access, List<AccessReason>> {
    val reasons =
        mapOf(
            Access.HOME_ROLE to emptyList(),
            Access.CONTACTS to listOfNotNull(
                AccessReason.CONTACT_PHOTOS.takeIf { use.contactPhotos },
                AccessReason.FAVORITE_PEOPLE.takeIf { use.favoritePeople }
            ),
            Access.CALENDAR to listOfNotNull(
                AccessReason.NEXT_EVENT.takeIf { use.nextEvent },
                AccessReason.DAY_BRIEF.takeIf { use.dayBrief },
                AccessReason.NOW_ROUTE.takeIf { use.nowRoute }
            ),
            Access.LOCATION to listOfNotNull(AccessReason.DEVICE_LOCATION.takeIf { use.deviceLocation }),
            Access.BLUETOOTH to listOfNotNull(
                AccessReason.BLUETOOTH_SCENE.takeIf { use.bluetoothScene },
                AccessReason.NOW_ROUTE.takeIf { use.nowRoute }
            ),
            Access.NOTIFICATIONS to listOfNotNull(
                AccessReason.PLAYER.takeIf { use.player },
                AccessReason.UNREAD_DOTS.takeIf { use.unreadDots }
            ),
            Access.USAGE to listOfNotNull(AccessReason.SCREEN_TIME.takeIf { use.screenTime }),
            Access.ACCESSIBILITY to listOfNotNull(
                AccessReason.HOME_GESTURES.takeIf { use.lockGesture || use.notificationsGesture }
            )
        )
    return Access.entries
        .filter { it !in granted && (it == Access.HOME_ROLE || reasons[it].orEmpty().isNotEmpty()) }
        .associateWith { reasons.getValue(it) }
}

/**
 * Los accesos de la página Permisos en sus tres grupos, cada uno en el orden de siempre.
 *
 * @param needed los que faltan y algo encendido necesita ([blockingAccess]): son un aviso.
 * @param missing los demás sin conceder: opcionales con lo que hay encendido ahora.
 */
data class AccessGroups(val needed: List<Access>, val missing: List<Access>, val granted: List<Access>)

fun accessGroups(granted: Set<Access>, blocking: Set<Access>): AccessGroups = AccessGroups(
    needed = Access.entries.filter { it in blocking && it !in granted },
    missing = Access.entries.filter { it !in blocking && it !in granted },
    granted = Access.entries.filter { it in granted }
)

/**
 * Los grupos de la portada de los ajustes, con su título: lo que se ve, lo que hace, las apps y
 * Alisio (docs/AJUSTES.md §2).
 */
enum class CoverGroup { WHAT_YOU_SEE, WHAT_IT_DOES, APPS, ALISIO }

/**
 * Un grupo de filas de la portada.
 *
 * @param group su título; `null` es el aviso de arriba, sin título.
 */
data class CoverSection(val group: CoverGroup?, val pages: List<SettingsDestination>)

/**
 * Las páginas de la portada por grupos, lo más usado arriba: lo que se ve, lo que hace, las apps y
 * Alisio. Permisos va en Alisio, salvo que falte un acceso que algo encendido necesita ([blocked]):
 * entonces va sola arriba del todo, porque es lo primero que hay que ver, y no se repite en Alisio.
 * El grupo Alisio sale aunque se quede sin páginas: lleva también la copia.
 */
fun coverSections(blocked: Boolean): List<CoverSection> = listOfNotNull(
    CoverSection(null, listOf(SettingsDestination.PERMISSIONS)).takeIf { blocked },
    CoverSection(
        CoverGroup.WHAT_YOU_SEE,
        listOf(SettingsDestination.LOOK, SettingsDestination.ICONS, SettingsDestination.HOME, SettingsDestination.DOCK)
    ),
    CoverSection(
        CoverGroup.WHAT_IT_DOES,
        listOf(
            SettingsDestination.NOW,
            SettingsDestination.SEARCH,
            SettingsDestination.GESTURES,
            SettingsDestination.GEMINI,
            SettingsDestination.SCENES
        )
    ),
    CoverSection(CoverGroup.APPS, listOf(SettingsDestination.ZONES, SettingsDestination.PAUSE)),
    CoverSection(CoverGroup.ALISIO, if (blocked) emptyList() else listOf(SettingsDestination.PERMISSIONS))
)
