package com.example.campuspass.ui.student.checkin

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusTextField
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.PlaceholderGrey
import com.example.campuspass.ui.theme.SystemGrey
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White

@Composable
fun CheckInRoute(viewModel: CheckInViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var cameraAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraAllowed = granted
    }
    // Ask for the camera the first time the screen opens
    LaunchedEffect(Unit) {
        if (!cameraAllowed) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    CheckInScreen(
        state = state,
        cameraAllowed = cameraAllowed,
        onAllowCamera = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        onQrScanned = viewModel::onQrScanned,
        onOpenManualEntry = viewModel::onOpenManualEntry,
        onDismissManualEntry = viewModel::onDismissManualEntry,
        onManualCodeChange = viewModel::onManualCodeChange,
        onSubmitManualCode = viewModel::onSubmitManualCode,
        onDismissMessage = viewModel::onDismissMessage
    )
}

/** Figma frame "12 QR check-in". */
@Composable
fun CheckInScreen(
    state: CheckInUiState,
    cameraAllowed: Boolean,
    onAllowCamera: () -> Unit,
    onQrScanned: (String) -> Unit,
    onOpenManualEntry: () -> Unit,
    onDismissManualEntry: () -> Unit,
    onManualCodeChange: (String) -> Unit,
    onSubmitManualCode: () -> Unit,
    onDismissMessage: () -> Unit
) {
    if (state.isManualEntryOpen) {
        ManualCodeDialog(state.manualCode, onManualCodeChange, onSubmitManualCode, onDismissManualEntry)
    }

    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "QR check-in")

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Scan the event QR code", style = MaterialTheme.typography.titleMedium)
            Text(
                "Use the code displayed at the event to confirm your attendance.",
                style = MaterialTheme.typography.bodyMedium
            )

            // Scan area: live camera when allowed, otherwise the Figma placeholder with a way to allow it
            Box(
                modifier = Modifier.fillMaxWidth().height(250.dp).background(PlaceholderGrey).outlined(),
                contentAlignment = Alignment.Center
            ) {
                if (cameraAllowed && state.expected?.isOpen == true && state.message == null) {
                    QrScanner(onQrScanned = onQrScanned, modifier = Modifier.fillMaxSize())
                } else {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (cameraAllowed) "Camera preview" else "Camera access needed",
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = when {
                                !cameraAllowed -> "Allow the camera to scan, or enter the code manually."
                                state.message != null -> "Scanning paused"
                                state.expected?.isOpen != true -> "Scanning starts when check-in opens"
                                else -> "QR scan area"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                        if (!cameraAllowed) {
                            SecondaryButton(text = "Allow camera", onClick = onAllowCamera)
                        }
                    }
                }
            }

            state.message?.let { message ->
                ResultBox(message = message, onDismiss = onDismissMessage)
            }

            val expected = state.expected
            if (expected != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(expected.title, style = MaterialTheme.typography.titleSmall)
                    Text(expected.detailsLine, style = MaterialTheme.typography.bodySmall)
                    Text(expected.note, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            } else if (!state.isLoading) {
                Text(
                    "You have no upcoming bookings to check in to. Book an event on the Home tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            if (expected != null) {
                SecondaryButton(text = "Enter check-in code manually", onClick = onOpenManualEntry)
            }
        }
    }
}

/** Result of the last scan: navy outline when it worked, grey when it did not. */
@Composable
private fun ResultBox(message: CheckInMessage, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SystemGrey)
            .border(if (message.isSuccess) 2.dp else 1.dp, if (message.isSuccess) Color(0xFF10263B) else Color(0xFFAAAAAA))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(message.title, style = MaterialTheme.typography.titleMedium)
        Text(message.body, style = MaterialTheme.typography.bodyMedium)
        SecondaryButton(text = if (message.isSuccess) "Done" else "Try again", onClick = onDismiss)
    }
}

/** Fallback for phones (and the emulator) that cannot scan: type the code shown under the QR. */
@Composable
private fun ManualCodeDialog(
    code: String,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().background(White).outlined().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Enter check-in code", style = MaterialTheme.typography.titleLarge)
            Text(
                "Type the 6-character code shown under the QR code at the event.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            CampusTextField(
                value = code,
                onValueChange = onCodeChange,
                placeholder = "e.g. 3FA91C",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (code.length == 6) onSubmit() })
            )
            PrimaryButton(text = "Check in", onClick = onSubmit, enabled = code.length == 6)
            SecondaryButton(text = "Cancel", onClick = onDismiss)
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun CheckInPreview() {
    CampusPassTheme {
        CheckInScreen(
            state = CheckInUiState(
                isLoading = false,
                expected = ExpectedEventUi("career-ready", "Career Ready Workshop", "27 Oct 2026 · 14:00–15:30 · 10 s-CPD points",
                    "Points awarded after successful check-in.", isOpen = false)
            ),
            cameraAllowed = true,
            onAllowCamera = {}, onQrScanned = {}, onOpenManualEntry = {}, onDismissManualEntry = {},
            onManualCodeChange = {}, onSubmitManualCode = {}, onDismissMessage = {}
        )
    }
}
