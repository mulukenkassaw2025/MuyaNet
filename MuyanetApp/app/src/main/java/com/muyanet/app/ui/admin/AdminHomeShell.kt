package com.muyanet.app.ui.admin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.muyanet.app.R
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.muyanet.app.data.model.User
import com.muyanet.app.data.repository.AuthRepository
import com.muyanet.app.data.repository.TechnicianRepository
import com.muyanet.app.ui.components.BottomNavTab
import com.muyanet.app.ui.components.MuyaNetBottomBar
import com.muyanet.app.ui.notifications.NotificationScreen
import com.muyanet.app.ui.profile.AdminProfileScreen
import kotlinx.coroutines.CancellationException

private object AdminTabRoute {
    const val Home = "admin_tab/home"
    const val Manage = "admin_tab/manage"
    const val Notifications = "admin_tab/notifications"
    const val Profile = "admin_tab/profile"
}

@Composable
fun AdminHomeShell(
    user: User,
    repository: TechnicianRepository,
    authRepository: AuthRepository,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabNavController = rememberNavController()
    val backStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var unreadNotificationCount by remember(user.uid) { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val couldNotLoadNotifications = stringResource(R.string.could_not_load_notifications)

    LaunchedEffect(user.uid, currentRoute) {
        if (currentRoute == null || currentRoute == AdminTabRoute.Notifications) {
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
            route = AdminTabRoute.Home,
            label = stringResource(R.string.home),
            selectedIcon = Icons.Rounded.Dashboard,
            unselectedIcon = Icons.Outlined.Dashboard
        ),
        BottomNavTab(
            route = AdminTabRoute.Manage,
            label = stringResource(R.string.manage),
            selectedIcon = Icons.Rounded.ManageAccounts,
            unselectedIcon = Icons.Outlined.ManageAccounts
        ),
        BottomNavTab(
            route = AdminTabRoute.Notifications,
            label = stringResource(R.string.alerts),
            selectedIcon = Icons.Rounded.Notifications,
            unselectedIcon = Icons.Outlined.Notifications,
            badgeCount = unreadNotificationCount
        ),
        BottomNavTab(
            route = AdminTabRoute.Profile,
            label = stringResource(R.string.profile),
            selectedIcon = Icons.Rounded.Person,
            unselectedIcon = Icons.Outlined.Person
        )
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            MuyaNetBottomBar(
                tabs = tabs,
                currentRoute = currentRoute,
                onTabSelected = { tab ->
                    tabNavController.navigate(tab.route) {
                        popUpTo(AdminTabRoute.Home) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = AdminTabRoute.Home,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AdminTabRoute.Home) {
                AdminDashboardTab(
                    user = user,
                    repository = repository,
                    onSignOut = onSignOut,
                    modifier = Modifier.fillMaxSize()
                )
            }
            composable(AdminTabRoute.Manage) {
                AdminManageTab(
                    user = user,
                    repository = repository,
                    authRepository = authRepository,
                    onSignOut = onSignOut,
                    modifier = Modifier.fillMaxSize()
                )
            }
            composable(AdminTabRoute.Notifications) {
                NotificationScreen(
                    user = user,
                    repository = repository,
                    onUnreadCountChanged = { unreadNotificationCount = it },
                    modifier = Modifier.fillMaxSize()
                )
            }
            composable(AdminTabRoute.Profile) {
                AdminProfileScreen(
                    adminUser = user,
                    authRepository = authRepository,
                    technicianRepository = repository,
                    onNavigateBack = {
                        tabNavController.navigate(AdminTabRoute.Home) {
                            popUpTo(AdminTabRoute.Home) { inclusive = true }
                        }
                    },
                    onSignOut = onSignOut,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
