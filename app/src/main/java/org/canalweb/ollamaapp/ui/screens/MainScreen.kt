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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.canalweb.ollamaapp.navigation.OverlayNavHost
import org.canalweb.ollamaapp.ui.tabs.DrawerChatState
import org.canalweb.ollamaapp.ui.tabs.TabViewModelStoreOwner

@Composable
fun MainScreen() {
    val chatState = remember { DrawerChatState() }
    val viewModelStores = remember { mutableMapOf<Long, TabViewModelStoreOwner>() }
    val overlayNavController = rememberNavController()
    var isOverlay by remember { mutableStateOf(false) }
    var overlayStartRoute by remember { mutableStateOf("settings") }
    val snackbarHostState = remember { SnackbarHostState() }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = !isOverlay) {
        if (chatState.activeChatId.value != null) {
            chatState.activeChatId.value = null
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isOverlay,
        drawerContent = {
            ModalDrawerSheet {
                DrawerContent(
                    activeChatId = chatState.activeChatId.value,
                    streamingChatIds = chatState.streamingChatIds,
                    onChatSelected = { chatId, _ ->
                        chatState.activeChatId.value = chatId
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
                        viewModelStores.remove(chatId)?.clear()
                        chatState.setChatStreaming(chatId, false)
                        if (chatState.activeChatId.value == chatId) {
                            chatState.activeChatId.value = null
                        }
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
                            chatState.activeChatId.value = chatId
                            isOverlay = false
                        }
                    )
                } else {
                    val activeId = chatState.activeChatId.value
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
                            var store = viewModelStores[activeId]
                            if (store == null) {
                                store = TabViewModelStoreOwner()
                                viewModelStores[activeId] = store
                            }
                            CompositionLocalProvider(
                                LocalViewModelStoreOwner provides store
                            ) {
                                ChatScreen(
                                    chatId = activeId,
                                    onNavigateBack = {
                                        scope.launch { drawerState.open() }
                                    },
                                    onStreamingChanged = { streaming ->
                                        chatState.setChatStreaming(activeId, streaming)
                                    },
                                    onTitleChanged = { _ -> },
                                    onDeleteChat = {
                                        viewModelStores.remove(activeId)?.clear()
                                        chatState.setChatStreaming(activeId, false)
                                        chatState.activeChatId.value = null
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
