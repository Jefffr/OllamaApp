package org.canalweb.ollamaapp.ui.tabs

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf

class DrawerChatState {
    val activeChatId = mutableStateOf<Long?>(null)
    val streamingChatIds = mutableStateMapOf<Long, Boolean>()

    fun setChatStreaming(chatId: Long, streaming: Boolean) {
        if (streaming) streamingChatIds[chatId] = true
        else streamingChatIds.remove(chatId)
    }
}
