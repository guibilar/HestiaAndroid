package com.guibilar.financeinsights.ui.investments

import androidx.lifecycle.viewModelScope
import com.guibilar.financeinsights.core.api.FinanceApi
import com.guibilar.financeinsights.core.api.apiCall
import com.guibilar.financeinsights.core.api.apiError
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.model.Account
import com.guibilar.financeinsights.core.model.AccountType
import com.guibilar.financeinsights.core.model.Gic
import com.guibilar.financeinsights.core.model.GicCashOutInput
import com.guibilar.financeinsights.core.model.GicEvent
import com.guibilar.financeinsights.core.model.GicInput
import com.guibilar.financeinsights.core.model.GicInsuranceReport
import com.guibilar.financeinsights.core.model.GicLadderPreview
import com.guibilar.financeinsights.core.model.GicLadderPreviewInput
import com.guibilar.financeinsights.core.model.GicLadderReport
import com.guibilar.financeinsights.core.model.GicReturnsReport
import com.guibilar.financeinsights.core.model.GicStatus
import com.guibilar.financeinsights.core.model.GicTaxReport
import com.guibilar.financeinsights.core.model.cashOutDays
import com.guibilar.financeinsights.core.model.taxYears
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.load
import com.guibilar.financeinsights.ui.settings.SettingsViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** A GIC can be renewed from this many days before its maturity, as on the web. */
const val RENEW_DAYS = 90

/**
 * What the Investments page shows: every GIC, the ladder of the ones that run, the CDIC check (null when it did not
 * load), and what the issuers pay in the next twelve months (empty when it did not load).
 */
data class Investments(
    val gics: List<Gic>,
    val ladder: GicLadderReport,
    val insurance: GicInsuranceReport?,
    val payments: List<GicEvent> = emptyList(),
) {
    /** The GICs that run or start later, by maturity; then the matured ones, newest first. */
    val ordered: List<Gic>
        get() = gics.filter { it.status != GicStatus.Matured } + gics.filter { it.status == GicStatus.Matured }.reversed()

    /** The GIC that renews [gic], when the list has it. */
    fun renewalOf(gic: Gic): Gic? = gic.renewedToId?.let { id -> gics.firstOrNull { it.id == id } }
}

/** A matured GIC, or one that matures within [RENEW_DAYS], without a renewal, can be renewed. */
fun canRenew(gic: Gic): Boolean =
    gic.renewedToId == null &&
        (gic.status == GicStatus.Matured || (gic.status == GicStatus.Active && gic.daysToMaturity <= RENEW_DAYS))

/** A cashable GIC that runs, without a renewal, can be cashed: from the day after its start. */
fun canCashOut(gic: Gic, today: LocalDate): Boolean =
    gic.cashable && gic.cashedOn == null && gic.renewedToId == null && gic.status == GicStatus.Active && cashOutDays(gic, today) != null

/**
 * The GICs (Hestia.Api's Finance module): the list, the ladder with its totals, the CDIC check, the coming payments, the
 * interest of a tax year, and the returns. Adds, saves, renews,
 * cashes out and deletes them; a ladder can be tried without saving. The server calculates every amount.
 */
class InvestmentsViewModel(private val api: FinanceApi, val today: () -> LocalDate = LocalDate::now) : SettingsViewModel() {
    private val _state = MutableStateFlow<LoadState<Investments>>(LoadState.Loading)
    val state: StateFlow<LoadState<Investments>> = _state.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()
    private val _accounts = MutableStateFlow<LoadState<List<Account>>>(LoadState.Loading)

    /** The accounts, for the form: loaded when it first opens. */
    val accounts: StateFlow<LoadState<List<Account>>> = _accounts.asStateFlow()

    private val _taxYear = MutableStateFlow(today().year)

    /** The year of [tax]: this year, until another one is picked. */
    val taxYear: StateFlow<Int> = _taxYear.asStateFlow()
    private val _tax = MutableStateFlow<LoadState<GicTaxReport>>(LoadState.Loading)
    val tax: StateFlow<LoadState<GicTaxReport>> = _tax.asStateFlow()
    private var taxJob: Job? = null
    private val _returns = MutableStateFlow<LoadState<GicReturnsReport>>(LoadState.Loading)
    val returns: StateFlow<LoadState<GicReturnsReport>> = _returns.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            val gics = async { load("Could not load your GICs.") { api.gics() } }
            val ladder = async { load("Could not load your GICs.") { api.gicLadder() } }
            // The CDIC check is a warning on top: without it, the page still shows.
            val insurance = async { apiCall { api.gicInsurance() }.getOrNull() }
            val payments = async { apiCall { api.gicEvents() }.getOrNull() }
            loadReturns()
            val list = gics.await()
            val report = ladder.await()
            val result = when {
                list is LoadState.Failed -> list
                report is LoadState.Failed -> report
                else -> LoadState.Loaded(Investments(list.valueOrNull!!, report.valueOrNull!!, insurance.await(), payments.await().orEmpty()))
            }
            // A failed refresh keeps what was showing.
            if (result !is LoadState.Failed || _state.value !is LoadState.Loaded) _state.value = result
            _refreshing.value = false
            // The GICs can have changed, so that the picked year is not one of theirs any more.
            val shown = (_state.value as? LoadState.Loaded)?.value
            if (shown != null && _taxYear.value !in taxYears(shown.gics, today().year)) setTaxYear(today().year) else loadTax()
        }
    }

    fun setTaxYear(year: Int) {
        if (year == _taxYear.value) return
        _taxYear.value = year
        retryTax()
    }

    fun retryTax() {
        _tax.value = LoadState.Loading
        loadTax()
    }

    /** The interest of the picked year. The answer for a year that was picked before does not count. */
    private fun loadTax() {
        taxJob?.cancel()
        taxJob = viewModelScope.launch {
            val year = _taxYear.value
            val result = load("Could not load the interest of the year.") { api.gicTax(year) }
            if (result !is LoadState.Failed || _tax.value !is LoadState.Loaded) _tax.value = result
        }
    }

    fun retryReturns() {
        _returns.value = LoadState.Loading
        loadReturns()
    }

    private fun loadReturns() {
        viewModelScope.launch {
            val result = load("Could not load the returns.") { api.gicReturns() }
            if (result !is LoadState.Failed || _returns.value !is LoadState.Loaded) _returns.value = result
        }
    }

    fun refresh() {
        _refreshing.value = true
        reload()
    }

    /** Back from another page or the background: a GIC changed on the web counts. */
    override fun reloadOnResume() = reload()

    /** Loads the accounts for the form, unless they are here already. */
    fun loadAccounts() {
        if (_accounts.value is LoadState.Loaded) return
        viewModelScope.launch { _accounts.value = load("Could not load the accounts.") { api.accounts() } }
    }

    /** Adds a GIC, or saves [editing]. Null when done, or why not (the sheet shows it). */
    suspend fun save(editing: Gic?, input: GicInput): String? =
        if (editing == null) {
            change("Could not add the GIC.", { api.addGic(input) }) {
                say("Added the GIC of ${input.issuer}")
                reload()
            }
        } else {
            change("Could not save the GIC.", { api.updateGic(editing.id, input) }) {
                say("Saved the GIC of ${input.issuer}")
                reload()
            }.also { if (it != null) reload() }
        }

    /** Renews [old] with a new GIC. Null when done, or why not. */
    suspend fun renew(old: Gic, input: GicInput): String? =
        change("Could not renew the GIC.", { api.renewGic(old.id, input) }) {
            say(if (input.issuer == old.issuer) "Renewed the GIC of ${old.issuer}" else "Renewed the GIC of ${old.issuer} with ${input.issuer}")
            reload()
        }.also { if (it != null) reload() }

    /** Cashes [gic] out on [day]. Null when done, or why not. */
    suspend fun cashOut(gic: Gic, day: LocalDate): String? =
        change("Could not cash out the GIC.", { api.cashOutGic(gic.id, GicCashOutInput(day.toString())) }) {
            say("Cashed out the ${gic.kind.inSentence} of ${gic.issuer} on ${formatDay(day)}")
            reload()
        }.also { if (it != null) reload() }

    fun undoCashOut(gic: Gic) {
        viewModelScope.launch {
            change("Could not undo the cash out.", { api.undoGicCashOut(gic.id) }) {
                say("The ${gic.kind.inSentence} of ${gic.issuer} runs to ${formatDay(gic.maturityDate)} again")
            }?.let(::say)
            reload()
        }
    }

    fun delete(gic: Gic) {
        viewModelScope.launch {
            change("Could not delete the GIC.", { api.deleteGic(gic.id) }) { say("Deleted the GIC of ${gic.issuer}") }?.let(::say)
            reload()
        }
    }

    /** A ladder calculated and not stored: the preview, or why not. */
    suspend fun preview(input: GicLadderPreviewInput): Result<GicLadderPreview> = outlivingScreen {
        val result = apiCall { api.previewGicLadder(input) }
        result.apiError?.let { Result.failure(IllegalArgumentException(it.validationOr(it.loadMessage("Could not plan the ladder.")))) } ?: result
    }

    companion object {
        /** A GIC is held in a savings or investment account. */
        fun holding(accounts: List<Account>) = accounts.filter { it.type.holdsSavings }

        /** Where the money of a GIC can come from and go back to. */
        fun cash(accounts: List<Account>) = accounts.filter { it.type == AccountType.Chequing || it.type == AccountType.Savings }
    }
}
