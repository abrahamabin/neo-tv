package app.malayalamtv

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.malayalamtv.ui.ChannelListScreen
import app.malayalamtv.ui.GlassBackground
import app.malayalamtv.ui.LanguageScreen
import app.malayalamtv.ui.PinLockScreen
import app.malayalamtv.ui.PlayerScreen
import app.malayalamtv.ui.SearchScreen
import app.malayalamtv.ui.SettingsScreen
import app.malayalamtv.ui.glass
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private val FONT_SCALES = listOf(0.9f, 1.0f, 1.15f, 1.3f)

enum class MainTab(val label: String) {
    LIVE("Live"),
    SEARCH("Search"),
    SETTINGS("Settings"),
}

private fun MainTab.icon(): ImageVector = when (this) {
    MainTab.LIVE -> Icons.Rounded.LiveTv
    MainTab.SEARCH -> Icons.Rounded.Search
    MainTab.SETTINGS -> Icons.Rounded.Settings
}

class MainActivity : ComponentActivity() {
    /** Lets the app enter picture in picture when Home is pressed. */
    var onUserLeave: (() -> Boolean)? = null
    /** Stops playback when the viewer leaves the app without picture in picture. */
    var onLeaveApp: (() -> Unit)? = null

    override fun onUserLeaveHint() {
        if (onUserLeave?.invoke() != true) {
            onLeaveApp?.invoke()
            super.onUserLeaveHint()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            App()
        }
    }
}

@Composable
fun App() {
    val context = LocalContext.current
    val store = remember { ChannelStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val activity = context.findActivity()
    // First open after installation: ask for the language before any playlist loads.
    var languageChosen by remember { mutableStateOf(store.languageChosen) }

    var allChannels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var group by remember {
        mutableStateOf(
            if ((store.favoritesOnly || store.openOnFavorites) && store.favorites.isNotEmpty()) GROUP_FAVORITES else store.lastGroup
        )
    }
    var failedUrls by remember { mutableStateOf(emptySet<String>()) }
    var recentSearches by remember { mutableStateOf(store.recentSearches()) }
    var favorites by remember { mutableStateOf(store.favorites) }
    var recent by remember { mutableStateOf(store.recentUrls()) }
    var playing by remember { mutableStateOf<Channel?>(null) }
    // Phones and tablets play in a small player above the list; full screen is a separate step.
    var inline by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }

    // Update prompt: checked on every app open and from Settings → About.
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateChecking by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    // The newer version GitHub offers, shown as a mark in Settings until it is installed.
    var updateAvailable by remember { mutableStateOf<String?>(null) }
    var updateProgress by remember { mutableStateOf<Int?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var updateWaitingPermission by remember { mutableStateOf(false) }
    val touchDevice = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    }
    var tab by remember { mutableStateOf(MainTab.LIVE) }
    var defaultAspect by remember { mutableStateOf(store.defaultAspect) }
    var autoOpened by remember { mutableStateOf(false) }
    var settingsVersion by remember { mutableIntStateOf(0) }
    var settingsUnlocked by remember { mutableStateOf(true) }
    var exitArmed by remember { mutableStateOf(false) }

    fun applyChannelPrefs() {
        channels = store.visibleChannels(allChannels)
        settingsVersion++
        // A link test can make the merge pick another link for a channel. Reload the merged list for it.
        scope.launch {
            val latest = store.cachedAll()
            if (latest.isNotEmpty() && latest != allChannels) {
                allChannels = latest
                channels = store.visibleChannels(allChannels)
                settingsVersion++
            }
        }
    }

    fun toggleFavoriteWithToast(url: String) {
        val adding = url !in favorites
        favorites = store.toggleFavorite(url)
        Toast.makeText(
            context,
            if (adding) "Added to favorites" else "Removed from favorites",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun hideChannelWithToast(channel: Channel) {
        store.hideChannel(channelKey(channel))
        applyChannelPrefs()
        Toast.makeText(
            context,
            "Channel hidden. Bring it back in Settings → Channels → Hidden channels.",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun playChannel(channel: Channel) {
        store.lastChannelUrl = channel.url
        store.addRecent(channel.url)
        recent = store.recentUrls()
        val wasPlaying = playing != null
        playing = channel
        // A channel change from the player keeps the current view: full screen stays full screen.
        if (!wasPlaying) {
            val useInline = touchDevice && store.smallVideoWindow
            inline = useInline
            fullscreen = !useInline
        }
    }

    fun refresh(showSpinner: Boolean, forceCheck: Boolean = true, notify: Boolean = false) {
        if (refreshing) return
        refreshing = true
        if (showSpinner) loading = true
        error = null
        scope.launch {
            val (loaded, problems) = store.refreshAll()
            allChannels = loaded
            channels = store.visibleChannels(loaded)
            error = problems.joinToString("\n").ifEmpty { null }
            loading = false
            refreshing = false
            if (notify) {
                Toast.makeText(
                    context,
                    if (problems.isEmpty()) "Playlists updated" else "Some playlists did not load. Check the link.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
            // Link testing runs after the list is on screen, so the first open is fast.
            // Dead channels go away when the test ends, if the viewer turned that option on.
            if (loaded.isNotEmpty()) {
                store.checkAliveSaved(forceCheck)
                // Try links that failed before again, so a working link that failed once comes back at once.
                if (store.hideDeadChannels) store.checkDeadSaved()
                // The link test can hide dead channels and change the merged pick to another working link.
                val latest = store.cachedAll()
                allChannels = latest.ifEmpty { loaded }
                channels = store.visibleChannels(allChannels)
                // Arms the daily dead-link test after the link status is known.
                DailyRefresh.schedule(context, store)
                // After a language change that dropped the main language, play the first channel of the new list.
                if (store.languageSwitchPending) {
                    store.languageSwitchPending = false
                    val first = channels.firstOrNull()
                    if (first != null) playChannel(first)
                }
            }
        }
    }

    fun checkForUpdates(manual: Boolean) {
        if (updateChecking) return
        updateChecking = true
        if (manual) updateMessage = "Checking for updates…"
        scope.launch {
            val result = Updates.check()
            updateChecking = false
            result.onFailure {
                if (manual) updateMessage = "Could not check for updates. Check the internet connection."
            }.onSuccess { info ->
                if (info != null) {
                    updateMessage = "Version ${info.version} is available."
                    updateAvailable = info.version
                    // A waiting update always shows the dialog, even when the viewer skipped it before.
                    if (manual || store.skippedUpdateVersion != info.version || Updates.pendingApk(context) != null) {
                        updateInfo = info
                    }
                } else {
                    updateAvailable = null
                    updateMessage = "You have the latest version (${BuildConfig.VERSION_NAME})."
                }
            }
        }
    }

    fun installDownloaded(apk: File) {
        runCatching { Updates.install(context, apk) }
            .onSuccess { Updates.clearPending(context) }
            .onFailure { updateError = "Could not open the installer." }
    }

    // Starts the install of a downloaded update that waits for the viewer to allow app installs.
    // The waiting file is saved on disk, so this also works after Android closes the app.
    fun tryPendingInstall(): Boolean {
        if (updateProgress != null) return false
        val apk = Updates.pendingApk(context) ?: return false
        if (!Updates.canInstall(context)) {
            updateWaitingPermission = true
            return false
        }
        updateInfo = null
        updateWaitingPermission = false
        installDownloaded(apk)
        return true
    }

    // Downloads the update inside the app, then opens the system installer.
    fun startUpdate(info: UpdateInfo) {
        if (updateProgress != null) return
        updateError = null
        updateWaitingPermission = false
        // Use the copy from an earlier try first, when it is still on disk.
        if (tryPendingInstall()) return
        if (updateWaitingPermission) {
            Updates.openInstallPermission(context)
            return
        }
        updateProgress = 0
        val main = Handler(Looper.getMainLooper())
        scope.launch {
            val result = runCatching {
                Updates.download(context, info) { percent -> main.post { updateProgress = percent } }
            }
            updateProgress = null
            val file = result.getOrNull()
            if (file == null) {
                updateError = "Could not download the update. Check the internet connection."
                return@launch
            }
            Updates.setPending(context, file)
            if (Updates.canInstall(context)) {
                updateInfo = null
                installDownloaded(file)
            } else {
                updateWaitingPermission = true
                Updates.openInstallPermission(context)
            }
        }
    }

    // Leaving the app stops the channel. Picture-in-picture playback keeps going.
    fun stopPlaybackForBackground() {
        if (playing == null) return
        playing = null
        inline = false
        fullscreen = false
    }

    // A channel link that failed for good goes into the dead list: the list hides it now,
    // and the daily test tries the link again.
    fun markChannelDead(failed: Channel) {
        store.markChannelDead(failed.url)
        applyChannelPrefs()
        // A dead link loses to another working link for the same channel.
        scope.launch {
            val latest = store.cachedAll()
            if (latest.isNotEmpty()) {
                allChannels = latest
                applyChannelPrefs()
            }
        }
    }

    // A channel that can't play is tried from the other playlists (same channel name).
    // The merged list has one row per channel, so its other links come from the saved playlist rows.
    fun tryFailover(failed: Channel): Boolean {
        if (!store.failoverToOtherPlaylists) return false
        val tried = failedUrls + failed.url
        failedUrls = tried
        val name = failed.name.trim().lowercase()
        val plain = plainChannelName(failed.name).lowercase()
        val listed = allChannels.firstOrNull { it.url !in tried && it.name.trim().lowercase() == name }
            ?: allChannels.firstOrNull {
                it.url !in tried && it.group.equals(failed.group, ignoreCase = true) &&
                    plainChannelName(it.name).lowercase() == plain
            }
        val alt = listed ?: store.altLinksFor(failed, tried).firstOrNull()?.let { link ->
            // Keep the channel's name, group and logo. Only the link changes.
            failed.copy(
                url = link.url,
                userAgent = link.userAgent?.takeIf { it.isNotBlank() } ?: failed.userAgent,
                referrer = link.referrer?.takeIf { it.isNotBlank() } ?: failed.referrer,
                headers = failed.headers + link.headers,
            )
        }
        if (alt == null) return false
        markChannelDead(failed)
        playChannel(alt)
        return true
    }

    // The group the channel list shows: Favorites only when that option is on.
    fun activeGroup(): String =
        if (store.favoritesOnly && favorites.isNotEmpty()) GROUP_FAVORITES else group

    // A channel that still can't play moves to the next channel in the list on screen.
    // Returns false when there is no other channel to try, so the error stays on screen.
    fun tryNextOnFailure(failed: Channel): Boolean {
        if (playing?.url != failed.url) return false
        val filtered = channels.filterChannels(activeGroup(), query, favorites, recent, store.favoritesSort)
        val cycle = if (filtered.any { it.url == failed.url }) filtered else channels
        val index = cycle.indexOfFirst { it.url == failed.url }
        // The channels after the failed one, then the ones before it when "Loop lists" is on.
        val after = if (index < 0) cycle else cycle.drop(index + 1) + (if (store.wrapLists) cycle.take(index) else emptyList())
        val next = after.firstOrNull { it.url != failed.url }
        markChannelDead(failed)
        if (next == null) return false
        failedUrls = emptySet()
        playChannel(next)
        Toast.makeText(context, "${failed.name} could not play. Trying ${next.name}.", Toast.LENGTH_SHORT).show()
        return true
    }

    // Next (step 1) and Previous (step -1) cycle through the list on screen: the current group or search.
    // If the channel is not in that list, they cycle through all visible channels.
    // At the last channel Next goes to the first one, and at the first Previous goes to the last.
    fun cycleChannel(step: Int) {
        val current = playing ?: return
        val filtered = channels.filterChannels(activeGroup(), query, favorites, recent, store.favoritesSort)
        val cycle = if (filtered.any { it.url == current.url }) filtered else channels
        if (cycle.size <= 1) return
        val index = cycle.indexOfFirst { it.url == current.url }
        val next = if (index < 0) {
            if (step > 0) 0 else cycle.lastIndex
        } else {
            val target = index + step
            // "Loop lists": when on, the list goes round to the other end. When off, it stops at the end.
            if (!store.wrapLists && (target < 0 || target > cycle.lastIndex)) return
            (target + cycle.size) % cycle.size
        }
        playChannel(cycle[next])
    }

    // Refresh on every app open. The saved copy shows at once while the new copy loads.
    // The channel list shows before the app tests the channel links.
    LaunchedEffect(languageChosen) {
        if (!languageChosen) return@LaunchedEffect
        val saved = store.cachedAll()
        if (saved.isNotEmpty()) {
            allChannels = saved
            channels = store.visibleChannels(saved)
            loading = false
            // Test every link on each app start, so links that are down go to Hidden channels at once.
            refresh(showSpinner = false, forceCheck = true)
        } else {
            refresh(showSpinner = true, forceCheck = true)
        }
    }

    // On every app open: measure the network speed, then pick the links and the buffer size for it.
    // A good network gets Full HD 1080p links. A very slow network gets a lower version of each channel.
    // The app does this without a message on screen.
    LaunchedEffect(languageChosen) {
        if (!languageChosen) return@LaunchedEffect
        val kbps = store.updateNetworkSpeed() ?: return@LaunchedEffect
        if (!store.bufferAutoSetDone) {
            store.bufferAutoSetDone = true
            store.bufferPreset = ChannelStore.bufferPresetForSpeed(kbps)
        }
        // The merged list picks its links for the measured speed, so merge it again when it changed.
        val latest = store.cachedAll()
        if (latest.isNotEmpty()) {
            allChannels = latest
            applyChannelPrefs()
        }
    }

    // Check GitHub for a newer version each time the app opens.
    LaunchedEffect(languageChosen) {
        if (languageChosen) checkForUpdates(manual = false)
    }

    // Refresh again when the app returns to the front and a day has passed since the last refresh.
    // Also start the install when the viewer comes back after allowing unknown apps.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (!tryPendingInstall() && languageChosen && store.refreshDue()) {
                        refresh(showSpinner = false, forceCheck = false)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    // Stop the sound when the app leaves the screen. Keep it in picture in picture.
                    val inPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        activity?.isInPictureInPictureMode == true
                    if (!inPip) stopPlaybackForBackground()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep the daily refresh alarm set, also after the app updates.
    LaunchedEffect(Unit) {
        DailyRefresh.schedule(context, store)
    }

    // After an app restart, remove old update files and install a downloaded update that is still waiting.
    LaunchedEffect(Unit) {
        Updates.cleanup(context)
        tryPendingInstall()
    }

    // While the app stays open, refresh once a day.
    LaunchedEffect(Unit) {
        while (true) {
            delay(30 * 60 * 1000L)
            if (store.refreshDue()) {
                refresh(showSpinner = false, forceCheck = false)
            }
        }
    }

    // "Open the last channel on start": once, after the channels are loaded.
    LaunchedEffect(channels, tab) {
        if (autoOpened || channels.isEmpty() || tab != MainTab.LIVE || playing != null || !store.resumeLastChannel) return@LaunchedEffect
        autoOpened = true
        val last = store.lastChannelUrl?.let { url -> channels.firstOrNull { it.url == url } }
        if (last != null) {
            playChannel(last)
            if (store.startFullscreen) {
                inline = false
                fullscreen = true
            }
        }
    }

    val followTilt = remember(settingsVersion) { store.followTilt }

    // Only the full-screen player runs in landscape; the list and the small player keep the device's own orientation.
    // With "Turn with the device" on, the screen turns with the device even when auto-rotate is off.
    DisposableEffect(playing != null, fullscreen, followTilt) {
        activity?.requestedOrientation = when {
            playing != null && fullscreen -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            followTilt -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose { }
    }

    // Home sends the playing channel to a small picture-in-picture window when the option is on.
    DisposableEffect(activity, playing != null, fullscreen) {
        val act = activity as? MainActivity
        if (act != null) {
            act.onUserLeave = {
                val canPipNow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && store.pipOnHome &&
                    playing != null && fullscreen &&
                    act.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
                if (canPipNow) {
                    runCatching {
                        act.enterPictureInPictureMode(
                            PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                        )
                    }.isSuccess
                } else false
            }
            act.onLeaveApp = { stopPlaybackForBackground() }
        }
        onDispose {
            if (act != null) {
                act.onUserLeave = null
                act.onLeaveApp = null
            }
        }
    }

    // Ask for the PIN each time Settings opens, when the viewer turned the lock on.
    LaunchedEffect(tab) {
        settingsUnlocked = if (tab == MainTab.SETTINGS) {
            !(store.lockSettings && store.pinHash != null)
        } else {
            true
        }
        if (tab == MainTab.LIVE) recent = store.recentUrls()
        if (tab == MainTab.SETTINGS && inline && !store.keepPlayingInSettings) {
            playing = null
            inline = false
            fullscreen = false
        }
    }

    // The first Back arms the exit; a second Back within two seconds leaves the app.
    LaunchedEffect(exitArmed) {
        if (exitArmed) {
            delay(2000)
            exitArmed = false
        }
    }

    BackHandler(enabled = playing == null && tab != MainTab.LIVE) {
        tab = MainTab.LIVE
    }
    BackHandler(enabled = playing == null && tab == MainTab.LIVE) {
        if (!store.confirmExit || exitArmed) {
            activity?.finish()
        } else {
            exitArmed = true
            Toast.makeText(context, "Press Back again to exit", Toast.LENGTH_SHORT).show()
        }
    }

    val appearanceSnapshot = remember(settingsVersion) {
        Triple(store.accentIndex, store.backgroundIndex, store.panelTransparency)
    }
    val fontScale = remember(settingsVersion) { FONT_SCALES[store.fontSize.coerceIn(0, FONT_SCALES.lastIndex)] }
    val bigLogos = remember(settingsVersion) { store.bigLogos }
    val logoStyle = remember(settingsVersion) { store.logoStyle }
    val twoLineNames = remember(settingsVersion) { store.twoLineNames }
    val showChannelNumbers = remember(settingsVersion) { store.showChannelNumbers }
    val showAllChannels = remember(settingsVersion) { store.showAllChannels }
    val showFavoritesGroup = remember(settingsVersion) { store.showFavoritesGroup }
    val showRecentGroup = remember(settingsVersion) { store.showRecentGroup }
    val groupCounts = remember(settingsVersion) { store.groupCounts }
    val favoritesOnly = remember(settingsVersion) { store.favoritesOnly }
    val searchFavoritesFirst = remember(settingsVersion) { store.searchFavoritesFirst }
    val searchHistoryOn = remember(settingsVersion) { store.searchHistoryOn }
    val favoritesSort = remember(settingsVersion) { store.favoritesSort }
    val numberEveryGroup = remember(settingsVersion) { store.numberEveryGroup }
    val oneNumberForRepeats = remember(settingsVersion) { store.oneNumberForRepeats }
    val numberFavorites = remember(settingsVersion) { store.numberFavorites }

    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
    MalayalamTvTheme(
        accentIndex = appearanceSnapshot.first,
        backgroundIndex = appearanceSnapshot.second,
        transparency = appearanceSnapshot.third,
    ) {
        if (!languageChosen) {
            Box(Modifier.fillMaxSize()) {
                GlassBackground()
                LanguageScreen(
                    currentNames = store.chosenLanguages,
                    onDone = { options ->
                        store.pickLanguages(options.map { it.name })
                        languageChosen = true
                    },
                )
            }
            return@MalayalamTvTheme
        }
        Box(Modifier.fillMaxSize()) {
            GlassBackground()

            val current = playing
            val miniPlayer = current != null && inline && !fullscreen
            var miniTogglePlay by remember(current, inline, fullscreen) { mutableStateOf<(() -> Unit)?>(null) }
            var miniPlaying by remember(current, inline, fullscreen) { mutableStateOf(true) }
            val closePlayer = {
                playing = null
                inline = false
                fullscreen = false
            }
            if (current != null && !miniPlayer) {
                // Next and Previous cycle through the list on screen (the group or search result).
                val filtered = channels.filterChannels(activeGroup(), query, favorites, recent, favoritesSort)
                val canCycle = (if (filtered.any { it.url == current.url }) filtered else channels).size > 1
                val nextChannel: (() -> Unit)? = if (canCycle) ({ cycleChannel(1) }) else null
                val prevChannel: (() -> Unit)? = if (canCycle) ({ cycleChannel(-1) }) else null
                PlayerScreen(
                    channel = current,
                    store = store,
                    isFavorite = current.url in favorites,
                    onToggleFavorite = { toggleFavoriteWithToast(current.url) },
                    onBack = { if (inline) fullscreen = false else closePlayer() },
                    onNext = nextChannel,
                    onPrevious = prevChannel,
                    defaultAspect = defaultAspect,
                    onAspectChanged = { value ->
                        defaultAspect = value
                        store.applyAspectToAll(value)
                    },
                    onFailover = { ch -> tryFailover(ch) },
                    onAutoNext = { ch -> tryNextOnFailure(ch) },
                    onDead = { ch -> markChannelDead(ch) },
                    onHide = {
                        hideChannelWithToast(current)
                        closePlayer()
                    },
                    playerChannels = if (filtered.any { it.url == current.url }) filtered else channels,
                    onPlayChannel = { ch ->
                        failedUrls = emptySet()
                        playChannel(ch)
                    },
                )
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .systemBarsPadding(),
                ) {
                    if (miniPlayer && current != null) {
                        PlayerScreen(
                            channel = current,
                            store = store,
                            isFavorite = current.url in favorites,
                            onToggleFavorite = { toggleFavoriteWithToast(current.url) },
                            onBack = closePlayer,
                            onNext = { cycleChannel(1) },
                            onPrevious = { cycleChannel(-1) },
                            defaultAspect = defaultAspect,
                            onAspectChanged = { value ->
                                defaultAspect = value
                                store.applyAspectToAll(value)
                            },
                            inline = true,
                            onEnterFullscreen = { fullscreen = true },
                            onPlayingChanged = { v -> miniPlaying = v },
                            onTogglePlayReady = { fn -> miniTogglePlay = fn },
                            onFailover = { ch -> tryFailover(ch) },
                            onAutoNext = { ch -> tryNextOnFailure(ch) },
                            onDead = { ch -> markChannelDead(ch) },
                            onHide = {
                                hideChannelWithToast(current)
                                closePlayer()
                            },
                        )
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (tab) {
                            MainTab.LIVE -> ChannelListScreen(
                                channels = channels,
                                loading = loading,
                                refreshing = refreshing,
                                error = error,
                                query = query,
                                onQueryChange = { query = it },
                                group = activeGroup(),
                                onGroupChange = { name ->
                                    group = name
                                    store.lastGroup = name
                                },
                                favorites = favorites,
                                recent = recent,
                                onToggleFavorite = { url -> toggleFavoriteWithToast(url) },
                                onRefresh = { refresh(showSpinner = channels.isEmpty()) },
                                onSettings = { tab = MainTab.SETTINGS },
                                languages = store.chosenLanguages,
                                onLanguagesChange = { names ->
                                    store.pickLanguages(names)
                                    group = GROUP_ALL
                                    refresh(showSpinner = channels.isEmpty())
                                },
                                bigLogos = bigLogos,
                                logoStyle = logoStyle,
                                twoLineNames = twoLineNames,
                                showChannelNumbers = showChannelNumbers,
                                showAllChannels = showAllChannels,
                                showFavoritesGroup = showFavoritesGroup,
                                showRecentGroup = showRecentGroup,
                                groupCounts = groupCounts,
                                favoritesOnly = favoritesOnly,
                                favoritesSort = favoritesSort,
                                numberEveryGroup = numberEveryGroup,
                                oneNumberForRepeats = oneNumberForRepeats,
                                numberFavorites = numberFavorites,
                                onHide = { channel -> hideChannelWithToast(channel) },
                                listMeta = store.listMetaText(),
                                onPlay = { channel ->
                                    failedUrls = emptySet()
                                    playChannel(channel)
                                },
                            )

                            MainTab.SEARCH -> SearchScreen(
                                channels = channels,
                                favorites = favorites,
                                recent = recent,
                                onToggleFavorite = { url -> toggleFavoriteWithToast(url) },
                                onHide = { channel -> hideChannelWithToast(channel) },
                                onPlay = { channel ->
                                    failedUrls = emptySet()
                                    playChannel(channel)
                                },
                                favoritesFirst = searchFavoritesFirst,
                                recentSearches = recentSearches,
                                historyOn = searchHistoryOn,
                                logoStyle = logoStyle,
                                twoLineNames = twoLineNames,
                                onRememberSearch = { q ->
                                    store.addRecentSearch(q)
                                    recentSearches = store.recentSearches()
                                },
                                onClearSearches = {
                                    store.clearRecentSearches()
                                    recentSearches = store.recentSearches()
                                },
                            )

                            MainTab.SETTINGS -> {
                                if (!settingsUnlocked) {
                                    PinLockScreen(
                                        store = store,
                                        onUnlocked = { settingsUnlocked = true },
                                        onCancel = { tab = MainTab.LIVE },
                                    )
                                } else {
                                    SettingsScreen(
                                        store = store,
                                        onPlaylistsChanged = { refresh(showSpinner = channels.isEmpty()) },
                                        onRefresh = { refresh(showSpinner = false, notify = true) },
                                        onAppearanceChanged = { settingsVersion++ },
                                        onDefaultAspectChanged = { value -> defaultAspect = value },
                                        allChannels = allChannels,
                                        onChannelPrefsChanged = { applyChannelPrefs() },
                                        refreshing = refreshing,
                                        updateChecking = updateChecking,
                                        updateMessage = updateMessage,
                                        updateAvailable = updateAvailable,
                                        onCheckForUpdates = { checkForUpdates(manual = true) },
                                    )
                                }
                            }
                        }
                    }
                    MainBottomBar(
                        tab = tab,
                        onTab = { tab = it },
                        miniPlayer = miniPlayer,
                        onPrevChannel = if (miniPlayer && current != null) ({ cycleChannel(-1) }) else null,
                        onTogglePlay = if (miniPlayer && current != null) (miniTogglePlay ?: {}) else null,
                        onNextChannel = if (miniPlayer && current != null) ({ cycleChannel(1) }) else null,
                        playing = miniPlaying,
                    )
                }
            }

            updateInfo?.let { info ->
                UpdateDialog(
                    info = info,
                    currentVersion = BuildConfig.VERSION_NAME,
                    progress = updateProgress,
                    error = updateError,
                    waitingPermission = updateWaitingPermission,
                    onUpdate = { startUpdate(info) },
                    onOpenPermission = { Updates.openInstallPermission(context) },
                    onSkip = {
                        store.skippedUpdateVersion = info.version
                        updateInfo = null
                        updateError = null
                        updateWaitingPermission = false
                    },
                    onDismiss = {
                        if (updateProgress == null) {
                            updateInfo = null
                            updateError = null
                            updateWaitingPermission = false
                        }
                    },
                )
            }
        }
    }
    }
}

@Composable
private fun UpdateDialog(
    info: UpdateInfo,
    currentVersion: String,
    progress: Int?,
    error: String?,
    waitingPermission: Boolean,
    onUpdate: () -> Unit,
    onOpenPermission: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = LocalAppearance.current.accent
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(200)
        runCatching { first.requestFocus() }
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(min = 340.dp, max = 520.dp),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0B1626),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        ) {
            Column(
                Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Column {
                        Text(
                            text = "Update available",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Version ${info.version} · You have $currentVersion",
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (progress != null) {
                    Text("Downloading update… $progress%", color = Color.White, fontSize = 14.sp)
                    LinearProgressIndicator(
                        progress = { (progress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = accent,
                        trackColor = Color.White.copy(alpha = 0.12f),
                    )
                    Text(
                        text = "Keep the device on while the update downloads.",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                    )
                } else {
                    if (error != null) {
                        Text(error, color = Color(0xFFFF8A80), fontSize = 13.sp, lineHeight = 18.sp)
                    } else if (waitingPermission) {
                        Text(
                            text = "Turn on \"Allow from this source\" (or \"Install unknown apps\") for NeoTV. The install starts when you come back.",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    } else if (info.notes.isNotBlank()) {
                        Text(
                            text = info.notes.take(400) + if (info.notes.length > 400) "…" else "",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = "A newer version of NeoTV is on GitHub. Update now to get the newest fixes.",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    when {
                        waitingPermission -> {
                            UpdateActionRow("Open setting", Icons.Rounded.Settings, accent, Modifier.focusRequester(first), onOpenPermission)
                            UpdateActionRow("Close", Icons.Rounded.Close, accent, Modifier, onDismiss)
                        }
                        error != null -> {
                            UpdateActionRow("Try again", Icons.Rounded.SystemUpdate, accent, Modifier.focusRequester(first), onUpdate)
                            UpdateActionRow("Close", Icons.Rounded.Close, accent, Modifier, onDismiss)
                        }
                        else -> {
                            UpdateActionRow("Update now", Icons.Rounded.SystemUpdate, accent, Modifier.focusRequester(first), onUpdate)
                            UpdateActionRow("Skip this update", Icons.Rounded.SkipNext, accent, Modifier, onSkip)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateActionRow(
    text: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (focused) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.07f),
        border = BorderStroke(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) accent else Color.White.copy(alpha = 0.14f),
        ),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (focused) Color.White else accent,
                modifier = Modifier.size(20.dp),
            )
            Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MainBottomBar(
    tab: MainTab,
    onTab: (MainTab) -> Unit,
    miniPlayer: Boolean = false,
    onPrevChannel: (() -> Unit)? = null,
    onTogglePlay: (() -> Unit)? = null,
    onNextChannel: (() -> Unit)? = null,
    playing: Boolean = true,
) {
    val accent = LocalAppearance.current.accent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 8.dp)
            .glass(RoundedCornerShape(26.dp), strong = true)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainTab.entries.forEach { item ->
            val interaction = remember { MutableInteractionSource() }
            val focused by interaction.collectIsFocusedAsState()
            val selected = tab == item
            val tint = if (selected || focused) accent else Color.White.copy(alpha = 0.72f)
            val shape = RoundedCornerShape(18.dp)
            Column(
                Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(
                        when {
                            selected -> accent.copy(alpha = 0.16f)
                            focused -> Color.White.copy(alpha = 0.10f)
                            else -> Color.Transparent
                        },
                    )
                    .then(if (focused) Modifier.border(2.dp, accent, shape) else Modifier)
                    .clickable(interactionSource = interaction, indication = null) { onTab(item) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = item.icon(),
                    contentDescription = item.label,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.label,
                    color = tint,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
        if (miniPlayer && (onPrevChannel != null || onTogglePlay != null || onNextChannel != null)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onPrevChannel != null) {
                    PlaybackIconButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        onClick = onPrevChannel,
                    )
                }
                if (onTogglePlay != null) {
                    PlaybackIconButton(
                        icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        selected = true,
                        onClick = onTogglePlay,
                    )
                }
                if (onNextChannel != null) {
                    PlaybackIconButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        onClick = onNextChannel,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val accent = LocalAppearance.current.accent
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (focused) accent.copy(alpha = 0.22f) else if (selected) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(if (focused) 2.dp else 1.dp, if (focused) accent else Color.White.copy(alpha = 0.12f)),
        interactionSource = interaction,
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (focused || selected) accent else Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
