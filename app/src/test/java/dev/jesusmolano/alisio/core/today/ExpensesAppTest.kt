package dev.jesusmolano.alisio.core.today

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpensesAppTest {
    @Test
    fun `reconoce apps de gastos por paquete o nombre y descarta Alisio`() {
        assertTrue(isExpensesApp("org.chromium.webapk.expenses", "Expense Log"))
        assertTrue(isExpensesApp("com.miapp.control", "Mis gastos"))
        assertFalse(isExpensesApp("dev.jesusmolano.alisio", "Alisio Expense"))
        assertFalse(isExpensesApp("com.whatsapp", "WhatsApp"))
        assertFalse(isExpensesApp("", "Expenses"))
    }
}
