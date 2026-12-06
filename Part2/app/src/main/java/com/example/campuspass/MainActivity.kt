package com.example.campuspass

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.campuspass.notifications.ReminderNotifications
import com.example.campuspass.ui.navigation.CampusPassApp
import com.example.campuspass.ui.theme.CampusPassTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Set when the app was opened from an event reminder notification
        val eventFromNotification = intent?.getStringExtra(ReminderNotifications.EXTRA_EVENT_ID)
        setContent {
            CampusPassTheme {
                CampusPassApp(openEventId = eventFromNotification)
            }
        }
    }
}
