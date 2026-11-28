package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.AssistantSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.babySettingsDataStore by preferencesDataStore(name = "baby_ai_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val WEATHER_CITY = stringPreferencesKey("default_weather_city")
        val STANDBY_ENABLED = booleanPreferencesKey("background_standby_enabled")
    }

    val settingsFlow: Flow<AssistantSettings> = context.babySettingsDataStore.data.map { prefs ->
        AssistantSettings(
            language = AssistantLanguage.fromCode(prefs[Keys.LANGUAGE]),
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: true,
            isMuted = prefs[Keys.IS_MUTED] ?: false,
            voiceVolume = (prefs[Keys.VOICE_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.8f),
            defaultWeatherCity = prefs[Keys.WEATHER_CITY] ?: "Sambalpur",
            backgroundStandbyEnabled = prefs[Keys.STANDBY_ENABLED] ?: false
        )
    }

    suspend fun setLanguage(language: AssistantLanguage) {
        context.babySettingsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.babySettingsDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setMuted(muted: Boolean) {
        context.babySettingsDataStore.edit { it[Keys.IS_MUTED] = muted }
    }

    suspend fun setVoiceVolume(volume: Float) {
        context.babySettingsDataStore.edit { it[Keys.VOICE_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.babySettingsDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setDefaultWeatherCity(city: String) {
        val trimmed = city.trim()
        if (trimmed.isNotEmpty()) {
            context.babySettingsDataStore.edit { it[Keys.WEATHER_CITY] = trimmed }
        }
    }

    suspend fun setBackgroundStandby(enabled: Boolean) {
        context.babySettingsDataStore.edit { it[Keys.STANDBY_ENABLED] = enabled }
    }
}
