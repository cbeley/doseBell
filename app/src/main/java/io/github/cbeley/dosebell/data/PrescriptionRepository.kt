package io.github.cbeley.dosebell.data

import io.github.cbeley.dosebell.alarm.ReminderScheduler
import io.github.cbeley.dosebell.notification.NotificationHelper
import kotlinx.coroutines.flow.Flow

class PrescriptionRepository(
    private val dao: PrescriptionDao,
    private val settingsRepository: SettingsRepository,
    private val scheduler: ReminderScheduler,
    private val notifications: NotificationHelper
) {
    val prescriptions: Flow<List<Prescription>> = dao.observeAll()

    suspend fun getById(id: Long): Prescription? = dao.getById(id)

    suspend fun savePrescription(prescription: Prescription): Long {
        val normalized = prescription.copy(
            name = prescription.name.trim(),
            amount = prescription.amount?.trim()?.takeIf { it.isNotEmpty() }
        )
        val savedId = if (normalized.id == 0L) {
            dao.insert(normalized)
        } else {
            dao.update(normalized)
            normalized.id
        }
        val persisted = normalized.copy(id = savedId)
        if (persisted.enabled) {
            scheduler.scheduleNextOccurrence(persisted)
        } else {
            scheduler.cancelAllFor(savedId)
            notifications.cancelDueNotification(savedId)
        }
        return savedId
    }

    suspend fun deletePrescription(prescription: Prescription) {
        scheduler.cancelAllFor(prescription.id)
        notifications.cancelDueNotification(prescription.id)
        notifications.cancelUndoNotification(prescription.id)
        dao.delete(prescription)
    }

    suspend fun setEnabled(prescription: Prescription, enabled: Boolean) {
        val updated = if (enabled) {
            prescription.copy(enabled = true)
        } else {
            prescription.copy(
                enabled = false,
                dueSinceEpochMs = null,
                snoozedUntilEpochMs = null,
                nagCount = 0
            )
        }
        dao.update(updated)
        if (enabled) {
            scheduler.scheduleNextOccurrence(updated)
        } else {
            scheduler.cancelAllFor(updated.id)
            notifications.cancelDueNotification(updated.id)
        }
    }

    /**
     * Triggered when an alarm fires (or when user triggers a test/preview reminder).
     */
    suspend fun markDueNow(prescriptionId: Long, nowMs: Long = System.currentTimeMillis()) {
        val rx = dao.getById(prescriptionId) ?: return
        if (!rx.enabled) return

        val settings = settingsRepository.getCurrent()
        val updated = rx.copy(
            dueSinceEpochMs = rx.dueSinceEpochMs ?: nowMs,
            snoozedUntilEpochMs = null,
            nagCount = 0
        )
        dao.update(updated)

        notifications.cancelUndoNotification(rx.id)
        notifications.showDueNotification(
            updated,
            settings,
            silentRePin = false,
            forceFreshAlert = true
        )

        // Schedule next regular occurrence + periodic nag if enabled
        scheduler.scheduleNextOccurrence(updated, nowEpochMs = nowMs)
        scheduler.scheduleNag(updated.id, settings.nagIntervalMinutes)
    }

    suspend fun handleSnoozeElapsed(prescriptionId: Long, nowMs: Long = System.currentTimeMillis()) {
        val rx = dao.getById(prescriptionId) ?: return
        if (!rx.enabled || rx.dueSinceEpochMs == null) return

        val settings = settingsRepository.getCurrent()
        val updated = rx.copy(
            snoozedUntilEpochMs = null,
            nagCount = 0
        )
        dao.update(updated)
        notifications.showDueNotification(
            updated,
            settings,
            silentRePin = false,
            forceFreshAlert = true
        )
        scheduler.scheduleNag(updated.id, settings.nagIntervalMinutes)
    }

    suspend fun handleNag(prescriptionId: Long) {
        val rx = dao.getById(prescriptionId) ?: return
        if (!rx.isDueNow) return

        val settings = settingsRepository.getCurrent()
        if (settings.nagIntervalMinutes <= 0) return

        val updated = rx.copy(nagCount = rx.nagCount + 1)
        dao.update(updated)
        notifications.showDueNotification(
            updated,
            settings,
            silentRePin = false,
            forceFreshAlert = true
        )
        scheduler.scheduleNag(updated.id, settings.nagIntervalMinutes)
    }

    /**
     * Called when Android's notification deleteIntent fires (user swiped away the notification).
     * If anti-swipe re-pinning is enabled and the dose is still unconfirmed, re-pin silently.
     */
    suspend fun handleNotificationSwipedAway(prescriptionId: Long) {
        val rx = dao.getById(prescriptionId) ?: return
        if (!rx.isDueNow) return
        val settings = settingsRepository.getCurrent()
        if (settings.antiSwipeRePin) {
            notifications.showDueNotification(rx, settings, silentRePin = true)
        }
    }

    suspend fun confirmTaken(
        prescriptionId: Long,
        showUndoNotification: Boolean = false
    ): Prescription? {
        val rx = dao.getById(prescriptionId) ?: return null
        val previousDue = rx.dueSinceEpochMs
        val updated = rx.copy(
            dueSinceEpochMs = null,
            snoozedUntilEpochMs = null,
            nagCount = 0,
            lastDueBeforeConfirmMs = previousDue
        )
        dao.update(updated)
        scheduler.cancelSnoozeAlarm(rx.id)
        scheduler.cancelNagAlarm(rx.id)
        notifications.cancelDueNotification(rx.id)

        if (showUndoNotification) {
            notifications.showUndoConfirmationNotification(updated)
        }
        return updated
    }

    suspend fun undoTaken(prescriptionId: Long) {
        val rx = dao.getById(prescriptionId) ?: return
        val restoredDue = rx.lastDueBeforeConfirmMs ?: System.currentTimeMillis()
        val updated = rx.copy(
            dueSinceEpochMs = restoredDue,
            snoozedUntilEpochMs = null,
            nagCount = 0
        )
        dao.update(updated)
        notifications.cancelUndoNotification(rx.id)
        val settings = settingsRepository.getCurrent()
        notifications.showDueNotification(updated, settings, silentRePin = true)
        scheduler.scheduleNag(updated.id, settings.nagIntervalMinutes)
    }

    suspend fun snooze(prescriptionId: Long, customMinutes: Int? = null) {
        val rx = dao.getById(prescriptionId) ?: return
        val settings = settingsRepository.getCurrent()
        val minutes = customMinutes ?: settings.snoozeMinutes
        val wakeAtMs = System.currentTimeMillis() + minutes * 60_000L

        val updated = rx.copy(
            dueSinceEpochMs = rx.dueSinceEpochMs ?: System.currentTimeMillis(),
            snoozedUntilEpochMs = wakeAtMs,
            nagCount = 0
        )
        dao.update(updated)
        notifications.cancelDueNotification(rx.id)
        scheduler.scheduleSnooze(rx.id, wakeAtMs)
    }

    /**
     * Re-syncs all alarms and re-pins any still-unconfirmed notifications after reboot/time change.
     */
    suspend fun rescheduleAll(nowMs: Long = System.currentTimeMillis()) {
        val settings = settingsRepository.getCurrent()
        val all = dao.getAll()
        for (rx in all) {
            if (!rx.enabled) {
                scheduler.cancelAllFor(rx.id)
                notifications.cancelDueNotification(rx.id)
                continue
            }

            scheduler.scheduleNextOccurrence(rx, nowEpochMs = nowMs)

            val snoozeAt = rx.snoozedUntilEpochMs
            when {
                rx.dueSinceEpochMs != null && snoozeAt != null -> {
                    if (snoozeAt <= nowMs) {
                        handleSnoozeElapsed(rx.id, nowMs)
                    } else {
                        scheduler.scheduleSnooze(rx.id, snoozeAt)
                    }
                }
                rx.isDueNow -> {
                    notifications.showDueNotification(rx, settings, silentRePin = true)
                    scheduler.scheduleNag(rx.id, settings.nagIntervalMinutes)
                }
            }
        }
    }
}
