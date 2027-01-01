package com.guibilar.financeinsights.core.logic

import com.guibilar.financeinsights.core.model.Account
import com.guibilar.financeinsights.core.model.AccountBalance
import com.guibilar.financeinsights.core.model.AccountType
import com.guibilar.financeinsights.core.model.RegisteredPlan
import com.guibilar.financeinsights.core.model.StatementFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardFiguresTest {
    @Test
    fun `investments, by balance, with this year's room`() {
        val tfsa = Account(
            id = "a1", name = "TFSA", type = AccountType.Investment, format = StatementFormat.Wealthsimple,
            plan = RegisteredPlan.Tfsa, depositedThisYear = 5300.0, roomLeft = 1700.0,
            balance = AccountBalance("b1", "2026-08-31T00:00:00Z", 4380.73),
        )
        val brokerage = Account(id = "a2", name = "Brokerage", type = AccountType.Investment, format = StatementFormat.Manual)
        val chequing = Account(id = "Chequing", name = "Chequing", type = AccountType.Chequing, format = StatementFormat.Cibc)

        assertEquals(listOf("TFSA", "Brokerage"), investments(listOf(brokerage, chequing, tfsa)).map { it.name })
        assertEquals("Balance on Aug 31, 2026 · $5,300.00 in this year · $1,700.00 room left", investmentLine(tfsa))
        assertEquals("Balance on Aug 31, 2026 · $5,300.00 in this year · over by $100.00", investmentLine(tfsa.copy(roomLeft = -100.0)))
        assertEquals("No balance yet", investmentLine(brokerage))
    }
}
