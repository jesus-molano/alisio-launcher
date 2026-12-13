package dev.jesusmolano.alisio.core.theme

/**
 * Cuánto tapan el fondo de pantalla las placas del pie del Inicio (píldora, Ahora, En curso y
 * reproductor). [fillAlpha] es el alfa de su relleno (`AlisioTokens.homePlate`): [SOLID] es la placa
 * de siempre. Es una opción del dueño frente a DISENO §2.4, que deja la placa a 0,86.
 */
enum class PlateOpacity(val fillAlpha: Float) {
    SOLID(0.86f),
    MEDIUM(0.62f),

    // Con el velo de abajo sobre un fondo blanco el texto aún queda por encima de 4,5:1 (PlateOpacityTest).
    LOW(0.25f);

    /**
     * El alfa del relleno de las islas de Zonas (`AlisioTokens.zonesPlate`). Zonas ya lleva su velo
     * uniforme de 0,70 debajo, así que con los alfas del Inicio Medio y Ligero casi no se distinguían
     * de Sólido; con estos el texto sigue por encima de 4,5:1 sobre blanco (PlateOpacityTest).
     */
    val zonesFillAlpha: Float
        get() = when (this) {
            SOLID -> fillAlpha
            MEDIUM -> 0.45f
            LOW -> 0.15f
        }
}
