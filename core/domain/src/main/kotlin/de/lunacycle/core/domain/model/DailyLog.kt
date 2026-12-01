package de.lunacycle.core.domain.model

import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.Serializable

@Serializable
data class DailyLog(
    @Serializable(with = LocalDateIsoSerializer::class)
    val date: LocalDate,
    val flow: FlowIntensity? = null,
    val symptoms: Set<Symptom> = emptySet(),
    val painLevel: Int? = null,
    val moods: Set<Mood> = emptySet(),
    val energyLevel: Int? = null,
    val cervicalMucus: CervicalMucus? = null,
    val bbtCelsius: Double? = null,
    @Serializable(with = LocalTimeIsoSerializer::class)
    val bbtTime: LocalTime? = null,
    val bbtDisturbed: Boolean = false,
    val lhTest: LhTestResult? = null,
    val pregnancyTest: PregnancyTestResult? = null,
    val intimacy: IntimacyType? = null,
    val pillTaken: Boolean = false,
    val medications: Set<MedicationTag> = emptySet(),
    val note: String = "",
) {
    val hasAnyContent: Boolean
        get() = flow != null ||
            symptoms.isNotEmpty() ||
            painLevel != null ||
            moods.isNotEmpty() ||
            energyLevel != null ||
            cervicalMucus != null ||
            bbtCelsius != null ||
            bbtTime != null ||
            bbtDisturbed ||
            lhTest != null ||
            pregnancyTest != null ||
            intimacy != null ||
            pillTaken ||
            medications.isNotEmpty() ||
            note.isNotBlank()
}
