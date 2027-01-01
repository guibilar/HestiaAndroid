package com.guibilar.financeinsights.ui.investments

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.guibilar.financeinsights.FakeFinanceApi
import com.guibilar.financeinsights.core.model.GicEvent
import com.guibilar.financeinsights.core.model.GicEventKind
import com.guibilar.financeinsights.core.model.GicInsuranceGroup
import com.guibilar.financeinsights.core.model.GicInsuranceReport
import com.guibilar.financeinsights.core.model.GicLadderReport
import com.guibilar.financeinsights.core.model.GicLadderPreviewInput
import com.guibilar.financeinsights.core.model.GicReturnsReport
import com.guibilar.financeinsights.core.model.RegisteredPlan
import com.guibilar.financeinsights.ui.LocalFinanceCanWrite
import com.guibilar.financeinsights.ui.theme.FinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The Investments page: the totals, the ladder, the GICs with their buttons, the form, and the ladder planner. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h1500dp-xxhdpi")
class InvestmentsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val api = FakeFinanceApi()
    private val today = LocalDate.of(2026, 10, 4)

    private fun show(canWrite: Boolean = true, dark: Boolean = false): InvestmentsViewModel {
        val model = InvestmentsViewModel(api) { today }
        compose.setContent {
            FinanceTheme(ripples = false, darkTheme = dark, dynamicColor = false) {
                CompositionLocalProvider(LocalFinanceCanWrite provides canWrite) {
                    Surface { InvestmentsScreen(model, PaddingValues(), onBack = {}) }
                }
            }
        }
        compose.waitForIdle()
        return model
    }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        captureScreenRoboImage("build/shots/$name.png")
    }

    private fun scrollTo(text: String) {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text))
        compose.waitForIdle()
    }

    /** Opens a report below the GICs. */
    private fun openReport(name: String) {
        scrollTo(name)
        compose.onNodeWithText(name).performClick()
        compose.waitForIdle()
    }

    @Test
    fun investments() {
        show()
        compose.onNodeWithText("Worth today").assertExists()
        compose.onNodeWithText("$40,045.65").assertExists()
        compose.onNodeWithText("The ladder").assertExists()
        compose.onNodeWithText("Nothing matures in 2029, 2030.").assertDoesNotExist()
        shoot("investments")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Renewed:", substring = true))
        compose.onNodeWithText("Renewed: EQ Bank at 4.25% from Nov 15, 2025").assertExists()
        compose.onNodeWithText("Paid $480.00 of interest").assertExists()
    }

    @Test
    fun investmentsReports() {
        show()
        openReport("What comes back each year")
        scrollTo("Nothing matures in 2029, 2030.")
        openReport("Coming payments")
        scrollTo("$16,376.40 comes back in the next twelve months")
        compose.onNodeWithText("$16,376.40 comes back in the next twelve months").assertExists()
        compose.onNodeWithText("Interest · Jan 10, 2027 · Savings", substring = true).assertExists()
        openReport("Return after inflation")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("to August 2026", substring = true))
        compose.onNodeWithText("to August 2026", substring = true).assertExists()
        openReport("Interest for your tax return")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Tax year"))
        compose.onNodeWithText("$1,135.40", substring = true).assertExists()
        shoot("investments-reports")
        compose.onNodeWithText("Tax year").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2025").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("No GIC interest in 2025.").assertExists()
    }

    @Test
    fun investmentsManyPaymentsAndNoInflation() {
        api.gicEventList = (1..7).map { GicEvent("g", "Oaken $it", "TFSA", "2026-11-0$it", GicEventKind.InterestPayment, 10.0) }
        api.gicReturnsReport = GicReturnsReport()
        show()
        openReport("Coming payments")
        scrollTo("Show all 7")
        compose.onNodeWithText("Oaken 6", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Show all 7").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Oaken 7", substring = true).assertExists()
        openReport("Return after inflation")
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("The return shows when a GIC has started."))
    }

    @Test
    fun investmentsDark() {
        show(dark = true)
        shoot("investments-dark")
    }

    @Test
    fun investmentsReadOnly() {
        show(canWrite = false)
        compose.onNodeWithText("Plan a ladder").assertExists()
        compose.onAllNodesWithText("New GIC").assertCountEquals(0)
        scrollTo("Your GICs")
        compose.onAllNodesWithText("Edit").assertCountEquals(0)
        compose.onAllNodesWithText("Renew").assertCountEquals(0)
    }

    @Test
    fun investmentsEmpty() {
        api.gicList = emptyList()
        api.gicLadderReport = GicLadderReport(asOf = "2026-10-04")
        show()
        compose.onNodeWithText("No GICs yet", substring = true).assertExists()
        shoot("investments-empty")
    }

    @Test
    fun investmentsOverTheCdicLimit() {
        api.gicInsuranceReport = GicInsuranceReport(
            groups = listOf(GicInsuranceGroup("EQ Bank", RegisteredPlan.Tfsa, 2, 98000.0, 104250.0, 4250.0)),
        )
        show()
        compose.onNodeWithText("Over the CDIC limit").assertExists()
        compose.onNodeWithText("EQ Bank in a TFSA: $104,250.00 at maturity, $4,250.00 above the limit").assertExists()
    }

    @Test
    fun gicRenew() {
        show()
        scrollTo("Renew")
        compose.onAllNodesWithText("Renew")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Renew the GIC of EQ Bank").assertExists()
        compose.onNodeWithText("EQ Bank pays $10,925.40 on Nov 15, 2026", substring = true).assertExists()
        shoot("gic-renew")
        compose.onNodeWithText("Rate a year").performTextInput("4.1")
        compose.onAllNodesWithText("Renew").let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        compose.waitForIdle()
        val (call, body) = api.sent.last()
        assertEquals("renewGic", call)
        @Suppress("UNCHECKED_CAST")
        val input = (body as Pair<String, com.guibilar.financeinsights.core.model.GicInput>).second
        assertEquals(10925.40, input.principal, 0.0)
        assertEquals("2026-11-15", input.startDate)
        assertEquals("2027-11-15", input.maturityDate)
        assertEquals(4.1, input.rate, 0.0)
    }

    @Test
    fun gicNew() {
        show()
        compose.onNodeWithText("New GIC").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Add GIC").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Say who issued it.").assertExists()
        shoot("gic-new")
        assertEquals(emptyList<String>(), api.sent.map { it.first })
    }

    @Test
    fun ladderPlanner() {
        show()
        compose.onNodeWithText("Plan a ladder").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Amount to invest").performTextInput("25000")
        compose.onAllNodesWithText("Rate").let { rates ->
            listOf("4", "4.2", "4.3", "4.4", "4.5").forEachIndexed { i, rate -> rates[i].performTextInput(rate) }
        }
        compose.onNodeWithText("Calculate").performClick()
        compose.waitForIdle()
        val ask = api.sent.last().second as GicLadderPreviewInput
        assertEquals(25000.0, ask.amount, 0.0)
        assertEquals(listOf(4.0, 4.2, 4.3, 4.4, 4.5), ask.rungs.map { it.rate })
        compose.onNodeWithText("$25,000.00 returns", substring = true).assertExists()
        shoot("gic-ladder-plan")
    }
}
