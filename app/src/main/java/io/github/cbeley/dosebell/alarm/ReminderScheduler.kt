package io.github.cbeley.dosebell.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.cbeley.dosebell.MainActivity
import io.github.cbeley.dosebell.data.Prescription
import io.github.cbeley.dosebell.domain.ScheduleCalculator

class ReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleNextOccurrence(
        prescription: Prescription,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        cancelDueAlarm(prescription.id)
        if (!prescription.enabled) return

        val nextMs = ScheduleCalculator.nextTriggerEpochMs(prescription, nowEpochMs) ?: return
        scheduleExactOrFallback(
            triggerAtMs = nextMs,
            operation = buildAlarmPendingIntent(
                prescriptionId = prescription.id,
                action = ReminderReceiver.ACTION_DUE,
                requestCode = dueRequestCode(prescription.id)
            ),
            useAlarmClock = true
        )
    }

    fun scheduleSnooze(prescriptionId: Long, triggerAtMs: Long) {
        cancelSnoozeAlarm(prescriptionId)
        cancelNagAlarm(prescriptionId)
        scheduleExactOrFallback(
            triggerAtMs = triggerAtMs,
            operation = buildAlarmPendingIntent(
                prescriptionId = prescriptionId,
                action = ReminderReceiver.ACTION_SNOOZE_ELAPSED,
                requestCode = snoozeRequestCode(prescriptionId)
            ),
            useAlarmClock = true
        )
    }

    fun scheduleNag(prescriptionId: Long, delayMinutes: Int) {
        cancelNagAlarm(prescriptionId)
        if (delayMinutes <= 0) return
        val triggerAtMs = System.currentTimeMillis() + delayMinutes * 60_000L
        scheduleExactOrFallback(
            triggerAtMs = triggerAtMs,
            operation = buildAlarmPendingIntent(
                prescriptionId = prescriptionId,
                action = ReminderReceiver.ACTION_NAG,
                requestCode = nagRequestCode(prescriptionId)
            ),
            useAlarmClock = false
        )
    }

    fun cancelAllFor(prescriptionId: Long) {
        cancelDueAlarm(prescriptionId)
        cancelSnoozeAlarm(prescriptionId)
        cancelNagAlarm(prescriptionId)
    }

    fun cancelDueAlarm(prescriptionId: Long) {
        alarmManager.cancel(
            buildAlarmPendingIntent(
                prescriptionId = prescriptionId,
                action = ReminderReceiver.ACTION_DUE,
                requestCode = dueRequestCode(prescriptionId)
            )
        )
    }

    fun cancelSnoozeAlarm(prescriptionId: Long) {
        alarmManager.cancel(
            buildAlarmPendingIntent(
                prescriptionId = prescriptionId,
                action = ReminderReceiver.ACTION_SNOOZE_ELAPSED,
                requestCode = snoozeRequestCode(prescriptionId)
            )
        )
    }

    fun cancelNagAlarm(prescriptionId: Long) {
        alarmManager.cancel(
            buildAlarmPendingIntent(
                prescriptionId = prescriptionId,
                action = ReminderReceiver.ACTION_NAG,
                requestCode = nagRequestCode(prescriptionId)
            )
        )
    }

    private fun scheduleExactOrFallback(
        triggerAtMs: Long,
        operation: PendingIntent,
        useAlarmClock: Boolean
    ) {
        if (canScheduleExactAlarms()) {
            if (useAlarmClock) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtMs, showIntent),
                    operation
                )
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    operation
                )
            }
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMs,
                operation
            )
        }
    }

    private fun buildAlarmPendingIntent(
        prescriptionId: Long,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderReceiver.EXTRA_PRESCRIPTION_ID, prescriptionId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun dueRequestCode(id: Long): Int = (id.toInt() * 10) + 1
    private fun snoozeRequestCode(id: Long): Int = (id.toInt() * 10) + 2
    private fun nagRequestCode(id: Long): Int = (id.toInt() * 10) + 3
}
