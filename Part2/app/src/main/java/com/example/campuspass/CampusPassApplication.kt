package com.example.campuspass

import android.app.Application
import com.example.campuspass.data.AppContainer
import com.example.campuspass.notifications.ReminderNotifications
import com.example.campuspass.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Starts once when the app launches: sets up repositories and event reminders. */
class CampusPassApplication : Application() {

    /** Lives as long as the app process, for background work like reminder scheduling. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
        ReminderNotifications.createChannel(this)
        ReminderScheduler(this).start(appScope)
    }
}
