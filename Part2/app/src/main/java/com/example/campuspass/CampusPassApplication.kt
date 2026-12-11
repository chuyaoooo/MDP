package com.example.campuspass

import android.app.Application
import com.example.campuspass.data.AppContainer
import com.example.campuspass.notifications.BookingAlertWatcher
import com.example.campuspass.notifications.ReminderNotifications
import com.example.campuspass.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Starts once when the app launches: sets up repositories, event reminders and booking alerts. */
class CampusPassApplication : Application() {

    /** Lives as long as the app process, for background work like reminder scheduling. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
        ReminderNotifications.createChannel(this)
        ReminderScheduler(this).start(appScope)
        // Stories S-10 and S-04: tell the student when points are removed or a place is offered
        BookingAlertWatcher(this).start(appScope)
    }
}
