package com.example.shalatku.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "salatku_settings")

object SalatKuPreferencesKeys {
    val ROUND_SIZE = intPreferencesKey("round_size")
}
