package io.github.cbeley.dosebell

import android.app.Application
import io.github.cbeley.dosebell.alarm.ReminderScheduler
import io.github.cbeley.dosebell.data.DoseBellDatabase
import io.github.cbeley.dosebell.data.PrescriptionRepository
import io.github.cbeley.dosebell.data.SettingsRepository
import io.github.cbeley.dosebell.notification.NotificationHelper

class DoseBellApp : Application() {

    lateinit var database: DoseBellDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var scheduler: ReminderScheduler
        private set
    lateinit var notificationHelper: NotificationHelper
        private set
    lateinit var repository: PrescriptionRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = DoseBellDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        scheduler = ReminderScheduler(this)
        notificationHelper = NotificationHelper(this).apply { createChannels() }
        repository = PrescriptionRepository(
            dao = database.prescriptionDao(),
            settingsRepository = settingsRepository,
            scheduler = scheduler,
            notifications = notificationHelper
        )
    }
}
