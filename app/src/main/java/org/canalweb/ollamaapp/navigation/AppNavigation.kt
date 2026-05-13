package org.canalweb.ollamaapp.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import org.canalweb.ollamaapp.ui.screens.ChatListScreen
import org.canalweb.ollamaapp.ui.screens.ChatScreen
import org.canalweb.ollamaapp.ui.screens.ModelManagementScreen
import org.canalweb.ollamaapp.ui.screens.ModelSelectionScreen
import org.canalweb.ollamaapp.ui.screens.SettingsScreen

@Composable
fun AppNavigation(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Destinations.ChatList.route
    ) {
        composable(Destinations.ChatList.route) {
            ChatListScreen(
                navController = navController,
                onNavigateToSettings = {
                    navController.navigate(Destinations.Settings.route)
                }
            )
        }

        composable(Destinations.Settings.route) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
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
                navController = navController,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Destinations.Chat.route,
            arguments = Destinations.Chat.arguments
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getLong("chatId") ?: return@composable
            ChatScreen(
                chatId = chatId,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

sealed class Destinations(val route: String) {
    object ChatList : Destinations("chatList")
    object Settings : Destinations("settings")
    object ModelSelection : Destinations("modelSelection")
    object ModelManagement : Destinations("modelManagement")
    object Chat : Destinations("chat/{chatId}") {
        val arguments = listOf(
            androidx.navigation.navArgument("chatId") {
                type = androidx.navigation.NavType.LongType
            }
        )

        fun createRoute(chatId: Long) = "chat/$chatId"
    }
}