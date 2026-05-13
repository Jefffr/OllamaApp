package org.canalweb.ollamaapp.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import org.canalweb.ollamaapp.data.database.ChatEntity
import org.canalweb.ollamaapp.data.storage.ChatStorage

@OptIn(ExperimentalCoroutinesApi::class)
class ChatListViewModel(application: Application) : AndroidViewModel(application) {

    private val chatStorage = ChatStorage.getInstance(application)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _chats = MutableStateFlow<List<ChatEntity>>(emptyList())
    val chats: StateFlow<List<ChatEntity>> = _chats.asStateFlow()

    private val _showDeleteDialog = MutableStateFlow<ChatEntity?>(null)
    val showDeleteDialog: StateFlow<ChatEntity?> = _showDeleteDialog.asStateFlow()

    private val _deletedChatId = MutableStateFlow<Long?>(null)
    val deletedChatId: StateFlow<Long?> = _deletedChatId.asStateFlow()

    private var collectJob: Job? = null

    init {
        collectJob = viewModelScope.launch {
            _searchQuery.flatMapLatest { query ->
                if (query.isBlank()) {
                    chatStorage.getAllChatsFlow()
                } else {
                    chatStorage.searchChatsFlow(query)
                }
            }.collect { chatList ->
                _chats.value = chatList
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun onChatDelete(chat: ChatEntity) {
        _showDeleteDialog.value = chat
    }

    fun dismissDeleteDialog() {
        _showDeleteDialog.value = null
    }

    fun confirmDelete() {
        viewModelScope.launch {
            _showDeleteDialog.value?.let { chat ->
                chatStorage.deleteChat(chat)
                val deletedId = chat.id
                _showDeleteDialog.value = null
                _deletedChatId.value = deletedId
            }
        }
    }

    fun clearDeletedChatId() {
        _deletedChatId.value = null
    }

    override fun onCleared() {
        super.onCleared()
        collectJob?.cancel()
    }
}
