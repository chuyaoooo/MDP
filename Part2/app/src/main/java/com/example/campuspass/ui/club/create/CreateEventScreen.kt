package com.example.campuspass.ui.club.create

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.data.model.Courses
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventDraft
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusFilterChip
import com.example.campuspass.ui.components.CampusTextField
import com.example.campuspass.ui.components.LabelledField
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.outlined
import com.example.campuspass.ui.theme.CampusPassTheme
import com.example.campuspass.ui.theme.Navy
import com.example.campuspass.ui.theme.TextPrimary
import com.example.campuspass.ui.theme.TextSecondary
import com.example.campuspass.ui.theme.White
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CreateEventRoute(
    onBack: () -> Unit,
    onSubmitted: () -> Unit,
    viewModel: CreateEventViewModel = viewModel(factory = CreateEventViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(state.submitted) { if (state.submitted) onSubmitted() }

    CreateEventScreen(
        state = state,
        onBack = onBack,
        actions = CreateEventActions(
            onTitle = viewModel::onTitleChange,
            onDescription = viewModel::onDescriptionChange,
            onCategory = viewModel::onCategoryChange,
            onDate = viewModel::onDateChange,
            onStart = viewModel::onStartTimeChange,
            onEnd = viewModel::onEndTimeChange,
            onLocation = viewModel::onLocationChange,
            onCapacity = viewModel::onCapacityChange,
            onPoints = viewModel::onPointsChange,
            onCourseToggle = viewModel::onCourseToggle,
            onSubmit = viewModel::onSubmit
        )
    )
}

/** Everything the form can do, grouped to keep the screen's parameter list short. */
data class CreateEventActions(
    val onTitle: (String) -> Unit = {},
    val onDescription: (String) -> Unit = {},
    val onCategory: (EventCategory) -> Unit = {},
    val onDate: (LocalDate) -> Unit = {},
    val onStart: (LocalTime) -> Unit = {},
    val onEnd: (LocalTime) -> Unit = {},
    val onLocation: (String) -> Unit = {},
    val onCapacity: (String) -> Unit = {},
    val onPoints: (String) -> Unit = {},
    val onCourseToggle: (String) -> Unit = {},
    val onSubmit: () -> Unit = {}
)

private val dateFormat = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

/** Club form for requesting s-CPD points (story C-02), in the same style as the student Figma screens. */
@Composable
fun CreateEventScreen(state: CreateEventUiState, onBack: () -> Unit, actions: CreateEventActions) {
    val draft = state.draft
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Create event", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Request s-CPD points", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = state.resubmittingTitle?.let { "New request based on \"$it\". Change what the s-CPD office asked for, then submit again." }
                    ?: "The s-CPD office reviews every request. Once approved, the details are locked.",
                style = MaterialTheme.typography.bodyMedium
            )

            LabelledField("Event title") {
                CampusTextField(value = draft.title, onValueChange = actions.onTitle, placeholder = "e.g. Career Ready Workshop")
            }

            LabelledField("Description") {
                MultiLineField(value = draft.description, onValueChange = actions.onDescription, placeholder = "What will students do or learn?")
            }

            LabelledField("Category") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EventCategory.entries.forEach { category ->
                        CampusFilterChip(category.label, category == draft.category) { actions.onCategory(category) }
                    }
                }
            }

            LabelledField("Date") {
                PickerBox(value = draft.date?.format(dateFormat), placeholder = "Choose a date") {
                    val initial = draft.date ?: LocalDate.now().plusDays(7)
                    DatePickerDialog(context, { _, y, m, d -> actions.onDate(LocalDate.of(y, m + 1, d)) },
                        initial.year, initial.monthValue - 1, initial.dayOfMonth).show()
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) {
                    LabelledField("Starts") {
                        PickerBox(value = draft.startTime?.format(timeFormat), placeholder = "Start time") {
                            val t = draft.startTime ?: LocalTime.of(14, 0)
                            TimePickerDialog(context, { _, h, min -> actions.onStart(LocalTime.of(h, min)) }, t.hour, t.minute, true).show()
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    LabelledField("Ends") {
                        PickerBox(value = draft.endTime?.format(timeFormat), placeholder = "End time") {
                            val t = draft.endTime ?: (draft.startTime?.plusHours(1) ?: LocalTime.of(15, 0))
                            TimePickerDialog(context, { _, h, min -> actions.onEnd(LocalTime.of(h, min)) }, t.hour, t.minute, true).show()
                        }
                    }
                }
            }

            LabelledField("Venue") {
                CampusTextField(value = draft.location, onValueChange = actions.onLocation, placeholder = "e.g. Block F1 · Room F1A23")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) {
                    LabelledField("Capacity") {
                        CampusTextField(
                            value = draft.capacity, onValueChange = actions.onCapacity, placeholder = "e.g. 40",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
                Box(Modifier.weight(1f)) {
                    LabelledField("s-CPD points") {
                        CampusTextField(
                            value = draft.points, onValueChange = actions.onPoints, placeholder = "e.g. 10",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
            }

            LabelledField("Qualifying courses") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (draft.eligibleCourses.isEmpty()) "None selected: every course qualifies."
                        else "${draft.eligibleCourses.size} selected. Only these students earn the points.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Courses.all.forEach { course ->
                        val selected = course in draft.eligibleCourses
                        Text(
                            text = course,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) White else TextPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (selected) Navy else White)
                                .outlined()
                                .clickable(role = Role.Checkbox) { actions.onCourseToggle(course) }
                                .padding(12.dp)
                        )
                    }
                }
            }

            state.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }

            PrimaryButton(
                text = if (state.isSubmitting) "Submitting..." else "Submit for approval",
                onClick = actions.onSubmit,
                enabled = !state.isSubmitting
            )
        }
    }
}

/** Outlined box like a text field that opens a date or time picker. */
@Composable
private fun PickerBox(value: String?, placeholder: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .outlined()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = value ?: placeholder,
            style = MaterialTheme.typography.bodyMedium,
            color = if (value == null) TextSecondary else TextPrimary
        )
    }
}

/** Taller outlined input for the description. */
@Composable
private fun MultiLineField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = MaterialTheme.typography.bodyMedium,
        cursorBrush = SolidColor(Navy),
        minLines = 3,
        modifier = Modifier.fillMaxWidth().outlined(),
        decorationBox = { inner ->
            Box(Modifier.padding(12.dp)) {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                inner()
            }
        }
    )
}

@Preview(showBackground = true, widthDp = 411, heightDp = 1200)
@Composable
private fun CreateEventPreview() {
    CampusPassTheme {
        CreateEventScreen(
            state = CreateEventUiState(draft = EventDraft(title = "LinkedIn Profile Clinic", capacity = "30", points = "5")),
            onBack = {}, actions = CreateEventActions()
        )
    }
}
