package dev.jesusmolano.alisio.core.today

/** Paquetes conocidos de apps de comida a domicilio en España. */
val KNOWN_FOOD_DELIVERY_APPS: List<String> =
    listOf(
        "com.glovo",
        "com.ubercab.eats",
        "com.justeat.app.es",
        "com.deliveroo.orderapp"
    )

/**
 * Elige la app de comida a domicilio que ofrece Alisio en horario de comida o cena: respeta
 * [chosen] si sigue instalada o cae a la primera conocida de [KNOWN_FOOD_DELIVERY_APPS].
 */
fun foodDeliveryAppFor(chosen: String?, installed: Set<String>): String? =
    chosen?.takeIf { it in installed } ?: KNOWN_FOOD_DELIVERY_APPS.firstOrNull { it in installed }
