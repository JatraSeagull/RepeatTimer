package uk.co.jatra.repeattimer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsManager(private val context: Context) {

    companion object {
        val MINUTES_KEY = stringPreferencesKey("minutes")
        val SECONDS_KEY = stringPreferencesKey("seconds")
        val RINGTONE_URI_KEY = stringPreferencesKey("ringtone_uri")
        val RINGTONE_NAME_KEY = stringPreferencesKey("ringtone_name")
    }

    val minutesFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[MINUTES_KEY] ?: "0"
    }

    val secondsFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[SECONDS_KEY] ?: "10"
    }

    val ringtoneUriFlow: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[RINGTONE_URI_KEY]
    }

    val ringtoneNameFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[RINGTONE_NAME_KEY] ?: "Default Alarm"
    }

    suspend fun saveSettings(minutes: String, seconds: String, ringtoneUri: String?, ringtoneName: String) {
        context.dataStore.edit { preferences ->
            preferences[MINUTES_KEY] = minutes
            preferences[SECONDS_KEY] = seconds
            if (ringtoneUri != null) {
                preferences[RINGTONE_URI_KEY] = ringtoneUri
            } else {
                preferences.remove(RINGTONE_URI_KEY)
            }
            preferences[RINGTONE_NAME_KEY] = ringtoneName
        }
    }
}
