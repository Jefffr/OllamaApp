package org.canalweb.ollamaapp.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import org.canalweb.ollamaapp.ui.screens.ModelManagementScreen
import org.canalweb.ollamaapp.ui.screens.ModelSelectionScreen
import org.canalweb.ollamaapp.ui.screens.SettingsScreen

@Composable
fun OverlayNavHost(
    navController: NavHostController,
    startRoute: String,
    onDismiss: () -> Unit,
    onChatCreated: (Long) -> Unit
) {
    val backOrDismiss: () -> Boolean = {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
            true
        } else {
            false
        }
    }

    BackHandler {
        if (!backOrDismiss()) {
            onDismiss()
        }
    }

    NavHost(
        navController = navController,
        startDestination = startRoute
    ) {
        composable(Destinations.Settings.route) {
            SettingsScreen(
                onNavigateBack = { if (!backOrDismiss()) onDismiss() },
                onNavigateToModelManagement = {
                    navController.navigate(Destinations.ModelManagement.route)
                }
            )
        }

        composable(Destinations.ModelManagement.route) {
            ModelManagementScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Destinations.ModelSelection.route) {
            ModelSelectionScreen(
                onNavigateBack = { if (!backOrDismiss()) onDismiss() },
                onChatCreated = onChatCreated
            )
        }
    }
}

sealed class Destinations(val route: String) {
    object Settings : Destinations("settings")
    object ModelSelection : Destinations("modelSelection")
    object ModelManagement : Destinations("modelManagement")
}
