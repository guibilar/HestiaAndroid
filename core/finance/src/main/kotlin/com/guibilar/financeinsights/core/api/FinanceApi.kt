package com.guibilar.financeinsights.core.api

import com.guibilar.financeinsights.core.model.Account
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
import com.guibilar.financeinsights.core.model.SubscriptionInput
import com.guibilar.financeinsights.core.model.SubscriptionList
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
import com.guibilar.financeinsights.core.model.NetWorthReport
import com.guibilar.financeinsights.core.model.Tag
import com.guibilar.financeinsights.core.model.TagInput
import com.guibilar.financeinsights.core.model.Transaction
import com.guibilar.financeinsights.core.model.TransactionFilter
import com.guibilar.financeinsights.core.model.AccountInput
import com.guibilar.financeinsights.core.model.AccountUpdate
import com.guibilar.financeinsights.core.model.BudgetInput
import com.guibilar.financeinsights.core.model.CategoryInput
import com.guibilar.financeinsights.core.model.CategoryRuleMove
import com.guibilar.financeinsights.core.model.FlowRule
import com.guibilar.financeinsights.core.model.FlowRuleInput
import com.guibilar.financeinsights.core.model.CategoryRule
import com.guibilar.financeinsights.core.model.CategoryRuleInput
import com.guibilar.financeinsights.core.model.CategoryRulePreview
import com.guibilar.financeinsights.core.model.CategoryRulePreviewInput
import com.guibilar.financeinsights.core.model.ImportResult
import com.guibilar.financeinsights.core.model.RulesResult
import com.guibilar.financeinsights.core.model.TransactionInput
import com.guibilar.financeinsights.core.model.TransactionLink
import com.guibilar.financeinsights.core.model.TransactionUpdate
import com.guibilar.financeinsights.core.model.BulkUpdateResult
import com.guibilar.financeinsights.core.model.ReviewReport
import com.guibilar.financeinsights.core.model.SpendingForecast
import com.guibilar.financeinsights.core.model.TransactionBulkUpdate
import com.guibilar.financeinsights.core.model.TransferCheck
import com.guibilar.financeinsights.core.model.UncategorisedReport
import com.guibilar.financeinsights.core.model.UnmatchedTransfersReport
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The finance API, under `<server>/api/`. Every call needs the session cookie that [AuthApi.login] sets: make it with
 * the signed-in client, `client.api<FinanceApi>()`.
 */
interface FinanceApi {
    @GET("Reports/monthly-categorized-graph")
    suspend fun yearReport(): CategorizedReport

    @GET("Reports/current-month-categorized-graph")
    suspend fun monthReport(): CategorizedReport

    @GET("Reports/cash-flow")
    suspend fun cashFlow(): CashFlowReport

    /** Totals for what the list's criteria pick, per period, with running totals and the top merchants. */
    @POST("Reports/breakdown")
    suspend fun breakdown(@Body input: BreakdownInput): Breakdown

    /** A page of the merchants the list's criteria spent at, largest first; page 1 is the breakdown's top ones. */
    @POST("Reports/merchants")
    suspend fun merchants(@Body input: MerchantsInput): Page<MerchantTotal>

    /**
     * The recurring payments with what the user decided about each (the Subscriptions module of Hestia.Api). A
     * read-only user can call this one only.
     */
    @GET("subscriptions")
    suspend fun subscriptions(): SubscriptionList

    /** Tracks or ignores a recurring payment. 404 when Finance does not find it any more. */
    @PUT("subscriptions/{id}")
    suspend fun setSubscription(@Path("id") id: String, @Body input: SubscriptionInput): Subscription

    /** Removes the decision: the payment is New again. */
    @DELETE("subscriptions/{id}")
    suspend fun resetSubscription(@Path("id") id: String)

    /** Where this month's spending is heading, and each monthly and yearly budget. */
    @GET("Reports/forecast")
    suspend fun forecast(): SpendingForecast

    /** Merchants left in Other because no rule names them. */
    /** Transfers with no other side; the ones marked as checked too when [includeChecked]. */
    @GET("Reports/unmatched-transfers")
    suspend fun unmatchedTransfers(@Query("includeChecked") includeChecked: Boolean = false): UnmatchedTransfersReport

    /** Marks a transfer with no other side as checked (the list leaves it out), or takes the mark off. */
    @PUT("Transaction/{id}/TransferChecked")
    suspend fun setTransferChecked(@Path("id") id: String, @Body check: TransferCheck): Transaction

    @GET("Reports/uncategorised")
    suspend fun uncategorised(): UncategorisedReport

    /** A month, or a year without [month]; the last complete month without either. */
    @GET("Reports/review")
    suspend fun review(@Query("year") year: Int? = null, @Query("month") month: Int? = null): ReviewReport

    /** One change (category, flow, budget) for many transactions at once. */
    @POST("Transaction/Bulk")
    suspend fun bulkUpdate(@Body update: TransactionBulkUpdate): BulkUpdateResult

    @POST("Transaction/Filter")
    suspend fun transactions(@Body filter: TransactionFilter): Page<Transaction>

    @POST("Budget/Filter")
    suspend fun budgets(@Body filter: BudgetFilter): Page<Budget>

    /** Every category, by name. */
    @GET("Categories")
    suspend fun categories(): List<Category>

    /** Every account: chequing, then savings, then credit cards, each by name. */
    @GET("Accounts")
    suspend fun accounts(): List<Account>

    /** Adds a transaction by hand; an identical one is a 409 unless [TransactionInput.allowDuplicate]. */
    @POST("Transaction")
    suspend fun addTransaction(@Body input: TransactionInput): Transaction

    @PUT("Transaction/{id}")
    suspend fun updateTransaction(@Path("id") id: String, @Body update: TransactionUpdate): Transaction

    /** Hides it from lists, reports and budgets; kept so a re-import doesn't add it back, and [restoreTransaction] undoes it. */
    @DELETE("Transaction/{id}")
    suspend fun deleteTransaction(@Path("id") id: String)

    @POST("Transaction/{id}/Restore")
    suspend fun restoreTransaction(@Path("id") id: String)

    @POST("Transaction/LinkTransaction")
    suspend fun linkTransaction(@Body link: TransactionLink)

    @POST("Transaction/UnlinkTransaction/{id}")
    suspend fun unlinkTransaction(@Path("id") id: String)

    /** Re-runs the category and flow rules over the stored transactions; picks made by hand stay. */
    @POST("Transaction/ApplyRules")
    suspend fun applyRules(): RulesResult

    /**
     * Imports a statement file into an account. A file that looks like another account's is a 409 with code
     * "account-mismatch", unless [confirmed] is "true".
     */
    @Multipart
    @POST("Transaction/Import")
    suspend fun importStatement(
        @Part file: MultipartBody.Part,
        @Part("accountId") accountId: RequestBody,
        @Part("confirmed") confirmed: RequestBody?,
    ): ImportResult

    @POST("CategoryRules")
    suspend fun addCategoryRule(@Body rule: CategoryRuleInput): CategoryRule

    /** What adding this rule first and re-applying the rules would change. */
    @POST("CategoryRules/Preview")
    suspend fun previewCategoryRule(@Body rule: CategoryRulePreviewInput): CategoryRulePreview

    @POST("Budget")
    suspend fun addBudget(@Body budget: BudgetInput): Budget

    @PUT("Budget/{id}")
    suspend fun updateBudget(@Path("id") id: String, @Body budget: BudgetInput): Budget

    /** Its linked transactions stay, unlinked. */
    @DELETE("Budget/{id}")
    suspend fun deleteBudget(@Path("id") id: String)

    /** Every category rule, in the order they are checked (position 0 first). */
    @GET("CategoryRules")
    suspend fun categoryRules(): List<CategoryRule>

    @PUT("CategoryRules/{id}")
    suspend fun updateCategoryRule(@Path("id") id: String, @Body rule: CategoryRuleInput): CategoryRule

    @DELETE("CategoryRules/{id}")
    suspend fun deleteCategoryRule(@Path("id") id: String)

    /** Moves a rule to another position; answers with every rule in the new order. */
    @POST("CategoryRules/{id}/Move")
    suspend fun moveCategoryRule(@Path("id") id: String, @Body move: CategoryRuleMove): List<CategoryRule>

    /** Every flow rule, by keyword: the longest keyword in a description wins. */
    @GET("FlowRules")
    suspend fun flowRules(): List<FlowRule>

    @POST("FlowRules")
    suspend fun addFlowRule(@Body rule: FlowRuleInput): FlowRule

    @PUT("FlowRules/{id}")
    suspend fun updateFlowRule(@Path("id") id: String, @Body rule: FlowRuleInput): FlowRule

    @DELETE("FlowRules/{id}")
    suspend fun deleteFlowRule(@Path("id") id: String)

    @POST("Categories")
    suspend fun addCategory(@Body category: CategoryInput): Category

    /** Renames and/or recolours it; everything using it follows. */
    @PUT("Categories/{id}")
    suspend fun updateCategory(@Path("id") id: String, @Body category: CategoryInput): Category

    /** Deletes it after moving its transactions and rules to [moveTo] (Other when null); built-in ones are a 409. */
    @DELETE("Categories/{id}")
    suspend fun deleteCategory(@Path("id") id: String, @Query("moveTo") moveTo: String?)

    /** Every tag, by name, with how many transactions carry it. */
    @GET("Tags")
    suspend fun tags(): List<Tag>

    /** A name already used, ignoring case, is a 409. */
    @POST("Tags")
    suspend fun addTag(@Body tag: TagInput): Tag

    @PUT("Tags/{id}")
    suspend fun renameTag(@Path("id") id: String, @Body tag: TagInput): Tag

    /** Deletes it and takes it off every transaction. */
    @DELETE("Tags/{id}")
    suspend fun deleteTag(@Path("id") id: String)

    /** The balances entered for an account, newest first. */
    @GET("Accounts/{id}/Balances")
    suspend fun balances(@Path("id") id: String): List<AccountBalance>

    /** Its balance at the end of a day, replacing one entered for that day before. */
    @POST("Accounts/{id}/Balances")
    suspend fun setBalance(@Path("id") id: String, @Body balance: AccountBalanceInput): AccountBalance

    @DELETE("Accounts/{id}/Balances/{balanceId}")
    suspend fun deleteBalance(@Path("id") id: String, @Path("balanceId") balanceId: String)

    /** What every account holds or owes today and at each of the last twelve month ends. */
    @GET("Reports/net-worth")
    suspend fun netWorth(): NetWorthReport

    // The GICs (fixed-rate certificates): the list, the ladder, and their changes. The server calculates every amount.

    /** All GICs, by maturity date. */
    @GET("Gics")
    suspend fun gics(): List<Gic>

    @POST("Gics")
    suspend fun addGic(@Body gic: GicInput): Gic

    @PUT("Gics/{id}")
    suspend fun updateGic(@Path("id") id: String, @Body gic: GicInput): Gic

    /** A new GIC that renews [id]: 409 when it has a renewal already. */
    @POST("Gics/{id}/renew")
    suspend fun renewGic(@Path("id") id: String, @Body gic: GicInput): Gic

    /** Cashes a cashable GIC before its maturity, on a day (today when null). */
    @POST("Gics/{id}/cash-out")
    suspend fun cashOutGic(@Path("id") id: String, @Body cashOut: GicCashOutInput): Gic

    @DELETE("Gics/{id}/cash-out")
    suspend fun undoGicCashOut(@Path("id") id: String): Gic

    /** Deletes a GIC; with a cash account, its transactions go too. */
    @DELETE("Gics/{id}")
    suspend fun deleteGic(@Path("id") id: String)

    /** The GICs that are not matured, as a ladder, with the totals. */
    @GET("Reports/gic-ladder")
    suspend fun gicLadder(): GicLadderReport

    /** The GICs by issuer and plan, against the CDIC limit. */
    @GET("Reports/gic-insurance")
    suspend fun gicInsurance(): GicInsuranceReport

    /** What the issuers pay from today to a year from now, by day. */
    @GET("Reports/gic-events")
    suspend fun gicEvents(): List<GicEvent>

    /** The GIC interest that is income of a calendar year. */
    @GET("Reports/gic-tax")
    suspend fun gicTax(@Query("year") year: Int): GicTaxReport

    /** What the GICs earned a year, before and after inflation. */
    @GET("Reports/gic-returns")
    suspend fun gicReturns(): GicReturnsReport

    /** A ladder calculated and not stored. */
    @POST("Gics/ladder-preview")
    suspend fun previewGicLadder(@Body ladder: GicLadderPreviewInput): GicLadderPreview

    // The savings goals: the server makes the GIC plan of each one.

    /** All goals, by purchase date, archived ones too. */
    @GET("Goals")
    suspend fun goals(): List<Goal>

    @POST("Goals")
    suspend fun addGoal(@Body goal: GoalInput): Goal

    @PUT("Goals/{id}")
    suspend fun updateGoal(@Path("id") id: String, @Body goal: GoalInput): Goal

    @GET("Goals/{id}/plan")
    suspend fun goalPlan(@Path("id") id: String): GoalPlan

    /** The kept plans of a goal, newest first. */
    @GET("Goals/{id}/versions")
    suspend fun goalVersions(@Path("id") id: String): List<GoalVersion>

    /** Records a GIC that was bought for a goal: 400 when it matures after the purchase date. */
    @POST("Goals/{id}/gics")
    suspend fun addGoalGic(@Path("id") id: String, @Body gic: GicInput): Gic

    /** Counts a GIC for a goal, or takes it off. */
    @PUT("Gics/{id}/goal")
    suspend fun setGicGoal(@Path("id") id: String, @Body goal: GicGoalInput): Gic

    /** The newest rate of each bank and term. */
    @GET("SavingsRates")
    suspend fun savingsRates(): List<SavingsRate>

    @PUT("SavingsRates")
    suspend fun saveSavingsRates(@Body rates: SavingsRatesInput): List<SavingsRate>

    @GET("SavingsProfile")
    suspend fun savingsProfile(): SavingsProfile

    @PUT("SavingsProfile")
    suspend fun saveSavingsProfile(@Body profile: SavingsProfileInput): SavingsProfile

    @GET("SavingsLimits")
    suspend fun savingsLimits(): List<SavingsLimits>

    @PUT("SavingsLimits/{year}")
    suspend fun saveSavingsLimits(@Path("year") year: Int, @Body limits: SavingsLimitsInput): SavingsLimits

    @POST("Accounts")
    suspend fun addAccount(@Body account: AccountInput): Account

    @PUT("Accounts/{id}")
    suspend fun updateAccount(@Path("id") id: String, @Body account: AccountUpdate): Account

    /** Only an account without transactions (deleted ones included) can be deleted; otherwise a 409. */
    @DELETE("Accounts/{id}")
    suspend fun deleteAccount(@Path("id") id: String)
}
