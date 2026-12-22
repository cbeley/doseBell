package io.github.cbeley.dosebell

import io.github.cbeley.dosebell.data.FrequencyType
import io.github.cbeley.dosebell.data.Prescription
import io.github.cbeley.dosebell.domain.ScheduleCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleCalculatorTest {

    private val zone = ZoneId.of("America/Los_Angeles")

    @Test
    fun `daily prescription schedules later same day when before trigger time`() {
        val rx = Prescription(
            name = "Allopurinol",
            amount = "300 mg",
            frequencyType = FrequencyType.DAILY.name,
            timesCsv = "12:00"
        )
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 21), LocalTime.of(9, 30), zone)
        val next = ScheduleCalculator.nextTriggerEpochMs(rx, now.toInstant().toEpochMilli(), zone)

        val expected = ZonedDateTime.of(LocalDate.of(2026, 12, 21), LocalTime.of(12, 0), zone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expected, next)
    }

    @Test
    fun `daily prescription rolls over to tomorrow when exact time has passed`() {
        val rx = Prescription(
            name = "Allopurinol",
            frequencyType = FrequencyType.DAILY.name,
            timesCsv = "12:00"
        )
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 21), LocalTime.of(12, 0), zone)
        val next = ScheduleCalculator.nextTriggerEpochMs(rx, now.toInstant().toEpochMilli(), zone)

        val expected = ZonedDateTime.of(LocalDate.of(2026, 12, 22), LocalTime.of(12, 0), zone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expected, next)
    }

    @Test
    fun `twice daily picks evening slot after morning slot passes`() {
        val rx = Prescription(
            name = "Metformin",
            frequencyType = FrequencyType.DAILY.name,
            timesCsv = "08:00,20:00"
        )
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 21), LocalTime.of(10, 0), zone)
        val next = ScheduleCalculator.nextTriggerEpochMs(rx, now.toInstant().toEpochMilli(), zone)

        val expected = ZonedDateTime.of(LocalDate.of(2026, 12, 21), LocalTime.of(20, 0), zone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expected, next)
    }

    @Test
    fun `specific days skips non-selected days`() {
        // 2026-12-21 is a Monday. Schedule only Wednesday and Friday at 09:00.
        val rx = Prescription(
            name = "Vitamin D",
            frequencyType = FrequencyType.SPECIFIC_DAYS.name,
            timesCsv = "09:00",
            daysOfWeekMask = Prescription.daysToMask(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        )
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 21), LocalTime.of(8, 0), zone)
        val next = ScheduleCalculator.nextTriggerEpochMs(rx, now.toInstant().toEpochMilli(), zone)

        val expected = ZonedDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(9, 0), zone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expected, next)
    }

    @Test
    fun `hourly interval aligns cleanly to anchor time`() {
        val rx = Prescription(
            name = "Antibiotic",
            frequencyType = FrequencyType.EVERY_X_HOURS.name,
            timesCsv = "08:00",
            intervalHours = 8
        )
        // At 10:15 AM, next 8h slot from 08:00 is 16:00 (4:00 PM)
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 21), LocalTime.of(10, 15), zone)
        val next = ScheduleCalculator.nextTriggerEpochMs(rx, now.toInstant().toEpochMilli(), zone)

        val expected = ZonedDateTime.of(LocalDate.of(2026, 12, 21), LocalTime.of(16, 0), zone)
            .toInstant()
            .toEpochMilli()
        assertEquals(expected, next)
    }

    @Test
    fun `disabled prescription returns null`() {
        val rx = Prescription(name = "Allopurinol", enabled = false)
        assertNull(ScheduleCalculator.nextTriggerEpochMs(rx, System.currentTimeMillis(), zone))
    }
}
