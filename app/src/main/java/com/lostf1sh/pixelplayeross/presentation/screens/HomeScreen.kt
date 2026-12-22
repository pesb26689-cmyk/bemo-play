package com.lostf1sh.pixelplayeross.presentation.screens

import com.lostf1sh.pixelplayeross.ui.theme.withInterfaceFont

import com.lostf1sh.pixelplayeross.presentation.navigation.navigateSafely
import android.media.MediaScannerConnection
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.provider.OpenableColumns
import android.net.Uri
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.lostf1sh.pixelplayeross.data.model.LibraryTabId
import com.lostf1sh.pixelplayeross.presentation.components.CreatePlaylistDialogRedesigned
import com.lostf1sh.pixelplayeross.presentation.components.HomeDiscoverCard
import com.lostf1sh.pixelplayeross.presentation.components.HomeFilter
import com.lostf1sh.pixelplayeross.presentation.components.HomeFilterChipRow
import com.lostf1sh.pixelplayeross.presentation.components.HomeGreetingRow
import com.lostf1sh.pixelplayeross.presentation.viewmodel.PlaylistViewModel
import com.lostf1sh.pixelplayeross.ui.theme.BemoBackground
import com.lostf1sh.pixelplayeross.ui.theme.BemoGlowCard
import com.lostf1sh.pixelplayeross.ui.theme.BemoPalette
import com.lostf1sh.pixelplayeross.ui.theme.BemoShapes
import com.lostf1sh.pixelplayeross.ui.theme.BemoType
import com.lostf1sh.pixelplayeross.ui.theme.RoundedSans
import com.lostf1sh.pixelplayeross.presentation.navigation.navigateSafelyReplacing

import android.content.Intent
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeExtendedFloatingActionButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.window.core.layout.WindowSizeClass
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.lostf1sh.pixelplayeross.R
import com.lostf1sh.pixelplayeross.data.model.Song
import com.lostf1sh.pixelplayeross.data.preferences.CollagePattern
import com.lostf1sh.pixelplayeross.presentation.components.AlbumArtCollage
import com.lostf1sh.pixelplayeross.presentation.components.BetaInfoBottomSheet
import com.lostf1sh.pixelplayeross.presentation.components.ChangelogBottomSheet
import com.lostf1sh.pixelplayeross.presentation.components.DailyMixSection
import com.lostf1sh.pixelplayeross.presentation.components.HomeGradientTopBar
import com.lostf1sh.pixelplayeross.presentation.components.HomeOptionsBottomSheet
import com.lostf1sh.pixelplayeross.presentation.components.MiniPlayerHeight
import com.lostf1sh.pixelplayeross.presentation.components.RecentlyAddedSection
import com.lostf1sh.pixelplayeross.presentation.components.RecentlyPlayedSection
import com.lostf1sh.pixelplayeross.presentation.components.RecentlyPlayedSectionMinSongsToShow
import com.lostf1sh.pixelplayeross.presentation.components.RecentlyPlayedSongOptionsSheet
import com.lostf1sh.pixelplayeross.presentation.components.SmartImage
import com.lostf1sh.pixelplayeross.presentation.components.StatsOverviewCard
import com.lostf1sh.pixelplayeross.presentation.components.resolveMainScreenBottomGradientHeight
import com.lostf1sh.pixelplayeross.presentation.model.collectRecentlyPlayedSongIds
import com.lostf1sh.pixelplayeross.presentation.model.mapRecentlyPlayedSongs
import com.lostf1sh.pixelplayeross.presentation.model.withUpdatedSongs
import com.lostf1sh.pixelplayeross.presentation.model.withoutSong
import com.lostf1sh.pixelplayeross.presentation.components.subcomps.PlayingEqIcon
import com.lostf1sh.pixelplayeross.presentation.navigation.Screen
import com.lostf1sh.pixelplayeross.presentation.components.StreamingProviderSheet
import com.lostf1sh.pixelplayeross.presentation.recap.RecapHomeCard
import com.lostf1sh.pixelplayeross.presentation.viewmodel.PlayerViewModel
import com.lostf1sh.pixelplayeross.presentation.viewmodel.RecapEntryViewModel
import com.lostf1sh.pixelplayeross.presentation.viewmodel.SettingsViewModel
import com.lostf1sh.pixelplayeross.presentation.viewmodel.StatsViewModel
import com.lostf1sh.pixelplayeross.presentation.viewmodel.StreamingProviderLoginViewModel
import com.lostf1sh.pixelplayeross.presentation.viewmodel.sharedPlayerViewModel
import com.lostf1sh.pixelplayeross.ui.theme.ExpTitleTypography
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.lostf1sh.pixelplayeross.ui.theme.ShapeCache
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import androidx.compose.ui.res.stringResource
import com.lostf1sh.pixelplayeross.presentation.components.rememberModalSheetState

private const val HomeLoadingPlaceholderMinDurationMillis = 1200L
private const val HomeScrollRestoreGraceMillis = 1_500L

/** A Home song a long press opened options for, with the queue that playing it from there uses. */
private data class HomeSongOptions(
    val song: Song,
    val queueSongs: ImmutableList<Song>,
    val queueName: String,
    /** Play builds the full library queue, as tapping a Home library preview does. */
    val playFromLibrary: Boolean = false
)

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    navController: NavController,
    paddingValuesParent: PaddingValues,
    playerViewModel: PlayerViewModel = sharedPlayerViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    streamingLoginViewModel: StreamingProviderLoginViewModel = hiltViewModel(),
    playlistViewModel: PlaylistViewModel = hiltViewModel(),
    onOpenSidebar: () -> Unit
) {
    val context = LocalContext.current
    val isBenchmarkMode = remember {
        (context as? android.app.Activity)?.intent?.getBooleanExtra("is_benchmark", false) ?: false
    }
    val statsViewModel: StatsViewModel = hiltViewModel()
    val recapEntryViewModel: RecapEntryViewModel = hiltViewModel()
    val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val dailyMixSongs by playerViewModel.dailyMixSongs.collectAsStateWithLifecycle()
    val curatedYourMixSongs by playerViewModel.yourMixSongs.collectAsStateWithLifecycle()
    val homeMixPreviewSongs by playerViewModel.homeMixPreviewSongs.collectAsStateWithLifecycle()
    val playbackHistory by playerViewModel.playbackHistory.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val usesFallbackHomeMix = remember(curatedYourMixSongs, dailyMixSongs) {
        curatedYourMixSongs.isEmpty() && dailyMixSongs.isEmpty()
    }
    val yourMixSongs = remember(curatedYourMixSongs, dailyMixSongs, homeMixPreviewSongs) {
        when {
            curatedYourMixSongs.isNotEmpty() -> curatedYourMixSongs
            dailyMixSongs.isNotEmpty() -> dailyMixSongs
            else -> homeMixPreviewSongs
        }
    }
    var homePlaceholderRefreshGeneration by rememberSaveable { mutableIntStateOf(0) }
    var hasHomeLoadingMinimumElapsed by rememberSaveable(homePlaceholderRefreshGeneration) {
        mutableStateOf(false)
    }

    LaunchedEffect(homePlaceholderRefreshGeneration, yourMixSongs.isEmpty()) {
        if (yourMixSongs.isEmpty()) {
            hasHomeLoadingMinimumElapsed = false
            delay(HomeLoadingPlaceholderMinDurationMillis)
            hasHomeLoadingMinimumElapsed = true
        } else {
            hasHomeLoadingMinimumElapsed = true
        }
    }

    val shouldShowYourMixLoadingPlaceholder = yourMixSongs.isEmpty() && !hasHomeLoadingMinimumElapsed
    val recentSongIds = remember(playbackHistory) {
        collectRecentlyPlayedSongIds(
            playbackHistory = playbackHistory,
            maxItems = 64
        )
    }
    val recentlyPlayedSourceSongsInitialValue = remember(recentSongIds) {
        if (recentSongIds.isEmpty()) persistentListOf<Song>() else null
    }
    val recentlyPlayedSourceSongs by remember(recentSongIds, playerViewModel) {
        playerViewModel.observeSongs(recentSongIds)
            .map<List<Song>, List<Song>?> { it }
    }.collectAsStateWithLifecycle(initialValue = recentlyPlayedSourceSongsInitialValue)
    val latestRecentlyPlayedSongs = remember(playbackHistory, recentlyPlayedSourceSongs) {
        val sourceSongs = recentlyPlayedSourceSongs ?: return@remember emptyList()
        mapRecentlyPlayedSongs(
            playbackHistory = playbackHistory,
            songs = sourceSongs,
            maxItems = 64
        )
    }
    var recentlyPlayedSongs by rememberSaveable { mutableStateOf(latestRecentlyPlayedSongs) }
    val latestRecentlyPlayedSongsState = rememberUpdatedState(latestRecentlyPlayedSongs)

    LaunchedEffect(latestRecentlyPlayedSongs, lifecycleOwner) {
        val isHomeVisible = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        recentlyPlayedSongs = if (recentlyPlayedSongs.isEmpty() || !isHomeVisible) {
            latestRecentlyPlayedSongs
        } else {
            // Keep the pills in place while Home is on screen, but show edits to their songs.
            recentlyPlayedSongs.withUpdatedSongs(latestRecentlyPlayedSongs)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                recentlyPlayedSongs = latestRecentlyPlayedSongsState.value
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val recentlyPlayedQueue = remember(recentlyPlayedSongs) {
        recentlyPlayedSongs.map { it.song }.toImmutableList()
    }

    ReportDrawnWhen {
        yourMixSongs.isNotEmpty() || hasHomeLoadingMinimumElapsed || isBenchmarkMode
    }

    val yourMixSubtitle = stringResource(R.string.home_your_mix_subtitle)
    val yourMixQueueName = stringResource(R.string.home_your_mix_queue_name)
    val recentlyPlayedQueueName = stringResource(R.string.presentation_batch_b_queue_recently_played)
    val recentlyAddedQueueName = stringResource(R.string.home_recently_added_title)

    // Seed with the live value: starting from null made the bottom padding grow one frame
    // after returning to Home, once the scroll position was already restored, which left the
    // last section under the mini player and nav bar. The seed is read once inside remember
    // so the StateFlow is not read during composition.
    val initialCurrentSong = remember(playerViewModel) {
        playerViewModel.stablePlayerState.value.currentSong
    }
    val currentSong by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState.map { it.currentSong }
    }.collectAsStateWithLifecycle(initialValue = initialCurrentSong)

    val isShuffleEnabled by remember(playerViewModel.stablePlayerState) {
        playerViewModel.stablePlayerState
            .map { it.isShuffleEnabled }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)

    val bottomPadding = if (currentSong != null) MiniPlayerHeight else 0.dp
    val navBarCompactMode by playerViewModel.navBarCompactMode.collectAsStateWithLifecycle()
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
    val useNavigationRail = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val bottomGradientHeight = resolveMainScreenBottomGradientHeight(navBarCompactMode, useNavigationRail)

    var showOptionsBottomSheet by remember { mutableStateOf(false) }
    var showChangelogBottomSheet by remember { mutableStateOf(false) }
    var selectedHomeFilter by rememberSaveable { mutableStateOf(HomeFilter.ALL) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showBetaInfoBottomSheet by remember { mutableStateOf(false) }
    var showStreamingProviderSheet by remember { mutableStateOf(false) }
    var songForOptions by remember { mutableStateOf<HomeSongOptions?>(null) }
    val sheetState = rememberModalSheetState()
    val betaSheetState = rememberModalSheetState()
    val scope = rememberCoroutineScope()
    LocalContext.current

    // Import Tracks: copy the picked audio into the app's own Music/Imports folder, then ask the
    // media scanner to index it and refresh the library, so the tracks land where every other
    // song does. A file that fails to copy is skipped rather than pretended.
    val importTracksLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val copiedPaths = withContext(Dispatchers.IO) {
                    val destinationDirectory = java.io.File(
                        context.getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC),
                        "Imports"
                    )
                    destinationDirectory.mkdirs()
                    uris.mapNotNull { uri ->
                        runCatching {
                            val displayName = queryOpenableDisplayName(context, uri)
                                ?: "imported-${System.currentTimeMillis()}"
                            val destination = java.io.File(destinationDirectory, displayName)
                            val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                                destination.outputStream().use { output -> input.copyTo(output) }
                                true
                            } ?: false
                            if (copied) destination.absolutePath else null
                        }.getOrNull()
                    }
                }
                if (copiedPaths.isNotEmpty()) {
                    MediaScannerConnection.scanFile(
                        context,
                        copiedPaths.toTypedArray(),
                        null
                    ) { _, _ ->
                        settingsViewModel.refreshLibrary()
                    }
                }
            }
        }
    }

    val homeStatsOverviewState by statsViewModel.homeOverviewState.collectAsStateWithLifecycle()
    val recapHomeCard by recapEntryViewModel.homeCard.collectAsStateWithLifecycle()

    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val density = LocalDensity.current
    val scrollThresholdPx = remember(density) { with(density) { 180.dp.toPx() } }
    val isScrolledPastThreshold = remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > scrollThresholdPx }
    }

    var savedScrollIndex by rememberSaveable { mutableIntStateOf(0) }
    var savedScrollOffset by rememberSaveable { mutableIntStateOf(0) }
    var needsScrollRestore by rememberSaveable { mutableStateOf(false) }
    // ON_PAUSE fires while Home is still composed (during its exit transition, or before the
    // window hides), so restoring right away would only re-apply the current position and save
    // the flag as false. Wait until Home is resumed again; the grace window starts there too.
    val lifecycleState = lifecycleOwner.lifecycle.currentStateAsState()
    val isHomeResumed by remember(lifecycleState) {
        derivedStateOf { lifecycleState.value.isAtLeast(Lifecycle.State.RESUMED) }
    }

    DisposableEffect(lifecycleOwner, listState) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                savedScrollIndex = listState.firstVisibleItemIndex
                savedScrollOffset = listState.firstVisibleItemScrollOffset
                needsScrollRestore = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Sections can re-emit empty values for a moment when returning, so the list is briefly
    // shorter than when we left it. Keep re-applying the saved position as content arrives
    // until it is actually reached, the user drags the list, or a short grace window ends.
    LaunchedEffect(
        needsScrollRestore,
        isHomeResumed,
        yourMixSongs.isNotEmpty(),
        dailyMixSongs.isNotEmpty(),
        homeMixPreviewSongs.isNotEmpty(),
        recentlyPlayedSongs.size,
        homeStatsOverviewState,
        recapHomeCard,
        bottomPadding
    ) {
        if (!needsScrollRestore || !isHomeResumed) return@LaunchedEffect
        val totalItems = listState.layoutInfo.totalItemsCount
        if (totalItems == 0) return@LaunchedEffect
        val targetIndex = savedScrollIndex.coerceIn(0, (totalItems - 1).coerceAtLeast(0))
        listState.scrollToItem(targetIndex, savedScrollOffset)
        if (listState.firstVisibleItemIndex == savedScrollIndex &&
            listState.firstVisibleItemScrollOffset == savedScrollOffset
        ) {
            needsScrollRestore = false
        }
    }

    LaunchedEffect(needsScrollRestore, isHomeResumed) {
        if (!needsScrollRestore || !isHomeResumed) return@LaunchedEffect
        launch {
            listState.interactionSource.interactions
                .filterIsInstance<DragInteraction.Start>()
                .first()
            needsScrollRestore = false
        }
        delay(HomeScrollRestoreGraceMillis)
        needsScrollRestore = false
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        if (showCreatePlaylistDialog) {
            CreatePlaylistDialogRedesigned(
                onDismiss = { showCreatePlaylistDialog = false },
                onCreate = { name ->
                    playlistViewModel.createPlaylist(name = name)
                    showCreatePlaylistDialog = false
                }
            )
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                HomeGradientTopBar(
                    onMenuClick = onOpenSidebar,
                    onSearchClick = {
                        navController.navigateSafely(Screen.Search.route)
                    },
                    onStreamingClick = {
                        showStreamingProviderSheet = true
                    },
                    onSettingsClick = {
                        navController.navigateSafely(Screen.Settings.route)
                    },
                    isScrolled = isScrolledPastThreshold.value
                )
            }
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(com.lostf1sh.pixelplayeross.ui.theme.bemoBackgroundBrush()),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    // Reserve the bottom bar and the system navigation inset, so the last row of
                    // the list can scroll clear of the bar and show its own bottom edge.
                    bottom = paddingValuesParent.calculateBottomPadding()
                            + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                            + 38.dp + bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item(
                    key = "home_greeting",
                    contentType = "home_greeting"
                ) {
                    HomeGreetingRow()
                }

                if (!useNavigationRail) {
                    item(
                        key = "your_mix_header",
                        contentType = "your_mix_header"
                    ) {
                        YourMixHeader(
                            song = yourMixSubtitle,
                            isShuffleEnabled = isShuffleEnabled,
                            onPlayShuffled = {
                                playerViewModel.shuffleAllSongs(queueName = yourMixQueueName)
                            }
                        )
                    }
                }

                item(
                    key = "home_filters",
                    contentType = "home_filters"
                ) {
                    HomeFilterChipRow(
                        selected = selectedHomeFilter,
                        onSelect = { filter ->
                            selectedHomeFilter = filter
                            // The chips open the matching library tab, so the filter does real work
                            // instead of only changing its own fill.
                            val targetTab = when (filter) {
                                HomeFilter.ALL -> LibraryTabId.SONGS
                                HomeFilter.PLAYLISTS -> LibraryTabId.PLAYLISTS
                                HomeFilter.ALBUMS -> LibraryTabId.ALBUMS
                                HomeFilter.ARTISTS -> LibraryTabId.ARTISTS
                                HomeFilter.FAVORITES -> LibraryTabId.LIKED
                            }
                            val tabs = playerViewModel.libraryTabsFlow.value
                            val tabIndex = tabs.indexOf(targetTab.storageKey)
                            if (tabIndex >= 0) playerViewModel.onLibraryTabSelected(tabIndex)
                            navController.navigateSafely(Screen.Library.route)
                        }
                    )
                }

                if (yourMixSongs.isEmpty()) {
                    item(
                        key = "your_mix_placeholder",
                        contentType = "your_mix_placeholder"
                    ) {
                        if (shouldShowYourMixLoadingPlaceholder) {
                            YourMixLoadingPlaceholder()
                        } else {
                            HomeDiscoverCard(
                                onBrowseMusic = {
                                    navController.navigateSafely(Screen.Library.route)
                                },
                                onCreatePlaylist = {
                                    showCreatePlaylistDialog = true
                                },
                                onImportTracks = {
                                    importTracksLauncher.launch(arrayOf("audio/*"))
                                }
                            )
                        }
                    }
                }

                if (useNavigationRail) {
                    item(
                        key = "your_mix_hero_wide",
                        contentType = "your_mix_hero_wide"
                    ) {
                        val basePattern = settingsUiState.collagePattern
                        val isAutoRotate = settingsUiState.collageAutoRotate
                        val patterns = remember { CollagePattern.entries }

                        val activePattern = if (isAutoRotate) {
                            var rotationIndex by rememberSaveable { mutableIntStateOf(-1) }
                            LaunchedEffect(Unit) { rotationIndex++ }
                            remember(rotationIndex) {
                                patterns[rotationIndex.coerceAtLeast(0) % patterns.size]
                            }
                        } else {
                            basePattern
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(0.46f)) {
                                YourMixHeader(
                                    song = yourMixSubtitle,
                                    isShuffleEnabled = isShuffleEnabled,
                                    onPlayShuffled = {
                                        playerViewModel.shuffleAllSongs(queueName = yourMixQueueName)
                                    }
                                )
                            }
                            Box(modifier = Modifier.weight(0.54f)) {
                                AlbumArtCollage(
                                    modifier = Modifier.fillMaxWidth(),
                                    songs = yourMixSongs,
                                    padding = 12.dp,
                                    height = 290.dp,
                                    pattern = activePattern,
                                    onSongLongClick = { song ->
                                        songForOptions = HomeSongOptions(
                                            song, yourMixSongs, yourMixQueueName, playFromLibrary = usesFallbackHomeMix
                                        )
                                    },
                                    onSongClick = { song ->
                                        if (usesFallbackHomeMix) {
                                            playerViewModel.showAndPlaySongFromLibrary(song, queueName = yourMixQueueName)
                                        } else {
                                            playerViewModel.showAndPlaySong(song, yourMixSongs, yourMixQueueName)
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else if (yourMixSongs.isNotEmpty()) {
                    item(
                        key = "album_art_collage",
                        contentType = "album_art_collage"
                    ) {
                        val basePattern = settingsUiState.collagePattern
                        val isAutoRotate = settingsUiState.collageAutoRotate
                        val patterns = remember { CollagePattern.entries }

                        val activePattern = if (isAutoRotate) {
                            var rotationIndex by rememberSaveable { mutableIntStateOf(-1) }
                            LaunchedEffect(Unit) { rotationIndex++ }
                            remember(rotationIndex) {
                                patterns[rotationIndex.coerceAtLeast(0) % patterns.size]
                            }
                        } else {
                            basePattern
                        }

                        AlbumArtCollage(
                            modifier = Modifier.fillMaxWidth(),
                            songs = yourMixSongs,
                            padding = 14.dp,
                            height = 400.dp,
                            pattern = activePattern,
                            onSongLongClick = { song ->
                                songForOptions = HomeSongOptions(
                                    song, yourMixSongs, yourMixQueueName, playFromLibrary = usesFallbackHomeMix
                                )
                            },
                            onSongClick = { song ->
                                if (usesFallbackHomeMix) {
                                    playerViewModel.showAndPlaySongFromLibrary(song, queueName = yourMixQueueName)
                                } else {
                                    playerViewModel.showAndPlaySong(song, yourMixSongs, yourMixQueueName)
                                }
                            }
                        )
                    }
                }


                // Seasonal: December to mid-January, until dismissed for that year.
                recapHomeCard?.let { entry ->
                    item(
                        key = "recap_home_card",
                        contentType = "recap_home_card"
                    ) {
                        RecapHomeCard(
                            entry = entry,
                            onOpen = { navController.navigateSafely(Screen.Recap.createRoute(entry.year)) },
                            onDismiss = { recapEntryViewModel.dismissHomeCard(entry.year) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }

                if (useNavigationRail && dailyMixSongs.isNotEmpty()) {
                    if (recentlyPlayedSongs.size >= RecentlyPlayedSectionMinSongsToShow) {
                        item(
                            key = "recently_played_section",
                            contentType = "recently_played_section"
                        ) {
                            RecentlyPlayedSection(
                                songs = remember(recentlyPlayedSongs) { recentlyPlayedSongs.toImmutableList() },
                                onSongClick = { song ->
                                    if (recentlyPlayedQueue.isNotEmpty()) {
                                        playerViewModel.playSongs(
                                            songsToPlay = recentlyPlayedQueue,
                                            startSong = song,
                                            queueName = recentlyPlayedQueueName
                                        )
                                    }
                                },
                                onSongLongClick = { song ->
                                    songForOptions = HomeSongOptions(song, recentlyPlayedQueue, recentlyPlayedQueueName)
                                },
                                onOpenAllClick = {
                                    navController.navigateSafely(Screen.RecentlyPlayed.route)
                                },
                                themeStateHolder = playerViewModel.themeStateHolder,
                                currentSongId = currentSong?.id,
                                contentPadding = PaddingValues(start = 8.dp, end = 24.dp)
                            )
                        }
                    }

                    item(
                        key = "foldable_dashboard_row",
                        contentType = "foldable_dashboard_row"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                DailyMixSection(
                                    songs = dailyMixSongs,
                                    onClickOpen = {
                                        navController.navigateSafely(Screen.DailyMixScreen.route)
                                    },
                                    onNavigateToAlbum = { song ->
                                        navController.navigateSafelyReplacing(
                                            route = Screen.AlbumDetail.createRoute(song.albumId),
                                            patternToPop = Screen.AlbumDetail.route
                                        )
                                    },
                                    onNavigateToArtist = { song ->
                                        navController.navigateSafelyReplacing(
                                            route = Screen.ArtistDetail.createRoute(song.artistId),
                                            patternToPop = Screen.ArtistDetail.route
                                        )
                                    },
                                    onNavigateToGenre = { song ->
                                        song.genre?.let {
                                            navController.navigateSafely(Screen.GenreDetail.createRoute(java.net.URLEncoder.encode(it, "UTF-8")))
                                        }
                                    },
                                    playerViewModel = playerViewModel,
                                    topSpacing = 0.dp
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                StatsOverviewCard(
                                    state = homeStatsOverviewState,
                                    onClick = { navController.navigateSafely(Screen.Stats.route) }
                                )
                            }
                        }
                    }

                    if (homeMixPreviewSongs.isNotEmpty()) {
                        item(
                            key = "recently_added_section",
                            contentType = "recently_added_section"
                        ) {
                            RecentlyAddedSection(
                                songs = homeMixPreviewSongs,
                                onSongClick = { song ->
                                    playerViewModel.showAndPlaySong(
                                        song = song,
                                        contextSongs = homeMixPreviewSongs,
                                        queueName = recentlyAddedQueueName
                                    )
                                },
                                onSongLongClick = { song ->
                                    songForOptions = HomeSongOptions(
                                        song = song,
                                        queueSongs = homeMixPreviewSongs,
                                        queueName = recentlyAddedQueueName
                                    )
                                },
                                onPlayAllClick = {
                                    homeMixPreviewSongs.firstOrNull()?.let { firstSong ->
                                        playerViewModel.showAndPlaySong(
                                            song = firstSong,
                                            contextSongs = homeMixPreviewSongs,
                                            queueName = recentlyAddedQueueName
                                        )
                                    }
                                },
                                currentSongId = currentSong?.id,
                                contentPadding = PaddingValues(start = 16.dp, end = 24.dp)
                            )
                        }
                    }
                } else {
                    if (dailyMixSongs.isNotEmpty()) {
                        item(
                            key = "daily_mix_section",
                            contentType = "daily_mix_section"
                        ) {
                            DailyMixSection(
                                songs = dailyMixSongs,
                                onClickOpen = {
                                    navController.navigateSafely(Screen.DailyMixScreen.route)
                                },
                                onNavigateToAlbum = { song ->
                                    navController.navigateSafelyReplacing(
                                        route = Screen.AlbumDetail.createRoute(song.albumId),
                                        patternToPop = Screen.AlbumDetail.route
                                    )
                                },
                                onNavigateToArtist = { song ->
                                    navController.navigateSafelyReplacing(
                                        route = Screen.ArtistDetail.createRoute(song.artistId),
                                        patternToPop = Screen.ArtistDetail.route
                                    )
                                },
                                onNavigateToGenre = { song ->
                                    song.genre?.let {
                                        navController.navigateSafely(Screen.GenreDetail.createRoute(java.net.URLEncoder.encode(it, "UTF-8")))
                                    }
                                },
                                playerViewModel = playerViewModel
                            )
                        }
                    }

                    if (recentlyPlayedSongs.size >= RecentlyPlayedSectionMinSongsToShow) {
                        item(
                            key = "recently_played_section",
                            contentType = "recently_played_section"
                        ) {
                            RecentlyPlayedSection(
                                songs = remember(recentlyPlayedSongs) { recentlyPlayedSongs.toImmutableList() },
                                onSongClick = { song ->
                                    if (recentlyPlayedQueue.isNotEmpty()) {
                                        playerViewModel.playSongs(
                                            songsToPlay = recentlyPlayedQueue,
                                            startSong = song,
                                            queueName = recentlyPlayedQueueName
                                        )
                                    }
                                },
                                onSongLongClick = { song ->
                                    songForOptions = HomeSongOptions(song, recentlyPlayedQueue, recentlyPlayedQueueName)
                                },
                                onOpenAllClick = {
                                    navController.navigateSafely(Screen.RecentlyPlayed.route)
                                },
                                themeStateHolder = playerViewModel.themeStateHolder,
                                currentSongId = currentSong?.id,
                                contentPadding = PaddingValues(start = 8.dp, end = 24.dp)
                            )
                        }
                    }

                    if (homeMixPreviewSongs.isNotEmpty()) {
                        item(
                            key = "recently_added_section",
                            contentType = "recently_added_section"
                        ) {
                            RecentlyAddedSection(
                                songs = homeMixPreviewSongs,
                                onSongClick = { song ->
                                    playerViewModel.showAndPlaySong(
                                        song = song,
                                        contextSongs = homeMixPreviewSongs,
                                        queueName = recentlyAddedQueueName
                                    )
                                },
                                onSongLongClick = { song ->
                                    songForOptions = HomeSongOptions(
                                        song = song,
                                        queueSongs = homeMixPreviewSongs,
                                        queueName = recentlyAddedQueueName
                                    )
                                },
                                onPlayAllClick = {
                                    homeMixPreviewSongs.firstOrNull()?.let { firstSong ->
                                        playerViewModel.showAndPlaySong(
                                            song = firstSong,
                                            contextSongs = homeMixPreviewSongs,
                                            queueName = recentlyAddedQueueName
                                        )
                                    }
                                },
                                currentSongId = currentSong?.id,
                                contentPadding = PaddingValues(start = 16.dp, end = 24.dp)
                            )
                        }
                    }

                    // Always shown, even before any listening history, so Stats stays reachable.
                    item(
                        key = "listening_stats_preview",
                        contentType = "listening_stats_preview"
                    ) {
                        StatsOverviewCard(
                            state = homeStatsOverviewState,
                            onClick = { navController.navigateSafely(Screen.Stats.route) }
                        )
                    }
                }
            }
        }
        if (bottomGradientHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .height(bottomGradientHeight)
                    .background(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.2f to Color.Transparent,
                                0.8f to MaterialTheme.colorScheme.surfaceContainerLowest,
                                1.0f to MaterialTheme.colorScheme.surfaceContainerLowest
                            )
                        )
                    )
            )
        }
    }
    if (showOptionsBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showOptionsBottomSheet = false },
            sheetState = sheetState
        ) {
            HomeOptionsBottomSheet(
                onNavigateToMashup = {
                    scope.launch {
                        sheetState.hide()
                    }.invokeOnCompletion {
                        if (!sheetState.isVisible) {
                            showOptionsBottomSheet = false
                            navController.navigateSafely(Screen.DJSpace.route)
                        }
                    }
                }
            )
        }
    }
    if (showChangelogBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showChangelogBottomSheet = false },
            sheetState = sheetState
        ) {
            ChangelogBottomSheet()
        }
    }
    if (showBetaInfoBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBetaInfoBottomSheet = false },
            sheetState = betaSheetState,
        ) {
            BetaInfoBottomSheet()
        }
    }
    if (showStreamingProviderSheet) {
        val isNavidromeLoggedIn by streamingLoginViewModel.isNavidromeLoggedIn.collectAsStateWithLifecycle()
        val isJellyfinLoggedIn by streamingLoginViewModel.isJellyfinLoggedIn.collectAsStateWithLifecycle()
        StreamingProviderSheet(
            onDismissRequest = { showStreamingProviderSheet = false },
            isNavidromeLoggedIn = isNavidromeLoggedIn,
            onNavigateToNavidromeDashboard = {
                navController.navigateSafely(Screen.NavidromeDashboard.route)
            },
            isJellyfinLoggedIn = isJellyfinLoggedIn,
            onNavigateToJellyfinDashboard = {
                navController.navigateSafely(Screen.JellyfinDashboard.route)
            }
        )
    }
    songForOptions?.let { (song, queueSongs, queueName, playFromLibrary) ->
        RecentlyPlayedSongOptionsSheet(
            song = song,
            queueSongs = queueSongs,
            queueName = queueName,
            playFromLibrary = playFromLibrary,
            playerViewModel = playerViewModel,
            onDismiss = { songForOptions = null },
            onSongDeleted = { deletedSong ->
                recentlyPlayedSongs = recentlyPlayedSongs.withoutSong(deletedSong.id)
            },
            onNavigateToAlbum = { selectedSong ->
                navController.navigateSafelyReplacing(
                    route = Screen.AlbumDetail.createRoute(selectedSong.albumId),
                    patternToPop = Screen.AlbumDetail.route
                )
            },
            onNavigateToArtist = { artistId ->
                navController.navigateSafelyReplacing(
                    route = Screen.ArtistDetail.createRoute(artistId),
                    patternToPop = Screen.ArtistDetail.route
                )
            },
            onNavigateToGenre = { selectedSong ->
                selectedSong.genre?.let {
                    navController.navigateSafely(Screen.GenreDetail.createRoute(java.net.URLEncoder.encode(it, "UTF-8")))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun YourMixLoadingPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(256.dp)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        LoadingIndicator(
            modifier = Modifier.size(128.dp),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun YourMixHeader(
    song: String,
    isShuffleEnabled: Boolean = false,
    onPlayShuffled: () -> Unit
) {
    // The reference card: dark surface, faint purple glow bleeding in from the right edge,
    // a large title, a smaller grey supporting line and a circular shuffle button.
    BemoGlowCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = BemoShapes.Card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 18.dp, top = 20.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_your_mix_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = RoundedSans,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = BemoPalette.TextPrimary,
                )
                Text(
                    text = song,
                    style = BemoType.supporting(),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(
                        if (isShuffleEnabled) BemoPalette.Accent else BemoPalette.CardElevated
                    )
                    .border(
                        1.dp,
                        if (isShuffleEnabled) androidx.compose.ui.graphics.Color.Transparent else BemoPalette.CardBorder,
                        androidx.compose.foundation.shape.CircleShape
                    )
                    .clickable(
                        role = androidx.compose.ui.semantics.Role.Button,
                        onClick = onPlayShuffled
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = stringResource(R.string.cd_shuffle_play),
                    tint = BemoPalette.TextPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}



@Composable
private fun rememberYourMixTitleStyle(compact: Boolean = false): TextStyle {
    return remember(compact) {
        TextStyle(
            fontFamily = FontFamily(
                Font(
                    resId = R.font.gflex_variable,
                    variationSettings = FontVariation.Settings(
                        FontVariation.weight(636),
                        FontVariation.width(152f),
                        FontVariation.Setting("ROND", 50f),
                        FontVariation.Setting("XTRA", 520f),
                        FontVariation.Setting("YOPQ", 90f),
                        FontVariation.Setting("YTLC", 505f)
                    )
                )
            ),
            fontWeight = FontWeight(760),
            fontSize = if (compact) 54.sp else 64.sp,
            lineHeight = if (compact) 52.sp else 62.sp
        )
    }.withInterfaceFont()
}

/** File name of a picked document, so an imported track keeps its own name. */
private fun queryOpenableDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else {
                    null
                }
            }
    }.getOrNull()
}
