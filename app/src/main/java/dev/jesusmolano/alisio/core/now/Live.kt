package dev.jesusmolano.alisio.core.now

/**
 * Lo que interesa de una notificación para saber si es algo en curso (docs/IDEAS.md §2.7): un viaje,
 * un temporizador, un pedido. Solo banderas y tiempos; el texto lo guarda quien la lee, en memoria.
 *
 * @param promoted lleva la marca de Live Update del sistema (`FLAG_PROMOTED_ONGOING`).
 * @param isMedia es el aviso de un reproductor (con sesión multimedia).
 * @param launchable si el paquete tiene una actividad de inicio en el perfil del aviso: lo que no se
 *   puede abrir desde la lista de apps (System UI, servicios de One UI) no es de una app del dueño.
 *   Es perezoso porque mirarlo cuesta una llamada al sistema: [isLive] solo lo pide cuando todo lo
 *   demás ya dice que sí.
 */
class LiveSignals(
    val key: String,
    val packageName: String,
    val ongoing: Boolean,
    val promoted: Boolean,
    val category: String?,
    val hasProgress: Boolean,
    val usesChronometer: Boolean,
    val isMedia: Boolean,
    val postedAt: Long,
    launchable: () -> Boolean = { true }
) {
    val launchable: Boolean by lazy(LazyThreadSafetyMode.NONE, launchable)
}

// Paquetes del sistema que publican avisos permanentes y promocionados (la actividad de medios de
// Samsung llega como System UI) y que nunca son algo en curso del dueño, aunque se pudieran abrir.
private val SYSTEM_PACKAGES = setOf("android", "com.android.systemui")

// Categorías de Android para cosas en curso. One UI publica muchas sin la marca de Live Update, así
// que estas se aceptan también si llevan progreso o cronómetro. «call» es la llamada en curso, que
// cuenta el tiempo con cronómetro: con la barra de estado oculta, el Inicio no tendría otro aviso de
// ella. La llamada que aún suena no lleva cronómetro y no entra: la saca a pantalla completa el sistema.
private val LIVE_CATEGORIES = setOf("navigation", "progress", "transport", "stopwatch", "call")

/**
 * Si la notificación cuenta como algo en curso. Un reproductor nunca: ya tiene su placa. Lo marcado
 * como Live Update vale siempre; lo demás, solo si es permanente, de una categoría de cosas en curso
 * y con algo que avanza (progreso o cronómetro): así no entra cualquier aviso fijo. Solo de apps que
 * se pueden abrir ([LiveSignals.launchable]) y nunca del sistema: el sitio de Ahora es el más alto.
 * La llamada en curso es la excepción: en One UI la publica `com.samsung.android.incallui`, que no
 * tiene icono de inicio, y sin ella la regla de «call» no serviría en el teléfono de destino.
 */
fun isLive(signals: LiveSignals): Boolean {
    if (signals.isMedia || signals.packageName in SYSTEM_PACKAGES) return false
    val advancing = signals.hasProgress || signals.usesChronometer
    val live = signals.promoted || (signals.ongoing && signals.category in LIVE_CATEGORIES && advancing)
    if (!live) return false
    val callInProgress = signals.ongoing && signals.category == CATEGORY_CALL && signals.usesChronometer
    // launchable va el último: es lo único que cuesta una llamada al sistema.
    return callInProgress || signals.launchable
}

private const val CATEGORY_CALL = "call"

/**
 * De todo lo que está en curso, lo último en publicarse; `null` si no hay nada. Se salta lo ocultado
 * con la X ([hiddenKeys], por clave: un aviso en curso se actualiza sin cambiar de clave) y las apps
 * que el dueño no quiere ver aquí ([mutedPackages]); así sale lo siguiente en curso, si lo hay.
 * [signals] se llama una sola vez por elemento.
 */
fun <T> chooseLive(
    items: List<T>,
    hiddenKeys: Set<String> = emptySet(),
    mutedPackages: Set<String> = emptySet(),
    signals: (T) -> LiveSignals
): T? = items
    .map { it to signals(it) }
    .filter { (_, s) -> s.key !in hiddenKeys && s.packageName !in mutedPackages && isLive(s) }
    .maxByOrNull { it.second.postedAt }
    ?.first
