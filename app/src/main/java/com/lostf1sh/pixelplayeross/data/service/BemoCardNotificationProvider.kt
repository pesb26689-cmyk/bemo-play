package com.lostf1sh.pixelplayeross.data.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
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

/**
 * His card: the playback notification drawn by the app, in the shape of his reference.
 *
 * The card carries the track's own artwork in its neon frame, the title and artist beside it, the
 * elapsed and total times around the progress bar, and his five controls in his order - favourite,
 * previous, play/pause, next, shuffle. Every control is a real view with a real action into the
 * existing playback service; nothing here is a picture of a button.
 *
 * Two rules this file exists to keep:
 *  - The times are read from the playback session on every update. The card never advances its own
 *    clock; that is what made the old card show 08:40 against a total of 01:42.
 *  - There is one session. The card only draws it and sends it commands.
 */
@OptIn(UnstableApi::class)
class BemoCardNotificationProvider(
    private val context: Context,
    private val isFavorite: (String?) -> Boolean = { false },
    private val isShuffleEnabled: () -> Boolean = { false },
) : MediaNotification.Provider {

    private val notificationManager =
        context.getSystemService(NotificationManager::class.java)

    private val artworkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // The posted views and notification, kept so state changes repaint the card in place: a custom
    // notification is not redrawn by the system the way a MediaStyle one is.
    private var fullViews: RemoteViews? = null
    private var compactViews: RemoteViews? = null
    private var lastNotification: android.app.Notification? = null

    private var artworkKey: String? = null
    private var artworkBitmap: Bitmap? = null

    private val bitmapLoader by lazy { CoilBitmapLoader(context, artworkScope) }

    /** Repaints the card from the session. Called every second and on every playback state change. */
    fun refresh(player: Player) {
        val full = fullViews ?: return
        val compact = compactViews
        val notification = lastNotification ?: return

        val metadata = player.mediaMetadata
        val title = metadata.title?.toString()?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.notification_channel_music_name)
        val artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() }.orEmpty()

        // Both numbers come from the session, every time. The card never counts by itself.
        val position = player.currentPosition.coerceAtLeast(0L)
        val duration = player.duration
        val hasDuration = duration > 0
        val elapsed = formatTime(position)
        val total = if (hasDuration) formatTime(duration) else context.getString(R.string.bemo_card_unknown_time)
        val progress = if (hasDuration) ((position * 1000) / duration).toInt().coerceIn(0, 1000) else 0

        val playing = player.isPlaying || player.playWhenReady
        val playIcon = if (playing) R.drawable.rounded_pause_filled_24 else R.drawable.rounded_play_arrow_filled_24
        val favourite = isFavorite(player.currentMediaItem?.mediaId)
        val favouriteIcon = if (favourite) R.drawable.round_favorite_24 else R.drawable.round_favorite_border_24
        val favouriteTint = if (favourite) ACCENT_PINK else COLOR_WHITE
        val shuffleOn = isShuffleEnabled()
        val shuffleTint = if (shuffleOn) ACCENT_CYAN else COLOR_WHITE

        // Each layout only receives the ids it actually has: a RemoteViews action aimed at a view
        // that is not in the layout fails when the card is applied.
        val views = listOfNotNull(full, compact)
        for (v in views) {
            v.setTextViewText(R.id.bemo_card_title, title)
            v.setTextViewText(R.id.bemo_card_artist, artist)
            v.setImageViewResource(R.id.bemo_card_play, playIcon)
            applyArtwork(v, metadata)
        }

        full.setImageViewResource(R.id.bemo_card_favorite, favouriteIcon)
        full.setInt(R.id.bemo_card_favorite, "setColorFilter", favouriteTint)
        full.setInt(R.id.bemo_card_shuffle, "setColorFilter", shuffleTint)
        full.setTextViewText(R.id.bemo_card_elapsed, elapsed)
        full.setTextViewText(R.id.bemo_card_total, total)
        full.setProgressBar(R.id.bemo_card_progress, 1000, progress, false)

        runCatching { notificationManager?.notify(NOTIFICATION_ID, notification) }
    }

    override fun createNotification(
        mediaSession: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        callback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        val player = mediaSession.player
        val full = RemoteViews(context.packageName, R.layout.notification_bemo_card)
        val compact = RemoteViews(context.packageName, R.layout.notification_bemo_card_compact)

        for (views in listOf(full, compact)) {
            views.setOnClickPendingIntent(R.id.bemo_card_play, cardIntent(PlayerActions.PLAY_PAUSE, 10))
            views.setOnClickPendingIntent(R.id.bemo_card_art, openAppIntent())
        }
        full.setOnClickPendingIntent(R.id.bemo_card_favorite, cardIntent(PlayerActions.FAVORITE, 13))
        full.setOnClickPendingIntent(R.id.bemo_card_previous, cardIntent(PlayerActions.PREVIOUS, 11))
        full.setOnClickPendingIntent(R.id.bemo_card_next, cardIntent(PlayerActions.NEXT, 12))
        full.setOnClickPendingIntent(R.id.bemo_card_shuffle, cardIntent(PlayerActions.SHUFFLE, 14))
        full.setOnClickPendingIntent(R.id.bemo_card_badge, cardIntent(PlayerActions.PLAY_PAUSE, 10))

        val builder = android.app.Notification.Builder(
            context,
            context.getString(R.string.notification_channel_music_id)
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(openAppIntent())
            .setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(player.isPlaying || player.playWhenReady)
            .setCustomContentView(compact)
            .setCustomBigContentView(full)
            .setStyle(android.app.Notification.DecoratedCustomViewStyle())
            .setDeleteIntent(actionFactory.createNotificationDismissalIntent(mediaSession))

        val notification = builder.build()
        fullViews = full
        compactViews = compact
        lastNotification = notification
        artworkKey = null
        refresh(player)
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

    /**
     * The track's own artwork, rounded into its frame. When a file carries none, Bemo's own
     * artwork stands in. Loaded once per track and kept, because the card repaints every second.
     */
    private fun applyArtwork(
        views: RemoteViews,
        metadata: androidx.media3.common.MediaMetadata,
    ) {
        val data = metadata.artworkData
        val uri = metadata.artworkUri
        val key = data?.let { "bytes:${it.size}:${it.hashCode()}" } ?: uri?.toString()

        if (key != null && key == artworkKey && artworkBitmap != null) {
            views.setImageViewBitmap(R.id.bemo_card_art, artworkBitmap)
            return
        }

        if (key == null || key == artworkKey) {
            // Nothing new to load: keep whatever is on screen, or the Bemo artwork when a file
            // carries no cover at all.
            val current = artworkBitmap ?: fallbackArtwork()
            views.setImageViewBitmap(R.id.bemo_card_art, current)
            return
        }

        views.setImageViewBitmap(R.id.bemo_card_art, artworkBitmap ?: fallbackArtwork())
        artworkKey = key
        val future = if (data != null) bitmapLoader.decodeBitmap(data) else bitmapLoader.loadBitmap(uri!!)
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { bitmap ->
                        artworkBitmap = rounded(bitmap)
                        fullViews?.setImageViewBitmap(R.id.bemo_card_art, artworkBitmap)
                        compactViews?.setImageViewBitmap(R.id.bemo_card_art, artworkBitmap)
                        lastNotification?.let {
                            runCatching { notificationManager?.notify(NOTIFICATION_ID, it) }
                        }
                    }
                    .onFailure { artworkKey = null }
            },
            { command -> command.run() },
        )
    }

    /**
     * A file with no cover gets a plain music glyph, drawn from the app's own icon set. No branded
     * picture stands in: the card is the app's UI, not a painting of one.
     */
    private fun fallbackArtwork(): Bitmap? = runCatching {
        val size = (context.resources.displayMetrics.density * 96).toInt().coerceAtLeast(96)
        val drawable = ContextCompat.getDrawable(context, R.drawable.rounded_music_note_24)
            ?: return@runCatching null
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.setTint(0xFFB9B2E8.toInt())
        drawable.draw(canvas)
        bitmap
    }.getOrNull()

    private fun rounded(source: Bitmap): Bitmap {
        val size = minOf(source.width, source.height)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val radius = size * 0.16f
        canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)
        return output
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun cardIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            context,
            requestCode,
            Intent(context, MusicService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun formatTime(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L)) / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
        else "%02d:%02d".format(minutes, seconds)
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val COLOR_WHITE = 0xFFFFFFFF.toInt()
        private const val ACCENT_PINK = 0xFFFF4FD8.toInt()
        private const val ACCENT_CYAN = 0xFF35D6FF.toInt()

        /** Set to false to fall back to the plain MediaStyle notification in one line. */
        const val ENABLED = true
    }
}
