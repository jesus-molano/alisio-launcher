package dev.jesusmolano.alisio.core.ui

/**
 * Política de cierre por arrastre desde el cuerpo de una hoja inferior (`AlisioSheet`).
 */
enum class SheetDismissPolicy {
    /** Solo se cierra desde el asa, la cabecera fija, el fondo o el gesto atrás. */
    HANDLE_AND_HEADER_ONLY,

    /** Permite cerrar arrastrando el contenido únicamente si el gesto empezó arriba del todo. */
    CONTENT_FROM_TOP
}

/**
 * Decide si un sobrante de scroll o fling vertical descendente dentro de una hoja inferior debe
 * consumirse para evitar que Material 3 `ModalBottomSheet` cierre la hoja accidentalmente al llegar
 * al tope de una lista (basta soltar a >= 125 dp/s con 1 px de desplazamiento).
 */
class SheetDragGate(var policy: SheetDismissPolicy = SheetDismissPolicy.HANDLE_AND_HEADER_ONLY) {
    private var scrolledInGesture = false

    /** Registra que el contenido ha consumido desplazamiento vertical en el gesto actual. */
    fun onContentScrolled(consumedY: Float) {
        if (consumedY != 0f) scrolledInGesture = true
    }

    /**
     * Devuelve `true` si el sobrante descendente [availableY] debe bloquearse para que no llegue al
     * cierre de la hoja. En [SheetDismissPolicy.CONTENT_FROM_TOP], un gesto que empezó desplazado o
     * ya movió la lista no puede convertirse en cierre al chocar con el tope.
     */
    fun shouldConsumePostScroll(availableY: Float, consumedY: Float): Boolean {
        if (consumedY != 0f) scrolledInGesture = true
        if (availableY <= 0f) return false
        return when (policy) {
            SheetDismissPolicy.HANDLE_AND_HEADER_ONLY -> true
            SheetDismissPolicy.CONTENT_FROM_TOP -> scrolledInGesture
        }
    }

    /**
     * Devuelve `true` si la velocidad descendente sobrante [availableY] debe consumirse en
     * `onPostFling` y reinicia el estado del gesto para el siguiente toque.
     */
    fun shouldConsumePostFling(availableY: Float): Boolean {
        val consume =
            availableY > 0f &&
                when (policy) {
                    SheetDismissPolicy.HANDLE_AND_HEADER_ONLY -> true
                    SheetDismissPolicy.CONTENT_FROM_TOP -> scrolledInGesture
                }
        scrolledInGesture = false
        return consume
    }
}
