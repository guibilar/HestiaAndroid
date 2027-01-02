package com.guibilar.financeinsights.core.model

import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.roundToInt

// The GICs of Hestia.Api (module Finance; contracts GicOutputDto, GicInputDto and GicModels): fixed-rate certificates
// from a start date to a maturity date. The server calculates every amount; the app only shows them.

/** What a fixed-rate certificate is. The interest rules are the same for all kinds. */
@Serializable
enum class GicKind(val label: String) {
    Gic("GIC"),
    TermDeposit("Term deposit"),

    /** Not a deposit: the CDIC does not insure it. */
    Bond("Bond"),
    ;

    /** The kind in a sentence: "GIC", "term deposit", "bond". */
    val inSentence: String get() = if (this == Gic) label else label.lowercase()
}

/** How a GIC pays its interest. The rate is always the annual rate. */
@Serializable
enum class GicInterest(val label: String) {
    Simple("Simple, paid at maturity"),
    CompoundAnnually("Compounded yearly"),
    CompoundSemiAnnually("Compounded every 6 months"),
    CompoundMonthly("Compounded monthly"),
    PaidMonthly("Paid out monthly"),
    PaidAnnually("Paid out yearly"),
    ;

    companion object {
        /** The order of the choices in a form: the most common first. */
        val choices = listOf(CompoundAnnually, CompoundSemiAnnually, CompoundMonthly, Simple, PaidAnnually, PaidMonthly)
    }
}

/** Where a GIC is in its term today. */
@Serializable
enum class GicStatus { Upcoming, Active, Matured }

/** A GIC with its amounts on the day of the answer. */
@Serializable
data class Gic(
    val id: String,
    val accountId: String,
    val accountName: String = "",
    /** The registered plan of its account. */
    val plan: RegisteredPlan = RegisteredPlan.None,
    val issuer: String,
    val principal: Double,
    /** The annual rate in percent. */
    val rate: Double,
    /** "2026-01-15". */
    val startDate: String,
    val maturityDate: String,
    val interest: GicInterest = GicInterest.CompoundAnnually,
    val cashable: Boolean = false,
    val kind: GicKind = GicKind.Gic,
    /** The day that it was cashed before its maturity, or null. Its amounts are then the ones of a term to that day. */
    val cashedOn: String? = null,
    val note: String? = null,
    /** The GIC that this one renews, or null. */
    val renewedFromId: String? = null,
    /** The GIC that renews this one, or null. */
    val renewedToId: String? = null,
    /** The chequing or savings account that the money comes from and goes back to, or null. */
    val cashAccountId: String? = null,
    val cashAccountName: String? = null,
    val status: GicStatus = GicStatus.Active,
    val termDays: Int = 0,
    /** The days from today to the maturity date; 0 when matured. */
    val daysToMaturity: Int = 0,
    /** What it is worth today. */
    val value: Double = 0.0,
    val interestEarned: Double = 0.0,
    val interestPaidOut: Double = 0.0,
    /** What the issuer pays at maturity. */
    val maturityValue: Double = 0.0,
    val totalInterest: Double = 0.0,
    /** The effective annual yield in percent. */
    val annualYield: Double = 0.0,
    /** The savings goal that it counts for, or null. */
    val goalId: String? = null,
) {
    /** How much of the term is over, 0 to 1. */
    val elapsed: Float
        get() = if (termDays <= 0) 1f else (1f - daysToMaturity.toFloat() / termDays).coerceIn(0f, 1f)
}

/** The GICs that are not matured, as a ladder (`GET /api/Reports/gic-ladder`). */
@Serializable
data class GicLadderReport(
    val asOf: String,
    val count: Int = 0,
    val totalPrincipal: Double = 0.0,
    val totalValue: Double = 0.0,
    val totalMaturityValue: Double = 0.0,
    val totalInterest: Double = 0.0,
    /** The average annual rate in percent, weighted by principal; null without GICs. */
    val averageRate: Double? = null,
    val averageDaysToMaturity: Int? = null,
    val nextMaturity: Gic? = null,
    /** The GICs, by maturity date. */
    val rungs: List<Gic> = emptyList(),
    /** One per year from the first maturity to the last (a year without maturities has zeros). */
    val years: List<GicLadderYear> = emptyList(),
)

/** What matures in one calendar year. */
@Serializable
data class GicLadderYear(val year: Int, val count: Int = 0, val principal: Double = 0.0, val maturityValue: Double = 0.0)

/** A GIC to add, to save, or to renew another with (`POST /api/Gics`, `PUT /api/Gics/{id}`, `POST .../renew`). */
@Serializable
data class GicInput(
    val accountId: String,
    val issuer: String,
    val principal: Double,
    val rate: Double,
    val startDate: String,
    val maturityDate: String,
    val interest: GicInterest = GicInterest.CompoundAnnually,
    val cashable: Boolean = false,
    val kind: GicKind = GicKind.Gic,
    val note: String? = null,
    val cashAccountId: String? = null,
) {
    companion object {
        const val MAX_ISSUER = 100
        const val MAX_NOTE = 500
        const val MAX_TERM_YEARS = 10
        const val MAX_RATE = 30.0
        const val MAX_PRINCIPAL = 100_000_000.0
    }
}

/** The cash out of a cashable GIC before its maturity. */
@Serializable
data class GicCashOutInput(val date: String? = null)

/** A ladder to try before buying (`POST /api/Gics/ladder-preview`). Nothing is stored. */
@Serializable
data class GicLadderPreviewInput(
    val amount: Double,
    val startDate: String? = null,
    val interest: GicInterest = GicInterest.CompoundAnnually,
    val rungs: List<GicLadderRungInput>,
) {
    companion object {
        const val MAX_RUNGS = 20
    }
}

@Serializable
data class GicLadderRungInput(val years: Int, val rate: Double)

/** A ladder that was calculated and not stored. */
@Serializable
data class GicLadderPreview(
    val startDate: String,
    val interest: GicInterest = GicInterest.CompoundAnnually,
    val amount: Double,
    val totalMaturityValue: Double = 0.0,
    val totalInterest: Double = 0.0,
    val averageRate: Double = 0.0,
    val rungs: List<GicLadderPreviewRung> = emptyList(),
    val years: List<GicLadderYear> = emptyList(),
)

@Serializable
data class GicLadderPreviewRung(
    val years: Int,
    val rate: Double,
    val principal: Double,
    val maturityDate: String,
    val maturityValue: Double,
    val totalInterest: Double,
    val annualYield: Double,
)

/** The GICs that are not matured, by issuer and plan, against the CDIC limit (`GET /api/Reports/gic-insurance`). */
@Serializable
data class GicInsuranceReport(val limit: Double = 100_000.0, val groups: List<GicInsuranceGroup> = emptyList()) {
    /** The groups above the limit. */
    val over: List<GicInsuranceGroup> get() = groups.filter { it.overLimit > 0 }
}

@Serializable
data class GicInsuranceGroup(
    val issuer: String,
    val plan: RegisteredPlan = RegisteredPlan.None,
    val count: Int = 0,
    val value: Double = 0.0,
    val maturityValue: Double = 0.0,
    val overLimit: Double = 0.0,
    val gicIds: List<String> = emptyList(),
)

/** What an issuer pays on a day. */
@Serializable
enum class GicEventKind { InterestPayment, Maturity }

/** A payment of an issuer (`GET /api/Reports/gic-events`: from today to a year from now, by day). */
@Serializable
data class GicEvent(
    val gicId: String,
    val issuer: String,
    val accountName: String = "",
    /** "2026-11-15". */
    val date: String,
    val kind: GicEventKind,
    /** At maturity: the principal and the interest that was not paid before. */
    val amount: Double,
)

/** The GIC interest that is income of a calendar year, by the Canadian rules (`GET /api/Reports/gic-tax`). */
@Serializable
data class GicTaxReport(
    val year: Int,
    /** Outside a registered plan: what the T5 slips show. */
    val taxableInterest: Double = 0.0,
    /** In a TFSA, RRSP or FHSA. */
    val shelteredInterest: Double = 0.0,
    /** Taxable first, then by issuer. */
    val gics: List<GicTaxLine> = emptyList(),
)

@Serializable
data class GicTaxLine(
    val gicId: String,
    val issuer: String,
    val accountName: String = "",
    val plan: RegisteredPlan = RegisteredPlan.None,
    val amount: Double,
    val taxable: Boolean = true,
)

/** What all GICs together earned a year, in percent. */
@Serializable
data class GicReturn(
    /** The XIRR of the money in and out; null for less than a day. */
    val nominal: Double? = null,
    /** The inflation a year over the same time; null without its data. */
    val inflation: Double? = null,
    /** The return a year after inflation; null like [inflation]. */
    val real: Double? = null,
)

/** What one GIC earned a year, in percent. */
@Serializable
data class GicReturnLine(
    val gicId: String,
    val issuer: String,
    val accountName: String = "",
    val status: GicStatus = GicStatus.Active,
    val nominal: Double? = null,
    val inflation: Double? = null,
    val real: Double? = null,
)

/** What the GICs that are bought earned a year, before and after inflation (`GET /api/Reports/gic-returns`). */
@Serializable
data class GicReturnsReport(
    /** The last month with a CPI value ("2026-08-01"): later months use its value. Null without data. */
    val inflationTo: String? = null,
    /** All GICs together; null without a GIC that is bought. */
    val total: GicReturn? = null,
    /** By maturity date. */
    val gics: List<GicReturnLine> = emptyList(),
)

/**
 * The years that can have GIC interest, the newest first: from the first start to the last maturity, with [thisYear]
 * always one of them.
 */
fun taxYears(gics: List<Gic>, thisYear: Int): List<Int> {
    val first = gics.minOfOrNull { LocalDate.parse(it.startDate).year } ?: thisYear
    val last = gics.maxOfOrNull { LocalDate.parse(it.maturityDate).year } ?: thisYear
    return (minOf(first, thisYear)..maxOf(last, thisYear)).reversed().toList()
}

/** "4.20%", "-0.26%": a return a year; "–" without a value. */
fun formatReturn(rate: Double?): String = if (rate == null) "–" else String.format(java.util.Locale.US, "%.2f%%", rate)

/** Where a group of GICs is: "outside a plan", "in a TFSA". */
val RegisteredPlan.where: String
    get() = when (this) {
        RegisteredPlan.None -> "outside a plan"
        RegisteredPlan.Tfsa -> "in a TFSA"
        RegisteredPlan.Rrsp -> "in an RRSP"
        RegisteredPlan.Fhsa -> "in an FHSA"
    }

/** "4.25%": a rate without the zeros at its end. */
fun formatRate(rate: Double): String =
    java.math.BigDecimal.valueOf(rate).setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + "%"

/** "12 days", "5 months", "1 year", "2 years 3 months": about how long a number of days is. */
fun formatTimeLeft(days: Int): String {
    if (days < 60) return "$days ${if (days == 1) "day" else "days"}"
    val months = (days / 30.4375).roundToInt()
    if (months < 12) return "$months months"
    val years = months / 12
    val rest = months % 12
    val whole = "$years ${if (years == 1) "year" else "years"}"
    return if (rest == 0) whole else "$whole $rest ${if (rest == 1) "month" else "months"}"
}

/** The term of a GIC in whole years (1 to 10), or null when its dates do not make whole years. */
fun wholeYears(start: LocalDate, maturity: LocalDate): Int? =
    (1..GicInput.MAX_TERM_YEARS).firstOrNull { start.plusYears(it.toLong()) == maturity }

/** The days that a GIC can be cashed on: after its start, before its maturity, and not after [today]. Null when none. */
fun cashOutDays(gic: Gic, today: LocalDate): ClosedRange<LocalDate>? {
    val first = LocalDate.parse(gic.startDate).plusDays(1)
    val lastDay = LocalDate.parse(gic.maturityDate).minusDays(1)
    val last = if (today < lastDay) today else lastDay
    return if (first <= last) first..last else null
}
