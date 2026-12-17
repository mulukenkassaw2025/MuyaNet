package com.muyanet.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.data.repository.AuthState
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.auth.AuthEntryScreen
import com.muyanet.app.ui.auth.AuthFormScreen
import com.muyanet.app.ui.auth.AuthMode
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.ui.customer.CustomerHomeScreen
import com.muyanet.app.ui.customer.TechnicianDirectoryScreen
import com.muyanet.app.ui.technician.TechnicianAvailabilityScreen
import com.muyanet.app.ui.technician.TechnicianDashboardScreen
import com.muyanet.app.ui.technician.TechnicianProfileScreen
import com.muyanet.app.ui.technician.TechnicianPortfolioScreen
import com.muyanet.app.ui.technician.TechnicianVerificationScreen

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
                    user.role == UserRole.CUSTOMER &&
                            current in setOf(Screen.Home, Screen.TechnicianDirectory) -> current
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
                        Screen.TechnicianDirectory,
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
        modifier = modifier,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable(Screen.Start) { StartScreen(authState, authRepository, startCallbacks) }
        composable(Screen.Home) {
            HomeScreen(
                authState = authState,
                authRepository = authRepository,
                technicianRepository = technicianRepository,
                onEditTechnicianProfile = { goTo(Screen.TechnicianProfileEdit) },
                onManageAvailability = { goTo(Screen.TechnicianAvailability) },
                onManagePortfolio = { goTo(Screen.TechnicianPortfolio) },
                onManageVerification = { goTo(Screen.TechnicianVerification) },
                onOpenTechnicianDirectory = { categoryId ->
                    goTo(Screen.technicianDirectoryRoute(categoryId))
                }
            )
        }
        composable(
            route = Screen.TechnicianDirectory,
            arguments = listOf(
                navArgument(Screen.TechnicianDirectoryArgCategoryId) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val categoryId = backStackEntry.arguments
                ?.getString(Screen.TechnicianDirectoryArgCategoryId)
            TechnicianDirectoryDestination(
                authState = authState,
                authRepository = authRepository,
                technicianRepository = technicianRepository,
                initialCategoryId = categoryId,
                onBack = { navController.navigateUp() }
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
                onNavigate = { mode, role -> navController.navigate(routeFor(mode, role)) },
                onBack = navController::navigateUp
            )
        }
        composable(Screen.RegisterCustomer) {
            AuthFormScreen(
                mode = AuthMode.REGISTER, role = UserRole.CUSTOMER, authRepository = authRepository,
                onNavigate = { mode, role -> navController.navigate(routeFor(mode, role)) },
                onBack = navController::navigateUp
            )
        }
        composable(Screen.RegisterTechnician) {
            AuthFormScreen(
                mode = AuthMode.REGISTER, role = UserRole.TECHNICIAN, authRepository = authRepository,
                onNavigate = { mode, role -> navController.navigate(routeFor(mode, role)) },
                onBack = navController::navigateUp
            )
        }
        composable(Screen.PasswordReset) {
            AuthFormScreen(
                mode = AuthMode.PASSWORD_RESET, role = null, authRepository = authRepository,
                onNavigate = { mode, role -> navController.navigate(routeFor(mode, role)) },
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
        AuthState.Loading, AuthState.SignedOut -> LoadingIndicator(
            modifier = Modifier.padding(24.dp),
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
        AuthState.Loading, AuthState.SignedOut -> LoadingIndicator(
            modifier = Modifier.padding(24.dp),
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
        AuthState.Loading, AuthState.SignedOut -> LoadingIndicator(
            modifier = Modifier.padding(24.dp),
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
        AuthState.Loading, AuthState.SignedOut -> LoadingIndicator(
            modifier = Modifier.padding(24.dp),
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
        AuthState.Loading -> LoadingIndicator(
            modifier = Modifier.padding(24.dp),
            message = "Checking your account…"
        )
        AuthState.SignedOut -> AuthEntryScreen(
            onSignIn = callbacks.first,
            onRegisterCustomer = callbacks.second,
            onRegisterTechnician = callbacks.third
        )
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = (authState as AuthState.ProfileError).message,
            onSignOut = authRepository::signOut
        )
        is AuthState.SignedIn -> {
            val user = (authState as AuthState.SignedIn).user
            if (user.accountStatus == AccountStatus.SUSPENDED ||
                user.accountStatus == AccountStatus.DEACTIVATED
            ) {
                IssueScreen(
                    title = "Account unavailable",
                    message = "This account is currently ${user.accountStatus.name.lowercase()}. Contact support for help.",
                    onSignOut = authRepository::signOut
                )
            } else {
                LoadingIndicator(
                    modifier = Modifier.padding(24.dp),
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
    onManageAvailability: () -> Unit = {},
    onManagePortfolio: () -> Unit = {},
    onManageVerification: () -> Unit = {},
    onOpenTechnicianDirectory: (String?) -> Unit = {}
) {
    when (authState) {
        is AuthState.SignedIn -> {
            val user = authState.user
            when (user.role) {
                UserRole.TECHNICIAN -> {
                    TechnicianDashboardScreen(
                        user = user,
                        repository = technicianRepository,
                        onEditProfile = onEditTechnicianProfile,
                        onManageAvailability = onManageAvailability,
                        onManagePortfolio = onManagePortfolio,
                        onManageVerification = onManageVerification,
                        onSignOut = authRepository::signOut
                    )
                }
                UserRole.CUSTOMER -> {
                    CustomerHomeScreen(
                        user = user,
                        repository = technicianRepository,
                        onCategorySelected = { category ->
                            onOpenTechnicianDirectory(category.id)
                        },
                        onBrowseAllTechnicians = {
                            onOpenTechnicianDirectory(null)
                        },
                        onSignOut = authRepository::signOut
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            "Welcome, ${user.displayName}",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            "You are signed in as ${user.role.name.lowercase()}.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        CustomOutlinedButton(
                            text = "Sign out",
                            onClick = authRepository::signOut,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        AuthState.Loading -> LoadingIndicator(
            modifier = Modifier.padding(24.dp),
            message = "Loading…"
        )
        else -> Unit
    }
}

@Composable
private fun TechnicianDirectoryDestination(
    authState: AuthState,
    authRepository: AuthRepository,
    technicianRepository: TechnicianRepository,
    initialCategoryId: String?,
    onBack: () -> Unit
) {
    when (authState) {
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == UserRole.CUSTOMER) {
                TechnicianDirectoryScreen(
                    user = user,
                    repository = technicianRepository,
                    initialCategoryId = initialCategoryId,
                    onBack = onBack
                )
            } else {
                IssueScreen(
                    title = "Customer account required",
                    message = "Sign in with a customer account to browse technicians.",
                    onSignOut = authRepository::signOut
                )
            }
        }
        is AuthState.ProfileError -> IssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = authRepository::signOut
        )
        AuthState.Loading, AuthState.SignedOut -> LoadingIndicator(
            modifier = Modifier.padding(24.dp),
            message = "Checking your account…"
        )
    }
}

@Composable
private fun IssueScreen(
    title: String,
    message: String,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(message, style = MaterialTheme.typography.bodyLarge)
        CustomButton(
            text = "Sign out",
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
