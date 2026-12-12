package dev.jesusmolano.alisio.data.apps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.Xml
import androidx.core.content.res.ResourcesCompat
import dev.jesusmolano.alisio.core.icons.AppFilterTheme
import dev.jesusmolano.alisio.core.icons.appFilterComponent
import org.xmlpull.v1.XmlPullParser

/** Paquete de iconos instalado, de los que siguen el formato de ADW y Nova (`appfilter.xml`). */
class IconPackInfo(val packageName: String, val label: String)

/** Las capas de un paquete para vestir una app que no cubre (ver `AppFilterTheme`), ya leídas. */
class PackLayers(val back: Drawable?, val mask: Drawable?, val upon: Drawable?, val scale: Float)

private const val TAG = "IconPacks"

// Los paquetes se anuncian con una actividad que atiende alguna de estas acciones.
private val THEME_ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")

/** Paquetes de iconos instalados. Necesita las acciones de [THEME_ACTIONS] en `<queries>`. */
fun installedIconPacks(context: Context): List<IconPackInfo> {
    val packageManager = context.packageManager
    return THEME_ACTIONS
        .flatMap { packageManager.queryIntentActivities(Intent(it), 0) }
        .distinctBy { it.activityInfo.packageName }
        .map { IconPackInfo(it.activityInfo.packageName, it.loadLabel(packageManager).toString()) }
        .sortedBy { it.label.lowercase() }
}

/**
 * Iconos de un paquete: su `appfilter.xml` dice qué dibujo corresponde a cada actividad de inicio.
 * Si el paquete se ha desinstalado o no se puede leer, no cubre ninguna app.
 */
class IconPack private constructor(
    private val packageName: String,
    private val resources: Resources,
    private val drawableByComponent: Map<String, String>,
    private val theme: AppFilterTheme
) {
    fun iconFor(component: ComponentName): Drawable? = drawableName(component)?.let(::drawable)

    /**
     * Si el paquete trae alguna capa (`iconback`, `iconmask` o `iconupon`) para vestir las apps que
     * no cubre. Sin ellas, «Como el paquete» dibuja lo mismo que «Iconos originales».
     */
    val hasFallbackLayers: Boolean get() = !theme.isEmpty

    /**
     * Las capas con que el paquete viste una app que no cubre, o `null` si no trae ninguna o ninguna
     * se deja leer. Dibujos nuevos en cada llamada: quien los pinta les cambia los límites.
     */
    fun layersFor(component: ComponentName): PackLayers? {
        if (theme.isEmpty) return null
        val layers =
            PackLayers(
                back = theme.backFor(component.flattenToString())?.let(::drawable),
                mask = theme.mask?.let(::drawable),
                upon = theme.upon?.let(::drawable),
                scale = theme.scale
            )
        return layers.takeUnless { it.back == null && it.mask == null && it.upon == null }
    }

    /** El nombre del dibujo que el paquete tiene para esa actividad, o `null` si no la cubre. */
    fun drawableName(component: ComponentName): String? = drawableByComponent[component.flattenToString()]

    /** Un dibujo del paquete por su nombre; `null` si no existe o no se deja leer. */
    fun drawable(name: String): Drawable? {
        // Los paquetes nombran sus dibujos en el XML: no hay otra forma de llegar a ellos.
        @Suppress("DiscouragedApi")
        val id = resources.getIdentifier(name, "drawable", packageName)
        if (id == 0) return null
        return try {
            ResourcesCompat.getDrawable(resources, id, null)
        } catch (e: Resources.NotFoundException) {
            Log.w(TAG, "El paquete $packageName no tiene el dibujo $name", e)
            null
        }
    }

    /**
     * Todos los dibujos del paquete, para elegir cualquiera. Los paquetes de ADW los listan en
     * `drawable.xml`; el que no lo trae ofrece al menos los que asigna en su `appfilter.xml`.
     */
    val names: List<String> by lazy {
        val listed =
            try {
                readXml(resources, packageName, "drawable") { parser ->
                    val result = LinkedHashSet<String>()
                    while (parser.next() != XmlPullParser.END_DOCUMENT) {
                        if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
                        parser.getAttributeValue(null, "drawable")?.takeIf { it.isNotBlank() }?.let(result::add)
                    }
                    result.toList()
                }
            } catch (e: Exception) {
                // Sin lista o ilegible: quedan los dibujos del appfilter.
                Log.w(TAG, "El paquete $packageName no lista sus dibujos", e)
                emptyList()
            }
        listed.ifEmpty { drawableByComponent.values.distinct().sorted() }
    }

    companion object {
        fun load(context: Context, packageName: String): IconPack? = try {
            val resources = context.packageManager.getResourcesForApplication(packageName)
            val (items, theme) = readAppFilter(resources, packageName)
            IconPack(packageName, resources, items, theme)
        } catch (e: Exception) {
            // Desinstalado, o con un appfilter.xml que no se deja leer: se sigue sin paquete.
            Log.w(TAG, "No se ha podido leer el paquete de iconos $packageName", e)
            null
        }

        /** El filtro puede venir como recurso XML o como archivo en `assets`. */
        private fun readAppFilter(
            resources: Resources,
            packageName: String
        ): Pair<Map<String, String>, AppFilterTheme> = readXml(resources, packageName, "appfilter", ::parseAppFilter)

        /** Un XML del paquete por su nombre, como recurso o como archivo en `assets`. */
        private fun <T> readXml(
            resources: Resources,
            packageName: String,
            name: String,
            parse: (XmlPullParser) -> T
        ): T {
            @Suppress("DiscouragedApi")
            val id = resources.getIdentifier(name, "xml", packageName)
            if (id != 0) return resources.getXml(id).use(parse)
            return resources.assets.open("$name.xml").use { stream ->
                parse(Xml.newPullParser().apply { setInput(stream, null) })
            }
        }

        /**
         * Lee los `<item component="ComponentInfo{paquete/actividad}" drawable="nombre"/>` y, en la
         * misma pasada, las etiquetas que visten las apps sin dibujo (`AppFilterTheme.Builder`).
         */
        private fun parseAppFilter(parser: XmlPullParser): Pair<Map<String, String>, AppFilterTheme> {
            val result = HashMap<String, String>()
            val theme = AppFilterTheme.Builder()
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                if (parser.name != "item") {
                    if (parser.name in THEME_TAGS) theme.tag(parser.name, attributes(parser))
                    continue
                }
                val component = parser.getAttributeValue(null, "component") ?: continue
                val drawable = parser.getAttributeValue(null, "drawable") ?: continue
                appFilterComponent(component)?.let { result.putIfAbsent(it, drawable) }
            }
            return result to theme.build()
        }

        private fun attributes(parser: XmlPullParser): Map<String, String> =
            (0 until parser.attributeCount).associate { parser.getAttributeName(it) to parser.getAttributeValue(it) }

        private val THEME_TAGS = setOf("iconback", "iconmask", "iconupon", "scale")
    }
}
