package de.lunacycle.core.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import de.lunacycle.core.data.TestClockProvider
import de.lunacycle.core.data.db.CycleDatabase
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.Symptom
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CycleRepositoryImplTest {
    private lateinit var database: CycleDatabase
    private lateinit var clock: TestClockProvider
    private lateinit var repository: CycleRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = CycleDatabase.createInMemory(context, allowMainThreadQueries = true)
        clock = TestClockProvider(initialDate = LocalDate.of(2026, 5, 15))
        repository = CycleRepositoryImpl(
            database = database,
            periodDao = database.periodDao(),
            dailyLogDao = database.dailyLogDao(),
            cycleCalculator = CycleCalculator(),
            clockProvider = clock,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun togglePeriodDayStartsEndsSplitsAndIgnoresFutureDates() = runTest {
        val today = clock.today()

        repository.observeEpisodes().test {
            assertEquals(emptyList<PeriodEpisode>(), awaitItem())

            // Start ongoing period on today
            repository.togglePeriodDay(today, defaultDurationDays = 5)
            val started = awaitItem()
            assertEquals(1, started.size)
            assertEquals(today, started.first().startDate)
            assertNull(started.first().endDate)

            // Future date is ignored (E07)
            repository.togglePeriodDay(today.plusDays(1), defaultDurationDays = 5)
            expectNoEvents()

            // Toggle past date creates bounded episode
            val may1 = LocalDate.of(2026, 5, 1)
            repository.togglePeriodDay(may1, defaultDurationDays = 5)
            val withMay = awaitItem()
            assertEquals(2, withMay.size)
            assertEquals(may1, withMay[0].startDate)
            assertEquals(LocalDate.of(2026, 5, 5), withMay[0].endDate)

            // Toggle May 3 splits May 1..5 into May 1..2 and May 4..5
            repository.togglePeriodDay(LocalDate.of(2026, 5, 3), defaultDurationDays = 5)
            val split = awaitItem()
            assertEquals(3, split.size)
            assertEquals(LocalDate.of(2026, 5, 1), split[0].startDate)
            assertEquals(LocalDate.of(2026, 5, 2), split[0].endDate)
            assertEquals(LocalDate.of(2026, 5, 4), split[1].startDate)
            assertEquals(LocalDate.of(2026, 5, 5), split[1].endDate)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun upsertPeriodEpisodeSortsChronologicallyAndValidatesRange() = runTest {
        val mar = PeriodEpisode(startDate = LocalDate.of(2026, 3, 1), endDate = LocalDate.of(2026, 3, 5))
        val jan = PeriodEpisode(startDate = LocalDate.of(2026, 1, 1), endDate = LocalDate.of(2026, 1, 5))

        repository.upsertPeriodEpisode(mar)
        repository.upsertPeriodEpisode(jan)

        val episodes = repository.observeEpisodes().first()
        assertEquals(listOf(jan.startDate, mar.startDate), episodes.map { it.startDate })

        // Reject future startDate
        var failed = false
        try {
            repository.upsertPeriodEpisode(PeriodEpisode(startDate = clock.today().plusDays(2)))
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun savePeriodDatesBatchReconcilesRangePreservesExternalDatesAndSplitsGaps() = runTest {
        repository.upsertPeriodEpisode(
            PeriodEpisode(startDate = LocalDate.of(2026, 4, 29), endDate = LocalDate.of(2026, 5, 2)),
        )
        repository.upsertPeriodEpisode(
            PeriodEpisode(startDate = LocalDate.of(2026, 5, 15), endDate = null),
        )

        repository.savePeriodDatesBatch(
            selectedPeriodDates = setOf(
                LocalDate.of(2026, 5, 1),
                LocalDate.of(2026, 5, 3),
                LocalDate.of(2026, 5, 4),
                LocalDate.of(2026, 5, 20), // future -> ignored
            ),
            rangeStart = LocalDate.of(2026, 5, 1),
            rangeEnd = LocalDate.of(2026, 5, 31),
        )

        val updated = repository.observeEpisodes().first()
        assertEquals(2, updated.size)
        assertEquals(LocalDate.of(2026, 4, 29), updated[0].startDate)
        assertEquals(LocalDate.of(2026, 5, 1), updated[0].endDate)
        assertEquals(LocalDate.of(2026, 5, 3), updated[1].startDate)
        assertEquals(LocalDate.of(2026, 5, 4), updated[1].endDate)
    }

    @Test
    fun saveDailyLogHandlesSpottingVsMenstrualFlowEmptyCleanupAndDeletion() = runTest {
        val may10 = LocalDate.of(2026, 5, 10)
        val may11 = LocalDate.of(2026, 5, 11)

        // Spotting saves log WITHOUT creating PeriodEpisode (E04)
        repository.saveDailyLog(
            DailyLog(
                date = may10,
                flow = FlowIntensity.SPOTTING,
                symptoms = setOf(Symptom.CRAMPS),
            ),
        )
        assertEquals(emptyList<PeriodEpisode>(), repository.observeEpisodes().first())
        assertEquals(FlowIntensity.SPOTTING, repository.observeDailyLog(may10).first()?.flow)

        // Menstrual flow creates/extends PeriodEpisode
        repository.saveDailyLog(
            DailyLog(
                date = may11,
                flow = FlowIntensity.MEDIUM,
                moods = setOf(Mood.IRRITABLE),
            ),
        )
        val episodes = repository.observeEpisodes().first()
        assertEquals(1, episodes.size)
        assertEquals(may11, episodes.first().startDate)
        assertEquals(may11, episodes.first().endDate)

        // Saving empty log removes DailyLog row instead of storing empty marker
        repository.saveDailyLog(DailyLog(date = may10))
        assertNull(repository.observeDailyLog(may10).first())

        // deleteDailyLog removes only DailyLog, preserving PeriodEpisode
        repository.deleteDailyLog(may11)
        assertNull(repository.observeDailyLog(may11).first())
        assertEquals(1, repository.observeEpisodes().first().size)

        // clearAllCycleData wipes both
        repository.saveDailyLog(DailyLog(date = may10, note = "Test"))
        repository.clearAllCycleData()
        assertEquals(emptyList<PeriodEpisode>(), repository.observeEpisodes().first())
        assertEquals(emptyList<DailyLog>(), repository.observeDailyLogs().first())
    }
}
