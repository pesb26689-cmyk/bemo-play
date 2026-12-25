package com.lostf1sh.pixelplayeross.presentation.components.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lostf1sh.pixelplayeross.R
import com.lostf1sh.pixelplayeross.data.model.Song

/**
 * The player card, built to the picture he sent.
 *
 * The card is a rendered plate - the glass note, the ribbons, the cyan and magenta rims - with the
 * live title, artist, seek row and five controls drawn on top of it. Everything is placed in
 * fractions of the card's own width, so the same design holds on any screen: nothing is squeezed
 * and nothing is clipped at the edges.
 *
 * The plate keeps the note on the left and the text on the right in both languages, exactly like
 * his picture, so the content is laid out left-to-right regardless of the app's language.
 */
@Composable
fun NeonPlayerCard(
    song: Song?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    isFavorite: Boolean,
    isShuffleEnabled: Boolean,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onShuffleToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = song?.displayTitle.orEmpty().ifBlank { "\u2014" }
    val artist = song?.displayArtist.orEmpty()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1140f / 644f)
    ) {
        val cardWidth = maxWidth
        val cardHeight = maxHeight
        val shape = RoundedCornerShape(cardWidth * 0.036f)

        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(Color(0xFF06061C))
        )
        Image(
            painter = painterResource(R.drawable.bemo_card_plate),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().clip(shape)
        )

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            // Title and artist, right-aligned over the dark right half of the plate.
            Column(
                modifier = Modifier
                    .offset(x = cardWidth * 0.335f, y = cardHeight * 0.215f)
                    .width(cardWidth * 0.610f)
                    .height(cardHeight * 0.290f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = (cardWidth.value * 0.058f).sp,
                    lineHeight = (cardWidth.value * 0.068f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
                if (artist.isNotBlank()) {
                    Spacer(Modifier.height(cardHeight * 0.012f))
                    Text(
                        text = artist,
                        color = Color(0xFFC9C2EE),
                        fontSize = (cardWidth.value * 0.036f).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // The badge and its rule, as in his picture.
            Row(
                modifier = Modifier
                    .offset(x = cardWidth * 0.815f, y = cardHeight * 0.030f)
                    .width(cardWidth * 0.145f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .width(cardWidth * 0.004f)
                        .height(cardHeight * 0.120f)
                        .background(Color.White.copy(alpha = 0.35f))
                )
                Spacer(Modifier.width(cardWidth * 0.022f))
                Box(
                    modifier = Modifier
                        .size(cardWidth * 0.062f)
                        .clip(RoundedCornerShape(cardWidth * 0.020f))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF3FD8FF), Color(0xFF7B5BFF), Color(0xFFFF4FD8))
                            )
                        )
                        .clickable(onClick = onPlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(cardWidth * 0.010f)
                            .clip(RoundedCornerShape(cardWidth * 0.014f))
                            .background(Color(0xFF0B0728)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(cardWidth * 0.012f)) {
                            val path = Path().apply {
                                moveTo(size.width * 0.22f, 0f)
                                lineTo(size.width * 0.92f, size.height / 2f)
                                lineTo(size.width * 0.22f, size.height)
                                close()
                            }
                            drawPath(path, Color.White)
                        }
                    }
                }
            }

            // Seek row: elapsed, the bar with its thumb, total.
            Row(
                modifier = Modifier
                    .offset(x = cardWidth * 0.048f, y = cardHeight * 0.578f)
                    .width(cardWidth * 0.904f)
                    .height(cardHeight * 0.115f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatTime(positionMs),
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = (cardWidth.value * 0.034f).sp,
                    maxLines = 1
                )
                Spacer(Modifier.width(cardWidth * 0.022f))
                NeonSeekBar(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    onSeek = onSeek,
                    trackHeight = cardWidth * 0.013f,
                    thumbRadius = cardWidth * 0.019f,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(cardWidth * 0.022f))
                Text(
                    text = formatTime(durationMs),
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = (cardWidth.value * 0.034f).sp,
                    maxLines = 1
                )
            }

            // The five controls, the play in its glowing ring.
            Row(
                modifier = Modifier
                    .offset(x = cardWidth * 0.082f, y = cardHeight * 0.695f)
                    .width(cardWidth * 0.836f)
                    .height(cardHeight * 0.215f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CardControl(
                    onClick = onFavoriteToggle,
                    size = cardWidth * 0.085f,
                    description = "Favorite"
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(cardWidth * 0.062f)
                    )
                }
                CardControl(
                    onClick = onPrevious,
                    size = cardWidth * 0.085f,
                    description = "Previous"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(cardWidth * 0.070f)
                    )
                }
                PlayRing(
                    isPlaying = isPlaying,
                    onClick = onPlayPause,
                    diameter = cardWidth * 0.150f
                )
                CardControl(
                    onClick = onNext,
                    size = cardWidth * 0.085f,
                    description = "Next"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(cardWidth * 0.070f)
                    )
                }
                CardControl(
                    onClick = onShuffleToggle,
                    size = cardWidth * 0.085f,
                    description = "Shuffle"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = null,
                        tint = if (isShuffleEnabled) Color(0xFF63E3FF) else Color.White,
                        modifier = Modifier.size(cardWidth * 0.062f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CardControl(
    onClick: () -> Unit,
    size: Dp,
    description: String,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { content() }
}

/** The play button: a lit ring, a dark centre, and the white glyph. */
@Composable
private fun PlayRing(isPlaying: Boolean, onClick: () -> Unit, diameter: Dp) {
    Box(
        modifier = Modifier
            .size(diameter)
            .clickable(onClick = onClick)
            .semantics { contentDescription = if (isPlaying) "Pause" else "Play" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            // outer bloom
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xAA38D8FF), Color(0x558B5BFF), Color(0x00FF4FD8)),
                    center = center,
                    radius = r * 1.25f
                ),
                radius = r * 1.25f,
                center = center
            )
            // the lit ring itself
            drawCircle(
                brush = Brush.linearGradient(
                    listOf(Color(0xFF45E0FF), Color(0xFF7B5BFF), Color(0xFFFF4FD8)),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                radius = r * 0.86f,
                center = center
            )
            // dark glass centre
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF151038), Color(0xFF0A0722)),
                    center = center,
                    radius = r * 0.70f
                ),
                radius = r * 0.70f,
                center = center
            )
            val glyph = r * 0.62f
            if (isPlaying) {
                val barW = glyph * 0.34f
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(center.x - glyph * 0.44f, center.y - glyph * 0.62f),
                    size = Size(barW, glyph * 1.24f),
                    cornerRadius = CornerRadius(barW * 0.35f, barW * 0.35f)
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(center.x + glyph * 0.10f, center.y - glyph * 0.62f),
                    size = Size(barW, glyph * 1.24f),
                    cornerRadius = CornerRadius(barW * 0.35f, barW * 0.35f)
                )
            } else {
                val path = Path().apply {
                    moveTo(center.x - glyph * 0.42f, center.y - glyph * 0.62f)
                    lineTo(center.x + glyph * 0.62f, center.y)
                    lineTo(center.x - glyph * 0.42f, center.y + glyph * 0.62f)
                    close()
                }
                drawPath(path, Color.White)
            }
        }
    }
}

/** The seek bar: a dark track, a lit fill, a round thumb, and it can be dragged. */
@Composable
private fun NeonSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    trackHeight: Dp,
    thumbRadius: Dp,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }
    val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val shown = if (dragging) dragFraction else fraction

    fun seekTo(x: Float, width: Float) {
        if (width <= 0f || durationMs <= 0) return
        val f = (x / width).coerceIn(0f, 1f)
        dragFraction = f
        onSeek((f * durationMs).toLong())
    }

    Canvas(
        modifier = modifier
            .height(thumbRadius * 2.6f)
            .pointerInput(durationMs) {
                detectTapGestures { offset -> seekTo(offset.x, size.width.toFloat()) }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        seekTo(offset.x, size.width.toFloat())
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false }
                ) { change, _ ->
                    seekTo(change.position.x, size.width.toFloat())
                }
            }
    ) {
        val track = trackHeight.toPx()
        val radius = track / 2f
        val y = size.height / 2f - radius
        drawRoundRect(
            color = Color(0xFF2B2154),
            topLeft = Offset(0f, y),
            size = Size(size.width, track),
            cornerRadius = CornerRadius(radius, radius)
        )
        val filled = (size.width * shown).coerceAtLeast(track)
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(Color(0xFF3FD8FF), Color(0xFF7B5BFF), Color(0xFFFF4FD8))
            ),
            topLeft = Offset(0f, y),
            size = Size(filled, track),
            cornerRadius = CornerRadius(radius, radius)
        )
        val thumb = thumbRadius.toPx()
        val cx = (size.width * shown).coerceIn(thumb, size.width - thumb)
        drawCircle(color = Color(0x5538D8FF), radius = thumb * 1.9f, center = Offset(cx, size.height / 2f))
        drawCircle(color = Color.White, radius = thumb, center = Offset(cx, size.height / 2f))
        drawCircle(
            color = Color(0x22000000),
            radius = thumb,
            center = Offset(cx, size.height / 2f),
            style = Stroke(width = thumb * 0.18f)
        )
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
