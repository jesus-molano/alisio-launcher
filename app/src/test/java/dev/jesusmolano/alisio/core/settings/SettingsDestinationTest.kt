package dev.jesusmolano.alisio.core.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsDestinationTest {
    private val nothingOn =
        AccessUse(
            player = false,
            unreadDots = false,
            lockGesture = false,
            notificationsGesture = false,
            contactPhotos = false
        )

    @Test
    fun `sin ser la app de inicio siempre falta ese acceso`() {
        assertEquals(setOf(Access.HOME_ROLE), blockingAccess(emptySet(), nothingOn))
    }

    @Test
    fun `con todo apagado y el rol de inicio no falta nada`() {
        assertEquals(emptySet<Access>(), blockingAccess(setOf(Access.HOME_ROLE), nothingOn))
    }

    @Test
    fun `el reproductor o los puntos piden el acceso a notificaciones`() {
        val granted = setOf(Access.HOME_ROLE)
        assertEquals(setOf(Access.NOTIFICATIONS), blockingAccess(granted, nothingOn.copy(player = true)))
        assertEquals(setOf(Access.NOTIFICATIONS), blockingAccess(granted, nothingOn.copy(unreadDots = true)))
    }

    @Test
    fun `cualquiera de los dos gestos pide el servicio de accesibilidad`() {
        val granted = setOf(Access.HOME_ROLE)
        assertEquals(setOf(Access.ACCESSIBILITY), blockingAccess(granted, nothingOn.copy(lockGesture = true)))
        assertEquals(setOf(Access.ACCESSIBILITY), blockingAccess(granted, nothingOn.copy(notificationsGesture = true)))
    }

    @Test
    fun `las fotos piden los contactos`() {
        assertEquals(
            setOf(Access.CONTACTS),
            blockingAccess(setOf(Access.HOME_ROLE), nothingOn.copy(contactPhotos = true))
        )
    }

    @Test
    fun `la línea bajo la hora pide calendario, ubicación y uso solo para lo encendido`() {
        val granted = setOf(Access.HOME_ROLE)
        assertEquals(setOf(Access.CALENDAR), blockingAccess(granted, nothingOn.copy(nextEvent = true)))
        assertEquals(setOf(Access.LOCATION), blockingAccess(granted, nothingOn.copy(deviceLocation = true)))
        assertEquals(setOf(Access.USAGE), blockingAccess(granted, nothingOn.copy(screenTime = true)))
    }

    @Test
    fun `Tu día pide el calendario`() {
        val granted = setOf(Access.HOME_ROLE)
        assertEquals(setOf(Access.CALENDAR), blockingAccess(granted, nothingOn.copy(dayBrief = true)))
        assertEquals(emptySet<Access>(), blockingAccess(granted + Access.CALENDAR, nothingOn.copy(dayBrief = true)))
    }

    @Test
    fun `la ruta del coche pide el calendario y el Bluetooth`() {
        val granted = setOf(Access.HOME_ROLE)
        val route = nothingOn.copy(nowRoute = true)
        assertEquals(setOf(Access.CALENDAR, Access.BLUETOOTH), blockingAccess(granted, route))
        assertEquals(emptySet<Access>(), blockingAccess(granted + Access.CALENDAR + Access.BLUETOOTH, route))
    }

    @Test
    fun `un acceso concedido no falta aunque se use`() {
        val everythingOn =
            AccessUse(
                player = true,
                unreadDots = true,
                lockGesture = true,
                notificationsGesture = true,
                contactPhotos = true
            )
        assertEquals(emptySet<Access>(), blockingAccess(Access.entries.toSet(), everythingOn))
    }

    @Test
    fun `el audio Bluetooth y el acceso a uso nunca bloquean`() {
        val granted = Access.entries.toSet() - Access.BLUETOOTH - Access.USAGE
        assertEquals(emptySet<Access>(), blockingAccess(granted, nothingOn))
    }

    @Test
    fun `los ajustes del sistema, no molestar y la imagen del fondo nunca bloquean`() {
        val granted =
            Access.entries.toSet() - Access.SYSTEM_SETTINGS - Access.DO_NOT_DISTURB - Access.WALLPAPER_IMAGE
        assertEquals(emptySet<Access>(), blockingAccess(granted, nothingOn.copy(player = true)))
    }

    @Test
    fun `las caras sobre el dock piden los contactos`() {
        assertEquals(
            setOf(Access.CONTACTS),
            blockingAccess(setOf(Access.HOME_ROLE), nothingOn.copy(favoritePeople = true))
        )
    }

    @Test
    fun `la ubicación precisa y el registro de llamadas nunca bloquean`() {
        val granted = Access.entries.toSet() - Access.PRECISE_LOCATION - Access.CALL_LOG
        val everythingOn =
            AccessUse(
                player = true,
                unreadDots = true,
                lockGesture = true,
                notificationsGesture = true,
                contactPhotos = true,
                nextEvent = true,
                deviceLocation = true,
                screenTime = true,
                favoritePeople = true,
                bluetoothScene = true,
                dayBrief = true,
                nowRoute = true
            )
        assertEquals(emptyMap<Access, List<AccessReason>>(), accessNeeds(granted, everythingOn))
    }

    @Test
    fun `cada acceso que falta dice qué opciones encendidas lo piden, en su orden`() {
        val use = nothingOn.copy(player = true, unreadDots = true, dayBrief = true, nowRoute = true)
        assertEquals(
            mapOf(
                Access.HOME_ROLE to emptyList(),
                Access.CALENDAR to listOf(AccessReason.DAY_BRIEF, AccessReason.NOW_ROUTE),
                Access.BLUETOOTH to listOf(AccessReason.NOW_ROUTE),
                Access.NOTIFICATIONS to listOf(AccessReason.PLAYER, AccessReason.UNREAD_DOTS)
            ),
            accessNeeds(emptySet(), use)
        )
        // El orden de las claves es el de las filas de Permisos.
        assertEquals(
            listOf(Access.HOME_ROLE, Access.CALENDAR, Access.BLUETOOTH, Access.NOTIFICATIONS),
            accessNeeds(emptySet(), use).keys.toList()
        )
    }

    @Test
    fun `los dos gestos cuentan como un solo motivo`() {
        assertEquals(
            mapOf(Access.ACCESSIBILITY to listOf(AccessReason.HOME_GESTURES)),
            accessNeeds(setOf(Access.HOME_ROLE), nothingOn.copy(lockGesture = true, notificationsGesture = true))
        )
    }

    @Test
    fun `solo la portada, Aspecto, Iconos, Inicio, Dock, Ahora y Escenas llevan la vista previa`() {
        assertEquals(
            setOf(
                SettingsDestination.COVER,
                SettingsDestination.LOOK,
                SettingsDestination.ICONS,
                SettingsDestination.HOME,
                SettingsDestination.DOCK,
                SettingsDestination.NOW,
                SettingsDestination.SCENES
            ),
            SettingsDestination.entries.filter { it.hasPreview }.toSet()
        )
    }

    @Test
    fun `la página del dock deja el dock a la vista al plegar`() {
        assertEquals(PreviewAnchor.BOTTOM, SettingsDestination.DOCK.previewAnchor)
        assertEquals(SettingsDestination.DOCK, SettingsDestination.entries.single { it.id == "dock" })
    }

    @Test
    fun `la portada enseña cada página una sola vez, en sus grupos`() {
        listOf(false, true).forEach { blocked ->
            val pages = coverSections(blocked).flatMap { it.pages }
            assertEquals(SettingsDestination.entries - SettingsDestination.COVER, pages.sortedBy { it.ordinal })
        }
        assertEquals(
            listOf(CoverGroup.WHAT_YOU_SEE, CoverGroup.WHAT_IT_DOES, CoverGroup.APPS, CoverGroup.ALISIO),
            coverSections(blocked = false).map { it.group }
        )
    }

    @Test
    fun `si falta un acceso, Permisos va sola arriba y no se repite en Alisio`() {
        val sections = coverSections(blocked = true)
        assertEquals(CoverSection(null, listOf(SettingsDestination.PERMISSIONS)), sections.first())
        assertEquals(emptyList<SettingsDestination>(), sections.single { it.group == CoverGroup.ALISIO }.pages)
        assertEquals(
            listOf(SettingsDestination.PERMISSIONS),
            coverSections(blocked = false).single { it.group == CoverGroup.ALISIO }.pages
        )
    }

    @Test
    fun `los permisos se reparten en hace falta, sin conceder y concedidos`() {
        val granted = setOf(Access.HOME_ROLE, Access.CONTACTS)
        val groups = accessGroups(granted, blocking = setOf(Access.NOTIFICATIONS, Access.USAGE))
        assertEquals(listOf(Access.NOTIFICATIONS, Access.USAGE), groups.needed)
        assertEquals(listOf(Access.HOME_ROLE, Access.CONTACTS), groups.granted)
        assertEquals(Access.entries - granted - setOf(Access.NOTIFICATIONS, Access.USAGE), groups.missing)
    }

    @Test
    fun `sin nada que falte, el grupo hace falta queda vacío`() {
        val groups = accessGroups(Access.entries.toSet(), blocking = emptySet())
        assertEquals(emptyList<Access>(), groups.needed)
        assertEquals(emptyList<Access>(), groups.missing)
        assertEquals(Access.entries, groups.granted)
    }

    @Test
    fun `la página de escenas tiene su propio id`() {
        assertEquals(SettingsDestination.SCENES, SettingsDestination.entries.single { it.id == "scenes" })
    }

    @Test
    fun `una escena del audio conectado pide el Bluetooth`() {
        assertEquals(
            setOf(Access.BLUETOOTH),
            blockingAccess(setOf(Access.HOME_ROLE), nothingOn.copy(bluetoothScene = true))
        )
    }

    @Test
    fun `Ahora y Escenas anclan la miniatura abajo y los ids de siempre no cambian`() {
        assertEquals(SettingsDestination.NOW, SettingsDestination.entries.single { it.id == "now" })
        assertEquals(PreviewAnchor.BOTTOM, SettingsDestination.NOW.previewAnchor)
        assertEquals(PreviewAnchor.BOTTOM, SettingsDestination.SCENES.previewAnchor)
        // Las claves de historial y los atajos guardan el id: ninguno puede cambiar ni desaparecer.
        assertEquals(
            listOf(
                "cover", "look", "icons", "home", "dock", "gestures", "gemini", "search", "zones", "pause",
                "permissions", "scenes", "now"
            ),
            SettingsDestination.entries.map { it.id }
        )
    }

    @Test
    fun `Mensajes y Tu día llevan a Ahora y Notas a Inicio`() {
        assertEquals(SettingsDestination.NOW, settingDestination("now.messages"))
        assertEquals(SettingsDestination.NOW, settingDestination("now.day_brief"))
        assertEquals(SettingsDestination.HOME, settingDestination("home.notes"))
    }

    @Test
    fun `cada sección del panel de Gemini es un grupo de Gemini`() {
        GeminiSection.entries.forEach { assertEquals(SettingsDestination.GEMINI, settingGroup(it.group)?.destination) }
    }

    @Test
    fun `cada página conserva un id distinto`() {
        val ids = SettingsDestination.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `Lo que hace empieza por Ahora, y Gemini no lleva miniatura`() {
        val features = coverSections(blocked = false).single { it.group == CoverGroup.WHAT_IT_DOES }.pages
        assertEquals(
            listOf(
                SettingsDestination.NOW,
                SettingsDestination.SEARCH,
                SettingsDestination.GESTURES,
                SettingsDestination.GEMINI,
                SettingsDestination.SCENES
            ),
            features
        )
        assertEquals(false, SettingsDestination.GEMINI.hasPreview)
        assertEquals(SettingsDestination.GEMINI, SettingsDestination.entries.single { it.id == "gemini" })
    }

    @Test
    fun `con el general apagado el resumen dice apagado aunque haya funciones encendidas`() {
        assertEquals(
            GeminiSummary.Off,
            geminiSummary(enabled = false, ready = true, on = GeminiFeature.entries.toSet())
        )
    }

    @Test
    fun `sin el modelo listo el resumen lo dice antes de contar`() {
        assertEquals(GeminiSummary.NotReady, geminiSummary(enabled = true, ready = false, on = emptySet()))
    }

    @Test
    fun `listo, el resumen cuenta las funciones encendidas`() {
        val on = setOf(GeminiFeature.WEB, GeminiFeature.ZONES, GeminiFeature.DAY_BRIEF)
        assertEquals(GeminiSummary.Ready(3), geminiSummary(enabled = true, ready = true, on = on))
        assertEquals(GeminiSummary.Ready(0), geminiSummary(enabled = true, ready = true, on = emptySet()))
    }

    @Test
    fun `un enlace cuenta solo sus funciones`() {
        val on = setOf(GeminiFeature.WEB, GeminiFeature.QUICK_REPLIES)
        val messages = GeminiFeature.entries.filter { it.section == GeminiSection.MESSAGES }
        assertEquals(GeminiCount(on = 1, total = 2), geminiCount(on, messages))
        assertEquals(GeminiCount(on = 0, total = 1), geminiCount(on, listOf(GeminiFeature.DAY_BRIEF)))
        assertEquals(GeminiCount(on = 2, total = GeminiFeature.entries.size), geminiCount(on))
    }

    @Test
    fun `cada sección con interruptores tiene al menos una función`() {
        val withFeatures = GeminiFeature.entries.map { it.section }.toSet()
        assertEquals(
            setOf(
                GeminiSection.BAR,
                GeminiSection.CLIP,
                GeminiSection.NOW,
                GeminiSection.MESSAGES,
                GeminiSection.NOTES,
                GeminiSection.ZONES
            ),
            withFeatures
        )
    }
}
