package com.guibilar.financeinsights.ui

import java.time.LocalDate
import com.guibilar.financeinsights.FakeFinanceApi
import com.guibilar.financeinsights.core.api.ApiError
import com.guibilar.financeinsights.core.model.AccountUpdate
import com.guibilar.financeinsights.core.model.CategoryRuleInput
import com.guibilar.financeinsights.core.model.StatementFormat
import com.guibilar.financeinsights.core.model.TransactionBulkUpdate
import com.guibilar.financeinsights.core.model.Flow
import com.guibilar.financeinsights.core.model.UncategorisedReport
import com.guibilar.financeinsights.core.model.UnmatchedTransfersReport
import com.guibilar.financeinsights.ui.settings.unmatchedSummary
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.UiMessage
import com.guibilar.financeinsights.ui.settings.AccountsViewModel
import com.guibilar.financeinsights.ui.settings.CategoriesViewModel
import com.guibilar.financeinsights.ui.settings.RulesViewModel
import com.guibilar.financeinsights.ui.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsTest {
    private val dispatcher = StandardTestDispatcher()
    private val api = FakeFinanceApi()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.messages(model: SettingsViewModel): List<UiMessage> {
        val messages = mutableListOf<UiMessage>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.messages.collect { messages += it } }
        return messages
    }

    @Test
    fun `applying the rules brings the merchants left in Other up to date`() = runTest(dispatcher) {
        val model = RulesViewModel(api)
        advanceUntilIdle()
        api.uncategorisedReport = UncategorisedReport()

        model.applyRules()
        advanceUntilIdle()

        assertEquals(0, model.state.value.uncategorised?.transactionCount)
    }

    @Test
    fun `a move while searching passes the rule you can see, not the hidden ones`() = runTest(dispatcher) {
        val model = RulesViewModel(api)
        advanceUntilIdle()
        val rules = (model.state.value.rules as LoadState.Loaded).value
        // Two rules far apart, as a search would show them.
        val visible = listOf(rules[2], rules[40])

        assertNull(model.movePosition(visible, visible[0], -1))
        model.move(visible, visible[1], -1)
        advanceUntilIdle()

        assertEquals("moveCategoryRule" to (rules[40].id to 2), api.sent.single())
        assertEquals(rules[40].id, (model.state.value.rules as LoadState.Loaded).value[2].id)
    }

    @Test
    fun `a rule that exists already is explained by the API`() = runTest(dispatcher) {
        val model = RulesViewModel(api)
        api.refusing["addCategoryRule"] = FakeFinanceApi.conflict("A rule for \"NO FRILLS\" already exists.")

        assertEquals("A rule for \"NO FRILLS\" already exists.", model.saveRule(null, CategoryRuleInput("no frills", "c1", 0)))
    }

    @Test
    fun `deleting a category moves what used it, and says where`() = runTest(dispatcher) {
        val model = CategoriesViewModel(api)
        val messages = messages(model)
        advanceUntilIdle()
        val categories = model.state.value.valueOrNull!!
        val dining = categories.first { it.name == "Dining" }
        val other = categories.first { it.isFallback }

        model.delete(dining, other)
        advanceUntilIdle()

        assertEquals("deleteCategory" to (dining.id to other.id), api.sent.single())
        assertEquals("Deleted “Dining”; what used it is now in “Other”", messages.single().text)
    }

    @Test
    fun `an account with transactions after all is explained, and the list reloads`() = runTest(dispatcher) {
        val model = AccountsViewModel(api, today = { LocalDate.of(2026, 10, 14) })
        val messages = messages(model)
        advanceUntilIdle()
        val account = model.state.value.valueOrNull!!.first()
        api.refusing["deleteAccount"] = FakeFinanceApi.conflict("\"Chequing\" has 3 transactions (deleted ones included); only an empty account can be deleted.")

        model.delete(account)
        advanceUntilIdle()

        assertEquals("\"Chequing\" has 3 transactions (deleted ones included); only an empty account can be deleted.", messages.single().text)
        assertNull(model.update(account, AccountUpdate("Chequing", StatementFormat.Neo)))
    }

    @Test
    fun `the accounts load the transfers with no other side, and the checked ones on request`() = runTest(dispatcher) {
        val model = AccountsViewModel(api, today = { LocalDate.of(2026, 10, 14) })
        advanceUntilIdle()

        val report = model.unmatched.value!!
        assertEquals(3, report.transfers.size)
        assertEquals("3 transfers have no other side.", unmatchedSummary(report))
        assertEquals(Flow.Refund, report.transfers[1].possibleMatch?.flow)

        model.showChecked(true)
        advanceUntilIdle()

        assertEquals(listOf(false, true), api.unmatchedRequests)
        assertEquals(true, model.showChecked.value)
    }

    @Test
    fun `marking a transfer as checked, or making its match a transfer, says so and loads the list again`() = runTest(dispatcher) {
        val model = AccountsViewModel(api, today = { LocalDate.of(2026, 10, 14) })
        val messages = messages(model)
        advanceUntilIdle()
        val rows = model.unmatched.value!!.transfers

        assertNull(model.setTransferChecked(rows[0].transaction, true))
        assertNull(model.makeTransfer(rows[1].possibleMatch!!))
        advanceUntilIdle()

        assertEquals("setTransferChecked" to ("ut-1" to true), api.sent[0])
        assertEquals("bulkUpdate" to TransactionBulkUpdate(listOf("ut-2m"), flow = Flow.Transfer), api.sent[1])
        assertEquals(
            listOf(
                "“Internet Banking INTERNET TRANSFER 000000123456” is checked: it isn't listed any more",
                "“PAYMENT TO CREDIT” now counts as a transfer",
            ),
            messages.map { it.text },
        )
        assertEquals(3, api.unmatchedRequests.size)
    }

    @Test
    fun `a refused mark says why, and a failed list stays hidden`() = runTest(dispatcher) {
        api.failing += "unmatchedTransfers"
        val model = AccountsViewModel(api, today = { LocalDate.of(2026, 10, 14) })
        advanceUntilIdle()
        assertNull(model.unmatched.value)

        api.failing -= "unmatchedTransfers"
        model.reload()
        advanceUntilIdle()
        val row = model.unmatched.value!!.transfers.first()
        api.refusing["setTransferChecked"] = ApiError.Http(400, "Bad Request", "Only a transfer can be marked as checked.", null, emptyMap())

        assertEquals("Only a transfer can be marked as checked.", model.setTransferChecked(row.transaction, true))
        assertEquals("Every transfer has its other side.", unmatchedSummary(UnmatchedTransfersReport(checkedCount = 2)))
    }
}
