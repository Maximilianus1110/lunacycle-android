package de.lunacycle.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import de.lunacycle.core.domain.model.CervicalMucus
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.IntimacyType
import de.lunacycle.core.domain.model.LhTestResult
import de.lunacycle.core.domain.model.MedicationTag
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PregnancyTestResult
import de.lunacycle.core.domain.model.Symptom
import java.time.LocalDate
import java.time.LocalTime

@Entity(tableName = "daily_logs")
data class DailyLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "date")
    val date: LocalDate,
    @ColumnInfo(name = "flow")
    val flow: FlowIntensity? = null,
    @ColumnInfo(name = "symptoms")
    val symptoms: Set<Symptom> = emptySet(),
    @ColumnInfo(name = "pain_level")
    val painLevel: Int? = null,
    @ColumnInfo(name = "moods")
    val moods: Set<Mood> = emptySet(),
    @ColumnInfo(name = "energy_level")
    val energyLevel: Int? = null,
    @ColumnInfo(name = "cervical_mucus")
    val cervicalMucus: CervicalMucus? = null,
    @ColumnInfo(name = "bbt_celsius")
    val bbtCelsius: Double? = null,
    @ColumnInfo(name = "bbt_time")
    val bbtTime: LocalTime? = null,
    @ColumnInfo(name = "bbt_disturbed")
    val bbtDisturbed: Boolean = false,
    @ColumnInfo(name = "lh_test")
    val lhTest: LhTestResult? = null,
    @ColumnInfo(name = "pregnancy_test")
    val pregnancyTest: PregnancyTestResult? = null,
    @ColumnInfo(name = "intimacy")
    val intimacy: IntimacyType? = null,
    @ColumnInfo(name = "pill_taken")
    val pillTaken: Boolean = false,
    @ColumnInfo(name = "medications")
    val medications: Set<MedicationTag> = emptySet(),
    @ColumnInfo(name = "note")
    val note: String = "",
)

fun DailyLogEntity.toDomain(): DailyLog = DailyLog(
    date = date,
    flow = flow,
    symptoms = symptoms,
    painLevel = painLevel,
    moods = moods,
    energyLevel = energyLevel,
    cervicalMucus = cervicalMucus,
    bbtCelsius = bbtCelsius,
    bbtTime = bbtTime,
    bbtDisturbed = bbtDisturbed,
    lhTest = lhTest,
    pregnancyTest = pregnancyTest,
    intimacy = intimacy,
    pillTaken = pillTaken,
    medications = medications,
    note = note,
)

fun DailyLog.toEntity(): DailyLogEntity = DailyLogEntity(
    date = date,
    flow = flow,
    symptoms = symptoms,
    painLevel = painLevel,
    moods = moods,
    energyLevel = energyLevel,
    cervicalMucus = cervicalMucus,
    bbtCelsius = bbtCelsius,
    bbtTime = bbtTime,
    bbtDisturbed = bbtDisturbed,
    lhTest = lhTest,
    pregnancyTest = pregnancyTest,
    intimacy = intimacy,
    pillTaken = pillTaken,
    medications = medications,
    note = note,
)
