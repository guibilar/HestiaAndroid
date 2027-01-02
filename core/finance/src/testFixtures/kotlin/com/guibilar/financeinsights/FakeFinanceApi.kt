package com.guibilar.financeinsights

import com.guibilar.financeinsights.core.api.ApiJson
import com.guibilar.financeinsights.core.api.FinanceApi
import com.guibilar.financeinsights.core.model.BulkUpdateResult
import com.guibilar.financeinsights.core.model.GicGoalInput
import com.guibilar.financeinsights.core.model.Goal
import com.guibilar.financeinsights.core.model.GoalInput
import com.guibilar.financeinsights.core.model.GoalPlan
import com.guibilar.financeinsights.core.model.GoalVersion
import com.guibilar.financeinsights.core.model.SavingsLimits
import com.guibilar.financeinsights.core.model.SavingsLimitsInput
import com.guibilar.financeinsights.core.model.SavingsProfile
import com.guibilar.financeinsights.core.model.SavingsProfileInput
import com.guibilar.financeinsights.core.model.SavingsRate
import com.guibilar.financeinsights.core.model.SavingsRatesInput
import com.guibilar.financeinsights.core.model.Subscription
import com.guibilar.financeinsights.core.model.SubscriptionDecision
import com.guibilar.financeinsights.core.model.SubscriptionInput
import com.guibilar.financeinsights.core.model.SubscriptionList
import com.guibilar.financeinsights.core.model.ReviewReport
import com.guibilar.financeinsights.core.model.SpendingForecast
import com.guibilar.financeinsights.core.model.TransactionBulkUpdate
import com.guibilar.financeinsights.core.model.TransferCheck
import com.guibilar.financeinsights.core.model.UncategorisedReport
import com.guibilar.financeinsights.core.model.UnmatchedTransfersReport
import com.guibilar.financeinsights.core.model.Account
import com.guibilar.financeinsights.core.model.Breakdown
import com.guibilar.financeinsights.core.model.BreakdownInput
import com.guibilar.financeinsights.core.model.Budget
import com.guibilar.financeinsights.core.model.BudgetFilter
import com.guibilar.financeinsights.core.model.CashFlowReport
import com.guibilar.financeinsights.core.model.CategorizedReport
import com.guibilar.financeinsights.core.model.Category
import com.guibilar.financeinsights.core.model.MerchantTotal
import com.guibilar.financeinsights.core.model.MerchantsInput
import com.guibilar.financeinsights.core.model.Page
import com.guibilar.financeinsights.core.model.AccountBalance
import com.guibilar.financeinsights.core.model.AccountBalanceInput
import com.guibilar.financeinsights.core.model.Gic
import com.guibilar.financeinsights.core.model.GicCashOutInput
import com.guibilar.financeinsights.core.model.GicEvent
import com.guibilar.financeinsights.core.model.GicInput
import com.guibilar.financeinsights.core.model.GicInsuranceReport
import com.guibilar.financeinsights.core.model.GicLadderPreview
import com.guibilar.financeinsights.core.model.GicLadderPreviewInput
import com.guibilar.financeinsights.core.model.GicLadderReport
import com.guibilar.financeinsights.core.model.GicReturnsReport
import com.guibilar.financeinsights.core.model.GicTaxReport
import com.guibilar.financeinsights.core.model.GicStatus
import com.guibilar.financeinsights.core.model.NetWorthReport
import com.guibilar.financeinsights.core.model.Tag
import com.guibilar.financeinsights.core.model.TagInput
import com.guibilar.financeinsights.core.model.Transaction
import com.guibilar.financeinsights.core.model.TransactionFilter
import com.guibilar.financeinsights.core.api.ApiError
import com.guibilar.financeinsights.core.model.AccountInput
import com.guibilar.financeinsights.core.model.AccountUpdate
import com.guibilar.financeinsights.core.model.BudgetInput
import com.guibilar.financeinsights.core.model.CategoryInput
import com.guibilar.financeinsights.core.model.CategoryRuleMove
import com.guibilar.financeinsights.core.model.FlowRule
import com.guibilar.financeinsights.core.model.FlowRuleInput
import com.guibilar.financeinsights.core.model.CategoryReference
import com.guibilar.financeinsights.core.model.CategoryRule
import com.guibilar.financeinsights.core.model.CategoryRuleInput
import com.guibilar.financeinsights.core.model.CategoryRulePreview
import com.guibilar.financeinsights.core.model.CategoryRulePreviewInput
import com.guibilar.financeinsights.core.model.ImportResult
import com.guibilar.financeinsights.core.model.RulesResult
import com.guibilar.financeinsights.core.model.TransactionInput
import com.guibilar.financeinsights.core.model.TransactionLink
import com.guibilar.financeinsights.core.model.TransactionUpdate
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okio.Buffer
import java.io.IOException

/**
 * The API answering with responses recorded from a real backend (core/finance/src/testFixtures/resources/fixtures). Each call is
 * recorded, and any can be made to fail. Signing in is [FakeAuthApi] (`:core:network`'s test fixtures).
 */
class FakeFinanceApi : FinanceApi {
    val transactionFilters = mutableListOf<TransactionFilter>()
    /** Changes the listed transactions (to give some a note and tags, say). */
    var decorate: (Transaction) -> Transaction = { it }
    val breakdownInputs = mutableListOf<BreakdownInput>()
    val merchantInputs = mutableListOf<MerchantsInput>()
    /** Calls (by name) that fail as if the server were unreachable. */
    val failing = mutableSetOf<String>()
    /** Calls (by name) answered with this API error instead. */
    val refusing = mutableMapOf<String, ApiError.Http>()
    /** Calls (by name) that take this long (ms) to answer. */
    val slow = mutableMapOf<String, Long>()
    /** How many budgets there are, when more than the recorded ones: the later pages repeat them under new ids. */
    var budgetCount: Int? = null
    /** How the next imports go, one per file: an [ImportResult], or an [ApiError.Http] to refuse that file. */
    val importAnswers = ArrayDeque<Any>()
    /** Recorded transactions that a look-up by id finds only among the deleted ones. */
    val deletedIds = mutableSetOf<String>()
    /** What was sent, by call: the writes the app made. */
    val sent = mutableListOf<Pair<String, Any?>>()

    private inline fun <reified T> fixture(name: String): T {
        val text = javaClass.classLoader!!.getResource("fixtures/$name.json")!!.readText()
        return ApiJson.decodeFromString(text)
    }

    private fun check(call: String) {
        if (call in failing) throw IOException("offline")
        refusing[call]?.let { throw it }
    }

    private fun <T> write(call: String, body: Any?, answer: () -> T): T {
        sent += call to body
        check(call)
        return answer()
    }

    private fun transaction(id: String) = fixture<Page<Transaction>>("transactions").items.first { it.id == id }

    companion object {
        fun conflict(detail: String, code: String? = null) = ApiError.Http(409, "Conflict", detail, code, emptyMap())
    }

    override suspend fun yearReport(): CategorizedReport {
        slow["yearReport"]?.let { kotlinx.coroutines.delay(it) }
        return check("yearReport").let { fixture("year") }
    }
    override suspend fun monthReport(): CategorizedReport = check("monthReport").let { fixture("month") }
    override suspend fun cashFlow(): CashFlowReport = check("cashFlow").let { fixture("cash-flow") }

    override suspend fun breakdown(input: BreakdownInput): Breakdown {
        breakdownInputs += input
        check("breakdown")
        return fixture<Breakdown>("breakdown-month").copy(interval = input.interval)
    }

    override suspend fun merchants(input: MerchantsInput): Page<MerchantTotal> {
        merchantInputs += input
        check("merchants")
        return fixture("merchants-page2")
    }

    override suspend fun transactions(filter: TransactionFilter): Page<Transaction> {
        transactionFilters += filter
        check("transactions")
        val all = fixture<Page<Transaction>>("transactions")
        // One transaction by its id (a link reads it so): a deleted one only with hidden = true.
        filter.transactionId?.let { id ->
            val found = all.items.filter { it.id == id && (it.id in deletedIds) == (filter.hidden == true) }
                .map { if (it.id in deletedIds) it.copy(hidden = true) else it }
                .map(decorate)
            return Page(found, 1, filter.pageSize, totalCount = found.size, totalPages = 1)
        }
        if (filter.pageSize <= 5) return fixture("recent")
        // Two pages of the recorded 50, so paging can be seen.
        val half = all.items.size / 2
        val items = (if (filter.page == 1) all.items.take(half) else all.items.drop(half)).map(decorate)
        return Page(items, filter.page, half, totalCount = all.items.size, totalPages = 2, hasNextPage = filter.page == 1)
    }


    /** The subscriptions that [subscriptions] answers: the fixture, then what the writes changed. */
    var subscriptionList: SubscriptionList? = null
    override suspend fun subscriptions(): SubscriptionList =
        check("subscriptions").let { subscriptionList ?: fixture<SubscriptionList>("subscriptions").also { subscriptionList = it } }
    override suspend fun setSubscription(id: String, input: SubscriptionInput): Subscription = write("setSubscription", id to input) {
        val list = subscriptionList ?: fixture("subscriptions")
        val item = list.items.first { it.id == id }
        val changed = item.copy(
            decision = input.decision, name = input.name ?: item.merchant, remindDaysBefore = input.remindDaysBefore, notes = input.notes,
        )
        subscriptionList = list.copy(items = list.items.map { if (it.id == id) changed else it })
        changed
    }
    override suspend fun resetSubscription(id: String) = write("resetSubscription", id) {
        val list = subscriptionList ?: fixture("subscriptions")
        subscriptionList = list.copy(
            items = list.items.map { if (it.id == id) it.copy(decision = SubscriptionDecision.New, name = it.merchant, remindDaysBefore = null, notes = null) else it },
        )
    }
    override suspend fun forecast(): SpendingForecast = check("forecast").let { fixture("forecast") }
    override suspend fun uncategorised(): UncategorisedReport = check("uncategorised").let { uncategorisedReport ?: fixture("uncategorised") }
    /** What the uncategorised report gives instead of the recorded one. */
    var uncategorisedReport: UncategorisedReport? = null
    /** The reviews asked for, as (year, month). */
    val reviewRequests = mutableListOf<Pair<Int?, Int?>>()
    override suspend fun review(year: Int?, month: Int?): ReviewReport {
        reviewRequests += year to month
        check("review")
        return if (year != null && month == null) fixture("review-year") else fixture("review-month")
    }
    /** What the unmatched transfers give instead of the recorded ones. */
    var unmatchedReport: UnmatchedTransfersReport? = null
    /** The includeChecked of each unmatched transfers request. */
    val unmatchedRequests = mutableListOf<Boolean>()
    override suspend fun unmatchedTransfers(includeChecked: Boolean): UnmatchedTransfersReport {
        unmatchedRequests += includeChecked
        check("unmatchedTransfers")
        return unmatchedReport ?: fixture("unmatched-transfers")
    }
    override suspend fun setTransferChecked(id: String, check: TransferCheck) = write("setTransferChecked", id to check.checked) {
        val unmatched = fixture<UnmatchedTransfersReport>("unmatched-transfers").transfers.first().transaction
        unmatched.copy(id = id, transferChecked = check.checked)
    }
    override suspend fun bulkUpdate(update: TransactionBulkUpdate) = write("bulkUpdate", update) { BulkUpdateResult(update.transactionIds.size) }

    override suspend fun budgets(filter: BudgetFilter): Page<Budget> {
        check("budgets")
        val recorded = fixture<Page<Budget>>("budgets")
        val count = budgetCount ?: return recorded
        val items = recorded.items.map { it.copy(id = "${it.id}-${filter.page}") }
        return Page(items, filter.page, items.size, totalCount = count, totalPages = (count + items.size - 1) / items.size, hasNextPage = filter.page * items.size < count)
    }
    /** Categories added to the recorded ones, for cases the recording doesn't have. */
    val extraCategories = mutableListOf<Category>()
    override suspend fun categories(): List<Category> = check("categories").let { fixture<List<Category>>("categories") + extraCategories }
    override suspend fun accounts(): List<Account> = check("accounts").let { fixture<List<Account>>("accounts") + extraAccounts }

    /** Accounts beyond the recorded ones (an investment, say). */
    val extraAccounts = mutableListOf<Account>()
    /** The balances listed for any account, newest first. */
    var accountBalances = listOf(
        AccountBalance("b2", "2026-10-01T00:00:00Z", 12_500.0),
        AccountBalance("b1", "2026-09-30T00:00:00Z", 12_000.0),
    )

    override suspend fun balances(id: String): List<AccountBalance> = check("balances").let { accountBalances }
    override suspend fun setBalance(id: String, balance: AccountBalanceInput) =
        write("setBalance", id to balance) { AccountBalance("new", "${balance.date}T00:00:00Z", balance.amount) }
    override suspend fun deleteBalance(id: String, balanceId: String) = write("deleteBalance", id to balanceId) {}
    override suspend fun netWorth(): NetWorthReport = check("netWorth").let { netWorthReport ?: fixture("net-worth") }

    /** The GICs that [gics] answers: the fixture, then what the writes changed. */
    var gicList: List<Gic>? = null
    private fun currentGics(): List<Gic> = gicList ?: fixture<List<Gic>>("gics").also { gicList = it }

    /** What [gicLadder] answers instead of the fixture (no GICs, say). */
    var gicLadderReport: GicLadderReport? = null

    /** What [gicInsurance] answers instead of the fixture (a group over the limit, say). */
    var gicInsuranceReport: GicInsuranceReport? = null

    override suspend fun gics(): List<Gic> = check("gics").let { currentGics() }

    private fun GicInput.toGic(id: String, old: Gic? = null) = (old ?: currentGics().first()).copy(
        id = id, accountId = accountId, issuer = issuer, principal = principal, rate = rate, startDate = startDate,
        maturityDate = maturityDate, interest = interest, cashable = cashable, kind = kind, note = note, cashAccountId = cashAccountId,
        status = GicStatus.Active, renewedToId = old?.renewedToId, renewedFromId = old?.renewedFromId,
    )

    override suspend fun addGic(gic: GicInput): Gic = write("addGic", gic) {
        gic.toGic("new-gic").copy(renewedToId = null, renewedFromId = null).also { gicList = currentGics() + it }
    }

    override suspend fun updateGic(id: String, gic: GicInput): Gic = write("updateGic", id to gic) {
        val old = currentGics().first { it.id == id }
        gic.toGic(id, old).also { changed -> gicList = currentGics().map { if (it.id == id) changed else it } }
    }

    override suspend fun renewGic(id: String, gic: GicInput): Gic = write("renewGic", id to gic) {
        val renewal = gic.toGic("renewal").copy(renewedFromId = id, renewedToId = null)
        gicList = currentGics().map { if (it.id == id) it.copy(renewedToId = renewal.id) else it } + renewal
        renewal
    }

    override suspend fun cashOutGic(id: String, cashOut: GicCashOutInput): Gic = write("cashOutGic", id to cashOut) {
        val cashed = currentGics().first { it.id == id }.let { it.copy(cashedOn = cashOut.date, status = GicStatus.Matured, daysToMaturity = 0) }
        gicList = currentGics().map { if (it.id == id) cashed else it }
        cashed
    }

    override suspend fun undoGicCashOut(id: String): Gic = write("undoGicCashOut", id) {
        val fixtureGic = fixture<List<Gic>>("gics").first { it.id == id }
        gicList = currentGics().map { if (it.id == id) fixtureGic else it }
        fixtureGic
    }

    override suspend fun deleteGic(id: String) = write("deleteGic", id) { gicList = currentGics().filterNot { it.id == id } }

    override suspend fun gicLadder(): GicLadderReport = check("gicLadder").let { gicLadderReport ?: fixture("gic-ladder") }
    override suspend fun gicInsurance(): GicInsuranceReport = check("gicInsurance").let { gicInsuranceReport ?: fixture("gic-insurance") }

    /** What [gicEvents] answers instead of the fixture (many payments, say). */
    var gicEventList: List<GicEvent>? = null

    /** What [gicReturns] answers instead of the fixture (no inflation data, say). */
    var gicReturnsReport: GicReturnsReport? = null

    /** The years that [gicTax] was asked for. */
    val gicTaxYears = mutableListOf<Int>()

    override suspend fun gicEvents(): List<GicEvent> = check("gicEvents").let { gicEventList ?: fixture("gic-events") }
    override suspend fun gicReturns(): GicReturnsReport = check("gicReturns").let { gicReturnsReport ?: fixture("gic-returns") }

    /** The fixture for its year; no interest in another one. */
    override suspend fun gicTax(year: Int): GicTaxReport {
        gicTaxYears += year
        check("gicTax")
        return fixture<GicTaxReport>("gic-tax").takeIf { it.year == year } ?: GicTaxReport(year)
    }

    override suspend fun previewGicLadder(ladder: GicLadderPreviewInput): GicLadderPreview =
        write("previewGicLadder", ladder) { fixture("gic-ladder-preview") }

    /** What [goals] and [goalPlan] answer instead of the fixtures (no goals, a plan that needs a value, say). */
    var goalList: List<Goal>? = null
    var goalPlanAnswer: GoalPlan? = null

    override suspend fun goals(): List<Goal> = check("goals").let { goalList ?: fixture("goals") }
    override suspend fun goalPlan(id: String): GoalPlan = check("goalPlan").let { goalPlanAnswer ?: fixture("goal-plan") }
    override suspend fun goalVersions(id: String): List<GoalVersion> = check("goalVersions").let { fixture("goal-versions") }
    override suspend fun addGoal(goal: GoalInput): Goal = write("addGoal", goal) { fixture<List<Goal>>("goals").first() }
    override suspend fun updateGoal(id: String, goal: GoalInput): Goal = write("updateGoal", id to goal) { fixture<List<Goal>>("goals").first() }
    override suspend fun addGoalGic(id: String, gic: GicInput): Gic = write("addGoalGic", id to gic) { gic.toGic("goal-gic").copy(goalId = id) }
    override suspend fun setGicGoal(id: String, goal: GicGoalInput): Gic = write("setGicGoal", id to goal.goalId) { currentGics().first().copy(goalId = goal.goalId) }
    override suspend fun savingsRates(): List<SavingsRate> = check("savingsRates").let { fixture("savings-rates") }
    override suspend fun saveSavingsRates(rates: SavingsRatesInput): List<SavingsRate> = write("saveSavingsRates", rates) { fixture("savings-rates") }
    override suspend fun savingsProfile(): SavingsProfile = check("savingsProfile").let { SavingsProfile(marginalTaxRate = 30.0, year = 2027) }
    override suspend fun saveSavingsProfile(profile: SavingsProfileInput): SavingsProfile =
        write("saveSavingsProfile", profile) { SavingsProfile(profile.marginalTaxRate, profile.fhsaDeposits, 2027) }
    override suspend fun savingsLimits(): List<SavingsLimits> = check("savingsLimits").let {
        listOf(SavingsLimits(2026, 8000.0, 7000.0, 100_000.0), SavingsLimits(2027, 8000.0, 7000.0, 100_000.0, assumed = true))
    }
    override suspend fun saveSavingsLimits(year: Int, limits: SavingsLimitsInput): SavingsLimits =
        write("saveSavingsLimits", year to limits) { SavingsLimits(year, limits.fhsa, limits.tfsa, limits.depositInsurance) }
    var netWorthReport: NetWorthReport? = null

    override suspend fun addTransaction(input: TransactionInput) = write("addTransaction", input) {
        // The newest recorded transaction's id, so a link to the added one finds it.
        fixture<Page<Transaction>>("recent").items.first().copy(description = input.description)
    }

    override suspend fun updateTransaction(id: String, update: TransactionUpdate) = write("updateTransaction", id to update) { transaction(id) }
    override suspend fun deleteTransaction(id: String) = write("deleteTransaction", id) {}
    override suspend fun restoreTransaction(id: String) = write("restoreTransaction", id) {}
    override suspend fun linkTransaction(link: TransactionLink) = write("linkTransaction", link) {}
    override suspend fun unlinkTransaction(id: String) = write("unlinkTransaction", id) {}
    override suspend fun applyRules() = write("applyRules", null) { RulesResult(87, 3) }

    override suspend fun importStatement(file: MultipartBody.Part, accountId: RequestBody, confirmed: RequestBody?): ImportResult {
        slow["importStatement"]?.let { kotlinx.coroutines.delay(it) }
        return write("importStatement", listOf(accountId.text(), confirmed?.text())) {
            when (val answer = importAnswers.removeFirstOrNull()) {
                is ApiError.Http -> throw answer
                is ImportResult -> answer
                else -> ImportResult(read = 10, added = 7, skipped = 3)
            }
        }
    }

    override suspend fun addCategoryRule(rule: CategoryRuleInput) = write("addCategoryRule", rule) {
        CategoryRule("r1", rule.keyword, CategoryReference(rule.categoryId, "Dining", "#1F76B5"), 0)
    }

    override suspend fun previewCategoryRule(rule: CategoryRulePreviewInput) = write("previewCategoryRule", rule) {
        CategoryRulePreview(4, listOf("NO FRILLS #3121", "NO FRILLS 12 CALGARY"))
    }

    override suspend fun addBudget(budget: BudgetInput): Budget {
        slow["addBudget"]?.let { kotlinx.coroutines.delay(it) }
        return write("addBudget", budget) { fixture<Page<Budget>>("budgets").items.first() }
    }
    override suspend fun updateBudget(id: String, budget: BudgetInput) = write("updateBudget", id to budget) { fixture<Page<Budget>>("budgets").items.first() }
    override suspend fun deleteBudget(id: String) = write("deleteBudget", id) {}

    private fun RequestBody.text() = Buffer().also { writeTo(it) }.readUtf8()

    override suspend fun categoryRules(): List<CategoryRule> = check("categoryRules").let { fixture("category-rules") }
    override suspend fun updateCategoryRule(id: String, rule: CategoryRuleInput) = write("updateCategoryRule", id to rule) { fixture<List<CategoryRule>>("category-rules").first { it.id == id } }
    override suspend fun deleteCategoryRule(id: String) = write("deleteCategoryRule", id) {}

    /** Moves it like the API: out of its place, into [move]'s, positions renumbered. */
    override suspend fun moveCategoryRule(id: String, move: CategoryRuleMove) = write("moveCategoryRule", id to move.position) {
        val rules = fixture<List<CategoryRule>>("category-rules").toMutableList()
        val rule = rules.first { it.id == id }
        rules.remove(rule)
        rules.add(move.position.coerceAtMost(rules.size), rule)
        rules.mapIndexed { index, r -> r.copy(position = index) }
    }

    override suspend fun flowRules(): List<FlowRule> = check("flowRules").let { fixture("flow-rules") }
    override suspend fun addFlowRule(rule: FlowRuleInput) = write("addFlowRule", rule) { FlowRule("f-new", rule.keyword.uppercase(), rule.flow) }
    override suspend fun updateFlowRule(id: String, rule: FlowRuleInput) = write("updateFlowRule", id to rule) { FlowRule(id, rule.keyword.uppercase(), rule.flow) }
    override suspend fun deleteFlowRule(id: String) = write("deleteFlowRule", id) {}
    override suspend fun addCategory(category: CategoryInput) = write("addCategory", category) { fixture<List<Category>>("categories").first() }
    override suspend fun updateCategory(id: String, category: CategoryInput) = write("updateCategory", id to category) { fixture<List<Category>>("categories").first { it.id == id } }
    override suspend fun deleteCategory(id: String, moveTo: String?) = write("deleteCategory", id to moveTo) {}
    override suspend fun addAccount(account: AccountInput) = write("addAccount", account) { fixture<List<Account>>("accounts").first() }
    override suspend fun updateAccount(id: String, account: AccountUpdate) = write("updateAccount", id to account) { fixture<List<Account>>("accounts").first { it.id == id } }
    override suspend fun deleteAccount(id: String) = write("deleteAccount", id) {}
    override suspend fun tags(): List<Tag> = check("tags").let { fixture<List<Tag>>("tags") }
    override suspend fun addTag(tag: TagInput) = write("addTag", tag) { Tag("new-tag", tag.name) }
    override suspend fun renameTag(id: String, tag: TagInput) = write("renameTag", id to tag) {
        fixture<List<Tag>>("tags").first { it.id == id }.copy(name = tag.name)
    }
    override suspend fun deleteTag(id: String) = write("deleteTag", id) {}
}
