package dev.titusmoore.btnotifications.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.datastore: DataStore<Preferences> by preferencesDataStore(name = "bt-manager")

object PreferencesKeys {
    val PAIRED_DEVICE = stringPreferencesKey("paired_device")
}

suspend fun savePairedDevice(context: Context, address: String) {
    context.datastore.edit { prefs -> prefs[PreferencesKeys.PAIRED_DEVICE] = address }
}

fun getPairedDevice(context: Context): Flow<String?> {
    return context.datastore.data.map { prefs -> prefs[PreferencesKeys.PAIRED_DEVICE] }
}
