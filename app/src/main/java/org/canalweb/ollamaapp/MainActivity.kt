package org.canalweb.ollamaapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.canalweb.ollamaapp.data.store.SettingsDataStore
import org.canalweb.ollamaapp.utils.AppLanguage
import org.canalweb.ollamaapp.ui.screens.MainScreen
import org.canalweb.ollamaapp.ui.theme.OllamaAppTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AppLanguage.init()
        val settingsDataStore = SettingsDataStore(applicationContext)
        runBlocking {
            val lang = settingsDataStore.appLanguage.first()
            if (lang != "system") {
                val locale = Locale(lang)
                Locale.setDefault(locale)
                val config = resources.configuration
                config.setLocale(locale)
                resources.updateConfiguration(config, resources.displayMetrics)
            }
        }

        enableEdgeToEdge()
        setContent {
            OllamaAppTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen()
                }
            }
        }
    }
}
