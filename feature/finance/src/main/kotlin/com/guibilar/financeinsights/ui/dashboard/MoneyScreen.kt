package com.guibilar.financeinsights.ui.dashboard

import com.guibilar.financeinsights.ui.LocalFinanceCanWrite
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.guibilar.financeinsights.core.logic.investments
import com.guibilar.financeinsights.core.model.BreakdownInterval
import com.guibilar.financeinsights.core.model.Budget
import com.guibilar.financeinsights.core.model.Transaction
import com.guibilar.financeinsights.ui.AccountInfo
import com.guibilar.financeinsights.ui.TransactionsRoute
import com.guibilar.financeinsights.ui.common.AccountMenuButton
import com.guibilar.financeinsights.ui.common.ColorDot
import com.guibilar.financeinsights.ui.common.EmptyState
import com.guibilar.financeinsights.ui.common.ErrorState
import com.guibilar.financeinsights.ui.common.LoadState
import com.guibilar.financeinsights.ui.common.ReadableColumn
import com.guibilar.financeinsights.ui.common.TWO_COLUMNS_WIDTH
import com.guibilar.financeinsights.ui.common.WIDE_CONTENT_WIDTH
import com.guibilar.financeinsights.ui.common.SectionCard
import com.guibilar.financeinsights.ui.common.ShowMessages
import com.guibilar.financeinsights.ui.common.Skeleton
import com.guibilar.financeinsights.ui.transactions.TransactionRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.ui.graphics.vector.ImageVector
import com.guibilar.financeinsights.ui.AccountsRoute
import com.guibilar.financeinsights.ui.BudgetsRoute
import com.guibilar.financeinsights.ui.GoalsRoute
import com.guibilar.financeinsights.ui.InvestmentsRoute
import com.guibilar.financeinsights.ui.MoneySetupRoute
import com.guibilar.financeinsights.ui.NetWorthRoute
import com.guibilar.financeinsights.ui.ReviewRoute
import com.guibilar.financeinsights.ui.SubscriptionsRoute
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Opens the transactions on a category, all of its history or one month of it week by week, with "Over time" open. */
fun categoryLink(categoryId: String, month: YearMonth? = null) = TransactionsRoute(
    categoryId = categoryId,
    startDate = month?.atDay(1)?.toString(),
    endDate = month?.atEndOfMonth()?.toString(),
    overTime = true,
    interval = if (month != null) BreakdownInterval.Week else null,
)

/**
 * The Money module's page: the headline tiles, what needs attention (the server's Money alerts, as on Today), a button
 * for each finance page, then the month's reports and charts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneyScreen(
    model: DashboardViewModel,
    account: AccountInfo,
    onSignOut: suspend () -> Unit,
    contentPadding: PaddingValues,
    /** Opens a finance page by its route: from a button, a card, a tile or a "Needs attention" item. */
    open: (Any) -> Unit,
    /** Back to where the page was opened from; none in previews and tests. */
    onBack: (() -> Unit)? = null,
    /** The transactions, with the import open. */
    openImport: () -> Unit = {},
    /** The import with an account picked, for a "Needs attention" item that names one (T63). */
    openAccountImport: (account: String?) -> Unit = { openImport() },
    /** Privacy mode, and its quick switch (none without the app's settings, as in previews). */
    amountsHidden: Boolean = false,
    toggleAmounts: (() -> Unit)? = null,
) {
    val state by model.state.collectAsState()
    val hidden by model.dismissals.hidden.collectAsState()
    val alerts = state.alerts.without(hidden)
    val snackbar = remember { SnackbarHostState() }
    ShowMessages(model.messages, snackbar)
    // Back from the background on a new day: today moves on.
    LifecycleResumeEffect(model) {
        model.resumed()
        onPauseOrDispose {}
    }
    val monthName = state.today.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
    Box(Modifier.fillMaxSize().padding(bottom = contentPadding.calculateBottomPadding())) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text("Money", fontWeight = FontWeight.SemiBold)
                    Text("$monthName at a glance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
            actions = {
                if (toggleAmounts != null) {
                    IconButton(onClick = toggleAmounts) {
                        if (amountsHidden) Icon(Icons.Outlined.VisibilityOff, "Show amounts")
                        else Icon(Icons.Outlined.Visibility, "Hide amounts")
                    }
                }
                if (LocalFinanceCanWrite.current) IconButton(onClick = openImport) { Icon(Icons.Outlined.UploadFile, "Import statements") }
                AccountMenuButton(account, onSignOut)
            },
        )
        PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = model::refresh, modifier = Modifier.fillMaxSize()) {
            // On a tablet the cards sit in two columns, each card going where there is room, and the page stops
            // growing past what can be taken in at a glance.
            ReadableColumn(WIDE_CONTENT_WIDTH) {
                BoxWithConstraints {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(if (maxWidth >= TWO_COLUMNS_WIDTH) 2 else 1),
                        contentPadding = PaddingValues(16.dp),
                        verticalItemSpacing = 12.dp,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(span = StaggeredGridItemSpan.FullLine) { HeadlineTiles(state.tiles, model::retryTiles, open) }
                        // The server's Money alerts, the same items as on Today.
                        if (alerts.showsCard) {
                            item(span = StaggeredGridItemSpan.FullLine) {
                                NeedsAttention(alerts, model::retryAlerts, open, openAccountImport, if (LocalFinanceCanWrite.current) model.dismissals::dismiss else null)
                            }
                        }
                        item(span = StaggeredGridItemSpan.FullLine) { Pages(open) }
                        item {
                            SectionCard(
                                "Where the month is heading",
                                subtitle = "If $monthName goes as usual",
                                action = {
                                    TextButton(onClick = { open(ReviewRoute()) }) {
                                        Text("Last month")
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null)
                                    }
                                },
                            ) {
                                Loaded(state.forecast, model::retryForecast) { forecast -> MonthForecast(forecast) { open(SubscriptionsRoute) } }
                            }
                        }
                        item { ByCategory(state, monthName, model, open) }
                        item {
                            SectionCard(
                                "Budgets at a glance",
                                action = {
                                    TextButton(onClick = { open(BudgetsRoute) }) {
                                        Text("Manage")
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null)
                                    }
                                },
                            ) {
                                Loaded(state.budgets, model::retryBudgets) { page ->
                                    if (page.items.isEmpty()) EmptyState("No active budgets yet.")
                                    else BudgetOverview(page.items)
                                }
                            }
                        }
                        item {
                            SectionCard("Income and spending", subtitle = "Per month, this year") {
                                Loaded(state.cashFlow, model::retryCashFlow, lines = 6) { report ->
                                    if (report.months.isEmpty()) EmptyState("Nothing recorded this year yet.")
                                    else CashFlow(report)
                                }
                            }
                        }
                        item {
                            SectionCard("Monthly spending", subtitle = "By category, this year") {
                                Loaded(state.year, model::retryYear, lines = 6) { report ->
                                    if (report.monthlyData.isEmpty()) EmptyState("No spending recorded this year yet.")
                                    else MonthlySpending(report, state.today, open)
                                }
                            }
                        }
                        val held = investments(state.accounts)
                        if (held.isNotEmpty()) {
                            item {
                                SectionCard(
                                    "Investments",
                                    subtitle = "What they hold, and this year's room",
                                    action = {
                                        TextButton(onClick = { open(AccountsRoute) }) {
                                            Text("Accounts")
                                            Spacer(Modifier.width(4.dp))
                                            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null)
                                        }
                                    },
                                ) { Investments(held) }
                            }
                        }
                        item {
                            SectionCard(
                                "Recent transactions",
                                action = {
                                    TextButton(onClick = { open(TransactionsRoute()) }) {
                                        Text("View all")
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null)
                                    }
                                },
                            ) {
                                Loaded(state.recent, model::retryRecent) { page ->
                                    if (page.items.isEmpty()) EmptyState("No transactions yet. Import a statement to start.")
                                    else RecentTransactions(page.items)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** The finance pages, a short tap from the top of the page. */
private val PAGES: List<Triple<String, ImageVector, Any>> = listOf(
    Triple("Transactions", Icons.AutoMirrored.Outlined.ReceiptLong, TransactionsRoute()),
    Triple("Budgets", Icons.Outlined.AccountBalanceWallet, BudgetsRoute),
    Triple("Subscriptions", Icons.Outlined.Autorenew, SubscriptionsRoute),
    Triple("Net worth", Icons.AutoMirrored.Outlined.ShowChart, NetWorthRoute),
    Triple("Investments", Icons.AutoMirrored.Outlined.TrendingUp, InvestmentsRoute),
    Triple("Goals", Icons.Outlined.Flag, GoalsRoute),
    Triple("Review", Icons.Outlined.CalendarMonth, ReviewRoute()),
    Triple("Setup", Icons.Outlined.Tune, MoneySetupRoute),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pages(open: (Any) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PAGES.forEach { (name, icon, route) ->
            AssistChip(
                onClick = { open(route) },
                label = { Text(name) },
                leadingIcon = { Icon(icon, null, Modifier.size(AssistChipDefaults.IconSize)) },
            )
        }
    }
}

/** A report's content once it is here, a skeleton while it loads, or what failed with a retry. */
@Composable
internal fun <T> Loaded(state: LoadState<T>, retry: () -> Unit, lines: Int = 4, content: @Composable (T) -> Unit) {
    when (state) {
        LoadState.Loading -> Skeleton(lines = lines)
        is LoadState.Failed -> ErrorState(state.message, retry)
        is LoadState.Loaded -> content(state.value)
    }
}

@Composable
internal fun AmountRow(color: Color, label: String, amount: String, onClick: (() -> Unit)? = null, trailing: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColorDot(color)
        Spacer(Modifier.width(8.dp))
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
        }
        Text(amount, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun RecentTransactions(transactions: List<Transaction>) {
    Column { transactions.forEach { TransactionRow(it, horizontalPadding = 0.dp) } }
}
