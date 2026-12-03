package de.lunacycle.core.data.repository

import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.CervicalMucus
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.UserSettings
import java.io.IOException
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

class CsvExporter(
    private val predictionEngine: PredictionEngine = PredictionEngine(),
) {
    fun export(
        episodes: List<PeriodEpisode>,
        dailyLogs: List<DailyLog>,
        settings: UserSettings,
        today: LocalDate,
        outputStream: OutputStream,
    ): CsvExportResult {
        val isGerman = resolveIsGerman(settings.appLanguage)
        val unitLabel = if (settings.temperatureUnit == TemperatureUnit.FAHRENHEIT) "°F" else "°C"
        val prediction = predictionEngine.predict(
            episodes = episodes,
            dailyLogs = dailyLogs,
            settings = settings,
            today = today,
        )
        val exportLogs = dailyLogs.filter { it.hasAnyContent }.sortedBy { it.date }

        return try {
            outputStream.write(UTF8_BOM)
            val writer = OutputStreamWriter(outputStream, Charsets.UTF_8)
            writer.write(headerRow(isGerman, unitLabel))
            writer.write("\n")

            for (log in exportLogs) {
                val matchingCycle = prediction.analyzedCycles.lastOrNull { cycle ->
                    !log.date.isBefore(cycle.startDate) &&
                        (cycle.endDate == null || !log.date.isAfter(cycle.endDate))
                }
                val cycleDay = matchingCycle?.let {
                    (ChronoUnit.DAYS.between(it.startDate, log.date).toInt() + 1).toString()
                }.orEmpty()

                val phase = predictionEngine.phaseForDate(log.date, prediction, settings)
                val phaseLabel = phase?.let { localizedPhase(it, isGerman) }.orEmpty()
                val flowLabel = log.flow?.let { localizedFlow(it, isGerman) }.orEmpty()
                val symptomsLabel = log.symptoms
                    .sortedBy { it.ordinal }
                    .joinToString(separator = ", ") { localizedSymptom(it, isGerman) }
                val moodsLabel = log.moods
                    .sortedBy { it.ordinal }
                    .joinToString(separator = ", ") { localizedMood(it, isGerman) }
                val tempLabel = log.bbtCelsius?.let { celsius ->
                    val display = if (settings.temperatureUnit == TemperatureUnit.FAHRENHEIT) {
                        DateValidator.celsiusToFahrenheit(celsius)
                    } else {
                        DateValidator.roundToTwoDecimals(celsius)
                    }
                    String.format(Locale.US, "%.2f", display)
                }.orEmpty()
                val mucusLabel = log.cervicalMucus?.let { localizedMucus(it, isGerman) }.orEmpty()

                val row = listOf(
                    escapeCsv(log.date.toString()),
                    escapeCsv(cycleDay),
                    escapeCsv(phaseLabel),
                    escapeCsv(flowLabel),
                    escapeCsv(symptomsLabel),
                    escapeCsv(moodsLabel),
                    escapeCsv(tempLabel),
                    escapeCsv(mucusLabel),
                    escapeCsvNote(log.note),
                ).joinToString(separator = ";")

                writer.write(row)
                writer.write("\n")
            }

            writer.flush()
            outputStream.flush()
            CsvExportResult.Success(
                rowsExported = exportLogs.size,
                isEmptyData = exportLogs.isEmpty(),
            )
        } catch (e: IOException) {
            CsvExportResult.Failure(e.message ?: "Failed to write CSV export")
        }
    }

    private fun resolveIsGerman(language: AppLanguage): Boolean = when (language) {
        AppLanguage.GERMAN -> true
        AppLanguage.ENGLISH -> false
        AppLanguage.SYSTEM -> Locale.getDefault().language != "en"
    }

    private fun headerRow(isGerman: Boolean, unitLabel: String): String =
        if (isGerman) {
            "Datum;Zyklustag;Phase;Blutung;Symptome;Stimmung;Basaltemperatur ($unitLabel);Zervixschleim;Notiz"
        } else {
            "Date;Cycle Day;Phase;Flow;Symptoms;Mood;Basal Temperature ($unitLabel);Cervical Mucus;Note"
        }

    private fun localizedPhase(phase: CyclePhase, isGerman: Boolean): String = if (isGerman) {
        when (phase) {
            CyclePhase.MENSTRUATION -> "Menstruation"
            CyclePhase.FOLLICULAR -> "Follikelphase"
            CyclePhase.OVULATION -> "Eisprungphase"
            CyclePhase.LUTEAL -> "Lutealphase"
        }
    } else {
        when (phase) {
            CyclePhase.MENSTRUATION -> "Menstruation"
            CyclePhase.FOLLICULAR -> "Follicular"
            CyclePhase.OVULATION -> "Ovulation"
            CyclePhase.LUTEAL -> "Luteal"
        }
    }

    private fun localizedFlow(flow: FlowIntensity, isGerman: Boolean): String = if (isGerman) {
        when (flow) {
            FlowIntensity.SPOTTING -> "Schmierblutung"
            FlowIntensity.LIGHT -> "Leicht"
            FlowIntensity.MEDIUM -> "Mittel"
            FlowIntensity.HEAVY -> "Stark"
            FlowIntensity.VERY_HEAVY -> "Sehr stark"
        }
    } else {
        when (flow) {
            FlowIntensity.SPOTTING -> "Spotting"
            FlowIntensity.LIGHT -> "Light"
            FlowIntensity.MEDIUM -> "Medium"
            FlowIntensity.HEAVY -> "Heavy"
            FlowIntensity.VERY_HEAVY -> "Very heavy"
        }
    }

    private fun localizedSymptom(symptom: Symptom, isGerman: Boolean): String = if (isGerman) {
        when (symptom) {
            Symptom.CRAMPS -> "Krämpfe"
            Symptom.HEADACHE -> "Kopfschmerzen"
            Symptom.BACK_PAIN -> "Rückenschmerzen"
            Symptom.BREAST_TENDERNESS -> "Brustspannen"
            Symptom.BLOATING -> "Blähungen"
            Symptom.ACNE -> "Akne"
            Symptom.FATIGUE -> "Müdigkeit"
            Symptom.NAUSEA -> "Übelkeit"
            Symptom.DIZZINESS -> "Schwindel"
            Symptom.CRAVINGS -> "Heißhunger"
            Symptom.DIGESTION -> "Verdauung"
            Symptom.INSOMNIA -> "Schlafstörungen"
        }
    } else {
        when (symptom) {
            Symptom.CRAMPS -> "Cramps"
            Symptom.HEADACHE -> "Headache"
            Symptom.BACK_PAIN -> "Back Pain"
            Symptom.BREAST_TENDERNESS -> "Breast Tenderness"
            Symptom.BLOATING -> "Bloating"
            Symptom.ACNE -> "Acne"
            Symptom.FATIGUE -> "Fatigue"
            Symptom.NAUSEA -> "Nausea"
            Symptom.DIZZINESS -> "Dizziness"
            Symptom.CRAVINGS -> "Cravings"
            Symptom.DIGESTION -> "Digestion"
            Symptom.INSOMNIA -> "Insomnia"
        }
    }

    private fun localizedMood(mood: Mood, isGerman: Boolean): String = if (isGerman) {
        when (mood) {
            Mood.HAPPY -> "Glücklich"
            Mood.IRRITABLE -> "Reizbar"
            Mood.SAD -> "Traurig"
            Mood.ANXIOUS -> "Ängstlich"
            Mood.SENSITIVE -> "Sensibel"
            Mood.STRESSED -> "Gestresst"
            Mood.MOTIVATED -> "Motiviert"
        }
    } else {
        when (mood) {
            Mood.HAPPY -> "Happy"
            Mood.IRRITABLE -> "Irritable"
            Mood.SAD -> "Sad"
            Mood.ANXIOUS -> "Anxious"
            Mood.SENSITIVE -> "Sensitive"
            Mood.STRESSED -> "Stressed"
            Mood.MOTIVATED -> "Motivated"
        }
    }

    private fun localizedMucus(mucus: CervicalMucus, isGerman: Boolean): String = if (isGerman) {
        when (mucus) {
            CervicalMucus.DRY -> "Trocken"
            CervicalMucus.STICKY -> "Klebrig"
            CervicalMucus.CREAMY -> "Cremig"
            CervicalMucus.WATERY -> "Wässrig"
            CervicalMucus.EGG_WHITE -> "Spinnbar / Eiweißartig"
        }
    } else {
        when (mucus) {
            CervicalMucus.DRY -> "Dry"
            CervicalMucus.STICKY -> "Sticky"
            CervicalMucus.CREAMY -> "Creamy"
            CervicalMucus.WATERY -> "Watery"
            CervicalMucus.EGG_WHITE -> "Egg White"
        }
    }

    private fun escapeCsv(value: String): String {
        if (value.isEmpty()) return ""
        return if (value.any { it == ';' || it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun escapeCsvNote(note: String): String {
        if (note.isEmpty()) return ""
        return "\"${note.replace("\"", "\"\"")}\""
    }

    companion object {
        private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
    }
}
