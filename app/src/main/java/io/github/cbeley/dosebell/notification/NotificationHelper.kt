package io.github.cbeley.dosebell.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.cbeley.dosebell.MainActivity
import io.github.cbeley.dosebell.R
import io.github.cbeley.dosebell.alarm.ReminderReceiver
import io.github.cbeley.dosebell.data.ConfirmationMode
import io.github.cbeley.dosebell.data.DoseBellSettings
import io.github.cbeley.dosebell.data.Prescription
import java.text.DateFormat
import java.util.Date

class NotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_DUE_ALERT = "dosebell_due_alert_v1"
        const val CHANNEL_SILENT_REPIN = "dosebell_silent_repin_v1"
        const val CHANNEL_UNDO = "dosebell_undo_v1"

        private const val DUE_ID_BASE = 10_000
        private const val UNDO_ID_BASE = 20_000
    }

    private val notificationManager = NotificationManagerCompat.from(context)

    fun createChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val dueChannel = NotificationChannel(
            CHANNEL_DUE_ALERT,
            "Prescription Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Persistent alerts when a scheduled prescription is due."
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 250, 150, 250)
            setSound(defaultSound, audioAttrs)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(false)
        }

        val repinChannel = NotificationChannel(
            CHANNEL_SILENT_REPIN,
            "Pinned Reminder Recovery",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Silently re-pins a reminder if it is accidentally swiped away before confirming."
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val undoChannel = NotificationChannel(
            CHANNEL_UNDO,
            "Confirmation Undo",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Brief notification allowing you to undo an accidental confirmation."
            setSound(null, null)
            enableVibration(false)
        }

        manager.createNotificationChannels(listOf(dueChannel, repinChannel, undoChannel))
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            notificationManager.areNotificationsEnabled()
        }
    }

    fun showDueNotification(
        prescription: Prescription,
        settings: DoseBellSettings,
        silentRePin: Boolean = false
    ) {
        if (!hasNotificationPermission()) return

        val amountPart = prescription.formattedAmount?.let { " ($it)" } ?: ""
        val title = "Take ${prescription.name}$amountPart"

        val dueTimeText = prescription.dueSinceEpochMs?.let {
            DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it))
        }
        val subtitle = buildString {
            if (dueTimeText != null) append("Due at $dueTimeText")
            if (prescription.nagCount > 0) {
                if (isNotEmpty()) append(" · ")
                append("Reminder #${prescription.nagCount + 1}")
            }
            if (isNotEmpty()) append(" · ")
            append(
                if (settings.confirmationMode == ConfirmationMode.SLIDE_TO_CONFIRM) {
                    "Tap to slide & confirm"
                } else {
                    "Stays pinned until confirmed"
                }
            )
        }

        val openIntent = if (settings.confirmationMode == ConfirmationMode.SLIDE_TO_CONFIRM) {
            Intent(context, ConfirmDoseActivity::class.java).apply {
                putExtra(ReminderReceiver.EXTRA_PRESCRIPTION_ID, prescription.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                putExtra(ReminderReceiver.EXTRA_PRESCRIPTION_ID, prescription.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }

        val contentPendingIntent = PendingIntent.getActivity(
            context,
            dueNotificationId(prescription.id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (silentRePin) CHANNEL_SILENT_REPIN else CHANNEL_DUE_ALERT

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setPriority(
                if (silentRePin) NotificationCompat.PRIORITY_DEFAULT
                else NotificationCompat.PRIORITY_HIGH
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(silentRePin)
            .setSilent(silentRePin)
            .setContentIntent(contentPendingIntent)

        // Android 14+ anti-swipe safeguard: re-post silently if swiped away while unlocked.
        if (settings.antiSwipeRePin) {
            builder.setDeleteIntent(
                actionBroadcastIntent(
                    prescriptionId = prescription.id,
                    action = ReminderReceiver.ACTION_DISMISSED,
                    requestCode = (prescription.id.toInt() * 100) + 1
                )
            )
        }

        // Actions depend on user's chosen confirmation mode
        if (settings.confirmationMode == ConfirmationMode.FAST) {
            builder.addAction(
                0,
                "Taken",
                actionBroadcastIntent(
                    prescriptionId = prescription.id,
                    action = ReminderReceiver.ACTION_TAKEN,
                    requestCode = (prescription.id.toInt() * 100) + 2
                )
            )
            builder.addAction(
                0,
                "Snooze ${settings.snoozeMinutes}m",
                actionBroadcastIntent(
                    prescriptionId = prescription.id,
                    action = ReminderReceiver.ACTION_SNOOZE,
                    requestCode = (prescription.id.toInt() * 100) + 3
                )
            )
        } else {
            // Slide-to-Confirm mode: open lock card to confirm, plus Snooze option
            builder.addAction(
                0,
                "Confirm",
                contentPendingIntent
            )
            builder.addAction(
                0,
                "Snooze ${settings.snoozeMinutes}m",
                actionBroadcastIntent(
                    prescriptionId = prescription.id,
                    action = ReminderReceiver.ACTION_SNOOZE,
                    requestCode = (prescription.id.toInt() * 100) + 3
                )
            )
            if (!silentRePin) {
                val canFullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.canUseFullScreenIntent()
                } else {
                    true
                }
                if (canFullScreen) {
                    builder.setFullScreenIntent(contentPendingIntent, true)
                }
            }
        }

        try {
            notificationManager.notify(dueNotificationId(prescription.id), builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun showUndoConfirmationNotification(prescription: Prescription) {
        if (!hasNotificationPermission()) return

        val undoIntent = actionBroadcastIntent(
            prescriptionId = prescription.id,
            action = ReminderReceiver.ACTION_UNDO_TAKEN,
            requestCode = (prescription.id.toInt() * 100) + 4
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_UNDO)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle("Confirmed: ${prescription.name}")
            .setContentText("Tap Undo if you tapped Taken by accident.")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setTimeoutAfter(8_000L)
            .addAction(0, "Undo", undoIntent)
            .build()

        try {
            notificationManager.notify(undoNotificationId(prescription.id), notification)
        } catch (_: SecurityException) {
            // Ignore
        }
    }

    fun cancelDueNotification(prescriptionId: Long) {
        notificationManager.cancel(dueNotificationId(prescriptionId))
    }

    fun cancelUndoNotification(prescriptionId: Long) {
        notificationManager.cancel(undoNotificationId(prescriptionId))
    }

    private fun actionBroadcastIntent(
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

    private fun dueNotificationId(id: Long): Int = DUE_ID_BASE + id.toInt()
    private fun undoNotificationId(id: Long): Int = UNDO_ID_BASE + id.toInt()
}
