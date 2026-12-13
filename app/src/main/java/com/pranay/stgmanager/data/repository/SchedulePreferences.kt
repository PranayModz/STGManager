package com.pranay.stgmanager.data.repository

import com.pranay.stgmanager.data.workspace.Workspace
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.core.DataStore

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.scheduleStore by preferencesDataStore(
    name = "schedule_settings"
)

private val accountStores = mutableMapOf<String, DataStore<Preferences>>()

@Synchronized
private fun workspaceStore(context: Context): DataStore<Preferences> {
    val key = Workspace.token(context)
    if (key == Workspace.GUEST) return Workspace.base(context).scheduleStore
    return accountStores.getOrPut(key) {
        PreferenceDataStoreFactory.create(produceFile = {
            Workspace.base(context).preferencesDataStoreFile("schedule_settings_$key")
        })
    }
}

data class SleepSettings(
    val enabled: Boolean = true,
    val sleepTime: String = "23:00",
    val wakeTime: String = "07:00"
)

class SchedulePreferences(context: Context) {

    private val alarmContext = context.applicationContext


    private val store =
        workspaceStore(context)

    private companion object {
        val ENABLED = booleanPreferencesKey("sleep_enabled")
        val SLEEP = stringPreferencesKey("sleep_time")
        val WAKE = stringPreferencesKey("wake_time")
    }

    val settings = store.data.map { prefs ->
        SleepSettings(
            enabled = prefs[ENABLED] ?: (Workspace.token(alarmContext) == Workspace.GUEST),
            sleepTime = prefs[SLEEP] ?: "23:00",
            wakeTime = prefs[WAKE] ?: "07:00"
        )
    }

    suspend fun save(settings: SleepSettings, scheduleAlarms: Boolean = true) {

        require(settings.sleepTime != settings.wakeTime)

        store.edit { prefs ->
            prefs[ENABLED] = settings.enabled
            prefs[SLEEP] = settings.sleepTime
            prefs[WAKE] = settings.wakeTime
        }
    
// STG_SLEEP_ALARM_CONNECTION
        if (scheduleAlarms) com.pranay.stgmanager.reminder.SleepAlarmScheduler.scheduleAll(
            alarmContext,
            settings
        )
}
}
