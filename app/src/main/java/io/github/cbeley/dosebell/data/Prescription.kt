package io.github.cbeley.dosebell.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.LocalTime

enum class FrequencyType {
    DAILY,
    SPECIFIC_DAYS,
    EVERY_X_HOURS
}

/**
 * Pure reminder entity — intentionally stores no intake history or adherence tracking.
 * Only holds the schedule configuration and live unconfirmed/snoozed reminder state.
 */
@Entity(tableName = "prescriptions")
data class Prescription(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val amount: String? = null,
    val frequencyType: String = FrequencyType.DAILY.name,
    /** Comma-separated 24h times like "12:00" or "08:00,20:00". */
    val timesCsv: String = "12:00",
    /** Bitmask for SPECIFIC_DAYS: bit 0 = Mon .. bit 6 = Sun. Default all 7 days (0b1111111 = 127). */
    val daysOfWeekMask: Int = ALL_DAYS_MASK,
    /** Interval in hours when frequencyType == EVERY_X_HOURS. */
    val intervalHours: Int = 8,
    val enabled: Boolean = true,
    /** Non-null when a reminder is actively waiting to be confirmed. */
    val dueSinceEpochMs: Long? = null,
    /** Non-null when the active reminder has been snoozed until a future timestamp. */
    val snoozedUntilEpochMs: Long? = null,
    /** Number of periodic nag chimes fired for the current unconfirmed dose. */
    val nagCount: Int = 0,
    /** Epoch ms of the most recent reminder scheduled slot confirmed taken (supports quick Undo). */
    val lastDueBeforeConfirmMs: Long? = null
) {
    val parsedFrequency: FrequencyType
        get() = runCatching { FrequencyType.valueOf(frequencyType) }.getOrDefault(FrequencyType.DAILY)

    val parsedTimes: List<LocalTime>
        get() = timesCsv.split(",")
            .mapNotNull { token ->
                val parts = token.trim().split(":")
                if (parts.size == 2) {
                    val h = parts[0].toIntOrNull()
                    val m = parts[1].toIntOrNull()
                    if (h != null && m != null && h in 0..23 && m in 0..59) {
                        LocalTime.of(h, m)
                    } else null
                } else null
            }
            .distinct()
            .sorted()
            .ifEmpty { listOf(LocalTime.of(12, 0)) }

    val parsedDays: Set<DayOfWeek>
        get() = DayOfWeek.entries.filter { day ->
            (daysOfWeekMask and (1 shl (day.value - 1))) != 0
        }.toSet().ifEmpty { DayOfWeek.entries.toSet() }

    val isDueNow: Boolean
        get() = enabled && dueSinceEpochMs != null && snoozedUntilEpochMs == null

    val isSnoozed: Boolean
        get() = enabled && dueSinceEpochMs != null && snoozedUntilEpochMs != null

    val formattedAmount: String?
        get() = amount?.trim()?.takeIf { it.isNotEmpty() }

    companion object {
        const val ALL_DAYS_MASK: Int = 0b1111111

        fun daysToMask(days: Set<DayOfWeek>): Int {
            if (days.isEmpty()) return ALL_DAYS_MASK
            var mask = 0
            for (day in days) {
                mask = mask or (1 shl (day.value - 1))
            }
            return mask
        }

        fun timesToCsv(times: List<LocalTime>): String =
            times.distinct().sorted().joinToString(",") {
                "%02d:%02d".format(it.hour, it.minute)
            }
    }
}
