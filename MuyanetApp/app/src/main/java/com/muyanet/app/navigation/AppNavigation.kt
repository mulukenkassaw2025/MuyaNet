package com.muyanet.app.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.model.UserRole
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.data.repository.AuthState
import com.muyanet.app.ui.auth.AuthEntryScreen
import com.muyanet.app.ui.auth.AuthFormScreen
import com.muyanet.app.ui.auth.AuthMode
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.LoadingIndicator

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController(),
    authRepository: AuthRepository = remember { AuthRepository() },
    modifier: Modifier = Modifier
) {
    val authState by authRepository.authState.collectAsState()

    LaunchedEffect(authState) {
        when (val state = authState) {
            is AuthState.SignedIn -> {
                if (state.user.accountStatus == AccountStatus.SUSPENDED ||
                    state.user.accountStatus == AccountStatus.DEACTIVATED
                ) {
                    if (navController.currentDestination?.route != Screen.Start) {
                        navController.navigate(Screen.Start) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
                    }
                } else {
                    val roleGraph = state.user.role.graphRoute()
                    val currentRoute = navController.currentDestination?.route
                    val alreadyInRoleGraph = currentRoute == roleGraph ||
                        currentRoute?.startsWith("$roleGraph/") == true
                    if (!alreadyInRoleGraph) {
                        navController.navigate(roleGraph) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
                    }
                }
            }
            AuthState.SignedOut -> {
                if (navController.currentDestination?.route != Screen.Start) {
                    navController.navigate(Screen.Start) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            inclusive = true
                        }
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
        modifier = modifier
    ) {
        composable(Screen.Start) {
            when (val state = authState) {
                AuthState.Loading -> LoadingIndicator(
                    modifier = Modifier.padding(24.dp),
                    message = "Checking your account…"
                )
                AuthState.SignedOut -> AuthEntryScreen(
                    onSignIn = { navController.navigate(Screen.SignIn) },
                    onRegisterCustomer = { navController.navigate(Screen.RegisterCustomer) },
                    onRegisterTechnician = { navController.navigate(Screen.RegisterTechnician) }
                )
                is AuthState.ProfileError -> AuthIssueScreen(
                    title = "Profile unavailable",
                    message = state.message,
                    onSignOut = authRepository::signOut
                )
                is AuthState.SignedIn -> {
                    if (state.user.accountStatus == AccountStatus.SUSPENDED ||
                        state.user.accountStatus == AccountStatus.DEACTIVATED
                    ) {
                        AuthIssueScreen(
                            title = "Account unavailable",
                            message = "This account is currently ${state.user.accountStatus.name.lowercase()}. Contact support for help.",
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

        composable(Screen.SignIn) {
            AuthFormScreen(
                mode = AuthMode.SIGN_IN,
                role = null,
                authRepository = authRepository,
                onNavigate = { mode, role ->
                    navController.navigate(mode.routeFor(role)) {
                        launchSingleTop = true
                    }
                },
                onBack = navController::navigateUp
            )
        }

        composable(Screen.RegisterCustomer) {
            AuthFormScreen(
                mode = AuthMode.REGISTER,
                role = UserRole.CUSTOMER,
                authRepository = authRepository,
                onNavigate = { mode, role ->
                    navController.navigate(mode.routeFor(role)) {
                        launchSingleTop = true
                    }
                },
                onBack = navController::navigateUp
            )
        }

        composable(Screen.RegisterTechnician) {
            AuthFormScreen(
                mode = AuthMode.REGISTER,
                role = UserRole.TECHNICIAN,
                authRepository = authRepository,
                onNavigate = { mode, role ->
                    navController.navigate(mode.routeFor(role)) {
                        launchSingleTop = true
                    }
                },
                onBack = navController::navigateUp
            )
        }

        composable(Screen.PasswordReset) {
            AuthFormScreen(
                mode = AuthMode.PASSWORD_RESET,
                role = null,
                authRepository = authRepository,
                onNavigate = { mode, role ->
                    navController.navigate(mode.routeFor(role)) {
                        launchSingleTop = true
                    }
                },
                onBack = navController::navigateUp
            )
        }

        navigation(
            route = Screen.Customer.Graph,
            startDestination = Screen.Customer.Dashboard
        ) {
            composable(Screen.Customer.Dashboard) {
                AuthorizedDestination(
                    authState = authState,
                    requiredRole = UserRole.CUSTOMER,
                    onSignOut = authRepository::signOut,
                    onNavigateToAccount = { destination ->
                        navController.navigate(destination) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = true
                            }
                        }
                    }
                ) {
                    RoleDestinationScreen(
                        title = "Customer",
                        subtitle = "Customer dashboard",
                        destinations = listOf(
                            DestinationLink("Profile", Screen.Customer.Profile),
                            DestinationLink("Favorites", Screen.Customer.Favorites)
                        ),
                        onNavigate = navController::navigate,
                        onBack = authRepository::signOut,
                        backLabel = "Sign out"
                    )
                }
            }
            composable(Screen.Customer.Profile) {
                AuthorizedDestination(authState, UserRole.CUSTOMER, authRepository::signOut) {
                    RoleDestinationScreen(
                        title = "Customer profile",
                        subtitle = "Customer profile destination",
                        onBack = navController::navigateUp
                    )
                }
            }
            composable(Screen.Customer.Favorites) {
                AuthorizedDestination(authState, UserRole.CUSTOMER, authRepository::signOut) {
                    RoleDestinationScreen(
                        title = "Favorites",
                        subtitle = "Customer favorites destination",
                        onBack = navController::navigateUp
                    )
                }
            }
        }

        navigation(
            route = Screen.Technician.Graph,
            startDestination = Screen.Technician.Dashboard
        ) {
            composable(Screen.Technician.Dashboard) {
                AuthorizedDestination(
                    authState = authState,
                    requiredRole = UserRole.TECHNICIAN,
                    onSignOut = authRepository::signOut,
                    onNavigateToAccount = { destination ->
                        navController.navigate(destination) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = true
                            }
                        }
                    }
                ) {
                    RoleDestinationScreen(
                        title = "Technician",
                        subtitle = "Technician dashboard",
                        destinations = listOf(
                            DestinationLink("Profile", Screen.Technician.Profile),
                            DestinationLink("Verification", Screen.Technician.Verification)
                        ),
                        onNavigate = navController::navigate,
                        onBack = authRepository::signOut,
                        backLabel = "Sign out"
                    )
                }
            }
            composable(Screen.Technician.Profile) {
                AuthorizedDestination(authState, UserRole.TECHNICIAN, authRepository::signOut) {
                    RoleDestinationScreen(
                        title = "Technician profile",
                        subtitle = "Technician profile destination",
                        onBack = navController::navigateUp
                    )
                }
            }
            composable(Screen.Technician.Verification) {
                AuthorizedDestination(authState, UserRole.TECHNICIAN, authRepository::signOut) {
                    RoleDestinationScreen(
                        title = "Verification",
                        subtitle = "Technician verification destination",
                        onBack = navController::navigateUp
                    )
                }
            }
        }

        navigation(
            route = Screen.Admin.Graph,
            startDestination = Screen.Admin.Dashboard
        ) {
            composable(Screen.Admin.Dashboard) {
                AuthorizedDestination(
                    authState = authState,
                    requiredRole = UserRole.ADMIN,
                    onSignOut = authRepository::signOut,
                    onNavigateToAccount = { destination ->
                        navController.navigate(destination) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = true
                            }
                        }
                    }
                ) {
                    RoleDestinationScreen(
                        title = "Administrator",
                        subtitle = "Admin dashboard",
                        destinations = listOf(
                            DestinationLink("Manage users", Screen.Admin.Users),
                            DestinationLink(
                                "Verification requests",
                                Screen.Admin.VerificationRequests
                            )
                        ),
                        onNavigate = navController::navigate,
                        onBack = authRepository::signOut,
                        backLabel = "Sign out"
                    )
                }
            }
            composable(Screen.Admin.Users) {
                AuthorizedDestination(authState, UserRole.ADMIN, authRepository::signOut) {
                    RoleDestinationScreen(
                        title = "Manage users",
                        subtitle = "Admin user management destination",
                        onBack = navController::navigateUp
                    )
                }
            }
            composable(Screen.Admin.VerificationRequests) {
                AuthorizedDestination(authState, UserRole.ADMIN, authRepository::signOut) {
                    RoleDestinationScreen(
                        title = "Verification requests",
                        subtitle = "Admin verification review destination",
                        onBack = navController::navigateUp
                    )
                }
            }
        }
    }
}

private data class DestinationLink(
    val label: String,
    val route: String
)

@Composable
private fun AuthorizedDestination(
    authState: AuthState,
    requiredRole: UserRole,
    onSignOut: () -> Unit,
    onNavigateToAccount: ((String) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    when (authState) {
        is AuthState.SignedIn -> {
            val user = authState.user
            if (user.role == requiredRole &&
                user.accountStatus != AccountStatus.SUSPENDED &&
                user.accountStatus != AccountStatus.DEACTIVATED
            ) {
                content()
            } else {
                AuthIssueScreen(
                    title = "Access denied",
                    message = "This screen is not available for your account.",
                    onSignOut = onSignOut,
                    onContinue = user.role.graphRoute().let { route ->
                        onNavigateToAccount?.let { navigate -> { navigate(route) } }
                    }
                )
            }
        }
        AuthState.Loading -> LoadingIndicator(
            modifier = Modifier.padding(24.dp),
            message = "Checking your account…"
        )
        AuthState.SignedOut -> AuthIssueScreen(
            title = "Sign in required",
            message = "Please sign in to access this screen.",
            onSignOut = onSignOut
        )
        is AuthState.ProfileError -> AuthIssueScreen(
            title = "Profile unavailable",
            message = authState.message,
            onSignOut = onSignOut
        )
    }
}

@Composable
private fun AuthIssueScreen(
    title: String,
    message: String,
    onSignOut: () -> Unit,
    onContinue: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(message, style = MaterialTheme.typography.bodyLarge)
        onContinue?.let {
            CustomButton(
                text = "Continue to my account",
                onClick = it,
                modifier = Modifier.fillMaxWidth()
            )
        }
        CustomOutlinedButton(
            text = "Sign out",
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RoleDestinationScreen(
    title: String,
    subtitle: String,
    destinations: List<DestinationLink> = emptyList(),
    onNavigate: (String) -> Unit = {},
    onBack: () -> Unit,
    backLabel: String = "Back"
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyLarge)
        destinations.forEach { destination ->
            CustomOutlinedButton(
                text = destination.label,
                onClick = { onNavigate(destination.route) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        CustomButton(
            text = backLabel,
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun UserRole.graphRoute(): String = when (this) {
    UserRole.CUSTOMER -> Screen.Customer.Graph
    UserRole.TECHNICIAN -> Screen.Technician.Graph
    UserRole.ADMIN -> Screen.Admin.Graph
}

private fun AuthMode.routeFor(role: UserRole?): String = when (this) {
    AuthMode.SIGN_IN -> Screen.SignIn
    AuthMode.PASSWORD_RESET -> Screen.PasswordReset
    AuthMode.REGISTER -> when (role) {
        UserRole.TECHNICIAN -> Screen.RegisterTechnician
        else -> Screen.RegisterCustomer
    }
}
