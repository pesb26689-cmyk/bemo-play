package com.lostf1sh.pixelplayeross.data.service

import android.app.Notification
import android.os.Build
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.lostf1sh.pixelplayeross.MainActivity
import com.lostf1sh.pixelplayeross.R
import com.lostf1sh.pixelplayeross.ui.glancewidget.PlayerActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.Executor

/**
 * The playback notification, drawn as his card.
 *
 * The card is a RemoteViews layout, so every control in it is a real view with a real click
 * intent into the playback service: heart, previous, play/pause, next and shuffle all act on the
 * one MediaSession, and the title, artist, artwork and position come from that same session.
 *
 * The trade this makes, deliberately: a notification with a custom layout is not a MediaStyle
 * notification, so Android will not draw its own media card around it, and the quick settings
 * media player does not appear. What the app gets in exchange is the card from his picture.
 */
@OptIn(UnstableApi::class)
class BemoCardNotificationProvider(
    private val context: Context,
    private val isFavorite: (String?) -> Boolean,
    private val isShuffleEnabled: () -> Boolean,
) : MediaNotification.Provider {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainExecutor: Executor = Executor { command -> scope.launch { command.run() } }
    private val bitmapLoader by lazy { CoilBitmapLoader(context, scope) }

    private var lastViews: RemoteViews? = null
    private var lastNotification: Notification? = null
    private var lastSession: MediaSession? = null
    private var lastDuration: Long = 0L
    private var lastIsPlaying: Boolean = false
    private var artworkKey: String? = null
    private var artworkBitmap: Bitmap? = null

    /** Moves the progress bar; the clock itself is a Chronometer, which the system ticks. */
    fun tickProgress(positionMs: Long, durationMs: Long) {
        val views = lastViews ?: return
        val notification = lastNotification ?: return
        val duration = if (durationMs > 0) durationMs else lastDuration
        if (duration <= 0) return
        val clamped = positionMs.coerceIn(0L, duration)
        views.setChronometer(
            R.id.bemo_card_elapsed,
            SystemClock.elapsedRealtime() - clamped,
            null,
            lastIsPlaying
        )
        views.setProgressBar(R.id.bemo_card_progress, 1000, ((clamped * 1000) / duration).toInt(), false)
        post(notification)
    }

    /** Re-reads the session: used when favourite or shuffle changes outside a playback event. */
    fun refresh() {
        val session = lastSession ?: return
        val views = lastViews ?: return
        val notification = lastNotification ?: return
        val player = session.player
        applyState(views, player)
        post(notification)
    }

    override fun createNotification(
        mediaSession: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        callback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        lastSession = mediaSession
        val player = mediaSession.player
        val metadata = player.mediaMetadata
        val duration = player.duration.takeIf { it > 0 } ?: 0L
        val position = player.currentPosition.coerceAtLeast(0L)

        val views = RemoteViews(context.packageName, R.layout.notification_bemo_card)
        views.setTextViewText(
            R.id.bemo_card_title,
            metadata.title?.toString()?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.notification_channel_music_name)
        )
        views.setTextViewText(R.id.bemo_card_artist, metadata.artist?.toString().orEmpty())
        views.setTextViewText(R.id.bemo_card_total, formatTime(duration))
        views.setChronometer(
            R.id.bemo_card_elapsed,
            SystemClock.elapsedRealtime() - position,
            null,
            player.isPlaying
        )
        views.setProgressBar(
            R.id.bemo_card_progress,
            1000,
            if (duration > 0) ((position * 1000) / duration).toInt() else 0,
            false
        )
        applyState(views, player)
        applyArtwork(views, metadata)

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

        val builder = Notification.Builder(
            context,
            context.getString(R.string.notification_channel_music_id)
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openApp)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            // The card is dark; without this the system draws it on a pale notification surface,
            // which is the frame that made the earlier card look boxed in.
            .setColorized(true)
            .setColor(0xFF0A0A28.toInt())
            .setOngoing(player.isPlaying || player.playWhenReady)
            .setCustomContentView(views)
            .setCustomBigContentView(views)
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

    private fun applyState(views: RemoteViews, player: Player) {
        val playing = player.isPlaying
        lastIsPlaying = playing
        views.setImageViewResource(
            R.id.bemo_card_play,
            if (playing) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            views.setContentDescription(
                R.id.bemo_card_play,
                context.getString(
                    if (playing) R.string.notification_action_pause else R.string.notification_action_play
                )
            )
        }
        val favorite = isFavorite(player.currentMediaItem?.mediaId)
        views.setImageViewResource(
            R.id.bemo_card_favorite,
            if (favorite) R.drawable.rounded_favorite_filled_24 else R.drawable.rounded_favorite_24
        )
        views.setInt(
            R.id.bemo_card_favorite,
            "setColorFilter",
            if (favorite) FAVORITE_ON else FAVORITE_OFF
        )
        val shuffle = isShuffleEnabled()
        views.setInt(
            R.id.bemo_card_shuffle,
            "setColorFilter",
            if (shuffle) SHUFFLE_ON else SHUFFLE_OFF
        )
    }

    private fun applyArtwork(views: RemoteViews, metadata: MediaMetadata) {
        val uri = metadata.artworkUri
        val data = metadata.artworkData
        val key = uri?.toString() ?: data?.let { "bytes:${it.size}:${it.hashCode()}" }
        val cached = artworkBitmap
        if (key != null && key == artworkKey && cached != null) {
            views.setImageViewBitmap(R.id.bemo_card_art, roundCorners(cached))
            return
        }
        views.setImageViewResource(R.id.bemo_card_art, R.drawable.bemo_card_art)
        if (key == null) return
        val future = if (data != null) bitmapLoader.decodeBitmap(data) else bitmapLoader.loadBitmap(uri!!)
        future.addListener(
            {
                try {
                    val bitmap = future.get()
                    artworkKey = key
                    artworkBitmap = bitmap
                    lastViews?.setImageViewBitmap(R.id.bemo_card_art, roundCorners(bitmap))
                    lastNotification?.let { post(it) }
                } catch (e: Exception) {
                    // The card keeps the Bemo artwork; a missing cover is not an error.
                }
            },
            mainExecutor
        )
    }

    private fun roundCorners(source: Bitmap): Bitmap {
        val size = minOf(source.width, source.height)
        val output = Bitmap.createBitmap(ARTWORK_PX, ARTWORK_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val radius = ARTWORK_PX * 0.18f
        val path = Path().apply { addRoundRect(RectF(0f, 0f, ARTWORK_PX.toFloat(), ARTWORK_PX.toFloat()), radius, radius, Path.Direction.CW) }
        canvas.clipPath(path)
        val src = RectF(
            ((source.width - size) / 2f),
            ((source.height - size) / 2f),
            ((source.width + size) / 2f),
            ((source.height + size) / 2f)
        )
        canvas.drawBitmap(
            source,
            src,
            RectF(0f, 0f, ARTWORK_PX.toFloat(), ARTWORK_PX.toFloat()),
            Paint(Paint.FILTER_BITMAP_FLAG)
        )
        return output
    }

    private fun post(notification: Notification) {
        context.getSystemService(android.app.NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, notification)
    }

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
        private const val ARTWORK_PX = 256
        private const val FAVORITE_ON = 0xFFFF5CD8.toInt()
        private const val FAVORITE_OFF = 0xFFFFFFFF.toInt()
        private const val SHUFFLE_ON = 0xFF63E3FF.toInt()
        private const val SHUFFLE_OFF = 0xFFFFFFFF.toInt()
    }
}
