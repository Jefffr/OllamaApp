package org.canalweb.ollamaapp.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.canalweb.ollamaapp.data.ModelDefaults
import org.canalweb.ollamaapp.data.ThinkingCapabilities
import org.canalweb.ollamaapp.data.api.OllamaApiProvider
import org.canalweb.ollamaapp.data.api.RetryUtil
import org.canalweb.ollamaapp.data.database.ChatEntity
import org.canalweb.ollamaapp.data.database.ModelEntity
import org.canalweb.ollamaapp.data.storage.ChatStorage
import org.canalweb.ollamaapp.data.store.SettingsDataStore

class ModelSelectionViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application)
    private val chatStorage = ChatStorage.getInstance(application)
    private val modelDao = chatStorage.modelDao

    private val _models = MutableStateFlow<List<ModelEntity>>(emptyList())
    val models: StateFlow<List<ModelEntity>> = _models.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _displayModels = MutableStateFlow<List<ModelEntity>>(emptyList())
    val displayModels: StateFlow<List<ModelEntity>> = _displayModels.asStateFlow()

    private var synced = false

    init {
        viewModelScope.launch {
            combine(_models, _searchQuery, settingsDataStore.recentModels) { models, query, recents ->
                Triple(models, query, recents)
            }.collect { (models, query, recents) ->
                val enabled = models.filter { it.enabled }
                val filtered = if (query.isBlank()) enabled
                else enabled.filter { it.id.contains(query, ignoreCase = true) }

                val (recent, other) = filtered.partition { it.id in recents }
                val sortedRecent = recent.sortedBy { recents.indexOf(it.id) }
                val sortedOther = other.sortedBy { it.id.lowercase() }

                _displayModels.value = sortedRecent + sortedOther
            }
        }
        loadModels()
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun loadModels() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            try {
                val apiKey = settingsDataStore.apiKey.first()
                if (apiKey.isBlank()) {
                    _error.value = "Clé API non configurée"
                    _isLoading.value = false
                    return@launch
                }

                // Collect cached models
                modelDao.getAllModels().collect { cached ->
                    _models.value = cached
                    if (cached.isNotEmpty() || synced) {
                        _isLoading.value = false
                        if (cached.isNotEmpty()) return@collect
                    }

                    // Cache empty, fetch from API
                    try {
                        val response = RetryUtil.withRetry {
                            OllamaApiProvider.service.listModels("Bearer $apiKey")
                        }
                        if (response.isSuccessful) {
                            val apiModels = response.body()?.data ?: emptyList()
                            val entities = apiModels.map {
                                it.toEntity(
                                    contextSize = ModelDefaults.getContextSize(it.id),
                                    thinkingLevel = if (ThinkingCapabilities.supportsThinking(it.id)) "medium" else ""
                                )
                            }
                            modelDao.deleteAll()
                            modelDao.insertAll(entities)
                            synced = true
                        } else {
                            _error.value = "Erreur ${response.code()}"
                        }
                    } catch (e: Exception) {
                        _error.value = e.message ?: "Erreur inconnue"
                    } finally {
                        _isLoading.value = false
                    }

                    return@collect
                }
            } catch (e: Exception) {
                _error.value = e.message ?: "Erreur inconnue"
                _isLoading.value = false
            }
        }
    }

    fun createChat(modelId: String, contextSize: Int, onChatCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val model = modelDao.getModelById(modelId)
            val defaultThinking = model?.thinkingLevel ?: ""
            val chat = ChatEntity(
                title = ChatEntity.DEFAULT_TITLE,
                modelId = modelId,
                contextSize = contextSize,
                thinkingLevel = defaultThinking
            )
            val chatId = chatStorage.insertChat(chat)
            settingsDataStore.saveLastUsedModel(modelId)
            settingsDataStore.addRecentModel(modelId)
            onChatCreated(chatId)
        }
    }
}
