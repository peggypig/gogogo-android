package cn.peggypig.gogogo.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "gogogo_settings")

class ConfigRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val config: Flow<AppConfig> = context.dataStore.data.map { preferences ->
        val raw = preferences[CONFIG_KEY] ?: return@map AppConfig()
        runCatching { json.decodeFromString<AppConfig>(raw) }.getOrElse { AppConfig() }
    }

    suspend fun current(): AppConfig = config.first()

    suspend fun save(config: AppConfig) {
        context.dataStore.edit { preferences ->
            preferences[CONFIG_KEY] = json.encodeToString(config)
        }
    }

    companion object {
        private val CONFIG_KEY = stringPreferencesKey("config")
    }
}
