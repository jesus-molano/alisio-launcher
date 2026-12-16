package dev.jesusmolano.alisio.core.ai

/**
 * Lo que se pide a Gemini Nano en segundo plano o bajo demanda pasiva. Cada tarea tiene su
 * [TaskSpec] ([specOf]) y escribe su propio texto en su módulo antes de llamar a
 * `GeminiNano.generate`.
 */
enum class GeminiTask {
    /** Una orden de la barra o de una nota convertida en JSON (cita, alarma, llamada…). */
    INTENT,

    /** La frase de Tu día. */
    DAY_BRIEF,

    /** Recomendaciones de playlists a partir del historial local de música y el contexto. */
    PLAYLISTS,

    /** Repartir apps en Zonas. */
    ZONES
}

/** Cómo se limpia la salida de Nano antes de dársela a quien la pidió ([nanoOutput]). */
enum class Output {
    /** Texto para leer: sin markdown, con viñetas «• » ([plainText]). */
    PLAIN,

    /** JSON para un lector: sin vallas; `plainText` lo estropearía (cambia «- » y quita comillas invertidas). */
    JSON
}

/**
 * Cómo se pide cada [GeminiTask].
 *
 * @param maxInputChars lo que cabe de lo escrito o lo copiado; entrada y salida comparten unos 4.000 tokens.
 * @param yields si una petición de la barra la cancela: es trabajo del Inicio o de Zonas, que se puede
 *   repetir, y el dueño espera a la barra con el dedo puesto.
 * @param busyRetries cuántas veces se repite sola con BUSY tras su espera ([nanoBackoff]).
 */
data class TaskSpec(
    val temperature: Float,
    val maxOutputTokens: Int,
    val maxInputChars: Int,
    val output: Output,
    val yields: Boolean = false,
    val busyRetries: Int = 0
)

// Los topes de cada tarea salen de los diseños de G4: lo justo para la respuesta que se pinta.
private const val BAR_TEMPERATURE = 0.2f
private const val INTENT_MAX_INPUT = 500

// Deja sitio al texto de un mensaje dentro del JSON: cortado, el JSON queda sin cerrar y no se lee.
private const val INTENT_MAX_OUTPUT = 200
private const val BRIEF_MAX_INPUT = 2_000
private const val BRIEF_MAX_OUTPUT = 80
private const val PLAYLIST_TEMPERATURE = 0.4f
private const val PLAYLIST_MAX_INPUT = 1_500
private const val PLAYLIST_MAX_OUTPUT = 260
private const val ZONES_MAX_OUTPUT = 512

// La barra repite una vez con BUSY; Zonas, que es largo y pedido, hasta cinco (docs de ML Kit: de 5 a 10).
private const val BAR_BUSY_RETRIES = 1
private const val ZONES_BUSY_RETRIES = 5

/**
 * La [TaskSpec] de [task]. Lo que lee un programa (JSON) va con temperatura 0.
 */
fun specOf(task: GeminiTask): TaskSpec = when (task) {
    GeminiTask.INTENT ->
        TaskSpec(0f, INTENT_MAX_OUTPUT, INTENT_MAX_INPUT, Output.JSON, busyRetries = BAR_BUSY_RETRIES)

    GeminiTask.DAY_BRIEF ->
        TaskSpec(BAR_TEMPERATURE, BRIEF_MAX_OUTPUT, BRIEF_MAX_INPUT, Output.PLAIN, yields = true)

    GeminiTask.PLAYLISTS ->
        TaskSpec(
            PLAYLIST_TEMPERATURE,
            PLAYLIST_MAX_OUTPUT,
            PLAYLIST_MAX_INPUT,
            Output.JSON,
            yields = true,
            busyRetries = BAR_BUSY_RETRIES
        )

    GeminiTask.ZONES ->
        TaskSpec(0f, ZONES_MAX_OUTPUT, GEMINI_MAX_INPUT, Output.JSON, yields = true, busyRetries = ZONES_BUSY_RETRIES)
}

/** Lo que devuelve `GeminiNano.generate`. */
sealed interface NanoResult {
    /** La salida ya limpia según su [Output]. Nunca en blanco. */
    data class Ok(val text: String) : NanoResult

    data class Failed(val reason: NanoFailure) : NanoResult

    /** Una petición de la barra ha cancelado esta ([TaskSpec.yields]): se puede pedir otra vez luego. */
    data object Yielded : NanoResult
}

// Con BUSY sin plazo, la espera empieza en 1 s y se dobla en cada intento, hasta 32 s.
private const val BUSY_BASE_MILLIS = 1_000L
private const val BUSY_MAX_SHIFT = 5

// Con la cuota agotada y sin plazo, ML Kit pide esperar una hora.
private const val QUOTA_DEFAULT_MILLIS = 60 * 60_000L

/**
 * Cuándo se puede volver a pedir a Nano tras [failure], según ML Kit: con BUSY, tras [retryDelayMillis]
 * o, sin él, con espera exponencial por [attempt]; con QUOTA, tras [retryDelayMillis] o una hora. Con
 * cualquier otro fallo no sirve repetir y da `null`. La cuota es por app: quien la recibe la guarda para
 * todas las peticiones (`GeminiNano.quotaUntil`).
 */
fun nanoBackoff(failure: NanoFailure, retryDelayMillis: Long, now: Long, attempt: Int = 0): Long? = when (failure) {
    NanoFailure.BUSY ->
        now + if (retryDelayMillis > 0) retryDelayMillis else BUSY_BASE_MILLIS shl attempt.coerceIn(0, BUSY_MAX_SHIFT)

    NanoFailure.QUOTA -> now + if (retryDelayMillis > 0) retryDelayMillis else QUOTA_DEFAULT_MILLIS

    else -> null
}

private val Fence = Regex("""^\s*```[\w-]*\s*\n?|\n?\s*```\s*$""")

/**
 * Limpia la salida cruda de Nano según [output]. Nano envuelve a veces el JSON o el texto en vallas de
 * markdown aunque se le pida que no; solo [Output.PLAIN] pasa por [plainText].
 */
fun nanoOutput(raw: String, output: Output): String = when (output) {
    Output.PLAIN -> plainText(raw)
    Output.JSON -> raw.replace(Fence, "").trim()
}

/**
 * Por qué el modelo no está o no se puede usar, para decirlo en Ajustes → Búsqueda → Gemini Nano.
 * Sale del código de `GenAiException` de AICore ([nanoReason]).
 */
enum class NanoReason {
    /** AICore falta o está desactivado. */
    NO_AICORE,

    /** Hay que actualizar AICore o Android. */
    UPDATE_NEEDED,

    /** El teléfono no lo admite (o tiene el bootloader abierto). */
    NOT_SUPPORTED,

    /** AICore dice que no está sin dar un código: puede estar preparándose tras una actualización. */
    NOT_NOW,

    /** No cabe el modelo. */
    NO_SPACE,

    /** Android ha limitado el uso de Alisio por batería. */
    QUOTA,

    /** Ocupado con otra app. */
    BUSY,

    /** Solo funciona con Alisio a la vista. */
    BACKGROUND,

    /** Un código que no se conoce. */
    OTHER
}

/**
 * Traduce el código de `GenAiException.ErrorCode` (ML Kit GenAI 1.0.0) a [NanoReason]; `null`, cuando
 * `checkStatus` dice UNAVAILABLE sin excepción, es [NanoReason.NOT_NOW].
 */
fun nanoReason(errorCode: Int?): NanoReason = when (errorCode) {
    null -> NanoReason.NOT_NOW

    // NOT_AVAILABLE
    8 -> NanoReason.NO_AICORE

    // NEEDS_SYSTEM_UPDATE, AICORE_INCOMPATIBLE
    604, -101 -> NanoReason.UPDATE_NEEDED

    // NOT_SUPPORTED, FEATURE_NOT_FOUND
    16, 606 -> NanoReason.NOT_SUPPORTED

    // NOT_ENOUGH_DISK_SPACE
    501 -> NanoReason.NO_SPACE

    // PER_APP_BATTERY_USE_QUOTA_EXCEEDED
    27 -> NanoReason.QUOTA

    // BUSY
    9 -> NanoReason.BUSY

    // BACKGROUND_USE_BLOCKED
    30 -> NanoReason.BACKGROUND

    else -> NanoReason.OTHER
}

/**
 * Lo que cabe de entrada. Gemini Nano admite unos 4.000 tokens entre entrada y salida; 6.000
 * caracteres dejan sitio a las instrucciones y a la respuesta en español o en inglés.
 */
const val GEMINI_MAX_INPUT = 6_000

/** Si Gemini Nano está en el teléfono, según `checkStatus` de AICore. */
enum class NanoAvailability {
    /** Aún no se ha mirado. */
    UNKNOWN,

    /** Este teléfono no lo tiene (o el sistema no lo deja usar ahora). */
    UNAVAILABLE,

    /** Lo tiene, pero falta bajar el modelo: lo baja Android, no Alisio. */
    DOWNLOADABLE,

    /** Android lo está bajando. */
    DOWNLOADING,

    /** Listo para usar. */
    AVAILABLE
}

/** Por qué no ha respondido Nano, en lo que le importa al dueño. */
enum class NanoFailure {
    /** Ocupado con otra app: probar en un momento. */
    BUSY,

    /** Android limita cuánto lo usa cada app para cuidar la batería: probar más tarde. */
    QUOTA,

    /** El modelo no está (sin bajar, o el teléfono no lo tiene). */
    NOT_READY,

    /** Lo copiado es demasiado largo para Nano. */
    TOO_LARGE,

    /** Nano no ha querido responder a eso o no ha sabido. */
    NO_ANSWER,

    /** El dueño salió de Alisio a mitad: AICore solo atiende en primer plano. Pasa al volver. */
    BACKGROUND,

    /** Cualquier otra cosa. */
    OTHER
}

/**
 * Traduce el código de `GenAiException.ErrorCode` a [NanoFailure]. Los números son los de ML Kit
 * GenAI 1.0.0; uno que no se conoce es [NanoFailure.OTHER].
 */
fun nanoFailure(errorCode: Int): NanoFailure = when (errorCode) {
    // BUSY
    9 -> NanoFailure.BUSY

    // PER_APP_BATTERY_USE_QUOTA_EXCEEDED
    27 -> NanoFailure.QUOTA

    // NOT_AVAILABLE, NOT_SUPPORTED, NEEDS_SYSTEM_UPDATE, FEATURE_NOT_FOUND, AICORE_INCOMPATIBLE
    8, 16, 604, 606, -101 -> NanoFailure.NOT_READY

    // REQUEST_TOO_LARGE
    12 -> NanoFailure.TOO_LARGE

    // RESPONSE_PROCESSING_ERROR, RESPONSE_GENERATION_ERROR
    11, 15 -> NanoFailure.NO_ANSWER

    // BACKGROUND_USE_BLOCKED: transitorio; no dice nada de lo que el modelo admite.
    30 -> NanoFailure.BACKGROUND

    else -> NanoFailure.OTHER
}

private val Bold = Regex("""\*\*(.+?)\*\*|__(.+?)__""")
private val Italic = Regex("""(?<![*\w])\*(?!\s)(.+?)(?<!\s)\*(?![*\w])""")
private val Code = Regex("`([^`]+)`")
private val Link = Regex("""\[([^\]]+)]\((\S+?)\)""")
private val Heading = Regex("""^#{1,6}\s+""")
private val Bullet = Regex("""^\s*[-*+]\s+""")

/**
 * Quita el markdown que Nano pone aunque se le pida texto plano: negritas, cursivas, código,
 * enlaces y títulos. Las viñetas pasan a «• » y sobran las líneas en blanco repetidas.
 */
fun plainText(text: String): String = text.lines()
    .map { line ->
        line.replace(Heading, "")
            .replace(Bullet, "• ")
            .replace(Bold) { it.groupValues[1].ifEmpty { it.groupValues[2] } }
            .replace(Italic) { it.groupValues[1] }
            .replace(Code) { it.groupValues[1] }
            .replace(Link) { it.groupValues[1] }
            .trimEnd()
    }
    .joinToString("\n")
    .replace(Regex("\n{3,}"), "\n\n")
    .trim()
