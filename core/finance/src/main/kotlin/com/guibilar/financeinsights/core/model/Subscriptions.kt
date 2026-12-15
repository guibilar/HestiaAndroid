package com.guibilar.financeinsights.core.model

import kotlinx.serialization.Serializable

/** What the user decided about a recurring payment. New: not looked at yet. */
@Serializable
enum class SubscriptionDecision { New, Tracked, Ignored }

/**
 * A recurring payment that Finance found, with what the user decided about it (`GET /api/subscriptions`, the
 * Subscriptions module of Hestia.Api).
 */
@Serializable
data class Subscription(
    /** Stable for the same merchant and cadence: the id in the URLs. */
    val id: String,
    /** The merchant as Finance names it ("NETFLIX.COM"). */
    val merchant: String,
    /** The name that the user gave it, else the merchant. */
    val name: String,
    val cadence: RecurringCadence,
    val amount: Double,
    val variableAmount: Boolean = false,
    val lastDate: String,
    val nextDate: String,
    val monthlyCost: Double,
    val yearlyCost: Double,
    val paymentStatus: RecurringStatus = RecurringStatus.Active,
    val category: CategoryReference? = null,
    val priceChange: PriceChange? = null,
    val decision: SubscriptionDecision = SubscriptionDecision.New,
    /** A reminder (an alert) this many days before each charge; null for none. */
    val remindDaysBefore: Int? = null,
    val notes: String? = null,
) {
    val stopped get() = paymentStatus == RecurringStatus.Stopped
}

/** The New ones first, then Tracked, then Ignored; the stopped ones last in each group. */
@Serializable
data class SubscriptionList(
    val items: List<Subscription> = emptyList(),
    /** What the tracked subscriptions that are not stopped cost a month. */
    val trackedMonthly: Double = 0.0,
    val trackedYearly: Double = 0.0,
    /** The payments to look at: New and not stopped. */
    val newCount: Int = 0,
) {
    val toReview get() = items.filter { !it.stopped && it.decision == SubscriptionDecision.New }
    val tracked get() = items.filter { !it.stopped && it.decision == SubscriptionDecision.Tracked }
    val ignored get() = items.filter { !it.stopped && it.decision == SubscriptionDecision.Ignored }
    val stopped get() = items.filter { it.stopped }
}

/** `PUT /api/subscriptions/{id}`: Tracked or Ignored. To go back to New, the app deletes the decision. */
@Serializable
data class SubscriptionInput(
    val decision: SubscriptionDecision,
    /** At most [MAX_NAME] characters; null: the merchant. */
    val name: String? = null,
    /** 0 to [MAX_REMIND_DAYS]; null: no reminder. */
    val remindDaysBefore: Int? = null,
    /** At most [MAX_NOTES] characters. */
    val notes: String? = null,
) {
    companion object {
        const val MAX_NAME = 100
        const val MAX_NOTES = 1000
        const val MAX_REMIND_DAYS = 60
    }
}
