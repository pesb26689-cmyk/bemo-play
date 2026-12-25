package com.lostf1sh.pixelplayeross.data.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.lostf1sh.pixelplayeross.MainActivity
import com.lostf1sh.pixelplayeross.R
import com.lostf1sh.pixelplayeross.ui.glancewidget.PlayerActions

/**
 * Posts his card as the media notification: one custom RemoteViews notification carrying the card
 * itself, with the real MediaSession left untouched for playback, position and resumption.
 *
 * This is the experiment main asked for. It is deliberately NOT a MediaStyle notification, because
 * on modern Android a MediaStyle notification is exactly what makes System UI draw its own card and
 * ignore a custom layout. Whether the trade is worth it - no system media card, no quick settings
 * player - is what the emulator run has to answer.
 */
@OptIn(UnstableApi::class)
class BemoCardNotificationProvider(
    private val context: Context,
) : MediaNotification.Provider {

    // The posted card, kept so the progress bar can be moved while playback runs: a custom
    // notification is not redrawn by the system the way a MediaStyle one is.
    private var lastViews: RemoteViews? = null
    private var lastNotification: android.app.Notification? = null
    private var lastDuration: Long = 0L
    private var lastIsPlaying: Boolean = false

    fun tickProgress(positionMs: Long, durationMs: Long) {
        val views = lastViews ?: return
        val notification = lastNotification ?: return
        val duration = if (durationMs > 0) durationMs else lastDuration
        if (duration <= 0) return
        val clamped = positionMs.coerceIn(0L, duration)
        // The elapsed time is a Chronometer, which the system ticks itself, so only the bar and
        // the chronometer's anchor are pushed here. Setting the text directly stopped its ticking.
        views.setChronometer(
            R.id.bemo_card_elapsed,
            SystemClock.elapsedRealtime() - clamped,
            null,
            lastIsPlaying
        )
        views.setProgressBar(R.id.bemo_card_progress, 1000, ((clamped * 1000) / duration).toInt(), false)
        context.getSystemService(android.app.NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, notification)
    }

    override fun createNotification(
        mediaSession: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        callback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        val player = mediaSession.player
        val metadata = player.mediaMetadata
        val title = metadata.title?.toString()?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.notification_channel_music_name)
        val artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() }.orEmpty()

        val duration = player.duration.takeIf { it > 0 } ?: 0L
        val position = player.currentPosition.coerceAtLeast(0L)
        val progress = if (duration > 0) ((position * 1000) / duration).toInt() else 0

        val views = RemoteViews(context.packageName, R.layout.notification_bemo_card)
        views.setTextViewText(R.id.bemo_card_title, title)
        views.setTextViewText(R.id.bemo_card_artist, artist)
        views.setChronometer(
            R.id.bemo_card_elapsed,
            SystemClock.elapsedRealtime() - position,
            null,
            player.isPlaying
        )
        views.setTextViewText(R.id.bemo_card_total, formatTime(duration))
        views.setProgressBar(R.id.bemo_card_progress, 1000, progress, false)
        views.setImageViewResource(
            R.id.bemo_card_play,
            if (player.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24
        )

        views.setOnClickPendingIntent(R.id.bemo_card_play, cardIntent(PlayerActions.PLAY_PAUSE, 10))
        views.setOnClickPendingIntent(R.id.bemo_card_previous, cardIntent(PlayerActions.PREVIOUS, 11))
        views.setOnClickPendingIntent(R.id.bemo_card_next, cardIntent(PlayerActions.NEXT, 12))
        views.setOnClickPendingIntent(R.id.bemo_card_favorite, cardIntent(PlayerActions.FAVORITE, 13))
        views.setOnClickPendingIntent(R.id.bemo_card_shuffle, cardIntent(PlayerActions.SHUFFLE, 14))

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = android.app.Notification.Builder(
            context,
            context.getString(R.string.notification_channel_music_id)
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openApp)
            .setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            // The card is dark; without this the system draws it on a white notification surface,
            // which is the pale frame around the picture.
            .setColorized(true)
            .setColor(0xFF0A0A28.toInt())
            .setOngoing(player.isPlaying || player.playWhenReady)
            .setCustomContentView(views)
            .setCustomBigContentView(views)
            // No DecoratedCustomViewStyle: the system header it adds is the frame he called an edge.
            // The card carries its own picture, title and controls.
            .setDeleteIntent(actionFactory.createNotificationDismissalIntent(mediaSession))

        val notification = builder.build()
        lastViews = views
        lastNotification = notification
        lastDuration = duration
        lastIsPlaying = player.isPlaying
        return MediaNotification(NOTIFICATION_ID, notification)
    }

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        extras: android.os.Bundle,
    ): Boolean = false

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
        MediaNotification.Provider.NotificationChannelInfo(
            context.getString(R.string.notification_channel_music_id),
            context.getString(R.string.notification_channel_music_name),
        )

    private fun cardIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            context,
            requestCode,
            Intent(context, MusicService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun formatTime(ms: Long): String {
        if (ms <= 0) return "00:00"
        val totalSeconds = ms / 1000
        return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    }

    companion object {
        private const val NOTIFICATION_ID = 1001

        /** Set to false to go back to the plain MediaStyle notification in one line. */
        const val ENABLED = true
    }
}
