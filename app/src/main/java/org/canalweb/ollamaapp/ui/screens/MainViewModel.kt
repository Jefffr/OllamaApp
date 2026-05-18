package org.canalweb.ollamaapp.ui.screens

import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import org.canalweb.ollamaapp.ui.tabs.TabViewModelStoreOwner

class MainViewModel : ViewModel() {
    val viewModelStores = mutableMapOf<Long, TabViewModelStoreOwner>()
    val streamingChatIds = mutableStateMapOf<Long, Boolean>()

    fun getOrCreateStore(chatId: Long): TabViewModelStoreOwner =
        viewModelStores.getOrPut(chatId) { TabViewModelStoreOwner() }

    fun removeStore(chatId: Long) {
        viewModelStores.remove(chatId)?.clear()
        streamingChatIds.remove(chatId)
    }

    fun setChatStreaming(chatId: Long, streaming: Boolean) {
        if (streaming) streamingChatIds[chatId] = true
        else streamingChatIds.remove(chatId)
    }

    override fun onCleared() {
        viewModelStores.values.forEach { it.clear() }
        super.onCleared()
    }
}
