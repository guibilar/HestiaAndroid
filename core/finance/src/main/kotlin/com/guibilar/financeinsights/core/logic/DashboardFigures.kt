package com.guibilar.financeinsights.core.logic

import com.guibilar.financeinsights.core.model.Account
import com.guibilar.financeinsights.core.model.AccountType
import com.guibilar.financeinsights.core.model.RegisteredPlan

// Figures of the dashboard's cards. The headline tiles and what needs attention are not here: the server owns those
// rules, and the Money pages read them from GET /api/today and GET /api/alerts.

/** Investment accounts, and savings held in a registered plan, by balance. */
fun investments(accounts: List<Account>): List<Account> =
    accounts.filter { it.type == AccountType.Investment || it.plan != RegisteredPlan.None }
        .sortedByDescending { it.balance?.amount ?: 0.0 }

/** "Balance on Aug 31, 2026 · $5,300.00 in this year · $1,700.00 room left", under an investment's name. */
fun investmentLine(account: Account): String = buildList {
    add(account.balance?.let { "Balance on ${formatDay(it.date)}" } ?: "No balance yet")
    if (account.plan != RegisteredPlan.None) {
        add("${Money.format(account.depositedThisYear)} in this year")
        account.roomLeft?.let { add(if (it < 0) "over by ${Money.format(-it)}" else "${Money.format(it)} room left") }
    }
}.joinToString(" · ")
