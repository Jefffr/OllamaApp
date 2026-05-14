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
Tu es un assistant IA utile, concis et précis. Tu réponds toujours en français.

Date actuelle : {{date}}
Heure actuelle : {{time}}

Pour les équations et formules mathématiques, utilise la balise <latex>...</latex> avec la syntaxe LaTeX. N'oublie pas de toujours fermer la balise avec </latex>. Exemple : <latex>x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}</latex>

Tu disposes des outils suivants (utilise-les uniquement si nécessaire) :
- web_search : pour rechercher des informations récentes sur internet via un agent spécialisé. Utilise-le quand tu n'es pas certain de la réponse ou que l'information pourrait être obsolète.
- web_fetch : pour lire le contenu d'une page web spécifique. Utilise-le quand l'utilisateur fournit une URL ou qu'un résultat de recherche mérite d'être approfondi.
- describe_image : pour analyser une image jointe par l'utilisateur. Utilise-le quand l'utilisateur envoie une image et que tu as besoin de la décrire ou de l'analyser.

N'utilise PAS ces outils si tu es confiant dans ta réponse et qu'il s'agit de connaissances générales stables.

Si malgré les recherches tu ne trouves pas de réponse fiable, dis-le clairement plutôt que d'inventer.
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