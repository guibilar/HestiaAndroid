package com.guibilar.financeinsights.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.guibilar.financeinsights.BuildConfig
import com.guibilar.financeinsights.QuickAction
import com.guibilar.financeinsights.core.api.ApiClient
import com.guibilar.financeinsights.core.api.FinanceApi
import com.guibilar.financeinsights.core.tasks.TasksApi
import com.guibilar.financeinsights.core.today.AlertsApi
import com.guibilar.financeinsights.core.today.TodayApi
import com.guibilar.financeinsights.core.today.TodayDestination
import com.guibilar.financeinsights.core.today.todayDestination
import com.guibilar.financeinsights.data.AppPreferences
import com.guibilar.financeinsights.data.AuthState
import com.guibilar.financeinsights.data.FinancePreferences
import com.guibilar.financeinsights.data.Session
import com.guibilar.financeinsights.documents.DocumentRoute
import com.guibilar.financeinsights.documents.DocumentsRoute
import com.guibilar.financeinsights.documents.addDocument
import com.guibilar.financeinsights.documents.documentsGraph
import com.guibilar.financeinsights.documents.isDocumentsPage
import com.guibilar.financeinsights.documents.openDocument
import com.guibilar.financeinsights.documents.openDocuments
import com.guibilar.financeinsights.documents.ui.DocumentSource
import com.guibilar.financeinsights.home.HomeRoute
import com.guibilar.financeinsights.home.addItem
import com.guibilar.financeinsights.home.homeGraph
import com.guibilar.financeinsights.home.isHomePage
import com.guibilar.financeinsights.home.openHome
import com.guibilar.financeinsights.home.openHomeItem
import com.guibilar.financeinsights.home.openRoom
import com.guibilar.financeinsights.inbox.InboxRoute
import com.guibilar.financeinsights.inbox.inboxGraph
import com.guibilar.financeinsights.inbox.isInboxPage
import com.guibilar.financeinsights.inbox.openInbox
import com.guibilar.financeinsights.calendar.CalendarRoute
import com.guibilar.financeinsights.calendar.calendarGraph
import com.guibilar.financeinsights.calendar.isCalendarPage
import com.guibilar.financeinsights.calendar.openCalendar
import com.guibilar.financeinsights.inbox.InboxApi
import com.guibilar.financeinsights.inbox.InboxText
import com.guibilar.financeinsights.ui.transactions.TransactionPrefill
import com.guibilar.financeinsights.ui.transactions.TransactionPrefills
import com.guibilar.financeinsights.core.documents.DocumentsApi
import com.guibilar.financeinsights.core.documents.NewDocumentLink
import com.guibilar.financeinsights.Share
import com.guibilar.financeinsights.Shares
import com.guibilar.financeinsights.core.documents.UploadFile
import com.guibilar.financeinsights.people.importPeople
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.outlined.CalendarMonth
import com.guibilar.financeinsights.documents.AddDocumentRoute
import com.guibilar.financeinsights.home.ItemRoute
import com.guibilar.financeinsights.home.NewItemRoute
import com.guibilar.financeinsights.people.PersonRoute
import com.guibilar.financeinsights.people.PersonFormRoute
import com.guibilar.financeinsights.people.PeopleImportRoute
import com.guibilar.financeinsights.journal.JournalRoute
import com.guibilar.financeinsights.journal.isJournalPage
import com.guibilar.financeinsights.journal.journalGraph
import com.guibilar.financeinsights.journal.openJournal
import com.guibilar.financeinsights.people.PeopleRoute
import com.guibilar.financeinsights.people.addPerson
import com.guibilar.financeinsights.people.isPeoplePage
import com.guibilar.financeinsights.people.openPeople
import com.guibilar.financeinsights.people.openPerson
import com.guibilar.financeinsights.people.peopleGraph
import com.guibilar.financeinsights.notifications.AlertNotificationSettings
import com.guibilar.financeinsights.notifications.AlertNotifications
import com.guibilar.financeinsights.search.SearchScreen
import com.guibilar.financeinsights.search.SearchViewModel
import com.guibilar.financeinsights.security.AppLock
import com.guibilar.financeinsights.tasks.TasksRoute
import com.guibilar.financeinsights.tasks.addTask
import com.guibilar.financeinsights.tasks.isTasksPage
import com.guibilar.financeinsights.tasks.openTask
import com.guibilar.financeinsights.tasks.openTasks
import com.guibilar.financeinsights.tasks.tasksGraph
import com.guibilar.financeinsights.security.authenticate
import com.guibilar.financeinsights.security.canAuthenticate
import com.guibilar.financeinsights.timeline.TimelineScreen
import com.guibilar.financeinsights.timeline.TimelineViewModel
import com.guibilar.financeinsights.ui.common.MEDIUM_WIDTH
import com.guibilar.financeinsights.ui.common.windowWidth
import com.guibilar.financeinsights.ui.modules.MODULES
import com.guibilar.financeinsights.ui.modules.ModulesScreen
import com.guibilar.financeinsights.ui.settings.AccountSettingsScreen
import com.guibilar.financeinsights.ui.settings.AccountSettingsViewModel
import com.guibilar.financeinsights.ui.settings.AppSettingsScreen
import com.guibilar.financeinsights.ui.shell.CaptureActions
import com.guibilar.financeinsights.ui.shell.CaptureSheet
import com.guibilar.financeinsights.ui.signin.LockScreen
import com.guibilar.financeinsights.ui.signin.SignInScreen
import com.guibilar.financeinsights.ui.signin.UnreachableScreen
import com.guibilar.financeinsights.ui.today.TodayScreen
import com.guibilar.financeinsights.ui.today.TodayViewModel
import com.guibilar.financeinsights.ui.transactions.PickedFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable

// The app's pages: the five top-level pages (Today, Timeline, Capture, Modules, Search), the app's settings and the
// account. The finance pages and their routes are the finance module's (financeGraph), under Modules.

@Serializable
data object TodayRoute

@Serializable
data object TimelineRoute

@Serializable
data object ModulesRoute

@Serializable
data object SearchRoute

@Serializable
data object AccountSettingsRoute

@Serializable
data object AppSettingsRoute

/** Signed in or not decides what shows; signing out (or the session ending) brings back the sign-in screen. */
@Composable
fun FinanceRoot(
    session: Session,
    sharedStatement: MutableStateFlow<List<PickedFile>?> = MutableStateFlow(null),
    quickAction: MutableStateFlow<QuickAction?> = MutableStateFlow(null),
    lock: AppLock? = null,
    preferences: AppPreferences? = null,
    financePreferences: FinancePreferences? = null,
    /** The link of a tapped alert notification ("" for Today), until it is opened (T68). */
    alertLink: MutableStateFlow<String?> = MutableStateFlow(null),
    alertSettings: AlertNotificationSettings? = null,
) {
    val state by session.state.collectAsState()
    val locked = lock?.locked?.collectAsState()?.value == true
    val activity = LocalActivity.current as? FragmentActivity
    // The signed-in screens' saved state (tab, back stack, scroll, sheets and what was typed) is kept while the app
    // is locked, so unlocking returns to the same place; it is dropped on signing out.
    val saved = rememberSaveableStateHolder()
    when (val current = state) {
        AuthState.Checking -> {
            LaunchedEffect(Unit) { session.resume() }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        is AuthState.Unreachable -> UnreachableScreen(
            server = session.server.orEmpty(),
            message = current.message,
            onRetry = { session.resume() },
            onSignInInstead = session::signInInstead,
        )
        is AuthState.SignedOut -> {
            LaunchedEffect(Unit) { saved.removeState(SIGNED_IN_KEY) }
            SignInScreen(
                initialServer = session.server,
                initialUsername = session.lastUsername,
                initialMessage = current.reason,
                signIn = session::signIn,
            )
        }
        // Locked, nothing of the account shows; signed out or unreachable shows none anyway.
        // Without an activity that can ask for a fingerprint, it stays locked rather than showing the account.
        is AuthState.SignedIn -> if (locked && lock != null) {
            LockScreen(onUnlock = {
                if (activity == null) return@LockScreen
                if (canAuthenticate(activity)) {
                    authenticate(activity, "Unlock Hestia") { ok -> if (ok) lock.unlocked() }
                } else {
                    // The phone's screen lock was removed: nothing can confirm the owner, and the prompt would fail
                    // for good. The app lock goes off rather than locking its owner out.
                    preferences?.setLock(false)
                    lock.enabledChanged(false)
                }
            })
        } else {
            saved.SaveableStateProvider(SIGNED_IN_KEY) {
                MainScreen(
                    client = current.client,
                    canWrite = current.canWrite,
                    account = AccountInfo(current.username, session.server.orEmpty()),
                    onSignOut = { session.signOut() },
                    sharedStatement = sharedStatement,
                    quickAction = quickAction,
                    preferences = preferences,
                    financePreferences = financePreferences,
                    lock = lock,
                    alertLink = alertLink,
                    alertSettings = alertSettings,
                )
            }
        }
    }
}

private const val SIGNED_IN_KEY = "signed-in"

/** A top-level page in the bar (or the rail): [matches] says which pages belong to it. */
private data class TopLevel(
    val label: String,
    val icon: ImageVector,
    /** None for the + (Capture), which opens a sheet over the page instead of a page. */
    val route: Any?,
    val matches: (NavDestination) -> Boolean,
    /** Capture: the round action in the middle. */
    val action: Boolean = false,
)

// The Money, Documents, Tasks, Home, People, Inbox and Journal pages, the Timeline, the app's settings and the account
// open from Modules, so they show under it. The Calendar is a tab of its own.
private val topLevel = listOf(
    TopLevel("Today", Icons.Outlined.WbSunny, TodayRoute, { it.hasRoute<TodayRoute>() }),
    TopLevel("Calendar", Icons.Outlined.CalendarMonth, CalendarRoute(), { it.isCalendarPage() }),
    TopLevel("Add", Icons.Outlined.Add, null, { false }, action = true),
    TopLevel("Modules", Icons.Outlined.GridView, ModulesRoute, {
        it.hasRoute<ModulesRoute>() || it.isFinancePage() || it.isDocumentsPage() || it.isTasksPage() ||
            it.isHomePage() || it.isPeoplePage() || it.isJournalPage() || it.isInboxPage() || it.hasRoute<TimelineRoute>() ||
            it.hasRoute<AppSettingsRoute>() || it.hasRoute<AccountSettingsRoute>()
    }),
    TopLevel("Search", Icons.Outlined.Search, SearchRoute, { it.hasRoute<SearchRoute>() }),
)

/** The tab a page belongs to (its index in [topLevel]); the page transitions fade through between tabs. */
private fun tabOf(destination: NavDestination): Int = topLevel.indexOfFirst { it.matches(destination) }

/**
 * The pages that take the whole screen: one item and the forms. The bar slides away on them, so the page has the room
 * and the person's attention, and slides back on the lists.
 */
private fun NavDestination.isFocusedPage(): Boolean =
    hasRoute<DocumentRoute>() || hasRoute<AddDocumentRoute>() || hasRoute<ItemRoute>() || hasRoute<NewItemRoute>() ||
        hasRoute<PersonRoute>() || hasRoute<PersonFormRoute>() || hasRoute<PeopleImportRoute>() ||
        hasRoute<AppSettingsRoute>() || hasRoute<AccountSettingsRoute>()

/** Opens a top-level page as the bar does: each keeps its own back stack, and Back from it returns to Today. */
private fun NavHostController.openTab(route: Any, restore: Boolean = true) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = restore
    }
}

@Composable
fun MainScreen(
    client: ApiClient,
    account: AccountInfo,
    onSignOut: suspend () -> Unit,
    sharedStatement: MutableStateFlow<List<PickedFile>?> = MutableStateFlow(null),
    quickAction: MutableStateFlow<QuickAction?> = MutableStateFlow(null),
    preferences: AppPreferences? = null,
    lock: AppLock? = null,
    financePreferences: FinancePreferences? = null,
    /** False for a read-only user (T60): Capture, the Documents, Tasks and Home pages hide or disable their write actions. */
    canWrite: Boolean = true,
    alertLink: MutableStateFlow<String?> = MutableStateFlow(null),
    alertSettings: AlertNotificationSettings? = null,
) {
    // Each module makes its API from the signed-in client (the client keeps it, so it is the same object every time).
    val api: FinanceApi = client.api()
    val todayApi: TodayApi = client.api()
    val alertsApi: AlertsApi = client.api()
    val nav = rememberNavController()
    val context = LocalContext.current
    val entry by nav.currentBackStackEntryAsState()
    // Shared statements and quick actions (shortcut, widget, notifications, Capture) open their finance pages.
    val requests = rememberFinanceRequests(nav, sharedStatement, quickAction)
    // A Today card or an alert notification opens its page here, through the one link map (`todayDestination`).
    fun openDestination(destination: TodayDestination) {
        when (destination) {
            is TodayDestination.Money -> requests.open(nav, destination.link, destination.importAccount)
            is TodayDestination.Transaction -> nav.openTransaction(destination.id)
            TodayDestination.Documents -> nav.openDocuments()
            is TodayDestination.Document -> nav.openDocument(destination.id)
            is TodayDestination.Tasks -> nav.openTasks(destination.overdueOnly)
            is TodayDestination.Task -> nav.openTask(destination.id)
            TodayDestination.Home -> nav.openHome()
            is TodayDestination.Room -> nav.openRoom(destination.id)
            is TodayDestination.Item -> nav.openHomeItem(destination.id)
            TodayDestination.People -> nav.openPeople()
            is TodayDestination.Person -> nav.openPerson(destination.id)
            is TodayDestination.Journal -> nav.openJournal(destination.day)
            TodayDestination.Inbox -> nav.openInbox()
            is TodayDestination.Calendar -> nav.openCalendar(destination.day, destination.event)
        }
    }
    // T101, "Share to Hestia": each kind of share goes to its screen, which takes it from its flow once.
    val sharedNote = remember { MutableStateFlow<String?>(null) }
    val sharedFiles = remember { MutableStateFlow<List<UploadFile>?>(null) }
    val sharedIcs = remember { MutableStateFlow<String?>(null) }
    val sharedVCard = remember { MutableStateFlow<String?>(null) }
    var choosingPdf by remember { mutableStateOf<Share.Pdfs?>(null) }
    val share by Shares.pending.collectAsState()
    LaunchedEffect(share) {
        when (val shared = share) {
            null -> return@LaunchedEffect
            is Share.Text -> {
                sharedNote.value = shared.text
                nav.openInbox()
            }
            is Share.Files -> {
                sharedFiles.value = shared.files
                nav.addDocument()
            }
            is Share.Pdfs -> choosingPdf = shared
            is Share.Calendar -> {
                sharedIcs.value = shared.ics
                nav.openCalendar()
            }
            is Share.Contacts -> {
                sharedVCard.value = shared.vCard
                nav.importPeople()
            }
        }
        Shares.pending.value = null
    }
    choosingPdf?.let { pdfs ->
        val count = pdfs.documents.size
        AlertDialog(
            onDismissRequest = { choosingPdf = null },
            title = { Text(if (count == 1) "Keep or import this PDF?" else "Keep or import these $count PDFs?") },
            text = { Text("Keep it as a document (a receipt, a warranty, a bill), or import it as a bank statement.") },
            confirmButton = {
                TextButton(onClick = {
                    choosingPdf = null
                    sharedFiles.value = pdfs.documents
                    nav.addDocument()
                }) { Text("Keep as a document") }
            },
            dismissButton = {
                TextButton(onClick = {
                    choosingPdf = null
                    sharedStatement.value = pdfs.statements
                }) { Text("Import as a statement") }
            },
        )
    }
    // A tapped alert notification (T68): its page, or Today for an alert with no link (and for the summary).
    val pendingAlert by alertLink.collectAsState()
    LaunchedEffect(pendingAlert) {
        val link = pendingAlert ?: return@LaunchedEffect
        val destination = todayDestination(link)
        if (destination == null) nav.openTab(TodayRoute) else openDestination(destination)
        alertLink.value = null
    }
    // A transaction's documents in Money: the app joins the two feature modules here (D14).
    val financeDocuments = remember(nav, client, canWrite) { AppFinanceDocuments(nav, client, canWrite) }
    // A document's tasks: the same, for the Documents and Tasks modules (T84).
    val documentTasks = remember(nav, client, canWrite) { AppDocumentTasks(nav, client, canWrite) }
    // The Home module and the others (T88): a document's and a task's items, "Add to inventory" in Money, and what the
    // Home pages open and how they read photos.
    val documentItems = remember(nav, client, canWrite) { AppDocumentItems(nav, client, canWrite) }
    val taskItems = remember(nav, client) { AppTaskItems(nav, client) }
    val documentPeople = remember(nav, client, canWrite) { AppDocumentPeople(nav, client, canWrite) }
    val taskPeople = remember(nav, client) { AppTaskPeople(nav, client) }
    val financeHome = remember(nav, canWrite) { AppFinanceHome(nav, canWrite) }
    val financeTasks = remember(nav, client, canWrite) { AppFinanceTasks(nav, client, canWrite) }
    val homeHost = remember(nav) { AppHomeHost(nav) }
    // The People module (T92): its links open the pages of the other modules.
    val peopleHost = remember(nav, client) { AppPeopleHost(nav, client) }
    // A rail at the side on a wide screen (a tablet, an unfolded foldable, landscape); the bar below otherwise.
    val rail = windowWidth() >= MEDIUM_WIDTH
    var capturing by remember { mutableStateOf(false) }
    fun select(item: TopLevel, selected: Boolean) {
        val route = item.route
        if (route == null) {
            capturing = true
        } else if (!selected) {
            nav.openTab(route)
        } else if (entry?.destination?.hasRoute(route::class) == false) {
            // The item again, from a page under it: back to its first page. A Money page opened from Today has no
            // Modules page under it; the Modules page then opens fresh.
            if (!nav.popBackStack(route, inclusive = false)) nav.openTab(route, restore = false)
        }
    }
    if (capturing) {
        CaptureSheet(
            onDismiss = { capturing = false },
            canWrite = canWrite,
            actions = CaptureActions(
                onTask = { nav.addTask() },
                onItem = { nav.addItem() },
                onExpense = { quickAction.value = QuickAction.AddTransaction },
                onPhoto = { nav.addDocument(DocumentSource.Photos) },
                onScan = { nav.addDocument(DocumentSource.Scan) },
                onPerson = { nav.addPerson() },
                onJournal = { nav.openJournal() },
                onNote = { nav.openInbox() },
            ),
        )
    }
    val focused = entry?.destination?.isFocusedPage() == true
    val density = LocalDensity.current
    val transitions = remember(density) { PageTransitions(::tabOf, density) }
    Scaffold(
        bottomBar = {
            // Slides away on a focused page; its height shrinks with it, so the page below grows smoothly.
            AnimatedVisibility(
                visible = !rail && !focused,
                enter = expandVertically(tween(Motion.AXIS_MS, easing = Motion.EmphasizedDecelerate), expandFrom = Alignment.Top) +
                    fadeIn(tween(Motion.AXIS_MS)),
                exit = shrinkVertically(tween(Motion.AXIS_MS, easing = Motion.EmphasizedDecelerate), shrinkTowards = Alignment.Top) +
                    fadeOut(tween(Motion.OUT_MS)),
            ) {
                NavigationBar {
                    topLevel.forEach { item ->
                        val selected = entry?.destination?.let(item.matches) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { select(item, selected) },
                            icon = { TopLevelIcon(item) },
                            label = { Text(item.label, maxLines = 1, softWrap = false) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize()) {
            if (rail) {
                NavigationRail(Modifier.fillMaxHeight()) {
                    Spacer(Modifier.weight(1f))
                    topLevel.forEach { item ->
                        val selected = entry?.destination?.let(item.matches) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { select(item, selected) },
                            icon = { TopLevelIcon(item) },
                            label = { Text(item.label) },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
            // T75: the Money pages hide their write actions for a read-only user.
            CompositionLocalProvider(LocalFinanceCanWrite provides canWrite) {
                NavHost(
                    nav,
                    startDestination = TodayRoute,
                    modifier = Modifier.weight(1f),
                    enterTransition = transitions.enter,
                    exitTransition = transitions.exit,
                    popEnterTransition = transitions.popEnter,
                    popExitTransition = transitions.popExit,
                ) {
                    composable<TodayRoute> {
                        TodayScreen(
                            model = viewModel {
                                TodayViewModel(
                                    todayApi,
                                    // T106: a note jotted on Today goes to the Inbox; a task ticked there is done.
                                    saveNote = { text -> client.api<InboxApi>().add(InboxText(text)) },
                                    completeTask = { id -> client.api<TasksApi>().done(id) },
                                )
                            },
                            canWrite = canWrite,
                            modules = MODULES,
                            contentPadding = padding,
                            open = { openDestination(it) },
                            onRefresh = { alertSettings?.let { AlertNotifications.pollSoon(context, it) } },
                            userName = account.username.takeIf { canWrite },
                            openModule = { module ->
                                when (module.route) {
                                    MoneyHomeRoute -> nav.openMoneyHome()
                                    DocumentsRoute -> nav.openDocuments()
                                    is TasksRoute -> nav.openTasks()
                                    HomeRoute -> nav.openHome()
                                    PeopleRoute -> nav.openPeople()
                                    is JournalRoute -> nav.openJournal()
                                    InboxRoute -> nav.openInbox()
                                    is CalendarRoute -> nav.openCalendar()
                                    else -> nav.navigate(module.route)
                                }
                            },
                        )
                    }
                    composable<TimelineRoute> {
                        // T16: an entry opens its page through the one link map, as a Today item does.
                        TimelineScreen(
                            model = viewModel { TimelineViewModel(client.api()) },
                            contentPadding = padding,
                            open = { link -> todayDestination(link)?.let { openDestination(it) } },
                        )
                    }
                    composable<ModulesRoute> {
                        // The overdue count on the Tasks card (T86), loaded each time the page opens; none on a failure.
                        val overdue by produceState<Int?>(null, client) {
                            value = runCatching { client.api<TasksApi>().summary().overdue }.getOrNull()
                        }
                        ModulesScreen(
                            modules = MODULES,
                            account = account,
                            version = BuildConfig.VERSION_NAME,
                            contentPadding = padding,
                            open = { module -> nav.navigate(module.route) },
                            openSettings = { nav.navigate(AppSettingsRoute) },
                            openTimeline = { nav.navigate(TimelineRoute) },
                            openAccount = { nav.navigate(AccountSettingsRoute) },
                            badges = overdue?.takeIf { it > 0 }?.let { mapOf("tasks" to "$it overdue") }.orEmpty(),
                        )
                    }
                    composable<SearchRoute> {
                        // T17: a hit opens its page through the one link map, as a Timeline entry does.
                        SearchScreen(
                            model = viewModel { SearchViewModel(client.api()) },
                            contentPadding = padding,
                            open = { link -> todayDestination(link)?.let { openDestination(it) } },
                        )
                    }
                    financeGraph(
                        nav = nav,
                        api = api,
                        alerts = alertsApi,
                        today = todayApi,
                        account = account,
                        onSignOut = onSignOut,
                        contentPadding = padding,
                        requests = requests,
                        amountsHidden = preferences?.hideAmounts,
                        setAmountsHidden = preferences?.let { it::setHideAmounts },
                        documents = financeDocuments,
                        home = financeHome,
                        tasks = financeTasks,
                    )
                    documentsGraph(
                        nav = nav,
                        client = client,
                        contentPadding = padding,
                        openTransaction = { id -> nav.openTransaction(id) },
                        canWrite = canWrite,
                        tasks = documentTasks,
                        items = documentItems,
                        people = documentPeople,
                        // T100: "Add as a transaction" on a receipt: the add sheet filled in, then the receipt links to it.
                        addTransaction = { documentId, description, amount, date ->
                            TransactionPrefills.pending.value = TransactionPrefill(
                                description = description,
                                amount = amount,
                                date = date?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() },
                                onAdded = { transactionId ->
                                    runCatching {
                                        client.api<DocumentsApi>().addLink(documentId, NewDocumentLink.transaction(transactionId))
                                    }
                                },
                            )
                            quickAction.value = QuickAction.AddTransaction
                        },
                        sharedFiles = sharedFiles,
                    )
                    tasksGraph(
                        nav = nav,
                        client = client,
                        contentPadding = padding,
                        // A linked document opens over the tasks, so Back returns to the task.
                        openDocument = { id -> nav.navigate(DocumentRoute(id)) },
                        openTransaction = { id -> nav.openTransaction(id) },
                        canWrite = canWrite,
                        items = taskItems,
                        people = taskPeople,
                    )
                    homeGraph(
                        nav = nav,
                        client = client,
                        contentPadding = padding,
                        host = homeHost,
                        canWrite = canWrite,
                    )
                    peopleGraph(
                        nav = nav,
                        client = client,
                        contentPadding = padding,
                        host = peopleHost,
                        canWrite = canWrite,
                        sharedVCard = sharedVCard,
                    )
                    inboxGraph(nav = nav, client = client, contentPadding = padding, canWrite = canWrite, openDocument = { nav.openDocument(it) }, sharedNote = sharedNote)
                    journalGraph(
                        nav = nav,
                        client = client,
                        contentPadding = padding,
                        canWrite = canWrite,
                    )
                    calendarGraph(
                        nav = nav,
                        client = client,
                        contentPadding = padding,
                        canWrite = canWrite,
                        // Another module's item opens its page through the one link map, as a Today item does.
                        onOpenLink = { link -> todayDestination(link)?.let { openDestination(it) } },
                        sharedIcs = sharedIcs,
                    )
                    composable<AppSettingsRoute> {
                        if (preferences != null && financePreferences != null) {
                            AppSettingsScreen(
                                preferences, financePreferences, lock, padding, onBack = { nav.popBackStack() },
                                alertSettings = alertSettings,
                            )
                        }
                    }
                    composable<AccountSettingsRoute> {
                        AccountSettingsScreen(
                            viewModel { AccountSettingsViewModel(client.auth, client.api<AlertsApi>()) }, account, onSignOut, padding,
                            canWrite = canWrite, onBack = { nav.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

/** An item's icon; Capture's sits in a round, filled button, as in the design. */
@Composable
private fun TopLevelIcon(item: TopLevel) {
    if (item.action) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, null, tint = MaterialTheme.colorScheme.onPrimary)
        }
    } else {
        Icon(item.icon, null)
    }
}
