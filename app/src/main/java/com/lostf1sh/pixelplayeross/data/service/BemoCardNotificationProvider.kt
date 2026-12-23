package com.lostf1sh.pixelplayeross.data.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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
        views.setTextViewText(R.id.bemo_card_elapsed, formatTime(position))
        views.setTextViewText(R.id.bemo_card_total, formatTime(duration))
        views.setProgressBar(R.id.bemo_card_progress, 1000, progress, false)
        views.setImageViewResource(
            R.id.bemo_card_play,
            if (player.isPlaying) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24
        )

        views.setOnClickPendingIntent(R.id.bemo_card_play, cardIntent(BemoCardActions.PLAY_PAUSE, 10))
        views.setOnClickPendingIntent(R.id.bemo_card_previous, cardIntent(BemoCardActions.PREVIOUS, 11))
        views.setOnClickPendingIntent(R.id.bemo_card_next, cardIntent(BemoCardActions.NEXT, 12))
        views.setOnClickPendingIntent(R.id.bemo_card_favorite, cardIntent(BemoCardActions.FAVORITE, 13))
        views.setOnClickPendingIntent(R.id.bemo_card_shuffle, cardIntent(BemoCardActions.SHUFFLE, 14))
        views.setOnClickPendingIntent(R.id.bemo_card_badge, cardIntent(BemoCardActions.PLAY_PAUSE, 10))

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
            .setOngoing(player.isPlaying || player.playWhenReady)
            .setCustomContentView(views)
            .setCustomBigContentView(views)
            .setStyle(android.app.Notification.DecoratedCustomViewStyle())
            .setDeleteIntent(actionFactory.createNotificationDismissalIntent(mediaSession))

        return MediaNotification(NOTIFICATION_ID, builder.build())
    }

    override fun handleCustomCommand(
        session: MediaSession,
        action: String,
        extras: android.os.Bundle,
    ): Boolean = false

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
        MediaNotification.Provider.NotificationChannelInfo(
            context.getString(R.string.notification_channel_music_id),
            R.string.notification_channel_music_name,
            android.app.NotificationManager.IMPORTANCE_LOW,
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

object BemoCardActions {
    const val PLAY_PAUSE = "com.lostf1sh.pixelplayeross.card.PLAY_PAUSE"
    const val PREVIOUS = "com.lostf1sh.pixelplayeross.card.PREVIOUS"
    const val NEXT = "com.lostf1sh.pixelplayeross.card.NEXT"
    const val FAVORITE = "com.lostf1sh.pixelplayeross.card.FAVORITE"
    const val SHUFFLE = "com.lostf1sh.pixelplayeross.card.SHUFFLE"
}
