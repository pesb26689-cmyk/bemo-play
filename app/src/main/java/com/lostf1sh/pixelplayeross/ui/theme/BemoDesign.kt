package com.lostf1sh.pixelplayeross.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

/**
 * Bemo Play design tokens.
 *
 * One place for the look the product is built from: the near-black background and its gradient,
 * the card surface tone, the faint purple glow behind cards, the pink-lavender-blue banner
 * gradient, the large corner radii, the fully rounded pills and the type hierarchy.
 * Screens read these instead of hard-coding colors and shapes of their own.
 */
object BemoPalette {
    val BackgroundTop = Color(0xFF151021)
    val Background = Color(0xFF0B0912)
    val BackgroundBottom = Color(0xFF07060B)

    val Card = Color(0xFF16121F)
    val CardElevated = Color(0xFF1D1829)
    val CardBorder = Color(0xFF2B2439)
    val AvatarFill = Color(0xFF4A4656)

    val Glow = Color(0xFF7C3AED)
    val Accent = Color(0xFF8B5CF6)
    val AccentSoft = Color(0xFFB9A2FF)

    val TextPrimary = Color(0xFFF4F1FA)
    val TextSecondary = Color(0xFF9A93AB)
    val TextTertiary = Color(0xFF6E677F)

    val Outline = Color(0xFF3B3450)
    val SelectedChipFill = Color(0xFFEDE6FF)
    val SelectedChipText = Color(0xFF1B1230)

    val BannerPink = Color(0xFFF6C7D8)
    val BannerLavender = Color(0xFFCFC7F4)
    val BannerBlue = Color(0xFFC2DAF7)
    val BannerText = Color(0xFF1C1230)

    val NeonMagenta = Color(0xFFFF57D2)
    val NeonViolet = Color(0xFF9B6BFF)
    val NeonCyan = Color(0xFF57D8FF)
}

object BemoShapes {
    val Card: Shape = RoundedCornerShape(28.dp)
    val Banner: Shape = RoundedCornerShape(26.dp)
    val Artwork: Shape = RoundedCornerShape(24.dp)
    val Pill: Shape = RoundedCornerShape(percent = 50)
    val SmallCard: Shape = RoundedCornerShape(20.dp)
}

object BemoType {
    @Composable
    fun cardTitle(): TextStyle = MaterialTheme.typography.headlineSmall.copy(
        fontFamily = RoundedSans,
        fontWeight = FontWeight.SemiBold,
        color = BemoPalette.TextPrimary,
        letterSpacing = 0.em
    )

    @Composable
    fun supporting(): TextStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = RoundedSans,
        fontWeight = FontWeight.Normal,
        color = BemoPalette.TextSecondary
    )

    @Composable
    fun bannerLabel(): TextStyle = MaterialTheme.typography.titleMedium.copy(
        fontFamily = RoundedSans,
        fontWeight = FontWeight.Bold,
        color = BemoPalette.BannerText,
        letterSpacing = 0.06.em
    )

    @Composable
    fun pillLabel(): TextStyle = MaterialTheme.typography.labelLarge.copy(
        fontFamily = RoundedSans,
        fontWeight = FontWeight.Medium
    )
}

@Composable
fun bemoBackgroundBrush(): Brush = Brush.verticalGradient(
    colorStops = arrayOf(
        0.0f to BemoPalette.BackgroundTop,
        0.45f to BemoPalette.Background,
        1.0f to BemoPalette.BackgroundBottom
    )
)

/** The app background: near-black with a subtle vertical gradient. */
@Composable
fun BemoBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.background(bemoBackgroundBrush())) { content() }
}

/**
 * A card surface with the faint purple glow that sits behind cards in the reference.
 * The glow is drawn behind the card and clipped to the same shape, so it reads as light
 * spilling from the edge rather than a rectangle behind it.
 */
@Composable
fun BemoGlowCard(
    modifier: Modifier = Modifier,
    shape: Shape = BemoShapes.Card,
    containerColor: Color = BemoPalette.Card,
    glowColor: Color = BemoPalette.Glow,
    glowAlignment: Alignment = Alignment.CenterEnd,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.clip(shape).background(containerColor)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = 0.62f),
                            glowColor.copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        center = androidx.compose.ui.geometry.Offset(2400f, 180f),
                        radius = 1300f
                    )
                )
        )
        content()
    }
}

/** Outlined pill chip; the selected one fills with the light tone from the reference. */
@Composable
fun BemoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = if (selected) BemoPalette.SelectedChipFill else Color.Transparent
    val textColor = if (selected) BemoPalette.SelectedChipText else BemoPalette.TextSecondary
    val borderColor = if (selected) Color.Transparent else BemoPalette.Outline
    Box(
        modifier = modifier
            .clip(BemoShapes.Pill)
            .background(container)
            .border(1.dp, borderColor, BemoShapes.Pill)
            .clickable(
                interactionSource = MutableInteractionSource(),
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = BemoType.pillLabel(),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Rounded pill button with an optional leading icon, matching the reference's buttons. */
@Composable
fun BemoPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    iconSize: Int = 16
) {
    val container = if (filled) BemoPalette.SelectedChipFill else Color.Transparent
    val contentColor = if (filled) BemoPalette.SelectedChipText else BemoPalette.TextPrimary
    val borderColor = if (filled) Color.Transparent else BemoPalette.Outline
    Row(
        modifier = modifier
            .clip(BemoShapes.Pill)
            .background(container)
            .border(1.dp, borderColor, BemoShapes.Pill)
            .clickable(
                interactionSource = MutableInteractionSource(),
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(iconSize.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = BemoType.pillLabel(),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A circular icon button with no fill, as the reference's top bar uses. */
@Composable
fun BemoPlainIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .clickable(
                interactionSource = MutableInteractionSource(),
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = BemoPalette.TextPrimary,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** Horizontal hairline divider used inside cards. */
@Composable
fun BemoDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(1.dp)
            .background(BemoPalette.CardBorder)
    )
}
