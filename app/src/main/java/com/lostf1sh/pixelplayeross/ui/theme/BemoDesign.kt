package com.lostf1sh.pixelplayeross.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
 * A cohesive obsidian-glass & neon-spectrum identity anchored directly to the Bemo Play logo:
 * electric cyan, royal indigo, vivid violet, and neon magenta over deep midnight obsidian
 * surfaces with luminous hairline borders and atmospheric radial glows.
 */
object BemoPalette {
    // Obsidian velvet canvas
    val BackgroundTop = Color(0xFF131029)
    val Background = Color(0xFF07070F)
    val BackgroundBottom = Color(0xFF040408)

    // Translucent glass surfaces
    val Card = Color(0xFF111120)
    val CardElevated = Color(0xFF191830)
    val CardGlass = Color(0xDC121224)
    val CardBorder = Color(0x22FFFFFF)
    val CardBorderStrong = Color(0x478F6BFF)

    // Bemo Play logo neon spectrum
    val NeonCyan = Color(0xFF00C2FF)
    val NeonIndigo = Color(0xFF5E52FF)
    val NeonViolet = Color(0xFF9353FF)
    val NeonMagenta = Color(0xFFEC48D1)

    // Primary accents
    val Glow = NeonViolet
    val Accent = Color(0xFF7F5BFF)
    val AccentSoft = Color(0xFFC4B5FD)

    // Typography hierarchy
    val TextPrimary = Color(0xFFF6F5FC)
    val TextSecondary = Color(0xFFA4A0C2)
    val TextTertiary = Color(0xFF6E6A8F)

    // Outlines and active pills
    val Outline = Color(0xFF2E2A4A)
    val SelectedChipFill = Color(0xFFF2EEFF)
    val SelectedChipText = Color(0xFF0E0922)

    // Daily Mix luminous silk banner
    val BannerPink = Color(0xFFF5B8EC)
    val BannerLavender = Color(0xFFC2B7FF)
    val BannerBlue = Color(0xFFA6E3FF)
    val BannerText = Color(0xFF140D2B)
}

object BemoShapes {
    val Card: Shape = RoundedCornerShape(28.dp)
    val Banner: Shape = RoundedCornerShape(26.dp)
    val Artwork: Shape = RoundedCornerShape(22.dp)
    val Pill: Shape = RoundedCornerShape(percent = 50)
    val SmallCard: Shape = RoundedCornerShape(20.dp)
    val NavBar: Shape = RoundedCornerShape(32.dp)
}

object BemoType {
    @Composable
    fun cardTitle(): TextStyle = MaterialTheme.typography.headlineSmall.copy(
        fontFamily = RoundedSans,
        fontWeight = FontWeight.Bold,
        color = BemoPalette.TextPrimary,
        letterSpacing = (-0.01).em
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
        fontWeight = FontWeight.ExtraBold,
        color = BemoPalette.BannerText,
        letterSpacing = 0.06.em
    )

    @Composable
    fun pillLabel(): TextStyle = MaterialTheme.typography.labelLarge.copy(
        fontFamily = RoundedSans,
        fontWeight = FontWeight.SemiBold
    )
}

/** Vertical obsidian canvas gradient. */
@Composable
fun bemoBackgroundBrush(): Brush = remember {
    Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to BemoPalette.BackgroundTop,
            0.38f to BemoPalette.Background,
            1.0f to BemoPalette.BackgroundBottom
        )
    )
}

/** Full-spectrum Bemo Play brand gradient matching the 3D logo. */
fun bemoBrandBrush(): Brush = Brush.linearGradient(
    colors = listOf(
        BemoPalette.NeonCyan,
        BemoPalette.NeonIndigo,
        BemoPalette.NeonViolet,
        BemoPalette.NeonMagenta
    )
)

/** Vibrant horizontal CTA gradient for primary pill actions and Shuffle buttons. */
fun bemoAccentButtonBrush(): Brush = Brush.horizontalGradient(
    colors = listOf(
        BemoPalette.NeonIndigo,
        BemoPalette.NeonViolet,
        BemoPalette.NeonMagenta
    )
)

/** Subtle luminous hairline border for modern obsidian glass cards. */
fun bemoGlassBorderBrush(alphaScale: Float = 1f): Brush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.18f * alphaScale),
        BemoPalette.NeonViolet.copy(alpha = 0.24f * alphaScale),
        BemoPalette.NeonCyan.copy(alpha = 0.16f * alphaScale),
        Color.White.copy(alpha = 0.05f * alphaScale)
    )
)

/** Subtle glowing neon rim for active pills, avatars, and highlighted containers. */
fun bemoNeonRimBrush(alpha: Float = 0.7f): Brush = Brush.linearGradient(
    colors = listOf(
        BemoPalette.NeonCyan.copy(alpha = alpha),
        BemoPalette.NeonViolet.copy(alpha = alpha),
        BemoPalette.NeonMagenta.copy(alpha = alpha)
    )
)

/** The app background: deep obsidian with subtle atmospheric cyan & violet radial sheen. */
@Composable
fun BemoBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .background(bemoBackgroundBrush())
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BemoPalette.NeonViolet.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.08f),
                        radius = size.width * 0.9f
                    ),
                    radius = size.width * 0.9f,
                    center = Offset(size.width * 0.88f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BemoPalette.NeonCyan.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.08f, size.height * 0.34f),
                        radius = size.width * 0.75f
                    ),
                    radius = size.width * 0.75f,
                    center = Offset(size.width * 0.08f, size.height * 0.34f)
                )
            }
    ) {
        content()
    }
}

/**
 * Elevated glass card with dual ambient neon glow (violet + cyan) and a crisp translucent rim.
 */
@Composable
fun BemoGlowCard(
    modifier: Modifier = Modifier,
    shape: Shape = BemoShapes.Card,
    containerColor: Color = BemoPalette.Card,
    glowColor: Color = BemoPalette.Glow,
    secondaryGlowColor: Color = BemoPalette.NeonCyan,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(1.dp, bemoGlassBorderBrush(alphaScale = 1.2f), shape)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.32f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.92f, size.height * 0.35f),
                            radius = size.width * 0.72f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                secondaryGlowColor.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.08f, size.height * 0.85f),
                            radius = size.width * 0.62f
                        )
                    )
                }
        )
        content()
    }
}

/** Clean frosted obsidian container card with a luminous hairline border. */
@Composable
fun BemoGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = BemoShapes.Card,
    containerColor: Color = BemoPalette.Card,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(1.dp, bemoGlassBorderBrush(alphaScale = 0.95f), shape)
    ) {
        content()
    }
}

/** Modern pill filter chip with neon-tinted active highlight and frosted inactive rim. */
@Composable
fun BemoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundBrush = remember(selected) {
        if (selected) {
            Brush.horizontalGradient(
                colors = listOf(
                    BemoPalette.NeonIndigo,
                    BemoPalette.NeonViolet
                )
            )
        } else {
            Brush.horizontalGradient(
                colors = listOf(
                    BemoPalette.CardElevated.copy(alpha = 0.78f),
                    BemoPalette.Card.copy(alpha = 0.88f)
                )
            )
        }
    }
    val textColor = if (selected) Color.White else BemoPalette.TextSecondary
    val borderColor = if (selected) BemoPalette.NeonCyan.copy(alpha = 0.45f) else BemoPalette.CardBorder
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(BemoShapes.Pill)
            .background(backgroundBrush)
            .border(1.dp, borderColor, BemoShapes.Pill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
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

/**
 * Modern rounded pill button supporting outlined glass, solid pearl, and vibrant neon gradient.
 */
@Composable
fun BemoPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    gradient: Boolean = false,
    iconSize: Int = 18
) {
    val containerModifier = when {
        gradient -> Modifier
            .background(bemoAccentButtonBrush(), BemoShapes.Pill)
            .border(1.dp, Color.White.copy(alpha = 0.22f), BemoShapes.Pill)
        filled -> Modifier.background(BemoPalette.SelectedChipFill, BemoShapes.Pill)
        else -> Modifier
            .background(BemoPalette.CardElevated.copy(alpha = 0.7f), BemoShapes.Pill)
            .border(1.dp, bemoGlassBorderBrush(alphaScale = 1.0f), BemoShapes.Pill)
    }
    val contentColor = when {
        gradient -> Color.White
        filled -> BemoPalette.SelectedChipText
        else -> BemoPalette.TextPrimary
    }
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .clip(BemoShapes.Pill)
            .then(containerModifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 11.dp),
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

/** Circular glass icon button matching the modern Bemo Play chrome. */
@Composable
fun BemoPlainIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showSurface: Boolean = true,
    tint: Color = BemoPalette.TextPrimary
) {
    val interactionSource = remember { MutableInteractionSource() }
    val surfaceMod = if (showSurface) {
        Modifier
            .background(BemoPalette.CardElevated.copy(alpha = 0.62f), CircleShape)
            .border(1.dp, BemoPalette.CardBorder, CircleShape)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .then(surfaceMod)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** Subtle horizontal hairline divider that fades softly at both edges. */
@Composable
fun BemoDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        BemoPalette.CardBorder,
                        Color.Transparent
                    )
                )
            )
    )
}
