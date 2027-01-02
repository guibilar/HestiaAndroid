package com.guibilar.financeinsights.ui.goals

import androidx.lifecycle.viewModelScope
import com.guibilar.financeinsights.core.api.FinanceApi
import com.guibilar.financeinsights.core.api.apiCall
import com.guibilar.financeinsights.core.model.Account
import com.guibilar.financeinsights.core.model.Gic
import com.guibilar.financeinsights.core.model.GicGoalInput
import com.guibilar.financeinsights.core.model.GicInput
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

/** The goals, the one that is open (null without goals), and the GICs (empty when they did not load). */
data class Goals(val goals: List<Goal>, val selected: Goal?, val gics: List<Gic> = emptyList()) {
    /** The GICs without a goal that mature before the purchase of the open goal. */
    val free: List<Gic>
        get() = selected?.let { goal -> gics.filter { it.goalId == null && (it.cashedOn ?: it.maturityDate) <= goal.purchaseDate } }.orEmpty()
}

/** The tax profile and the limits by year. */
data class SavingsSettings(val profile: SavingsProfile, val limits: List<SavingsLimits>)

/**
 * The savings goals with the plan of the one that is open, the rates of the banks, the tax profile, and the limits.
 * The server calculates every amount; each change loads the goals and the plan again.
 */
class GoalsViewModel(private val api: FinanceApi, val today: () -> LocalDate = LocalDate::now) : SettingsViewModel() {
    private val _state = MutableStateFlow<LoadState<Goals>>(LoadState.Loading)
    val state: StateFlow<LoadState<Goals>> = _state.asStateFlow()
    private val _plan = MutableStateFlow<LoadState<GoalPlan>>(LoadState.Loading)
    val plan: StateFlow<LoadState<GoalPlan>> = _plan.asStateFlow()
    private val _rates = MutableStateFlow<LoadState<List<SavingsRate>>>(LoadState.Loading)
    val rates: StateFlow<LoadState<List<SavingsRate>>> = _rates.asStateFlow()
    private val _settings = MutableStateFlow<LoadState<SavingsSettings>>(LoadState.Loading)
    val settings: StateFlow<LoadState<SavingsSettings>> = _settings.asStateFlow()
    private val _versions = MutableStateFlow<LoadState<List<GoalVersion>>>(LoadState.Loading)
    val versions: StateFlow<LoadState<List<GoalVersion>>> = _versions.asStateFlow()
    private val _accounts = MutableStateFlow<LoadState<List<Account>>>(LoadState.Loading)
    val accounts: StateFlow<LoadState<List<Account>>> = _accounts.asStateFlow()
    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()
    private var selectedId: String? = null
    private var planJob: Job? = null

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            val gics = async { apiCall { api.gics() }.getOrNull() }
            when (val result = load("Could not load your goals.") { api.goals() }) {
                is LoadState.Loaded -> {
                    // The archived goals last.
                    val goals = result.value.sortedBy { it.archived }
                    val selected = goals.firstOrNull { it.id == selectedId } ?: goals.firstOrNull()
                    _state.value = LoadState.Loaded(Goals(goals, selected, gics.await().orEmpty()))
                    loadPlan(selected)
                }
                // A failed refresh keeps what was showing.
                else -> if (_state.value !is LoadState.Loaded) _state.value = LoadState.Failed((result as LoadState.Failed).message)
            }
            _refreshing.value = false
        }
        loadRates()
    }

    fun refresh() {
        _refreshing.value = true
        reload()
    }

    override fun reloadOnResume() = reload()

    fun select(goal: Goal) {
        selectedId = goal.id
        val current = (_state.value as? LoadState.Loaded)?.value ?: return
        _state.value = LoadState.Loaded(current.copy(selected = goal))
        loadPlan(goal)
    }

    fun retryPlan() {
        _plan.value = LoadState.Loading
        loadPlan((_state.value as? LoadState.Loaded)?.value?.selected)
    }

    /** The plan of [goal]. The plan of another goal does not stay while it loads. */
    private fun loadPlan(goal: Goal?) {
        planJob?.cancel()
        if (goal == null) return
        if ((_plan.value as? LoadState.Loaded)?.value?.goal?.id != goal.id) _plan.value = LoadState.Loading
        planJob = viewModelScope.launch {
            val result = load("Could not load the plan.") { api.goalPlan(goal.id) }
            if (result !is LoadState.Failed || _plan.value !is LoadState.Loaded) _plan.value = result
        }
    }

    fun loadRates() {
        viewModelScope.launch {
            val result = load("Could not load the rates.") { api.savingsRates() }
            if (result !is LoadState.Failed || _rates.value !is LoadState.Loaded) _rates.value = result
        }
    }

    fun loadSettings() {
        _settings.value = LoadState.Loading
        viewModelScope.launch {
            _settings.value = load("Could not load the settings.") { SavingsSettings(api.savingsProfile(), api.savingsLimits()) }
        }
    }

    fun loadVersions(goal: Goal) {
        _versions.value = LoadState.Loading
        viewModelScope.launch { _versions.value = load("Could not load the versions.") { api.goalVersions(goal.id) } }
    }

    fun loadAccounts() {
        if (_accounts.value is LoadState.Loaded) return
        viewModelScope.launch { _accounts.value = load("Could not load the accounts.") { api.accounts() } }
    }

    /** Adds a goal, or saves [editing]. Null when done, or why not (the sheet shows it). */
    suspend fun save(editing: Goal?, input: GoalInput): String? = change(
        "Could not save the goal.",
        { selectedId = (if (editing == null) api.addGoal(input) else api.updateGoal(editing.id, input)).id },
    ) {
        say("Saved ${input.name}")
        reload()
    }

    /** Records a GIC that was bought for [goal]. Null when done, or why not. */
    suspend fun record(goal: Goal, gic: GicInput): String? = change("Could not record the GIC.", { api.addGoalGic(goal.id, gic) }) {
        say("Recorded the GIC of ${gic.issuer}")
        reload()
    }

    /** Counts a GIC for [goal], or takes it off its goal (null). */
    fun setGoal(gicId: String, goal: Goal?) {
        viewModelScope.launch {
            change("Could not change the goal of the GIC.", { api.setGicGoal(gicId, GicGoalInput(goal?.id)) }) {
                say(if (goal == null) "The GIC is off the goal" else "The GIC counts for ${goal.name}")
            }?.let(::say)
            reload()
        }
    }

    suspend fun saveRates(input: SavingsRatesInput): String? = change("Could not save the rates.", { api.saveSavingsRates(input) }) {
        say("Saved the rates of ${input.issuer}")
        reload()
    }

    suspend fun saveProfile(input: SavingsProfileInput): String? = change("Could not save the tax profile.", { api.saveSavingsProfile(input) }) {
        say("Saved the tax profile")
        reload()
    }

    suspend fun saveLimits(year: Int, input: SavingsLimitsInput): String? = change("Could not save the limits.", { api.saveSavingsLimits(year, input) }) {
        say("Saved the limits of $year")
        reload()
    }
}
