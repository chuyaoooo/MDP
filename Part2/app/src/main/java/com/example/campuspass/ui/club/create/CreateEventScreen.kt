package com.example.campuspass.ui.club.create

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.campuspass.data.model.Courses
import com.example.campuspass.data.model.EventCategory
import com.example.campuspass.data.model.EventDraft
import com.example.campuspass.ui.components.CampusAppBar
import com.example.campuspass.ui.components.CampusTextField
import com.example.campuspass.ui.components.PrimaryButton
import com.example.campuspass.ui.components.SecondaryButton
import com.example.campuspass.ui.components.TextAction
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
    onDone: () -> Unit,
    viewModel: CreateEventViewModel = viewModel(factory = CreateEventViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(state.done) { if (state.done) onDone() }

    CreateEventScreen(
        state = state,
        actions = CreateEventActions(
            onTitle = viewModel::onTitleChange,
            onDescription = viewModel::onDescriptionChange,
            onDateTime = viewModel::onDateTimeChange,
            onLocation = viewModel::onLocationChange,
            onCapacity = viewModel::onCapacityChange,
            onPoints = viewModel::onPointsChange,
            onOpenCategories = viewModel::onOpenCategoryPicker,
            onDismissCategories = viewModel::onDismissCategoryPicker,
            onCategory = viewModel::onCategoryChange,
            onToggleMore = viewModel::onToggleMoreDetails,
            onCourseToggle = viewModel::onCourseToggle,
            onSubmit = viewModel::onSubmit,
            onSaveDraft = viewModel::onSaveDraft
        )
    )
}

/** Everything the form can do, grouped to keep the screen's parameter list short. */
data class CreateEventActions(
    val onTitle: (String) -> Unit = {},
    val onDescription: (String) -> Unit = {},
    val onDateTime: (LocalDate, LocalTime, LocalTime) -> Unit = { _, _, _ -> },
    val onLocation: (String) -> Unit = {},
    val onCapacity: (String) -> Unit = {},
    val onPoints: (String) -> Unit = {},
    val onOpenCategories: () -> Unit = {},
    val onDismissCategories: () -> Unit = {},
    val onCategory: (EventCategory) -> Unit = {},
    val onToggleMore: () -> Unit = {},
    val onCourseToggle: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onSaveDraft: () -> Unit = {}
)

private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

/** Club Figma frame "03 Create event". */
@Composable
fun CreateEventScreen(state: CreateEventUiState, actions: CreateEventActions) {
    val draft = state.draft
    val context = LocalContext.current

    if (state.isCategoryPickerOpen) {
        CategoryDialog(draft.category, actions.onCategory, actions.onDismissCategories)
    }

    Column(Modifier.fillMaxSize().background(White)) {
        CampusAppBar(title = "Create event")

        Column(
            modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Club officer · R2", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(state.headerLine, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            state.resubmittingTitle?.let {
                Text(
                    "New request based on \"$it\". Change what the s-CPD office asked for, then submit again.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            FormField("Event title") {
                CampusTextField(value = draft.title, onValueChange = actions.onTitle, placeholder = "Campus Photo Walk", height = 40.dp)
            }

            FormField("Date and time") {
                val value = if (draft.date != null && draft.startTime != null && draft.endTime != null) {
                    "${draft.date.format(dateFormat)} · ${draft.startTime.format(timeFormat)}–${draft.endTime.format(timeFormat)}"
                } else null
                PickerBox(value = value, placeholder = "27 Oct 2026 · 14:00–15:30") {
                    pickDateAndTimes(context, draft, actions.onDateTime)
                }
            }

            FormField("Venue") {
                CampusTextField(value = draft.location, onValueChange = actions.onLocation, placeholder = "Student Hub · Room 2.14", height = 40.dp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) {
                    FormField("Capacity") {
                        CampusTextField(
                            value = draft.capacity, onValueChange = actions.onCapacity, placeholder = "30 students", height = 40.dp,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
                Box(Modifier.weight(1f)) {
                    FormField("Points requested") {
                        CampusTextField(
                            value = draft.points, onValueChange = actions.onPoints, placeholder = "10 CPD points", height = 40.dp,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
            }

            FormField("Category") {
                Row(
                    modifier = Modifier.fillMaxWidth().height(40.dp).background(White).outlined()
                        .clickable(role = Role.Button, onClick = actions.onOpenCategories).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(draft.category.label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
                    Text("Change", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }

            // Extra fields students see on Event details; folded away so the form matches the Figma
            TextAction(
                text = if (state.showMoreDetails) "Hide description and qualifying courses" else "Add description and qualifying courses (optional)",
                onClick = actions.onToggleMore
            )
            if (state.showMoreDetails) {
                FormField("Description") {
                    BasicTextField(
                        value = draft.description,
                        onValueChange = actions.onDescription,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        cursorBrush = SolidColor(Navy),
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().background(White).outlined(),
                        decorationBox = { inner ->
                            Box(Modifier.padding(12.dp)) {
                                if (draft.description.isEmpty()) {
                                    Text("What will students do or learn?", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                                inner()
                            }
                        }
                    )
                }
                FormField("Qualifying courses (none selected = every course)") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Courses.all.forEach { course ->
                            val selected = course in draft.eligibleCourses
                            Text(
                                text = course,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) White else TextPrimary,
                                modifier = Modifier.fillMaxWidth().background(if (selected) Navy else White).outlined()
                                    .clickable(role = Role.Checkbox) { actions.onCourseToggle(course) }.padding(10.dp)
                            )
                        }
                    }
                }
            }

            Text(
                "Points require approver authorisation. Approval publishes and permanently locks all event fields.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            state.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }

            PrimaryButton(text = "Submit for approval", onClick = actions.onSubmit, enabled = !state.isSaving)
            SecondaryButton(text = "Save draft", onClick = actions.onSaveDraft)
        }
    }
}

/** Opens the date picker, then the start and end time pickers, one after another. */
private fun pickDateAndTimes(context: Context, draft: EventDraft, onPicked: (LocalDate, LocalTime, LocalTime) -> Unit) {
    val initialDate = draft.date ?: LocalDate.now().plusDays(7)
    DatePickerDialog(context, { _, y, m, d ->
        val date = LocalDate.of(y, m + 1, d)
        val start0 = draft.startTime ?: LocalTime.of(14, 0)
        TimePickerDialog(context, { _, sh, sm ->
            val start = LocalTime.of(sh, sm)
            val end0 = draft.endTime?.takeIf { it.isAfter(start) } ?: start.plusMinutes(90)
            TimePickerDialog(context, { _, eh, em -> onPicked(date, start, LocalTime.of(eh, em)) }, end0.hour, end0.minute, true).apply {
                setTitle("End time")
            }.show()
        }, start0.hour, start0.minute, true).apply { setTitle("Start time") }.show()
    }, initialDate.year, initialDate.monthValue - 1, initialDate.dayOfMonth).show()
}

/** 12sp label above a 40dp box, 5dp apart (club Figma form field). */
@Composable
private fun FormField(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        content()
    }
}

@Composable
private fun PickerBox(value: String?, placeholder: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().height(40.dp).background(White).outlined()
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(value ?: placeholder, style = MaterialTheme.typography.bodyMedium, color = if (value == null) TextSecondary else TextPrimary)
    }
}

@Composable
private fun CategoryDialog(selected: EventCategory, onSelect: (EventCategory) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().background(White).outlined().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Category", style = MaterialTheme.typography.titleLarge)
            EventCategory.entries.forEach { category ->
                val isSelected = category == selected
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isSelected) White else TextPrimary,
                    modifier = Modifier.fillMaxWidth().background(if (isSelected) Navy else White).outlined()
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(category) }.padding(12.dp)
                )
            }
            SecondaryButton(text = "Cancel", onClick = onDismiss)
        }
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 659)
@Composable
private fun CreateEventPreview() {
    CampusPassTheme {
        CreateEventScreen(
            state = CreateEventUiState(clubName = "Photography Club", draft = EventDraft(title = "Campus Photo Walk")),
            actions = CreateEventActions()
        )
    }
}
