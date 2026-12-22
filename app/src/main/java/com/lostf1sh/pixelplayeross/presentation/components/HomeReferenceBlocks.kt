package com.lostf1sh.pixelplayeross.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lostf1sh.pixelplayeross.R
import com.lostf1sh.pixelplayeross.ui.theme.BemoFilterChip
import com.lostf1sh.pixelplayeross.ui.theme.BemoGlowCard
import com.lostf1sh.pixelplayeross.ui.theme.BemoPalette
import com.lostf1sh.pixelplayeross.ui.theme.BemoPillButton
import com.lostf1sh.pixelplayeross.ui.theme.BemoShapes
import com.lostf1sh.pixelplayeross.ui.theme.BemoType
import com.lostf1sh.pixelplayeross.ui.theme.RoundedSans
import com.lostf1sh.pixelplayeross.ui.theme.bemoNeonRimBrush

/** The Home filter chips, in the order the reference shows them. */
enum class HomeFilter(@StringRes val labelRes: Int) {
    ALL(R.string.home_filter_all),
    PLAYLISTS(R.string.home_filter_playlists),
    ALBUMS(R.string.home_filter_albums),
    ARTISTS(R.string.home_filter_artists),
    FAVORITES(R.string.home_filter_favorites)
}

/** Brand logo mark with neon gradient ring and greeting line at the top of Home. */
@Composable
fun HomeGreetingRow(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(BemoPalette.CardElevated)
                .border(1.5.dp, bemoNeonRimBrush(alpha = 0.85f), CircleShape)
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.bemo_mark),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RoundedSans,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = BemoPalette.NeonCyan
            )
            Text(
                text = stringResource(R.string.home_reference_greeting),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = RoundedSans,
                    fontWeight = FontWeight.SemiBold
                ),
                color = BemoPalette.TextPrimary
            )
        }
    }
}

/** Modern pill filter row with neon-tinted active chip. */
@Composable
fun HomeFilterChipRow(
    selected: HomeFilter,
    onSelect: (HomeFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(HomeFilter.entries.toList()) { filter ->
            BemoFilterChip(
                label = stringResource(filter.labelRes),
                selected = filter == selected,
                onClick = { onSelect(filter) }
            )
        }
    }
}

/**
 * The Discover card: seamless glowing neon 3D music artwork, bold title, supporting line,
 * vibrant gradient Browse CTA, and frosted glass Create / Import actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDiscoverCard(
    onBrowseMusic: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onImportTracks: () -> Unit,
    modifier: Modifier = Modifier
) {
    BemoGlowCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = BemoShapes.Card,
        containerColor = Color(0xFF0E0D1B),
        glowColor = BemoPalette.NeonMagenta,
        secondaryGlowColor = BemoPalette.NeonCyan
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(R.drawable.bemo_discover_artwork),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2.15f)
                        .clip(BemoShapes.Artwork)
                )
                // Soft edge fade into the obsidian card body for a seamless modern look.
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Transparent,
                                    0.58f to Color.Transparent,
                                    1.0f to Color(0xFF0E0D1B)
                                )
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.home_discover_title),
                    style = BemoType.cardTitle(),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(R.string.home_discover_body),
                    style = BemoType.supporting(),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(18.dp))

                BemoPillButton(
                    label = stringResource(R.string.home_discover_browse_music),
                    onClick = onBrowseMusic,
                    icon = Icons.Rounded.Add,
                    gradient = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 2
                ) {
                    BemoPillButton(
                        label = stringResource(R.string.home_discover_create_playlist),
                        onClick = onCreatePlaylist,
                        icon = Icons.Rounded.FormatListBulleted
                    )
                    BemoPillButton(
                        label = stringResource(R.string.home_discover_import_tracks),
                        onClick = onImportTracks,
                        icon = Icons.Rounded.Download
                    )
                }
            }
        }
    }
}
