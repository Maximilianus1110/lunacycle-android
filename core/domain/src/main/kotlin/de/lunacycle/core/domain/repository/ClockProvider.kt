package de.lunacycle.core.domain.repository

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Abstraction over system clock so domain logic and UI tests remain deterministic.
 */
interface ClockProvider {
    fun today(): LocalDate
    fun nowInstant(): Instant
}

class SystemClockProvider(
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : ClockProvider {
    override fun today(): LocalDate = LocalDate.now(zoneId)

    override fun nowInstant(): Instant = Instant.now()
}
