package dev.jesusmolano.alisio.core.apps

/** Paquete de Play Store: el instalador que deja una ficha de Play útil para la app. */
const val PLAY_STORE_PACKAGE = "com.android.vending"

/**
 * Si el Interior de app ofrece «Ver en Play Store» y «Compartir». Solo con apps instaladas desde
 * Play: una instalada a mano o desde Galaxy Store llevaría a una ficha vacía o a otra app.
 *
 * @param installer el instalador que da `PackageManager.getInstallSourceInfo`; `null` si no se sabe.
 */
fun hasPlayListing(installer: String?): Boolean = installer == PLAY_STORE_PACKAGE

/** El enlace web de la ficha de Play de [packageName]: es lo que se comparte, porque abre en cualquier sitio. */
fun playStoreLink(packageName: String): String = "https://play.google.com/store/apps/details?id=$packageName"
