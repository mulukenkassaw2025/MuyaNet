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
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LockPerson
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
import com.muyanet.app.ui.admin.AdminDashboardScreen
import com.muyanet.app.ui.admin.AdminReviewModerationScreen
import com.muyanet.app.ui.admin.AdminServiceCategoryManagementScreen
import com.muyanet.app.ui.admin.AdminTechnicianVerificationScreen
import com.muyanet.app.ui.admin.AdminUserManagementScreen
import com.muyanet.app.ui.components.BottomNavTab
import com.muyanet.app.ui.components.EmptyStateView
import com.muyanet.app.ui.components.FullScreenLoadingState
import com.muyanet.app.ui.components.MuyaNetBottomBar
import com.muyanet.app.ui.customer.CustomerFavoritesScreen
import com.muyanet.app.ui.customer.CustomerHomeScreen
import com.muyanet.app.ui.customer.TechnicianDirectoryScreen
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
    const val Explore = "customer/tab/explore"
    const val Favorites = "customer/tab/favorites"
    const val Account = "customer/tab/account"
    const val Directory = "customer/directory"
    const val DirectoryWithCategory = "$Directory?categoryId={categoryId}"
    const val CategoryIdArgument = "categoryId"
}

private object TechnicianTabRoute {
    const val Dashboard = "technician/tab/dashboard"
    const val Availability = "technician/tab/availability"
    const val Portfolio = "technician/tab/portfolio"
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
                    user.role == UserRole.ADMIN &&
                        current in setOf(
                            Screen.AdminReviews,
                            Screen.AdminAccount,
                            Screen.AdminUsers,
                            Screen.AdminTechnicianVerification,
                            Screen.AdminServiceCategories
                        ) -> current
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
                        Screen.TechnicianVerification,
                        Screen.AdminReviews,
                        Screen.AdminAccount,
                        Screen.AdminUsers,
                        Screen.AdminTechnicianVerification,
                        Screen.AdminServiceCategories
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
                onOpenAdminReviews = { goTo(Screen.AdminReviews) },
                onOpenAdminUsers = { goTo(Screen.AdminUsers) },
                onOpenAdminVerification = { goTo(Screen.AdminTechnicianVerification) },
                onOpenAdminServiceCategories = { goTo(Screen.AdminServiceCategories) },
                onOpenAdminAccount = { goTo(Screen.AdminAccount) },
                onEditTechnicianProfile = { goTo(Screen.TechnicianProfileEdit) },
                onManageAvailability = { goTo(Screen.TechnicianAvailability) },
                onManagePortfolio = { goTo(Screen.TechnicianPortfolio) },
                onManageVerification = { goTo(Screen.TechnicianVerification) }
            )
        }
        composable(Screen.AdminReviews) {
            AdminReviewModerationDestination(
                authState = authState,
                authRepository = authRepository,
                repository = technicianRepository,
                callbacks = startCallbacks,
                onNavigateBack = navController::navigateUp
            )
        }
        composable(Screen.AdminAccount) {
            AdminAccountDestination(
                authState = authState,
                authRepository = authRepository,
                repository = technicianRepository,
                callbacks = startCallbacks,
                onNavigateBack = navController::navigateUp
            )
        }
        composable(Screen.AdminUsers) {
            AdminUserManagementDestination(
                authState = authState,
                authRepository = authRepository,
                repository = technicianRepository,
                callbacks = startCallbacks,
                onNavigateBack = navController::navigateUp
            )
        }
        composable(Screen.AdminTechnicianVerification) {
            AdminTechnicianVerificationDestination(
                authState = authState,
                authRepository = authRepository,
                repository = technicianRepository,
                callbacks = startCallbacks,
                onNavigateBack = navController::navigateUp
            )
        }
        composable(Screen.AdminServiceCategories) {
            AdminServiceCategoryDestination(
                authState = authState,
                authRepository = authRepository,
                repository = technicianRepository,
                callbacks = startCallbacks,
                onNavigateBack = navController::navigateUp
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
    onOpenAdminReviews: () -> Unit,
    onOpenAdminUsers: () -> Unit,
    onOpenAdminVerification: () -> Unit,
    onOpenAdminServiceCategories: () -> Unit,
    onOpenAdminAccount: () -> Unit,
    onEditTechnicianProfile: () -> Unit = {},
    onManageAvailability: () -> Unit = {},
    onManagePortfolio: () -> Unit = {},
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
                    onSignOut = authRepository::signOut,
                    onOpenStandaloneAvailability = onManageAvailability,
                    onOpenStandalonePortfolio = onManagePortfolio
                )
                UserRole.CUSTOMER -> CustomerHomeShell(
                    user = user,
                    repository = technicianRepository,
                    authRepository = authRepository,
                    onSignOut = authRepository::signOut
                )
                UserRole.ADMIN -> AdminDashboardScreen(
                    user = user,
                    repository = technicianRepository,
                    onOpenReviews = onOpenAdminReviews,
                    onOpenUsers = onOpenAdminUsers,
                    onOpenVerification = onOpenAdminVerification,
                    onOpenServiceCategories = onOpenAdminServiceCategories,
                    onOpenAccount = onOpenAdminAccount,
                    onSignOut = authRepository::signOut
                )
            }
        }
        AuthState.Loading -> FullScreenLoadingState(message = "Loading…")
        else -> Unit
    }
}

@Composable
private fun AdminReviewModerationDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    repository: TechnicianRepository,
    callbacks: Triple<() -> Unit, () -> Unit, () -> Unit>,
    onNavigateBack: () -> Unit
) {
    when (authState) {
        AuthState.Loading -> FullScreenLoadingState(message = "Checking administrator access…")
        AuthState.SignedOut -> StartScreen(authState, authRepository, callbacks)
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.ADMIN && user.accountStatus == AccountStatus.ACTIVE) {
                AdminReviewModerationScreen(
                    user = user,
                    repository = repository,
                    onNavigateBack = onNavigateBack,
                    onSignOut = authRepository::signOut
                )
            } else {
                IssueScreen(
                    title = "Administrator access required",
                    message = "An active administrator account is required to moderate reviews.",
                    onSignOut = authRepository::signOut
                )
            }
        }
    }
}

@Composable
private fun AdminServiceCategoryDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    repository: TechnicianRepository,
    callbacks: Triple<() -> Unit, () -> Unit, () -> Unit>,
    onNavigateBack: () -> Unit
) {
    when (authState) {
        AuthState.Loading -> FullScreenLoadingState(message = "Checking administrator access…")
        AuthState.SignedOut -> StartScreen(authState, authRepository, callbacks)
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.ADMIN && user.accountStatus == AccountStatus.ACTIVE) {
                AdminServiceCategoryManagementScreen(
                    adminUser = user,
                    repository = repository,
                    onNavigateBack = onNavigateBack,
                    onSignOut = authRepository::signOut
                )
            } else {
                IssueScreen(
                    title = "Administrator access required",
                    message = "An active administrator account is required to manage service categories.",
                    onSignOut = authRepository::signOut
                )
            }
        }
    }
}

@Composable
private fun AdminTechnicianVerificationDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    repository: TechnicianRepository,
    callbacks: Triple<() -> Unit, () -> Unit, () -> Unit>,
    onNavigateBack: () -> Unit
) {
    when (authState) {
        AuthState.Loading -> FullScreenLoadingState(message = "Checking administrator access…")
        AuthState.SignedOut -> StartScreen(authState, authRepository, callbacks)
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.ADMIN && user.accountStatus == AccountStatus.ACTIVE) {
                AdminTechnicianVerificationScreen(
                    adminUser = user,
                    repository = repository,
                    onNavigateBack = onNavigateBack,
                    onSignOut = authRepository::signOut
                )
            } else {
                IssueScreen(
                    title = "Administrator access required",
                    message = "An active administrator account is required to review technician verification.",
                    onSignOut = authRepository::signOut
                )
            }
        }
    }
}

@Composable
private fun AdminUserManagementDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    repository: TechnicianRepository,
    callbacks: Triple<() -> Unit, () -> Unit, () -> Unit>,
    onNavigateBack: () -> Unit
) {
    when (authState) {
        AuthState.Loading -> FullScreenLoadingState(message = "Checking administrator access…")
        AuthState.SignedOut -> StartScreen(authState, authRepository, callbacks)
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.ADMIN && user.accountStatus == AccountStatus.ACTIVE) {
                AdminUserManagementScreen(
                    adminUser = user,
                    repository = repository,
                    onNavigateBack = onNavigateBack,
                    onSignOut = authRepository::signOut
                )
            } else {
                IssueScreen(
                    title = "Administrator access required",
                    message = "An active administrator account is required to manage users.",
                    onSignOut = authRepository::signOut
                )
            }
        }
    }
}

@Composable
private fun AdminAccountDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    repository: TechnicianRepository,
    callbacks: Triple<() -> Unit, () -> Unit, () -> Unit>,
    onNavigateBack: () -> Unit
) {
    when (authState) {
        AuthState.Loading -> FullScreenLoadingState(message = "Checking administrator access…")
        AuthState.SignedOut -> StartScreen(authState, authRepository, callbacks)
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.ADMIN && user.accountStatus == AccountStatus.ACTIVE) {
                AdminProfileScreen(
                    adminUser = user,
                    authRepository = authRepository,
                    technicianRepository = repository,
                    onNavigateBack = onNavigateBack,
                    onSignOut = authRepository::signOut
                )
            } else {
                IssueScreen(
                    title = "Administrator access required",
                    message = "An active administrator account is required to view account settings.",
                    onSignOut = authRepository::signOut
                )
            }
        }
    }
}

@Composable
private fun TechnicianHomeShell(
    user: User,
    repository: TechnicianRepository,
    authRepository: AuthRepository,
    onEditTechnicianProfile: () -> Unit,
    onManageVerification: () -> Unit,
    onSignOut: () -> Unit,
    onOpenStandaloneAvailability: () -> Unit,
    onOpenStandalonePortfolio: () -> Unit
) {
    val tabNavController = rememberNavController()
    val backStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val tabs = remember {
        listOf(
            BottomNavTab(
                route = TechnicianTabRoute.Dashboard,
                label = "Dashboard",
                selectedIcon = Icons.Rounded.Dashboard,
                unselectedIcon = Icons.Outlined.Dashboard
            ),
            BottomNavTab(
                route = TechnicianTabRoute.Availability,
                label = "Schedule",
                selectedIcon = Icons.Rounded.Schedule,
                unselectedIcon = Icons.Outlined.Schedule
            ),
            BottomNavTab(
                route = TechnicianTabRoute.Portfolio,
                label = "Portfolio",
                selectedIcon = Icons.Rounded.PhotoLibrary,
                unselectedIcon = Icons.Outlined.PhotoLibrary
            ),
            BottomNavTab(
                route = TechnicianTabRoute.Account,
                label = "Account",
                selectedIcon = Icons.Rounded.Person,
                unselectedIcon = Icons.Outlined.Person
            )
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                    onHome = {
                        if (!tabNavController.popBackStack()) {
                            onOpenStandaloneAvailability()
                        }
                    },
                    onSignOut = onSignOut,
                    embeddedInBottomNav = true
                )
            }
            composable(TechnicianTabRoute.Portfolio) {
                TechnicianPortfolioScreen(
                    user = user,
                    repository = repository,
                    onHome = {
                        if (!tabNavController.popBackStack()) {
                            onOpenStandalonePortfolio()
                        }
                    },
                    onSignOut = onSignOut,
                    embeddedInBottomNav = true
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
    val selectedTabRoute = if (currentRoute == CustomerTabRoute.DirectoryWithCategory) {
        CustomerTabRoute.Explore
    } else {
        currentRoute
    }

    val tabs = remember {
        listOf(
            BottomNavTab(
                route = CustomerTabRoute.Explore,
                label = "Explore",
                selectedIcon = Icons.Rounded.Explore,
                unselectedIcon = Icons.Outlined.Explore
            ),
            BottomNavTab(
                route = CustomerTabRoute.Favorites,
                label = "Favorites",
                selectedIcon = Icons.Rounded.Favorite,
                unselectedIcon = Icons.Outlined.FavoriteBorder
            ),
            BottomNavTab(
                route = CustomerTabRoute.Account,
                label = "Account",
                selectedIcon = Icons.Rounded.Person,
                unselectedIcon = Icons.Outlined.Person
            )
        )
    }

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
            startDestination = CustomerTabRoute.Explore,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(140)) }
        ) {
            composable(CustomerTabRoute.Explore) {
                CustomerHomeScreen(
                    user = user,
                    repository = repository,
                    onCategorySelected = { category ->
                        tabNavController.navigate(
                            "${CustomerTabRoute.Directory}?${CustomerTabRoute.CategoryIdArgument}=${Uri.encode(category.id)}"
                        )
                    },
                    onBrowseAllTechnicians = {
                        tabNavController.navigate(CustomerTabRoute.Directory)
                    },
                    onSignOut = onSignOut
                )
            }
            composable(
                route = CustomerTabRoute.DirectoryWithCategory,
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
                    onNavigateBack = { tabNavController.popBackStack() }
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
            composable(CustomerTabRoute.Account) {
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
