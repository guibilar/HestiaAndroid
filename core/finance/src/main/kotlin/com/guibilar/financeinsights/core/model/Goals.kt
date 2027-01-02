package com.guibilar.financeinsights.core.model

import kotlinx.serialization.Serializable

// The savings goals of Hestia.Api (module Finance; contracts GoalInputDtos and GoalModels): an amount to have on a date,
// with one deposit a month. The server makes the GIC plan; the app only shows it.

/** A value that a plan needs and Hestia does not know. It is asked for, never guessed. */
@Serializable
data class GoalMissingValue(
    /** For example "marginalTaxRate", "tfsaRoom", or "rate.60" (the rate of 60 months). */
    val field: String,
    val message: String,
    /** True when there is no plan without it. False: only the figures after tax are missing. */
    val stopsThePlan: Boolean = false,
)

/** A savings goal with the figures of its plan today. */
@Serializable
data class Goal(
    val id: String,
    val name: String,
    val targetAmount: Double,
    /** "2032-12-01". */
    val purchaseDate: String,
    val monthlyDeposit: Double,
    val firstDepositDate: String,
    val startAmount: Double = 0.0,
    /** The bank whose rates the plan uses. */
    val issuer: String,
    /** Business days between the last maturity and the purchase. */
    val bufferDays: Int = GoalInput.DEFAULT_BUFFER,
    /** Only then the plan uses an FHSA. */
    val firstHome: Boolean = false,
    val archived: Boolean = false,
    val missing: List<GoalMissingValue> = emptyList(),
    val totalBeforeTax: Double? = null,
    val totalAfterTax: Double? = null,
    /** What is missing to the target after tax: 0 when the plan reaches it, null when it is not known. */
    val gap: Double? = null,
) {
    /** A value is missing, so there is no plan. */
    val stopped: Boolean get() = missing.any { it.stopsThePlan }
}

/** A goal to add or to save. */
@Serializable
data class GoalInput(
    val name: String,
    val targetAmount: Double,
    val purchaseDate: String,
    val monthlyDeposit: Double,
    val firstDepositDate: String,
    val startAmount: Double = 0.0,
    val issuer: String,
    val bufferDays: Int = DEFAULT_BUFFER,
    val firstHome: Boolean = false,
    val archived: Boolean = false,
) {
    companion object {
        const val MAX_NAME = 100
        const val MAX_YEARS = 30
        const val MAX_BUFFER = 60
        const val DEFAULT_BUFFER = 5
        const val MAX_MONTHLY = 10_000_000.0
    }
}

/** A GIC of a plan: a real one ([gicId]), or one to buy. */
@Serializable
data class GoalStep(
    val gicId: String? = null,
    val date: String,
    val plan: RegisteredPlan = RegisteredPlan.None,
    /** Null when Hestia has no account with this plan. */
    val accountId: String? = null,
    val accountName: String? = null,
    val issuer: String,
    val amount: Double,
    /** 0 is the notice account; null for a real GIC. */
    val termMonths: Int? = null,
    val rate: Double = 0.0,
    /** Null for the notice account. */
    val maturityDate: String? = null,
    val maturityValue: Double = 0.0,
    /** With the interest of the notice account from the maturity to the purchase. */
    val valueAtPurchase: Double = 0.0,
    val interest: Double = 0.0,
)

@Serializable
data class GoalWarning(val code: String, val message: String)

/** The GIC plan of a goal (`GET /api/Goals/{id}/plan`). */
@Serializable
data class GoalPlan(
    val goal: Goal,
    /** The same inputs and results have the same id. Null without a plan. */
    val calculationId: String? = null,
    val asOf: String,
    val deposits: Int = 0,
    val totalDeposited: Double = 0.0,
    val totalInterest: Double? = null,
    val tax: Double? = null,
    val extraMonthlyDeposit: Double? = null,
    val laterPurchaseDate: String? = null,
    /** What to buy with the next deposit: one for each account. */
    val nextSteps: List<GoalStep> = emptyList(),
    val steps: List<GoalStep> = emptyList(),
    val warnings: List<GoalWarning> = emptyList(),
    val assumptions: List<String> = emptyList(),
) {
    /** The purchases of each year, in order. */
    val years: List<GoalYear>
        get() = steps.groupBy { it.date.take(4).toInt() }.map { (year, steps) -> GoalYear(year, steps) }
}

data class GoalYear(val year: Int, val steps: List<GoalStep>) {
    val amount: Double get() = steps.sumOf { it.amount }
    val valueAtPurchase: Double get() = steps.sumOf { it.valueAtPurchase }
}

/** A kept version of a plan, without its steps. */
@Serializable
data class GoalVersion(
    val id: String,
    val createdAt: String,
    val calculationId: String,
    val purchaseDate: String,
    val monthlyDeposit: Double = 0.0,
    val totalBeforeTax: Double? = null,
    val totalAfterTax: Double? = null,
)

/** The goal of a GIC; null takes it off. */
@Serializable
data class GicGoalInput(val goalId: String?)

/** The rate that a bank pays for a term. */
@Serializable
data class SavingsRate(
    val id: String,
    val issuer: String,
    /** 0 is the notice account. */
    val termMonths: Int,
    val rate: Double,
    val effectiveDate: String,
    val source: String? = null,
    /** More than 7 days old. */
    val stale: Boolean = false,
)

/** The rates of one bank on a day. */
@Serializable
data class SavingsRatesInput(val issuer: String, val effectiveDate: String, val rates: List<TermRate>)

@Serializable
data class TermRate(val termMonths: Int, val rate: Double)

/** What the plans need to know about the person. */
@Serializable
data class SavingsProfile(
    /** In percent; null when not known. */
    val marginalTaxRate: Double? = null,
    /** All FHSA deposits before [year]; null when not known. */
    val fhsaDeposits: Double? = null,
    val year: Int = 0,
)

@Serializable
data class SavingsProfileInput(val marginalTaxRate: Double?, val fhsaDeposits: Double?)

/** The limits of a year; [assumed] when they are the ones of the last known year. */
@Serializable
data class SavingsLimits(
    val year: Int,
    val fhsa: Double,
    val tfsa: Double,
    val depositInsurance: Double,
    val assumed: Boolean = false,
)

@Serializable
data class SavingsLimitsInput(val fhsa: Double, val tfsa: Double, val depositInsurance: Double)

/** The terms that a plan can use, in months; 0 is the notice account. */
val GOAL_TERMS = listOf(0, 3, 6, 9, 12, 24, 36, 48, 60)

/** "Notice account", "9 months", "1 year", "5 years". */
fun goalTermLabel(months: Int): String = when {
    months == 0 -> "Notice account"
    months < 12 -> "$months months"
    months == 12 -> "1 year"
    else -> "${months / 12} years"
}
