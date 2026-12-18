package com.example.shalatku.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.IOException

open class SalatKuSettingsRepository(
    private val dataStore: DataStore<Preferences>? = null
) {
    constructor(context: Context) : this(context.applicationContext.dataStore)

    open val roundSize: Flow<Int> =
        dataStore?.data
            ?.catch { e ->
                if (e is IOException) emit(emptyPreferences()) else throw e
            }
            ?.map { prefs ->
                prefs[SalatKuPreferencesKeys.ROUND_SIZE] ?: 33
            }
            ?: flowOf(33)

    open suspend fun setRoundSize(size: Int) {
        dataStore?.edit { prefs ->
            prefs[SalatKuPreferencesKeys.ROUND_SIZE] = size
        }
    }
}
