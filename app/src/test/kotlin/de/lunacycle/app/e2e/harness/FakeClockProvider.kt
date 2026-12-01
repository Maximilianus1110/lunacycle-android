package de.lunacycle.app.e2e.harness

import de.lunacycle.core.domain.repository.ClockProvider
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Deterministic mutable [ClockProvider] for opaque-box E2E tests.
 * [today] is always derived from [instant] at [zoneId] so instant and calendar date stay synchronized.
 */
class FakeClockProvider(
    var instant: Instant = DEFAULT_INITIAL_INSTANT,
    zoneId: ZoneId = DEFAULT_ZONE_ID,
) : ClockProvider {

    var zoneId: ZoneId = zoneId
        private set

    constructor(
        initialDate: LocalDate,
        initialZoneId: ZoneId = DEFAULT_ZONE_ID,
        initialTime: LocalTime = LocalTime.of(9, 0),
    ) : this(
        instant = initialDate.atTime(initialTime).atZone(initialZoneId).toInstant(),
        zoneId = initialZoneId,
    )

    override fun today(): LocalDate = instant.atZone(zoneId).toLocalDate()

    override fun nowInstant(): Instant = instant

    fun setToday(
        date: LocalDate,
        time: LocalTime = LocalTime.of(9, 0),
    ) {
        instant = date.atTime(time).atZone(zoneId).toInstant()
    }

    fun advanceDays(days: Long) {
        instant = instant.atZone(zoneId).plusDays(days).toInstant()
    }

    fun advance(duration: Duration) {
        instant = instant.plus(duration)
    }

    fun setZoneId(zoneId: ZoneId) {
        this.zoneId = zoneId
    }

    companion object {
        val DEFAULT_INITIAL_INSTANT: Instant = Instant.parse("2026-05-15T09:00:00Z")
        val DEFAULT_ZONE_ID: ZoneId = ZoneId.of("Europe/Berlin")
    }
}
