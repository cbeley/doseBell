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

        private const val BRAND_TEAL = 0xFF0F766E.toInt()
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
            description = "Alerts on your phone and paired Wear OS watch when a prescription is due."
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
            description = "Silently re-pins a reminder on your phone if it is accidentally swiped away before confirming."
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
        silentRePin: Boolean = false,
        forceFreshAlert: Boolean = false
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
                    "Confirm on watch or open to slide"
                } else {
                    "Tap Taken or Snooze to clear"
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

        val takenPendingIntent = actionBroadcastIntent(
            prescriptionId = prescription.id,
            action = ReminderReceiver.ACTION_TAKEN,
            requestCode = (prescription.id.toInt() * 100) + 2
        )
        val snoozePendingIntent = actionBroadcastIntent(
            prescriptionId = prescription.id,
            action = ReminderReceiver.ACTION_SNOOZE,
            requestCode = (prescription.id.toInt() * 100) + 3
        )

        val takenAction = NotificationCompat.Action.Builder(
            R.drawable.ic_action_check,
            "Taken",
            takenPendingIntent
        )
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
            .extend(
                NotificationCompat.Action.WearableExtender()
                    .setHintDisplayActionInline(true)
                    .setHintLaunchesActivity(false)
            )
            .build()

        val snoozeAction = NotificationCompat.Action.Builder(
            R.drawable.ic_action_snooze,
            "Snooze ${settings.snoozeMinutes}m",
            snoozePendingIntent
        )
            .extend(
                NotificationCompat.Action.WearableExtender()
                    .setHintDisplayActionInline(true)
                    .setHintLaunchesActivity(false)
            )
            .build()

        val channelId = if (silentRePin) CHANNEL_SILENT_REPIN else CHANNEL_DUE_ALERT

        // Wear OS suppresses bridging for FLAG_ONGOING_EVENT notifications.
        // When watch bridging is enabled, keep the bridged notification non-ongoing so Pixel Watch
        // and other Wear OS watches always receive it, while deleteIntent still keeps it sticky on
        // the phone against accidental swipes and "Clear All".
        val useOngoingFlag = !settings.watchBridgingEnabled || silentRePin
        val localOnly = !settings.watchBridgingEnabled || silentRePin

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setColor(BRAND_TEAL)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setWhen(prescription.dueSinceEpochMs ?: System.currentTimeMillis())
            .setShowWhen(true)
            .setPriority(
                if (silentRePin) NotificationCompat.PRIORITY_DEFAULT
                else NotificationCompat.PRIORITY_HIGH
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(useOngoingFlag)
            .setLocalOnly(localOnly)
            .setAutoCancel(false)
            .setOnlyAlertOnce(silentRePin)
            .setSilent(silentRePin)
            .setContentIntent(contentPendingIntent)

        // Anti-swipe / Clear-All recovery safeguard
        if (settings.antiSwipeRePin) {
            builder.setDeleteIntent(
                actionBroadcastIntent(
                    prescriptionId = prescription.id,
                    action = ReminderReceiver.ACTION_DISMISSED,
                    requestCode = (prescription.id.toInt() * 100) + 1
                )
            )
        }

        // Phone actions depend on confirmation style
        if (settings.confirmationMode == ConfirmationMode.FAST) {
            builder.addAction(takenAction)
            builder.addAction(snoozeAction)
        } else {
            val openConfirmAction = NotificationCompat.Action.Builder(
                R.drawable.ic_action_check,
                "Confirm",
                contentPendingIntent
            ).build()
            builder.addAction(openConfirmAction)
            builder.addAction(snoozeAction)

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

        // Dedicated Wear OS WearableExtender: always surface direct wrist Taken & Snooze actions
        // with icons on Pixel Watch / Wear OS, even when phone uses Slide-to-Confirm.
        if (settings.watchBridgingEnabled && !silentRePin) {
            val wearableExtender = NotificationCompat.WearableExtender()
                .addAction(takenAction)
                .addAction(snoozeAction)
                .setDismissalId("dosebell_rx_${prescription.id}")
            builder.extend(wearableExtender)
        }

        val notifId = dueNotificationId(prescription.id)
        try {
            if (forceFreshAlert && !silentRePin) {
                // Canceling first ensures Wear OS triggers a fresh wrist vibration on nag/re-alerts.
                notificationManager.cancel(notifId)
            }
            notificationManager.notify(notifId, builder.build())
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

        val undoAction = NotificationCompat.Action.Builder(
            R.drawable.ic_action_undo,
            "Undo",
            undoIntent
        )
            .extend(
                NotificationCompat.Action.WearableExtender()
                    .setHintDisplayActionInline(true)
                    .setHintLaunchesActivity(false)
            )
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_UNDO)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setColor(BRAND_TEAL)
            .setContentTitle("Confirmed: ${prescription.name}")
            .setContentText("Tap Undo if you tapped Taken by accident.")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setLocalOnly(false)
            .setTimeoutAfter(8_000L)
            .addAction(undoAction)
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
