package org.canalweb.ollamaapp

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.canalweb.ollamaapp.navigation.AppNavigation
import org.canalweb.ollamaapp.ui.screens.SettingsScreen
import org.canalweb.ollamaapp.ui.theme.OllamaAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppContextTest {

    @Test
    fun useAppContext() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("org.canalweb.ollamaapp", appContext.packageName)
    }
}

@RunWith(AndroidJUnit4::class)
class ChatListScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `shows empty state when no chats`() {
        composeTestRule.setContent {
            OllamaAppTheme {
                val navController = rememberNavController()
                AppNavigation(navController = navController)
            }
        }

        composeTestRule.onNodeWithText("Conversations").assertIsDisplayed()
    }

    @Test
    fun `FAB navigates to model selection`() {
        composeTestRule.setContent {
            OllamaAppTheme {
                val navController = rememberNavController()
                AppNavigation(navController = navController)
            }
        }

        composeTestRule
            .onNodeWithContentDescription("Nouveau")
            .assertIsDisplayed()
            .performClick()

        composeTestRule
            .onNodeWithText("Sélectionner un modèle")
            .assertIsDisplayed()
    }
}

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `renders API key section`() {
        composeTestRule.setContent {
            OllamaAppTheme {
                SettingsScreen(onNavigateBack = {})
            }
        }

        composeTestRule.onNodeWithText("Clé API").assertIsDisplayed()
    }

    @Test
    fun `renders thinking toggle`() {
        composeTestRule.setContent {
            OllamaAppTheme {
                SettingsScreen(onNavigateBack = {})
            }
        }

        composeTestRule.onNodeWithText("Afficher le thinking").assertIsDisplayed()
    }

    @Test
    fun `renders info section`() {
        composeTestRule.setContent {
            OllamaAppTheme {
                SettingsScreen(onNavigateBack = {})
            }
        }

        composeTestRule.onNodeWithText("Informations").assertIsDisplayed()
    }
}
