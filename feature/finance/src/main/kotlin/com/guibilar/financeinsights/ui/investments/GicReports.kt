package com.guibilar.financeinsights.ui.investments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.guibilar.financeinsights.core.logic.Money
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.model.GicEvent
import com.guibilar.financeinsights.core.model.GicEventKind
import com.guibilar.financeinsights.core.model.GicReturnsReport
import com.guibilar.financeinsights.core.model.GicStatus
import com.guibilar.financeinsights.core.model.GicTaxReport
import com.guibilar.financeinsights.core.model.formatReturn
import com.guibilar.financeinsights.ui.common.DropdownPicker
import com.guibilar.financeinsights.ui.common.ErrorState
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.SectionCard
import com.guibilar.financeinsights.ui.common.Skeleton
import com.guibilar.financeinsights.ui.theme.LocalChartColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** How many payments show before "Show all", as on the web. */
private const val PAYMENTS_SHOWN = 5

/** What the issuers pay in the next twelve months: each interest payment and each maturity. */
@Composable
internal fun ComingPayments(payments: List<GicEvent>) {
    val colors = LocalChartColors.current
    var all by rememberSaveable { mutableStateOf(false) }
    SectionCard("Coming payments", subtitle = "${Money.format(payments.sumOf { it.amount })} comes back in the next twelve months") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            (if (all) payments else payments.take(PAYMENTS_SHOWN)).forEach { payment ->
                val matures = payment.kind == GicEventKind.Maturity
                Row(
                    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(if (matures) Icons.Outlined.AccountBalance else Icons.Outlined.Payments, null, Modifier.size(20.dp), tint = colors.muted)
                    Column(Modifier.weight(1f)) {
                        Text(payment.issuer, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${if (matures) "Matures" else "Interest"} · ${formatDay(payment.date)} · ${payment.accountName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                    Text(Money.format(payment.amount), fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (payments.size > PAYMENTS_SHOWN) {
            TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "Show all ${payments.size}") }
        }
    }
}

/** The GIC interest that is income of a calendar year. Interest in a TFSA, RRSP or FHSA shows apart: it is not taxed. */
@Composable
internal fun TaxInterest(tax: LoadState<GicTaxReport>, year: Int, years: List<Int>, pick: (Int) -> Unit, retry: () -> Unit) {
    val colors = LocalChartColors.current
    SectionCard("Interest for your tax return") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DropdownPicker("Tax year", years, year, text = { it?.toString().orEmpty() }, onPick = pick, modifier = Modifier.fillMaxWidth())
            when (tax) {
                LoadState.Loading -> Skeleton()
                is LoadState.Failed -> ErrorState(tax.message, retry)
                is LoadState.Loaded -> {
                    val report = tax.value
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Figure("Taxable", Money.format(report.taxableInterest), Modifier.weight(1f))
                        Figure("In a TFSA, RRSP or FHSA", Money.format(report.shelteredInterest), Modifier.weight(1f))
                    }
                    if (report.gics.isEmpty()) Note("No GIC interest in ${report.year}.")
                    report.gics.forEach { line ->
                        Line("${line.issuer} · ${line.accountName}", badge = line.plan.label.takeIf { !line.taxable }) {
                            Text(
                                Money.format(line.amount),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (line.taxable) MaterialTheme.colorScheme.onSurface else colors.muted,
                            )
                        }
                    }
                    Note(
                        "Interest that is not paid out counts each year on the anniversary of the GIC, not only at maturity. " +
                            "An estimate: the T5 slips of the issuers are the true amounts.",
                    )
                }
            }
        }
    }
}

/** What the GICs earned a year, before and after inflation: all together, then each GIC. */
@Composable
internal fun Returns(returns: LoadState<GicReturnsReport>, retry: () -> Unit) {
    val colors = LocalChartColors.current
    SectionCard("Return after inflation") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (returns) {
                LoadState.Loading -> Skeleton()
                is LoadState.Failed -> ErrorState(returns.message, retry)
                is LoadState.Loaded -> {
                    val report = returns.value
                    val total = report.total
                    if (total == null) {
                        Note("The return shows when a GIC has started.")
                        return@Column
                    }
                    val real = total.real ?: 0.0
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Figure("Return a year", formatReturn(total.nominal), Modifier.weight(1f))
                        Figure("Inflation", formatReturn(total.inflation), Modifier.weight(1f))
                        Figure(
                            "After inflation",
                            formatReturn(total.real),
                            Modifier.weight(1f),
                            color = if (real > 0) colors.positive else if (real < 0) colors.negative else Color.Unspecified,
                        )
                    }
                    report.gics.forEach { line ->
                        Line("${line.issuer} · ${line.accountName}", badge = "Matured".takeIf { line.status == GicStatus.Matured }) {
                            if (line.nominal == null) {
                                Text("Too new", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                            } else {
                                Text(
                                    "${formatReturn(line.nominal)} → ${formatReturn(line.real)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.semantics {
                                        contentDescription = "${formatReturn(line.nominal)} a year, ${formatReturn(line.real)} after inflation"
                                    },
                                )
                            }
                        }
                    }
                    Note(
                        "The return a year of the money in and out, and what it buys after inflation. " +
                            (report.inflationTo?.let { "Inflation: the CPI of Canada from the Bank of Canada, to ${monthText(it)}. Later months use that value." }
                                ?: "No inflation data yet: the Investments page of the web app can read it from the Bank of Canada."),
                    )
                }
            }
        }
    }
}

/** "2026-08-01" as "August 2026". */
private fun monthText(day: String): String = LocalDate.parse(day).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))

@Composable
private fun Figure(label: String, value: String, modifier: Modifier, color: Color = Color.Unspecified) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = LocalChartColors.current.muted)
        Text(value, fontWeight = FontWeight.SemiBold, color = color)
    }
}

/** One GIC of a report: its name, a badge, and its value at the end. */
@Composable
private fun Line(name: String, badge: String?, value: @Composable () -> Unit) {
    val colors = LocalChartColors.current
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            badge?.let { Badge(it, colors.grid, colors.muted) }
        }
        value()
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
