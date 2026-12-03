package com.example.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail as WebRenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.UnrecognizedInputFormatException
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import coil.compose.AsyncImage
import com.example.data.model.DirectStream
import com.example.data.model.Episode
import com.example.data.model.Season
import com.example.data.model.WatchHistoryItem
import com.example.data.remote.CatalogRepository
import com.example.data.repository.WatchHistoryRepository
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.DubbedGreen
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassBorderHighlight
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AudioFilter
import com.example.ui.viewmodel.PlayerServer
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit

private object SharedPlayerHttpClient {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}

private data class PlayerViewportSnapshot(
    val isFullscreen: Boolean,
    val activeServer: PlayerServer,
    val title: String,
    val posterUrl: String?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val allStreams: List<DirectStream>,
    val filteredStreams: List<DirectStream>,
    val activeStream: DirectStream?,
    val selectedStreamIndex: Int,
    val isSearchingStreams: Boolean,
    val streamError: String?,
    val startAtSeconds: Double,
    val fallbackDurationSeconds: Double,
    val hasNextEpisode: Boolean,
)

@Composable
fun CinePlayerHost(
    title: String,
    posterUrl: String?,
    tmdbId: Int,
    mediaType: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    seasons: List<Season>,
    episodes: List<Episode>,
    historyMap: Map<String, WatchHistoryItem>,
    allStreams: List<DirectStream>,
    filteredStreams: List<DirectStream>,
    activeStream: DirectStream?,
    audioFilter: AudioFilter,
    selectedStreamIndex: Int,
    isSearchingStreams: Boolean,
    streamError: String?,
    activeServer: PlayerServer,
    startAtSeconds: Double,
    fallbackDurationSeconds: Double,
    isFullscreen: Boolean,
    forceExitPortrait: Boolean = false,
    onFullscreenChange: (Boolean) -> Unit,
    onSwitchServer: (PlayerServer) -> Unit,
    onSelectAudioFilter: (AudioFilter) -> Unit,
    onSelectStream: (Int) -> Unit,
    onPlaybackStarted: () -> Unit,
    onAutoAdvanceStream: (codecError: Boolean) -> Boolean,
    onRetrySearch: (deepDubbed: Boolean) -> Unit,
    onSelectSeason: (Int) -> Unit,
    onSelectEpisode: (Int) -> Unit,
    onNextEpisode: () -> Boolean,
    onSaveProgress: (progressSeconds: Double, durationSeconds: Double) -> Unit,
    inlineHeader: @Composable () -> Unit,
    inlineBelowContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    // Restore default sensor orientation when leaving DetailsScreen entirely
    DisposableEffect(activity) {
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Enforce edge-to-edge immersive system bars & deterministic landscape <-> portrait transitions
    LaunchedEffect(activity, isFullscreen, forceExitPortrait) {
        if (activity != null) {
            val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            when {
                isFullscreen -> {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }
                forceExitPortrait -> {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
                else -> {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    BackHandler(enabled = isFullscreen) {
        onFullscreenChange(false)
    }

    var showEpisodesDrawer by remember { mutableStateOf(false) }
    var showStreamsDrawer by remember { mutableStateOf(false) }
    var server2CustomView by remember { mutableStateOf<View?>(null) }
    var server2CustomViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val hasNextEpisode = remember(episodes, episodeNumber) {
        if (mediaType != "tv" || episodeNumber == null) false
        else episodes.any { it.episodeNumber > episodeNumber }
    }

    // movableContentOf ensures ExoPlayer & WebView keep exact playback state without reloading on rotate/fullscreen!
    val sharedVideoPlayer = remember(tmdbId, mediaType) {
        movableContentOf<PlayerViewportSnapshot> { snap ->
            Box(modifier = if (snap.isFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
                if (snap.activeServer == PlayerServer.SERVER_1) {
                    val resolvedStream = snap.activeStream
                        ?: snap.filteredStreams.getOrNull(snap.selectedStreamIndex)
                    Server1ExoPlayerSurface(
                        title = snap.title,
                        posterUrl = snap.posterUrl,
                        mediaType = mediaType,
                        seasonNumber = snap.seasonNumber,
                        episodeNumber = snap.episodeNumber,
                        streams = snap.filteredStreams,
                        allStreamCount = snap.allStreams.size,
                        selectedStreamIndex = snap.selectedStreamIndex,
                        activeStream = resolvedStream,
                        isSearchingStreams = snap.isSearchingStreams,
                        streamError = snap.streamError,
                        startAtSeconds = snap.startAtSeconds,
                        fallbackDurationSeconds = snap.fallbackDurationSeconds,
                        isFullscreen = snap.isFullscreen,
                        hasNextEpisode = snap.hasNextEpisode,
                        onToggleFullscreen = { onFullscreenChange(!snap.isFullscreen) },
                        onOpenSources = {
                            showEpisodesDrawer = false
                            showStreamsDrawer = true
                        },
                        onOpenEpisodes = {
                            showStreamsDrawer = false
                            showEpisodesDrawer = true
                        },
                        onNextEpisode = { onNextEpisode() },
                        onPlaybackStarted = onPlaybackStarted,
                        onAutoAdvanceStream = onAutoAdvanceStream,
                        onRetrySearch = { onRetrySearch(false) },
                        onDeepDubbedSearch = { onRetrySearch(true) },
                        onSwitchToServer2 = { onSwitchServer(PlayerServer.SERVER_2) },
                        onSaveProgress = onSaveProgress,
                    )
                } else {
                    val embedUrl = if (mediaType == "tv") {
                        "https://myembed.biz/serie/$tmdbId/${snap.seasonNumber ?: 1}/${snap.episodeNumber ?: 1}"
                    } else {
                        "https://myembed.biz/filme/$tmdbId"
                    }
                    Server2WebViewSurface(
                        title = snap.title,
                        embedUrl = embedUrl,
                        mediaType = mediaType,
                        seasonNumber = snap.seasonNumber,
                        episodeNumber = snap.episodeNumber,
                        isFullscreen = snap.isFullscreen,
                        hasNextEpisode = snap.hasNextEpisode,
                        onToggleFullscreen = { onFullscreenChange(!snap.isFullscreen) },
                        onOpenEpisodes = { showEpisodesDrawer = true },
                        onNextEpisode = { onNextEpisode() },
                        onSwitchToServer1 = { onSwitchServer(PlayerServer.SERVER_1) },
                        onShowCustomView = { view, cb ->
                            server2CustomView = view
                            server2CustomViewCallback = cb
                            onFullscreenChange(true)
                        },
                        onHideCustomView = {
                            server2CustomView = null
                            server2CustomViewCallback = null
                        },
                    )
                }
            }
        }
    }

    val currentSnapshot = PlayerViewportSnapshot(
        isFullscreen = isFullscreen,
        activeServer = activeServer,
        title = title,
        posterUrl = posterUrl,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        allStreams = allStreams,
        filteredStreams = filteredStreams,
        activeStream = activeStream,
        selectedStreamIndex = selectedStreamIndex,
        isSearchingStreams = isSearchingStreams,
        streamError = streamError,
        startAtSeconds = startAtSeconds,
        fallbackDurationSeconds = fallbackDurationSeconds,
        hasNextEpisode = hasNextEpisode,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (isFullscreen) {
            // True full-bleed physical landscape container: zero background peek, zero Dialog borders!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                if (server2CustomView != null) {
                    BackHandler {
                        server2CustomViewCallback?.onCustomViewHidden()
                        server2CustomView = null
                        onFullscreenChange(false)
                    }
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                setBackgroundColor(android.graphics.Color.BLACK)
                                (server2CustomView?.parent as? ViewGroup)?.removeView(server2CustomView)
                                server2CustomView?.let { addView(it) }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    PlayerGlassOrbButton(
                        onClick = {
                            server2CustomViewCallback?.onCustomViewHidden()
                            server2CustomView = null
                            onFullscreenChange(false)
                        },
                        size = 48.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .safeDrawingPadding()
                            .padding(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FullscreenExit,
                            contentDescription = "Sair da tela cheia",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                } else {
                    sharedVideoPlayer(currentSnapshot)
                }
            }
        } else {
            val verticalScrollState = rememberScrollState()
            val belowScrollBlur by rememberScrollMotionBlur(verticalScrollState)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(verticalScrollState)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                inlineHeader()

                // Server Switcher (Servidor 1 vs Servidor 2)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        GlassContainer(shape = CircleShape) {
                            Row(
                                modifier = Modifier.padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                GlassPillButton(
                                    onClick = { onSwitchServer(PlayerServer.SERVER_1) },
                                    selected = activeServer == PlayerServer.SERVER_1,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("server_1_button"),
                                ) {
                                    Text(
                                        text = "Servidor 1",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                    )
                                }
                                GlassPillButton(
                                    onClick = { onSwitchServer(PlayerServer.SERVER_2) },
                                    selected = activeServer == PlayerServer.SERVER_2,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("server_2_button"),
                                ) {
                                    Text(
                                        text = "Servidor 2",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                    )
                                }
                            }
                        }

                        GlassContainer(shape = CircleShape) {
                            Text(
                                text = if (activeServer == PlayerServer.SERVER_1) "Player Nativo" else "MyEmbed · AdBlock",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    sharedVideoPlayer(currentSnapshot)
                }

                Spacer(Modifier.height(16.dp))
                Box(modifier = Modifier.scrollMotionBlur(belowScrollBlur)) {
                    inlineBelowContent()
                }
            }
        }

        // In-player Liquid Glass Sources Panel (renders over full host in BOTH portrait & landscape!)
        AnimatedVisibility(
            visible = showStreamsDrawer && activeServer == PlayerServer.SERVER_1,
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it / 2 }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it / 2 }),
            modifier = Modifier.fillMaxSize(),
        ) {
            BackHandler { showStreamsDrawer = false }
            StreamsOverlayDrawer(
                allStreams = allStreams,
                filteredStreams = filteredStreams,
                audioFilter = audioFilter,
                selectedStreamIndex = selectedStreamIndex,
                isSearching = isSearchingStreams,
                isFullscreen = isFullscreen,
                onSelectAudioFilter = onSelectAudioFilter,
                onSelectStream = { idx ->
                    onSelectStream(idx)
                    showStreamsDrawer = false
                },
                onDeepDubbedSearch = { onRetrySearch(true) },
                onClose = { showStreamsDrawer = false },
            )
        }

        // Netflix-style In-Player Episodes Drawer (accessible in Landscape!)
        AnimatedVisibility(
            visible = showEpisodesDrawer && mediaType == "tv",
            enter = fadeIn() + slideInHorizontally(initialOffsetX = { it / 2 }),
            exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it / 2 }),
            modifier = Modifier.fillMaxSize(),
        ) {
            BackHandler { showEpisodesDrawer = false }
            EpisodesOverlayDrawer(
                tmdbId = tmdbId,
                seasons = seasons,
                episodes = episodes,
                selectedSeason = seasonNumber ?: 1,
                selectedEpisode = episodeNumber ?: 1,
                historyMap = historyMap,
                onSelectSeason = onSelectSeason,
                onSelectEpisode = { epNum ->
                    onSelectEpisode(epNum)
                    showEpisodesDrawer = false
                },
                onClose = { showEpisodesDrawer = false },
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun Server1ExoPlayerSurface(
    title: String,
    posterUrl: String?,
    mediaType: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    streams: List<DirectStream>,
    allStreamCount: Int,
    selectedStreamIndex: Int,
    activeStream: DirectStream?,
    isSearchingStreams: Boolean,
    streamError: String?,
    startAtSeconds: Double,
    fallbackDurationSeconds: Double,
    isFullscreen: Boolean,
    hasNextEpisode: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenEpisodes: () -> Unit,
    onNextEpisode: () -> Unit,
    onPlaybackStarted: () -> Unit,
    onAutoAdvanceStream: (codecError: Boolean) -> Boolean,
    onRetrySearch: () -> Unit,
    onDeepDubbedSearch: () -> Unit,
    onSwitchToServer2: () -> Unit,
    onSaveProgress: (Double, Double) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var aspect21x9 by rememberSaveable { mutableStateOf(false) }
    var zoomFill by rememberSaveable { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var controlsVisible by remember { mutableStateOf(true) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var currentPositionMs by remember { mutableLongStateOf((startAtSeconds * 1000).toLong()) }
    var durationMs by remember { mutableLongStateOf((fallbackDurationSeconds * 1000).toLong()) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var videoWidth by remember { mutableIntStateOf(1920) }
    var videoHeight by remember { mutableIntStateOf(1080) }
    var isPlayerReleased by remember { mutableStateOf(false) }

    var pendingSeekMs by remember { mutableLongStateOf((startAtSeconds * 1000).toLong().coerceAtLeast(0L)) }
    var appliedInitialSeekForUrl by remember { mutableStateOf<String?>(null) }
    var forceMimeOverrideForUrl by remember { mutableStateOf<Pair<String, String?>?>(null) }

    val okHttpClient = remember { SharedPlayerHttpClient.client }

    val exoPlayer = remember(context) {
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setMaxVideoSize(1920, 1080)
                    .setExceedVideoConstraintsIfNecessary(true)
                    .setExceedRendererCapabilitiesIfNecessary(false)
                    .build()
            )
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 28_000, 1_500, 3_000)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
    }

    LaunchedEffect(startAtSeconds) {
        if (startAtSeconds > 0 && currentPositionMs == 0L) {
            pendingSeekMs = (startAtSeconds * 1000).toLong()
        }
    }

    LaunchedEffect(activeStream?.url) {
        if (forceMimeOverrideForUrl?.first != activeStream?.url) {
            forceMimeOverrideForUrl = null
        }
    }

    LaunchedEffect(activeStream?.url, forceMimeOverrideForUrl) {
        if (isPlayerReleased) return@LaunchedEffect
        val stream = activeStream ?: return@LaunchedEffect
        runCatching {
            if (exoPlayer.currentPosition > 2000L) {
                pendingSeekMs = exoPlayer.currentPosition
            }
            appliedInitialSeekForUrl = null
            isBuffering = true

            val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
                .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
            if (!stream.referer.isNullOrBlank()) {
                dataSourceFactory.setDefaultRequestProperties(mapOf("Referer" to stream.referer))
            }

            val override = forceMimeOverrideForUrl
            val targetMimeType = if (override != null && override.first == stream.url) {
                override.second
            } else when {
                stream.isDash -> MimeTypes.APPLICATION_MPD
                stream.isHls -> MimeTypes.APPLICATION_M3U8
                else -> null
            }

            val mediaItemBuilder = MediaItem.Builder().setUri(stream.url)
            if (!targetMimeType.isNullOrBlank()) {
                mediaItemBuilder.setMimeType(targetMimeType)
            }
            val mediaSource = DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(mediaItemBuilder.build())
            exoPlayer.setMediaSource(mediaSource)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer, activeStream?.url) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (isPlayerReleased) return
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    onPlaybackStarted()
                    val dur = exoPlayer.duration
                    if (dur > 0) durationMs = dur
                    val currentUrl = activeStream?.url
                    if (currentUrl != null && appliedInitialSeekForUrl != currentUrl) {
                        appliedInitialSeekForUrl = currentUrl
                        if (pendingSeekMs > 2000L && (dur <= 0 || pendingSeekMs < dur - 5000L)) {
                            exoPlayer.seekTo(pendingSeekMs)
                        }
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                if (isPlayerReleased) return
                isPlaying = playing
                if (playing) {
                    onPlaybackStarted()
                } else if (exoPlayer.currentPosition > 3000L) {
                    val durSec = (if (exoPlayer.duration > 0) exoPlayer.duration else durationMs) / 1000.0
                    onSaveProgress(exoPlayer.currentPosition / 1000.0, durSec)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (isPlayerReleased) return
                if (exoPlayer.currentPosition > 2000L) {
                    pendingSeekMs = exoPlayer.currentPosition
                }
                val stream = activeStream
                val isCodecError = error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    generateSequence<Throwable>(error) { it.cause }.any {
                        it is android.media.MediaCodec.CodecException
                    }
                val isUnrecognized = generateSequence<Throwable>(error) { it.cause }
                    .any { it is UnrecognizedInputFormatException }
                val alreadyRetriedUrl = forceMimeOverrideForUrl?.first == stream?.url
                if (stream != null && !alreadyRetriedUrl && !isCodecError) {
                    if (isUnrecognized && !stream.isHls && !stream.isDash) {
                        forceMimeOverrideForUrl = stream.url to MimeTypes.APPLICATION_M3U8
                        return
                    } else if ((stream.isHls && !stream.url.contains(".m3u8", ignoreCase = true)) ||
                        (stream.isDash && !stream.url.contains(".mpd", ignoreCase = true))
                    ) {
                        forceMimeOverrideForUrl = stream.url to null
                        return
                    }
                }
                if (!onAutoAdvanceStream(isCodecError)) {
                    isBuffering = false
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(isPlaying, activeStream?.url) {
        var tick = 0
        while (!isPlayerReleased) {
            delay(1000L)
            if (isPlayerReleased) break
            runCatching {
                if (!isScrubbing) {
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val dur = exoPlayer.duration.takeIf { it > 0 } ?: durationMs
                    currentPositionMs = pos
                    durationMs = dur
                }
                if (isPlaying) {
                    tick++
                    if (tick % 5 == 0) {
                        val posSec = exoPlayer.currentPosition / 1000.0
                        val durSec = (exoPlayer.duration.takeIf { it > 0 } ?: durationMs) / 1000.0
                        if (posSec > 2.0) {
                            onSaveProgress(posSec, durSec)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(isPlaying, controlsVisible) {
        if (isPlaying && controlsVisible) {
            delay(5000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(750L)
            seekFeedback = null
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && !isPlayerReleased) {
                runCatching {
                    if (exoPlayer.currentPosition > 2000L) {
                        val durSec = (exoPlayer.duration.takeIf { it > 0 } ?: durationMs) / 1000.0
                        onSaveProgress(exoPlayer.currentPosition / 1000.0, durSec)
                    }
                    exoPlayer.pause()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            isPlayerReleased = true
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                if (exoPlayer.currentPosition > 2000L) {
                    val durSec = (exoPlayer.duration.takeIf { it > 0 } ?: durationMs) / 1000.0
                    onSaveProgress(exoPlayer.currentPosition / 1000.0, durSec)
                }
                exoPlayer.release()
            }
        }
    }

    val aspectRatioValue = if (aspect21x9) 21f / 9f else 16f / 9f
    val containerModifier = if (isFullscreen) {
        Modifier.fillMaxSize().clipToBounds()
    } else {
        Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatioValue)
            .clip(RoundedCornerShape(20.dp))
            .clipToBounds()
            .border(1.dp, GlassBorderHighlight, RoundedCornerShape(20.dp))
    }

    BoxWithConstraints(
        modifier = containerModifier
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        controlsVisible = if (!isPlaying) true else !controlsVisible
                    },
                    onDoubleTap = { offset ->
                        if (isPlayerReleased) return@detectTapGestures
                        val third = size.width / 3f
                        runCatching {
                            when {
                                offset.x < third -> {
                                    val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                    exoPlayer.seekTo(target)
                                    seekFeedback = "-10s"
                                }
                                offset.x > third * 2f -> {
                                    val maxDur = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                                    val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                                    exoPlayer.seekTo(target)
                                    seekFeedback = "+10s"
                                }
                                else -> {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                }
                            }
                        }
                        controlsVisible = true
                    },
                )
            },
    ) {
        val containerAspect = if (maxHeight > 0.dp) maxWidth.value / maxHeight.value else 16f / 9f
        val streamAspect = if (videoHeight > 0) videoWidth.toFloat() / videoHeight.toFloat() else (16f / 9f)
        val effectiveZoomFill = aspect21x9 || zoomFill

        // In 21:9 Cinema mode, eliminate 2.39:1 / letterboxed ~2mm top & bottom hairlines completely!
        val targetVideoScale = when {
            aspect21x9 && !isFullscreen -> 1.09f
            aspect21x9 && isFullscreen -> if (containerAspect < 2.02f) 1.24f else 1.09f
            zoomFill -> if (streamAspect > containerAspect * 1.02f) 1.07f else 1.05f
            else -> 1.0f
        }
        val animatedScale by animateFloatAsState(
            targetValue = targetVideoScale,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "videoCinemaScale",
        )

        if (activeStream != null) {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.cine_player_view, null, false) as PlayerView).apply {
                        useController = false
                        keepScreenOn = true
                        player = exoPlayer
                        resizeMode = if (effectiveZoomFill) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    }
                },
                update = { playerView ->
                    if (playerView.player !== exoPlayer) playerView.player = exoPlayer
                    playerView.resizeMode = if (effectiveZoomFill) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                    },
            )
        } else if (posterUrl != null) {
            AsyncImage(
                model = posterUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.68f))
            )
        }

        // Double-tap seek feedback Liquid Glass pill
        AnimatedVisibility(
            visible = seekFeedback != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            GlassContainer(shape = CircleShape, redAccent = true) {
                Text(
                    text = seekFeedback ?: "",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                )
            }
        }

        // Searching / Error state
        if ((activeStream == null && isSearchingStreams) || (streamError != null && !isSearchingStreams)) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isSearchingStreams) {
                    CircularProgressIndicator(color = CrimsonPrimary, strokeWidth = 3.dp)
                    Text(
                        text = "Buscando fontes de reprodução...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                    )
                } else if (streamError != null) {
                    Text(
                        text = streamError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onRetrySearch,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = CircleShape,
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Tentar")
                        }
                        GlassPillButton(onClick = onSwitchToServer2) {
                            Text("Servidor 2", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                        if (allStreamCount > 0) {
                            GlassPillButton(onClick = onOpenSources) {
                                Text("Fontes ($allStreamCount)", color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        } else if (isBuffering && activeStream != null) {
            CircularProgressIndicator(
                color = CrimsonPrimary,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Liquid Glass Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && activeStream != null && streamError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.18f),
                                Color.Black.copy(alpha = 0.88f),
                            )
                        )
                    )
                    .then(if (isFullscreen) Modifier.safeDrawingPadding() else Modifier)
                    .padding(horizontal = if (isFullscreen) 18.dp else 12.dp, vertical = if (isFullscreen) 12.dp else 10.dp),
            ) {
                // Top Bar: (Optional Back to Portrait in Fullscreen) + Title + PT-BR/Quality Badges + Episodes / Sources / Mute
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (isFullscreen) {
                        PlayerGlassOrbButton(
                            onClick = onToggleFullscreen,
                            size = 44.dp,
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .testTag("fullscreen_back_portrait_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar ao modo retrato",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val fullTitle = if (mediaType == "tv" && seasonNumber != null && episodeNumber != null) {
                            "$title · T$seasonNumber:E$episodeNumber"
                        } else {
                            title
                        }
                        Text(
                            text = fullTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        activeStream?.let { stream ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (stream.isDubbed) DubbedGreen.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.12f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (stream.isDubbed) DubbedGreen.copy(alpha = 0.6f) else GlassBorderHighlight,
                                    ),
                                ) {
                                    Text(
                                        text = if (stream.isDubbed) "DUBLADO" else "FONTE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (stream.isDubbed) DubbedGreen else Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, GlassBorderHighlight),
                                ) {
                                    Text(
                                        text = "${stream.quality} · ${stream.provider}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                if (stream.isHls) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF06B6D4).copy(alpha = 0.2f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = Color(0xFF67E8F9), modifier = Modifier.size(11.dp))
                                            Text("HLS", style = MaterialTheme.typography.labelSmall, color = Color(0xFF67E8F9))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isFullscreen && mediaType == "tv") {
                            GlassPillButton(
                                onClick = onOpenEpisodes,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                modifier = Modifier.testTag("landscape_episodes_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(15.dp))
                                    Text("Episódios", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }
                        }
                        if (isFullscreen && hasNextEpisode) {
                            GlassPillButton(
                                onClick = onNextEpisode,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(Icons.Filled.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("Próx. Ep", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }
                        }
                        GlassPillButton(
                            onClick = onOpenSources,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            modifier = Modifier.testTag("open_streams_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.List,
                                    contentDescription = "Fontes",
                                    tint = CrimsonPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Fontes ($allStreamCount)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                            }
                        }
                        PlayerGlassOrbButton(
                            onClick = {
                                isMuted = !isMuted
                                exoPlayer.volume = if (isMuted) 0f else 1f
                            },
                            size = 38.dp,
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Ativar som" else "Silenciar",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Center Liquid Glass Transport Controls (matches .player-glass-control + .player-glass-control-main)
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isFullscreen) 32.dp else 22.dp),
                ) {
                    PlayerGlassOrbButton(
                        onClick = {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(target)
                        },
                        size = if (isFullscreen) 56.dp else 48.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Replay10,
                            contentDescription = "Voltar 10 segundos",
                            tint = Color.White,
                            modifier = Modifier.size(if (isFullscreen) 28.dp else 24.dp),
                        )
                    }

                    PlayerGlassOrbButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        size = if (isFullscreen) 76.dp else 64.dp,
                        isMain = true,
                        modifier = Modifier.testTag("player_play_pause_button"),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                            tint = Color.White,
                            modifier = Modifier.size(if (isFullscreen) 38.dp else 34.dp),
                        )
                    }

                    PlayerGlassOrbButton(
                        onClick = {
                            val maxDur = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                            val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                            exoPlayer.seekTo(target)
                        },
                        size = if (isFullscreen) 56.dp else 48.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forward10,
                            contentDescription = "Avançar 10 segundos",
                            tint = Color.White,
                            modifier = Modifier.size(if (isFullscreen) 28.dp else 24.dp),
                        )
                    }
                }

                // Bottom Liquid Glass Timeline + Fit / Aspect / Fullscreen
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    val safeDuration = durationMs.coerceAtLeast(1L)
                    val sliderPos = if (isScrubbing) {
                        scrubFraction
                    } else {
                        (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    }

                    Slider(
                        value = sliderPos,
                        onValueChange = { fraction ->
                            isScrubbing = true
                            scrubFraction = fraction
                        },
                        onValueChangeFinished = {
                            val targetMs = (scrubFraction * safeDuration).toLong()
                            exoPlayer.seekTo(targetMs)
                            currentPositionMs = targetMs
                            isScrubbing = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = CrimsonPrimary,
                            activeTrackColor = CrimsonPrimary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val displayPosSec = if (isScrubbing) {
                            (scrubFraction * safeDuration) / 1000.0
                        } else {
                            currentPositionMs / 1000.0
                        }
                        GlassContainer(shape = CircleShape) {
                            Text(
                                text = "${formatSeconds(displayPosSec)} / ${formatSeconds(safeDuration / 1000.0)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GlassPillButton(
                                onClick = {
                                    zoomFill = !zoomFill
                                    if (!zoomFill) aspect21x9 = false
                                },
                                selected = zoomFill && !aspect21x9,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("zoom_fill_toggle_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FitScreen,
                                        contentDescription = "Ajuste de tela",
                                        tint = if (zoomFill) Color.White else CrimsonPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = if (zoomFill) "Preencher" else "Ajustar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }

                            GlassPillButton(
                                onClick = {
                                    aspect21x9 = !aspect21x9
                                    zoomFill = aspect21x9
                                },
                                selected = aspect21x9,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("aspect_ratio_toggle_button"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AspectRatio,
                                        contentDescription = "Alternar proporção 16:9 ou 21:9",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = if (aspect21x9) "21:9" else "16:9",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }

                            PlayerGlassOrbButton(
                                onClick = onToggleFullscreen,
                                size = 48.dp,
                                modifier = Modifier.testTag("fullscreen_toggle_button"),
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = if (isFullscreen) "Sair da tela cheia" else "Tela cheia",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun Server2WebViewSurface(
    title: String,
    embedUrl: String,
    mediaType: String,
    seasonNumber: Int?,
    episodeNumber: Int?,
    isFullscreen: Boolean,
    hasNextEpisode: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenEpisodes: () -> Unit,
    onNextEpisode: () -> Unit,
    onSwitchToServer1: () -> Unit,
    onShowCustomView: (View?, WebChromeClient.CustomViewCallback?) -> Unit,
    onHideCustomView: () -> Unit,
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var blockedAdsCount by remember { mutableIntStateOf(0) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var lastLoadedKey by remember { mutableStateOf("") }
    var overlayVisible by remember { mutableStateOf(true) }
    var isLoadingPage by remember { mutableStateOf(true) }

    LaunchedEffect(isFullscreen, overlayVisible) {
        if (isFullscreen && overlayVisible) {
            delay(5000L)
            overlayVisible = false
        }
    }

    val containerModifier = if (isFullscreen) {
        Modifier.fillMaxSize().clipToBounds()
    } else {
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, GlassBorderHighlight, RoundedCornerShape(20.dp))
    }

    Box(
        modifier = containerModifier.background(Color.Black),
    ) {
        val currentLoadKey = "$embedUrl#$reloadNonce"

        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        setSupportMultipleWindows(false)
                        javaScriptCanOpenWindowsAutomatically = false
                        userAgentString = userAgentString
                            ?.replace("; wv", "")
                            ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            mainHandler.post { isLoadingPage = true }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            mainHandler.post { isLoadingPage = false }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: WebRenderProcessGoneDetail?,
                        ): Boolean {
                            mainHandler.post { reloadNonce++ }
                            return true
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val reqUrl = request?.url ?: return false
                            val scheme = reqUrl.scheme?.lowercase().orEmpty()
                            if (scheme !in setOf("http", "https", "about")) {
                                mainHandler.post { blockedAdsCount++ }
                                return true
                            }
                            val urlStr = reqUrl.toString()
                            val host = reqUrl.host?.lowercase().orEmpty()

                            // Allow only our wrapper host for main frame; block all top-level hijacks/redirects!
                            if (request.isForMainFrame) {
                                if (urlStr == "about:blank" || host == "cineplus.app") {
                                    return false
                                }
                                mainHandler.post { blockedAdsCount++ }
                                return true
                            }

                            // Block any ad/popup/betting/redirect URL in subframes
                            if (isBlockedAdUrl(host, urlStr)) {
                                mainHandler.post { blockedAdsCount++ }
                                return true
                            }
                            return false
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): WebResourceResponse? {
                            val reqUrl = request?.url ?: return null
                            val host = reqUrl.host?.lowercase().orEmpty()
                            val fullUrl = reqUrl.toString()
                            if (isBlockedAdUrl(host, fullUrl)) {
                                mainHandler.post { blockedAdsCount++ }
                                return emptyAdBlockResponse()
                            }
                            return null
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onCreateWindow(
                            view: WebView?,
                            isDialog: Boolean,
                            isUserGesture: Boolean,
                            resultMsg: Message?,
                        ): Boolean {
                            mainHandler.post { blockedAdsCount++ }
                            return false
                        }

                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            onShowCustomView(view, callback)
                        }

                        override fun onHideCustomView() {
                            onHideCustomView()
                        }
                    }

                    lastLoadedKey = currentLoadKey
                    isLoadingPage = true
                    loadDataWithBaseURL(
                        "https://cineplus.app/",
                        buildMyEmbedContainerHtml(embedUrl),
                        "text/html",
                        "utf-8",
                        null,
                    )
                }
            },
            update = { webView ->
                if (lastLoadedKey != currentLoadKey) {
                    lastLoadedKey = currentLoadKey
                    isLoadingPage = true
                    webView.loadDataWithBaseURL(
                        "https://cineplus.app/",
                        buildMyEmbedContainerHtml(embedUrl),
                        "text/html",
                        "utf-8",
                        null,
                    )
                }
            },
            onRelease = { webView ->
                runCatching {
                    webView.stopLoading()
                    webView.loadUrl("about:blank")
                    webView.clearHistory()
                    webView.removeAllViews()
                    webView.destroy()
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (isLoadingPage) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
            ) {
                GlassContainer(shape = CircleShape) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            color = CrimsonPrimary,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Carregando Servidor 2...",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Subtle tap trigger to reveal top controls in fullscreen
        if (isFullscreen && !overlayVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .fillMaxWidth()
                    .height(52.dp)
                    .clickable { overlayVisible = true },
            )
        }

        // Top Liquid Glass Toolbar for Servidor 2 (AdBlock counter + Reload + Episodes + Fullscreen)
        AnimatedVisibility(
            visible = !isFullscreen || overlayVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(if (isFullscreen) Modifier.safeDrawingPadding() else Modifier)
                .fillMaxWidth()
                .padding(horizontal = if (isFullscreen) 18.dp else 10.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, DubbedGreen.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = "Bloqueador de anúncios ativo",
                                tint = DubbedGreen,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (blockedAdsCount > 0) "AdBlock · $blockedAdsCount blq." else "AdBlock ativo",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }

                    if (isFullscreen) {
                        GlassContainer(shape = CircleShape) {
                            Text(
                                text = if (mediaType == "tv" && seasonNumber != null && episodeNumber != null) {
                                    "$title · T$seasonNumber:E$episodeNumber"
                                } else title,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 220.dp)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isFullscreen && mediaType == "tv") {
                        GlassPillButton(
                            onClick = {
                                overlayVisible = true
                                onOpenEpisodes()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(14.dp))
                                Text("Episódios", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                    if (isFullscreen && hasNextEpisode) {
                        GlassPillButton(
                            onClick = onNextEpisode,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(Icons.Filled.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("Próx. Ep", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                    }
                    if (isFullscreen) {
                        GlassPillButton(
                            onClick = onSwitchToServer1,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text("Servidor 1", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                    PlayerGlassOrbButton(
                        onClick = { reloadNonce++ },
                        size = 42.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Recarregar Servidor 2",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    PlayerGlassOrbButton(
                        onClick = onToggleFullscreen,
                        size = 48.dp,
                        modifier = Modifier.testTag("server2_fullscreen_toggle"),
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = if (isFullscreen) "Sair da tela cheia" else "Tela cheia",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamsOverlayDrawer(
    allStreams: List<DirectStream>,
    filteredStreams: List<DirectStream>,
    audioFilter: AudioFilter,
    selectedStreamIndex: Int,
    isSearching: Boolean,
    isFullscreen: Boolean,
    onSelectAudioFilter: (AudioFilter) -> Unit,
    onSelectStream: (Int) -> Unit,
    onDeepDubbedSearch: () -> Unit,
    onClose: () -> Unit,
) {
    val dubbedCount = remember(allStreams) { allStreams.count { it.isDubbed } }
    val subbedCount = remember(allStreams) { allStreams.count { !it.isDubbed } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .then(if (isFullscreen) Modifier.safeDrawingPadding() else Modifier)
            .clickable(onClick = onClose),
        contentAlignment = if (isFullscreen) Alignment.CenterEnd else Alignment.Center,
    ) {
        GlassContainer(
            strong = true,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .then(
                    if (isFullscreen) {
                        Modifier
                            .fillMaxHeight()
                            .widthIn(min = 320.dp, max = 420.dp)
                            .padding(12.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    }
                )
                .clickable(enabled = false) {},
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Fontes Disponíveis (${filteredStreams.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        GlassPillButton(
                            onClick = onDeepDubbedSearch,
                            selected = true,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Text(
                                    text = if (isSearching) "Buscando..." else "Recarregar fontes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Fechar", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AudioFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            AudioFilter.ALL -> allStreams.size
                            AudioFilter.DUBBED_PT_BR -> dubbedCount
                            AudioFilter.SUBBED -> subbedCount
                        }
                        GlassPillButton(
                            onClick = { onSelectAudioFilter(filter) },
                            selected = audioFilter == filter,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "${filter.label} ($count)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }
                }

                if (filteredStreams.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Nenhuma fonte marcada neste filtro.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        GlassPillButton(
                            onClick = { onSelectAudioFilter(AudioFilter.ALL) },
                            selected = true,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text("Ver Todas (${allStreams.size})", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = if (isFullscreen) 420.dp else 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(filteredStreams, key = { idx, s -> "${s.id}_$idx" }) { idx, stream ->
                            val selected = idx == selectedStreamIndex
                            GlassContainer(
                                redAccent = selected,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectStream(idx) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Surface(shape = RoundedCornerShape(5.dp), color = CrimsonPrimary) {
                                                Text(
                                                    text = stream.quality,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = if (stream.isDubbed) DubbedGreen.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.1f),
                                            ) {
                                                Text(
                                                    text = if (stream.isDubbed) "DUBLADO" else "OUTRO / LEG",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = if (stream.isDubbed) DubbedGreen else TextSecondary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = stream.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = stream.provider,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Selecionado",
                                            tint = CrimsonPrimary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodesOverlayDrawer(
    tmdbId: Int,
    seasons: List<Season>,
    episodes: List<Episode>,
    selectedSeason: Int,
    selectedEpisode: Int,
    historyMap: Map<String, WatchHistoryItem>,
    onSelectSeason: (Int) -> Unit,
    onSelectEpisode: (Int) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .safeDrawingPadding()
            .clickable(onClick = onClose),
        contentAlignment = Alignment.CenterEnd,
    ) {
        GlassContainer(
            strong = true,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(min = 320.dp, max = 440.dp)
                .padding(12.dp)
                .clickable(enabled = false) {},
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Temporadas e Episódios",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Fechar", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                if (seasons.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        seasons.forEach { season ->
                            GlassPillButton(
                                onClick = { onSelectSeason(season.seasonNumber) },
                                selected = selectedSeason == season.seasonNumber,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = season.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(episodes, key = { it.id }) { ep ->
                        val active = ep.episodeNumber == selectedEpisode
                        val hist = historyMap[
                            WatchHistoryRepository.historyId(
                                tmdbId = tmdbId,
                                type = "tv",
                                season = selectedSeason,
                                episode = ep.episodeNumber,
                            )
                        ]
                        GlassContainer(
                            redAccent = active,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectEpisode(ep.episodeNumber) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(96.dp)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ObsidianCard),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!ep.stillPath.isNullOrBlank()) {
                                        AsyncImage(
                                            model = CatalogRepository.imageUrl(ep.stillPath, "w500"),
                                            contentDescription = ep.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = TextMuted)
                                    }
                                    if (hist != null && hist.percentage > 1.0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .background(Color.White.copy(alpha = 0.25f)),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth((hist.percentage / 100.0).toFloat().coerceIn(0.02f, 1f))
                                                    .height(3.dp)
                                                    .background(CrimsonPrimary),
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${ep.episodeNumber}. ${ep.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = ep.overview.ifBlank { "Sinopse não disponível." },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildMyEmbedContainerHtml(embedUrl: String): String {
    val safeUrl = embedUrl
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
    return """
        <!DOCTYPE html>
        <html lang="pt-BR">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no, viewport-fit=cover" />
          <style>
            * { margin: 0; padding: 0; box-sizing: border-box; }
            html, body { width: 100%; height: 100%; background: #000; overflow: hidden; }
            iframe { position: fixed; inset: 0; width: 100%; height: 100%; border: 0; background: #000; }
          </style>
        </head>
        <body>
          <iframe
            src="$safeUrl"
            referrerpolicy="origin"
            allow="autoplay; encrypted-media; fullscreen; picture-in-picture"
            sandbox="allow-scripts allow-same-origin allow-presentation allow-forms"
            allowfullscreen
            webkitallowfullscreen
            mozallowfullscreen
            scrolling="no"
          ></iframe>
          <script>
            window.open = function() { return null; };
          </script>
        </body>
        </html>
    """.trimIndent()
}

private fun isBlockedAdUrl(host: String, fullUrl: String): Boolean {
    val h = host.lowercase()
    val u = fullUrl.lowercase()
    return AD_BLOCK_KEYWORDS.any { keyword -> h.contains(keyword) || u.contains(keyword) }
}

private fun emptyAdBlockResponse(): WebResourceResponse {
    return WebResourceResponse(
        "text/plain",
        "utf-8",
        200,
        "Blocked",
        mapOf("Access-Control-Allow-Origin" to "*"),
        ByteArrayInputStream(ByteArray(0)),
    )
}

private val AD_BLOCK_KEYWORDS = listOf(
    "mypopads",
    "developersone.com.br",
    "waust.at",
    "amung.us",
    "popads",
    "popcash",
    "propellerads",
    "propellerclick",
    "adsterra",
    "hilltopads",
    "acscdn",
    "monetag",
    "highperformanceformat",
    "profitablecpmrate",
    "doubleclick.net",
    "googlesyndication",
    "googleadservices",
    "adservice.google",
    "exoclick",
    "juicyads",
    "trafficjunky",
    "onclickalgo",
    "onclkds",
    "tsyndicate",
    "realsrv",
    "mc.yandex",
    "1xbet",
    "betano",
    "bet365",
    "sportingbet",
    "blaze.com",
    "tigrinho",
    "cassino",
    "casino",
    "investidor.blog",
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
