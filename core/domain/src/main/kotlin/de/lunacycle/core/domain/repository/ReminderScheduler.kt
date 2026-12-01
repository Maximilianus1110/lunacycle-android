package de.lunacycle.core.domain.repository

import de.lunacycle.core.domain.model.CyclePrediction
import de.lunacycle.core.domain.model.UserSettings

interface ReminderScheduler {
    suspend fun reconcileReminders(settings: UserSettings, prediction: CyclePrediction?)
    suspend fun cancelAllReminders()
}
