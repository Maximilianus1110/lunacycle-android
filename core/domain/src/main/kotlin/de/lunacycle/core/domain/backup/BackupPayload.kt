package de.lunacycle.core.domain.backup

import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.InstantIsoSerializer
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.UserSettings
import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    @SerialName("schemaVersion")
    val schemaVersion: Int = BackupSerializer.CURRENT_SCHEMA_VERSION,
    @SerialName("exportedAt")
    @Serializable(with = InstantIsoSerializer::class)
    val exportedAt: Instant,
    @SerialName("settings")
    val settings: UserSettings = UserSettings(),
    @SerialName("episodes")
    val episodes: List<PeriodEpisode> = emptyList(),
    @SerialName("dailyLogs")
    val dailyLogs: List<DailyLog> = emptyList(),
)
