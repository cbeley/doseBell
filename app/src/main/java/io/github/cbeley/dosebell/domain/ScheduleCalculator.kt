package io.github.cbeley.dosebell.domain

import io.github.cbeley.dosebell.data.FrequencyType
import io.github.cbeley.dosebell.data.Prescription
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object ScheduleCalculator {

    private val time12hFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

    /**
     * Computes the next scheduled trigger timestamp (epoch millis) strictly after [nowEpochMs].
     * Returns null if [prescription] is disabled.
     */
    fun nextTriggerEpochMs(
        prescription: Prescription,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!prescription.enabled) return null

        val now = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val times = prescription.parsedTimes

        return when (prescription.parsedFrequency) {
            FrequencyType.DAILY -> nextForDays(
                times = times,
                allowedDays = null,
                now = now,
                zoneId = zoneId
            )

            FrequencyType.SPECIFIC_DAYS -> nextForDays(
                times = times,
                allowedDays = prescription.parsedDays,
                now = now,
                zoneId = zoneId
            )

            FrequencyType.EVERY_X_HOURS -> nextForHourlyInterval(
                anchorTime = times.first(),
                intervalHours = prescription.intervalHours.coerceIn(1, 24),
                now = now,
                zoneId = zoneId
            )
        }
    }

    private fun nextForDays(
        times: List<LocalTime>,
        allowedDays: Set<java.time.DayOfWeek>?,
        now: ZonedDateTime,
        zoneId: ZoneId
    ): Long {
        val startDate: LocalDate = now.toLocalDate()
        for (dayOffset in 0L..8L) {
            val candidateDate = startDate.plusDays(dayOffset)
            if (allowedDays != null && candidateDate.dayOfWeek !in allowedDays) {
                continue
            }
            for (time in times) {
                val candidate = ZonedDateTime.of(candidateDate, time, zoneId)
                if (candidate.toInstant().toEpochMilli() > now.toInstant().toEpochMilli()) {
                    return candidate.toInstant().toEpochMilli()
                }
            }
        }
        // Fallback: tomorrow at first time
        return ZonedDateTime.of(startDate.plusDays(1), times.first(), zoneId)
            .toInstant()
            .toEpochMilli()
    }

    private fun nextForHourlyInterval(
        anchorTime: LocalTime,
        intervalHours: Int,
        now: ZonedDateTime,
        zoneId: ZoneId
    ): Long {
        val nowMillis = now.toInstant().toEpochMilli()
        // Walk forward from yesterday's anchor time in intervalHours steps so schedules stay aligned to anchorTime.
        var cursor = ZonedDateTime.of(now.toLocalDate().minusDays(1), anchorTime, zoneId)
        var guard = 0
        while (cursor.toInstant().toEpochMilli() <= nowMillis && guard < 100) {
            cursor = cursor.plusHours(intervalHours.toLong())
            guard++
        }
        return cursor.toInstant().toEpochMilli()
    }

    fun formatTime(time: LocalTime): String = time.format(time12hFormatter)

    fun formatTimesSummary(prescription: Prescription): String {
        val times = prescription.parsedTimes
        return when (prescription.parsedFrequency) {
            FrequencyType.EVERY_X_HOURS ->
                "Every ${prescription.intervalHours}h from ${formatTime(times.first())}"
            else -> times.joinToString(" · ") { formatTime(it) }
        }
    }

    fun formatFrequencySummary(prescription: Prescription): String {
        return when (prescription.parsedFrequency) {
            FrequencyType.DAILY -> {
                val count = prescription.parsedTimes.size
                when (count) {
                    1 -> "Once daily"
                    2 -> "Twice daily"
                    else -> "$count times daily"
                }
            }
            FrequencyType.SPECIFIC_DAYS -> {
                val days = prescription.parsedDays
                if (days.size == 7) {
                    "Daily"
                } else {
                    days.sortedBy { it.value }.joinToString(", ") { day ->
                        day.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
                    }
                }
            }
            FrequencyType.EVERY_X_HOURS -> "Every ${prescription.intervalHours} hours"
        }
    }
}
