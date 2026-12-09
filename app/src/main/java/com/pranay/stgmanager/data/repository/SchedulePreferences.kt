package com.pranay.stgmanager.data.repository

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.scheduleStore by preferencesDataStore(
    name = "schedule_settings"
)

data class SleepSettings(
    val enabled: Boolean = true,
    val sleepTime: String = "23:00",
    val wakeTime: String = "07:00"
)

class SchedulePreferences(context: Context) {

    private val alarmContext = context.applicationContext


    private val store =
        context.applicationContext.scheduleStore

    private companion object {
        val ENABLED = booleanPreferencesKey("sleep_enabled")
        val SLEEP = stringPreferencesKey("sleep_time")
        val WAKE = stringPreferencesKey("wake_time")
    }

    val settings = store.data.map { prefs ->
        SleepSettings(
            enabled = prefs[ENABLED] ?: true,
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

