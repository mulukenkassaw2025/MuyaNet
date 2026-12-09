package com.muyanet.app.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.muyanet.app.data.model.AccountStatus
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.data.repository.AuthState
import com.muyanet.app.ui.auth.AuthEntryScreen
import com.muyanet.app.ui.auth.AuthFormScreen
import com.muyanet.app.ui.auth.AuthMode
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.components.LoadingIndicator
import com.muyanet.app.data.model.UserRole

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController(),
    authRepository: AuthRepository = remember { AuthRepository() },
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
                val target = if (suspended) Screen.Start else Screen.Home
                val current = navController.currentDestination?.route
                if (current != target) {
                    navController.navigate(target) {
                        popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            AuthState.SignedOut -> {
                val current = navController.currentDestination?.route
                if (current == Screen.Home) {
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
        composable(Screen.Home) { HomeScreen(authState, authRepository) }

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
private fun HomeScreen(authState: AuthState, authRepository: AuthRepository) {
    when (authState) {
        is AuthState.SignedIn -> {
            val user = (authState as AuthState.SignedIn).user
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Welcome, ${user.displayName}", style = MaterialTheme.typography.headlineMedium)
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
        AuthState.Loading -> LoadingIndicator(
            modifier = Modifier.padding(24.dp),
            message = "Loading…"
        )
        else -> Unit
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
