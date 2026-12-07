package com.muyanet.app.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController(),
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Start,
        modifier = modifier
    ) {
        composable(Screen.Start) {
            RoleChooserScreen(
                onSelectRole = { graphRoute ->
                    navController.navigate(graphRoute) {
                        launchSingleTop = true
                    }
                }
            )
        }

        navigation(
            route = Screen.Customer.Graph,
            startDestination = Screen.Customer.Dashboard
        ) {
            composable(Screen.Customer.Dashboard) {
                RoleDestinationScreen(
                    title = "Customer",
                    subtitle = "Customer dashboard",
                    destinations = listOf(
                        DestinationLink("Profile", Screen.Customer.Profile),
                        DestinationLink("Favorites", Screen.Customer.Favorites)
                    ),
                    onNavigate = navController::navigate,
                    onBack = navController::popBackStack
                )
            }
            composable(Screen.Customer.Profile) {
                RoleDestinationScreen(
                    title = "Customer profile",
                    subtitle = "Customer profile destination",
                    onBack = navController::navigateUp
                )
            }
            composable(Screen.Customer.Favorites) {
                RoleDestinationScreen(
                    title = "Favorites",
                    subtitle = "Customer favorites destination",
                    onBack = navController::navigateUp
                )
            }
        }

        navigation(
            route = Screen.Technician.Graph,
            startDestination = Screen.Technician.Dashboard
        ) {
            composable(Screen.Technician.Dashboard) {
                RoleDestinationScreen(
                    title = "Technician",
                    subtitle = "Technician dashboard",
                    destinations = listOf(
                        DestinationLink("Profile", Screen.Technician.Profile),
                        DestinationLink("Verification", Screen.Technician.Verification)
                    ),
                    onNavigate = navController::navigate,
                    onBack = navController::popBackStack
                )
            }
            composable(Screen.Technician.Profile) {
                RoleDestinationScreen(
                    title = "Technician profile",
                    subtitle = "Technician profile destination",
                    onBack = navController::navigateUp
                )
            }
            composable(Screen.Technician.Verification) {
                RoleDestinationScreen(
                    title = "Verification",
                    subtitle = "Technician verification destination",
                    onBack = navController::navigateUp
                )
            }
        }

        navigation(
            route = Screen.Admin.Graph,
            startDestination = Screen.Admin.Dashboard
        ) {
            composable(Screen.Admin.Dashboard) {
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
                    onBack = navController::popBackStack
                )
            }
            composable(Screen.Admin.Users) {
                RoleDestinationScreen(
                    title = "Manage users",
                    subtitle = "Admin user management destination",
                    onBack = navController::navigateUp
                )
            }
            composable(Screen.Admin.VerificationRequests) {
                RoleDestinationScreen(
                    title = "Verification requests",
                    subtitle = "Admin verification review destination",
                    onBack = navController::navigateUp
                )
            }
        }
    }
}

private data class DestinationLink(
    val label: String,
    val route: String
)

@Composable
private fun RoleChooserScreen(
    onSelectRole: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("MuyaNet", style = MaterialTheme.typography.headlineLarge)
        Text(
            "Navigation scaffold preview. Sign-in and role authorization will be connected later.",
            style = MaterialTheme.typography.bodyLarge
        )
        CustomButton(
            text = "Continue as customer",
            onClick = { onSelectRole(Screen.Customer.Graph) },
            modifier = Modifier.fillMaxWidth()
        )
        CustomButton(
            text = "Continue as technician",
            onClick = { onSelectRole(Screen.Technician.Graph) },
            modifier = Modifier.fillMaxWidth()
        )
        CustomButton(
            text = "Continue as admin",
            onClick = { onSelectRole(Screen.Admin.Graph) },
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
    onBack: () -> Unit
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
            text = "Back",
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

