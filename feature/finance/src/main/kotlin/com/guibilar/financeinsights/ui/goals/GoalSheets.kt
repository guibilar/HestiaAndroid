package com.guibilar.financeinsights.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.guibilar.financeinsights.core.logic.Money
import com.guibilar.financeinsights.core.logic.amountError
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.logic.parseAmount
import com.guibilar.financeinsights.core.model.GOAL_TERMS
import com.guibilar.financeinsights.core.model.GicInput
import com.guibilar.financeinsights.core.model.Goal
import com.guibilar.financeinsights.core.model.GoalInput
import com.guibilar.financeinsights.core.model.GoalVersion
import com.guibilar.financeinsights.core.model.SavingsLimitsInput
import com.guibilar.financeinsights.core.model.SavingsProfileInput
import com.guibilar.financeinsights.core.model.SavingsRate
import com.guibilar.financeinsights.core.model.SavingsRatesInput
import com.guibilar.financeinsights.core.model.TermRate
import com.guibilar.financeinsights.core.model.formatRate
import com.guibilar.financeinsights.core.model.goalTermLabel
import com.guibilar.financeinsights.ui.common.DateField
import com.guibilar.financeinsights.ui.common.ErrorState
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.Skeleton
import com.guibilar.financeinsights.ui.investments.parseRate
import com.guibilar.financeinsights.ui.investments.rateText
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What the goal form holds, as typed. */
internal data class GoalDraft(
    val name: String = "",
    val target: String = "",
    val purchase: LocalDate? = null,
    val monthly: String = "",
    val first: LocalDate? = null,
    val start: String = "",
    val issuer: String = "",
    val buffer: String = GoalInput.DEFAULT_BUFFER.toString(),
    val firstHome: Boolean = false,
    val archived: Boolean = false,
)

internal fun Goal.toDraft() = GoalDraft(
    name = name,
    target = Money.plain(targetAmount),
    purchase = LocalDate.parse(purchaseDate),
    monthly = if (monthlyDeposit == 0.0) "" else Money.plain(monthlyDeposit),
    first = LocalDate.parse(firstDepositDate),
    start = if (startAmount == 0.0) "" else Money.plain(startAmount),
    issuer = issuer,
    buffer = bufferDays.toString(),
    firstHome = firstHome,
    archived = archived,
)

/** What is wrong with each field, by field ("name", "target", "purchase", "monthly", "first", "start", "issuer", "buffer"). */
internal fun goalDraftErrors(draft: GoalDraft): Map<String, String> = buildMap {
    if (draft.name.isBlank()) put("name", "Enter a name.")
    amountError(draft.target)?.let { put("target", it) }
    // The monthly deposit can be empty when there is money to start with.
    when {
        draft.monthly.isNotBlank() -> {
            val error = amountError(draft.monthly)
                ?: "The deposit is too large.".takeIf { parseAmount(draft.monthly)!! > GoalInput.MAX_MONTHLY }
            error?.let { put("monthly", it) }
        }
        draft.start.isBlank() -> put("monthly", "Enter a monthly deposit, or money saved already.")
    }
    if (draft.start.isNotBlank()) amountError(draft.start)?.let { put("start", it) }
    if (draft.issuer.isBlank()) put("issuer", "Enter the bank.")
    if (draft.buffer.toIntOrNull()?.let { it in 0..GoalInput.MAX_BUFFER } != true) put("buffer", "From 0 to ${GoalInput.MAX_BUFFER} days.")
    val first = draft.first
    val purchase = draft.purchase
    if (first == null) put("first", "Choose the first deposit date.")
    when {
        purchase == null -> put("purchase", "Choose the purchase date.")
        first != null && purchase <= first -> put("purchase", "The purchase is after the first deposit.")
        first != null && purchase > first.plusYears(GoalInput.MAX_YEARS.toLong()) ->
            put("purchase", "At most ${GoalInput.MAX_YEARS} years after the first deposit.")
    }
}

/** The draft as the API takes it; call it only when [goalDraftErrors] is empty. */
internal fun GoalDraft.toInput() = GoalInput(
    name = name.trim(),
    targetAmount = parseAmount(target)!!,
    purchaseDate = purchase!!.toString(),
    monthlyDeposit = parseAmount(monthly) ?: 0.0,
    firstDepositDate = first!!.toString(),
    startAmount = parseAmount(start) ?: 0.0,
    issuer = issuer.trim(),
    bufferDays = buffer.toInt(),
    firstHome = firstHome,
    archived = archived,
)

/** A bottom sheet with a title that scrolls. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun Hint(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Problem(text: String?) {
    text?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    suffix: String? = null,
    error: String? = null,
    hint: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        prefix = prefix?.let { { Text(it) } },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        isError = error != null,
        supportingText = (error ?: hint)?.let { { Text(it) } },
        modifier = modifier.fillMaxWidth(),
    )
}

/** Adds a goal, or edits [goal]. */
@Composable
internal fun GoalSheet(model: GoalsViewModel, goal: Goal?, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val rates by model.rates.collectAsState()
    var draft by remember {
        val banks = (rates as? LoadState.Loaded)?.value.orEmpty().map { it.issuer }.distinct()
        mutableStateOf(goal?.toDraft() ?: GoalDraft(first = model.today(), issuer = banks.singleOrNull().orEmpty()))
    }
    var tried by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val errors = goalDraftErrors(draft)
    fun shown(field: String) = errors[field]?.takeIf { tried }

    Sheet(if (goal == null) "New goal" else "Edit goal", onDismiss) {
        OutlinedTextField(
            value = draft.name,
            onValueChange = { draft = draft.copy(name = it.take(GoalInput.MAX_NAME)) },
            label = { Text("Name") },
            placeholder = { Text("First home") },
            singleLine = true,
            isError = shown("name") != null,
            supportingText = shown("name")?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
        NumberField("Target amount", draft.target, { draft = draft.copy(target = it) }, prefix = "$", error = shown("target"))
        DateField("Purchase date", draft.purchase, { draft = draft.copy(purchase = it) }, Modifier.fillMaxWidth(), shown("purchase") != null)
        Problem(shown("purchase"))
        NumberField("Monthly deposit", draft.monthly, { draft = draft.copy(monthly = it) }, prefix = "$", error = shown("monthly"))
        DateField("First deposit", draft.first, { draft = draft.copy(first = it) }, Modifier.fillMaxWidth(), shown("first") != null)
        Problem(shown("first"))
        NumberField(
            "Money saved already", draft.start, { draft = draft.copy(start = it) }, prefix = "$", error = shown("start"),
            hint = "It goes in with the first deposit.",
        )
        OutlinedTextField(
            value = draft.issuer,
            onValueChange = { draft = draft.copy(issuer = it.take(GicInput.MAX_ISSUER)) },
            label = { Text("Bank") },
            placeholder = { Text("EQ Bank") },
            singleLine = true,
            isError = shown("issuer") != null,
            supportingText = { Text(shown("issuer") ?: "The plan uses the rates of this bank.") },
            modifier = Modifier.fillMaxWidth(),
        )
        NumberField(
            "Safety buffer", draft.buffer, { draft = draft.copy(buffer = it.trim()) }, suffix = "business days", error = shown("buffer"),
            hint = "Each GIC matures at least this long before the purchase.",
        )
        Check("This is my first home. Only then the plan uses an FHSA.", draft.firstHome) { draft = draft.copy(firstHome = it) }
        if (goal != null) Check("Archived", draft.archived) { draft = draft.copy(archived = it) }
        Problem(error)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Button(
                enabled = !saving,
                onClick = {
                    tried = true
                    if (errors.isNotEmpty()) return@Button
                    saving = true
                    scope.launch {
                        error = model.save(goal, draft.toInput())
                        saving = false
                        if (error == null) onDismiss()
                    }
                },
            ) { Text(if (saving) "Saving…" else if (goal == null) "Add goal" else "Save") }
        }
    }
}

@Composable
private fun Check(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/** The newest rates of each bank, and a form to enter the rates of a bank on a day. */
@Composable
internal fun RatesSheet(model: GoalsViewModel, issuer: String, canWrite: Boolean, onDismiss: () -> Unit) {
    val state by model.rates.collectAsState()
    Sheet("Rates", onDismiss) {
        when (val rates = state) {
            LoadState.Loading -> Skeleton(lines = 4)
            is LoadState.Failed -> ErrorState(rates.message, model::loadRates)
            is LoadState.Loaded -> {
                RateList(rates.value)
                if (canWrite) RatesForm(model, issuer.ifEmpty { rates.value.firstOrNull()?.issuer.orEmpty() })
            }
        }
    }
}

@Composable
private fun RateList(rates: List<SavingsRate>) {
    if (rates.isEmpty()) Hint("No rates yet.")
    rates.groupBy { it.issuer }.forEach { (bank, ofBank) ->
        Text(bank, style = MaterialTheme.typography.titleSmall)
        ofBank.forEach { rate ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(goalTermLabel(rate.termMonths), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(formatRate(rate.rate), style = MaterialTheme.typography.bodyMedium)
                Text(
                    formatDay(rate.effectiveDate) + if (rate.stale) " · old" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (rate.stale) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The typed rates as the API takes them, or null when one is wrong. An empty field is left out. */
internal fun termRates(typed: Map<Int, String>): List<TermRate>? = GOAL_TERMS.mapNotNull { term ->
    val text = typed[term]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
    TermRate(term, parseRate(text)?.takeIf { it in 0.0..GicInput.MAX_RATE } ?: return null)
}

@Composable
private fun RatesForm(model: GoalsViewModel, issuer: String) {
    val scope = rememberCoroutineScope()
    var bank by remember { mutableStateOf(issuer) }
    var day by remember { mutableStateOf(model.today()) }
    val typed = remember { mutableStateMapOf<Int, String>() }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    HorizontalDivider()
    Text("Enter rates", style = MaterialTheme.typography.titleMedium)
    Hint("Copy the rates a year from the page of the bank. A term without a rate is left out.")
    OutlinedTextField(
        value = bank,
        onValueChange = { bank = it.take(GicInput.MAX_ISSUER) },
        label = { Text("Bank") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    DateField("On", day, { day = it }, Modifier.fillMaxWidth())
    GOAL_TERMS.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pair.forEach { term ->
                NumberField(goalTermLabel(term), typed[term].orEmpty(), { typed[term] = it }, Modifier.weight(1f), suffix = "%")
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    Problem(error)
    Button(
        enabled = !saving,
        onClick = {
            val rates = termRates(typed)
            error = when {
                bank.isBlank() -> "Enter the bank."
                day > model.today() -> "The day must not be after today."
                rates == null -> "A rate is from 0 to ${GicInput.MAX_RATE.toInt()}."
                rates.isEmpty() -> "Enter at least one rate."
                else -> null
            }
            if (error != null) return@Button
            saving = true
            scope.launch {
                error = model.saveRates(SavingsRatesInput(bank.trim(), day.toString(), rates!!))
                saving = false
                if (error == null) typed.clear()
            }
        },
    ) { Text(if (saving) "Saving…" else "Save rates") }
}

/** The tax rate, the earlier FHSA deposits, and the limits by year. */
@Composable
internal fun SavingsSettingsSheet(model: GoalsViewModel, canWrite: Boolean, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { model.loadSettings() }
    val state by model.settings.collectAsState()
    Sheet("Tax and limits", onDismiss) {
        when (val settings = state) {
            LoadState.Loading -> Skeleton(lines = 4)
            is LoadState.Failed -> ErrorState(settings.message, model::loadSettings)
            is LoadState.Loaded -> {
                ProfileForm(model, settings.value, canWrite)
                HorizontalDivider()
                LimitsForm(model, settings.value, canWrite)
            }
        }
    }
}

@Composable
private fun ProfileForm(model: GoalsViewModel, settings: SavingsSettings, canWrite: Boolean) {
    val scope = rememberCoroutineScope()
    val profile = settings.profile
    if (!canWrite) {
        Text("Marginal tax rate: ${profile.marginalTaxRate?.let(::formatRate) ?: "not entered"}")
        Text("FHSA deposits before ${profile.year}: ${profile.fhsaDeposits?.let(Money::format) ?: "not entered"}")
        return
    }
    var tax by remember { mutableStateOf(profile.marginalTaxRate?.let(::rateText).orEmpty()) }
    var deposits by remember { mutableStateOf(profile.fhsaDeposits?.let(Money::plain).orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    NumberField(
        "Marginal tax rate", tax, { tax = it }, suffix = "%",
        hint = "The tax on the last dollar that you earn. Without it, a plan has no total after tax.",
    )
    NumberField(
        "FHSA deposits before ${profile.year}", deposits, { deposits = it }, prefix = "$",
        hint = "All of them, in all years. Enter 0 if there are none. The room of this year is on the account.",
    )
    Problem(error)
    Button(onClick = {
        val rate = parseRate(tax)
        // 0 is an answer here: parseAmount takes it as the other forms do not.
        val amount = if (deposits.trim().toDoubleOrNull() == 0.0) 0.0 else parseAmount(deposits)
        error = when {
            tax.isNotBlank() && (rate == null || rate > 60) -> "The tax rate is from 0 to 60."
            deposits.isNotBlank() && (amount == null || amount > 40_000) -> "The FHSA deposits are from 0 to 40,000 dollars."
            else -> null
        }
        if (error == null) scope.launch { error = model.saveProfile(SavingsProfileInput(rate, amount)) }
    }) { Text("Save") }
}

@Composable
private fun LimitsForm(model: GoalsViewModel, settings: SavingsSettings, canWrite: Boolean) {
    val scope = rememberCoroutineScope()
    Text("Limits by year", style = MaterialTheme.typography.titleMedium)
    settings.limits.forEach {
        Text(
            "${it.year}${if (it.assumed) " (assumed)" else ""}: FHSA ${Money.format(it.fhsa)}, TFSA ${Money.format(it.tfsa)}, " +
                "insurance ${Money.format(it.depositInsurance)}",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    val next = settings.limits.firstOrNull { it.assumed } ?: settings.limits.lastOrNull()
    if (!canWrite || next == null) return
    Hint("The government says the limits of a year some weeks before it. Enter them then.")
    var year by remember { mutableStateOf(next.year.toString()) }
    var fhsa by remember { mutableStateOf(Money.plain(next.fhsa)) }
    var tfsa by remember { mutableStateOf(Money.plain(next.tfsa)) }
    var insurance by remember { mutableStateOf(Money.plain(next.depositInsurance)) }
    var error by remember { mutableStateOf<String?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberField("Year", year, { year = it.trim() }, Modifier.weight(1f))
        NumberField("Insurance", insurance, { insurance = it }, Modifier.weight(1f), prefix = "$")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberField("FHSA", fhsa, { fhsa = it }, Modifier.weight(1f), prefix = "$")
        NumberField("TFSA", tfsa, { tfsa = it }, Modifier.weight(1f), prefix = "$")
    }
    Problem(error)
    Button(onClick = {
        val amounts = listOf(fhsa, tfsa, insurance)
        error = amounts.firstNotNullOfOrNull(::amountError) ?: "Enter the year.".takeIf { year.toIntOrNull() == null }
        if (error == null) {
            val (f, t, i) = amounts.map { parseAmount(it)!! }
            scope.launch { error = model.saveLimits(year.toInt(), SavingsLimitsInput(f, t, i)) }
        }
    }) { Text("Save the year") }
}

/** The change of a version against the one before it ("+$1,064.31"), after tax when both have it. */
internal fun changeOf(version: GoalVersion, before: GoalVersion?): String {
    if (before == null) return "The first plan"
    val (now, then) = if (version.totalAfterTax != null && before.totalAfterTax != null) version.totalAfterTax to before.totalAfterTax
    else version.totalBeforeTax to before.totalBeforeTax
    if (now == null || then == null) return ""
    return (if (now >= then) "+" else "") + Money.format(now - then)
}

/** The kept plans of a goal, newest first. */
@Composable
internal fun VersionsSheet(model: GoalsViewModel, goal: Goal, onDismiss: () -> Unit) {
    LaunchedEffect(goal.id) { model.loadVersions(goal) }
    val state by model.versions.collectAsState()
    Sheet("Versions of the plan", onDismiss) {
        when (val versions = state) {
            LoadState.Loading -> Skeleton(lines = 4)
            is LoadState.Failed -> ErrorState(versions.message, { model.loadVersions(goal) })
            is LoadState.Loaded -> {
                Hint(
                    if (versions.value.isEmpty()) "No version yet. Hestia keeps one when the plan is complete."
                    else "Hestia keeps the plan after each change that gives another result.",
                )
                versions.value.forEachIndexed { i, version ->
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(formatDay(version.createdAt.take(10)))
                            Hint("${Money.format(version.monthlyDeposit)} a month to ${formatDay(version.purchaseDate)}")
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text((version.totalAfterTax ?: version.totalBeforeTax)?.let(Money::format) ?: "–")
                            Hint(changeOf(version, versions.value.getOrNull(i + 1)))
                        }
                    }
                }
            }
        }
    }
}

/** The GICs without a goal that can count for this one. */
@Composable
internal fun LinkGicSheet(model: GoalsViewModel, goal: Goal, onDismiss: () -> Unit) {
    val state by model.state.collectAsState()
    Sheet("Add a GIC that you have", onDismiss) {
        Hint("The plan then uses the GIC in place of the oldest deposits up to its start.")
        (state as? LoadState.Loaded)?.value?.free.orEmpty().forEach { gic ->
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${gic.issuer} · ${formatRate(gic.rate)} · ${gic.accountName}")
                    Hint("${Money.format(gic.principal)}, ${formatDay(gic.startDate)} to ${formatDay(gic.maturityDate)}")
                }
                TextButton(onClick = {
                    model.setGoal(gic.id, goal)
                    onDismiss()
                }) { Text("Add") }
            }
        }
    }
}
