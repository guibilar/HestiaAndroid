package com.guibilar.financeinsights.ui.goals

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.guibilar.financeinsights.FakeFinanceApi
import com.guibilar.financeinsights.core.model.Account
import com.guibilar.financeinsights.core.model.AccountType
import com.guibilar.financeinsights.core.model.GicInput
import com.guibilar.financeinsights.core.model.Goal
import com.guibilar.financeinsights.core.model.GoalInput
import com.guibilar.financeinsights.core.model.GoalMissingValue
import com.guibilar.financeinsights.core.model.GoalPlan
import com.guibilar.financeinsights.core.model.RegisteredPlan
import com.guibilar.financeinsights.core.model.SavingsProfileInput
import com.guibilar.financeinsights.core.model.SavingsRatesInput
import com.guibilar.financeinsights.core.model.TermRate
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

/** The Goals page: the next purchase, the totals, the plan by year, the forms, and what shows when a value is missing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h1500dp-xxhdpi")
class GoalsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val api = FakeFinanceApi()
    private val today = LocalDate.of(2027, 1, 2)
    private val goalId = "01a2d54d-e826-7451-b544-bdd9f87333c2"
    private var openedAccounts = 0

    private fun show(canWrite: Boolean = true, dark: Boolean = false) {
        val model = GoalsViewModel(api) { today }
        compose.setContent {
            FinanceTheme(ripples = false, darkTheme = dark, dynamicColor = false) {
                CompositionLocalProvider(LocalFinanceCanWrite provides canWrite) {
                    Surface { GoalsScreen(model, PaddingValues(), onBack = {}, openAccounts = { openedAccounts++ }) }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun shoot(name: String) {
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        captureScreenRoboImage("build/shots/$name.png")
    }

    private fun click(text: String) {
        compose.onAllNodesWithText(text).onFirst().performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun scrollTo(text: String) {
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text, substring = true))
        compose.waitForIdle()
    }

    private inline fun <reified T> sent(call: String): T = api.sent.last { it.first == call }.second as T

    @Test
    fun goals() {
        show()
        compose.onNodeWithText("Next: Feb 1, 2027").assertExists()
        compose.onNodeWithText("$3,000.00 in a GIC of 5 years at 4.05%, in EQ FHSA (FHSA). It matures on Feb 1, 2032.").assertExists()
        compose.onNodeWithText("$387,005.48").assertExists()
        compose.onNodeWithText("To close the gap: deposit $172.00 more each month, or buy on Mar 1, 2033.").assertExists()
        shoot("goals")
    }

    @Test
    fun goalsDark() {
        show(dark = true)
        shoot("goals-dark")
    }

    @Test
    fun aYearShowsItsGics_AndARealGicComesOffTheGoal() {
        show()
        scrollTo("2027")
        click("2027")
        scrollTo("Bought")
        compose.onNodeWithText("EQ FHSA · Bought · 4.05% · to Jan 2, 2032").assertExists()
        shoot("goals-year")
        click("Take off the goal")
        assertEquals(null, sent<Pair<String, String?>>("setGicGoal").second)
    }

    @Test
    fun theNextPurchaseIsRecordedWithItsValues() {
        // The account of the recorded plan.
        api.extraAccounts += Account("01a2d54d-e982-7cac-be0d-3f6fc7a1e721", "EQ FHSA", AccountType.Savings, plan = RegisteredPlan.Fhsa)
        show()
        click("I bought it")
        compose.onNodeWithText("3000").assertExists()
        shoot("goals-bought")
        click("Add GIC")
        val (id, gic) = sent<Pair<String, GicInput>>("addGoalGic")
        assertEquals(goalId, id)
        assertEquals("01a2d54d-e982-7cac-be0d-3f6fc7a1e721", gic.accountId)
        assertEquals(listOf("2027-02-01", "2032-02-01"), listOf(gic.startDate, gic.maturityDate))
        assertEquals(listOf(3000.0, 4.05), listOf(gic.principal, gic.rate))
    }

    @Test
    fun aGoalIsEdited() {
        show()
        click("Edit")
        shoot("goals-form")
        click("Save")
        val (id, goal) = sent<Pair<String, GoalInput>>("updateGoal")
        assertEquals(goalId, id)
        assertEquals(GoalInput("First home", 400_000.0, "2032-12-01", 5000.0, "2027-01-01", issuer = "EQ Bank", firstHome = true), goal)
    }

    @Test
    fun ratesOfABank() {
        show()
        click("Rates")
        compose.onAllNodesWithText("5 years").onFirst().assertExists()
        shoot("goals-rates")
        click("Save rates")
        compose.onNodeWithText("Enter at least one rate.").assertExists()
        // The list has the term too: the last one is the field.
        val fields = compose.onAllNodesWithText("5 years")
        fields[fields.fetchSemanticsNodes().lastIndex].performScrollTo().performTextInput("4.1")
        click("Save rates")
        assertEquals(SavingsRatesInput("EQ Bank", "2027-01-02", listOf(TermRate(60, 4.1))), sent<SavingsRatesInput>("saveSavingsRates"))
    }

    @Test
    fun taxAndLimits() {
        show()
        click("Tax and limits")
        compose.onNodeWithText("2027 (assumed): FHSA $8,000.00, TFSA $7,000.00, insurance $100,000.00").assertExists()
        compose.onNodeWithText("FHSA deposits before 2027").performScrollTo().performTextInput("0")
        shoot("goals-settings")
        click("Save")
        assertEquals(SavingsProfileInput(30.0, 0.0), sent<SavingsProfileInput>("saveSavingsProfile"))
    }

    @Test
    fun versions() {
        show()
        click("Versions")
        compose.onNodeWithText("The first plan").assertExists()
        shoot("goals-versions")
    }

    @Test
    fun aMissingValueStopsThePlan() {
        val goal = Goal(
            goalId, "First home", 400_000.0, "2032-12-01", 5000.0, "2027-01-01", issuer = "EQ Bank",
            missing = listOf(
                GoalMissingValue("rate.60", "Enter the EQ Bank rate for 60 months.", stopsThePlan = true),
                GoalMissingValue("tfsaRoom", "Enter the TFSA room on a TFSA account.", stopsThePlan = true),
            ),
        )
        api.goalList = listOf(goal)
        api.goalPlanAnswer = GoalPlan(goal, asOf = "2027-01-02")
        show()
        compose.onNodeWithText("The plan needs more information").assertExists()
        compose.onAllNodesWithText("After tax").assertCountEquals(0)
        shoot("goals-missing")
        click("Open accounts")
        assertEquals(1, openedAccounts)
        click("Enter rates")
        compose.onNodeWithText("Save rates").assertExists()
    }

    @Test
    fun noGoals() {
        api.goalList = emptyList()
        show()
        compose.onNodeWithText("No goals yet.", substring = true).assertExists()
        click("Rates")
        compose.onNodeWithText("Save rates").assertExists()
    }

    @Test
    fun readOnly() {
        show(canWrite = false)
        listOf("New goal", "Edit", "I bought it").forEach { compose.onAllNodesWithText(it).assertCountEquals(0) }
        compose.onNodeWithText("Next: Feb 1, 2027").assertExists()
        click("Rates")
        compose.onAllNodesWithText("Save rates").assertCountEquals(0)
    }
}
