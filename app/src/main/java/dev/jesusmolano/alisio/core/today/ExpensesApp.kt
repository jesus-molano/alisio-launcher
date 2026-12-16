package dev.jesusmolano.alisio.core.today

private const val SELF_PACKAGE = "dev.jesusmolano.alisio"
private val EXPENSE_KEYWORDS = listOf("expense", "gasto")

/** Indica si una app corresponde al gestor de gastos del usuario (nativa o WebAPK/PWA). */
fun isExpensesApp(packageName: String, label: String): Boolean {
    if (packageName.isBlank() || packageName == SELF_PACKAGE) return false
    val pkg = packageName.lowercase()
    val name = label.lowercase()
    return EXPENSE_KEYWORDS.any { it in pkg || it in name }
}
