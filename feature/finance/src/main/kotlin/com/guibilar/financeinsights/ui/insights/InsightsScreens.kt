package com.guibilar.financeinsights.ui.insights

import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.material3.TextButton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.guibilar.financeinsights.core.model.Subscription
import com.guibilar.financeinsights.core.model.SubscriptionDecision
import com.guibilar.financeinsights.ui.LocalFinanceCanWrite
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.guibilar.financeinsights.core.logic.Change
import com.guibilar.financeinsights.core.logic.Money
import com.guibilar.financeinsights.core.logic.formatDay
import com.guibilar.financeinsights.core.model.RecurringStatus
import com.guibilar.financeinsights.core.model.ReviewReport
import com.guibilar.financeinsights.ui.common.ChoiceRow
import com.guibilar.financeinsights.ui.common.EmptyState
import com.guibilar.financeinsights.ui.common.ErrorState
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.PillBar
import com.guibilar.financeinsights.ui.common.SectionCard
import com.guibilar.financeinsights.ui.common.Skeleton
import com.guibilar.financeinsights.ui.settings.SettingsScaffold
import com.guibilar.financeinsights.ui.theme.LocalChartColors
import com.guibilar.financeinsights.ui.theme.parseHexColor
import kotlinx.coroutines.flow.emptyFlow

/**
 * Subscriptions, bills and rent: the payments that come again and again, found in the spending, with what the user
 * decided about each (the Subscriptions module of Hestia.Api). The new ones to review first; a tracked one counts in
 * the totals, is on the Calendar, and can have a reminder; an ignored one (rent, a transfer) stays out of the way.
 * Tapping one lists its transactions. A read-only user sees the list without the buttons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(model: RecurringViewModel, contentPadding: PaddingValues, onBack: () -> Unit, openTransactions: (String) -> Unit) {
    val state by model.state.collectAsState()
    val refreshing by model.refreshing.collectAsState()
    val canWrite = LocalFinanceCanWrite.current
    var editing by remember { mutableStateOf<Subscription?>(null) }
    LifecycleResumeEffect(model) {
        model.resumed()
        onPauseOrDispose {}
    }
    SettingsScaffold("Subscriptions", onBack, contentPadding, model.messages) {
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = model::refresh, modifier = Modifier.fillMaxSize()) {
            when (val current = state) {
                LoadState.Loading -> Box(Modifier.padding(16.dp)) { Skeleton(lines = 6, lineHeight = 28.dp) }
                is LoadState.Failed -> ErrorState(current.message, model::reload)
                is LoadState.Loaded -> {
                    val list = current.value
                    val actions = if (canWrite) SubscriptionActions(track = { editing = it }, ignore = model::ignore, reset = model::reset) else null
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                        item {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    "Payments that come again and again, found in your spending. Track the ones that you pay for on purpose.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                    Total("A month", Money.format(list.trackedMonthly))
                                    Total("A year", Money.format(list.trackedYearly))
                                    Total("To review", list.newCount.toString())
                                }
                            }
                        }
                        if (list.items.isEmpty()) {
                            item {
                                EmptyState(
                                    "No recurring payments found yet. They show up once a merchant has charged about the same " +
                                        "amount a few times on a schedule.",
                                    Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                        group("To review", "Track the ones that you pay for on purpose. Ignore rent, transfers and the like.", list.toReview, actions, openTransactions)
                        group("Tracked", null, list.tracked, actions, openTransactions)
                        group("Ignored", null, list.ignored, actions, openTransactions, dim = true)
                        group("Stopped", "No charge for more than a period after one was due: cancelled, most likely.", list.stopped, actions, openTransactions, dim = true)
                    }
                }
            }
        }
    }
    editing?.let { item -> SubscriptionSheet(item, model) { editing = null } }
}

/** What a row's buttons do; null for a read-only user. */
private class SubscriptionActions(val track: (Subscription) -> Unit, val ignore: (Subscription) -> Unit, val reset: (Subscription) -> Unit)

private fun LazyListScope.group(
    title: String,
    hint: String?,
    items: List<Subscription>,
    actions: SubscriptionActions?,
    openTransactions: (String) -> Unit,
    dim: Boolean = false,
) {
    if (items.isEmpty()) return
    item(key = "title:$title") {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )
        hint?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
    items(items, key = { "${title}:${it.id}" }) { item ->
        SubscriptionRow(item, actions, if (dim) Modifier.alpha(0.7f) else Modifier) { openTransactions(item.merchant) }
        HorizontalDivider(Modifier.padding(start = 16.dp))
    }
}

@Composable
private fun Total(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SubscriptionRow(item: Subscription, actions: SubscriptionActions?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalChartColors.current
    Column(modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    when (item.paymentStatus) {
                        RecurringStatus.Late -> Badge("Late or missed", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        RecurringStatus.Stopped -> Badge("Stopped", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        RecurringStatus.Active -> {}
                    }
                    item.priceChange?.let { change ->
                        val up = change.to > change.from
                        Badge(
                            "${if (up) "Up" else "Down"} from ${Money.format(change.from)}",
                            if (up) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                            if (up) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    item.category?.let {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(parseHexColor(it.color)))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        listOfNotNull(
                            item.merchant.takeIf { it != item.name },
                            item.category?.name,
                            item.cadence.label,
                            if (item.stopped) "last ${formatDay(item.lastDate, year = false)}" else "next ${formatDay(item.nextDate, year = false)}",
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (item.decision == SubscriptionDecision.Tracked && item.remindDaysBefore != null) {
                    Text("Reminder: ${reminderLabel(item.remindDaysBefore).lowercase()}", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
                item.notes?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text((if (item.variableAmount) "~" else "") + Money.format(item.amount), fontWeight = FontWeight.SemiBold)
                if (item.cadence.perYear != 12) {
                    Text("${Money.format(item.monthlyCost)}/month", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
            }
        }
        if (actions != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (item.decision) {
                    SubscriptionDecision.New -> {
                        TextButton(onClick = { actions.track(item) }) { Text("Track") }
                        TextButton(onClick = { actions.ignore(item) }) { Text("Ignore") }
                    }
                    SubscriptionDecision.Tracked -> {
                        TextButton(onClick = { actions.track(item) }) { Text("Edit") }
                        TextButton(onClick = { actions.reset(item) }) { Text("Stop tracking") }
                    }
                    SubscriptionDecision.Ignored -> TextButton(onClick = { actions.reset(item) }) { Text("Review again") }
                }
            }
        }
    }
}

@Composable
private fun Badge(text: String, background: Color, foreground: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = foreground,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/**
 * A month or a year looked back on, against the one before: what went out and came in, the categories that moved
 * most, where the most went, the biggest purchase, and (for a year) each month.
 */
@Composable
fun ReviewScreen(model: ReviewViewModel, contentPadding: PaddingValues, onBack: () -> Unit, openSubscriptions: () -> Unit) {
    val state by model.state.collectAsState()
    val loading by model.loading.collectAsState()
    LifecycleResumeEffect(model) {
        model.resumed()
        onPauseOrDispose {}
    }
    SettingsScaffold("Review", onBack, contentPadding, emptyFlow()) {
        when (val current = state) {
            LoadState.Loading -> Box(Modifier.padding(16.dp)) { Skeleton(lines = 8, lineHeight = 28.dp) }
            is LoadState.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                ErrorState(current.message, model::reload)
                // The period itself may be what failed: a way back that doesn't ask for it again.
                TextButton(onClick = model::latest) { Text("Back to the latest month") }
            }
            is LoadState.Loaded -> Box(Modifier.alpha(if (loading) 0.6f else 1f)) {
                ReviewContent(current.value, model, openSubscriptions)
            }
        }
    }
}

@Composable
private fun ReviewContent(review: ReviewReport, model: ReviewViewModel, openSubscriptions: () -> Unit) {
    val colors = LocalChartColors.current
    val isYear = review.month == null
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceRow(listOf(false, true), isYear, { if (it) "Year" else "Month" }, { model.switchTo(it) })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val previous = model.previous()
                    val next = model.next()
                    IconButton(onClick = { model.go(previous) }, enabled = previous != null) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Previous ${if (isYear) "year" else "month"}")
                    }
                    Text(review.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    IconButton(onClick = { model.go(next) }, enabled = next != null) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, "Next ${if (isYear) "year" else "month"}")
                    }
                }
                if (!review.complete) {
                    Text("${review.label} isn't over yet: these are its figures so far.", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
            }
        }
        item {
            SectionCard("Spent", subtitle = review.label) {
                Text(Money.format(review.spending), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Change.of(review.spending, review.previousSpending)?.let { change ->
                    Text(
                        change.than(review.previousLabel),
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            change.up -> MaterialTheme.colorScheme.error
                            change.text == Change.SAME -> colors.muted
                            else -> colors.positive
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
                val net = review.income - review.spending
                Text(
                    "Came in ${Money.format(review.income)} · " +
                        if (net >= 0) "left over ${Money.format(net)}" else "${Money.format(-net)} more went out than came in",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
                Text(
                    "${review.purchases} ${if (review.purchases == 1) "purchase" else "purchases"} · " +
                        "${review.noSpendDays} ${if (review.noSpendDays == 1) "day" else "days"} without one",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
        }
        if (isYear && review.months.isNotEmpty()) {
            item {
                SectionCard("Spent each month") {
                    val max = review.months.maxOf { it.spending }.coerceAtLeast(1.0)
                    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
                        review.months.forEach { month ->
                            Column(
                                Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = "${month.label}: ${Money.format(month.spending)}" },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Box(
                                    Modifier.fillMaxWidth().fillMaxHeight((month.spending / max).toFloat().coerceIn(0.01f, 0.85f))
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(MaterialTheme.colorScheme.primary),
                                )
                                Text(month.label.take(1), style = MaterialTheme.typography.labelSmall, color = colors.muted)
                            }
                        }
                    }
                }
            }
        }
        val movers = review.categories.map { it to it.spending - it.previousSpending }.filter { kotlin.math.abs(it.second) >= 1 }
        if (movers.isNotEmpty()) {
            item {
                SectionCard("What changed most", subtitle = "Against ${review.previousLabel}") {
                    (movers.filter { it.second > 0 }.sortedByDescending { it.second }.take(3) +
                        movers.filter { it.second < 0 }.sortedBy { it.second }.take(3)).forEach { (item, change) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(item.category.name, Modifier.weight(1f))
                            Text(
                                (if (change > 0) "+" else "−") + Money.format(kotlin.math.abs(change)),
                                color = if (change > 0) MaterialTheme.colorScheme.error else colors.positive,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionCard("By category", subtitle = "${review.label}, and ${review.previousLabel} under it") {
                if (review.categories.isEmpty()) EmptyState("No spending in either.")
                val max = review.categories.maxOfOrNull { maxOf(it.spending, it.previousSpending) }?.coerceAtLeast(1.0) ?: 1.0
                review.categories.forEach { item ->
                    val color = parseHexColor(item.category.color)
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Row {
                            Text(item.category.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(Money.format(item.spending), fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                            Text(" · was ${Money.format(item.previousSpending)}", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                        }
                        Spacer(Modifier.height(4.dp))
                        PillBar((item.spending / max).toFloat(), color)
                        Spacer(Modifier.height(2.dp))
                        PillBar((item.previousSpending / max).toFloat(), color.copy(alpha = 0.4f))
                    }
                }
            }
        }
        if (review.topMerchants.isNotEmpty()) {
            item {
                SectionCard("Where the most went") {
                    review.topMerchants.forEachIndexed { index, merchant ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text("${index + 1}. ${merchant.name}", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${merchant.count}× ", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                            Text(Money.format(merchant.spending), fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        review.biggestPurchase?.let { purchase ->
            item {
                SectionCard("Biggest purchase") {
                    Text("${Money.format(purchase.amount)} at ${purchase.description}", fontWeight = FontWeight.Medium)
                    Text(
                        listOfNotNull(formatDay(purchase.date, year = false), purchase.category?.name).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
            }
        }
        item {
            SuggestionChip(
                onClick = openSubscriptions,
                label = { Text("${review.recurringCount} recurring payments, ${Money.format(review.recurringMonthlyTotal)} a month") },
            )
        }
    }
}
