package de.lunacycle.core.data.repository

import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.CervicalMucus
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.UserSettings
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {
    private val exporter = CsvExporter()
    private val today = LocalDate.of(2026, 5, 15)

    @Test
    fun germanExportMatchesExpectedDoctorExportCsvFixtureByteForByte() {
        val expectedFile = generateSequence(File(".").canonicalFile) { it.parentFile }
            .map { File(it, "app/src/test/resources/e2e/expected_doctor_export_de.csv") }
            .first { it.isFile }
        val expectedBytes = expectedFile.readBytes()

        val episodes = listOf(
            PeriodEpisode(
                id = 1L,
                startDate = LocalDate.of(2026, 5, 1),
                endDate = LocalDate.of(2026, 5, 5),
            ),
        )
        val logs = listOf(
            DailyLog(
                date = LocalDate.of(2026, 5, 1),
                flow = FlowIntensity.MEDIUM,
                symptoms = setOf(Symptom.CRAMPS, Symptom.FATIGUE),
                moods = setOf(Mood.IRRITABLE),
                cervicalMucus = CervicalMucus.DRY,
                bbtCelsius = 36.35,
                note = "Zyklusbeginn am Morgen",
            ),
        )
        val settings = UserSettings(
            appLanguage = AppLanguage.GERMAN,
            temperatureUnit = TemperatureUnit.CELSIUS,
        )

        val out = ByteArrayOutputStream()
        val result = exporter.export(
            episodes = episodes,
            dailyLogs = logs,
            settings = settings,
            today = today,
            outputStream = out,
        )

        assertEquals(CsvExportResult.Success(rowsExported = 1, isEmptyData = false), result)
        assertArrayEquals(expectedBytes, out.toByteArray())
    }

    @Test
    fun emptyDatabaseExportsUtf8BomAndHeaderOnly() {
        val out = ByteArrayOutputStream()
        val result = exporter.export(
            episodes = emptyList(),
            dailyLogs = emptyList(),
            settings = UserSettings(appLanguage = AppLanguage.GERMAN),
            today = today,
            outputStream = out,
        )

        assertEquals(CsvExportResult.Success(rowsExported = 0, isEmptyData = true), result)
        val bytes = out.toByteArray()
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])
        val text = String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        assertEquals(
            "Datum;Zyklustag;Phase;Blutung;Symptome;Stimmung;Basaltemperatur (°C);Zervixschleim;Notiz\n",
            text,
        )
    }

    @Test
    fun englishFahrenheitExportAndRfc4180QuotingWorkCleanly() {
        val episodes = listOf(
            PeriodEpisode(id = 1L, startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5)),
        )
        val logs = listOf(
            DailyLog(
                date = LocalDate.of(2026, 5, 2),
                flow = FlowIntensity.LIGHT,
                symptoms = setOf(Symptom.HEADACHE),
                moods = setOf(Mood.HAPPY),
                bbtCelsius = 36.45,
                cervicalMucus = CervicalMucus.EGG_WHITE,
                note = "Line 1; \"quoted\"\nLine 2 🌙",
            ),
        )
        val settings = UserSettings(
            appLanguage = AppLanguage.ENGLISH,
            temperatureUnit = TemperatureUnit.FAHRENHEIT,
        )

        val out = ByteArrayOutputStream()
        val result = exporter.export(episodes, logs, settings, today, out)
        assertEquals(CsvExportResult.Success(rowsExported = 1, isEmptyData = false), result)

        val bytes = out.toByteArray()
        val text = String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        assertTrue(text.startsWith("Date;Cycle Day;Phase;Flow;Symptoms;Mood;Basal Temperature (°F);Cervical Mucus;Note\n"))
        assertTrue(text.contains("2026-05-02;2;Menstruation;Light;Headache;Happy;97.61;Egg White;\"Line 1; \"\"quoted\"\"\nLine 2 🌙\"\n"))
    }
}
