package com.lostf1sh.pixelplayeross.presentation.components.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lostf1sh.pixelplayeross.data.model.Song

/**
 * The player card, built to the design he sent: one rounded card with a glowing cyan-to-magenta
 * edge over a deep blue field, the note emblem on the left, a small play badge and a thin rule at
 * the top right, the title and artist stacked right-aligned, a progress bar with a round thumb and
 * the elapsed and total times at its ends, and five evenly spaced controls with the play in a
 * glowing circle in the middle.
 *
 * The title and artist come from the parsed values, never the raw file name.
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
    val title = song?.displayTitle.orEmpty().ifBlank { "—" }
    val artist = song?.displayArtist.orEmpty()
    val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    val edge = Brush.horizontalGradient(
        listOf(Color(0xFF35D6FF), Color(0xFF7B5BFF), Color(0xFFFF4FD8))
    )
    val interior = Brush.linearGradient(
        listOf(Color(0xFF0B1746), Color(0xFF1B1055), Color(0xFF2A0F4A))
    )
    val cardShape = RoundedCornerShape(22.dp)

    // The crop he sent is 1140x687, so the card keeps that ratio at any width.
    Box(modifier = modifier.fillMaxWidth().aspectRatio(1140f / 687f)) {
        // The glow: a slightly larger copy of the card behind it, in the same gradient, softened.
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(6.dp)
                .clip(RoundedCornerShape(25.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0x7335D6FF),
                            Color(0x737B5BFF),
                            Color(0x73FF4FD8)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(3.dp)
                .clip(RoundedCornerShape(23.dp))
                .background(edge)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(6.dp)
                .clip(cardShape)
                .background(interior)
        ) {
            // Faint wave and bar texture inside the glass, as in the design.
            Canvas(modifier = Modifier.matchParentSize()) {
                val wave = Path().apply {
                    moveTo(0f, size.height * 0.34f)
                    cubicTo(
                        size.width * 0.25f, size.height * 0.24f,
                        size.width * 0.45f, size.height * 0.44f,
                        size.width * 0.72f, size.height * 0.32f
                    )
                    cubicTo(
                        size.width * 0.85f, size.height * 0.26f,
                        size.width * 0.93f, size.height * 0.34f,
                        size.width, size.height * 0.30f
                    )
                }
                drawPath(wave, Color(0xFF6F5BFF).copy(alpha = 0.35f), style = Stroke(width = 3f))
                val bars = 42
                for (i in 0 until bars) {
                    val x = size.width * (0.30f + 0.62f * i / bars)
                    val h = size.height * (0.05f + 0.09f * ((i * 37) % 11) / 11f)
                    drawLine(
                        color = Color(0xFF7E6BFF).copy(alpha = 0.18f),
                        start = Offset(x, size.height * 0.30f - h),
                        end = Offset(x, size.height * 0.30f + h),
                        strokeWidth = 2f
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Kept inside the card's own top band so the emblem cannot run into the
                        // progress row or the elapsed time below it.
                        NeonNoteEmblem(
                            modifier = Modifier
                                .fillMaxHeight(0.82f)
                                .aspectRatio(84f / 88f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (artist.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = artist,
                                    color = Color(0xFFD9D3FF).copy(alpha = 0.8f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(17.dp)
                                .background(Color.White.copy(alpha = 0.4f))
                        )
                        Spacer(Modifier.width(6.dp))
                        PlayBadge(onClick = onPlayPause)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTime(positionMs),
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(16.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val trackHeight = 5.dp.toPx()
                            val y = size.height / 2f - trackHeight / 2f
                            val radius = trackHeight / 2f
                            drawRoundRect(
                                color = Color(0xFF2C2350),
                                topLeft = Offset(0f, y),
                                size = Size(size.width, trackHeight),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
                            )
                            val filled = size.width * fraction
                            drawRoundRect(
                                brush = edge,
                                topLeft = Offset(0f, y),
                                size = Size(filled.coerceAtLeast(trackHeight), trackHeight),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 6.5.dp.toPx(),
                                center = Offset(filled.coerceIn(0f, size.width), size.height / 2f)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatTime(durationMs),
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 11.sp
                    )
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().weight(1.1f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ControlIcon(
                        onClick = onFavoriteToggle,
                        content = {
                            Icon(
                                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                    ControlIcon(
                        onClick = onPrevious,
                        content = {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    )
                    PlayCircle(isPlaying = isPlaying, onClick = onPlayPause, brush = edge)
                    ControlIcon(
                        onClick = onNext,
                        content = {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    )
                    ControlIcon(
                        onClick = onShuffleToggle,
                        content = {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = null,
                                tint = if (isShuffleEnabled) Color(0xFF66E0FF) else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlIcon(onClick: () -> Unit, content: @Composable () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(34.dp)) { content() }
}

@Composable
private fun PlayCircle(isPlaying: Boolean, onClick: () -> Unit, brush: Brush) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(brush)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0xFF120A2E)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(17.dp)) {
                if (isPlaying) {
                    val barW = size.width * 0.26f
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(size.width * 0.18f, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(size.width * 0.56f, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                    )
                } else {
                    val path = Path().apply {
                        moveTo(size.width * 0.22f, 0f)
                        lineTo(size.width * 0.88f, size.height / 2f)
                        lineTo(size.width * 0.22f, size.height)
                        close()
                    }
                    drawPath(path, Color.White)
                }
            }
        }
    }
}

@Composable
private fun PlayBadge(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 22.dp, height = 20.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(listOf(Color(0xFF35D6FF), Color(0xFFFF4FD8)))
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF120A2E)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(10.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.2f, 0f)
                    lineTo(size.width * 0.9f, size.height / 2f)
                    lineTo(size.width * 0.2f, size.height)
                    close()
                }
                drawPath(path, Color.White)
            }
        }
    }
}

/** The glass note emblem: two note heads, stems and a beam, drawn rather than an image. */
@Composable
private fun NeonNoteEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val noteBrush = Brush.linearGradient(
            listOf(Color(0xFF8FE9FF), Color(0xFFB79BFF), Color(0xFFFF8BE8))
        )
        val headR = h * 0.16f
        val leftHead = Offset(w * 0.22f, h * 0.80f)
        val rightHead = Offset(w * 0.56f, h * 0.68f)

        drawCircle(Color(0xFF7FD8FF).copy(alpha = 0.25f), radius = headR * 2.1f, center = leftHead)
        drawCircle(noteBrush, radius = headR, center = leftHead)
        drawCircle(noteBrush, radius = headR, center = rightHead)

        val stemW = w * 0.045f
        drawRoundRect(
            brush = noteBrush,
            topLeft = Offset(leftHead.x + headR - stemW, h * 0.16f),
            size = Size(stemW, leftHead.y - h * 0.16f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(stemW / 2f, stemW / 2f)
        )
        drawRoundRect(
            brush = noteBrush,
            topLeft = Offset(rightHead.x + headR - stemW, h * 0.10f),
            size = Size(stemW, rightHead.y - h * 0.10f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(stemW / 2f, stemW / 2f)
        )
        // The beam joining the two stems.
        val beam = Path().apply {
            moveTo(leftHead.x + headR - stemW, h * 0.16f)
            lineTo(rightHead.x + headR, h * 0.10f)
            lineTo(rightHead.x + headR, h * 0.24f)
            lineTo(leftHead.x + headR - stemW, h * 0.30f)
            close()
        }
        drawPath(beam, noteBrush)
        drawPath(beam, Color.White.copy(alpha = 0.25f), style = Stroke(width = 2f, cap = StrokeCap.Round))
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d".format(minutes, seconds)
}
