package dev.jesusmolano.alisio.core.time

/**
 * Las posiciones de la hora que cambian de [old] a [new], para fundir solo esas cifras. Con el mismo
 * largo y cifras de ancho fijo (`tnum`) cada cifra cae donde estaba; si el largo cambia (9:59 → 10:00)
 * todo se mueve, y la hora entera se funde.
 */
fun changedDigits(old: String, new: String): Set<Int> = if (old.length != new.length) {
    (0 until maxOf(old.length, new.length)).toSet()
} else {
    new.indices.filter { old[it] != new[it] }.toSet()
}
