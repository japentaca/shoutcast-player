package com.example.shoutcastplayer.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.lastPlayedDataStore: DataStore<Preferences> by preferencesDataStore(name = "last_played")

@Singleton
class LastPlayedStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val dataStore = context.lastPlayedDataStore

    val lastPlayedStationUuidFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_PLAYED_UUID]?.takeIf { it.isNotBlank() }
    }

    suspend fun setLastPlayed(uuid: String) {
        dataStore.edit { prefs -> prefs[KEY_LAST_PLAYED_UUID] = uuid }
    }

    suspend fun clear() {
        dataStore.edit { prefs -> prefs.remove(KEY_LAST_PLAYED_UUID) }
    }

    private companion object {
        val KEY_LAST_PLAYED_UUID = stringPreferencesKey("last_played_station_uuid")
    }
}
