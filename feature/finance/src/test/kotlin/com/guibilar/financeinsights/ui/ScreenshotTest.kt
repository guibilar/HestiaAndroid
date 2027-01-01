package com.guibilar.financeinsights.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.guibilar.financeinsights.AlertSamples
import com.guibilar.financeinsights.FakeAlertsApi
import com.guibilar.financeinsights.FakeTodayApi
import com.guibilar.financeinsights.FakeFinanceApi
import com.guibilar.financeinsights.core.model.BreakdownInterval
import com.guibilar.financeinsights.core.model.CashFlowMonth
import com.guibilar.financeinsights.core.model.CashFlowReport
import com.guibilar.financeinsights.ui.dashboard.CashFlow
import com.guibilar.financeinsights.ui.dashboard.MoneyScreen
import com.guibilar.financeinsights.ui.dashboard.DashboardViewModel
import com.guibilar.financeinsights.ui.theme.FinanceTheme
import com.guibilar.financeinsights.ui.transactions.TransactionsScreen
import com.guibilar.financeinsights.ui.transactions.TransactionsViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Renders the screens with data recorded from a real backend, to look at (build/shots, uploaded by CI). Tall
 * windows, so a whole screen fits in one picture.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h2600dp-xxhdpi")
class ScreenshotTest {
    private val alerts = FakeAlertsApi()
    private val todayCards = FakeTodayApi()
    @get:Rule val compose = createComposeRule()

    private val api = FakeFinanceApi()
    private val today = LocalDate.of(2026, 10, 3)
    private val account = AccountInfo("dev", "https://finance.example.ts.net")

    private fun show(dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { FinanceTheme(ripples = false, darkTheme = dark, dynamicColor = false) { Surface { content() } } }
        compose.waitForIdle()
    }

    private fun shoot(name: String) = compose.onRoot().captureRoboImage("build/shots/$name.png")

    @Test
    fun dashboard() = dashboard(dark = false)

    @Test
    fun dashboardDark() = dashboard(dark = true)

    private fun dashboard(dark: Boolean) {
        val model = DashboardViewModel(api, alerts, todayCards) { today }
        show(dark) { MoneyScreen(model, account, {}, PaddingValues(), {}) }
        shoot(if (dark) "dashboard-dark" else "dashboard")
        compose.onNodeWithText("Table").performClick()
        compose.waitForIdle()
        shoot(if (dark) "dashboard-table-dark" else "dashboard-table")
    }

    @Test
    fun cashFlowWithInvestments() {
        fun month(name: String, income: Double, spending: Double, savings: Double, invested: Double) =
            CashFlowMonth(name, income, spending, income - spending, savings, invested)
        val report = CashFlowReport(
            months = listOf(
                month("Jul 2026", 6000.0, 4100.0, 900.0, 1000.0),
                // A GIC bought with the savings: the savings go down, and the investments go up.
                month("Aug 2026", 6000.0, 3900.0, -8500.0, 10000.0),
                month("Sep 2026", 6200.0, 4600.0, 1100.0, 500.0),
            ),
            averageMonthlyIncome = 6066.67, averageMonthlySpending = 4200.0, averageMonthlyNet = 1866.67,
            averageMonthlySavingsChange = -2166.67, averageMonthlyInvested = 3833.33, averagedMonths = 3,
        )
        show { Column(Modifier.padding(16.dp)) { CashFlow(report) } }
        compose.onAllNodesWithText("Invested").onFirst().assertExists()
        shoot("cash-flow-invested")
    }

    @Test
    fun dashboardWithAFailedReport() {
        api.failing += "yearReport"
        val model = DashboardViewModel(api, alerts, todayCards) { today }
        show { MoneyScreen(model, account, {}, PaddingValues(), {}) }
        shoot("dashboard-failed")
    }

    @Test
    fun dashboardWithAllKindsOfAlerts() = dashboardWithAlerts("dashboard-alerts") { answer = AlertSamples.many }

    @Test
    fun dashboardWithNoAlerts() = dashboardWithAlerts("dashboard-no-alerts") { answer = AlertSamples.noMoney }

    @Test
    fun dashboardWhenTheAlertsFailed() = dashboardWithAlerts("dashboard-alerts-failed") { failing = true }

    @Test
    fun dashboardWhenSomeChecksFailed() = dashboardWithAlerts("dashboard-alerts-partial") { answer = AlertSamples.partial }

    /** The dashboard with the Money alerts that [setUp] gives (the server's "Needs attention" items). */
    private fun dashboardWithAlerts(name: String, setUp: FakeAlertsApi.() -> Unit) {
        alerts.setUp()
        val model = DashboardViewModel(api, alerts, todayCards) { today }
        show { MoneyScreen(model, account, {}, PaddingValues(), {}) }
        shoot(name)
    }

    @Test
    fun transactions() {
        val model = TransactionsViewModel(api, TransactionsRoute()) { today }
        show { TransactionsScreen(model, account, {}, PaddingValues()) }
        shoot("transactions")
    }

    @Test
    fun transactionsOverTime() = overTime(dark = false)

    @Test
    fun transactionsOverTimeDark() = overTime(dark = true)

    private fun overTime(dark: Boolean) {
        val model = TransactionsViewModel(
            api,
            TransactionsRoute(startDate = "2026-06-01", endDate = "2026-09-30", overTime = true, interval = BreakdownInterval.Month),
        ) { today }
        show(dark) { TransactionsScreen(model, account, {}, PaddingValues()) }
        compose.onNodeWithText("Show 8 more").performClick()
        compose.waitForIdle()
        shoot(if (dark) "transactions-over-time-dark" else "transactions-over-time")
    }

    @Test
    fun filters() {
        val model = TransactionsViewModel(api, TransactionsRoute(startDate = "2026-07-01", endDate = "2026-09-30")) { today }
        show { TransactionsScreen(model, account, {}, PaddingValues()) }
        compose.onNodeWithContentDescriptionCompat("Filters")
        compose.waitForIdle()
        shoot("filters")
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onNodeWithContentDescriptionCompat(description: String) =
        onNode(androidx.compose.ui.test.hasContentDescription(description)).performClick()
}
