package dev.jesusmolano.alisio.core.lock

/**
 * Nombre de la preferencia del candado (`Prefs.hiddenLock`). Es estado del teléfono, como haber visto
 * la bienvenida: no viaja en la copia y cargar una copia conserva el valor actual. Si la copia lo
 * pisara, importar una copia antigua apagaría el candado sin pedir la huella.
 */
const val HIDDEN_LOCK_KEY = "hidden_lock"

/**
 * Apps visibles bloqueadas por biometría (`Prefs.lockedApps`): clave por teléfono, excluida de la
 * copia de seguridad para que restaurar una copia no quite el bloqueo de ninguna app.
 */
const val LOCKED_APPS_KEY = "locked_apps"

/** Serializa un [LockTarget] como `<paquete>#<serie>` para guardarlo en DataStore. */
fun encodeLockTarget(target: LockTarget): String = "${target.packageName}#${target.userSerial}"

/** Convierte las claves guardadas con [encodeLockTarget] ignorando entradas malformadas. */
fun decodeLockTargets(raw: Set<String>): Set<LockTarget> = buildSet {
    for (entry in raw) {
        val sep = entry.lastIndexOf('#')
        if (sep <= 0) continue
        val pkg = entry.substring(0, sep)
        val serial = entry.substring(sep + 1).toLongOrNull() ?: continue
        if (pkg.isNotBlank()) add(LockTarget(pkg, serial))
    }
}
