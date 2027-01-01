package app.malayalamtv.ui

import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Format
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import app.malayalamtv.Channel
import app.malayalamtv.ChannelStore
import app.malayalamtv.QUALITY_HIGH
import app.malayalamtv.QUALITY_LOW
import app.malayalamtv.QUALITY_MEDIUM
import app.malayalamtv.channelKey
import app.malayalamtv.LocalAppearance
import app.malayalamtv.RemoteButtons
import app.malayalamtv.findActivity
import app.malayalamtv.playbackAgents
import app.malayalamtv.rewriteUdpUrl
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

private data class TrackChoice(val groupIndex: Int, val trackIndex: Int, val label: String)
private data class QualityChoice(val groupIndex: Int, val trackIndex: Int, val height: Int, val bitrate: Int)
private data class PlayerCard(
    val id: String,
    val icon: ImageVector,
    val label: String,
    val selected: Boolean,
    val onClick: () -> Unit,
)

private val ASPECT_OPTIONS = listOf(
    0 to ("Fit" to "Show the full picture with black bars"),
    1 to ("Fill" to "Stretch the picture to the screen"),
    2 to ("Zoom" to "Crop the edges to fill the screen"),
)
private val ASPECT_LABELS = listOf("Fit", "Fill", "Zoom")
private val SLEEP_OPTIONS = listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 60 to "1 hour", 120 to "2 hours")

@OptIn(UnstableApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    channel: Channel,
    store: ChannelStore,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onNext: (() -> Unit)?,
    onPrevious: (() -> Unit)?,
    defaultAspect: Int,
    onAspectChanged: (Int) -> Unit,
    inline: Boolean = false,
    onEnterFullscreen: () -> Unit = {},
    onPlayingChanged: ((Boolean) -> Unit)? = null,
    onTogglePlayReady: (((() -> Unit)) -> Unit)? = null,
    onFailover: (Channel) -> Boolean = { false },
    /** Moves to the next channel in the list after the channel failed. True when it moved. */
    onAutoNext: ((Channel) -> Boolean)? = null,
    /** Called when the channel link failed for good, so the app can mark the channel as dead. */
    onDead: ((Channel) -> Unit)? = null,
    onHide: (() -> Unit)? = null,
    /** The channels OK → channel list offers over the playing channel. */
    playerChannels: List<Channel> = emptyList(),
    onPlayChannel: ((Channel) -> Unit)? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context.findActivity()

    // A udp:// or rtp:// link goes through the viewer's UDP proxy when one is set.
    val playUrl = remember(channel.url, store.udpProxy) { rewriteUdpUrl(channel.url, store.udpProxy) }

    // User agents to try, in order. Some servers reject one agent and accept another.
    val defaultAgent = store.defaultUserAgent
    val variants = remember(channel.url, channel.userAgent, defaultAgent) {
        playbackAgents(channel.userAgent, defaultAgent)
    }
    var tryIndex by remember(channel.url) { mutableIntStateOf(0) }
    var reload by remember(channel.url) { mutableIntStateOf(0) }
    // True after the channel's own link got its one more try.
    var ownRetried by remember(channel.url) { mutableStateOf(false) }
    // Goes up to start the retry after a short wait.
    var retryWait by remember(channel.url) { mutableIntStateOf(0) }

    val httpClient = remember(channel.url) {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val variant = tryIndex.coerceIn(0, variants.lastIndex)
    // The video quality follows the network speed measured on app open. "Always highest quality" wins.
    val qualityTier = if (store.alwaysHighestQuality) QUALITY_HIGH else store.networkQualityTier
    val player = remember(playUrl, variant, reload, qualityTier) {
        val headers = LinkedHashMap<String, String>()
        channel.headers.forEach { (k, v) -> if (!k.equals("User-Agent", ignoreCase = true)) headers[k] = v }
        if (!channel.referrer.isNullOrBlank() && headers.keys.none { it.equals("Referer", ignoreCase = true) }) {
            headers["Referer"] = channel.referrer
        }
        val dataSource = OkHttpDataSource.Factory(httpClient)
            .setUserAgent(variants[variant])
            .setDefaultRequestProperties(headers)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSource)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(8))
        val renderers = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .apply {
                if (store.preferSoftwareVideo) {
                    setMediaCodecSelector(object : androidx.media3.exoplayer.mediacodec.MediaCodecSelector {
                        override fun getDecoderInfos(
                            mimeType: String,
                            requiresSecureDecoder: Boolean,
                            requiresTunnelingDecoder: Boolean,
                        ): List<androidx.media3.exoplayer.mediacodec.MediaCodecInfo> =
                            androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT
                                .getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
                                .sortedBy { if (it.softwareOnly) 0 else 1 }
                    })
                }
            }
        val buffer = when (store.bufferPreset.coerceIn(0, 3)) {
            0 -> listOf(5_000, 20_000, 750, 2_000)
            1 -> listOf(15_000, 40_000, 1_500, 3_000)
            3 -> listOf(60_000, 180_000, 4_000, 8_000)
            else -> listOf(30_000, 90_000, 2_500, 5_000)
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(buffer[0], buffer[1], buffer[2], buffer[3])
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val trackSelector = DefaultTrackSelector(context).apply {
            // A lower-quality version of the channel's master link plays on a slow network,
            // for example 720p instead of the Full HD 1080p picture.
            when (qualityTier) {
                QUALITY_LOW -> setParameters(buildUponParameters().setMaxVideoSize(854, 480))
                QUALITY_MEDIUM -> setParameters(buildUponParameters().setMaxVideoSize(1280, 720))
            }
        }
        ExoPlayer.Builder(context, renderers)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                setMediaItem(
                    MediaItem.Builder()
                        .setUri(playUrl)
                        .setLiveConfiguration(
                            MediaItem.LiveConfiguration.Builder()
                                .setMinPlaybackSpeed(1f)
                                .setMaxPlaybackSpeed(1f)
                                .build()
                        )
                        .build()
                )
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setForceHighestSupportedBitrate(store.alwaysHighestQuality)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                playWhenReady = true
                prepare()
            }
    }

    var playing by remember(player) { mutableStateOf(true) }
    var buffering by remember(player) { mutableStateOf(true) }
    var error by remember(player) { mutableStateOf<String?>(null) }
    // The error text to show when the app can not move to another channel.
    var failureMessage by remember(player) { mutableStateOf("") }
    // True while the app moves on to the next channel after a channel failed.
    var recovering by remember(player) { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var ticks by remember { mutableIntStateOf(0) }
    var aspect by remember(channel.url) {
        mutableIntStateOf(store.channelAspect(channel.url) ?: defaultAspect.coerceIn(0, 2))
    }
    var ownAspect by remember(channel.url) { mutableStateOf(store.channelAspect(channel.url) != null) }
    var audioLabel by remember(player) { mutableStateOf<String?>(null) }
    var audioAuto by remember(player) { mutableStateOf(true) }

    // Swipe indicator: -1 = brightness, 1 = volume, with the level from 0 to 1.
    val touchDevice = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) }
    // On a TV the viewer uses the remote, so the bottom control bar is not shown.
    val isTv = !touchDevice
    val isPortrait = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT
    var sideLevel by remember { mutableStateOf<Pair<Int, Float>?>(null) }
    LaunchedEffect(sideLevel) {
        if (sideLevel != null) {
            delay(1500)
            sideLevel = null
        }
    }
    // The app's own brightness value ends when the player leaves the screen.
    DisposableEffect(Unit) {
        onDispose {
            val a = context.findActivity()
            if (a != null && a.window.attributes.screenBrightness >= 0f) {
                a.window.attributes = a.window.attributes.apply { screenBrightness = -1f }
            }
        }
    }
    var subtitleLabel by remember(player) { mutableStateOf("Off") }
    var qualityLabel by remember(player) { mutableStateOf("Auto") }
    var tracksVersion by remember(player) { mutableIntStateOf(0) }
    var videoHeight by remember(player) { mutableIntStateOf(0) }
    var firstFrame by remember(player) { mutableStateOf(false) }
    var subsApplied by remember(player) { mutableStateOf(false) }
    var refreshApplied by remember(player) { mutableStateOf(false) }
    // True from channel switch until the first picture is on screen.
    val loadingChannel = !firstFrame && error == null && !recovering

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onRenderedFirstFrame() {
                firstFrame = true
            }

            override fun onPlayerError(e: PlaybackException) {
                buffering = false
                if (tryIndex < variants.lastIndex) {
                    // Try the same link again with the next User-Agent.
                    tryIndex += 1
                } else if (!ownRetried) {
                    // Try the channel's own link from the start once more after a short wait.
                    ownRetried = true
                    buffering = true
                    retryWait += 1
                } else if (!onFailover(channel)) {
                    val blocked = e.errorCodeName.contains("HTTP", ignoreCase = true)
                    val message = if (blocked) {
                        "This channel is blocked in your region or offline (${e.errorCodeName}). Press Retry or pick another channel."
                    } else {
                        "This channel could not be played (${e.errorCodeName}). It may be offline. Press Retry or pick another channel."
                    }
                    if (onAutoNext != null && store.autoNextOnFailure) {
                        failureMessage = message
                        recovering = true
                    } else {
                        onDead?.invoke(channel)
                        error = message
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                tracksVersion++
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) videoHeight = videoSize.height
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Restart a channel that stays loading for too long.
    val stuckSeconds = store.restartStuckSeconds
    LaunchedEffect(player, buffering, error) {
        if (buffering && error == null && stuckSeconds > 0) {
            delay(stuckSeconds * 1000L)
            if (error == null) {
                tryIndex = 0
                ownRetried = false
                reload += 1
            }
        }
    }

    // The last User-Agent failed: try the channel's own link from the start once more.
    LaunchedEffect(retryWait) {
        if (retryWait == 0) return@LaunchedEffect
        delay(2000)
        tryIndex = 0
        reload += 1
    }

    // The channel still failed: move to the next channel in the list, or show the error.
    LaunchedEffect(recovering) {
        if (!recovering) return@LaunchedEffect
        delay(2000)
        val moved = onAutoNext?.invoke(channel) == true
        if (!moved) {
            recovering = false
            error = failureMessage
        }
    }

    fun audioCandidates(): List<Triple<Int, Int, Format>> {
        val out = ArrayList<Triple<Int, Int, Format>>()
        player.currentTracks.groups.forEachIndexed { gi, g ->
            if (g.type == C.TRACK_TYPE_AUDIO) {
                for (ti in 0 until g.length) out.add(Triple(gi, ti, g.getTrackFormat(ti)))
            }
        }
        return out
    }

    // Audio language and surround sound for all channels: pick the matching sound track while on Auto.
    LaunchedEffect(tracksVersion, audioAuto) {
        if (!audioAuto) return@LaunchedEffect
        val candidates = audioCandidates()
        if (candidates.isEmpty()) return@LaunchedEffect
        val selected = candidates.firstOrNull { (gi, ti, _) -> player.currentTracks.groups[gi].isTrackSelected(ti) }
        var pick = selected
        val lang = store.preferredAudioLanguage
        if (lang != null) {
            val match = candidates.firstOrNull { (_, _, f) -> f.language?.startsWith(lang, ignoreCase = true) == true }
            if (match != null) pick = match
        }
        if (store.preferSurround) {
            val best = candidates.maxByOrNull { it.third.channelCount }
            if (best != null && (pick == null || best.third.channelCount > pick.third.channelCount)) pick = best
        }
        if (pick != null && pick !== selected) {
            val builder = player.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            val group = player.currentTracks.groups[pick.first]
            builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, pick.second))
            player.trackSelectionParameters = builder.build()
        }
    }

    // Subtitles for all channels, or only for English sound. Decided once when the streams are loaded.
    LaunchedEffect(tracksVersion) {
        if (subsApplied || tracksVersion == 0) return@LaunchedEffect
        val audios = audioCandidates()
        val texts = ArrayList<Triple<Int, Int, Format>>()
        player.currentTracks.groups.forEachIndexed { gi, g ->
            if (g.type == C.TRACK_TYPE_TEXT) {
                for (ti in 0 until g.length) texts.add(Triple(gi, ti, g.getTrackFormat(ti)))
            }
        }
        if (audios.isEmpty() && texts.isEmpty()) return@LaunchedEffect
        val audioLang = player.currentTracks.groups.withIndex().firstOrNull { (_, g) ->
            g.type == C.TRACK_TYPE_AUDIO && (0 until g.length).any { g.isTrackSelected(it) }
        }?.let { (_, g) -> (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it).language } }
        val want = store.subtitlesForAll || (store.englishSubtitles && audioLang?.startsWith("en", ignoreCase = true) == true)
        if (want && subtitleLabel == "Off" && texts.isNotEmpty()) {
            val pick = texts.firstOrNull { (_, _, f) -> audioLang != null && f.language?.equals(audioLang, ignoreCase = true) == true } ?: texts.first()
            val builder = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            val group = player.currentTracks.groups[pick.first]
            builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, pick.second))
            player.trackSelectionParameters = builder.build()
            val f = pick.third
            subtitleLabel = f.label?.takeIf { it.isNotBlank() }
                ?: f.language?.takeIf { it.isNotBlank() && !it.equals("und", true) }
                ?: "On"
        }
        subsApplied = true
    }

    // Match the screen refresh rate to the video frame rate.
    LaunchedEffect(tracksVersion) {
        if (!store.matchRefreshRate || refreshApplied) return@LaunchedEffect
        var rate = 0f
        player.currentTracks.groups.forEach { g ->
            if (g.type == C.TRACK_TYPE_VIDEO) {
                for (i in 0 until g.length) if (g.isTrackSelected(i)) rate = g.getTrackFormat(i).frameRate
            }
        }
        if (rate <= 0f) return@LaunchedEffect
        refreshApplied = true
        val act = activity ?: return@LaunchedEffect
        runCatching {
            @Suppress("DEPRECATION")
            val modes = act.windowManager.defaultDisplay.supportedModes
            val best = modes.filter { it.refreshRate >= 20f }
                .minByOrNull { abs(it.refreshRate - rate) } ?: return@runCatching
            act.window.attributes = act.window.attributes.apply { preferredDisplayModeId = best.modeId }
        }
    }

    // Reset the refresh rate choice when the player closes.
    DisposableEffect(Unit) {
        onDispose {
            val act = context.findActivity() ?: return@onDispose
            runCatching {
                act.window.attributes = act.window.attributes.apply { preferredDisplayModeId = 0 }
            }
        }
    }

    // Clock for the info bar.
    var clockText by remember { mutableStateOf("") }
    LaunchedEffect(showControls) {
        if (!showControls) return@LaunchedEffect
        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockText = format.format(Date())
            delay(10_000)
        }
    }

    // Sleep timer state is kept per channel.
    var sleepEndsAt by remember(channel.url) { mutableLongStateOf(0L) }
    var sleepLeft by remember(channel.url) { mutableStateOf("") }
    var sleepMinutes by remember(channel.url) { mutableIntStateOf(0) }

    // Show the top banner each time a new channel starts.
    LaunchedEffect(channel.url) { showControls = true }

    // Hide the controls after the chosen time from the last interaction.
    val hideMs = store.bannerTimeoutSeconds.coerceIn(2, 30) * 1000L
    // The top banner stays up while a channel loads, then hides after the chosen time.
    LaunchedEffect(showControls, dialog, ticks, hideMs, loadingChannel) {
        if (showControls && dialog == null && !loadingChannel) {
            delay(hideMs)
            showControls = false
        }
    }

    // Sleep timer: show the time left, then pause and leave the player.
    LaunchedEffect(sleepEndsAt) {
        if (sleepEndsAt <= 0L) {
            sleepLeft = ""
            return@LaunchedEffect
        }
        while (true) {
            val left = sleepEndsAt - System.currentTimeMillis()
            if (left <= 0L) {
                player.pause()
                playing = false
                sleepEndsAt = 0L
                sleepMinutes = 0
                onBack()
                break
            }
            val totalSeconds = left / 1000
            sleepLeft = "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
            delay(500)
        }
    }

    DisposableEffect(view, inline) {
        view.keepScreenOn = true
        val window = activity?.window
        if (window != null && !inline) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            view.keepScreenOn = false
            if (window != null && !inline) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler(enabled = dialog == null, onBack = onBack)

    fun trackChoices(type: Int): List<TrackChoice> = buildList {
        player.currentTracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type == type) {
                for (trackIndex in 0 until group.length) {
                    val format = group.getTrackFormat(trackIndex)
                    val label = buildString {
                        format.label?.takeIf { it.isNotBlank() }?.let { append(it) }
                        format.language?.takeIf { it.isNotBlank() && !it.equals("und", true) }?.let { lang ->
                            if (isNotEmpty()) append(" · ")
                            append(lang)
                        }
                        if (isEmpty()) append("Track ${trackIndex + 1}")
                    }
                    add(TrackChoice(groupIndex, trackIndex, label))
                }
            }
        }
    }

    val audioTracks = remember(player, tracksVersion) { trackChoices(C.TRACK_TYPE_AUDIO) }
    val textTracks = remember(player, tracksVersion) { trackChoices(C.TRACK_TYPE_TEXT) }
    val qualities = remember(player, tracksVersion) {
        val all = ArrayList<QualityChoice>()
        player.currentTracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type == C.TRACK_TYPE_VIDEO) {
                for (trackIndex in 0 until group.length) {
                    val format = group.getTrackFormat(trackIndex)
                    if (format.height > 0) all.add(QualityChoice(groupIndex, trackIndex, format.height, format.bitrate))
                }
            }
        }
        all.groupBy { it.height }
            .mapNotNull { (_, list) -> list.maxByOrNull { it.bitrate } }
            .sortedByDescending { it.height }
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun selectQuality(height: Int?) {
        val builder = player.trackSelectionParameters.buildUpon()
        builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (height == null) {
            qualityLabel = "Auto"
        } else {
            val choice = qualities.firstOrNull { it.height == height } ?: return
            val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return
            builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
            qualityLabel = "${height}p"
        }
        player.trackSelectionParameters = builder.build()
    }

    fun selectAudio(choice: TrackChoice?) {
        val builder = player.trackSelectionParameters.buildUpon()
        builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        if (choice == null) {
            audioLabel = null
            audioAuto = true
        } else {
            val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return
            builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
            audioLabel = choice.label
            audioAuto = false
        }
        player.trackSelectionParameters = builder.build()
    }

    fun selectSubtitle(choice: TrackChoice?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (choice == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            subtitleLabel = "Off"
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return
            builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
            subtitleLabel = choice.label
        }
        player.trackSelectionParameters = builder.build()
    }

    fun touch() {
        showControls = true
        ticks++
    }

    LaunchedEffect(player) {
        onTogglePlayReady?.invoke { touch(); togglePlay() }
    }
    LaunchedEffect(playing) {
        onPlayingChanged?.invoke(playing)
    }

    val canPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    val rootFocus = remember { FocusRequester() }
    val cardFocus = remember { mutableMapOf<String, FocusRequester>() }

    // The player's control cards in the viewer's order (Settings → Remote control → Option cards).
    val allCards = listOfNotNull(
        if (onPrevious != null) PlayerCard("previous", Icons.Rounded.SkipPrevious, "Previous", false) { touch(); onPrevious() } else null,
        PlayerCard("playpause", if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", true) { touch(); togglePlay() },
        if (onNext != null) PlayerCard("next", Icons.Rounded.SkipNext, "Next", false) { touch(); onNext() } else null,
        PlayerCard("aspect", Icons.Rounded.AspectRatio, ASPECT_LABELS[aspect], false) { touch(); dialog = "aspect" },
        PlayerCard("quality", Icons.Rounded.HighQuality, qualityLabel, false) { touch(); dialog = "quality" },
        PlayerCard("audio", Icons.Rounded.Audiotrack, if (audioAuto) "Audio" else (audioLabel ?: "Audio"), false) { touch(); dialog = "audio" },
        PlayerCard("subtitles", Icons.Rounded.Subtitles, if (subtitleLabel == "Off") "Subtitles" else subtitleLabel, false) { touch(); dialog = "subs" },
        PlayerCard("sleep", Icons.Rounded.Timer, if (sleepMinutes > 0) "Sleep ${sleepMinutes}m" else "Sleep", sleepMinutes > 0) { touch(); dialog = "sleep" },
        PlayerCard("more", Icons.Rounded.MoreVert, "More", false) { touch(); dialog = "more" },
    )
    val hiddenCards = store.hiddenOptionCards
    val orderedCards = store.optionCards()
        .mapNotNull { id -> allCards.firstOrNull { it.id == id } }
        .filter { it.id !in hiddenCards }
        .ifEmpty { allCards }
    orderedCards.forEach { card -> cardFocus.getOrPut(card.id) { FocusRequester() } }

    // With the controls visible, focus the Play/Pause card. With the controls hidden,
    // keep focus on the player itself so the remote keys still reach it.
    LaunchedEffect(showControls, dialog, inline, orderedCards.map { it.id }) {
        if (dialog == null && !inline) {
            runCatching {
                if (showControls && !isTv) {
                    val target = cardFocus["playpause"] ?: cardFocus[orderedCards.first().id]
                    target?.requestFocus() ?: rootFocus.requestFocus()
                } else {
                    rootFocus.requestFocus()
                }
            }
        }
    }

    val resizeMode = when (aspect) {
        1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    fun goNext() {
        if (store.invertChannelKeys) onPrevious?.invoke() else onNext?.invoke()
    }

    fun goPrev() {
        if (store.invertChannelKeys) onNext?.invoke() else onPrevious?.invoke()
    }

    // A remote button given its own action in Settings → Remote control → Remote buttons.
    fun runRemoteAction(action: String): Boolean {
        when (action) {
            RemoteButtons.NOTHING -> return true
            RemoteButtons.OPTIONS -> { touch(); dialog = "more"; return true }
            RemoteButtons.INFO -> { touch(); return true }
            RemoteButtons.FAVORITE -> { touch(); onToggleFavorite(); return true }
            RemoteButtons.HIDE -> {
                if (onHide != null) { onHide(); return true }
                return false
            }
            RemoteButtons.NEXT -> {
                if (onNext != null) { onNext(); return true }
                return false
            }
            RemoteButtons.PREVIOUS -> {
                if (onPrevious != null) { onPrevious(); return true }
                return false
            }
            RemoteButtons.PLAY_PAUSE -> { togglePlay(); return true }
            RemoteButtons.RELOAD -> { tryIndex = 0; ownRetried = false; reload += 1; return true }
            RemoteButtons.ASPECT -> { touch(); dialog = "aspect"; return true }
            RemoteButtons.QUALITY -> { touch(); dialog = "quality"; return true }
            RemoteButtons.AUDIO -> { touch(); dialog = "audio"; return true }
            RemoteButtons.SUBTITLES -> { touch(); dialog = "subs"; return true }
            RemoteButtons.SLEEP -> { touch(); dialog = "sleep"; return true }
            RemoteButtons.PIP -> {
                if (canPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                    runCatching {
                        activity.enterPictureInPictureMode(
                            PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                        )
                    }
                    showControls = false
                    return true
                }
                return false
            }
            RemoteButtons.EXIT -> { onBack(); return true }
        }
        return false
    }

    val handleRootKey: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = { event ->
        if (event.type != KeyEventType.KeyDown) {
            false
        } else {
            val native = event.nativeKeyEvent
            val custom = store.remoteButtonActions()[native.keyCode]
            if (custom != null) {
                if (native.repeatCount == 0) runRemoteAction(custom)
                true
            } else when (native.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { togglePlay(); true }
                KeyEvent.KEYCODE_MEDIA_PLAY -> { player.play(); true }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> { player.pause(); true }
                KeyEvent.KEYCODE_MEDIA_NEXT -> {
                    if (store.mediaButtons) { onNext?.invoke(); true } else false
                }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                    if (store.mediaButtons) { onPrevious?.invoke(); true } else false
                }
                KeyEvent.KEYCODE_CHANNEL_UP -> {
                    if (store.invertChannelKeys) onPrevious?.invoke() else onNext?.invoke()
                    true
                }
                KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    if (store.invertChannelKeys) onNext?.invoke() else onPrevious?.invoke()
                    true
                }
                // On a TV there is no bottom bar to move through, so the arrow keys always work on the picture.
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (!showControls || isTv) {
                        // Up goes to the next channel while watching.
                        goNext()
                        touch()
                        true
                    } else false
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (!showControls || isTv) {
                        if (store.upDownZap) {
                            // "Up and Down: change channel".
                            goPrev()
                            touch()
                        } else {
                            // Up: next channel · Down: options.
                            touch()
                            dialog = "more"
                        }
                        true
                    } else false
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    if ((!showControls || isTv) && store.leftRightZap) { goPrev(); touch(); true }
                    else if (!showControls) { touch(); true }
                    else false
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    if ((!showControls || isTv) && store.leftRightZap) { goNext(); touch(); true }
                    else if (!showControls) { touch(); true }
                    else false
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    if (inline) {
                        if (!isPortrait) onEnterFullscreen() else touch()
                        true
                    } else if (native.repeatCount > 0) {
                        // A long press of OK always opens the player options.
                        touch()
                        dialog = "more"
                        true
                    } else {
                        when {
                            store.okOpensChannelList -> {
                                touch()
                                dialog = "channels"
                                true
                            }
                            store.okShowsInfo -> {
                                touch()
                                true
                            }
                            !showControls -> {
                                touch()
                                true
                            }
                            else -> false
                        }
                    }
                }
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
                    if (inline) {
                        if (!isPortrait) onEnterFullscreen() else touch()
                        true
                    } else if (!showControls) {
                        touch()
                        true
                    } else {
                        // Menu opens More options, which holds favorite and hide.
                        dialog = "more"
                        true
                    }
                }
                else -> false
            }
        }
    }

    Column(
        Modifier
            .then(if (inline) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
            .background(Color.Black),
    ) {
        Box(
            Modifier
                .then(if (inline) Modifier.fillMaxWidth().aspectRatio(16f / 9f) else Modifier.fillMaxSize().weight(1f))
                .background(Color.Black)
                .onPreviewKeyEvent(handleRootKey)
                .focusRequester(rootFocus)
                .focusable(),
        ) {
        val exo = player
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShutterBackgroundColor(Color.Black.toArgb())
                    setKeepContentOnPlayerReset(true)
                    setPlayer(exo)
                }
            },
            update = { playerView ->
                // Switch the picture to the new player when the channel or retry changes.
                if (playerView.player !== exo) playerView.setPlayer(exo)
                playerView.resizeMode = resizeMode
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val zoom = store.zoomPercent.coerceIn(100, 200) / 100f
                    scaleX = zoom
                    scaleY = zoom
                },
        )

        // Black screen while a new channel loads.
        if (store.blackOnSwitch && !firstFrame) {
            Box(Modifier.fillMaxSize().background(Color.Black))
        }

        // Tap the picture (or press OK on the remote) to show or hide the controls.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(inline) {
                    detectTapGestures {
                        if (inline && isPortrait) {
                            onEnterFullscreen()
                        } else if (showControls) {
                            showControls = false
                        } else {
                            touch()
                        }
                    }
                }
                .playerSideSwipes(touchDevice && store.touchSideGestures) { sideLevel = it },
        )

        // Small indicator for the swipe level: brightness on the left, volume on the right.
        sideLevel?.let { (zone, value) ->
            Row(
                Modifier
                    .align(if (zone < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 28.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (zone < 0) Icons.Rounded.Brightness6 else Icons.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "${if (zone < 0) "Brightness" else "Volume"} ${(value * 100).roundToInt()}%",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (buffering && error == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (store.loadingSpinner) {
                    CircularProgressIndicator(color = LocalAppearance.current.accent)
                }
                if (store.loadingSpinner) Spacer(Modifier.height(10.dp))
                Text("Buffering…", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
            }
        }

        if (error != null) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(channel.name, color = LocalAppearance.current.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(error.orEmpty(), color = Color.White, fontSize = 15.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FocusActionButton("Retry", onClick = {
                        tryIndex = 0
                        ownRetried = false
                        reload += 1
                    })
                    FocusActionButton("Go back", onClick = onBack)
                }
            }
        }

        if (recovering) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(channel.name, color = LocalAppearance.current.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("This channel could not be played. Trying the next channel…", color = Color.White, fontSize = 15.sp)
            }
        }

        if (inline && (showControls || loadingChannel)) {
            // Small player above the channel list: close it, or go full screen.
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = if (store.solidInfoBar) 1f else 0.55f))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close player",
                    onClick = onBack,
                )
                if (!channel.logo.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logo,
                        contentDescription = null,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.White.copy(alpha = 0.08f)),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.size(8.dp))
                }
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                )
                Surface(
                    onClick = onEnterFullscreen,
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = "Full screen",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }   // closes if (inline)

        if ((showControls || loadingChannel) && !inline) {
            // Top bar: channel name and actions. It shows while a channel loads.
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = if (store.solidInfoBar) 1f else 0.72f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = "Back to channel list",
                    onClick = onBack,
                )
                if (!channel.logo.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logo,
                        contentDescription = null,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.08f)),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.size(10.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = buildString {
                        if (loadingChannel) append("Loading…")
                        if (store.showPlaylistAndGroup && channel.group.isNotBlank()) {
                            if (isNotEmpty()) append("  ·  ")
                            append(channel.group)
                        }
                        val live = when {
                            !store.showStreamBadges -> null
                            videoHeight > 0 && qualityLabel == "Auto" -> "${videoHeight}p"
                            qualityLabel != "Auto" -> qualityLabel
                            else -> null
                        }
                        if (live != null) {
                            if (isNotEmpty()) append("  ·  ")
                            append(live)
                        }
                        if (sleepLeft.isNotEmpty()) {
                            if (isNotEmpty()) append("  ·  ")
                            append("Sleep in $sleepLeft")
                        }
                    }
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (store.showClock && clockText.isNotEmpty()) {
                    Text(
                        text = clockText,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
                FocusIconButton(
                    icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                    tint = if (isFavorite) LocalAppearance.current.accent else Color.White,
                    onClick = {
                        touch()
                        onToggleFavorite()
                    },
                )
            }

            // Bottom bar: every playback control, one press away. It is not shown on a TV.
            if (!isTv) Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = if (store.solidInfoBar) 1f else 0.78f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                orderedCards.forEachIndexed { index, card ->
                    ControlButton(
                        icon = card.icon,
                        label = card.label,
                        selected = card.selected,
                        modifier = Modifier
                            .focusRequester(cardFocus.getValue(card.id))
                            .onPreviewKeyEvent { e ->
                                // "Loop lists": Left on the first card and Right on the last go round to the other end.
                                if (!store.wrapLists || e.type != KeyEventType.KeyDown) {
                                    false
                                } else when (e.nativeKeyEvent.keyCode) {
                                    KeyEvent.KEYCODE_DPAD_LEFT -> if (index == 0) {
                                        runCatching { cardFocus.getValue(orderedCards.last().id).requestFocus() }
                                        true
                                    } else false
                                    KeyEvent.KEYCODE_DPAD_RIGHT -> if (index == orderedCards.lastIndex) {
                                        runCatching { cardFocus.getValue(orderedCards.first().id).requestFocus() }
                                        true
                                    } else false
                                    else -> false
                                }
                            },
                        onClick = card.onClick,
                    )
                }
            }
        }
    }   // closes Box

    }   // closes Column

    when (dialog) {
        "channels" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Channels") },
            text = {
                if (playerChannels.isEmpty()) {
                    Text(
                        text = "The channel list is empty.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        itemsIndexed(playerChannels, key = { index, ch -> channelKey(ch) + "#" + index }) { _, ch ->
                            val selected = ch.url == channel.url
                            TextButton(
                                onClick = {
                                    dialog = null
                                    if (!selected) onPlayChannel?.invoke(ch)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = (if (selected) "✓  " else "    ") + ch.name,
                                    color = if (selected) LocalAppearance.current.accent else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Close") } },
        )

        "aspect" -> ChoiceDialog(
            title = "Aspect ratio",
            onDismiss = { dialog = null },
        ) {
            Text(
                text = "A choice here applies to ${channel.name} only. Use the last row to apply it to every channel.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            ASPECT_OPTIONS.forEach { (value, pair) ->
                val (label, description) = pair
                ChoiceRow(
                    text = "$label – $description",
                    selected = ownAspect && aspect == value,
                    onClick = {
                        aspect = value
                        ownAspect = true
                        store.setChannelAspect(channel.url, value)
                        dialog = null
                    },
                )
            }
            if (ownAspect) {
                ChoiceRow(
                    text = "Use the default (${ASPECT_LABELS[defaultAspect.coerceIn(0, 2)]}) for this channel",
                    selected = false,
                    onClick = {
                        store.setChannelAspect(channel.url, null)
                        aspect = defaultAspect.coerceIn(0, 2)
                        ownAspect = false
                        dialog = null
                    },
                )
            }
            ChoiceRow(
                text = "Apply ${ASPECT_LABELS[aspect.coerceIn(0, 2)]} to all channels",
                selected = false,
                onClick = {
                    onAspectChanged(aspect.coerceIn(0, 2))
                    ownAspect = false
                    dialog = null
                },
            )
        }

        "quality" -> ChoiceDialog(
            title = "Video quality",
            onDismiss = { dialog = null },
        ) {
            if (qualities.size <= 1) {
                Text(
                    text = if (qualities.isEmpty()) "This channel lists one video quality." else "This channel has one video quality (${qualities[0].height}p).",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            ChoiceRow(
                text = "Auto" + if (videoHeight > 0) " (now ${videoHeight}p)" else "",
                selected = qualityLabel == "Auto",
                onClick = {
                    selectQuality(null)
                    dialog = null
                },
            )
            qualities.forEach { q ->
                ChoiceRow(
                    text = "${q.height}p" + (if (q.bitrate > 0) "  ·  ${q.bitrate / 1000} kbps" else ""),
                    selected = qualityLabel == "${q.height}p",
                    onClick = {
                        selectQuality(q.height)
                        dialog = null
                    },
                )
            }
        }

        "audio" -> ChoiceDialog(
            title = "Audio stream",
            onDismiss = { dialog = null },
        ) {
            if (audioTracks.size <= 1) {
                Text(
                    text = if (audioTracks.isEmpty()) "This channel lists one audio stream." else "This channel has one audio stream.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            ChoiceRow(
                text = "Auto",
                selected = audioAuto,
                onClick = {
                    selectAudio(null)
                    dialog = null
                },
            )
            audioTracks.forEach { choice ->
                ChoiceRow(
                    text = choice.label,
                    selected = !audioAuto && audioLabel == choice.label,
                    onClick = {
                        selectAudio(choice)
                        dialog = null
                    },
                )
            }
        }

        "subs" -> ChoiceDialog(
            title = "Subtitles",
            onDismiss = { dialog = null },
        ) {
            if (textTracks.isEmpty()) {
                Text(
                    text = "This channel has no subtitle stream.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            ChoiceRow(
                text = "Off",
                selected = subtitleLabel == "Off",
                onClick = {
                    selectSubtitle(null)
                    dialog = null
                },
            )
            textTracks.forEach { choice ->
                ChoiceRow(
                    text = choice.label,
                    selected = subtitleLabel == choice.label,
                    onClick = {
                        selectSubtitle(choice)
                        dialog = null
                    },
                )
            }
        }

        "sleep" -> ChoiceDialog(
            title = "Sleep timer",
            onDismiss = { dialog = null },
        ) {
            if (sleepLeft.isNotEmpty()) {
                Text(
                    text = "The player closes in $sleepLeft.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            SLEEP_OPTIONS.forEach { (minutes, label) ->
                ChoiceRow(
                    text = label,
                    selected = sleepMinutes == minutes,
                    onClick = {
                        sleepMinutes = minutes
                        sleepEndsAt = if (minutes == 0) 0L else System.currentTimeMillis() + minutes * 60_000L
                        dialog = null
                    },
                )
            }
        }

        "more" -> ChoiceDialog(
            title = "More options",
            onDismiss = { dialog = null },
        ) {
            ChoiceRow(
                text = if (isFavorite) "Remove from favorites" else "Add to favorites",
                selected = isFavorite,
                onClick = {
                    onToggleFavorite()
                    dialog = null
                },
            )
            if (onHide != null) {
                ChoiceRow(
                    text = "Hide this channel",
                    selected = false,
                    onClick = {
                        onHide()
                        dialog = null
                    },
                )
            }
            ChoiceRow(
                text = "Reload this channel",
                selected = false,
                onClick = {
                    tryIndex = 0
                    ownRetried = false
                    reload += 1
                    dialog = null
                },
            )
            if (canPip) {
                ChoiceRow(
                    text = "Picture in picture",
                    selected = false,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                            runCatching {
                                activity.enterPictureInPictureMode(
                                    PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                                )
                            }
                        }
                        dialog = null
                        showControls = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ControlButton(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = when {
            focused -> Color(0xFF1D3B46)
            selected -> LocalAppearance.current.accent.copy(alpha = 0.85f)
            else -> Color.Transparent
        },
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) LocalAppearance.current.accent else Color.White.copy(alpha = 0.16f),
        ),
        interactionSource = interaction,
    ) {
        Column(
            Modifier
                .widthIn(min = 68.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (focused) LocalAppearance.current.accent else Color.White,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                color = if (focused) LocalAppearance.current.accent else Color.White,
                fontSize = 11.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = Color.White,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = if (focused) Color(0xFF1D3B46) else Color.Transparent,
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) LocalAppearance.current.accent else Color.Transparent),
        interactionSource = interaction,
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (focused) LocalAppearance.current.accent else tint,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun FocusActionButton(label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (focused) LocalAppearance.current.accent else Color.White.copy(alpha = 0.12f),
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) LocalAppearance.current.accent else Color.White.copy(alpha = 0.25f)),
        interactionSource = interaction,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                content()
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun ChoiceRow(text: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = (if (selected) "✓  " else "    ") + text,
            color = if (selected) LocalAppearance.current.accent else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

/**
 * Swipe up or down on the picture: the left half changes the screen brightness and the right half the volume.
 * A swipe up makes it higher, a swipe down makes it lower. Each move adds to the level the swipe got to.
 */
@Composable
private fun Modifier.playerSideSwipes(enabled: Boolean, onLevel: (Pair<Int, Float>) -> Unit): Modifier {
    val context = LocalContext.current
    val level by rememberUpdatedState(onLevel)
    return pointerInput(enabled) {
        if (!enabled) return@pointerInput
        val activity = context.findActivity()
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val width = size.width.toFloat().coerceAtLeast(1f)
        val height = size.height.toFloat().coerceAtLeast(1f)
        var zone = 0 // -1 = brightness, 1 = volume
        var brightness = 0f
        var volume = 0f
        var lastVolume = -1
        detectVerticalDragGestures(
            onDragStart = { pos ->
                zone = if (pos.x < width / 2f) -1 else 1
                if (zone == -1 && activity != null) {
                    brightness = activity.window.attributes.screenBrightness.takeIf { it >= 0f } ?: 0.5f
                }
                if (zone == 1 && audio != null) {
                    lastVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                    volume = lastVolume.toFloat()
                }
            },
        ) { change, dy ->
            change.consume()
            when (zone) {
                -1 -> if (activity != null) {
                    brightness = (brightness - dy / height * 1.2f).coerceIn(0.02f, 1f)
                    activity.window.attributes = activity.window.attributes.apply { screenBrightness = brightness }
                    level(-1 to brightness)
                }
                1 -> if (audio != null) {
                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    volume = (volume - dy / height * max * 1.5f).coerceIn(0f, max.toFloat())
                    val next = round(volume).toInt()
                    if (next != lastVolume) {
                        lastVolume = next
                        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0) }
                    }
                    level(1 to volume / max)
                }
            }
        }
    }
}
