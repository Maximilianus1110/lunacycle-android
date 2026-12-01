package de.lunacycle.core.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters

enum class ReminderType(
    val notificationId: Int,
    val channelId: String,
) {
    PERIOD_UPCOMING(1001, NotificationHelper.CHANNEL_ID_PERIOD),
    PERIOD_OVERDUE(1002, NotificationHelper.CHANNEL_ID_PERIOD),
    FERTILE_WINDOW(1003, NotificationHelper.CHANNEL_ID_FERTILITY),
    OVULATION(1004, NotificationHelper.CHANNEL_ID_FERTILITY),
    DAILY_LOG(1005, NotificationHelper.CHANNEL_ID_DAILY),
}

class CycleReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val typeRaw = inputData.getString(KEY_REMINDER_TYPE) ?: return Result.failure()
        val type = ReminderType.entries.firstOrNull { it.name == typeRaw } ?: return Result.failure()

        val discreet = inputData.getBoolean(KEY_DISCREET, false)
        val daysBefore = inputData.getInt(KEY_DAYS_BEFORE, 0)
        val customLabel = inputData.getString(KEY_CUSTOM_LABEL).orEmpty()
        val languageTag = inputData.getString(KEY_LANGUAGE_TAG)

        NotificationHelper(applicationContext).showNotification(
            type = type,
            discreet = discreet,
            daysBefore = daysBefore,
            customLabel = customLabel,
            languageTag = languageTag,
        )

        return Result.success()
    }

    companion object {
        const val KEY_REMINDER_TYPE = "reminder_type"
        const val KEY_DISCREET = "discreet"
        const val KEY_DAYS_BEFORE = "days_before"
        const val KEY_CUSTOM_LABEL = "custom_label"
        const val KEY_LANGUAGE_TAG = "language_tag"

        fun buildInputData(
            type: ReminderType,
            discreet: Boolean,
            daysBefore: Int = 0,
            customLabel: String = "",
            languageTag: String? = null,
        ): Data = Data.Builder()
            .putString(KEY_REMINDER_TYPE, type.name)
            .putBoolean(KEY_DISCREET, discreet)
            .putInt(KEY_DAYS_BEFORE, daysBefore)
            .putString(KEY_CUSTOM_LABEL, customLabel)
            .apply {
                if (!languageTag.isNullOrBlank()) {
                    putString(KEY_LANGUAGE_TAG, languageTag)
                }
            }
            .build()
    }
}
