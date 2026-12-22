package io.github.cbeley.dosebell

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.cbeley.dosebell.data.Prescription
import io.github.cbeley.dosebell.ui.DoseBellViewModel
import io.github.cbeley.dosebell.ui.screens.AddEditPrescriptionSheet
import io.github.cbeley.dosebell.ui.screens.HomeScreen
import io.github.cbeley.dosebell.ui.screens.SettingsSheet
import io.github.cbeley.dosebell.ui.theme.DoseBellTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            DoseBellTheme {
                val vm: DoseBellViewModel = viewModel()
                val prescriptions by vm.prescriptions.collectAsStateWithLifecycle()
                val settings by vm.settings.collectAsStateWithLifecycle()
                val suggestions by vm.suggestions.collectAsStateWithLifecycle()
                val isSearching by vm.isSearching.collectAsStateWithLifecycle()

                var hasNotifPermission by remember { mutableStateOf(vm.hasNotificationPermission()) }
                var canExactAlarm by remember { mutableStateOf(vm.canScheduleExactAlarms()) }

                var showAddEditSheet by remember { mutableStateOf(false) }
                var editingPrescription by remember { mutableStateOf<Prescription?>(null) }
                var showSettingsSheet by remember { mutableStateOf(false) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) {
                    hasNotifPermission = vm.hasNotificationPermission()
                }

                // Refresh permission checks whenever user returns from system Settings
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasNotifPermission = vm.hasNotificationPermission()
                            canExactAlarm = vm.canScheduleExactAlarms()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                HomeScreen(
                    prescriptions = prescriptions,
                    settings = settings,
                    hasNotificationPermission = hasNotifPermission,
                    canScheduleExactAlarms = canExactAlarm,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                            }
                            startActivity(intent)
                        }
                    },
                    onOpenExactAlarmSettings = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val intent = Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:$packageName")
                            )
                            startActivity(intent)
                        }
                    },
                    onAddClick = {
                        editingPrescription = null
                        showAddEditSheet = true
                    },
                    onEditClick = { rx ->
                        editingPrescription = rx
                        showAddEditSheet = true
                    },
                    onDeleteClick = { rx -> vm.deletePrescription(rx) },
                    onToggleEnabled = { rx, enabled -> vm.setEnabled(rx, enabled) },
                    onConfirmTaken = { rx -> vm.confirmTaken(rx.id) },
                    onUndoTaken = { id -> vm.undoTaken(id) },
                    onSnooze = { rx -> vm.snooze(rx.id) },
                    onTestReminder = { rx -> vm.triggerTestReminder(rx.id) },
                    onOpenSettings = { showSettingsSheet = true }
                )

                if (showAddEditSheet) {
                    AddEditPrescriptionSheet(
                        existing = editingPrescription,
                        autocompleteEnabled = settings.autocompleteEnabled,
                        suggestions = suggestions,
                        isSearching = isSearching,
                        onQueryChanged = vm::onDrugQueryChanged,
                        onClearSuggestions = vm::clearSuggestions,
                        onSave = { rx ->
                            vm.savePrescription(rx)
                            showAddEditSheet = false
                        },
                        onDelete = editingPrescription?.let { rx ->
                            {
                                vm.deletePrescription(rx)
                                showAddEditSheet = false
                            }
                        },
                        onDismiss = { showAddEditSheet = false }
                    )
                }

                if (showSettingsSheet) {
                    SettingsSheet(
                        settings = settings,
                        onConfirmationModeChange = vm::setConfirmationMode,
                        onAntiSwipeChange = vm::setAntiSwipeRePin,
                        onWatchBridgingChange = vm::setWatchBridgingEnabled,
                        onNagIntervalChange = vm::setNagIntervalMinutes,
                        onSnoozeMinutesChange = vm::setSnoozeMinutes,
                        onAutocompleteChange = vm::setAutocompleteEnabled,
                        onDismiss = { showSettingsSheet = false }
                    )
                }
            }
        }
    }
}
