package com.lostf1sh.pixelplayeross.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lostf1sh.pixelplayeross.R
import com.lostf1sh.pixelplayeross.ui.theme.BemoGlowCard
import com.lostf1sh.pixelplayeross.ui.theme.BemoPalette
import com.lostf1sh.pixelplayeross.ui.theme.BemoPillButton
import com.lostf1sh.pixelplayeross.ui.theme.BemoFilterChip
import com.lostf1sh.pixelplayeross.ui.theme.BemoShapes
import com.lostf1sh.pixelplayeross.ui.theme.BemoType
import com.lostf1sh.pixelplayeross.ui.theme.RoundedSans

/** The Home filter chips, in the order the reference shows them. */
enum class HomeFilter(@StringRes val labelRes: Int) {
    ALL(R.string.home_filter_all),
    PLAYLISTS(R.string.home_filter_playlists),
    ALBUMS(R.string.home_filter_albums),
    ARTISTS(R.string.home_filter_artists),
    FAVORITES(R.string.home_filter_favorites)
}

/** Avatar and greeting line at the top of Home. */
@Composable
fun HomeGreetingRow(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(BemoPalette.CardElevated)
                .border(1.dp, BemoPalette.CardBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = BemoPalette.TextSecondary,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = stringResource(R.string.home_reference_greeting),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = RoundedSans,
                fontWeight = FontWeight.Medium
            ),
            color = BemoPalette.TextPrimary
        )
    }
}

/** Outlined filter pills; the selected one is filled with the light tone. */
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
 * The Discover card: artwork tile, title, supporting line and the browse / create / import actions.
 * At large font scales the two lower pills stack so their labels are never clipped.
 */
@Composable
fun HomeDiscoverCard(
    onBrowseMusic: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onImportTracks: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fontScale = LocalDensity.current.fontScale
    val stackActions = fontScale >= 1.3f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(BemoShapes.Card)
            .background(BemoPalette.Card)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.bemo_discover_artwork),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2.2f)
                    .clip(BemoShapes.Artwork)
            )

            Spacer(modifier = Modifier.height(16.dp))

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

            Spacer(modifier = Modifier.height(14.dp))

            BemoPillButton(
                label = stringResource(R.string.home_discover_browse_music),
                onClick = onBrowseMusic,
                icon = Icons.Rounded.Add
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (stackActions) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BemoPillButton(
                        label = stringResource(R.string.home_discover_create_playlist),
                        onClick = onCreatePlaylist,
                        icon = Icons.Rounded.FormatListBulleted,
                        modifier = Modifier.fillMaxWidth()
                    )
                    BemoPillButton(
                        label = stringResource(R.string.home_discover_import_tracks),
                        onClick = onImportTracks,
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BemoPillButton(
                        label = stringResource(R.string.home_discover_create_playlist),
                        onClick = onCreatePlaylist,
                        icon = Icons.Rounded.FormatListBulleted,
                        modifier = Modifier.weight(1f)
                    )
                    BemoPillButton(
                        label = stringResource(R.string.home_discover_import_tracks),
                        onClick = onImportTracks,
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
