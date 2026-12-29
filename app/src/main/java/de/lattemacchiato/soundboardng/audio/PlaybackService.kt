package de.lattemacchiato.soundboardng.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import de.lattemacchiato.soundboardng.MainActivity
import de.lattemacchiato.soundboardng.R
import de.lattemacchiato.soundboardng.SoundboardApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the process alive while playback is active or may resume automatically,
 * and displays the required foreground notification.
 *
 * Player ownership remains with the Application-owned [SoundboardEngine].
 * The service observes playback activity without binding and stops itself
 * when no foreground service is required.
 *
 * Removing the application task explicitly stops all playback.
 */
class PlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engine by lazy { (application as SoundboardApp).engine }

    private var monitoringStarted = false
    private var latestStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        latestStartId = startId

        // First fulfill Android's foreground-service requirement.
        val activity = engine.playbackActivity.value

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(activity),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            },
        )

        // Only start monitoring after foreground promotion.
        if (!monitoringStarted) {
            monitoringStarted = true

            scope.launch {
                engine.playbackActivity.collect { activity ->
                    if (!activity.requiresPlaybackService) {
                        stopServiceIfInactive()
                    } else {
                        notificationManager.notify(
                            NOTIFICATION_ID,
                            buildNotification(activity),
                        )
                    }
                }
            }
        }

        if (intent?.action == ACTION_STOP_ALL) {
            stopPlaybackAndService()
        } else {
            stopServiceIfInactive()
        }

        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        engine.stopAllImmediately()
        // Android may allocate a start ID for task removal without
        // delivering it through onStartCommand. Explicit task removal
        // therefore stops the service independently of the start ID.
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    private fun stopPlaybackAndService() {
        engine.stopAllImmediately()
        stopServiceIfInactive()
    }

    private fun stopServiceIfInactive() {
        if (engine.playbackActivity.value.requiresPlaybackService) return

        // Do not stop a service with a newer pending start request.
        if (stopSelfResult(latestStartId)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private val notificationManager: NotificationManager
        get() = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

    private fun createChannel() {
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.playback_channel_name),
                // LOW: this is an ambient status readout, not something to buzz about.
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.playback_channel_description)
                setShowBadge(false)
            }
        notificationManager.createNotificationChannel(channel)
    }

    private fun buildNotification(activity: PlaybackActivityState): Notification {
        val openApp =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val stopAll =
            PendingIntent.getService(
                this,
                1,
                Intent(this, PlaybackService::class.java).setAction(ACTION_STOP_ALL),
                PendingIntent.FLAG_IMMUTABLE,
            )

        return NotificationCompat
            .Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_playing)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(notificationText(activity))
            .setContentIntent(openApp)
            .addAction(0, getString(R.string.stop_all), stopAll)
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    private fun notificationText(activity: PlaybackActivityState): String =
        when {
            activity.playingCount > 0 ->
                resources.getQuantityString(
                    R.plurals.sounds_playing,
                    activity.playingCount,
                    activity.playingCount,
                )
            activity.loadingCount > 0 ->
                getString(R.string.playback_notification_loading)
            activity.pendingResumeCount > 0 ->
                getString(R.string.playback_notification_pending_resume)
            else ->
                getString(R.string.playback_notification_inactive)
        }

    companion object {
        private const val CHANNEL_ID = "playback"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP_ALL = "dev.co508.soundboard.STOP_ALL"

        /**
         * Ensures the service is running when playback is requested.
         *
         * Safe to call repeatedly. The service stops itself when the engine
         * no longer requires foreground execution.
         */
        fun start(context: Context) {
            context.startForegroundService(Intent(context, PlaybackService::class.java))
        }
    }
}
