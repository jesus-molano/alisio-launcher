package dev.jesusmolano.alisio.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.jesusmolano.alisio.core.icons.APP_ICON_DP
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.scene.NightLook
import dev.jesusmolano.alisio.core.theme.CUSTOM_ACCENT
import dev.jesusmolano.alisio.core.theme.FontChoice
import dev.jesusmolano.alisio.core.theme.GRAPHITE_BACKGROUND
import dev.jesusmolano.alisio.core.theme.HapticLevel
import dev.jesusmolano.alisio.core.theme.LineTint
import dev.jesusmolano.alisio.core.theme.LineWidth
import dev.jesusmolano.alisio.core.theme.MotionStyle
import dev.jesusmolano.alisio.core.theme.PlateDensity
import dev.jesusmolano.alisio.core.theme.PlateOpacity
import dev.jesusmolano.alisio.core.theme.SEARCH_VEIL_ALPHA
import dev.jesusmolano.alisio.core.theme.SurfaceTone
import dev.jesusmolano.alisio.core.theme.WALLPAPER_ACCENT
import dev.jesusmolano.alisio.core.theme.chosenAccent
import dev.jesusmolano.alisio.core.theme.dayAccent
import dev.jesusmolano.alisio.core.theme.daylight
import dev.jesusmolano.alisio.core.theme.isDarkLine
import dev.jesusmolano.alisio.core.theme.lineColor
import dev.jesusmolano.alisio.core.theme.nightAccent
import dev.jesusmolano.alisio.core.theme.sunMinutes
import dev.jesusmolano.alisio.core.theme.surfaceColors
import dev.jesusmolano.alisio.core.time.ClockSize
import dev.jesusmolano.alisio.core.time.ClockWeight
import java.time.ZonedDateTime

/**
 * Las placas del pie del Inicio (píldora, Ahora, En curso y reproductor) con la opacidad elegida en
 * los ajustes (`Prefs.plateOpacity`). `MainActivity` la fija para toda la actividad, pero solo deben
 * leerla esas placas, en el Inicio y en su miniatura: lo demás flota con [AlisioTokens.Plate].
 */
val LocalHomePlate = staticCompositionLocalOf { HomePlate(GraphiteSurfaces.plate, AlisioTokens.TextSecondary) }

/**
 * Las superficies del tema (DISENO §2.4) con el tono y el tinte elegidos (`Prefs.surfaceTone`,
 * `Prefs.surfaceTint`). Todas salen de [background] y [surface]: el fondo opaco y la hoja.
 */
@Immutable
data class AlisioSurfaces(
    val background: Color,
    val surface: Color,
    val fill: Color,
    val plate: Color,
    val zonesVeil: Color,
    val scrim: Color,
    val searchVeil: Color
) {
    companion object {
        /** Las superficies de [tone], teñidas con [tintAccent] si llega ([surfaceColors]). */
        fun of(tone: SurfaceTone, tintAccent: Color? = null): AlisioSurfaces {
            val colors = surfaceColors(tone, tintAccent?.toArgb())
            val background = Color(colors.background)
            val surface = Color(colors.surface)
            return AlisioSurfaces(
                background = background,
                surface = surface,
                // Sobre negro puro el 6 % de Grafito casi no separa un campo del fondo.
                fill = AlisioTokens.Text.copy(alpha = if (tone == SurfaceTone.BLACK) 0.08f else 0.06f),
                plate = surface.copy(alpha = 0.86f),
                zonesVeil = background.copy(alpha = 0.70f),
                scrim = background.copy(alpha = 0.92f),
                searchVeil = background.copy(alpha = SEARCH_VEIL_ALPHA)
            )
        }
    }
}

/** Las superficies de siempre: lo que vale fuera de [AlisioTheme]. */
val GraphiteSurfaces = AlisioSurfaces.of(SurfaceTone.GRAPHITE)

/**
 * Las superficies de cada actividad ([AlisioTheme]). No es estático: con el tinte cambian con el
 * acento (también el del día, cada minuto) y así solo se recomponen quienes las leen.
 */
val LocalSurfaces = compositionLocalOf { GraphiteSurfaces }

/**
 * El relleno de una placa del Inicio y el color de su texto secundario (motivo, artista, pista y
 * botones grises). Con la placa translúcida el gris de siempre no se lee sobre un fondo claro.
 * [rowMinHeight] y [rowPadding] son la fila de las placas de Ahora con la densidad elegida. Con
 * [compact], Ahora y el reproductor ponen el motivo en la línea del título, y el reproductor y la
 * píldora bajan su alto y su relleno.
 */
data class HomePlate(
    val fill: Color,
    val secondary: Color,
    val rowMinHeight: Dp = AlisioTokens.PlateMinHeight,
    val rowPadding: PaddingValues = AlisioTokens.PlatePadding,
    val compact: Boolean = false
)

/**
 * La calma de la escena Noche (`core/scene`), con el aspecto elegido; `null` fuera de ella. Los iconos
 * de app se pintan con su filtro (`AppIcon`), el Inicio oscurece el fondo y quita los puntos según
 * [NightLook]. `MainActivity` la fija para toda la actividad; los ajustes la vuelven a apagar, porque
 * allí los colores se eligen mirándolos. El de los iconos es un filtro al pintar: no toca el estilo ni
 * la caché de iconos, así que esta no necesita distinguir el aspecto de noche en su clave.
 */
val LocalCalm = staticCompositionLocalOf<NightLook?> { null }

/**
 * La opacidad del velo de noche del Inicio en este fotograma, con su fundido. `MainActivity` la anima
 * una vez para toda la actividad: el Inicio la pinta y la miniatura de los ajustes, que va encima del
 * Inicio real, solo añade lo que falta (`veilOver`). Se lee al dibujar, así el fundido no recompone.
 */
val LocalHomeNightDim = staticCompositionLocalOf<() -> Float> { { 0f } }

/**
 * El acento de cada actividad ([AlisioTheme]). Uno por composición, no un estado global: cada
 * actividad (`MainActivity`, `PinShortcutActivity`) tiene el suyo y no se pisan. No es estático
 * porque cambia en cada fotograma del fundido y así solo se recomponen quienes lo leen.
 */
val LocalAccent = compositionLocalOf { AlisioTokens.Accents.first() }

/** La línea que eligió el dueño, fuera del Inicio ([AlisioTokens.Line]). */
@Immutable
data class LineStyle(val color: Color, val width: Dp)

val LocalLine = compositionLocalOf { LineStyle(AlisioTokens.Text, AlisioTokens.lineWidth(LineWidth.MEDIUM)) }

/**
 * Tokens de docs/DISENO.md §2 que Material 3 no tiene con ese nombre. Ninguna pantalla define
 * colores, alfas, márgenes, radios ni tamaños de letra propios: se cambian aquí.
 */
object AlisioTokens {
    // Color y superficies (§2.4). Fondo, superficie, relleno, placa y velos siguen el tono elegido
    // ([LocalSurfaces]), así que solo se leen al componer.

    /** Fondo opaco: ajustes, barra, pausa. Negro puro con el tono Negro. */
    val Background: Color
        @Composable @ReadOnlyComposable
        get() = LocalSurfaces.current.background

    /** Hoja y superficie elevada. */
    val Surface: Color
        @Composable @ReadOnlyComposable
        get() = LocalSurfaces.current.surface

    /**
     * Texto e iconos sobre el acento (botón principal, interruptor encendido, cifra del punto) y el
     * color con que se mide si un acento es legible. Fijo en el grafito de siempre: no cambia con
     * el tono, así el mismo acento sale igual en los dos y sobre negro solo gana contraste.
     */
    val OnAccent = Color(GRAPHITE_BACKGROUND)
    val Text = Color(0xFFEEF1F6)
    val TextSecondary = Color(0xFF9BA5B4)

    /** Solo para el texto de marcador de un campo. */
    val TextTertiary = Color(0xFF848F9E)

    /**
     * Único relleno dentro de fondo opaco, hoja o placa: campo, chip sin elegir, botón tonal, avatar
     * sin foto, fondo de tesela y pista del interruptor apagado.
     */
    val Fill: Color
        @Composable @ReadOnlyComposable
        get() = LocalSurfaces.current.fill

    /** Todo lo que flota sobre el fondo de pantalla: píldora, Ahora, reproductor, islas, pila y hueco vacío. */
    val Plate: Color
        @Composable @ReadOnlyComposable
        get() = LocalSurfaces.current.plate

    /** Micro-filo superior sutil exclusivo para placas que flotan sobre el fondo de pantalla. */
    val PlateHighlight = Text.copy(alpha = 0.10f)

    /**
     * Las filas del pie del Inicio con la densidad elegida. No llevan placa: se leen por el velo que
     * oscurece el pie ([footerVeil]), y por eso la opacidad elegida solo cambia aquí su texto secundario.
     */
    @Composable
    @ReadOnlyComposable
    fun homePlate(opacity: PlateOpacity, density: PlateDensity = PlateDensity.NORMAL): HomePlate =
        filledPlate(opacity, density).copy(fill = Color.Transparent)

    /** El color del velo del pie del Inicio en su parte más oscura, con la opacidad elegida. */
    @Composable
    @ReadOnlyComposable
    fun footerVeil(opacity: PlateOpacity): Color = Background.copy(
        alpha =
            when (opacity) {
                PlateOpacity.SOLID -> 0.92f
                PlateOpacity.MEDIUM -> 0.74f
                PlateOpacity.LOW -> 0.5f
            }
    )

    /**
     * Las placas con relleno de lo que flota sobre el fondo fuera del Inicio (Hoy). Medias y
     * translúcidas llevan el texto secundario
     * en [Text] al 80 %: sobre una zona blanca del fondo con el velo «Poco», el gris quedaría cerca de
     * 2,5:1 y este pasa de 4,5:1. Por debajo de [PlateOpacity.LOW] ni el texto principal se leería.
     */
    @Composable
    @ReadOnlyComposable
    fun filledPlate(opacity: PlateOpacity, density: PlateDensity = PlateDensity.NORMAL): HomePlate {
        val plate =
            when (opacity) {
                PlateOpacity.SOLID -> HomePlate(Plate, TextSecondary)

                PlateOpacity.MEDIUM, PlateOpacity.LOW ->
                    HomePlate(Surface.copy(alpha = opacity.fillAlpha), Text.copy(alpha = 0.8f))
            }
        return when (density) {
            PlateDensity.NORMAL -> plate

            PlateDensity.COMPACT ->
                plate.copy(rowMinHeight = PlateMinHeightCompact, rowPadding = PlatePaddingCompact, compact = true)
        }
    }

    /** Las zonas van sin placa sobre el fondo de Zonas ([zonesGround]); de aquí sale su gris secundario. */
    @Composable
    @ReadOnlyComposable
    fun zonesPlate(): HomePlate = HomePlate(Color.Transparent, Text.copy(alpha = 0.8f))

    /**
     * El fondo de Zonas con la opacidad elegida: su velo ([ZonesVeil]) más lo que taparía una isla
     * ([PlateOpacity.zonesFillAlpha]), así que el texto se lee igual que dentro de ella.
     */
    @Composable
    @ReadOnlyComposable
    fun zonesGround(opacity: PlateOpacity): Color {
        val veil = ZonesVeil
        return veil.copy(alpha = 1f - (1f - veil.alpha) * (1f - opacity.zonesFillAlpha))
    }

    /** Velo uniforme de Zonas y Hoy sobre el fondo de pantalla. */
    val ZonesVeil: Color
        @Composable @ReadOnlyComposable
        get() = LocalSurfaces.current.zonesVeil

    /** Velo de la barra sobre el fondo de pantalla (`Prefs.searchVeil`); sin él, la barra lleva [Background]. */
    val SearchVeil: Color
        @Composable @ReadOnlyComposable
        get() = LocalSurfaces.current.searchVeil

    /** Velo de Trazo abierto: tapa el Inicio mientras dura el gesto. */
    val Scrim: Color
        @Composable @ReadOnlyComposable
        get() = LocalSurfaces.current.scrim

    /** Contenido de una opción a la que le falta un requisito y de un destino de arrastre imposible. */
    const val DISABLED_ALPHA = 0.38f

    /** Acentos; el primero es el de por defecto. Se guardan por su índice: los nuevos van al final. */
    val Accents =
        listOf(
            Color(0xFF62D8C9),
            Color(0xFF8AB4FF),
            Color(0xFFF2B468),
            Color(0xFFC8A6FF),
            Color(0xFFFF917C),
            Color(0xFFFF9CC2),
            Color(0xFFB4DB74),
            Color(0xFFF1D65E),
            Color(0xFFD9D1C3)
        )

    /** En qué orden se enseñan [Accents]: seguidos por su tono. */
    val AccentOrder = listOf(0, 6, 7, 2, 4, 5, 3, 1, 8)

    /**
     * Acento de la actividad, ya fundido: lo da [AlisioTheme] por [LocalAccent], así que solo se lee
     * al componer. Solo marca lo que hará Enter, lo elegido, la acción principal y una señal viva
     * (§2.5); nunca decora.
     */
    val Accent: Color
        @Composable @ReadOnlyComposable
        get() = LocalAccent.current

    /**
     * La línea elegida, donde no está sobre el fondo de pantalla: el borde de una hoja, el hilo de unas
     * opciones, la bienvenida. Una línea para fondos claros aquí va clara, o no se vería.
     */
    val Line: LineStyle
        @Composable @ReadOnlyComposable
        get() = LocalLine.current

    /** Relleno del destino de Enter y del chip elegido. */
    val AccentSoft: Color
        @Composable @ReadOnlyComposable
        get() = Accent.copy(alpha = 0.14f)

    /**
     * Verde de WhatsApp en el canal principal: sus canales se reconocen por el color aunque el
     * dibujo sea el mismo que el de la llamada normal.
     */
    val WhatsAppGreen = Color(0xFF25D366)

    // Espaciado (§2.2), en rejilla de 4 dp.

    /** El filo: donde empieza todo el contenido, en todas las pantallas. */
    val Edge = 24.dp

    /** Margen exterior de placas, filas, campos y teselas; con sus 12 dp de relleno, su contenido cae en [Edge]. */
    val Outset = 12.dp

    /** Hueco del icono de una fila. */
    val IconSlot = 44.dp

    /** Del hueco del icono al texto: el segundo filo queda a [Edge] + [IconSlot] + [IconGap]. */
    val IconGap = 16.dp
    val RowMinHeight = 56.dp

    /** Aire antes de una etiqueta de sección. */
    val GroupGap = 28.dp

    /** Aire después de una etiqueta de sección. */
    val LabelGap = 8.dp

    /** Aire mínimo: bajo una sub-etiqueta, alrededor de una tarjeta de una lista, entre un texto y su pie. */
    val TightGap = 4.dp

    /** Del dibujo a su nombre, debajo: teselas de app, Zonas y Trazo (§6.1). */
    val IconLabelGap = 6.dp

    /**
     * Del icono al texto en la misma línea de un control (botón, chip, cabecera de tarjeta) y entre
     * chips. Mide lo mismo que [LabelGap], pero es otro papel: ese es vertical y va con las secciones.
     */
    val InlineGap = 8.dp

    /**
     * Aire antes de cada grupo de una página de ajustes: más que [GroupGap], porque allí los grupos son
     * cortos y muchos, y sin tarjetas ni divisores (§4.1) solo el aire los separa.
     */
    val SettingsGroupGap = 36.dp

    /** Aire antes de una sub-etiqueta, dentro de un grupo: menos que entre grupos. */
    val SubGroupGap = 16.dp

    /** Bajo un título de pantalla. */
    val TitleGap = 24.dp

    /** Bajo un título de hoja. */
    val SheetTitleGap = 20.dp

    /** Entre las piezas del pie del Inicio y entre islas. */
    val PlateGap = 12.dp
    val MinTouch = 48.dp

    /**
     * Relleno pequeño de un control (`ui/components`): arriba y abajo en botones y acciones escritas,
     * a los lados de una tesela de elección y entre su dibujo y su nombre. El alto lo fija el mínimo
     * de toque, no este relleno.
     */
    val ControlPadding = 8.dp

    /** Relleno lateral de una píldora: el botón secundario y el chip (a su principio, sin icono). */
    val PillPadding = 16.dp

    // Placas del Inicio (§6.1): Ahora, Tu día, la respuesta rápida y lo copiado.

    /** Alto mínimo de la fila de una placa: el de una fila con secundario (§2.2). */
    val PlateMinHeight = 68.dp

    /** Relleno de la fila de una placa. Al final solo [TightGap]: su botón ya trae 48 dp de toque. */
    val PlatePadding = PaddingValues(start = Outset, top = Outset, end = TightGap, bottom = Outset)

    /**
     * Alto mínimo de una placa del pie con la densidad compacta: el toque mínimo de 48 dp. Con el
     * motivo en la línea del título, la placa cabe en ese alto.
     */
    val PlateMinHeightCompact = 48.dp

    /** [PlatePadding] con la densidad compacta: el mismo filo a los lados y [TightGap] arriba y abajo. */
    val PlatePaddingCompact =
        PaddingValues(start = Outset, top = TightGap, end = TightGap, bottom = TightGap)

    /** Dibujo del botón de cerrar de una placa. */
    val PlateIconSize = 20.dp

    /** Margen de la fila de chips dentro de una placa, a los lados y debajo. */
    val ChipRowInset = 8.dp

    /** Aire entre la barra de estado y la hora del Inicio. */
    val ClockTop = 40.dp

    /** Ancho máximo del título de un evento bajo la hora: se corta y deja sitio a la hora del evento. */
    val GlanceEventTitleMax = 180.dp

    /**
     * Alto de cada renglón bajo la hora (fecha, piezas y notas). Excepción a [MinTouch] elegida por el
     * dueño para que vayan juntos (docs/PLAN.md §11): Compose solo amplía el toque hacia donde no hay
     * otro renglón, así que los de en medio se tocan en unos 32 dp y solo el último gana algo abajo.
     */
    val InfoRow = 32.dp

    /** Lado del icono de una app en el dock, en Zonas y en las teselas: [APP_ICON_DP] a escala normal. */
    val DockIconSize = APP_ICON_DP.dp

    /**
     * Dibujo de los renglones bajo la hora con la letra de las notas (`bodyLarge`): las notas, su
     * evento o alarma y las muestras de los ajustes que se pintan con esa letra.
     */
    val GlanceIconSize = 18.dp

    /**
     * Dibujo de cada pieza de la línea bajo la fecha. Menor que [GlanceIconSize] porque la línea va en
     * `labelLarge`, más pequeña que las notas para que se lea como datos (GlanceLine).
     */
    val GlancePieceIconSize = 16.dp

    /** Alto de las cifras de la hora del Inicio en el tamaño Grande. En sp: sigue la letra del sistema si cabe. */
    val ClockHeight = 104.sp

    /**
     * Grosor del trazo de las horas y de los minutos. Apilada, las horas pesan más que los minutos: sin
     * los dos puntos en medio es lo que las separa. Con una [line] gruesa engordan lo mismo que ella: la
     * hora nunca queda más fina que la línea que sale de su última cifra.
     */
    fun clockStrokes(weight: ClockWeight, stacked: Boolean, line: LineWidth): Pair<Dp, Dp> {
        val (hour, minute) =
            when (weight) {
                ClockWeight.LIGHT -> if (stacked) 3.5.dp to 2.dp else 2.25.dp to 2.25.dp
                ClockWeight.REGULAR -> if (stacked) 6.dp to 3.dp else 4.5.dp to 4.5.dp
                ClockWeight.BOLD -> if (stacked) 9.dp to 5.dp else 8.dp to 8.dp
            }
        val extra = (lineWidth(line) - lineWidth(LineWidth.MEDIUM)).coerceAtLeast(0.dp)
        return hour + extra to minute + extra
    }

    /** Lo que mide la línea del Inicio con cada grosor. */
    fun lineWidth(width: LineWidth): Dp = when (width) {
        LineWidth.FINE -> 1.25.dp
        LineWidth.MEDIUM -> 2.dp
        LineWidth.THICK -> 3.5.dp
    }

    /** Lo que mide la hora del Inicio en cada tamaño, como fracción de [ClockHeight]. */
    fun clockScale(size: ClockSize): Float = when (size) {
        ClockSize.SMALL -> 0.6f
        ClockSize.MEDIUM -> 0.8f
        ClockSize.LARGE -> 1f
    }

    // Radios (§2.3). No hay un quinto: los avatares van en círculo. Los iconos de app siguen la forma
    // elegida en los ajustes, que no es un radio fijo: es [LocalIconShape].
    val PillShape = RoundedCornerShape(28.dp)
    val CardShape = RoundedCornerShape(22.dp)
    val RowShape = RoundedCornerShape(20.dp)

    // Tipografía (§2.1) que no cabe en las ranuras de Material. Las familias salen de la elección
    // de los ajustes, por eso cada estilo se lee al componer.

    /** Reloj del Inicio. */
    val Clock: TextStyle
        @Composable @ReadOnlyComposable
        get() =
            TextStyle(
                fontFamily = LocalAlisioFonts.current.display,
                fontWeight = FontWeight.Light,
                fontSize = 112.sp,
                lineHeight = 112.sp,
                letterSpacing = (-0.045).em,
                // Cifras de ancho fijo: la hora no baila al cambiar de minuto. Inter, Space Grotesk y
                // Roboto traen «tnum» (comprobado en su tabla GSUB); Roboto ya las tiene así de serie.
                fontFeatureSettings = "tnum"
            )

    /** Cifra: el resultado de un cálculo y la hora de una vista previa. */
    val Numeral: TextStyle
        @Composable @ReadOnlyComposable
        get() =
            TextStyle(
                fontFamily = LocalAlisioFonts.current.display,
                fontWeight = FontWeight.Light,
                fontSize = 40.sp,
                lineHeight = 44.sp,
                letterSpacing = (-0.02).em,
                // Como en [Clock]: el resultado de un cálculo no cambia de ancho al escribir.
                fontFeatureSettings = "tnum"
            )

    /** Etiqueta de sección: mayúscula solo inicial, sin interletrado. */
    val SectionLabel: TextStyle
        @Composable @ReadOnlyComposable
        get() =
            TextStyle(
                fontFamily = LocalAlisioFonts.current.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = Text
            )

    /**
     * Sub-etiqueta: el nombre de un control dentro de un grupo («Grosor», «Tono de la noche»). Pesa
     * menos que [SectionLabel] y que el título de una fila para que mande la sección superior.
     */
    val SubLabel: TextStyle
        @Composable @ReadOnlyComposable
        get() =
            TextStyle(
                fontFamily = LocalAlisioFonts.current.text,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = TextSecondary
            )

    /** Nombre bajo un icono: dock, Zonas, Trazo y teselas. */
    val DockLabel: TextStyle
        @Composable @ReadOnlyComposable
        get() =
            TextStyle(
                fontFamily = LocalAlisioFonts.current.text,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                lineHeight = 14.sp
            )

    /** Letra del índice de Trazo y de Resto. */
    val RailLetter: TextStyle
        @Composable @ReadOnlyComposable
        get() =
            TextStyle(
                fontFamily = LocalAlisioFonts.current.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
}

private const val ON_WALLPAPER_SHADOW = 0.45f
private val OnWallpaperShadowBlur = 10.dp

/** El color de lo que va directo sobre el fondo de pantalla, y el de la sombra que lo separa de él. */
@Immutable
data class WallpaperInk(val text: Color, val shadow: Color) {
    companion object {
        val Light = WallpaperInk(AlisioTokens.Text, Color.Black.copy(alpha = ON_WALLPAPER_SHADOW))
        val Dark = WallpaperInk(AlisioTokens.OnAccent, Color.White.copy(alpha = ON_WALLPAPER_SHADOW))
    }
}

/** Claro salvo en lo de arriba del Inicio, que sigue a la línea si el dueño la elige oscura (`Prefs.lineTint`). */
val LocalWallpaperInk = compositionLocalOf { WallpaperInk.Light }

/**
 * El estilo para un texto que va directo sobre el fondo de pantalla: opaco, con el color de
 * [LocalWallpaperInk] y una sombra sin desplazamiento que lo separa del fondo (§3). No se usa dentro de
 * una placa ni sobre fondo opaco.
 */
@Composable
@ReadOnlyComposable
fun TextStyle.onWallpaper(ink: WallpaperInk = LocalWallpaperInk.current): TextStyle {
    val blur = with(LocalDensity.current) { OnWallpaperShadowBlur.toPx() }
    return copy(color = ink.text, shadow = Shadow(ink.shadow, Offset.Zero, blur))
}

/**
 * Superficie mate de «Alisio Instrumento»: fondo plano sin bordes ni sombra, recortado a [shape].
 */
fun Modifier.mattePlate(shape: Shape = AlisioTokens.CardShape, fill: Color): Modifier =
    clip(shape).background(fill, shape)

/**
 * Placa flotante de «Alisio Instrumento II»: mismo relleno mate con un micro-filo superior sutil
 * (0,75 dp, degradado hacia los lados) que separa la placa del fondo de pantalla sin bordes duros
 * ni sombras. Usar solo sobre el wallpaper (nunca en campos, chips ni contenedores opacos). Con un
 * relleno transparente (el pie del Inicio) solo recorta, para que el toque respete la forma.
 */
fun Modifier.floatingPlate(
    shape: Shape = AlisioTokens.CardShape,
    fill: Color,
    highlight: Color = AlisioTokens.PlateHighlight
): Modifier = if (fill.alpha == 0f) {
    clip(shape)
} else {
    clip(shape)
        .background(fill, shape)
        .drawWithCache {
            val stroke = 0.75.dp.toPx()
            val insetX = (size.height * 0.28f).coerceAtMost(24.dp.toPx())
            val brush =
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.18f to highlight,
                    0.82f to highlight,
                    1f to Color.Transparent,
                    startX = insetX,
                    endX = (size.width - insetX).coerceAtLeast(insetX + 1f)
                )
            onDrawWithContent {
                drawContent()
                if (size.width > insetX * 2f) {
                    drawLine(
                        brush = brush,
                        start = Offset(insetX, stroke / 2f),
                        end = Offset(size.width - insetX, stroke / 2f),
                        strokeWidth = stroke
                    )
                }
            }
        }
}

private fun colorScheme(accent: Color, surfaces: AlisioSurfaces): androidx.compose.material3.ColorScheme {
    // Lo que Material pinta como contenedor o contorno usa el único relleno de la guía.
    val fill = surfaces.fill.compositeOver(surfaces.surface)
    return darkColorScheme(
        primary = accent,
        onPrimary = AlisioTokens.OnAccent,
        background = surfaces.background,
        onBackground = AlisioTokens.Text,
        surface = surfaces.surface,
        onSurface = AlisioTokens.Text,
        surfaceContainerLow = surfaces.surface,
        surfaceContainer = fill,
        inverseSurface = surfaces.surface,
        inverseOnSurface = AlisioTokens.Text,
        onSurfaceVariant = AlisioTokens.TextSecondary,
        outline = fill,
        outlineVariant = fill
    )
}

// 12 / 16 sp sin interletrado: Material trae 0,4 sp en bodySmall y 0,5 sp en labelMedium, y la guía
// prohíbe etiquetas con interletrado (§5).
private fun captionStyle(fonts: AlisioFonts) = TextStyle(
    fontFamily = fonts.text,
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.sp
)

private fun typography(fonts: AlisioFonts) = Typography().run {
    copy(
        displayMedium = displayMedium.copy(fontFamily = fonts.display, fontWeight = FontWeight.Light),
        displaySmall = displaySmall.copy(fontFamily = fonts.display, fontWeight = FontWeight.Medium),
        // Título de pantalla.
        headlineLarge =
            headlineLarge.copy(
                fontFamily = fonts.display,
                fontWeight = FontWeight.Medium,
                fontSize = 32.sp,
                lineHeight = 38.sp
            ),
        // Título de hoja y cabecera de persona.
        headlineSmall =
            headlineSmall.copy(
                fontFamily = fonts.display,
                fontWeight = FontWeight.Medium,
                fontSize = 24.sp,
                lineHeight = 30.sp
            ),
        titleLarge = titleLarge.copy(fontFamily = fonts.text, fontWeight = FontWeight.Medium),
        // Título de fila. La jerarquía sale del tamaño y del color, no de la negrita.
        titleMedium =
            titleMedium.copy(
                fontFamily = fonts.text,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                letterSpacing = 0.sp
            ),
        // Sin usos hoy; sin interletrado por si alguna pieza de Material la toma.
        titleSmall = titleSmall.copy(fontFamily = fonts.text, letterSpacing = 0.sp),
        // Texto y campo.
        bodyLarge = bodyLarge.copy(fontFamily = fonts.text, fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
        // Secundario.
        bodyMedium =
            bodyMedium.copy(fontFamily = fonts.text, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
        // Pie pequeño: avisos de Gemini y horas bajo una franja.
        bodySmall = captionStyle(fonts),
        // Acción, botón y chip.
        labelLarge =
            labelLarge.copy(
                fontFamily = fonts.text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.sp
            ),
        // El pie pequeño en Medium: la etiqueta «Ejemplo» y los títulos cortos de Gemini.
        labelMedium = captionStyle(fonts).copy(fontWeight = FontWeight.Medium),
        labelSmall = labelSmall.copy(fontFamily = fonts.text, fontWeight = FontWeight.Medium, letterSpacing = 0.sp)
    )
}

private val AlisioShapes =
    Shapes(
        small = AlisioTokens.RowShape,
        medium = AlisioTokens.RowShape,
        large = AlisioTokens.CardShape,
        extraLarge = AlisioTokens.PillShape
    )

// Pulsado (§2.6): el texto al 8 %, con la forma del elemento. Se define una vez para toda la app.
private const val PRESSED_ALPHA = 0.08f

@OptIn(ExperimentalMaterial3Api::class)
private val Pressed =
    RippleConfiguration(
        color = AlisioTokens.Text,
        rippleAlpha = RippleAlpha(PRESSED_ALPHA, PRESSED_ALPHA, PRESSED_ALPHA, PRESSED_ALPHA)
    )

/**
 * El acento elegido: uno de [AlisioTokens.Accents] por su índice, con [CUSTOM_ACCENT] el color propio
 * [custom] y con [WALLPAPER_ACCENT] el del fondo [wallpaper] (ya legible, `wallpaperAccent`). Lo que
 * falta cae en el primero de la paleta ([chosenAccent]).
 */
fun accentColor(index: Int, custom: Int?, wallpaper: Int? = null): Color =
    Color(chosenAccent(index, custom, wallpaper, AccentArgbs))

/**
 * El tono de la noche elegido: uno de [AlisioTokens.Accents] por su índice o, con [CUSTOM_ACCENT], el
 * propio [custom], ya legible con el texto de los botones encima ([nightAccent]).
 */
fun nightAccentColor(index: Int, custom: Int?): Color =
    Color(nightAccent(index, custom, AccentArgbs, AlisioTokens.OnAccent.toArgb()))

// Se llama en cada recomposición del Inicio y en cada paso del deslizador: la lista se crea una vez.
private val AccentArgbs = AlisioTokens.Accents.map { it.toArgb() }

/**
 * El color del día: el acento elegido de día y [night] de noche ([nightAccentColor]), con el paso
 * suave de la salida y la puesta del sol de ese sitio ([daylight]). Sin coordenadas se calcula para
 * la zona horaria. Siempre legible con el texto de los botones encima.
 */
fun dayAccentColor(day: Color, night: Color, now: ZonedDateTime, latitude: Double?, longitude: Double?): Color {
    val sun = sunMinutes(now.toLocalDate(), now.zone, latitude, longitude)
    val light = daylight(now.hour * 60 + now.minute, sun)
    return Color(dayAccent(day.toArgb(), night.toArgb(), light, AlisioTokens.OnAccent.toArgb()))
}

/**
 * @param accent el acento de toda la app ([accentColor]). Al cambiar se funde con [AlisioMotion.screen];
 *   con «Quitar animaciones» del sistema el paso es inmediato.
 * @param instantAccent el acento sigue al dedo sin fundido: un deslizador de color daría un color
 *   que siempre llega tarde.
 * @param font familias de toda la interfaz.
 * @param iconShape forma de los iconos de app y de lo que los acompaña ([LocalIconShape]).
 * @param iconScale tamaño de los iconos de app en el dock, Zonas y Trazo ([LocalIconScale]).
 * @param surfaceTone tono de fondo, hojas y placas ([LocalSurfaces]).
 * @param surfaceTint si esas superficies llevan un poco de [accent].
 * @param motion el estilo de movimiento; se escribe en [AlisioMotion.style], que leen todas las piezas.
 * @param haptics el nivel de vibración; se escribe en [AlisioHaptics.level].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlisioTheme(
    accent: Color = AlisioTokens.Accents.first(),
    instantAccent: Boolean = false,
    font: FontChoice = FontChoice.PAIR,
    iconShape: IconShape = IconShape.ROUNDED,
    iconScale: IconScale = IconScale.NORMAL,
    surfaceTone: SurfaceTone = SurfaceTone.GRAPHITE,
    surfaceTint: Boolean = false,
    motion: MotionStyle = MotionStyle.SERENE,
    haptics: HapticLevel = HapticLevel.NORMAL,
    lineTint: LineTint = LineTint.WHITE,
    lineCustom: Int? = null,
    lineWidth: LineWidth = LineWidth.MEDIUM,
    content: @Composable () -> Unit
) {
    // Tras componer y no durante: escribir un estado que esta misma composición lee la repetiría.
    SideEffect {
        AlisioMotion.style = motion
        AlisioHaptics.level = haptics
    }
    // Con el acento de destino, no con el fundido: teñir en cada fotograma del fundido recompondría
    // todo lo que pinta una superficie. El tinte es tan leve que el salto no se nota.
    val tintAccent = accent.takeIf { surfaceTint }
    val surfaces = remember(surfaceTone, tintAccent) { AlisioSurfaces.of(surfaceTone, tintAccent) }
    val shown by animateColorAsState(
        targetValue = accent,
        // Siempre la curva Serena: un muelle que rebasa el destino pasaría un instante por otro color.
        animationSpec = if (instantAccent) snap() else AlisioMotion.screen(MotionStyle.SERENE),
        label = "accent"
    )
    val white = AlisioTokens.Text.toArgb()
    val chosenLine = lineColor(lineTint, lineCustom, white, dark = white, accent = accent.toArgb())
    val line by animateColorAsState(
        targetValue = if (isDarkLine(chosenLine)) AlisioTokens.Text else Color(chosenLine),
        animationSpec = if (instantAccent) snap() else AlisioMotion.screen(MotionStyle.SERENE),
        label = "line"
    )
    val fonts = remember(font) { fontsFor(font) }
    // Se lee una vez por actividad: cada lectura de animationsOn registra su propio observador.
    val animationsOn = AlisioMotion.animationsOn()
    MaterialTheme(
        // Con el destino, no con el color fundido: el esquema de Material es estático y cambiarlo en
        // cada fotograma recompondría toda la app. Las piezas de Alisio leen [LocalAccent].
        colorScheme = remember(accent, surfaces) { colorScheme(accent, surfaces) },
        typography = remember(fonts) { typography(fonts) },
        shapes = AlisioShapes
    ) {
        CompositionLocalProvider(
            LocalAccent provides shown,
            LocalLine provides LineStyle(line, AlisioTokens.lineWidth(lineWidth)),
            LocalSurfaces provides surfaces,
            LocalAlisioFonts provides fonts,
            LocalRippleConfiguration provides Pressed,
            LocalIconShape provides IconOutlineShape.of(iconShape),
            LocalIconScale provides iconScale,
            LocalAnimationsOn provides animationsOn,
            content = content
        )
    }
}
