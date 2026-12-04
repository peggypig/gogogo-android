package cn.peggypig.gogogo.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import cn.peggypig.gogogo.MainActivity
import cn.peggypig.gogogo.R
import cn.peggypig.gogogo.core.EngineState
import cn.peggypig.gogogo.core.EngineStatus

object NotificationFactory {
    const val CHANNEL_STATUS = "engine_status"
    const val CHANNEL_ERRORS = "engine_errors"
    const val NOTIFICATION_STATUS = 1001
    const val NOTIFICATION_ERROR = 1002

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val status = NotificationChannel(
            CHANNEL_STATUS,
            context.getString(R.string.notification_channel_status),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_status_description)
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        val errors = NotificationChannel(
            CHANNEL_ERRORS,
            context.getString(R.string.notification_channel_errors),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notification_channel_errors_description)
        }
        manager.createNotificationChannels(listOf(status, errors))
    }

    fun runningNotification(
        context: Context,
        status: EngineStatus,
        forwardCount: Int,
        exposeCount: Int,
    ): Notification {
        val contentIntent = contentIntent(context)
        val stopIntent = PendingIntent.getForegroundService(
            context,
            REQUEST_STOP,
            Intent(context, EngineService::class.java).setAction(EngineService.ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_gogogo)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(statusText(context, status, forwardCount, exposeCount))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(statusText(context, status, forwardCount, exposeCount))
            )
            .setContentIntent(contentIntent)
            .addAction(0, context.getString(R.string.notification_action_stop), stopIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun errorNotification(context: Context, status: EngineStatus): Notification {
        return NotificationCompat.Builder(context, CHANNEL_ERRORS)
            .setSmallIcon(R.drawable.ic_stat_gogogo)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(context.getString(R.string.notification_error_title))
            .setContentText(status.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(status.message))
            .setContentIntent(contentIntent(context))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
    }

    private fun statusText(
        context: Context,
        status: EngineStatus,
        forwardCount: Int,
        exposeCount: Int,
    ): String {
        return when (status.state) {
            EngineState.STARTING -> status.message.ifBlank {
                context.getString(R.string.notification_state_starting)
            }

            EngineState.LISTENING -> status.message.ifBlank {
                context.getString(R.string.notification_state_listening)
            }

            EngineState.CONNECTED -> context.getString(
                R.string.notification_state_connected,
                forwardCount,
                exposeCount,
            )

            EngineState.RECONNECTING -> status.message.ifBlank {
                context.getString(R.string.notification_state_reconnecting)
            }

            EngineState.STOPPING -> context.getString(R.string.notification_state_stopping)
            EngineState.ERROR -> status.message.ifBlank {
                context.getString(R.string.notification_state_error)
            }

            EngineState.STOPPED -> context.getString(R.string.notification_state_stopped)
        }
    }

    private fun contentIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_CONTENT,
        Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private const val REQUEST_CONTENT = 1
    private const val REQUEST_STOP = 2
}
