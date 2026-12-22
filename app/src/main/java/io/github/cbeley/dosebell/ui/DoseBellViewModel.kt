package io.github.cbeley.dosebell.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.cbeley.dosebell.DoseBellApp
import io.github.cbeley.dosebell.data.ConfirmationMode
import io.github.cbeley.dosebell.data.DoseBellSettings
import io.github.cbeley.dosebell.data.Prescription
import io.github.cbeley.dosebell.data.RxSuggestion
import io.github.cbeley.dosebell.data.RxTermsClient
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
class DoseBellViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DoseBellApp
    private val repository = app.repository
    private val settingsRepository = app.settingsRepository

    val prescriptions: StateFlow<List<Prescription>> = repository.prescriptions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<DoseBellSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DoseBellSettings())

    private val searchQuery = MutableStateFlow("")

    private val _suggestions = MutableStateFlow<List<RxSuggestion>>(emptyList())
    val suggestions: StateFlow<List<RxSuggestion>> = _suggestions.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    init {
        viewModelScope.launch {
            searchQuery
                .debounce(250)
                .distinctUntilChanged()
                .collectLatest { query ->
                    if (!settings.value.autocompleteEnabled || query.trim().length < 2) {
                        _suggestions.value = emptyList()
                        _isSearching.value = false
                        return@collectLatest
                    }
                    _isSearching.value = true
                    _suggestions.value = RxTermsClient.search(query)
                    _isSearching.value = false
                }
        }
    }

    fun onDrugQueryChanged(query: String) {
        searchQuery.value = query
        if (query.trim().length < 2) {
            _suggestions.value = emptyList()
        }
    }

    fun clearSuggestions() {
        searchQuery.value = ""
        _suggestions.value = emptyList()
        _isSearching.value = false
    }

    fun savePrescription(prescription: Prescription) {
        viewModelScope.launch {
            repository.savePrescription(prescription)
        }
    }

    fun deletePrescription(prescription: Prescription) {
        viewModelScope.launch {
            repository.deletePrescription(prescription)
        }
    }

    fun setEnabled(prescription: Prescription, enabled: Boolean) {
        viewModelScope.launch {
            repository.setEnabled(prescription, enabled)
        }
    }

    fun confirmTaken(prescriptionId: Long) {
        viewModelScope.launch {
            repository.confirmTaken(prescriptionId, showUndoNotification = false)
        }
    }

    fun undoTaken(prescriptionId: Long) {
        viewModelScope.launch {
            repository.undoTaken(prescriptionId)
        }
    }

    fun snooze(prescriptionId: Long, customMinutes: Int? = null) {
        viewModelScope.launch {
            repository.snooze(prescriptionId, customMinutes)
        }
    }

    fun triggerTestReminder(prescriptionId: Long) {
        viewModelScope.launch {
            repository.markDueNow(prescriptionId)
        }
    }

    fun setConfirmationMode(mode: ConfirmationMode) {
        viewModelScope.launch {
            settingsRepository.setConfirmationMode(mode)
            repository.rescheduleAll()
        }
    }

    fun setAntiSwipeRePin(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAntiSwipeRePin(enabled)
            repository.rescheduleAll()
        }
    }

    fun setWatchBridgingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWatchBridgingEnabled(enabled)
            repository.rescheduleAll()
        }
    }

    fun setNagIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.setNagIntervalMinutes(minutes)
            repository.rescheduleAll()
        }
    }

    fun setSnoozeMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.setSnoozeMinutes(minutes)
        }
    }

    fun setAutocompleteEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAutocompleteEnabled(enabled)
            if (!enabled) clearSuggestions()
        }
    }

    fun canScheduleExactAlarms(): Boolean = app.scheduler.canScheduleExactAlarms()
    fun hasNotificationPermission(): Boolean = app.notificationHelper.hasNotificationPermission()
}
