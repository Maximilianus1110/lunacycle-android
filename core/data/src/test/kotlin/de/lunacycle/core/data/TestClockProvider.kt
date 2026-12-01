package de.lunacycle.core.data

import de.lunacycle.core.domain.repository.ClockProvider
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class TestClockProvider(
    initialDate: LocalDate = LocalDate.of(2026, 5, 15),
    initialTime: LocalTime = LocalTime.of(9, 0),
    var zoneId: ZoneId = ZoneId.of("Europe/Berlin"),
) : ClockProvider {
    private var currentInstant: Instant = initialDate.atTime(initialTime).atZone(zoneId).toInstant()

    override fun today(): LocalDate = currentInstant.atZone(zoneId).toLocalDate()

    override fun nowInstant(): Instant = currentInstant

    fun setDateTime(
        date: LocalDate,
        time: LocalTime = LocalTime.of(9, 0),
        zone: ZoneId = zoneId,
    ) {
        zoneId = zone
        currentInstant = date.atTime(time).atZone(zone).toInstant()
    }

    fun advance(duration: Duration) {
        currentInstant = currentInstant.plus(duration)
    }

    fun advanceDays(days: Long) {
        currentInstant = currentInstant.atZone(zoneId).plusDays(days).toInstant()
    }

    fun advanceSeconds(seconds: Long) {
        currentInstant = currentInstant.plusSeconds(seconds)
    }

    fun advanceMillis(millis: Long) {
        currentInstant = currentInstant.plusMillis(millis)
    }
}
