package io.github.cbeley.dosebell.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.cbeley.dosebell.BuildConfig
import io.github.cbeley.dosebell.data.ConfirmationMode
import io.github.cbeley.dosebell.data.DoseBellSettings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: DoseBellSettings,
    onConfirmationModeChange: (ConfirmationMode) -> Unit,
    onAntiSwipeChange: (Boolean) -> Unit,
    onWatchBridgingChange: (Boolean) -> Unit,
    onNagIntervalChange: (Int) -> Unit,
    onSnoozeMinutesChange: (Int) -> Unit,
    onAutocompleteChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "Reminder Settings",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            // Confirmation mode choice (Fast vs Slide-to-Confirm)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Confirmation Style",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                ModeOptionCard(
                    title = "Fast Mode (Default)",
                    description = "Tap Taken or Snooze directly on the notification, with an 8-second Undo option.",
                    selected = settings.confirmationMode == ConfirmationMode.FAST,
                    onClick = { onConfirmationModeChange(ConfirmationMode.FAST) }
                )

                ModeOptionCard(
                    title = "Slide-to-Confirm Mode",
                    description = "Opens a lock-screen confirmation card requiring a horizontal slide so sleepy taps don't dismiss a dose.",
                    selected = settings.confirmationMode == ConfirmationMode.SLIDE_TO_CONFIRM,
                    onClick = { onConfirmationModeChange(ConfirmationMode.SLIDE_TO_CONFIRM) }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Wear OS / Pixel Watch bridging
            SettingToggleRow(
                title = "Smartwatch alerts (Pixel Watch / Wear OS)",
                description = "Bridges reminders to your paired watch with native wrist Taken and Snooze buttons. Turn off for phone-only ongoing lock.",
                checked = settings.watchBridgingEnabled,
                onCheckedChange = onWatchBridgingChange
            )

            // Anti-swipe re-pinning
            SettingToggleRow(
                title = "Anti-swipe re-pinning",
                description = "If you accidentally swipe away a notification before confirming, DoseBell silently re-pins it on your phone until you tap Taken or Snooze.",
                checked = settings.antiSwipeRePin,
                onCheckedChange = onAntiSwipeChange
            )

            // Nag interval
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Repeat reminder if unconfirmed",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 10 to "10 min", 15 to "15 min", 30 to "30 min").forEach { (mins, label) ->
                        FilterChip(
                            selected = settings.nagIntervalMinutes == mins,
                            onClick = { onNagIntervalChange(mins) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Snooze duration
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Default snooze duration",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 15, 30, 60).forEach { mins ->
                        FilterChip(
                            selected = settings.snoozeMinutes == mins,
                            onClick = { onSnoozeMinutesChange(mins) },
                            label = { Text("$mins min") }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Online autocomplete toggle
            SettingToggleRow(
                title = "Prescription autocomplete (NIH RxTerms)",
                description = "Queries the free public NIH ClinicalTables API for drug names & strengths while typing. Turn off for 100% offline use.",
                checked = settings.autocompleteEnabled,
                onCheckedChange = onAutocompleteChange
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = "DoseBell v${BuildConfig.VERSION_NAME} · MIT License · No tracking, no ads",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            }
        ),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
