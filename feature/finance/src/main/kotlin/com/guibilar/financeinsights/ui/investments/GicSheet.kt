package com.guibilar.financeinsights.ui.investments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.guibilar.financeinsights.core.logic.Money
import com.guibilar.financeinsights.core.logic.amountError
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.logic.parseAmount
import com.guibilar.financeinsights.core.model.Account
import com.guibilar.financeinsights.core.model.Gic
import com.guibilar.financeinsights.core.model.GicInput
import com.guibilar.financeinsights.core.model.GicInterest
import com.guibilar.financeinsights.core.model.GicKind
import com.guibilar.financeinsights.core.model.RegisteredPlan
import com.guibilar.financeinsights.core.model.wholeYears
import com.guibilar.financeinsights.ui.common.DateField
import com.guibilar.financeinsights.ui.common.DropdownPicker
import com.guibilar.financeinsights.ui.common.ErrorState
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.Skeleton
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The terms that the form offers as a tap: a start date plus this many years. */
internal val TERM_CHOICES = listOf(1, 2, 3, 4, 5)

/** What the GIC form holds, as typed. */
internal data class GicDraft(
    val kind: GicKind = GicKind.Gic,
    val issuer: String = "",
    val accountId: String? = null,
    val principal: String = "",
    val rate: String = "",
    val start: LocalDate? = null,
    val maturity: LocalDate? = null,
    val interest: GicInterest = GicInterest.CompoundAnnually,
    val cashAccountId: String? = null,
    val cashable: Boolean = false,
    val note: String = "",
)

/** A rate as typed, in percent ("4.25", "4,25", "4.25%"): null when it is not a number. */
internal fun parseRate(text: String): Double? =
    text.trim().removeSuffix("%").trim().replace(',', '.').takeIf { it.matches(Regex("""\d+(\.\d*)?|\.\d+""")) }?.toDoubleOrNull()

/**
 * What is wrong with each field, by field ("issuer", "account", "principal", "rate", "start", "maturity", "cash"). [free]
 * is the first day that a renewal can start; null for a GIC that renews none.
 */
internal fun gicDraftErrors(draft: GicDraft, free: LocalDate? = null): Map<String, String> = buildMap {
    if (draft.issuer.isBlank()) put("issuer", "Say who issued it.")
    if (draft.accountId == null) put("account", "Choose the account that holds it.")
    val principalError = amountError(draft.principal)
        ?: "The principal is too large.".takeIf { parseAmount(draft.principal)!! > GicInput.MAX_PRINCIPAL }
    principalError?.let { put("principal", it) }
    val rate = parseRate(draft.rate)
    when {
        draft.rate.isBlank() -> put("rate", "Enter the rate a year, like 4.25.")
        rate == null -> put("rate", "Enter a number, like 4.25.")
        rate < 0 || rate > GicInput.MAX_RATE -> put("rate", "The rate is from 0 to ${GicInput.MAX_RATE.toInt()}.")
        java.math.BigDecimal.valueOf(rate).stripTrailingZeros().scale() > 3 -> put("rate", "At most 3 decimal places.")
    }
    val start = draft.start
    val maturity = draft.maturity
    when {
        start == null -> put("start", "Choose the start date.")
        free != null && start < free -> put("start", "A renewal starts on ${formatDay(free)} or later.")
    }
    when {
        maturity == null -> put("maturity", "Choose a maturity date, or a term.")
        start != null && maturity <= start -> put("maturity", "The maturity date must be after the start date.")
        start != null && maturity > start.plusYears(GicInput.MAX_TERM_YEARS.toLong()) ->
            put("maturity", "The term can be at most ${GicInput.MAX_TERM_YEARS} years.")
    }
    if (draft.cashAccountId != null && draft.cashAccountId == draft.accountId) {
        put("cash", "Choose another account than the one that holds the GIC.")
    }
}

/** The draft as the API takes it; call it only when [gicDraftErrors] is empty. */
internal fun GicDraft.toInput() = GicInput(
    accountId = accountId!!,
    issuer = issuer.trim(),
    principal = parseAmount(principal)!!,
    rate = parseRate(rate)!!,
    startDate = start!!.toString(),
    maturityDate = maturity!!.toString(),
    interest = interest,
    cashable = cashable,
    kind = kind,
    note = note.trim().ifEmpty { null },
    cashAccountId = cashAccountId,
)

/** The form for [gic], or for a GIC that renews [renews], or for a new GIC. */
internal fun startDraft(gic: Gic?, renews: Gic?, holding: List<Account>, cash: List<Account>): GicDraft {
    fun cashChoice(of: Gic) = of.cashAccountId?.takeIf { id -> cash.any { it.id == id } }
    return when {
        gic != null -> GicDraft(
            kind = gic.kind, issuer = gic.issuer, accountId = gic.accountId, principal = Money.plain(gic.principal),
            rate = rateText(gic.rate), start = LocalDate.parse(gic.startDate), maturity = LocalDate.parse(gic.maturityDate),
            interest = gic.interest, cashAccountId = cashChoice(gic), cashable = gic.cashable, note = gic.note.orEmpty(),
        )
        renews != null -> {
            // The money of the old GIC, from the day that it is free. The rate is new: it stays empty.
            val free = LocalDate.parse(renews.cashedOn ?: renews.maturityDate)
            val years = wholeYears(LocalDate.parse(renews.startDate), LocalDate.parse(renews.maturityDate))
            GicDraft(
                kind = renews.kind, issuer = renews.issuer,
                // An account that was deleted or changed its type is not a choice.
                accountId = renews.accountId.takeIf { id -> holding.any { it.id == id } },
                principal = Money.plain(renews.maturityValue), start = free, maturity = years?.let { free.plusYears(it.toLong()) },
                interest = renews.interest, cashAccountId = cashChoice(renews), cashable = renews.cashable,
            )
        }
        else -> GicDraft(accountId = holding.singleOrNull()?.id)
    }
}

internal fun rateText(rate: Double) = java.math.BigDecimal.valueOf(rate).stripTrailingZeros().toPlainString()

/** "Savings (TFSA)": an account and its plan. */
private fun accountLabel(account: Account) = if (account.plan == RegisteredPlan.None) account.name else "${account.name} (${account.plan.label})"

/**
 * Adds a GIC, edits [gic], or renews [renews]: a new GIC that starts with the money and the terms of the old one, on the
 * day that its money is free.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun GicSheet(model: InvestmentsViewModel, gic: Gic?, renews: Gic?, onDismiss: () -> Unit) {
    val accounts by model.accounts.collectAsState()
    GicSheet(
        accounts, model::loadAccounts, gic, renews,
        submit = { input -> if (renews != null) model.renew(renews, input) else model.save(gic, input) },
        onDismiss = onDismiss,
    )
}

/**
 * The form of a GIC for any screen: [submit] stores it and gives null, or why not. [prefill] has the first values of a
 * new GIC, for example from the plan of a goal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GicSheet(
    accounts: LoadState<List<Account>>,
    loadAccounts: () -> Unit,
    gic: Gic?,
    renews: Gic?,
    submit: suspend (GicInput) -> String?,
    prefill: GicDraft? = null,
    onDismiss: () -> Unit,
) {
    LaunchedEffect(Unit) { loadAccounts() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                when {
                    gic != null -> "Edit GIC"
                    renews != null -> "Renew the GIC of ${renews.issuer}"
                    else -> "New GIC"
                },
                style = MaterialTheme.typography.titleLarge,
            )
            when (accounts) {
                LoadState.Loading -> Skeleton(lines = 4, lineHeight = 28.dp)
                is LoadState.Failed -> ErrorState(accounts.message, loadAccounts)
                is LoadState.Loaded -> GicForm(submit, gic, renews, prefill, accounts.value, onDismiss)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GicForm(
    submit: suspend (GicInput) -> String?,
    gic: Gic?,
    renews: Gic?,
    prefill: GicDraft?,
    accounts: List<Account>,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val holding = remember(accounts) { InvestmentsViewModel.holding(accounts) }
    val cash = remember(accounts) { InvestmentsViewModel.cash(accounts) }
    var draft by rememberSaveable(stateSaver = draftSaver) {
        mutableStateOf(prefill ?: startDraft(gic, renews, holding, cash))
    }
    var tried by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val free = renews?.let { LocalDate.parse(it.cashedOn ?: it.maturityDate) }
    val errors = gicDraftErrors(draft, free)
    fun shown(field: String) = errors[field]?.takeIf { tried }
    val term = draft.start?.let { start -> draft.maturity?.let { maturity -> TERM_CHOICES.firstOrNull { start.plusYears(it.toLong()) == maturity } } }

    if (renews != null) {
        Text(
            "${renews.issuer} pays ${Money.format(renews.maturityValue)} on ${formatDay(renews.cashedOn ?: renews.maturityDate)}. " +
                "Say where that money goes. Change the principal if you add money or take some out.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    DropdownPicker(
        label = "Kind",
        options = GicKind.entries,
        selected = draft.kind,
        text = { it?.label ?: "" },
        onPick = { draft = draft.copy(kind = it) },
        supportingText = "A term deposit or a bond has a fixed rate to a maturity date too. CDIC does not insure bonds.",
    )
    OutlinedTextField(
        value = draft.issuer,
        onValueChange = { draft = draft.copy(issuer = it.take(GicInput.MAX_ISSUER)) },
        label = { Text("Issuer") },
        placeholder = { Text("EQ Bank") },
        singleLine = true,
        isError = shown("issuer") != null,
        supportingText = shown("issuer")?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth(),
    )
    DropdownPicker(
        label = "Held in",
        options = holding,
        selected = holding.firstOrNull { it.id == draft.accountId },
        text = { it?.let(::accountLabel) ?: "" },
        onPick = { draft = draft.copy(accountId = it.id) },
        isError = shown("account") != null,
        supportingText = shown("account")
            ?: if (holding.isEmpty()) "Add a savings or investment account on Accounts first."
            else "A savings or investment account. A TFSA, RRSP or FHSA account makes it a registered GIC.",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = draft.principal,
            onValueChange = { draft = draft.copy(principal = it) },
            label = { Text("Principal") },
            prefix = { Text("$") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = shown("principal") != null,
            supportingText = shown("principal")?.let { { Text(it) } },
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = draft.rate,
            onValueChange = { draft = draft.copy(rate = it) },
            label = { Text("Rate a year") },
            suffix = { Text("%") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = shown("rate") != null,
            supportingText = shown("rate")?.let { { Text(it) } },
            modifier = Modifier.weight(1f),
        )
    }
    DateField(
        "Starts",
        draft.start,
        onChange = { start ->
            // A term that was chosen stays the term: a new start date moves the maturity with it.
            draft = draft.copy(start = start, maturity = term?.let { start.plusYears(it.toLong()) } ?: draft.maturity)
        },
        isError = shown("start") != null,
        modifier = Modifier.fillMaxWidth(),
    )
    shown("start")?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    DateField(
        "Matures",
        draft.maturity,
        onChange = { draft = draft.copy(maturity = it) },
        isError = shown("maturity") != null,
        modifier = Modifier.fillMaxWidth(),
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TERM_CHOICES.forEach { years ->
            FilterChip(
                selected = term == years,
                enabled = draft.start != null,
                onClick = { draft.start?.let { draft = draft.copy(maturity = it.plusYears(years.toLong())) } },
                label = { Text(if (years == 1) "1 year" else "$years years") },
            )
        }
    }
    shown("maturity")?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    DropdownPicker(
        label = "Interest",
        options = GicInterest.choices,
        selected = draft.interest,
        text = { it?.label ?: "" },
        onPick = { draft = draft.copy(interest = it) },
    )
    val cashOptions: List<Account?> = listOf(null) + cash
    DropdownPicker(
        label = "Paid from and back to",
        options = cashOptions,
        selected = cash.firstOrNull { it.id == draft.cashAccountId },
        text = { it?.name ?: "No account" },
        onPick = { draft = draft.copy(cashAccountId = it?.id) },
        isError = shown("cash") != null,
        supportingText = shown("cash")
            ?: "Money adds the purchase, the interest and the maturity to this chequing or savings account. " +
            "A statement line for the same amount within 5 days does not count twice.",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = draft.cashable,
            // A cashed GIC stays cashable (the API refuses the change).
            enabled = gic?.cashedOn == null,
            onCheckedChange = { draft = draft.copy(cashable = it) },
        )
        Text("It can be cashed before maturity", style = MaterialTheme.typography.bodyMedium)
    }
    gic?.cashedOn?.let {
        Text(
            "It was cashed on ${formatDay(it)}. Undo the cash out to change this.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    OutlinedTextField(
        value = draft.note,
        onValueChange = { draft = draft.copy(note = it.take(GicInput.MAX_NOTE)) },
        label = { Text("Note") },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        TextButton(onClick = onDismiss) { Text("Cancel") }
        Button(
            enabled = !saving,
            onClick = {
                tried = true
                if (errors.isNotEmpty()) return@Button
                saving = true
                error = null
                scope.launch {
                    val input = draft.toInput()
                    error = submit(input)
                    saving = false
                    if (error == null) onDismiss()
                }
            },
        ) { Text(if (saving) "Saving…" else if (gic != null) "Save" else if (renews != null) "Renew" else "Add GIC") }
    }
}

/** Keeps the draft across a rotation: each field as text. */
private val draftSaver = androidx.compose.runtime.saveable.listSaver<GicDraft, String>(
    save = {
        listOf(
            it.kind.name, it.issuer, it.accountId.orEmpty(), it.principal, it.rate, it.start?.toString().orEmpty(),
            it.maturity?.toString().orEmpty(), it.interest.name, it.cashAccountId.orEmpty(), it.cashable.toString(), it.note,
        )
    },
    restore = {
        GicDraft(
            kind = GicKind.valueOf(it[0]), issuer = it[1], accountId = it[2].ifEmpty { null }, principal = it[3], rate = it[4],
            start = it[5].ifEmpty { null }?.let(LocalDate::parse), maturity = it[6].ifEmpty { null }?.let(LocalDate::parse),
            interest = GicInterest.valueOf(it[7]), cashAccountId = it[8].ifEmpty { null }, cashable = it[9].toBoolean(), note = it[10],
        )
    },
)
