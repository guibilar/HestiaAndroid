package com.guibilar.financeinsights.ui.investments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.guibilar.financeinsights.core.logic.Money
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.model.Gic
import com.guibilar.financeinsights.core.model.GicInsuranceReport
import com.guibilar.financeinsights.core.model.GicKind
import com.guibilar.financeinsights.core.model.GicLadderReport
import com.guibilar.financeinsights.core.model.GicStatus
import com.guibilar.financeinsights.core.model.RegisteredPlan
import com.guibilar.financeinsights.core.model.cashOutDays
import com.guibilar.financeinsights.core.model.formatRate
import com.guibilar.financeinsights.core.model.formatTimeLeft
import com.guibilar.financeinsights.core.model.taxYears
import com.guibilar.financeinsights.core.model.where
import com.guibilar.financeinsights.ui.LocalFinanceCanWrite
import com.guibilar.financeinsights.ui.common.DateField
import com.guibilar.financeinsights.ui.common.EmptyState
import com.guibilar.financeinsights.ui.common.ErrorState
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.PillBar
import com.guibilar.financeinsights.ui.common.SectionCard
import com.guibilar.financeinsights.ui.common.Skeleton
import com.guibilar.financeinsights.ui.common.StatTile
import com.guibilar.financeinsights.ui.settings.ConfirmDelete
import com.guibilar.financeinsights.ui.settings.SettingsScaffold
import com.guibilar.financeinsights.ui.theme.LocalChartColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** "EQ TFSA · Compounded yearly · Jan 1, 2026 to Jan 1, 2029 · Cashable · Cash account: Chequing". */
internal fun describe(gic: Gic): String = buildList {
    add(gic.accountName)
    add(gic.interest.label)
    add("${formatDay(gic.startDate)} to ${formatDay(gic.maturityDate)}")
    when {
        gic.cashedOn != null -> add("Cashed on ${formatDay(gic.cashedOn!!)}")
        gic.cashable -> add("Cashable")
    }
    gic.cashAccountName?.let { add("Cash account: $it") }
}.joinToString(" · ")

/** Under the value: what the GIC returns, and when. */
internal fun outcome(gic: Gic): String =
    if (gic.status == GicStatus.Matured) "Paid ${Money.format(gic.totalInterest)} of interest"
    else "${Money.format(gic.maturityValue)} in ${formatTimeLeft(gic.daysToMaturity)}"

/** The status badge of a GIC that does not run now, or null. */
internal fun statusBadge(gic: Gic): String? = when {
    gic.status == GicStatus.Active -> null
    gic.cashedOn != null -> "Cashed early"
    gic.status == GicStatus.Matured -> "Matured"
    else -> "Not started"
}

/**
 * The GICs (and term deposits and bonds): what they are worth today and at maturity, the ladder that they make, what
 * comes back each year, the coming payments, the interest of a tax year, the returns after inflation, and each GIC with
 * its terms. A ladder can be tried before buying. A read-only user sees all of
 * it without the buttons that change something.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvestmentsScreen(model: InvestmentsViewModel, contentPadding: PaddingValues, onBack: () -> Unit) {
    val state by model.state.collectAsState()
    val refreshing by model.refreshing.collectAsState()
    val canWrite = LocalFinanceCanWrite.current
    // The GIC in the form, or a new one (adding); a renewal, a cash out and a delete have their own dialogs.
    var editing by remember { mutableStateOf<Gic?>(null) }
    var adding by remember { mutableStateOf(false) }
    var renewing by remember { mutableStateOf<Gic?>(null) }
    var cashingOut by remember { mutableStateOf<Gic?>(null) }
    var deleting by remember { mutableStateOf<Gic?>(null) }
    var planning by remember { mutableStateOf(false) }
    var openReport by rememberSaveable { mutableStateOf<GicReport?>(null) }
    LifecycleResumeEffect(model) {
        model.resumed()
        onPauseOrDispose {}
    }
    SettingsScaffold("Investments", onBack, contentPadding, model.messages) {
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = model::refresh, modifier = Modifier.fillMaxSize()) {
            when (val current = state) {
                LoadState.Loading -> Box(Modifier.padding(16.dp)) { Skeleton(lines = 6, lineHeight = 28.dp) }
                is LoadState.Failed -> ErrorState(current.message, model::reload)
                is LoadState.Loaded -> {
                    val data = current.value
                    val actions = if (canWrite) {
                        GicActions(
                            edit = { editing = it },
                            delete = { deleting = it },
                            renew = { renewing = it },
                            cashOut = { cashingOut = it },
                            undoCashOut = model::undoCashOut,
                        )
                    } else null
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { Header(canWrite, plan = { planning = true }, add = { adding = true }) }
                        val gics = data.ordered
                        if (gics.isEmpty()) {
                            item {
                                EmptyState(
                                    "No GICs yet. Add each GIC with its rate and its dates. The page then shows its value on each day, " +
                                        "and the ladder that your GICs make. To compare rates first, plan a ladder.",
                                )
                            }
                        } else {
                            data.insurance?.takeIf { it.over.isNotEmpty() }?.let { insurance -> item { InsuranceWarning(insurance) } }
                            val report = data.ladder
                            if (report.count > 0) {
                                item { Tiles(report) }
                                item { Ladder(report) }
                            }
                            item { Text("Your GICs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
                            items(gics, key = { it.id }) { gic ->
                                GicRow(gic, data.renewalOf(gic), actions, model.today())
                            }
                            item {
                                Text(
                                    "The values follow the rate and the dates of each GIC. An issuer can count days in another way, " +
                                        "so a value can differ from its statement by some cents. A GIC counts in Net worth from its " +
                                        "start to the day before its maturity.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            // Below the GICs, closed until one is picked: on a phone, the list with its buttons stays near.
                            val reports = GicReport.entries.filter {
                                when (it) {
                                    GicReport.Years -> report.count > 0 && report.years.size > 1
                                    GicReport.Payments -> data.payments.isNotEmpty()
                                    else -> true
                                }
                            }
                            item { ReportPicker(reports, openReport) { openReport = if (openReport == it) null else it } }
                            openReport?.takeIf { it in reports }?.let { picked ->
                                item(key = picked) {
                                    when (picked) {
                                        GicReport.Years -> Years(report)
                                        GicReport.Payments -> ComingPayments(data.payments)
                                        GicReport.Tax -> {
                                            val year by model.taxYear.collectAsState()
                                            val tax by model.tax.collectAsState()
                                            TaxInterest(tax, year, taxYears(data.gics, model.today().year), model::setTaxYear, model::retryTax)
                                        }
                                        GicReport.Returns -> {
                                            val returns by model.returns.collectAsState()
                                            Returns(returns, model::retryReturns)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (adding || editing != null) {
        GicSheet(model, editing, renews = null) {
            adding = false
            editing = null
        }
    }
    renewing?.let { old -> GicSheet(model, gic = null, renews = old) { renewing = null } }
    cashingOut?.let { gic -> CashOutDialog(model, gic) { cashingOut = null } }
    if (planning) LadderPlannerSheet(model) { planning = false }
    deleting?.let { gic ->
        ConfirmDelete(
            "Delete the GIC of ${gic.issuer}?",
            gic.cashAccountName?.let { "Its transactions in $it go too, and the statement lines that they replaced come back." }
                ?: "Only this record goes. Your accounts and transactions do not change.",
            onConfirm = { model.delete(gic) },
            onDismiss = { deleting = null },
        )
    }
}

/** The reports below the GICs; one is open at a time, as on the web. */
private enum class GicReport(val label: String) {
    Years("What comes back each year"),
    Payments("Coming payments"),
    Tax("Interest for your tax return"),
    Returns("Return after inflation"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportPicker(reports: List<GicReport>, open: GicReport?, pick: (GicReport) -> Unit) {
    Column {
        Text("Reports", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            reports.forEach { report -> FilterChip(report == open, onClick = { pick(report) }, label = { Text(report.label) }) }
        }
    }
}

/** What a row's buttons do; null for a read-only user. */
private class GicActions(
    val edit: (Gic) -> Unit,
    val delete: (Gic) -> Unit,
    val renew: (Gic) -> Unit,
    val cashOut: (Gic) -> Unit,
    val undoCashOut: (Gic) -> Unit,
)

@Composable
private fun Header(canWrite: Boolean, plan: () -> Unit, add: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Your GICs: what they are worth, and when each one comes back.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = plan) { Text("Plan a ladder") }
            if (canWrite) Button(onClick = add) { Text("New GIC") }
        }
    }
}

/** A warning for each issuer and plan whose GICs pay more at maturity than the CDIC limit. */
@Composable
private fun InsuranceWarning(report: GicInsuranceReport) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Over the CDIC limit", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                report.over.forEach { group ->
                    Text(
                        "${group.issuer} ${group.plan.where}: ${Money.format(group.maturityValue)} at maturity, " +
                            "${Money.format(group.overLimit)} above the limit",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                Text(
                    "The CDIC insures ${Money.format(report.limit)} for each person, at each member institution, in each category " +
                        "(a TFSA, an RRSP, an FHSA, and deposits outside a plan are separate). Other deposits at the same bank count " +
                        "too. A credit union has provincial insurance with other rules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun Tiles(report: GicLadderReport) {
    val colors = LocalChartColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            StatTile("Worth today", Money.format(report.totalValue), Icons.Outlined.Payments, tile, hint = "${Money.format(report.totalPrincipal)} invested")
            StatTile(
                "At maturity",
                Money.format(report.totalMaturityValue),
                Icons.AutoMirrored.Outlined.TrendingUp,
                tile,
                hint = "${Money.format(report.totalInterest)} of interest in total",
                hintColor = colors.positive,
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            StatTile(
                "Average rate",
                formatRate(report.averageRate ?: 0.0),
                Icons.Outlined.Percent,
                tile,
                hint = "${formatTimeLeft(report.averageDaysToMaturity ?: 0)} to maturity on average",
            )
            val next = report.nextMaturity
            if (next != null) {
                StatTile(
                    "Next maturity",
                    formatDay(next.maturityDate),
                    Icons.Outlined.CalendarMonth,
                    tile,
                    hint = "${next.issuer} · ${Money.format(next.maturityValue)}",
                )
            } else {
                Spacer(tile)
            }
        }
    }
}

/** One bar per GIC, from its start to its maturity, on one time line with today marked. */
@Composable
private fun Ladder(report: GicLadderReport) {
    val colors = LocalChartColors.current
    val today = LocalDate.parse(report.asOf)
    val first = report.rungs.minOf { LocalDate.parse(it.startDate) }.let { if (it < today) it else today }
    val last = report.rungs.maxOf { LocalDate.parse(it.maturityDate) }
    val span = ChronoUnit.DAYS.between(first, last).coerceAtLeast(1).toFloat()
    fun at(day: LocalDate) = (ChronoUnit.DAYS.between(first, day) / span).coerceIn(0f, 1f)
    SectionCard("The ladder", subtitle = "${formatDay(first)} to ${formatDay(last)}; the line is today") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            report.rungs.forEach { gic ->
                val start = at(LocalDate.parse(gic.startDate))
                val end = at(LocalDate.parse(gic.maturityDate))
                Column(
                    Modifier.semantics(mergeDescendants = true) {
                        contentDescription = "${gic.issuer}, ${formatRate(gic.rate)}, ${formatDay(gic.startDate)} to " +
                            "${formatDay(gic.maturityDate)}, ${Money.format(gic.maturityValue)} at maturity"
                    },
                ) {
                    Row {
                        Text(
                            "${gic.issuer} · ${formatRate(gic.rate)}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(formatDay(gic.maturityDate), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    BoxWithConstraints(Modifier.fillMaxWidth().height(12.dp).padding(top = 2.dp)) {
                        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(50)).background(colors.grid))
                        Box(
                            Modifier.offset(x = maxWidth * start)
                                .width(maxWidth * (end - start).coerceAtLeast(0.01f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(50))
                                .background(if (gic.kind == GicKind.Bond) colors.orange else colors.blue),
                        )
                        Box(Modifier.offset(x = maxWidth * at(today)).width(2.dp).fillMaxHeight().background(colors.text))
                    }
                }
            }
        }
    }
}

/** What comes back in each year: the principal and the interest that the GICs pay at maturity. */
@Composable
private fun Years(report: GicLadderReport) {
    val colors = LocalChartColors.current
    val most = report.years.maxOf { it.maturityValue }.coerceAtLeast(1.0)
    val gaps = report.years.filter { it.count == 0 }.map { it.year }
    SectionCard("What comes back each year") {
        Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            report.years.forEach { year ->
                Column(
                    Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {
                        contentDescription = "${year.year}: ${year.count} maturing, ${Money.format(year.maturityValue)}"
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                        if (year.count > 0) {
                            // The amount sits on its bar; the bar takes the height that the label leaves.
                            val bar = (maxHeight - 18.dp) * (year.maturityValue / most).toFloat().coerceIn(0.02f, 1f)
                            Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(Money.compact(year.maturityValue), style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1)
                                Box(
                                    Modifier.fillMaxWidth(0.7f)
                                        .height(bar)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(colors.blue),
                                )
                            }
                        }
                    }
                    Text("${year.year}", style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1)
                }
            }
        }
        if (gaps.isNotEmpty()) {
            Text(
                "Nothing matures in ${gaps.joinToString(", ")}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GicRow(gic: Gic, renewal: Gic?, actions: GicActions?, today: LocalDate) {
    val colors = LocalChartColors.current
    val matured = gic.status == GicStatus.Matured
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${gic.issuer} · ${formatRate(gic.rate)}",
                        fontWeight = FontWeight.SemiBold,
                        color = if (matured) colors.muted else MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (gic.kind != GicKind.Gic) Badge(gic.kind.label, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        if (gic.plan != RegisteredPlan.None) Badge(gic.plan.label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        if (gic.renewedFromId != null) Badge("Renewal", colors.grid, colors.muted)
                        statusBadge(gic)?.let { Badge(it, colors.grid, colors.muted) }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Money.format(gic.value), fontWeight = FontWeight.SemiBold)
                    Text(outcome(gic), style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
            }
            Text(describe(gic), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            gic.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            renewal?.let {
                Text(
                    "Renewed: ${it.issuer} at ${formatRate(it.rate)} from ${formatDay(it.startDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
            if (gic.status == GicStatus.Active) {
                PillBar(gic.elapsed, colors.blue, Modifier.padding(vertical = 4.dp))
            }
            if (actions != null) {
                HorizontalDivider(Modifier.padding(top = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (canRenew(gic)) TextButton(onClick = { actions.renew(gic) }) { Text("Renew") }
                    if (canCashOut(gic, today)) TextButton(onClick = { actions.cashOut(gic) }) { Text("Cash out") }
                    if (gic.cashedOn != null) TextButton(onClick = { actions.undoCashOut(gic) }) { Text("Undo cash out") }
                    TextButton(onClick = { actions.edit(gic) }) { Text("Edit") }
                    TextButton(onClick = { actions.delete(gic) }) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
internal fun Badge(text: String, background: Color, foreground: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = foreground,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** The day that a cashable GIC was cashed: from the day after its start to today, and before its maturity. */
@Composable
private fun CashOutDialog(model: InvestmentsViewModel, gic: Gic, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val days = cashOutDays(gic, model.today()) ?: return
    var day by remember { mutableStateOf(days.endInclusive) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val problem = when {
        day < days.start -> "The day must be after the start (${formatDay(gic.startDate)})."
        day > days.endInclusive ->
            if (days.endInclusive < model.today()) "The day must be before the maturity (${formatDay(gic.maturityDate)})."
            else "The day must not be after today."
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cash out the GIC of ${gic.issuer}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Its term ends on the day that it was cashed. The value, the interest and the transactions follow that day.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                DateField("Cashed on", day, onChange = { day = it }, isError = problem != null, modifier = Modifier.fillMaxWidth())
                (problem ?: error)?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && problem == null,
                onClick = {
                    saving = true
                    scope.launch {
                        error = model.cashOut(gic, day)
                        saving = false
                        if (error == null) onDismiss()
                    }
                },
            ) { Text("Cash out") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
