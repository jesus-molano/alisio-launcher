package dev.jesusmolano.alisio.core.search

/**
 * Categoría que una app declara en Android (`ApplicationInfo.category`), desacoplada de Android:
 * la convierte `data/apps`.
 */
enum class AppCategory {
    GAME,
    AUDIO,
    VIDEO,
    IMAGE,
    SOCIAL,
    NEWS,
    MAPS,
    PRODUCTIVITY,
    ACCESSIBILITY,
    UNDEFINED
}
