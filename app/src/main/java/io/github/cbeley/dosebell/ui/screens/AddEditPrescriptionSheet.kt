package io.github.cbeley.dosebell.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.cbeley.dosebell.data.FrequencyType
import io.github.cbeley.dosebell.data.Prescription
import io.github.cbeley.dosebell.data.RxSuggestion
import io.github.cbeley.dosebell.domain.ScheduleCalculator
import java.time.DayOfWeek
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditPrescriptionSheet(
    existing: Prescription?,
    autocompleteEnabled: Boolean,
    suggestions: List<RxSuggestion>,
    isSearching: Boolean,
    onQueryChanged: (String) -> Unit,
    onClearSuggestions: () -> Unit,
    onSave: (Prescription) -> Unit,
    onDelete: ((Prescription) -> Unit)?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var amount by remember(existing) { mutableStateOf(existing?.amount.orEmpty()) }
    var suggestedStrengths by remember { mutableStateOf<List<String>>(emptyList()) }
    var frequency by remember(existing) {
        mutableStateOf(existing?.parsedFrequency ?: FrequencyType.DAILY)
    }
    var selectedDays by remember(existing) {
        mutableStateOf(existing?.parsedDays ?: DayOfWeek.entries.toSet())
    }
    var intervalHours by remember(existing) {
        mutableIntStateOf(existing?.intervalHours ?: 8)
    }

    val times = remember(existing) {
        mutableStateListOf<LocalTime>().apply {
            addAll(existing?.parsedTimes ?: listOf(LocalTime.of(12, 0)))
        }
    }

    // Index in `times` currently being edited in TimePickerDialog, or -1 if adding new, or null if closed
    var editingTimeIndex by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = {
            onClearSuggestions()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (existing == null) "Add Prescription" else "Edit Prescription",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // 1. Prescription name + optional NIH RxTerms autocomplete
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { value ->
                        name = value
                        suggestedStrengths = emptyList()
                        onQueryChanged(value)
                    },
                    label = { Text("Prescription name") },
                    placeholder = { Text("e.g. Allopurinol") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    trailingIcon = {
                        if (isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        }
                    },
                    supportingText = {
                        Text(
                            if (autocompleteEnabled) {
                                "Suggestions via NIH RxTerms · Or type any name manually"
                            } else {
                                "Offline manual entry"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (autocompleteEnabled && suggestions.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            suggestions.forEachIndexed { index, suggestion ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            name = suggestion.displayName
                                            suggestedStrengths = suggestion.strengths
                                            onClearSuggestions()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = suggestion.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    suggestion.route?.let { route ->
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = route,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (index < suggestions.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Optional amount / dosage + quick-tap strength chips from RxTerms
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (optional)") },
                    placeholder = { Text("Leave blank, or e.g. 300 mg / 1 pill") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (suggestedStrengths.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        suggestedStrengths.forEach { strength ->
                            SuggestionChip(
                                onClick = {
                                    amount = if (amount == strength) "" else strength
                                },
                                label = { Text(strength) }
                            )
                        }
                    }
                }
            }

            // 3. Frequency selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Frequency",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = frequency == FrequencyType.DAILY,
                        onClick = { frequency = FrequencyType.DAILY },
                        label = { Text("Daily") }
                    )
                    FilterChip(
                        selected = frequency == FrequencyType.SPECIFIC_DAYS,
                        onClick = { frequency = FrequencyType.SPECIFIC_DAYS },
                        label = { Text("Specific days") }
                    )
                    FilterChip(
                        selected = frequency == FrequencyType.EVERY_X_HOURS,
                        onClick = {
                            frequency = FrequencyType.EVERY_X_HOURS
                            if (times.size > 1) {
                                val first = times.first()
                                times.clear()
                                times.add(first)
                            }
                        },
                        label = { Text("Every X hours") }
                    )
                }

                if (frequency == FrequencyType.SPECIFIC_DAYS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val dayLabels = listOf(
                            DayOfWeek.MONDAY to "M",
                            DayOfWeek.TUESDAY to "T",
                            DayOfWeek.WEDNESDAY to "W",
                            DayOfWeek.THURSDAY to "T",
                            DayOfWeek.FRIDAY to "F",
                            DayOfWeek.SATURDAY to "S",
                            DayOfWeek.SUNDAY to "S"
                        )
                        dayLabels.forEach { (day, label) ->
                            val isSelected = day in selectedDays
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedDays = if (isSelected && selectedDays.size > 1) {
                                        selectedDays - day
                                    } else {
                                        selectedDays + day
                                    }
                                },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (frequency == FrequencyType.EVERY_X_HOURS) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(4, 6, 8, 12).forEach { hrs ->
                            FilterChip(
                                selected = intervalHours == hrs,
                                onClick = { intervalHours = hrs },
                                label = { Text("Every ${hrs}h") }
                            )
                        }
                    }
                }
            }

            // 4. Reminder Time(s)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (frequency == FrequencyType.EVERY_X_HOURS) {
                        "Starting time"
                    } else {
                        "Reminder time(s)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    times.forEachIndexed { idx, time ->
                        InputChip(
                            selected = true,
                            onClick = { editingTimeIndex = idx },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AccessTime,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(ScheduleCalculator.formatTime(time)) },
                            trailingIcon = if (times.size > 1) {
                                {
                                    IconButton(
                                        onClick = { times.removeAt(idx) },
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove time",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            } else null
                        )
                    }

                    if (frequency != FrequencyType.EVERY_X_HOURS && times.size < 6) {
                        SuggestionChip(
                            onClick = { editingTimeIndex = -1 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Add time") }
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // 5. Save / Delete buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = {
                            onClearSuggestions()
                            onDelete(existing)
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        if (trimmedName.isEmpty()) return@Button
                        val rx = (existing ?: Prescription(name = trimmedName)).copy(
                            name = trimmedName,
                            amount = amount.trim().takeIf { it.isNotEmpty() },
                            frequencyType = frequency.name,
                            timesCsv = Prescription.timesToCsv(times.toList()),
                            daysOfWeekMask = Prescription.daysToMask(selectedDays),
                            intervalHours = intervalHours
                        )
                        onClearSuggestions()
                        onSave(rx)
                    },
                    enabled = name.trim().isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (existing == null) "Save Reminder" else "Update Reminder",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    editingTimeIndex?.let { index ->
        val initialTime = if (index in times.indices) {
            times[index]
        } else {
            times.lastOrNull()?.plusHours(8) ?: LocalTime.of(20, 0)
        }
        val pickerState = rememberTimePickerState(
            initialHour = initialTime.hour,
            initialMinute = initialTime.minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { editingTimeIndex = null },
            title = { Text("Select reminder time") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = LocalTime.of(pickerState.hour, pickerState.minute)
                    if (index in times.indices) {
                        times[index] = chosen
                    } else if (chosen !in times) {
                        times.add(chosen)
                    }
                    times.sort()
                    editingTimeIndex = null
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTimeIndex = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
