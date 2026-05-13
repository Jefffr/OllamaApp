package org.canalweb.ollamaapp.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.canalweb.ollamaapp.data.ModelDefaults
import org.canalweb.ollamaapp.data.ThinkingCapabilities
import org.canalweb.ollamaapp.data.api.OllamaApiProvider
import org.canalweb.ollamaapp.data.api.RetryUtil
import org.canalweb.ollamaapp.data.database.ModelEntity
import org.canalweb.ollamaapp.data.storage.ChatStorage
import org.canalweb.ollamaapp.data.store.SettingsDataStore

class ModelManagementViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application)
    private val chatStorage = ChatStorage.getInstance(application)
    private val modelDao = chatStorage.modelDao

    private val _models = MutableStateFlow<List<ModelEntity>>(emptyList())
    val models: StateFlow<List<ModelEntity>> = _models.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _researchModelId = MutableStateFlow("")
    val researchModelId: StateFlow<String> = _researchModelId.asStateFlow()

    private val _visionModelId = MutableStateFlow("")
    val visionModelId: StateFlow<String> = _visionModelId.asStateFlow()

    init {
        viewModelScope.launch {
            modelDao.getAllModels().collect { _models.value = it }
        }
        viewModelScope.launch {
            settingsDataStore.researchModelId.collect { _researchModelId.value = it }
        }
        viewModelScope.launch {
            settingsDataStore.visionModelId.collect { _visionModelId.value = it }
        }
    }

    fun refreshModels() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val key = settingsDataStore.apiKey.first()
                if (key.isBlank()) return@launch

                val response = RetryUtil.withRetry {
                    OllamaApiProvider.service.listModels("Bearer $key")
                }
                if (response.isSuccessful) {
                    val apiModels = response.body()?.data ?: emptyList()
                    // Preserve existing config for known models
                    val existing = modelDao.getAllModels().first()
                    val existingMap = existing.associateBy { it.id }

                    val merged = apiModels.map { apiModel ->
                        existingMap[apiModel.id]?.let { existing ->
                            apiModel.toEntity(
                                enabled = existing.enabled,
                                contextSize = existing.contextSize,
                                thinkingLevel = existing.thinkingLevel
                            )
                        } ?: apiModel.toEntity(
                            contextSize = ModelDefaults.getContextSize(apiModel.id),
                            thinkingLevel = if (ThinkingCapabilities.supportsThinking(apiModel.id)) "medium" else ""
                        )
                    }

                    modelDao.deleteAll()
                    modelDao.insertAll(merged)
                }
            } catch (_: Exception) {
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun toggleModel(id: String, enabled: Boolean) {
        viewModelScope.launch {
            modelDao.getModelById(id)?.let { model ->
                modelDao.updateModel(model.copy(enabled = enabled))
            }
        }
    }

    fun updateModelContextSize(id: String, size: Int) {
        viewModelScope.launch {
            modelDao.getModelById(id)?.let { model ->
                modelDao.updateModel(model.copy(contextSize = size))
            }
        }
    }

    fun updateModelThinkingLevel(id: String, level: String) {
        viewModelScope.launch {
            modelDao.getModelById(id)?.let { model ->
                modelDao.updateModel(model.copy(thinkingLevel = level))
            }
        }
    }

    fun updateResearchModelId(modelId: String) {
        viewModelScope.launch {
            settingsDataStore.saveResearchModelId(modelId)
        }
    }

    fun updateVisionModelId(modelId: String) {
        viewModelScope.launch {
            settingsDataStore.saveVisionModelId(modelId)
        }
    }
}

internal fun org.canalweb.ollamaapp.data.api.Model.toEntity(
    enabled: Boolean = true,
    contextSize: Int = 32_000,
    thinkingLevel: String = ""
) = ModelEntity(id = id, enabled = enabled, contextSize = contextSize, thinkingLevel = thinkingLevel)
