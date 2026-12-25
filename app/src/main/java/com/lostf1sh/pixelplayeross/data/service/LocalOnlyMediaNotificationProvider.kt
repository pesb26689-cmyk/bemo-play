package com.lostf1sh.pixelplayeross.data.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import com.google.common.collect.ImmutableList
import com.lostf1sh.pixelplayeross.MainActivity
import com.lostf1sh.pixelplayeross.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.Executor

/**
 * The playback notification: a real MediaStyle media notification built from the playback session.
 *
 * Android draws this card itself - on Android 13 and later it is the system media card, with the
 * large artwork, the title, the artist and the live progress bar, and it feeds the lock screen, the
 * quick settings media player and Bluetooth. What the app decides, and pushes as close to his
 * reference as the platform allows, is the artwork, the accent colour, and the five actions in the
 * order his picture shows them: favourite, previous, play/pause, next, shuffle. Favourite and
 * shuffle sit in the two slots the system card draws beside the transport controls.
 */
@OptIn(UnstableApi::class)
class LocalOnlyMediaNotificationProvider(
    private val context: Context,
    private val onFavoriteToggle: () -> Unit = {},
    private val onShuffleToggle: () -> Unit = {},
) : MediaNotification.Provider {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainExecutor: Executor = Executor { command -> scope.launch { command.run() } }
    private val bitmapLoader by lazy { CoilBitmapLoader(context, scope) }

    private var lastBuilder: NotificationCompat.Builder? = null
    private var artworkKey: String? = null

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

        val favorite = actionFactory.createCustomAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.rounded_favorite_24),
            context.getString(R.string.notification_action_favorite),
            MusicNotificationProvider.CUSTOM_COMMAND_LIKE,
            Bundle.EMPTY
        )
        val previous = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.rounded_skip_previous_24),
            context.getString(R.string.notification_action_previous),
            Player.COMMAND_SEEK_TO_PREVIOUS
        )
        // The play/pause action carries its semantic action, so System UI uses it as the one
        // primary control on Android 13 and later instead of adding a second play button.
        val playPause = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(
                context,
                if (player.isPlaying) R.drawable.rounded_pause_filled_24
                else R.drawable.rounded_play_arrow_filled_24
            ),
            context.getString(
                if (player.isPlaying) R.string.notification_action_pause
                else R.string.notification_action_play
            ),
            Player.COMMAND_PLAY_PAUSE
        )
        val next = actionFactory.createMediaAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.rounded_skip_next_24),
            context.getString(R.string.notification_action_next),
            Player.COMMAND_SEEK_TO_NEXT
        )
        val shuffle = actionFactory.createCustomAction(
            mediaSession,
            IconCompat.createWithResource(context, R.drawable.rounded_shuffle_24),
            context.getString(R.string.notification_action_shuffle),
            MusicNotificationProvider.CUSTOM_COMMAND_TOGGLE_SHUFFLE,
            Bundle.EMPTY
        )

        val builder = NotificationCompat.Builder(
            context,
            context.getString(R.string.notification_channel_music_id)
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .apply { if (artist != null) setContentText(artist) }
            .setContentIntent(openApp)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setSilent(true)
            // Bemo's neon accent, so the system card and its small icon carry the app's colour.
            .setColor(BEMO_ACCENT)
            .setColorized(false)
            .setOngoing(player.isPlaying || player.playWhenReady)
            .addAction(favorite)
            .addAction(previous)
            .addAction(playPause)
            .addAction(next)
            .addAction(shuffle)
            .setStyle(
                MediaStyleNotificationHelper.MediaStyle(mediaSession)
                    // Compact view: previous, play/pause, next.
                    .setShowActionsInCompactView(1, 2, 3)
            )
            .setDeleteIntent(actionFactory.createNotificationDismissalIntent(mediaSession))

        applyArtwork(builder, mediaSession, metadata)
        lastBuilder = builder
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
        return false
    }

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
        MediaNotification.Provider.NotificationChannelInfo(
            context.getString(R.string.notification_channel_music_id),
            context.getString(R.string.notification_channel_music_name),
        )

    /**
     * The large artwork. Android 13 and later take it from the session itself; older versions read
     * the notification's large icon, so it is loaded here and the notification is refreshed once
     * the bitmap arrives.
     */
    private fun applyArtwork(
        builder: NotificationCompat.Builder,
        mediaSession: MediaSession,
        metadata: androidx.media3.common.MediaMetadata,
    ) {
        val uri = metadata.artworkUri
        val data = metadata.artworkData
        val key = uri?.toString() ?: data?.let { "bytes:${it.size}:${it.hashCode()}" }
        if (key == null) {
            builder.setLargeIcon(bemoFallbackArtwork())
            return
        }
        val future = if (data != null) bitmapLoader.decodeBitmap(data) else bitmapLoader.loadBitmap(uri!!)
        future.addListener(
            {
                try {
                    builder.setLargeIcon(future.get())
                    artworkKey = key
                    context.getSystemService(android.app.NotificationManager::class.java)
                        ?.notify(NOTIFICATION_ID, builder.build())
                } catch (e: Exception) {
                    builder.setLargeIcon(bemoFallbackArtwork())
                }
            },
            mainExecutor
        )
    }

    private fun bemoFallbackArtwork(): Bitmap? = runCatching {
        ContextCompat.getDrawable(context, R.drawable.bemo_card_art)?.toBitmap()
    }.getOrNull()

    private companion object {
        const val NOTIFICATION_ID = 1001
        const val BEMO_ACCENT = 0xFF7B5BFF.toInt()
    }
}
