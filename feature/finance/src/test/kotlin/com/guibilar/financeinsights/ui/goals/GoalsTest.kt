package com.guibilar.financeinsights.ui.goals

import com.guibilar.financeinsights.core.model.Goal
import com.guibilar.financeinsights.core.model.GoalInput
import com.guibilar.financeinsights.core.model.GoalPlan
import com.guibilar.financeinsights.core.model.GoalStep
import com.guibilar.financeinsights.core.model.GoalVersion
import com.guibilar.financeinsights.core.model.RegisteredPlan
import com.guibilar.financeinsights.core.model.TermRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The texts of a plan, and what the goal form and the rates form send. */
class GoalsTest {
    private val step = GoalStep(
        date = "2027-02-01", plan = RegisteredPlan.Fhsa, accountId = "a1", accountName = "EQ FHSA", issuer = "EQ Bank",
        amount = 3000.0, termMonths = 60, rate = 4.05, maturityDate = "2032-02-01",
    )
    private val goal = Goal(
        "o1", "First home", 400_000.0, "2032-12-01", 5000.0, "2027-01-01", issuer = "EQ Bank", firstHome = true, gap = 14_935.69,
    )
    private val complete = GoalDraft(
        name = " First home ", target = "400000", purchase = LocalDate.of(2032, 12, 1), monthly = "5000",
        first = LocalDate.of(2027, 1, 1), issuer = " EQ Bank ", firstHome = true,
    )

    @Test
    fun `a step says the amount, the term, the rate, the account and the maturity`() {
        assertEquals("$3,000.00 in a GIC of 5 years at 4.05%, in EQ FHSA (FHSA). It matures on Feb 1, 2032.", describe(step))
        assertEquals(
            "$3,000.00 in the notice account at 2.5%, outside a registered plan.",
            describe(step.copy(plan = RegisteredPlan.None, accountId = null, accountName = null, termMonths = 0, rate = 2.5, maturityDate = null)),
        )
        assertEquals(
            "$3,000.00 in a GIC of 9 months at 4.05%, in your TFSA. It matures on Nov 1, 2027.",
            describe(step.copy(plan = RegisteredPlan.Tfsa, accountName = null, termMonths = 9, maturityDate = "2027-11-01")),
        )
    }

    @Test
    fun `a gap has two ways to close it`() {
        val plan = GoalPlan(goal, asOf = "2027-01-02", extraMonthlyDeposit = 195.0, laterPurchaseDate = "2033-03-01")
        assertEquals("To close the gap: deposit $195.00 more each month, or buy on Mar 1, 2033.", closeTheGap(plan))
        assertNull(closeTheGap(plan.copy(goal = goal.copy(gap = 0.0))))
        assertNull(closeTheGap(plan.copy(goal = goal.copy(gap = null))))
        assertEquals(
            "No larger deposit and no date in the next 10 years closes the gap.",
            closeTheGap(plan.copy(extraMonthlyDeposit = null, laterPurchaseDate = null)),
        )
    }

    @Test
    fun `the goal form sends what was typed`() {
        assertEquals(emptyMap<String, String>(), goalDraftErrors(complete))
        assertEquals(
            GoalInput("First home", 400_000.0, "2032-12-01", 5000.0, "2027-01-01", issuer = "EQ Bank", firstHome = true),
            complete.toInput(),
        )
        assertEquals(emptyMap<String, String>(), goalDraftErrors(goal.toDraft()))
        assertEquals(complete.toInput(), goal.toDraft().toInput())
    }

    @Test
    fun `the goal form says what is wrong`() {
        assertEquals(setOf("name", "target", "purchase", "monthly", "first", "issuer"), goalDraftErrors(GoalDraft()).keys)
        // Money saved already is enough without a monthly deposit.
        assertEquals(emptyMap<String, String>(), goalDraftErrors(complete.copy(monthly = "", start = "20000")))
        assertEquals("The purchase is after the first deposit.", goalDraftErrors(complete.copy(purchase = complete.first))["purchase"])
        assertEquals("At most 30 years after the first deposit.", goalDraftErrors(complete.copy(purchase = LocalDate.of(2057, 1, 2)))["purchase"])
        assertEquals("From 0 to 60 days.", goalDraftErrors(complete.copy(buffer = "61"))["buffer"])
    }

    @Test
    fun `the rates form leaves out an empty term and refuses a wrong rate`() {
        assertEquals(listOf(TermRate(0, 2.5), TermRate(60, 4.05)), termRates(mapOf(60 to "4,05", 0 to "2.5%", 12 to " ")))
        assertNull(termRates(mapOf(60 to "four")))
        assertNull(termRates(mapOf(60 to "31")))
    }

    @Test
    fun `a version says its change`() {
        val first = GoalVersion("v1", "2027-01-01T10:00:00Z", "c1", "2032-12-01", 5000.0, totalBeforeTax = 380_000.0)
        val second = first.copy(id = "v2", totalBeforeTax = 385_000.0, totalAfterTax = 370_000.0)
        assertEquals("The first plan", changeOf(first, null))
        assertEquals("+$5,000.00", changeOf(second, first))
        assertEquals("-$1,000.00", changeOf(second.copy(totalAfterTax = 369_000.0), second))
    }
}
