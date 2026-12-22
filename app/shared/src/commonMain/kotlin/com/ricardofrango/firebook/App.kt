package com.ricardofrango.firebook

import com.ricardofrango.firebook.presentation.offline.LocalOpenVisitConclusion
import com.ricardofrango.firebook.presentation.visit.VisitConcludeViewModel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.ricardofrango.firebook.presentation.changepassword.ChangePasswordScreen
import com.ricardofrango.firebook.presentation.account.AccountScreen
import com.ricardofrango.firebook.presentation.theme.ThemeSettings
import androidx.compose.foundation.isSystemInDarkTheme
import com.ricardofrango.firebook.presentation.main.MainShell
import com.ricardofrango.firebook.presentation.main.MainTab
import com.ricardofrango.firebook.presentation.main.NavTransitions
import com.ricardofrango.firebook.presentation.main.TabScreen
import com.ricardofrango.firebook.presentation.account.LogoutBlockedDialog
import com.ricardofrango.firebook.presentation.account.LogoutErrorDialog
import com.ricardofrango.firebook.presentation.components.LocalWideLayout
import androidx.navigation.NavBackStackEntry
import com.ricardofrango.firebook.presentation.extinguisher.ExtinguisherDetailsScreen
import com.ricardofrango.firebook.presentation.extinguisher.ExtinguisherDetailsViewModel
import com.ricardofrango.firebook.presentation.extinguisherform.ExtinguisherFormScreen
import com.ricardofrango.firebook.presentation.extinguishers.ExtinguishersScreen
import com.ricardofrango.firebook.presentation.extinguishers.ExtinguishersViewModel
import com.ricardofrango.firebook.planning.domain.PlanningView
import com.ricardofrango.firebook.presentation.account.AccountButton
import com.ricardofrango.firebook.presentation.account.AccountViewModel
import com.ricardofrango.firebook.presentation.dueextinguishers.DueExtinguishersScreen
import com.ricardofrango.firebook.presentation.home.HomeActions
import com.ricardofrango.firebook.presentation.planning.PlanningScreen
import com.ricardofrango.firebook.presentation.userform.UserFormScreen
import com.ricardofrango.firebook.presentation.users.UsersScreen
import com.ricardofrango.firebook.presentation.users.UsersViewModel
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ricardofrango.firebook.presentation.theme.EnvironmentColors
import com.ricardofrango.firebook.presentation.theme.FireBookTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.presentation.app.AppUiState
import com.ricardofrango.firebook.presentation.app.AppViewModel
import com.ricardofrango.firebook.presentation.comingsoon.ComingSoonScreen
import com.ricardofrango.firebook.presentation.home.HomeScreen
import com.ricardofrango.firebook.credentials.PasswordSaveHost
import com.ricardofrango.firebook.presentation.login.LoginScreen
import firebook.app.shared.generated.resources.Res
import firebook.app.shared.generated.resources.login_forgot_password
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ricardofrango.firebook.presentation.customer.CustomerDetailsScreen
import com.ricardofrango.firebook.presentation.customer.CustomerDetailsViewModel
import com.ricardofrango.firebook.presentation.customerform.CustomerFormScreen
import com.ricardofrango.firebook.presentation.customers.CustomersScreen
import com.ricardofrango.firebook.presentation.customers.CustomersViewModel
import com.ricardofrango.firebook.presentation.installation.InstallationDetailsScreen
import com.ricardofrango.firebook.presentation.installation.InstallationDetailsViewModel
import com.ricardofrango.firebook.presentation.installation.InstallationReportsScreen
import com.ricardofrango.firebook.presentation.installationform.InstallationFormScreen
import com.ricardofrango.firebook.presentation.visit.VisitConcludeScreen
import com.ricardofrango.firebook.presentation.visit.VisitRecordPanel
import com.ricardofrango.firebook.presentation.visit.VisitRecordScreen
import com.ricardofrango.firebook.presentation.visit.VisitRecordViewModel
import com.ricardofrango.firebook.presentation.visit.VisitReviewScreen
import com.ricardofrango.firebook.presentation.visit.VisitReviewViewModel
import com.ricardofrango.firebook.presentation.visit.VisitValidationScreen
import com.ricardofrango.firebook.presentation.visit.VisitScreen
import com.ricardofrango.firebook.presentation.visit.VisitStartScreen
import com.ricardofrango.firebook.presentation.visit.VisitUiState
import com.ricardofrango.firebook.presentation.visit.VisitViewModel
import org.koin.core.parameter.parametersOf
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import com.ricardofrango.firebook.navigation.BindBrowserNavigation
import androidx.navigation.NavController
import org.jetbrains.compose.resources.stringResource
import com.ricardofrango.firebook.presentation.offline.LocalOpenSync
import com.ricardofrango.firebook.presentation.offline.OfflineNoticeSlot
import com.ricardofrango.firebook.presentation.offline.OfflineSyncScreenSlot
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

// Each route's serial name is its address on the web ("#cliente/<id>"), see BindBrowserNavigation
@Serializable
@SerialName("login")
private data object LoginRoute

// Temporary: shows ComingSoonScreen until FOUND-005 (forgot password)
@Serializable
@SerialName("recuperar-palavra-passe")
private data object ForgotPasswordRoute

@Serializable
@SerialName("inicio")
private data object HomeRoute

@Serializable
@SerialName("utilizadores")
private data object UsersRoute

/** "Planeamento", on [view] ("month", "overdue", or "unscheduled"; the dashboard cards open each one). */
@Serializable
@SerialName("planeamento")
private data class PlanningRoute(val view: String = PlanningView.MONTH.id)

@Serializable
@SerialName("extintores-a-vencer")
private data object DueExtinguishersRoute

/** New user when [userId] is null; otherwise edits that user, taken from the list it was opened from. */
@Serializable
@SerialName("utilizador")
private data class UserFormRoute(val userId: String? = null)

@Serializable
@SerialName("alterar-palavra-passe")
private data object ChangePasswordRoute

@Serializable
@SerialName("conta")
private data object AccountRoute

@Serializable
@SerialName("clientes")
private data object CustomersRoute

@Serializable
@SerialName("cliente")
private data class CustomerRoute(val id: String)

/** New customer when [customerId] is null (opened from the list); otherwise edits it (opened from its details). */
@Serializable
@SerialName("cliente-formulario")
private data class CustomerFormRoute(val customerId: String? = null)

@Serializable
@SerialName("instalacao")
private data class InstallationRoute(val id: String)

/** New installation for [customerId] when [installationId] is null (opened from the customer); otherwise edits it. */
@Serializable
@SerialName("instalacao-formulario")
private data class InstallationFormRoute(val customerId: String, val installationId: String? = null)

/** "Ver todos" in the installation's "Relatórios": every report of [installationId]. */
@Serializable
@SerialName("instalacao-relatorios")
private data class InstallationReportsRoute(val installationId: String)

@Serializable
@SerialName("extintores")
private data class ExtinguishersRoute(val installationId: String)

@Serializable
@SerialName("extintor")
private data class ExtinguisherRoute(val id: String)

/**
 * New extinguisher in [installationId] when [extinguisherId] is null (opened from the list, the installation, or
 * "Substituir", which passes [replacesId]); otherwise edits it (opened from its details).
 */
@Serializable
@SerialName("extintor-formulario")
private data class ExtinguisherFormRoute(val installationId: String, val extinguisherId: String? = null, val replacesId: String? = null)

/** "Iniciar manutenção" on [installationId]: the totals by operation, then the workshop and contacts. */
@Serializable
@SerialName("manutencao-iniciar")
private data class VisitStartRoute(val installationId: String)

/** A maintenance visit: its extinguishers, and on wide screens the one being verified beside them. */
@Serializable
@SerialName("manutencao")
private data class VisitRoute(val id: String)

/** One extinguisher of a visit, a step at a time (phones, or opened from "Concluir manutenção"). */
@Serializable
@SerialName("manutencao-extintor")
private data class VisitRecordRoute(val visitId: String, val extinguisherId: String)

@Serializable
@SerialName("manutencao-concluir")
private data class VisitConcludeRoute(val visitId: String)

/** "Sincronização" (Android only): the sync status, the changes waiting on the device and the conflicts. */
@Serializable
@SerialName("sincronizacao")
private data object SyncRoute

/** "Validação de manutenções": the visits awaiting validation, for coordinators and administrators. */
@Serializable
@SerialName("validacao")
private data object VisitValidationRoute

/** A submitted visit under review, where it is corrected and validated. */
@Serializable
@SerialName("validacao-manutencao")
private data class VisitReviewRoute(val visitId: String)

/**
 * Root of the app on Android, iOS, and the web. Platform entry points call [initKoin] first.
 *
 * Shows login when there is no session, the change password screen while the user has a temporary password,
 * and the signed-in screens otherwise. Each of these has its own navigation and ViewModels, which are discarded
 * when the app moves to another (logout, a refresh the server rejects), so no data of an old session remains.
 */
@Composable
fun App() {
    // "Aparência" in "A minha conta": applies at once, on every screen
    val theme by koinInject<ThemeSettings>().choice.collectAsStateWithLifecycle()
    FireBookTheme(darkTheme = theme.isDark(isSystemInDarkTheme())) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val viewModel = koinViewModel<AppViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val environment = koinInject<AppConfig>().environment
            // Once for the whole app, so it is seen whatever screen is showing
            OfflineNoticeSlot()
            // Saves the password after login or a change, with the platform password manager
            PasswordSaveHost()

            // Screens handle the bottom insets themselves (keyboard, navigation bar)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            ) {
                if (environment != Environment.PROD) EnvironmentBanner(environment)
                Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                    when (val state = uiState) {
                        AppUiState.SignedOut -> key(state) { WithOwnViewModels { SignedOutNavigation() } }
                        AppUiState.PasswordChangeRequired -> key(state) { WithOwnViewModels { ChangePasswordScreen(forced = true) } }
                        // Not keyed on the state: learning that the user is an administrator only adds a menu
                        is AppUiState.SignedIn -> key(AppUiState.SignedIn::class) {
                            WithOwnViewModels {
                                SignedInNavigation(
                                    isAdministrator = state.isAdministrator,
                                    canManageCustomers = state.canManageCustomers,
                                    canManageExtinguishers = state.canManageExtinguishers,
                                    canDoMaintenance = state.canDoMaintenance,
                                    canValidateVisits = state.canValidateVisits,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedOutNavigation() {
    val navController = rememberNavController()
    val transitions = remember { NavTransitions() }
    NavHost(
        navController = navController,
        startDestination = LoginRoute,
        enterTransition = transitions.enter,
        exitTransition = transitions.exit,
        popEnterTransition = transitions.popEnter,
        popExitTransition = transitions.popExit,
    ) {
        composable<LoginRoute> {
            LoginScreen(
                onForgotPassword = { navController.navigate(ForgotPasswordRoute) },
            )
        }
        composable<ForgotPasswordRoute> {
            ComingSoonScreen(stringResource(Res.string.login_forgot_password), onBack = navController::popBackStack)
        }
    }
    BindBrowserNavigation(navController)
}

/** The signed-in app: home, "Clientes", and "Utilizadores" for administrators, inside the navigation shell. */
@Composable
private fun SignedInNavigation(
    isAdministrator: Boolean,
    canManageCustomers: Boolean,
    canManageExtinguishers: Boolean,
    canDoMaintenance: Boolean,
    canValidateVisits: Boolean,
) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination
    // An extinguisher opened from the validation review belongs to the dashboard, not to the customers
    val openedFromReview = destination?.hasRoute<VisitRecordRoute>() == true &&
        navController.previousBackStackEntry?.destination?.hasRoute<VisitReviewRoute>() == true
    val selectedTab = when {
        destination?.hasRoute<UsersRoute>() == true || destination?.hasRoute<UserFormRoute>() == true -> MainTab.USERS
        destination?.hasRoute<VisitValidationRoute>() == true || destination?.hasRoute<VisitReviewRoute>() == true || openedFromReview -> MainTab.HOME
        destination?.isCustomersSection() == true -> MainTab.CUSTOMERS
        destination?.hasRoute<PlanningRoute>() == true -> MainTab.PLANNING
        destination?.hasRoute<HomeRoute>() == true || destination?.hasRoute<DueExtinguishersRoute>() == true -> MainTab.HOME
        else -> null
    }
    val tabs = if (isAdministrator) MainTab.entries.toList() else listOf(MainTab.HOME, MainTab.CUSTOMERS, MainTab.PLANNING)
    val onSelect: (MainTab) -> Unit = { tab ->
        val route: Any = when (tab) {
            MainTab.HOME -> HomeRoute
            MainTab.CUSTOMERS -> CustomersRoute
            MainTab.PLANNING -> PlanningRoute()
            MainTab.USERS -> UsersRoute
        }
        navController.navigate(route) {
            // Each section starts on its first screen, not where it was left
            popUpTo(navController.graph.findStartDestination().id)
            launchSingleTop = true
        }
    }

    // The avatar opening "A minha conta": in the rail on wide screens, in the home toolbar on phones
    val accountViewModel = koinViewModel<AccountViewModel>()
    val account by accountViewModel.user.collectAsStateWithLifecycle()
    val logoutBlocked by accountViewModel.logoutBlocked.collectAsStateWithLifecycle()
    val logoutError by accountViewModel.logoutError.collectAsStateWithLifecycle()
    val onOpenAccount = { navController.navigate(AccountRoute) { launchSingleTop = true } }
    // Changes made offline wait on the device: logout is refused until they are sent
    logoutBlocked?.let { blocked ->
        LogoutBlockedDialog(blocked, onSendNow = { accountViewModel.sendNow() }, onDismiss = accountViewModel::dismissLogoutBlocked)
    }
    // Logout needs the server: with no connection the session stays
    logoutError?.let { LogoutErrorDialog(it, onDismiss = accountViewModel::dismissLogoutBlocked) }
    MainShell(
        selectedTab = selectedTab,
        tabs = tabs,
        onSelect = onSelect,
        account = { AccountButton(account, onOpenAccount) },
    ) {
        val wide = LocalWideLayout.current
        val transitions = remember(wide) {
            NavTransitions { from, to ->
                // Switching sections in the navigation bar or rail does not slide
                (from.isTab() && to.isTab()) ||
                    // On wide screens the forms are side panels that slide in by themselves over the page behind
                    (wide && (from.isSidePanel() || to.isSidePanel()))
            }
        }
        CompositionLocalProvider(
            LocalOpenSync provides { navController.navigate(SyncRoute) },
            LocalOpenVisitConclusion provides { visitId -> navController.navigate(VisitConcludeRoute(visitId)) },
        ) {
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                enterTransition = transitions.enter,
                exitTransition = transitions.exit,
                popEnterTransition = transitions.popEnter,
                popExitTransition = transitions.popExit,
            ) {
                // On phones each tab screen carries the bottom bar, so it slides with the screen
                composable<HomeRoute> {
                    TabScreen(MainTab.HOME, tabs, onSelect) {
                        HomeScreen(
                            viewModel = koinViewModel(),
                            account = account,
                            actions = HomeActions(
                                onOpenPlanning = { view ->
                                    // The tab on that view: a new listing, not the one kept from earlier
                                    navController.navigate(PlanningRoute(view.id)) {
                                        popUpTo(navController.graph.findStartDestination().id)
                                        launchSingleTop = true
                                    }
                                },
                                onOpenDueExtinguishers = { navController.navigate(DueExtinguishersRoute) },
                                onOpenValidation = { navController.navigate(VisitValidationRoute) },
                                onOpenInstallation = { navController.navigate(InstallationRoute(it)) },
                                onOpenAccount = onOpenAccount,
                                onStartOfflineVisit = { navController.navigate(VisitStartRoute(it)) },
                            ),
                        )
                    }
                }
                composable<PlanningRoute> { planningEntry ->
                    val view = PlanningView.entries.firstOrNull { it.id == planningEntry.toRoute<PlanningRoute>().view } ?: PlanningView.MONTH
                    TabScreen(MainTab.PLANNING, tabs, onSelect) {
                        PlanningScreen(
                            viewModel = koinViewModel { parametersOf(view) },
                            onOpenInstallation = { navController.navigate(InstallationRoute(it)) },
                        )
                    }
                }
                composable<DueExtinguishersRoute> {
                    DueExtinguishersScreen(
                        viewModel = koinViewModel { parametersOf(account) },
                        onBack = { navController.popBackStack() },
                        onOpenExtinguisher = { navController.navigate(ExtinguisherRoute(it)) },
                    )
                }
                composable<UsersRoute> {
                    TabScreen(MainTab.USERS, tabs, onSelect) {
                        UsersScreen(
                            viewModel = koinViewModel(),
                            onCreate = { navController.navigate(UserFormRoute()) },
                            onEdit = { navController.navigate(UserFormRoute(it.id)) },
                        )
                    }
                }
                composable<UserFormRoute> { formEntry ->
                    val route = formEntry.toRoute<UserFormRoute>()
                    // The list's ViewModel: the form edits its users, reloads it, and shows it behind the side panel
                    val usersEntry = navController.rememberEntry<UsersRoute>(formEntry) ?: return@composable GoBack(navController)
                    val usersViewModel = koinViewModel<UsersViewModel>(viewModelStoreOwner = usersEntry)
                    val editing = route.userId?.let(usersViewModel::user)
                    if (route.userId != null && editing == null) {
                        // The list no longer has this user (for example after the app was restored); go back to it
                        LaunchedEffect(Unit) { navController.popBackStack() }
                    } else {
                        UserFormScreen(
                            editing = editing,
                            onClose = { navController.popBackStack() },
                            onUsersChanged = { usersViewModel.load(quietly = true) },
                            background = { UsersScreen(usersViewModel, onCreate = {}, onEdit = {}) },
                        )
                    }
                }
                composable<SyncRoute> { OfflineSyncScreenSlot(onBack = { navController.popBackStack() }) }
            composable<ChangePasswordRoute> { ChangePasswordScreen(forced = false, onBack = { navController.popBackStack() }) }
                composable<AccountRoute> {
                    AccountScreen(
                        viewModel = accountViewModel,
                        onBack = { navController.popBackStack() },
                        onChangePassword = { navController.navigate(ChangePasswordRoute) },
                    )
                }
                composable<CustomersRoute> {
                    TabScreen(MainTab.CUSTOMERS, tabs, onSelect) {
                        CustomersScreen(
                            viewModel = koinViewModel(),
                            canEdit = canManageCustomers,
                            onOpen = { navController.navigate(CustomerRoute(it.id)) },
                            onCreate = { navController.navigate(CustomerFormRoute()) },
                        )
                    }
                }
                composable<CustomerRoute> { customerEntry ->
                    val id = customerEntry.toRoute<CustomerRoute>().id
                    CustomerDetailsScreen(
                        viewModel = koinViewModel { parametersOf(id) },
                        canEdit = canManageCustomers,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(CustomerFormRoute(id)) },
                        onOpenInstallation = { navController.navigate(InstallationRoute(it.id)) },
                        onCreateInstallation = { navController.navigate(InstallationFormRoute(id)) },
                    )
                }
                composable<CustomerFormRoute> { formEntry ->
                    val customerId = formEntry.toRoute<CustomerFormRoute>().customerId
                    if (customerId == null) {
                        // From the list: shown behind the side panel; a new customer then opens its details
                        val listEntry = navController.rememberEntry<CustomersRoute>(formEntry) ?: return@composable GoBack(navController)
                        val listViewModel = koinViewModel<CustomersViewModel>(viewModelStoreOwner = listEntry)
                        var created by remember { mutableStateOf<String?>(null) }
                        CustomerFormScreen(
                            editing = null,
                            onClose = {
                                val newId = created
                                if (newId == null) {
                                    navController.popBackStack()
                                } else {
                                    navController.navigate(CustomerRoute(newId)) { popUpTo<CustomerFormRoute> { inclusive = true } }
                                }
                            },
                            onSaved = { created = it.id },
                            background = { CustomersScreen(listViewModel, canManageCustomers, onOpen = {}, onCreate = {}) },
                        )
                    } else {
                        val detailsEntry = navController.rememberEntry<CustomerRoute>(formEntry) ?: return@composable GoBack(navController)
                        val detailsViewModel = koinViewModel<CustomerDetailsViewModel>(viewModelStoreOwner = detailsEntry) { parametersOf(customerId) }
                        val editing = detailsViewModel.customer
                        if (editing == null) {
                            LaunchedEffect(Unit) { navController.popBackStack() }
                        } else {
                            CustomerFormScreen(
                                editing = editing,
                                onClose = { navController.popBackStack() },
                                onSaved = { detailsViewModel.refresh(quietly = true) },
                                background = { CustomerDetailsScreen(detailsViewModel, canManageCustomers, {}, {}, {}, {}) },
                            )
                        }
                    }
                }
                composable<InstallationRoute> { installationEntry ->
                    val id = installationEntry.toRoute<InstallationRoute>().id
                    val viewModel = koinViewModel<InstallationDetailsViewModel> { parametersOf(id) }
                    InstallationDetailsScreen(
                        viewModel = viewModel,
                        canEdit = canManageCustomers,
                        canManageExtinguishers = canManageExtinguishers,
                        onBack = { navController.popBackStack() },
                        onEdit = { viewModel.installation?.let { navController.navigate(InstallationFormRoute(it.customerId, id)) } },
                        // Opens a new screen even when coming from that customer, so "back" retraces every step
                        onOpenCustomer = { navController.navigate(CustomerRoute(it)) },
                        onOpenExtinguishers = { navController.navigate(ExtinguishersRoute(id)) },
                        onOpenExtinguisher = { navController.navigate(ExtinguisherRoute(it)) },
                        onCreateExtinguisher = { navController.navigate(ExtinguisherFormRoute(id)) },
                        canDoMaintenance = canDoMaintenance,
                        onStartMaintenance = { navController.navigate(VisitStartRoute(id)) },
                        onOpenReports = { navController.navigate(InstallationReportsRoute(id)) },
                    )
                }
                composable<InstallationReportsRoute> { reportsEntry ->
                    // The list is the installation's own, kept with its details while they are open
                    val installationEntry = navController.rememberEntry<InstallationRoute>(reportsEntry) ?: return@composable GoBack(navController)
                    val installationViewModel = koinViewModel<InstallationDetailsViewModel>(viewModelStoreOwner = installationEntry) {
                        parametersOf(reportsEntry.toRoute<InstallationReportsRoute>().installationId)
                    }
                    InstallationReportsScreen(installationViewModel, onBack = { navController.popBackStack() })
                }
                composable<VisitStartRoute> { startEntry ->
                    val installationId = startEntry.toRoute<VisitStartRoute>().installationId
                    VisitStartScreen(
                        viewModel = koinViewModel { parametersOf(installationId) },
                        technicianName = account?.name,
                        onBack = { navController.popBackStack() },
                        // The visit replaces the preparation, so "back" from it returns to the installation
                        onOpened = { visitId -> navController.navigate(VisitRoute(visitId)) { popUpTo<VisitStartRoute> { inclusive = true } } },
                    )
                }
                composable<VisitRoute> { visitEntry ->
                    val visitId = visitEntry.toRoute<VisitRoute>().id
                    val visitViewModel = koinViewModel<VisitViewModel> { parametersOf(visitId) }
                    VisitScreen(
                        viewModel = visitViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenExtinguisher = { navController.navigate(VisitRecordRoute(visitId, it)) },
                        onConclude = { navController.navigate(VisitConcludeRoute(visitId)) },
                        recordPanel = { extinguisherId, onDone ->
                            // One ViewModel per extinguisher, kept with the visit's screen while it is open
                            val recordViewModel = koinViewModel<VisitRecordViewModel>(key = "visit-record-$extinguisherId") { parametersOf(visitId, extinguisherId, canValidateVisits) }
                            val visitState by visitViewModel.uiState.collectAsStateWithLifecycle()
                            LaunchedEffect(recordViewModel) { recordViewModel.onSaved = visitViewModel::show }
                            LaunchedEffect(recordViewModel, visitState) { (visitState as? VisitUiState.Content)?.visit?.let(recordViewModel::visitChanged) }
                            VisitRecordPanel(recordViewModel, onDone)
                        },
                    )
                }
                composable<VisitRecordRoute> { recordEntry ->
                    val route = recordEntry.toRoute<VisitRecordRoute>()
                    val recordViewModel = koinViewModel<VisitRecordViewModel> { parametersOf(route.visitId, route.extinguisherId, canValidateVisits) }
                    // The list, "Concluir manutenção", or the review behind it show each save at once, without waiting to be shown again
                    val listEntry = navController.rememberEntry<VisitRoute>(recordEntry)
                    val concludeEntry = navController.rememberEntry<VisitConcludeRoute>(recordEntry)
                    val reviewEntry = navController.rememberEntry<VisitReviewRoute>(recordEntry)
                    val listViewModel = listEntry?.let { koinViewModel<VisitViewModel>(viewModelStoreOwner = it) { parametersOf(route.visitId) } }
                    val concludeViewModel = concludeEntry?.let { koinViewModel<VisitConcludeViewModel>(viewModelStoreOwner = it) { parametersOf(route.visitId) } }
                    val reviewViewModel = reviewEntry?.let { koinViewModel<VisitReviewViewModel>(viewModelStoreOwner = it) { parametersOf(route.visitId) } }
                    LaunchedEffect(recordViewModel, listViewModel, concludeViewModel, reviewViewModel) {
                        recordViewModel.onSaved = { visit ->
                            listViewModel?.show(visit)
                            concludeViewModel?.show(visit)
                            reviewViewModel?.show(visit)
                        }
                    }
                    VisitRecordScreen(
                        viewModel = recordViewModel,
                        onBack = { navController.popBackStack() },
                        // The next one replaces this one, so "back" returns to the list rather than through each extinguisher
                        onNext = { next -> navController.navigate(VisitRecordRoute(route.visitId, next)) { popUpTo<VisitRecordRoute> { inclusive = true } } },
                        onBackToList = { navController.popBackStack() },
                    )
                }
                composable<VisitValidationRoute> {
                    VisitValidationScreen(
                        viewModel = koinViewModel(),
                        onBack = { navController.popBackStack() },
                        onOpen = { navController.navigate(VisitReviewRoute(it)) },
                    )
                }
                composable<VisitReviewRoute> { reviewEntry ->
                    val visitId = reviewEntry.toRoute<VisitReviewRoute>().visitId
                    VisitReviewScreen(
                        viewModel = koinViewModel { parametersOf(visitId) },
                        onBack = { navController.popBackStack() },
                        onOpenExtinguisher = { navController.navigate(VisitRecordRoute(visitId, it)) },
                    )
                }
                composable<VisitConcludeRoute> { concludeEntry ->
                    val visitId = concludeEntry.toRoute<VisitConcludeRoute>().visitId
                    VisitConcludeScreen(
                        viewModel = koinViewModel { parametersOf(visitId) },
                        onBack = { navController.popBackStack() },
                        onOpenExtinguisher = { navController.navigate(VisitRecordRoute(visitId, it)) },
                        onBackToPlanning = {
                            navController.navigate(PlanningRoute()) {
                                popUpTo(navController.graph.findStartDestination().id)
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable<InstallationFormRoute> { formEntry ->
                    val route = formEntry.toRoute<InstallationFormRoute>()
                    if (route.installationId == null) {
                        val customerEntry = navController.rememberEntry<CustomerRoute>(formEntry) ?: return@composable GoBack(navController)
                        val customerViewModel = koinViewModel<CustomerDetailsViewModel>(viewModelStoreOwner = customerEntry) { parametersOf(route.customerId) }
                        InstallationFormScreen(
                            customerId = route.customerId,
                            customerName = customerViewModel.customer?.name.orEmpty(),
                            editing = null,
                            onClose = { navController.popBackStack() },
                            onSaved = { customerViewModel.refresh(quietly = true) },
                            background = { CustomerDetailsScreen(customerViewModel, canManageCustomers, {}, {}, {}, {}) },
                        )
                    } else {
                        val installationEntry = navController.rememberEntry<InstallationRoute>(formEntry) ?: return@composable GoBack(navController)
                        val installationViewModel = koinViewModel<InstallationDetailsViewModel>(viewModelStoreOwner = installationEntry) {
                            parametersOf(route.installationId)
                        }
                        val editing = installationViewModel.installation
                        if (editing == null) {
                            LaunchedEffect(Unit) { navController.popBackStack() }
                        } else {
                            InstallationFormScreen(
                                customerId = route.customerId,
                                customerName = editing.customerName,
                                editing = editing,
                                onClose = { navController.popBackStack() },
                                onSaved = { installationViewModel.refresh(quietly = true) },
                                background = { InstallationDetailsScreen(installationViewModel, canManageCustomers, canManageExtinguishers, {}, {}, {}, {}, {}, {}) },
                            )
                        }
                    }
                }
                composable<ExtinguishersRoute> { listEntry ->
                    val installationId = listEntry.toRoute<ExtinguishersRoute>().installationId
                    ExtinguishersScreen(
                        viewModel = koinViewModel { parametersOf(installationId) },
                        canEdit = canManageExtinguishers,
                        onBack = { navController.popBackStack() },
                        onOpen = { navController.navigate(ExtinguisherRoute(it.id)) },
                        onCreate = { navController.navigate(ExtinguisherFormRoute(installationId)) },
                    )
                }
                composable<ExtinguisherRoute> { extinguisherEntry ->
                    val id = extinguisherEntry.toRoute<ExtinguisherRoute>().id
                    val viewModel = koinViewModel<ExtinguisherDetailsViewModel> { parametersOf(id) }
                    ExtinguisherDetailsScreen(
                        viewModel = viewModel,
                        canEdit = canManageExtinguishers,
                        onBack = { navController.popBackStack() },
                        onEdit = { viewModel.extinguisher?.let { navController.navigate(ExtinguisherFormRoute(it.installation.id, id)) } },
                        onOpenInstallation = { navController.navigate(InstallationRoute(it)) },
                        onOpenExtinguisher = { navController.navigate(ExtinguisherRoute(it)) },
                        onCreateReplacement = {
                            viewModel.extinguisher?.let { navController.navigate(ExtinguisherFormRoute(it.installation.id, replacesId = id)) }
                        },
                    )
                }
                composable<ExtinguisherFormRoute> { formEntry ->
                    val route = formEntry.toRoute<ExtinguisherFormRoute>()
                    // The screen it was opened from: its ViewModel is refreshed after saving and it shows behind the side panel
                    val previous = remember(formEntry) { navController.previousBackStackEntry }
                    val destination = previous?.destination
                    when {
                        previous != null && destination?.hasRoute<ExtinguisherRoute>() == true -> {
                            val detailsId = previous.toRoute<ExtinguisherRoute>().id
                            val detailsViewModel = koinViewModel<ExtinguisherDetailsViewModel>(viewModelStoreOwner = previous) { parametersOf(detailsId) }
                            val editing = if (route.extinguisherId != null) detailsViewModel.extinguisher else null
                            if (route.extinguisherId != null && editing == null) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                ExtinguisherFormScreen(
                                    installationId = route.installationId,
                                    editing = editing,
                                    replacesId = route.replacesId,
                                    onClose = { navController.popBackStack() },
                                    onSaved = { detailsViewModel.refresh(quietly = true) },
                                    background = { ExtinguisherDetailsScreen(detailsViewModel, canManageExtinguishers, {}, {}, {}, {}, {}) },
                                )
                            }
                        }
                        previous != null && destination?.hasRoute<ExtinguishersRoute>() == true -> {
                            val listViewModel = koinViewModel<ExtinguishersViewModel>(viewModelStoreOwner = previous) { parametersOf(route.installationId) }
                            ExtinguisherFormScreen(
                                installationId = route.installationId,
                                editing = null,
                                replacesId = null,
                                onClose = { navController.popBackStack() },
                                onSaved = { listViewModel.refresh(quietly = true) },
                                background = { ExtinguishersScreen(listViewModel, canManageExtinguishers, {}, {}, {}) },
                            )
                        }
                        previous != null && destination?.hasRoute<InstallationRoute>() == true -> {
                            val installationViewModel = koinViewModel<InstallationDetailsViewModel>(viewModelStoreOwner = previous) { parametersOf(route.installationId) }
                            ExtinguisherFormScreen(
                                installationId = route.installationId,
                                editing = null,
                                replacesId = null,
                                onClose = { navController.popBackStack() },
                                onSaved = { installationViewModel.refresh(quietly = true) },
                                background = { InstallationDetailsScreen(installationViewModel, canManageCustomers, canManageExtinguishers, {}, {}, {}, {}, {}, {}) },
                            )
                        }
                        else -> LaunchedEffect(Unit) { navController.popBackStack() }
                    }
                }
            }
        }
        BindBrowserNavigation(navController)
    }
}

private fun NavBackStackEntry.isTab() =
    destination.hasRoute<HomeRoute>() || destination.hasRoute<CustomersRoute>() || destination.hasRoute<PlanningRoute>() ||
        destination.hasRoute<UsersRoute>()

/** Forms shown as a side panel on wide screens. */
private fun NavBackStackEntry.isSidePanel() =
    destination.hasRoute<UserFormRoute>() || destination.hasRoute<CustomerFormRoute>() || destination.hasRoute<InstallationFormRoute>() ||
        destination.hasRoute<ExtinguisherFormRoute>()

private fun androidx.navigation.NavDestination.isCustomersSection() =
    hasRoute<CustomersRoute>() || hasRoute<CustomerRoute>() || hasRoute<CustomerFormRoute>() ||
        hasRoute<InstallationRoute>() || hasRoute<InstallationFormRoute>() || hasRoute<InstallationReportsRoute>() ||
        hasRoute<ExtinguishersRoute>() || hasRoute<ExtinguisherRoute>() || hasRoute<ExtinguisherFormRoute>() ||
        hasRoute<VisitStartRoute>() || hasRoute<VisitRoute>() || hasRoute<VisitRecordRoute>() || hasRoute<VisitConcludeRoute>()

/**
 * The back stack entry of the screen a form was opened from, or null when it is not in the stack (for example when the
 * form's web address was opened directly).
 */
@Composable
private inline fun <reified T : Any> NavController.rememberEntry(formEntry: NavBackStackEntry): NavBackStackEntry? =
    remember(formEntry) { runCatching { getBackStackEntry<T>() }.getOrNull() }

/** Leaves a screen that cannot be shown, such as a form whose screen behind it is missing. */
@Composable
private fun GoBack(navController: NavController) {
    LaunchedEffect(Unit) { if (!navController.popBackStack()) navController.navigate(HomeRoute) }
}

/**
 * Gives [content] its own ViewModel store, cleared when it leaves the screen, so the ViewModels of one part of
 * the app (for example the signed-in screens) do not outlive it.
 */
@Composable
private fun WithOwnViewModels(content: @Composable () -> Unit) {
    val owner = remember {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) { content() }
}

/** Shows the environment name in dev and stg builds, so they are not mistaken for prod. Not shown in prod. */
@Composable
private fun EnvironmentBanner(environment: Environment) {
    val (background, content) = when (environment) {
        Environment.STG -> EnvironmentColors.Stg to EnvironmentColors.OnStg
        else -> EnvironmentColors.Dev to EnvironmentColors.OnDev
    }
    Text(
        text = environment.id.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp),
        color = content,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .padding(vertical = 4.dp),
    )
}
