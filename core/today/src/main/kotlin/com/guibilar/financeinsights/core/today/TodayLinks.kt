package com.guibilar.financeinsights.core.today

import java.net.URLDecoder

// The one place that turns the link of a Today card or an alert into a page of this app. The server sends web routes
// (the same links as the web app, for example "/money/budgets", "/money/rules#unsorted", "/money/transactions?id=<id>",
// "/documents/<id>", "/tasks?due=overdue" or "/home/items/<id>"), so both clients use one contract. Today (in :app) and the Money pages (in :feature:finance)
// both use this map, so it is here and not in one of them.

/** A finance page that a link leads to. Each Money page turns it into its route. */
enum class MoneyLink { Home, Transactions, Import, Budgets, NetWorth, Subscriptions, Review, Rules, Categories, Tags, Accounts, Investments, Goals }

/** A page of the app that a Today card or an alert opens. */
sealed interface TodayDestination {
    /**
     * A finance page (or the Money home). For [MoneyLink.Import], [importAccount] is the account to pick
     * ("/money/transactions?importAccount=<id>#import", T63); null picks as before.
     */
    data class Money(val link: MoneyLink, val importAccount: String? = null) : TodayDestination

    /** One transaction ("/money/transactions?id=<id>"), highlighted on its day and account. */
    data class Transaction(val id: String) : TodayDestination

    /** The Documents list. */
    data object Documents : TodayDestination

    /** One document. */
    data class Document(val id: String) : TodayDestination

    /** The Tasks screen. [overdueOnly] shows only the overdue tasks ("/tasks?due=overdue", T84). */
    data class Tasks(val overdueOnly: Boolean = false) : TodayDestination

    /** One task ("/tasks/<id>"): the Tasks screen with the task open. */
    data class Task(val id: String) : TodayDestination

    /** The Home screen ("/home", T88). */
    data object Home : TodayDestination

    /** One room ("/home/rooms/<id>"). */
    data class Room(val id: String) : TodayDestination

    /** One item ("/home/items/<id>"), for example a warranty that ends soon. */
    data class Item(val id: String) : TodayDestination

    /** The People screen ("/people", T92). */
    data object People : TodayDestination

    /** One person ("/people/<id>"): a reminder, a birthday, or a loan. */
    data class Person(val id: String) : TodayDestination

    /** The Journal ("/journal", T21), on [day] ("?day=yyyy-MM-dd") or today. */
    data class Journal(val day: String? = null) : TodayDestination

    /** The Inbox ("/inbox", T18): the notes to sort. */
    data object Inbox : TodayDestination

    /** The Calendar ("/calendar", T104), on [day] ("?day=yyyy-MM-dd"), or with the event [event] open ("?event=<id>"). */
    data class Calendar(val day: String? = null, val event: String? = null) : TodayDestination
}

/** The finance pages by their web path (under "/money"), as the web app names them (`money.routes.ts`). */
private val moneyPages = mapOf(
    "" to MoneyLink.Home,
    "dashboard" to MoneyLink.Home,
    "transactions" to MoneyLink.Transactions,
    "budgets" to MoneyLink.Budgets,
    "subscriptions" to MoneyLink.Subscriptions,
    "net-worth" to MoneyLink.NetWorth,
    "review" to MoneyLink.Review,
    "rules" to MoneyLink.Rules,
    "categories" to MoneyLink.Categories,
    "tags" to MoneyLink.Tags,
    "accounts" to MoneyLink.Accounts,
    // The GICs (the maturing and CDIC alerts link here, some with "?gic=<id>").
    "investments" to MoneyLink.Investments,
    "goals" to MoneyLink.Goals,
)

/** What an unknown link opens: the Money home. */
private val fallback = TodayDestination.Money(MoneyLink.Home)

/**
 * Where a card's [link] leads in this app; null when the card has no link (it then does not open anything).
 * A link that the app does not know, for example a page of a newer server, opens the Money home.
 */
fun todayDestination(link: String?): TodayDestination? {
    if (link.isNullOrBlank()) return null
    val fragment = link.substringAfter('#', missingDelimiterValue = "")
    val path = link.substringBefore('#').substringBefore('?').trimEnd('/')
    val query = link.substringBefore('#').substringAfter('?', missingDelimiterValue = "")
    // "/money/transactions?id=<id>": one transaction. The Transactions page checks the id (an id that is not a GUID
    // shows "does not exist").
    val transactionId = if (path == "/money/transactions") queryValue(query, "id") else null
    return when {
        transactionId != null -> TodayDestination.Transaction(transactionId)
        path == "/money" || path.startsWith("/money/") -> moneyDestination(path.removePrefix("/money").removePrefix("/"), fragment, query)
        path == "/documents" -> TodayDestination.Documents
        path.startsWith("/documents/") -> documentPage(path.removePrefix("/documents/"))
        path == "/tasks" -> TodayDestination.Tasks(overdueOnly = queryValue(query, "due") == "overdue")
        path.startsWith("/tasks/") -> taskPage(path.removePrefix("/tasks/"))
        path == "/home" || path.startsWith("/home/") -> homePage(path.removePrefix("/home").removePrefix("/"))
        path == "/people" || path.startsWith("/people/") -> peoplePage(path.removePrefix("/people").removePrefix("/"))
        path == "/journal" -> TodayDestination.Journal(queryValue(query, "day"))
        path == "/calendar" -> TodayDestination.Calendar(queryValue(query, "day"), queryValue(query, "event"))
        path == "/inbox" -> TodayDestination.Inbox
        // The Subscriptions module (renewal reminders, payments to review): its page is in Money.
        path == "/subscriptions" -> TodayDestination.Money(MoneyLink.Subscriptions)
        else -> fallback
    }
}

/** The first non-blank value of [name] in a query ("a=1&id=x"), decoded; null when there is none. */
private fun queryValue(query: String, name: String): String? =
    query.split('&').firstNotNullOfOrNull { part ->
        val key = part.substringBefore('=')
        val value = part.substringAfter('=', missingDelimiterValue = "")
        if (key == name) runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrNull()?.takeIf { it.isNotBlank() } else null
    }

private fun moneyDestination(page: String, fragment: String, query: String): TodayDestination.Money {
    val link = moneyPage(page, fragment)
    // "?importAccount=<id>#import": the import with that account picked (T63).
    val account = if (link == MoneyLink.Import) queryValue(query, IMPORT_ACCOUNT) else null
    return TodayDestination.Money(link, account)
}

/** The query value that picks the account of the import, as on the web (`IMPORT_ACCOUNT_KEY`). */
private const val IMPORT_ACCOUNT = "importAccount"

private fun moneyPage(page: String, fragment: String): MoneyLink {
    // "/money/transactions#import": the transactions, with the import open.
    if (page == "transactions" && fragment == "import") return MoneyLink.Import
    return moneyPages[page] ?: MoneyLink.Home
}

/** "/documents/<id>" opens the document; a deeper path (a page of a newer web app) opens the list. */
private fun documentPage(rest: String): TodayDestination =
    if (rest.isNotBlank() && '/' !in rest) TodayDestination.Document(rest) else TodayDestination.Documents

/** "/tasks/<id>" opens the task; a deeper path (a page of a newer web app) opens the Tasks screen. */
private fun taskPage(rest: String): TodayDestination =
    if (rest.isNotBlank() && '/' !in rest) TodayDestination.Task(rest) else TodayDestination.Tasks()

/**
 * "/home/rooms/<id>" opens the room and "/home/items/<id>" the item. "/home", "/home/items/new", and a path of a newer
 * web app open the Home screen.
 */
private fun homePage(rest: String): TodayDestination {
    val parts = rest.split('/')
    if (parts.size != 2 || parts[1].isBlank()) return TodayDestination.Home
    return when (parts[0]) {
        "rooms" -> TodayDestination.Room(parts[1])
        "items" -> if (parts[1] == "new") TodayDestination.Home else TodayDestination.Item(parts[1])
        else -> TodayDestination.Home
    }
}

/** "/people/<id>" opens the person; "/people", "/people/new", and a deeper path open the People screen. */
private fun peoplePage(rest: String): TodayDestination =
    if (rest.isNotBlank() && rest != "new" && '/' !in rest) TodayDestination.Person(rest) else TodayDestination.People
