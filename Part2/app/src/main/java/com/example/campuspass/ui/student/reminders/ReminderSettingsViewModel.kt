package com.example.campuspass.ui.student.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campuspass.data.AppContainer
import com.example.campuspass.data.repository.ReminderSettings
import com.example.campuspass.data.repository.ReminderSettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Reminder on/off switches (group's own feature). Figma frame "10 Reminder settings". */
class ReminderSettingsViewModel(
    private val repository: ReminderSettingsRepository = AppContainer.reminderSettingsRepository
) : ViewModel() {

    val settings: StateFlow<ReminderSettings> =
        repository.settings().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.current())

    fun onDayBeforeChange(enabled: Boolean) = repository.setDayBefore(enabled)

    fun onHourBeforeChange(enabled: Boolean) = repository.setHourBefore(enabled)
}
