package de.lunacycle.core.domain

import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.repository.ClockProvider
import de.lunacycle.core.domain.repository.SystemClockProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainSmokeTest {
    @Test
    fun cycleDefaultsAreWithinPhysiologicalBounds() {
        assertEquals(28, CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS)
        assertEquals(5, CycleDefaults.DEFAULT_PERIOD_LENGTH_DAYS)
        assertEquals(14, CycleDefaults.DEFAULT_LUTEAL_PHASE_DAYS)
        assertTrue(CycleDefaults.MIN_CYCLE_LENGTH_DAYS < CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS)
        assertTrue(CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS < CycleDefaults.MAX_CYCLE_LENGTH_DAYS)
    }

    @Test
    fun cyclePhasesContainExpectedFourEntries() {
        assertEquals(
            listOf(
                CyclePhase.MENSTRUATION,
                CyclePhase.FOLLICULAR,
                CyclePhase.OVULATION,
                CyclePhase.LUTEAL,
            ),
            CyclePhase.entries,
        )
    }

    @Test
    fun clockProviderContractSupportsDeterministicAndSystemClocks() {
        val fixedDate = LocalDate.of(2026, 5, 1)
        val fixedInstant = Instant.parse("2026-05-01T08:30:00Z")
        val fakeClock = object : ClockProvider {
            override fun today(): LocalDate = fixedDate
            override fun nowInstant(): Instant = fixedInstant
        }

        assertEquals(fixedDate, fakeClock.today())
        assertEquals(fixedInstant, fakeClock.nowInstant())

        val systemClock = SystemClockProvider(ZoneOffset.UTC)
        assertTrue(systemClock.nowInstant() > Instant.EPOCH)
        assertTrue(systemClock.today().year >= 2024)
    }
}
