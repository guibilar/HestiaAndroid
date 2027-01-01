package com.guibilar.financeinsights.ui.investments

import com.guibilar.financeinsights.FakeFinanceApi
import com.guibilar.financeinsights.core.api.ApiError
import com.guibilar.financeinsights.core.model.Gic
import com.guibilar.financeinsights.core.model.GicCashOutInput
import com.guibilar.financeinsights.core.model.GicInput
import com.guibilar.financeinsights.core.model.GicInterest
import com.guibilar.financeinsights.core.model.GicKind
import com.guibilar.financeinsights.core.model.GicLadderPreviewInput
import com.guibilar.financeinsights.core.model.GicLadderRungInput
import com.guibilar.financeinsights.core.model.GicStatus
import com.guibilar.financeinsights.core.model.cashOutDays
import com.guibilar.financeinsights.core.model.formatRate
import com.guibilar.financeinsights.core.model.formatReturn
import com.guibilar.financeinsights.core.model.formatTimeLeft
import com.guibilar.financeinsights.core.model.taxYears
import com.guibilar.financeinsights.core.model.wholeYears
import com.guibilar.financeinsights.ui.common.LoadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** The Investments page: loading, the rules for the buttons, the form's checks, and the changes that it sends. */
@OptIn(ExperimentalCoroutinesApi::class)
class InvestmentsTest {
    private val dispatcher = StandardTestDispatcher()
    private val api = FakeFinanceApi()
    private val today = LocalDate.of(2026, 10, 4)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.collect(messages: Flow<com.guibilar.financeinsights.ui.common.UiMessage>): List<String> {
        val texts = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { messages.collect { texts += it.text } }
        return texts
    }

    private fun TestScope.loaded(model: InvestmentsViewModel): Investments {
        advanceUntilIdle()
        return (model.state.value as LoadState.Loaded).value
    }

    private val input = GicInput(
        accountId = "5b0c4b8e-3f5e-4c1a-9d53-0c2f7a1e8a02", issuer = "Oaken Financial", principal = 5000.0, rate = 4.1,
        startDate = "2026-10-04", maturityDate = "2028-10-04",
    )

    @Test
    fun `the page loads the GICs, the ladder and the CDIC check, the matured ones last`() = runTest(dispatcher) {
        val data = loaded(InvestmentsViewModel(api) { today })
        assertEquals(listOf("EQ Bank", "Tangerine", "Oaken Financial", "Government of Canada", "EQ Bank"), data.ordered.map { it.issuer })
        assertEquals(GicStatus.Matured, data.ordered.last().status)
        assertEquals(4, data.ladder.count)
        assertEquals("EQ Bank", data.renewalOf(data.ordered.last())?.issuer)
        assertTrue(data.insurance!!.over.isEmpty())
    }

    @Test
    fun `a failed CDIC check leaves the page, a failed list fails it`() = runTest(dispatcher) {
        api.failing += "gicInsurance"
        assertNull(loaded(InvestmentsViewModel(api) { today }).insurance)

        api.failing += "gics"
        val model = InvestmentsViewModel(api) { today }
        advanceUntilIdle()
        assertTrue(model.state.value is LoadState.Failed)
    }

    @Test
    fun `the payments, the tax year and the returns load with the page`() = runTest(dispatcher) {
        val model = InvestmentsViewModel(api) { today }
        assertEquals(listOf(10925.4, 256.0, 5195.0), loaded(model).payments.map { it.amount })
        assertEquals(1135.4, (model.tax.value as LoadState.Loaded).value.taxableInterest, 0.0)
        assertEquals(2.2, (model.returns.value as LoadState.Loaded).value.total!!.real!!, 0.0)
        assertEquals(listOf(2026), api.gicTaxYears)
    }

    @Test
    fun `another tax year loads, and a failure shows with a retry`() = runTest(dispatcher) {
        val model = InvestmentsViewModel(api) { today }
        val gics = loaded(model).gics
        assertEquals((2031 downTo 2024).toList(), taxYears(gics, 2026))
        model.setTaxYear(2024)
        model.setTaxYear(2025)
        advanceUntilIdle()
        assertEquals(2025, (model.tax.value as LoadState.Loaded).value.year)

        // Another year that fails does not keep the amounts of the year before.
        api.failing += "gicTax"
        model.setTaxYear(2027)
        advanceUntilIdle()
        assertTrue(model.tax.value is LoadState.Failed)
        api.failing.clear()
        model.retryTax()
        advanceUntilIdle()
        assertEquals(2027, (model.tax.value as LoadState.Loaded).value.year)

        // The GICs of that year are gone: this year shows again.
        api.gicList = gics.filter { it.maturityDate < "2027" }
        model.reload()
        advanceUntilIdle()
        assertEquals(2026, model.taxYear.value)
        assertEquals(2026, (model.tax.value as LoadState.Loaded).value.year)
    }

    @Test
    fun `failed payments and returns leave the page`() = runTest(dispatcher) {
        api.failing += setOf("gicEvents", "gicReturns")
        val model = InvestmentsViewModel(api) { today }
        assertTrue(loaded(model).payments.isEmpty())
        assertTrue(model.returns.value is LoadState.Failed)
        api.failing.clear()
        model.retryReturns()
        advanceUntilIdle()
        assertTrue(model.returns.value is LoadState.Loaded)
    }

    @Test
    fun `a GIC can be renewed near its maturity, and cashed out when cashable`() = runTest(dispatcher) {
        val gics = loaded(InvestmentsViewModel(api) { today }).ordered.associateBy { it.issuer + it.status }
        val soon = gics.getValue("EQ BankActive")
        val matured = gics.getValue("EQ BankMatured")
        val cashable = gics.getValue("TangerineActive")
        assertTrue(canRenew(soon))
        assertFalse("A matured GIC with a renewal is done", canRenew(matured))
        assertTrue(canRenew(matured.copy(renewedToId = null)))
        assertFalse(canRenew(gics.getValue("Oaken FinancialActive")))
        assertTrue(canCashOut(cashable, today))
        assertFalse(canCashOut(soon, today))
        assertEquals(LocalDate.of(2026, 6, 2)..today, cashOutDays(cashable, today))
    }

    @Test
    fun `adding, renewing, cashing out and deleting send the changes`() = runTest(dispatcher) {
        val model = InvestmentsViewModel(api) { today }
        val messages = collect(model.messages)
        val gics = loaded(model).ordered
        val soon = gics.first()
        val cashable = gics.first { it.cashable }

        assertNull(model.save(null, input))
        assertEquals("addGic" to input, api.sent.last())
        assertNull(model.renew(soon, input))
        assertEquals("renewGic" to (soon.id to input), api.sent.last())
        assertNull(model.cashOut(cashable, LocalDate.of(2026, 9, 1)))
        assertEquals("cashOutGic" to (cashable.id to GicCashOutInput("2026-09-01")), api.sent.last())
        model.undoCashOut(cashable)
        advanceUntilIdle()
        assertEquals("undoGicCashOut" to cashable.id, api.sent.last())
        model.delete(soon)
        advanceUntilIdle()
        assertEquals("deleteGic" to soon.id, api.sent.last())

        assertEquals(
            listOf(
                "Added the GIC of Oaken Financial",
                "Renewed the GIC of EQ Bank with Oaken Financial",
                "Cashed out the GIC of Tangerine on Sep 1, 2026",
                "The GIC of Tangerine runs to Jun 1, 2027 again",
                "Deleted the GIC of EQ Bank",
            ),
            messages,
        )
    }

    @Test
    fun `a refused renewal says why`() = runTest(dispatcher) {
        val model = InvestmentsViewModel(api) { today }
        val soon = loaded(model).ordered.first()
        api.refusing["renewGic"] = FakeFinanceApi.conflict("The GIC has a renewal already.")
        assertEquals("The GIC has a renewal already.", model.renew(soon, input))
    }

    @Test
    fun `a ladder is planned on the server`() = runTest(dispatcher) {
        val model = InvestmentsViewModel(api) { today }
        val ask = GicLadderPreviewInput(25000.0, rungs = (1..5).map { GicLadderRungInput(it, 4.0) })
        val preview = model.preview(ask).getOrThrow()
        assertEquals(5, preview.rungs.size)
        assertEquals("previewGicLadder" to ask, api.sent.last())

        api.refusing["previewGicLadder"] = ApiError.Http(400, "Invalid", null, null, mapOf("Rungs[0].Years" to listOf("The term of a rung is 1 to 10 years.")))
        assertEquals("The term of a rung is 1 to 10 years.", model.preview(ask).exceptionOrNull()?.message)
    }

    @Test
    fun `the form checks each field`() {
        val empty = gicDraftErrors(GicDraft())
        assertEquals(setOf("issuer", "account", "principal", "rate", "start", "maturity"), empty.keys)

        val start = LocalDate.of(2026, 10, 4)
        val good = GicDraft(issuer = "EQ Bank", accountId = "a", principal = "10,000", rate = "4.25", start = start, maturity = start.plusYears(2))
        assertEquals(emptyMap<String, String>(), gicDraftErrors(good))
        assertEquals("At most 3 decimal places.", gicDraftErrors(good.copy(rate = "4.2555"))["rate"])
        assertEquals("The rate is from 0 to 30.", gicDraftErrors(good.copy(rate = "31"))["rate"])
        assertEquals("The term can be at most 10 years.", gicDraftErrors(good.copy(maturity = start.plusYears(11)))["maturity"])
        assertEquals("The maturity date must be after the start date.", gicDraftErrors(good.copy(maturity = start))["maturity"])
        assertEquals("Choose another account than the one that holds the GIC.", gicDraftErrors(good.copy(cashAccountId = "a"))["cash"])
        assertEquals("A renewal starts on Nov 15, 2026 or later.", gicDraftErrors(good, free = LocalDate.of(2026, 11, 15))["start"])
        assertEquals(10000.0, good.toInput().principal, 0.0)
        assertEquals(4.25, good.toInput().rate, 0.0)
    }

    @Test
    fun `a renewal starts with the money of the old GIC on its maturity, with the same term`() {
        val old = Gic(
            id = "g", accountId = "a", issuer = "EQ Bank", principal = 10000.0, rate = 4.8, startDate = "2024-11-15",
            maturityDate = "2026-11-15", maturityValue = 10983.04, interest = GicInterest.CompoundMonthly, kind = GicKind.TermDeposit,
        )
        val account = com.guibilar.financeinsights.core.model.Account(
            "a", "Savings", com.guibilar.financeinsights.core.model.AccountType.Savings, com.guibilar.financeinsights.core.model.StatementFormat.Manual,
        )
        val draft = startDraft(gic = null, renews = old, holding = listOf(account), cash = listOf(account))
        assertEquals("10983.04", draft.principal)
        assertEquals("", draft.rate)
        assertEquals(LocalDate.of(2026, 11, 15), draft.start)
        assertEquals(LocalDate.of(2028, 11, 15), draft.maturity)
        assertEquals(GicKind.TermDeposit, draft.kind)
        assertEquals("a", draft.accountId)
    }

    @Test
    fun `rates, times and terms read as on the web`() {
        assertEquals("4.25%", formatRate(4.25))
        assertEquals("4%", formatRate(4.0))
        assertEquals("4.123%", formatRate(4.1234))
        assertEquals(listOf("4.20%", "-0.26%", "–"), listOf(formatReturn(4.2), formatReturn(-0.26), formatReturn(null)))
        assertEquals("12 days", formatTimeLeft(12))
        assertEquals("5 months", formatTimeLeft(150))
        assertEquals("1 year 7 months", formatTimeLeft(574))
        assertEquals(3, wholeYears(LocalDate.of(2025, 3, 1), LocalDate.of(2028, 3, 1)))
        assertNull(wholeYears(LocalDate.of(2025, 3, 1), LocalDate.of(2028, 3, 2)))
        assertEquals("Enter a rate from 0 to 30 for each rung.", ladderError("1000", listOf(RungDraft(1, ""))))
        assertNull(ladderError("1000", listOf(RungDraft(1, "4,5"))))
    }
}
