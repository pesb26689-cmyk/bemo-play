package com.lostf1sh.pixelplayeross.data.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaButtonReceiver
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import com.google.common.collect.ImmutableList
import com.lostf1sh.pixelplayeross.MainActivity
import com.lostf1sh.pixelplayeross.R

/**
 * The playback notification, built here rather than delegated.
 *
 * Media3's stock layout puts a second, oversized play button beside the title on top of the action
 * row, which reads as a broken control cluster on a lock screen. This builds one flat row of three
 * equally sized transport controls, keeps the title and artist on their own lines, and shows no
 * artwork placeholder when there is nothing real to show.
 */
@OptIn(UnstableApi::class)
class LocalOnlyMediaNotificationProvider(
    private val context: Context,
    private val delegate: DefaultMediaNotificationProvider =
        DefaultMediaNotificationProvider.Builder(context)
            .setChannelId(context.getString(R.string.notification_channel_music_id))
            .setChannelName(R.string.notification_channel_music_name)
            .build(),
) : MediaNotification.Provider {

    private var smallIconResId: Int = R.drawable.ic_notification

    fun setSmallIcon(iconResId: Int) {
        smallIconResId = iconResId
        delegate.setSmallIcon(iconResId)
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
        val artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() }
        val isPlaying = player.isPlaying || player.playWhenReady

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Three controls, one size each: previous, play/pause, next. The compact view shows the
        // same three, so the collapsed and expanded forms match.
        val previous = NotificationCompat.Action(
            R.drawable.rounded_skip_previous_24,
            context.getString(R.string.notification_action_previous),
            MediaButtonReceiver.buildMediaButtonPendingIntent(
                context,
                android.support.v4.media.session.PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
            )
        )
        val playPause = NotificationCompat.Action(
            if (isPlaying) R.drawable.rounded_pause_24 else R.drawable.rounded_play_arrow_24,
            context.getString(
                if (isPlaying) R.string.notification_action_pause else R.string.notification_action_play
            ),
            MediaButtonReceiver.buildMediaButtonPendingIntent(
                context,
                android.support.v4.media.session.PlaybackStateCompat.ACTION_PLAY_PAUSE
            )
        )
        val next = NotificationCompat.Action(
            R.drawable.rounded_skip_next_24,
            context.getString(R.string.notification_action_next),
            MediaButtonReceiver.buildMediaButtonPendingIntent(
                context,
                android.support.v4.media.session.PlaybackStateCompat.ACTION_SKIP_TO_NEXT
            )
        )

        val probe = android.widget.RemoteViews(context.packageName, R.layout.notification_custom_probe)

        val builder = NotificationCompat.Builder(
            context,
            context.getString(R.string.notification_channel_music_id)
        )
            .setSmallIcon(smallIconResId)
            .setContentTitle(title)
            .apply { if (artist != null) setContentText(artist) }
            .setContentIntent(openApp)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setSilent(true)
            .setOngoing(isPlaying)
            .addAction(previous)
            .addAction(playPause)
            .addAction(next)
            .setStyle(
                MediaStyleNotificationHelper.MediaStyle(mediaSession)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .setCustomContentView(probe)
            .setCustomBigContentView(probe)

        if (player.availableCommands.contains(Player.COMMAND_STOP)) {
            builder.setDeleteIntent(
                MediaButtonReceiver.buildMediaButtonPendingIntent(
                    context,
                    android.support.v4.media.session.PlaybackStateCompat.ACTION_STOP
                )
            )
        }

        return MediaNotification(NOTIFICATION_ID, builder.build())
    }

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        extras: Bundle,
    ): Boolean = delegate.handleCustomCommand(session, action, extras)

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
        delegate.getNotificationChannelInfo()

    private companion object {
        const val NOTIFICATION_ID = 1001
    }
}
