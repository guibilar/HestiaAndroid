package com.guibilar.financeinsights.ui.goals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.guibilar.financeinsights.core.logic.Money
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.model.Goal
import com.guibilar.financeinsights.core.model.GoalPlan
import com.guibilar.financeinsights.core.model.GoalStep
import com.guibilar.financeinsights.core.model.GoalYear
import com.guibilar.financeinsights.core.model.RegisteredPlan
import com.guibilar.financeinsights.core.model.formatRate
import com.guibilar.financeinsights.core.model.goalTermLabel
import com.guibilar.financeinsights.ui.LocalFinanceCanWrite
import com.guibilar.financeinsights.ui.common.EmptyState
import com.guibilar.financeinsights.ui.common.ErrorState
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.SectionCard
import com.guibilar.financeinsights.ui.common.Skeleton
import com.guibilar.financeinsights.ui.common.StatTile
import com.guibilar.financeinsights.ui.investments.GicDraft
import com.guibilar.financeinsights.ui.investments.GicSheet
import com.guibilar.financeinsights.ui.investments.rateText
import com.guibilar.financeinsights.ui.settings.SettingsScaffold
import com.guibilar.financeinsights.ui.theme.LocalChartColors
import java.time.LocalDate

/** "$3,000.00 in a GIC of 5 years at 4.05%, in EQ FHSA (FHSA). It matures on Feb 1, 2032." */
internal fun describe(step: GoalStep): String {
    val term = step.termMonths ?: 0
    val product = if (term == 0) "in the notice account" else "in a GIC of ${goalTermLabel(term)}"
    val ends = step.maturityDate?.let { " It matures on ${formatDay(it)}." }.orEmpty()
    return "${Money.format(step.amount)} $product at ${formatRate(step.rate)}, ${where(step)}.$ends"
}

/** "in EQ FHSA (FHSA)", "in Savings", "in a TFSA", "outside a registered plan". */
private fun where(step: GoalStep): String {
    val plan = step.plan.label.takeIf { step.plan != RegisteredPlan.None }
    return when {
        step.accountName == null -> if (plan == null) "outside a registered plan" else "in your $plan"
        plan == null -> "in ${step.accountName}"
        else -> "in ${step.accountName} ($plan)"
    }
}

/** How the gap can be closed, or null without a gap. */
internal fun closeTheGap(plan: GoalPlan): String? {
    if ((plan.goal.gap ?: 0.0) <= 0.0) return null
    val ways = listOfNotNull(
        plan.extraMonthlyDeposit?.let { "deposit ${Money.format(it)} more each month" },
        plan.laterPurchaseDate?.let { "buy on ${formatDay(it)}" },
    )
    return if (ways.isEmpty()) "No larger deposit and no date in the next 10 years closes the gap."
    else "To close the gap: ${ways.joinToString(", or ")}."
}

/** The form of the GIC that [step] planned. */
internal fun GoalStep.toDraft() = GicDraft(
    issuer = issuer,
    accountId = accountId,
    principal = Money.plain(amount),
    rate = rateText(rate),
    start = LocalDate.parse(date),
    maturity = maturityDate?.let(LocalDate::parse),
)

private enum class GoalSheetKind { Rates, Settings, Versions, Link }

/**
 * The savings goals: an amount to have on a date, and the GIC plan that gets there. The next purchase is at the top. A
 * read-only user sees all of it without the buttons that change something.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalsScreen(model: GoalsViewModel, contentPadding: PaddingValues, onBack: () -> Unit, openAccounts: () -> Unit) {
    val state by model.state.collectAsState()
    val planState by model.plan.collectAsState()
    val refreshing by model.refreshing.collectAsState()
    val canWrite = LocalFinanceCanWrite.current
    var editing by remember { mutableStateOf<Goal?>(null) }
    var adding by remember { mutableStateOf(false) }
    var buying by remember { mutableStateOf<GoalStep?>(null) }
    var sheet by remember { mutableStateOf<GoalSheetKind?>(null) }
    var openYear by rememberSaveable { mutableStateOf<Int?>(null) }
    LifecycleResumeEffect(model) {
        model.resumed()
        onPauseOrDispose {}
    }
    val selected = (state as? LoadState.Loaded)?.value?.selected
    SettingsScaffold("Goals", onBack, contentPadding, model.messages) {
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = model::refresh, modifier = Modifier.fillMaxSize()) {
            when (val current = state) {
                LoadState.Loading -> Box(Modifier.padding(16.dp)) { Skeleton(lines = 6, lineHeight = 28.dp) }
                is LoadState.Failed -> ErrorState(current.message, model::reload)
                is LoadState.Loaded -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val data = current.value
                    item { Header(canWrite, add = { adding = true }, open = { sheet = it }) }
                    if (selected == null) {
                        item {
                            EmptyState(
                                "No goals yet. Add a goal with its amount and its date. Enter the rates of your bank, and the page shows " +
                                    "the GIC to buy with each monthly deposit.",
                            )
                        }
                    } else {
                        item { GoalPicker(data.goals, selected, model::select) }
                        item {
                            GoalHeader(
                                selected,
                                edit = { editing = selected }.takeIf { canWrite },
                                link = { sheet = GoalSheetKind.Link }.takeIf { canWrite && data.free.isNotEmpty() },
                                versions = { sheet = GoalSheetKind.Versions },
                            )
                        }
                        when (val plan = planState) {
                            LoadState.Loading -> item { Skeleton(lines = 6, lineHeight = 28.dp) }
                            is LoadState.Failed -> item { ErrorState(plan.message, model::retryPlan) }
                            is LoadState.Loaded -> plan(
                                plan.value,
                                openYear,
                                toggleYear = { openYear = if (openYear == it) null else it },
                                buy = { step: GoalStep -> buying = step }.takeIf { canWrite },
                                takeOff = { id: String -> model.setGoal(id, null) }.takeIf { canWrite },
                                open = { sheet = it },
                                openAccounts = openAccounts,
                            )
                        }
                    }
                }
            }
        }
    }
    if (adding || editing != null) {
        GoalSheet(model, editing) {
            adding = false
            editing = null
        }
    }
    val goal = selected ?: return NoGoalSheets(model, sheet, canWrite) { sheet = null }
    buying?.let { step ->
        val accounts by model.accounts.collectAsState()
        GicSheet(
            accounts, model::loadAccounts, gic = null, renews = null,
            submit = { model.record(goal, it) },
            prefill = step.toDraft(),
            onDismiss = { buying = null },
        )
    }
    when (sheet) {
        GoalSheetKind.Versions -> VersionsSheet(model, goal) { sheet = null }
        GoalSheetKind.Link -> LinkGicSheet(model, goal) { sheet = null }
        else -> NoGoalSheets(model, sheet, canWrite, goal.issuer) { sheet = null }
    }
}

/** The sheets that do not need a goal. */
@Composable
private fun NoGoalSheets(model: GoalsViewModel, sheet: GoalSheetKind?, canWrite: Boolean, issuer: String = "", onDismiss: () -> Unit) {
    when (sheet) {
        GoalSheetKind.Rates -> RatesSheet(model, issuer, canWrite, onDismiss)
        GoalSheetKind.Settings -> SavingsSettingsSheet(model, canWrite, onDismiss)
        else -> {}
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(canWrite: Boolean, add: () -> Unit, open: (GoalSheetKind) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "What to buy each month to have an amount on a date.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { open(GoalSheetKind.Rates) }) { Text("Rates") }
            OutlinedButton(onClick = { open(GoalSheetKind.Settings) }) { Text("Tax and limits") }
            if (canWrite) Button(onClick = add) { Text("New goal") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalPicker(goals: List<Goal>, selected: Goal, pick: (Goal) -> Unit) {
    if (goals.size < 2) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        goals.forEach { goal ->
            FilterChip(
                goal.id == selected.id,
                onClick = { pick(goal) },
                label = { Text(if (goal.archived) "${goal.name} (archived)" else goal.name) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalHeader(goal: Goal, edit: (() -> Unit)?, link: (() -> Unit)?, versions: () -> Unit) {
    Column {
        Text(goal.name, style = MaterialTheme.typography.titleLarge)
        Text(
            "${Money.format(goal.targetAmount)} on ${formatDay(goal.purchaseDate)} · ${Money.format(goal.monthlyDeposit)} a month",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (edit != null) TextButton(onClick = edit) { Text("Edit") }
            if (link != null) TextButton(onClick = link) { Text("Add a GIC that you have") }
            TextButton(onClick = versions) { Text("Versions") }
        }
    }
}

/** The parts of a plan as rows of the page. Without a plan: only what is missing. */
private fun LazyListScope.plan(
    plan: GoalPlan,
    openYear: Int?,
    toggleYear: (Int) -> Unit,
    buy: ((GoalStep) -> Unit)?,
    takeOff: ((String) -> Unit)?,
    open: (GoalSheetKind) -> Unit,
    openAccounts: () -> Unit,
) {
    if (plan.goal.missing.isNotEmpty()) item { Missing(plan, open, openAccounts) }
    if (plan.goal.stopped) return
    if (plan.warnings.isNotEmpty()) item { Warnings(plan) }
    if (plan.nextSteps.isNotEmpty()) item { NextSteps(plan.nextSteps, buy) }
    item { Totals(plan) }
    closeTheGap(plan)?.let { text -> item { Text(text, style = MaterialTheme.typography.bodyLarge) } }
    item {
        SectionCard("The GICs by year") {
            plan.years.forEach { year -> YearOfPlan(year, year.year == openYear, { toggleYear(year.year) }, takeOff) }
        }
    }
    item {
        Text(
            (listOf("This is an estimate, not advice. Hestia buys nothing.") + plan.assumptions +
                "Calculation ${plan.calculationId} of ${formatDay(plan.asOf)}").joinToString("\n"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Missing(plan: GoalPlan, open: (GoalSheetKind) -> Unit, openAccounts: () -> Unit) {
    val fields = plan.goal.missing.map { it.field }
    SectionCard(if (plan.goal.stopped) "The plan needs more information" else "One figure is missing") {
        plan.goal.missing.forEach { Text("• ${it.message}", style = MaterialTheme.typography.bodyMedium) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (fields.any { it.startsWith("rate.") }) TextButton(onClick = { open(GoalSheetKind.Rates) }) { Text("Enter rates") }
            if ("marginalTaxRate" in fields || "fhsaDeposits" in fields) {
                TextButton(onClick = { open(GoalSheetKind.Settings) }) { Text("Open tax and limits") }
            }
            if (fields.any { it.endsWith("Room") }) TextButton(onClick = openAccounts) { Text("Open accounts") }
        }
    }
}

@Composable
private fun Warnings(plan: GoalPlan) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            plan.warnings.forEach {
                Text(it.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

@Composable
private fun NextSteps(steps: List<GoalStep>, buy: ((GoalStep) -> Unit)?) {
    SectionCard("Next: ${formatDay(steps.first().date)}") {
        steps.forEach { step ->
            Text(describe(step), style = MaterialTheme.typography.bodyLarge)
            if (buy != null && (step.termMonths ?: 0) > 0) TextButton(onClick = { buy(step) }) { Text("I bought it") }
        }
    }
}

@Composable
private fun Totals(plan: GoalPlan) {
    fun amount(value: Double?) = value?.let(Money::format) ?: "–"
    val goal = plan.goal
    val reached = goal.gap == 0.0
    val good = LocalChartColors.current.positive
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            StatTile("After tax", amount(goal.totalAfterTax), Icons.Outlined.Payments, tile, hint = "of ${Money.format(goal.targetAmount)}")
            StatTile(
                "Gap", amount(goal.gap), Icons.Outlined.Flag, tile,
                hint = if (reached) "The plan reaches the target" else "to the target",
                hintColor = if (reached) good else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            StatTile(
                "Before tax", amount(goal.totalBeforeTax), Icons.AutoMirrored.Outlined.TrendingUp, tile,
                hint = "${Money.format(plan.totalDeposited)} paid in",
            )
            StatTile("Interest", amount(plan.totalInterest), Icons.Outlined.Percent, tile, hint = "Tax: ${amount(plan.tax)}")
        }
    }
}

/** A year of the plan: its totals, and its GICs when it is open. */
@Composable
private fun YearOfPlan(year: GoalYear, open: Boolean, toggle: () -> Unit, takeOff: ((String) -> Unit)?) {
    HorizontalDivider()
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = if (open) "Close" else "Show the GICs", role = Role.Button, onClick = toggle)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(year.year.toString(), fontWeight = FontWeight.SemiBold)
        Text(
            "${year.steps.size} ${if (year.steps.size == 1) "purchase" else "purchases"} · ${Money.format(year.amount)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(Money.format(year.valueAtPurchase))
    }
    if (!open) return
    year.steps.forEach { step ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text("${formatDay(step.date)} · ${Money.format(step.amount)}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    listOfNotNull(
                        step.accountName ?: step.plan.label,
                        step.termMonths?.let(::goalTermLabel) ?: "Bought",
                        formatRate(step.rate),
                        step.maturityDate?.let { "to ${formatDay(it)}" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                step.gicId?.let { id -> if (takeOff != null) TextButton(onClick = { takeOff(id) }) { Text("Take off the goal") } }
            }
            Text(Money.format(step.valueAtPurchase), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
