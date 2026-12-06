package com.example.campuspass.data.repository

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Which reminders the student wants before their booked events (group's own feature). */
data class ReminderSettings(
    val dayBefore: Boolean = false,
    val hourBefore: Boolean = true,
    /** When the event's check-in window opens (15 minutes before the start). */
    val checkInOpens: Boolean = true
)

interface ReminderSettingsRepository {
    fun settings(): Flow<ReminderSettings>
    fun current(): ReminderSettings
    fun setDayBefore(enabled: Boolean)
    fun setHourBefore(enabled: Boolean)
    fun setCheckInOpens(enabled: Boolean)
}

/** Saves the choices on the phone so they survive restarts ("Changes save automatically"). */
class SharedPrefsReminderSettingsRepository(context: Context) : ReminderSettingsRepository {

    private val prefs = context.getSharedPreferences("reminder_settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        ReminderSettings(
            dayBefore = prefs.getBoolean(KEY_DAY, false),
            hourBefore = prefs.getBoolean(KEY_HOUR, true),
            checkInOpens = prefs.getBoolean(KEY_CHECK_IN, true)
        )
    )

    override fun settings(): Flow<ReminderSettings> = state
    override fun current(): ReminderSettings = state.value

    override fun setDayBefore(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAY, enabled).apply()
        state.update { it.copy(dayBefore = enabled) }
    }

    override fun setHourBefore(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HOUR, enabled).apply()
        state.update { it.copy(hourBefore = enabled) }
    }

    override fun setCheckInOpens(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CHECK_IN, enabled).apply()
        state.update { it.copy(checkInOpens = enabled) }
    }

    private companion object {
        const val KEY_DAY = "day_before"
        const val KEY_HOUR = "hour_before"
        const val KEY_CHECK_IN = "check_in_opens"
    }
}

/** Version without storage, for tests and previews. */
class InMemoryReminderSettingsRepository(initial: ReminderSettings = ReminderSettings()) : ReminderSettingsRepository {
    private val state = MutableStateFlow(initial)
    override fun settings(): Flow<ReminderSettings> = state
    override fun current(): ReminderSettings = state.value
    override fun setDayBefore(enabled: Boolean) = state.update { it.copy(dayBefore = enabled) }
    override fun setHourBefore(enabled: Boolean) = state.update { it.copy(hourBefore = enabled) }
    override fun setCheckInOpens(enabled: Boolean) = state.update { it.copy(checkInOpens = enabled) }
}
