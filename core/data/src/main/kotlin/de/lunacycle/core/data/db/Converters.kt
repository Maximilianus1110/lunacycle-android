package de.lunacycle.core.data.db

import androidx.room.TypeConverter
import de.lunacycle.core.domain.model.CervicalMucus
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.IntimacyType
import de.lunacycle.core.domain.model.LhTestResult
import de.lunacycle.core.domain.model.MedicationTag
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PregnancyTestResult
import de.lunacycle.core.domain.model.Symptom
import java.time.LocalDate
import java.time.LocalTime

class Converters {
    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? =
        value?.takeIf { it.isNotBlank() }?.let(LocalDate::parse)

    @TypeConverter
    fun fromLocalTime(value: LocalTime?): String? = value?.toString()

    @TypeConverter
    fun toLocalTime(value: String?): LocalTime? =
        value?.takeIf { it.isNotBlank() }?.let(LocalTime::parse)

    @TypeConverter
    fun fromFlowIntensity(value: FlowIntensity?): String? = value?.name

    @TypeConverter
    fun toFlowIntensity(value: String?): FlowIntensity? =
        FlowIntensity.entries.firstOrNull { it.name == value }

    @TypeConverter
    fun fromCervicalMucus(value: CervicalMucus?): String? = value?.name

    @TypeConverter
    fun toCervicalMucus(value: String?): CervicalMucus? =
        CervicalMucus.entries.firstOrNull { it.name == value }

    @TypeConverter
    fun fromLhTestResult(value: LhTestResult?): String? = value?.name

    @TypeConverter
    fun toLhTestResult(value: String?): LhTestResult? =
        LhTestResult.entries.firstOrNull { it.name == value }

    @TypeConverter
    fun fromPregnancyTestResult(value: PregnancyTestResult?): String? = value?.name

    @TypeConverter
    fun toPregnancyTestResult(value: String?): PregnancyTestResult? =
        PregnancyTestResult.entries.firstOrNull { it.name == value }

    @TypeConverter
    fun fromIntimacyType(value: IntimacyType?): String? = value?.name

    @TypeConverter
    fun toIntimacyType(value: String?): IntimacyType? =
        IntimacyType.entries.firstOrNull { it.name == value }

    @TypeConverter
    fun fromSymptomSet(values: Set<Symptom>?): String =
        encodeEnumSet(values)

    @TypeConverter
    fun toSymptomSet(raw: String?): Set<Symptom> =
        decodeEnumSet(raw, Symptom.entries)

    @TypeConverter
    fun fromMoodSet(values: Set<Mood>?): String =
        encodeEnumSet(values)

    @TypeConverter
    fun toMoodSet(raw: String?): Set<Mood> =
        decodeEnumSet(raw, Mood.entries)

    @TypeConverter
    fun fromMedicationTagSet(values: Set<MedicationTag>?): String =
        encodeEnumSet(values)

    @TypeConverter
    fun toMedicationTagSet(raw: String?): Set<MedicationTag> =
        decodeEnumSet(raw, MedicationTag.entries)

    private fun <T : Enum<T>> encodeEnumSet(values: Set<T>?): String {
        if (values.isNullOrEmpty()) return ""
        return values.sortedBy { it.ordinal }.joinToString(separator = ",") { it.name }
    }

    private fun <T : Enum<T>> decodeEnumSet(raw: String?, entries: List<T>): Set<T> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { token ->
                val trimmed = token.trim()
                entries.firstOrNull { it.name == trimmed }
            }
            .toSet()
    }
}
