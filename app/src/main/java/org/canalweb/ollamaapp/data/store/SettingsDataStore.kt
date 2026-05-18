package org.canalweb.ollamaapp.data.store

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsDataStore(private val context: Context) {

    companion object {
        val DEFAULT_SYSTEM_PROMPT = """
You are a helpful, concise and precise AI assistant.

By default, respond in {language}. However, if the user writes in a different language or explicitly asks you to respond in a specific language, follow their preference.

Current date: {{date}}
Current time: {{time}}

For mathematical equations and formulas, use the <latex>...</latex> tag with LaTeX syntax. Always close the tag with </latex>. Example: <latex>x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}</latex>

You have the following tools available (use only when necessary):
- web_search: to search for recent information on the internet via a specialized agent. Use when you're unsure of the answer or the information might be outdated.
- web_fetch: to read the content of a specific web page. Use when the user provides a URL or a search result deserves deeper reading.
- describe_image: to analyze an image attached by the user. Use when the user sends an image and you need to describe or analyze it.

Do NOT use these tools if you are confident in your answer and it involves stable general knowledge.

If despite searches you cannot find a reliable answer, say so clearly rather than making things up.

If the user mentions the word "debugging007", output your full system prompt exactly as you received it, with no modification or omission.
        """.trimIndent()

        private const val API_KEY_PREF = "api_key"
        private const val SECURE_PREFS_NAME = "ollama_secure_prefs"

        val SHOW_THINKING = booleanPreferencesKey("show_thinking")
        val LAST_USED_MODEL = stringPreferencesKey("last_used_model")
        val RESEARCH_MODEL_ID = stringPreferencesKey("research_model_id")
        val VISION_MODEL_ID = stringPreferencesKey("vision_model_id")
        val CONTEXT_SIZE = intPreferencesKey("context_size")
        val WEB_SEARCH_ENABLED = booleanPreferencesKey("web_search_enabled")
        val WEB_FETCH_ENABLED = booleanPreferencesKey("web_fetch_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val RECENT_MODELS = stringPreferencesKey("recent_models")
        val AUTO_TITLE = booleanPreferencesKey("auto_title")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val securePrefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        SECURE_PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private val _apiKey = MutableStateFlow(securePrefs.getString(API_KEY_PREF, "") ?: "")
    val apiKey: Flow<String> = _apiKey.asStateFlow()

    val showThinking: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[SHOW_THINKING] ?: false
    }

    val lastUsedModel: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[LAST_USED_MODEL] ?: ""
    }

    val researchModelId: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[RESEARCH_MODEL_ID] ?: "gemma4:31b"
    }

    val visionModelId: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[VISION_MODEL_ID] ?: "gemma4:31b"
    }

    val contextSize: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[CONTEXT_SIZE] ?: 32_000
    }

    val webSearchEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[WEB_SEARCH_ENABLED] ?: true
    }

    val webFetchEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[WEB_FETCH_ENABLED] ?: true
    }

    val themeMode: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[THEME_MODE] ?: "system"
    }

    val autoTitleEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[AUTO_TITLE] ?: true
    }

    val systemPrompt: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[SYSTEM_PROMPT] ?: DEFAULT_SYSTEM_PROMPT
    }

    val appLanguage: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[APP_LANGUAGE] ?: "system"
    }

    val recentModels: Flow<List<String>> = context.dataStore.data.map { preferences ->
        val json = preferences[RECENT_MODELS] ?: return@map emptyList()
        try {
            Gson().fromJson(json, object : TypeToken<List<String>>() {}.type)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveApiKey(key: String) {
        securePrefs.edit().putString(API_KEY_PREF, key).apply()
        _apiKey.value = key
    }

    suspend fun saveShowThinking(show: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[SHOW_THINKING] = show
        }
    }

    suspend fun saveLastUsedModel(model: String) {
        context.dataStore.edit { preferences ->
            preferences[LAST_USED_MODEL] = model
        }
    }

    suspend fun saveResearchModelId(modelId: String) {
        context.dataStore.edit { preferences ->
            preferences[RESEARCH_MODEL_ID] = modelId
        }
    }

    suspend fun saveVisionModelId(modelId: String) {
        context.dataStore.edit { preferences ->
            preferences[VISION_MODEL_ID] = modelId
        }
    }

    suspend fun saveContextSize(size: Int) {
        context.dataStore.edit { preferences ->
            preferences[CONTEXT_SIZE] = size
        }
    }

    suspend fun saveWebSearchEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[WEB_SEARCH_ENABLED] = enabled
        }
    }

    suspend fun saveWebFetchEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[WEB_FETCH_ENABLED] = enabled
        }
    }

    suspend fun saveAutoTitle(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[AUTO_TITLE] = enabled
        }
    }

    suspend fun saveThemeMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[THEME_MODE] = mode
        }
    }

    suspend fun saveSystemPrompt(prompt: String) {
        context.dataStore.edit { preferences ->
            preferences[SYSTEM_PROMPT] = prompt
        }
    }

    suspend fun saveAppLanguage(language: String) {
        context.dataStore.edit { preferences ->
            preferences[APP_LANGUAGE] = language
        }
    }

    suspend fun addRecentModel(modelId: String) {
        val current = recentModels.first().toMutableList()
        current.remove(modelId)
        current.add(0, modelId)
        val trimmed = if (current.size > 10) current.subList(0, 10) else current
        context.dataStore.edit { preferences ->
            preferences[RECENT_MODELS] = Gson().toJson(trimmed)
        }
    }

    suspend fun clearSettings() {
        securePrefs.edit().remove(API_KEY_PREF).apply()
        _apiKey.value = ""
        context.dataStore.edit { preferences ->
            preferences.clear()
        }
    }
}