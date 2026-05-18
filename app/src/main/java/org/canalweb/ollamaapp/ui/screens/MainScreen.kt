package org.canalweb.ollamaapp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.canalweb.ollamaapp.navigation.OverlayNavHost

@Composable
fun MainScreen() {
    val mainViewModel: MainViewModel = viewModel()

    // Survive rotation via rememberSaveable (stored in Bundle)
    var activeChatId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isOverlay by rememberSaveable { mutableStateOf(false) }
    var overlayStartRoute by rememberSaveable { mutableStateOf("settings") }

    val overlayNavController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = !isOverlay) {
        if (activeChatId != null) activeChatId = null
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isOverlay,
        drawerContent = {
            ModalDrawerSheet {
                DrawerContent(
                    activeChatId = activeChatId,
                    streamingChatIds = mainViewModel.streamingChatIds,
                    onChatSelected = { chatId, _ ->
                        activeChatId = chatId
                        scope.launch { drawerState.close() }
                    },
                    onNewChat = {
                        overlayStartRoute = "modelSelection"
                        isOverlay = true
                        scope.launch { drawerState.close() }
                    },
                    onNavigateToSettings = {
                        overlayStartRoute = "settings"
                        isOverlay = true
                        scope.launch { drawerState.close() }
                    },
                    onChatDeleted = { chatId ->
                        mainViewModel.removeStore(chatId)
                        if (activeChatId == chatId) activeChatId = null
                    }
                )
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (isOverlay) {
                    OverlayNavHost(
                        navController = overlayNavController,
                        startRoute = overlayStartRoute,
                        onDismiss = { isOverlay = false },
                        onChatCreated = { chatId ->
                            activeChatId = chatId
                            isOverlay = false
                        }
                    )
                } else {
                    val activeId = activeChatId
                    if (activeId == null) {
                        WelcomeScreen(
                            onOpenDrawer = {
                                scope.launch { drawerState.open() }
                            },
                            onNewChat = {
                                overlayStartRoute = "modelSelection"
                                isOverlay = true
                            }
                        )
                    } else {
                        key(activeId) {
                            val store = mainViewModel.getOrCreateStore(activeId)
                            CompositionLocalProvider(
                                LocalViewModelStoreOwner provides store
                            ) {
                                ChatScreen(
                                    chatId = activeId,
                                    onNavigateBack = {
                                        scope.launch { drawerState.open() }
                                    },
                                    onStreamingChanged = { streaming ->
                                        mainViewModel.setChatStreaming(activeId, streaming)
                                    },
                                    onTitleChanged = { _ -> },
                                    onDeleteChat = {
                                        mainViewModel.removeStore(activeId)
                                        activeChatId = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
