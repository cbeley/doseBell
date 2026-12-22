package io.github.cbeley.dosebell.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.cbeley.dosebell.DoseBellApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_DUE = "io.github.cbeley.dosebell.ACTION_DUE"
        const val ACTION_SNOOZE_ELAPSED = "io.github.cbeley.dosebell.ACTION_SNOOZE_ELAPSED"
        const val ACTION_NAG = "io.github.cbeley.dosebell.ACTION_NAG"
        const val ACTION_TAKEN = "io.github.cbeley.dosebell.ACTION_TAKEN"
        const val ACTION_UNDO_TAKEN = "io.github.cbeley.dosebell.ACTION_UNDO_TAKEN"
        const val ACTION_SNOOZE = "io.github.cbeley.dosebell.ACTION_SNOOZE"
        const val ACTION_DISMISSED = "io.github.cbeley.dosebell.ACTION_DISMISSED"

        const val EXTRA_PRESCRIPTION_ID = "extra_prescription_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val prescriptionId = intent.getLongExtra(EXTRA_PRESCRIPTION_ID, -1L)
        if (prescriptionId <= 0L) return

        val app = context.applicationContext as DoseBellApp
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_DUE -> app.repository.markDueNow(prescriptionId)
                    ACTION_SNOOZE_ELAPSED -> app.repository.handleSnoozeElapsed(prescriptionId)
                    ACTION_NAG -> app.repository.handleNag(prescriptionId)
                    ACTION_TAKEN -> app.repository.confirmTaken(
                        prescriptionId = prescriptionId,
                        showUndoNotification = true
                    )
                    ACTION_UNDO_TAKEN -> app.repository.undoTaken(prescriptionId)
                    ACTION_SNOOZE -> app.repository.snooze(prescriptionId)
                    ACTION_DISMISSED -> app.repository.handleNotificationSwipedAway(prescriptionId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
