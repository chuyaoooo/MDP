package com.example.campuspass.ui.student.reminders

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.data.repository.ReminderSettings
import com.example.campuspass.notifications.ReminderNotifications
import com.example.campuspass.notifications.ReminderType
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusDivider
import com.example.campuspass.ui.components.CampusToggle
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun ReminderSettingsRoute(onBack: () -> Unit, viewModel: ReminderSettingsViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsState()
    val nextEvent by viewModel.nextBookedEvent.collectAsState()
    val context = LocalContext.current

    // Re-check notification permission whenever the screen comes back (e.g. after visiting Android settings)
    var notificationsAllowed by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = granted
    }
    // Android 13+ needs the user's permission before any reminder can appear
    fun askIfNeeded(enabled: Boolean) {
        if (enabled && !notificationsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    ReminderSettingsScreen(
        settings = settings,
        notificationsAllowed = notificationsAllowed,
        onBack = onBack,
        onDayBeforeChange = { viewModel.onDayBeforeChange(it); askIfNeeded(it) },
        onHourBeforeChange = { viewModel.onHourBeforeChange(it); askIfNeeded(it) },
        onCheckInOpensChange = { viewModel.onCheckInOpensChange(it); askIfNeeded(it) },
        // Shows the reminder straight away, so it can be checked without waiting an hour
        onSendTestReminder = nextEvent?.let { event ->
            {
                if (notificationsAllowed) ReminderNotifications.show(context, event, ReminderType.HOUR_BEFORE)
                else askIfNeeded(true)
            }
        },
        onOpenSystemSettings = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    )
}

/** Figma frame "10 Reminder settings". */
@Composable
fun ReminderSettingsScreen(
    settings: ReminderSettings,
    notificationsAllowed: Boolean,
    onBack: () -> Unit,
    onDayBeforeChange: (Boolean) -> Unit,
    onHourBeforeChange: (Boolean) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onCheckInOpensChange: (Boolean) -> Unit = {},
    onSendTestReminder: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Reminder settings", onBack = onBack)

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Event reminders", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Choose when to receive a push notification for your booked events.",
                style = MaterialTheme.typography.bodyMedium
            )

            Column {
                CampusDivider()
                ReminderRow("1 day before", settings.dayBefore, onDayBeforeChange)
                CampusDivider()
                ReminderRow("1 hour before", settings.hourBefore, onHourBeforeChange)
                CampusDivider()
                ReminderRow("When check-in opens", settings.checkInOpens, onCheckInOpensChange)
                CampusDivider()
            }

            Text(
                "Changes save automatically. Reminders use the event's start time.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Text(
                text = "Device notifications: ${if (notificationsAllowed) "allowed" else "blocked"}",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "Open Android notification settings",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenSystemSettings)
            )
            if (onSendTestReminder != null) {
                SecondaryButton(text = "Send a test reminder", onClick = onSendTestReminder)
            }
        }
    }
}

/** One reminder option: label, "On"/"Off" text and the toggle, 66dp tall. */
@Composable
private fun ReminderRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(66.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(if (checked) "On" else "Off", style = MaterialTheme.typography.bodySmall, color = Color.Black)
        CampusToggle(checked = checked, onCheckedChange = onChange)
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun ReminderSettingsPreview() {
    CampusPassTheme {
        ReminderSettingsScreen(ReminderSettings(), true, {}, {}, {}, {})
    }
}
