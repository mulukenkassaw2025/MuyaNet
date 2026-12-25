package com.muyanet.app.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LockPerson
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.NavHostController
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.User
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.data.repository.AuthState
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.auth.AuthEntryScreen
import com.muyanet.app.ui.auth.AuthFormScreen
import com.muyanet.app.ui.auth.AuthMode
import com.muyanet.app.ui.admin.AdminHomeShell
import com.muyanet.app.ui.components.BottomNavTab
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.FullScreenLoadingState
import com.muyanet.app.ui.components.MuyaNetBottomBar
import com.muyanet.app.ui.customer.CustomerFavoritesScreen
import com.muyanet.app.ui.customer.CustomerHomeScreen
import com.muyanet.app.ui.customer.TechnicianDirectoryScreen
import com.muyanet.app.ui.notifications.NotificationScreen
import com.muyanet.app.ui.profile.AdminProfileScreen
import com.muyanet.app.ui.profile.AccountProfileScreen
import com.muyanet.app.ui.technician.TechnicianAvailabilityScreen
import com.muyanet.app.ui.technician.TechnicianDashboardScreen
import com.muyanet.app.ui.technician.TechnicianPortfolioScreen
import com.muyanet.app.ui.technician.TechnicianProfileScreen
import com.muyanet.app.ui.technician.TechnicianVerificationScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private object CustomerTabRoute {
    const val Home = "customer/tab/home"
    const val Explore = "customer/tab/explore"
    const val Favorites = "customer/tab/favorites"
    const val Profile = "customer/tab/profile"
    const val ExploreWithCategory = "$Explore?categoryId={categoryId}"
    const val CategoryIdArgument = "categoryId"
}

private object TechnicianTabRoute {
    const val Dashboard = "technician/tab/dashboard"
    const val Availability = "technician/tab/availability"
    const val Portfolio = "technician/tab/portfolio"
    const val Notifications = "technician/tab/notifications"
    const val Account = "technician/tab/account"
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController(),
    authRepository: AuthRepository = remember { AuthRepository() },
    technicianRepository: TechnicianRepository = remember { TechnicianRepository() },
    modifier: Modifier = Modifier
) {
    val authState by authRepository.authState.collectAsState()

    val goTo: (String) -> Unit = { route ->
        navController.navigate(route) { launchSingleTop = true }
    }
    val startCallbacks = Triple(
        { goTo(Screen.SignIn) },
        { goTo(Screen.RegisterCustomer) },
        { goTo(Screen.RegisterTechnician) }
    )

    LaunchedEffect(authState) {
        when (authState) {
            is AuthState.SignedIn -> {
                val user = (authState as AuthState.SignedIn).user
                val suspended = user.accountStatus == AccountStatus.SUSPENDED ||
                    user.accountStatus == AccountStatus.DEACTIVATED
                val current = navController.currentDestination?.route
                val target = when {
                    suspended -> Screen.Start
                    user.role == UserRole.TECHNICIAN &&
                        current !in setOf(
                            Screen.TechnicianProfileSetup,
                            Screen.TechnicianProfileEdit,
                            Screen.TechnicianAvailability,
                            Screen.TechnicianPortfolio,
                            Screen.TechnicianVerification,
                            Screen.Home
                        ) -> Screen.TechnicianProfileSetup
                    user.role == UserRole.TECHNICIAN -> current
                    else -> Screen.Home
                }
                if (target != null && current != target) {
                    navController.navigate(target) {
                        popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            AuthState.SignedOut -> {
                val current = navController.currentDestination?.route
                if (current in setOf(
                        Screen.Home,
                        Screen.TechnicianProfileSetup,
                        Screen.TechnicianProfileEdit,
                        Screen.TechnicianAvailability,
                        Screen.TechnicianPortfolio,
                        Screen.TechnicianVerification
                    )
                ) {
                    navController.navigate(Screen.Start) {
                        popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            AuthState.Loading, is AuthState.ProfileError -> Unit
        }
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Start,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        enterTransition = {
            fadeIn(animationSpec = tween(220)) +
                slideInHorizontally(animationSpec = tween(220)) { it / 12 }
        },
        exitTransition = {
            fadeOut(animationSpec = tween(180))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(220)) +
                slideInHorizontally(animationSpec = tween(220)) { -it / 12 }
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(180)) +
                slideOutHorizontally(animationSpec = tween(180)) { it / 12 }
        }
    ) {
        composable(Screen.Start) { StartScreen(authState, authRepository, startCallbacks) }
        composable(Screen.Home) {
            HomeScreen(
                authState = authState,
                authRepository = authRepository,
                technicianRepository = technicianRepository,
                onEditTechnicianProfile = { goTo(Screen.TechnicianProfileEdit) },
                onManageVerification = { goTo(Screen.TechnicianVerification) }
            )
        }
        composable(Screen.TechnicianProfileSetup) {
            TechnicianProfileDestination(
                authState = authState,
                authRepository = authRepository,
                technicianRepository = technicianRepository,
                returnHomeWhenComplete = true,
                onHome = {
                    navController.navigate(Screen.Home) {
                        popUpTo(Screen.TechnicianProfileSetup) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Screen.TechnicianProfileEdit) {
            TechnicianProfileDestination(
                authState = authState,
                authRepository = authRepository,
                technicianRepository = technicianRepository,
                returnHomeWhenComplete = false,
                onHome = { navController.navigateUp() }
            )
        }
        composable(Screen.TechnicianAvailability) {
            TechnicianAvailabilityDestination(
                authState = authState,
                authRepository = authRepository,
                technicianRepository = technicianRepository,
                onEditProfile = { goTo(Screen.TechnicianProfileEdit) },
                onHome = { navController.navigateUp() }
            )
        }
        composable(Screen.TechnicianPortfolio) {
            TechnicianPortfolioDestination(
                authState = authState,
                authRepository = authRepository,
                technicianRepository = technicianRepository,
                onHome = { navController.navigateUp() }
            )
        }
        composable(Screen.TechnicianVerification) {
            TechnicianVerificationDestination(
                authState = authState,
                authRepository = authRepository,
                technicianRepository = technicianRepository,
                onHome = { navController.navigateUp() }
            )
        }

        composable(Screen.SignIn) {
            AuthFormScreen(
                mode = AuthMode.SIGN_IN, role = null, authRepository = authRepository,
                onNavigate = { mode, role ->
                    navController.navigate(routeFor(mode, role)) { launchSingleTop = true }
                },
                onBack = navController::navigateUp
            )
        }
        composable(Screen.RegisterCustomer) {
            AuthFormScreen(
                mode = AuthMode.REGISTER, role = UserRole.CUSTOMER, authRepository = authRepository,
                onNavigate = { mode, role ->
                    navController.navigate(routeFor(mode, role)) { launchSingleTop = true }
                },
                onBack = navController::navigateUp
            )
        }
        composable(Screen.RegisterTechnician) {
            AuthFormScreen(
                mode = AuthMode.REGISTER, role = UserRole.TECHNICIAN, authRepository = authRepository,
                onNavigate = { mode, role ->
                    navController.navigate(routeFor(mode, role)) { launchSingleTop = true }
                },
                onBack = navController::navigateUp
            )
        }
        composable(Screen.PasswordReset) {
            AuthFormScreen(
                mode = AuthMode.PASSWORD_RESET, role = null, authRepository = authRepository,
                onNavigate = { mode, role ->
                    navController.navigate(routeFor(mode, role)) { launchSingleTop = true }
                },
                onBack = navController::navigateUp
            )
        }
    }
}

@Composable
private fun TechnicianVerificationDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    technicianRepository: TechnicianRepository,
    onHome: () -> Unit
) {
    when (authState) {
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.TECHNICIAN) {
                TechnicianVerificationScreen(
                    user = user,
                    repository = technicianRepository,
                    onHome = onHome,
                    onSignOut = authRepository::signOut
                )
            } else {
                IssueScreen(
                    title = "Technician account required",
                    message = "Sign in with a technician account to submit verification documents.",
                    onSignOut = authRepository::signOut
                )
            }
        }
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        AuthState.Loading, AuthState.SignedOut -> FullScreenLoadingState(
            message = "Checking your account…"
        )
    }
}

@Composable
private fun TechnicianPortfolioDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    technicianRepository: TechnicianRepository,
    onHome: () -> Unit
) {
    when (authState) {
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.TECHNICIAN) {
                TechnicianPortfolioScreen(
                    user = user,
                    repository = technicianRepository,
                    onHome = onHome,
                    onSignOut = authRepository::signOut
                )
            } else {
                IssueScreen(
                    title = "Technician account required",
                    message = "Sign in with a technician account to manage a portfolio.",
                    onSignOut = authRepository::signOut
                )
            }
        }
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        AuthState.Loading, AuthState.SignedOut -> FullScreenLoadingState(
            message = "Checking your account…"
        )
    }
}

@Composable
private fun TechnicianAvailabilityDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    technicianRepository: TechnicianRepository,
    onEditProfile: () -> Unit,
    onHome: () -> Unit
) {
    when (authState) {
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.TECHNICIAN) {
                TechnicianAvailabilityScreen(
                    user = user,
                    repository = technicianRepository,
                    onEditProfile = onEditProfile,
                    onHome = onHome,
                    onSignOut = authRepository::signOut
                )
            } else {
                IssueScreen(
                    title = "Technician account required",
                    message = "Sign in with a technician account to manage availability.",
                    onSignOut = authRepository::signOut
                )
            }
        }
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        AuthState.Loading, AuthState.SignedOut -> FullScreenLoadingState(
            message = "Checking your account…"
        )
    }
}

@Composable
private fun TechnicianProfileDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    technicianRepository: TechnicianRepository,
    returnHomeWhenComplete: Boolean,
    onHome: () -> Unit
) {
    when (authState) {
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.TECHNICIAN) {
                TechnicianProfileScreen(
                    user = user,
                    repository = technicianRepository,
                    returnHomeWhenComplete = returnHomeWhenComplete,
                    onHome = onHome,
                    onSignOut = authRepository::signOut
                )
            } else {
                IssueScreen(
                    title = "Technician account required",
                    message = "Sign in with a technician account to edit this profile.",
                    onSignOut = authRepository::signOut
                )
            }
        }
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        AuthState.Loading, AuthState.SignedOut -> FullScreenLoadingState(
            message = "Checking your account…"
        )
    }
}

private fun routeFor(mode: AuthMode, role: UserRole?): String = when (mode) {
    AuthMode.SIGN_IN -> Screen.SignIn
    AuthMode.PASSWORD_RESET -> Screen.PasswordReset
    AuthMode.REGISTER -> if (role == UserRole.TECHNICIAN) Screen.RegisterTechnician
    else Screen.RegisterCustomer
}

@Composable
private fun StartScreen(
    authState: AuthState,
    authRepository: AuthRepository,
    callbacks: Triple<() -> Unit, () -> Unit, () -> Unit>
) {
    when (authState) {
        AuthState.Loading -> FullScreenLoadingState(
            message = "Checking your account…"
        )
        AuthState.SignedOut -> AuthEntryScreen(
            onSignIn = callbacks.first,
            onRegisterCustomer = callbacks.second,
            onRegisterTechnician = callbacks.third
        )
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.accountStatus == AccountStatus.SUSPENDED ||
                user.accountStatus == AccountStatus.DEACTIVATED
            ) {
                IssueScreen(
                    title = "Account unavailable",
                    message = "This account is currently ${user.accountStatus.name.lowercase()}. Contact support for help.",
                    onSignOut = authRepository::signOut
                )
            } else {
                FullScreenLoadingState(
                    message = "Opening your account…"
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    authState: AuthState,
    authRepository: AuthRepository,
    technicianRepository: TechnicianRepository,
    onEditTechnicianProfile: () -> Unit = {},
    onManageVerification: () -> Unit = {}
) {
    when (authState) {
        is AuthState.SignedIn -> {
            val user = authState.user
            when (user.role) {
                UserRole.TECHNICIAN -> TechnicianHomeShell(
                    user = user,
                    repository = technicianRepository,
                    authRepository = authRepository,
                    onEditTechnicianProfile = onEditTechnicianProfile,
                    onManageVerification = onManageVerification,
                    onSignOut = authRepository::signOut
                )
                UserRole.CUSTOMER -> CustomerHomeShell(
                    user = user,
                    repository = technicianRepository,
                    authRepository = authRepository,
                    onSignOut = authRepository::signOut
                )
                UserRole.ADMIN -> AdminHomeShell(
                    user = user,
                    repository = technicianRepository,
                    authRepository = authRepository,
                    onSignOut = authRepository::signOut
                )
            }
        }
        AuthState.Loading -> FullScreenLoadingState(message = "Loading…")
        else -> Unit
    }
}

@Composable
private fun TechnicianHomeShell(
    user: User,
    repository: TechnicianRepository,
    authRepository: AuthRepository,
    onEditTechnicianProfile: () -> Unit,
    onManageVerification: () -> Unit,
    onSignOut: () -> Unit
) {
    val tabNavController = rememberNavController()
    val backStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var unreadNotificationCount by remember(user.uid) { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val couldNotLoadNotifications = stringResource(R.string.could_not_load_notifications)

    LaunchedEffect(user.uid, currentRoute) {
        if (currentRoute == null || currentRoute == TechnicianTabRoute.Notifications) {
            return@LaunchedEffect
        }
        try {
            unreadNotificationCount = repository.loadNotifications(user).count { !it.isRead }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            snackbarHostState.showSnackbar(
                error.message ?: couldNotLoadNotifications
            )
        }
    }

    val tabs = listOf(
        BottomNavTab(
            route = TechnicianTabRoute.Dashboard,
            label = stringResource(R.string.dashboard),
            selectedIcon = Icons.Rounded.Dashboard,
            unselectedIcon = Icons.Outlined.Dashboard
        ),
        BottomNavTab(
            route = TechnicianTabRoute.Availability,
            label = stringResource(R.string.schedule),
            selectedIcon = Icons.Rounded.Schedule,
            unselectedIcon = Icons.Outlined.Schedule
        ),
        BottomNavTab(
            route = TechnicianTabRoute.Portfolio,
            label = stringResource(R.string.portfolio),
            selectedIcon = Icons.Rounded.PhotoLibrary,
            unselectedIcon = Icons.Outlined.PhotoLibrary
        ),
        BottomNavTab(
            route = TechnicianTabRoute.Notifications,
            label = "Alerts",
            selectedIcon = Icons.Rounded.Notifications,
            unselectedIcon = Icons.Outlined.Notifications,
            badgeCount = unreadNotificationCount
        ),
        BottomNavTab(
            route = TechnicianTabRoute.Account,
            label = stringResource(R.string.profile),
            selectedIcon = Icons.Rounded.Person,
            unselectedIcon = Icons.Outlined.Person
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            MuyaNetBottomBar(
                tabs = tabs,
                currentRoute = currentRoute,
                onTabSelected = { tab -> navigateToTab(tabNavController, tab.route) }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = TechnicianTabRoute.Dashboard,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(140)) }
        ) {
            composable(TechnicianTabRoute.Dashboard) {
                TechnicianDashboardScreen(
                    user = user,
                    repository = repository,
                    onEditProfile = onEditTechnicianProfile,
                    onManageAvailability = {
                        navigateToTab(tabNavController, TechnicianTabRoute.Availability)
                    },
                    onManagePortfolio = {
                        navigateToTab(tabNavController, TechnicianTabRoute.Portfolio)
                    },
                    onManageVerification = onManageVerification,
                    onSignOut = onSignOut,
                    embeddedInBottomNav = true
                )
            }
            composable(TechnicianTabRoute.Availability) {
                TechnicianAvailabilityScreen(
                    user = user,
                    repository = repository,
                    onEditProfile = onEditTechnicianProfile,
                    onHome = { navigateToTab(tabNavController, TechnicianTabRoute.Dashboard) },
                    onSignOut = onSignOut,
                    embeddedInBottomNav = true
                )
            }
            composable(TechnicianTabRoute.Portfolio) {
                TechnicianPortfolioScreen(
                    user = user,
                    repository = repository,
                    onHome = { navigateToTab(tabNavController, TechnicianTabRoute.Dashboard) },
                    onSignOut = onSignOut,
                    embeddedInBottomNav = true
                )
            }
            composable(TechnicianTabRoute.Notifications) {
                NotificationScreen(
                    user = user,
                    repository = repository,
                    onUnreadCountChanged = { unreadNotificationCount = it },
                    modifier = Modifier.fillMaxSize()
                )
            }
            composable(TechnicianTabRoute.Account) {
                AccountProfileScreen(
                    user = user,
                    repository = repository,
                    authRepository = authRepository,
                    onSignOut = onSignOut,
                    onEditTechnicianProfile = onEditTechnicianProfile,
                    onManageVerification = onManageVerification
                )
            }
        }
    }
}

@Composable
private fun CustomerHomeShell(
    user: User,
    repository: TechnicianRepository,
    authRepository: AuthRepository,
    onSignOut: () -> Unit
) {
    val tabNavController = rememberNavController()
    var favoriteTechnicianUids by remember(user.uid) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var isFavoritesLoading by remember(user.uid) { mutableStateOf(true) }
    var favoriteLoadError by remember(user.uid) { mutableStateOf<String?>(null) }
    var favoriteActionError by remember(user.uid) { mutableStateOf<String?>(null) }
    var favoriteUpdatingUids by remember(user.uid) { mutableStateOf<Set<String>>(emptySet()) }
    val scope = rememberCoroutineScope()

    suspend fun reloadFavorites() {
        isFavoritesLoading = true
        favoriteLoadError = null
        try {
            favoriteTechnicianUids = repository.loadCustomerFavoriteTechnicianUids(user).toSet()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            favoriteLoadError = error.message ?: "Could not load your favorites."
        } finally {
            isFavoritesLoading = false
        }
    }

    LaunchedEffect(user.uid) {
        reloadFavorites()
    }

    val toggleFavorite: (String) -> Unit = { technicianUid ->
        if (technicianUid !in favoriteUpdatingUids && !isFavoritesLoading) {
            val shouldAdd = technicianUid !in favoriteTechnicianUids
            favoriteUpdatingUids = favoriteUpdatingUids + technicianUid
            favoriteActionError = null
            scope.launch {
                try {
                    if (shouldAdd) {
                        repository.addTechnicianFavorite(user, technicianUid)
                        favoriteTechnicianUids = favoriteTechnicianUids + technicianUid
                    } else {
                        repository.removeTechnicianFavorite(user, technicianUid)
                        favoriteTechnicianUids = favoriteTechnicianUids - technicianUid
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    favoriteActionError = error.message ?: "Could not update your favorites."
                } finally {
                    favoriteUpdatingUids = favoriteUpdatingUids - technicianUid
                }
            }
        }
    }

    val backStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val selectedTabRoute = when (currentRoute?.substringBefore("?")) {
        CustomerTabRoute.Explore -> CustomerTabRoute.Explore
        CustomerTabRoute.Home -> CustomerTabRoute.Home
        CustomerTabRoute.Favorites -> CustomerTabRoute.Favorites
        CustomerTabRoute.Profile -> CustomerTabRoute.Profile
        else -> currentRoute
    }

    val homeLabel = stringResource(R.string.home)
    val exploreLabel = stringResource(R.string.find_technician)
    val favoritesLabel = stringResource(R.string.favorites)
    val profileLabel = stringResource(R.string.profile)
    val tabs = listOf(
        BottomNavTab(
            route = CustomerTabRoute.Home,
            label = homeLabel,
            selectedIcon = Icons.Rounded.Home,
            unselectedIcon = Icons.Outlined.Home
        ),
        BottomNavTab(
            route = CustomerTabRoute.Explore,
            label = exploreLabel,
            selectedIcon = Icons.Rounded.Explore,
            unselectedIcon = Icons.Outlined.Explore
        ),
        BottomNavTab(
            route = CustomerTabRoute.Favorites,
            label = favoritesLabel,
            selectedIcon = Icons.Rounded.Favorite,
            unselectedIcon = Icons.Outlined.FavoriteBorder
        ),
        BottomNavTab(
            route = CustomerTabRoute.Profile,
            label = profileLabel,
            selectedIcon = Icons.Rounded.Person,
            unselectedIcon = Icons.Outlined.Person
        )
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            MuyaNetBottomBar(
                tabs = tabs,
                currentRoute = selectedTabRoute,
                onTabSelected = { tab -> navigateToTab(tabNavController, tab.route) }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = CustomerTabRoute.Home,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(140)) }
        ) {
            composable(CustomerTabRoute.Home) {
                CustomerHomeScreen(
                    user = user,
                    repository = repository,
                    onCategorySelected = { category ->
                        navigateToCustomerExplore(tabNavController, category.id)
                    },
                    onBrowseAllTechnicians = {
                        navigateToCustomerExplore(tabNavController)
                    },
                    onSignOut = onSignOut
                )
            }
            composable(
                route = CustomerTabRoute.ExploreWithCategory,
                arguments = listOf(
                    navArgument(CustomerTabRoute.CategoryIdArgument) {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                TechnicianDirectoryScreen(
                    user = user,
                    repository = repository,
                    favoriteTechnicianUids = favoriteTechnicianUids,
                    isFavoritesLoading = isFavoritesLoading,
                    favoriteUpdatingUids = favoriteUpdatingUids,
                    favoriteError = favoriteActionError,
                    onToggleFavorite = toggleFavorite,
                    initialCategoryId = entry.arguments?.getString(
                        CustomerTabRoute.CategoryIdArgument
                    ),
                    onNavigateBack = null
                )
            }
            composable(CustomerTabRoute.Favorites) {
                CustomerFavoritesScreen(
                    user = user,
                    repository = repository,
                    favoriteTechnicianUids = favoriteTechnicianUids,
                    isFavoritesLoading = isFavoritesLoading,
                    favoriteLoadError = favoriteLoadError,
                    favoriteUpdatingUids = favoriteUpdatingUids,
                    favoriteActionError = favoriteActionError,
                    onReloadFavorites = { scope.launch { reloadFavorites() } },
                    onToggleFavorite = toggleFavorite
                )
            }
            composable(CustomerTabRoute.Profile) {
                AccountProfileScreen(
                    user = user,
                    repository = repository,
                    authRepository = authRepository,
                    onSignOut = onSignOut
                )
            }
        }
    }
}

private fun navigateToCustomerExplore(
    navController: NavHostController,
    categoryId: String? = null
) {
    val route = if (categoryId == null) {
        CustomerTabRoute.Explore
    } else {
        "${CustomerTabRoute.Explore}?${CustomerTabRoute.CategoryIdArgument}=${Uri.encode(categoryId)}"
    }
    navController.navigate(route) {
        launchSingleTop = true
    }
}

private fun navigateToTab(
    navController: NavHostController,
    route: String
) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun IssueScreen(
    title: String,
    message: String,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            EmptyStateView(
                icon = Icons.Rounded.LockPerson,
                title = title,
                message = message,
                actionLabel = "Sign out",
                onAction = onSignOut
            )
        }
    }
}
