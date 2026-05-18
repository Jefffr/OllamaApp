package org.canalweb.ollamaapp.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.canalweb.ollamaapp.R
import org.canalweb.ollamaapp.data.api.OllamaApiProvider
import org.canalweb.ollamaapp.data.api.RetryUtil
import org.canalweb.ollamaapp.data.store.SettingsDataStore

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application)

    private val _apiKey = MutableStateFlow("")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    private val _showThinking = MutableStateFlow(false)
    val showThinking: StateFlow<Boolean> = _showThinking.asStateFlow()

    private val _testResult = MutableStateFlow<Result<String>?>(null)
    val testResult: StateFlow<Result<String>?> = _testResult.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _researchModelId = MutableStateFlow("")
    val researchModelId: StateFlow<String> = _researchModelId.asStateFlow()

    private val _availableModels = MutableStateFlow<List<String>>(emptyList())
    val availableModels: StateFlow<List<String>> = _availableModels.asStateFlow()

    private val _contextSize = MutableStateFlow(32_000)
    val contextSize: StateFlow<Int> = _contextSize.asStateFlow()

    private val _webSearchEnabled = MutableStateFlow(false)
    val webSearchEnabled: StateFlow<Boolean> = _webSearchEnabled.asStateFlow()

    private val _webFetchEnabled = MutableStateFlow(false)
    val webFetchEnabled: StateFlow<Boolean> = _webFetchEnabled.asStateFlow()

    private val _autoTitleEnabled = MutableStateFlow(true)
    val autoTitleEnabled: StateFlow<Boolean> = _autoTitleEnabled.asStateFlow()

    private val _themeMode = MutableStateFlow("system")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _appLanguage = MutableStateFlow("system")
    val appLanguage: StateFlow<String> = _appLanguage.asStateFlow()

    init {
        viewModelScope.launch {
            settingsDataStore.apiKey.collect { key ->
                _apiKey.value = key
                if (key.isNotBlank()) loadAvailableModels()
            }
        }
        viewModelScope.launch {
            settingsDataStore.showThinking.collect { show ->
                _showThinking.value = show
            }
        }
        viewModelScope.launch {
            settingsDataStore.researchModelId.collect { modelId ->
                _researchModelId.value = modelId
            }
        }
        viewModelScope.launch {
            settingsDataStore.contextSize.collect { size ->
                _contextSize.value = size
            }
        }
        viewModelScope.launch {
            settingsDataStore.webSearchEnabled.collect { enabled ->
                _webSearchEnabled.value = enabled
            }
        }
        viewModelScope.launch {
            settingsDataStore.webFetchEnabled.collect { enabled ->
                _webFetchEnabled.value = enabled
            }
        }
        viewModelScope.launch {
            settingsDataStore.autoTitleEnabled.collect { enabled ->
                _autoTitleEnabled.value = enabled
            }
        }
        viewModelScope.launch {
            settingsDataStore.themeMode.collect { mode ->
                _themeMode.value = mode
            }
        }
        viewModelScope.launch {
            settingsDataStore.appLanguage.collect { lang ->
                _appLanguage.value = lang
            }
        }
    }

    fun loadAvailableModels() {
        viewModelScope.launch {
            try {
                val key = _apiKey.value
                if (key.isBlank()) return@launch
                val response = RetryUtil.withRetry {
                    OllamaApiProvider.service.listModels("Bearer $key")
                }
                if (response.isSuccessful) {
                    _availableModels.value = response.body()?.data?.map { it.id } ?: emptyList()
                }
            } catch (_: Exception) {
                // Silently fail — models will be loaded when API key is set
            }
        }
    }

    fun updateResearchModelId(modelId: String) {
        viewModelScope.launch {
            settingsDataStore.saveResearchModelId(modelId)
        }
    }

    fun updateContextSize(size: Int) {
        viewModelScope.launch {
            settingsDataStore.saveContextSize(size)
        }
    }

    fun updateApiKey(key: String) {
        viewModelScope.launch {
            settingsDataStore.saveApiKey(key)
        }
    }

    fun updateShowThinking(show: Boolean) {
        viewModelScope.launch {
            settingsDataStore.saveShowThinking(show)
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val key = _apiKey.value
                if (key.isBlank()) {
                    _testResult.value = Result.failure(Exception(getApplication<Application>().getString(R.string.error_empty_key)))
                    return@launch
                }

                val response = RetryUtil.withRetry {
                    OllamaApiProvider.service.listModels("Bearer $key")
                }

                if (response.isSuccessful) {
                    val models = response.body()
                    val count = models?.data?.size ?: 0
                    _availableModels.value = models?.data?.map { it.id } ?: emptyList()
                    _testResult.value = Result.success(getApplication<Application>().getString(R.string.models_available, count))
                } else {
                    _testResult.value = Result.failure(
                        Exception(getApplication<Application>().getString(R.string.error_http_code, response.code(), response.errorBody()?.string() ?: ""))
                    )
                }
            } catch (e: Exception) {
                _testResult.value = Result.failure(e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateWebSearchEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.saveWebSearchEnabled(enabled)
        }
    }

    fun updateWebFetchEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.saveWebFetchEnabled(enabled)
        }
    }

    fun updateAutoTitle(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.saveAutoTitle(enabled)
        }
    }

    fun updateThemeMode(mode: String) {
        viewModelScope.launch {
            settingsDataStore.saveThemeMode(mode)
        }
    }

    fun updateAppLanguage(language: String) {
        runBlocking {
            settingsDataStore.saveAppLanguage(language)
        }
    }

    fun clearTestResult() {
        _testResult.value = null
    }
}