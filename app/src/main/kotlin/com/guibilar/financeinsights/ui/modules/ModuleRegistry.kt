package com.guibilar.financeinsights.ui.modules

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.ui.graphics.vector.ImageVector
import com.guibilar.financeinsights.documents.DocumentsRoute
import com.guibilar.financeinsights.home.HomeRoute
import com.guibilar.financeinsights.inbox.InboxRoute
import com.guibilar.financeinsights.calendar.CalendarRoute
import com.guibilar.financeinsights.journal.JournalRoute
import com.guibilar.financeinsights.people.PeopleRoute
import com.guibilar.financeinsights.tasks.TasksRoute
import com.guibilar.financeinsights.ui.MoneyHomeRoute

/**
 * A module of the app: its name and icon on the Modules page, and the route of its home ([route]).
 */
data class HestiaModule(
    val id: String,
    val name: String,
    val description: String,
    val icon: ImageVector,
    val route: Any,
)

/** The modules, in the order the Modules page shows them. The web app lists the same modules (`module-registry.ts`). */
val MODULES = listOf(
    HestiaModule(
        id = "money",
        name = "Money",
        description = "Spending, budgets and net worth",
        icon = Icons.Outlined.AccountBalanceWallet,
        route = MoneyHomeRoute,
    ),
    HestiaModule(
        id = "documents",
        name = "Documents",
        description = "Papers, receipts and their expiry dates",
        icon = Icons.Outlined.Description,
        route = DocumentsRoute,
    ),
    HestiaModule(
        id = "home",
        name = "Home",
        description = "What you own, and the jobs that keep it working",
        icon = Icons.Outlined.Home,
        route = HomeRoute,
    ),
    HestiaModule(
        id = "people",
        name = "People",
        description = "Birthdays, gifts and lent items",
        icon = Icons.Outlined.Group,
        route = PeopleRoute,
    ),
    HestiaModule(
        id = "inbox",
        name = "Inbox",
        description = "Quick notes, to sort later",
        icon = Icons.Outlined.Inbox,
        route = InboxRoute,
    ),
    HestiaModule(
        id = "calendar",
        name = "Calendar",
        description = "Events, birthdays and every date at home",
        icon = Icons.Outlined.CalendarMonth,
        route = CalendarRoute(),
    ),
    HestiaModule(
        id = "journal",
        name = "Journal",
        description = "A few lines a day, and \"On this day\"",
        icon = Icons.Outlined.Book,
        route = JournalRoute(),
    ),
    HestiaModule(
        id = "tasks",
        name = "Tasks",
        description = "To-dos and regular maintenance",
        icon = Icons.Outlined.CheckBox,
        route = TasksRoute(),
    ),
)
