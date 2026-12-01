package de.lunacycle.core.data.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.lunacycle.core.data.R
import de.lunacycle.core.domain.model.AppLanguage
import java.util.Locale

class NotificationHelper(
    private val context: Context,
) {
    fun createNotificationChannels(language: AppLanguage = AppLanguage.SYSTEM) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val resContext = localizedContext(language.languageTag)

        val periodChannel = NotificationChannel(
            CHANNEL_ID_PERIOD,
            resContext.getString(R.string.lunacycle_channel_period_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = resContext.getString(R.string.lunacycle_channel_period_desc)
        }

        val fertilityChannel = NotificationChannel(
            CHANNEL_ID_FERTILITY,
            resContext.getString(R.string.lunacycle_channel_fertility_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = resContext.getString(R.string.lunacycle_channel_fertility_desc)
        }

        val dailyChannel = NotificationChannel(
            CHANNEL_ID_DAILY,
            resContext.getString(R.string.lunacycle_channel_daily_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = resContext.getString(R.string.lunacycle_channel_daily_desc)
        }

        manager.createNotificationChannels(
            listOf(periodChannel, fertilityChannel, dailyChannel),
        )
    }

    fun canPostNotifications(): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return true
    }

    fun showNotification(
        type: ReminderType,
        discreet: Boolean,
        daysBefore: Int = 0,
        customLabel: String = "",
        languageTag: String? = null,
    ): Boolean {
        val language = AppLanguage.entries.firstOrNull { it.languageTag == languageTag } ?: AppLanguage.SYSTEM
        createNotificationChannels(language)

        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val resContext = localizedContext(languageTag)
        val (title, body) = resolveTitleAndBody(
            resContext = resContext,
            type = type,
            discreet = discreet,
            daysBefore = daysBefore,
            customLabel = customLabel,
        )

        val builder = NotificationCompat.Builder(context, type.channelId)
            .setSmallIcon(R.drawable.ic_lunacycle_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        if (launchIntent != null) {
            val pendingIntent = PendingIntent.getActivity(
                context,
                type.notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.setContentIntent(pendingIntent)
        }

        NotificationManagerCompat.from(context).notify(type.notificationId, builder.build())
        return true
    }

    private fun resolveTitleAndBody(
        resContext: Context,
        type: ReminderType,
        discreet: Boolean,
        daysBefore: Int,
        customLabel: String,
    ): Pair<String, String> {
        if (discreet) {
            return resContext.getString(R.string.lunacycle_notif_discreet_title) to
                resContext.getString(R.string.lunacycle_notif_discreet_body)
        }

        return when (type) {
            ReminderType.PERIOD_UPCOMING -> {
                val title = resContext.getString(R.string.lunacycle_notif_period_upcoming_title)
                val body = when {
                    daysBefore <= 0 -> resContext.getString(R.string.lunacycle_notif_period_upcoming_today_body)
                    daysBefore == 1 -> resContext.getString(R.string.lunacycle_notif_period_upcoming_tomorrow_body)
                    else -> resContext.getString(R.string.lunacycle_notif_period_upcoming_days_body, daysBefore)
                }
                title to body
            }

            ReminderType.PERIOD_OVERDUE -> {
                resContext.getString(R.string.lunacycle_notif_period_overdue_title) to
                    resContext.getString(R.string.lunacycle_notif_period_overdue_body)
            }

            ReminderType.FERTILE_WINDOW -> {
                resContext.getString(R.string.lunacycle_notif_fertile_title) to
                    resContext.getString(R.string.lunacycle_notif_fertile_body)
            }

            ReminderType.OVULATION -> {
                resContext.getString(R.string.lunacycle_notif_ovulation_title) to
                    resContext.getString(R.string.lunacycle_notif_ovulation_body)
            }

            ReminderType.DAILY_LOG -> {
                val title = resContext.getString(R.string.lunacycle_notif_daily_title)
                val body = customLabel.takeIf { it.isNotBlank() }
                    ?: resContext.getString(R.string.lunacycle_notif_daily_body)
                title to body
            }
        }
    }

    private fun localizedContext(languageTag: String?): Context {
        if (languageTag.isNullOrBlank()) return context
        val config = Configuration(context.resources.configuration)
        config.setLocale(Locale.forLanguageTag(languageTag))
        return context.createConfigurationContext(config)
    }

    companion object {
        const val CHANNEL_ID_PERIOD = "lunacycle_period_reminders"
        const val CHANNEL_ID_FERTILITY = "lunacycle_fertility_reminders"
        const val CHANNEL_ID_DAILY = "lunacycle_daily_reminders"
    }
}
