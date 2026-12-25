package com.lostf1sh.pixelplayeross.data.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import com.google.common.collect.ImmutableList
import com.lostf1sh.pixelplayeross.MainActivity
import com.lostf1sh.pixelplayeross.R

/**
 * The playback notification.
 *
 * Since Android 11 the lock screen and the shade draw media notifications themselves, from the
 * MediaSession: the card's shape, type and the large play button belong to System UI and a custom
 * layout is not what appears there. What the app decides is the metadata (title, artist, artwork),
 * which commands are offered, and the playback state behind the progress bar.
 *
 * So this builds the notification that feeds that card, with the actions in the order his design
 * shows them: heart, previous, next, shuffle, with System UI's own play button in the middle. A
 * play/pause action is deliberately not included; adding one put a second, smaller play button in
 * the row under System UI's primary one, and the system control is the single play surface now.
 */
@OptIn(UnstableApi::class)
class LocalOnlyMediaNotificationProvider(
    private val context: Context,
    private val onFavoriteToggle: () -> Unit = {},
    private val onShuffleToggle: () -> Unit = {},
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

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val previous = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.rounded_skip_previous_24),
            context.getString(R.string.notification_action_previous),
            Player.COMMAND_SEEK_TO_PREVIOUS
        )
        val favorite = actionFactory.createCustomAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.rounded_favorite_24),
            context.getString(R.string.notification_action_favorite),
            MusicNotificationProvider.CUSTOM_COMMAND_LIKE,
            Bundle.EMPTY
        )
        val shuffle = actionFactory.createCustomAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.rounded_shuffle_24),
            context.getString(R.string.notification_action_shuffle),
            MusicNotificationProvider.CUSTOM_COMMAND_TOGGLE_SHUFFLE,
            Bundle.EMPTY
        )
        val next = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.rounded_skip_next_24),
            context.getString(R.string.notification_action_next),
            Player.COMMAND_SEEK_TO_NEXT
        )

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
            .setOngoing(player.isPlaying || player.playWhenReady)
            .addAction(favorite)
            .addAction(previous)
            .addAction(next)
            .addAction(shuffle)
            .setStyle(
                MediaStyleNotificationHelper.MediaStyle(mediaSession)
                    .setShowActionsInCompactView(0, 1)
            )
            .setDeleteIntent(actionFactory.createNotificationDismissalIntent(mediaSession))

        return MediaNotification(NOTIFICATION_ID, builder.build())
    }

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        extras: Bundle,
    ): Boolean {
        when (action) {
            MusicNotificationProvider.CUSTOM_COMMAND_LIKE -> {
                onFavoriteToggle()
                return true
            }
            MusicNotificationProvider.CUSTOM_COMMAND_TOGGLE_SHUFFLE -> {
                onShuffleToggle()
                return true
            }
        }
        return delegate.handleCustomCommand(session, action, extras)
    }

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
        delegate.getNotificationChannelInfo()

    private companion object {
        const val NOTIFICATION_ID = 1001
    }
}
