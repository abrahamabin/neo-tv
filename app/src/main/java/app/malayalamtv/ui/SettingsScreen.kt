package app.malayalamtv.ui

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import app.malayalamtv.ACCENTS
import app.malayalamtv.AutoStart
import app.malayalamtv.BACKGROUNDS
import app.malayalamtv.BuildConfig
import app.malayalamtv.Channel
import app.malayalamtv.ChannelStore
import app.malayalamtv.DailyRefresh
import app.malayalamtv.LANGUAGES
import app.malayalamtv.LanSyncHost
import app.malayalamtv.LocalAppearance
import app.malayalamtv.Playlist
import app.malayalamtv.RemoteButtons
import app.malayalamtv.SyncClient
import app.malayalamtv.SyncOutcome
import app.malayalamtv.SyncPeer
import app.malayalamtv.SyncProblem
import app.malayalamtv.SyncResult
import app.malayalamtv.channelKey
import app.malayalamtv.discoverSyncPeers
import app.malayalamtv.findActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class SettingsSection(val title: String, val icon: ImageVector) {
    GENERAL("General", Icons.Rounded.Tune),
    PLAYLISTS("Playlists", Icons.Rounded.PlaylistPlay),
    CHANNELS("Channels", Icons.Rounded.LiveTv),
    APPEARANCE("Appearance", Icons.Rounded.Palette),
    PLAYBACK("Playback", Icons.Rounded.PlayCircle),
    REMOTE("Remote control", Icons.Rounded.SettingsRemote),
    SYNC("Sync", Icons.Rounded.Sync),
    OTHER("Other", Icons.Rounded.MoreHoriz),
    ABOUT("About", Icons.Rounded.Info),
}

private enum class SettingsExtra(val title: String) {
    OPTION_CARDS("Option cards"),
    REMOTE_BUTTONS("Remote buttons"),
}

private val BUFFER_NAMES = listOf("Small", "Medium", "Large", "Very large")
private val ASPECT_NAMES = listOf("Fit", "Fill", "Zoom")

@Composable
fun SettingsScreen(
    store: ChannelStore,
    onPlaylistsChanged: () -> Unit,
    onRefresh: () -> Unit,
    onAppearanceChanged: () -> Unit,
    onDefaultAspectChanged: (Int) -> Unit,
    allChannels: List<Channel> = emptyList(),
    onChannelPrefsChanged: () -> Unit = {},
    refreshing: Boolean = false,
    updateChecking: Boolean = false,
    updateMessage: String? = null,
    updateAvailable: String? = null,
    onCheckForUpdates: () -> Unit = {},
) {
    var section by remember { mutableStateOf<SettingsSection?>(null) }
    var extra by remember { mutableStateOf<SettingsExtra?>(null) }
    // Kept here, so the search stays after the viewer opens a result and comes back.
    var search by remember { mutableStateOf("") }
    BackHandler(enabled = section != null && extra == null) { section = null }
    BackHandler(enabled = extra != null) { extra = null }
    val current = section
    val currentExtra = extra
    if (currentExtra != null) {
        SettingsExtraPage(currentExtra, store, onBack = { extra = null })
    } else if (current == null) {
        SettingsGrid(store, updateAvailable, search = search, onSearchChange = { search = it }, onOpen = { section = it })
    } else {
        SettingsPage(
            section = current,
            store = store,
            onBack = { section = null },
            onOpenExtra = { extra = it },
            onPlaylistsChanged = onPlaylistsChanged,
            onRefresh = onRefresh,
            onAppearanceChanged = onAppearanceChanged,
            onDefaultAspectChanged = onDefaultAspectChanged,
            allChannels = allChannels,
            onChannelPrefsChanged = onChannelPrefsChanged,
            refreshing = refreshing,
            updateChecking = updateChecking,
            updateMessage = updateMessage,
            onCheckForUpdates = onCheckForUpdates,
        )
    }
}

@Composable
fun PinLockScreen(store: ChannelStore, onUnlocked: () -> Unit, onCancel: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val accent = LocalAppearance.current.accent
    Box(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .glass(RoundedCornerShape(26.dp), strong = true)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = accent, modifier = Modifier.size(40.dp))
            Text("Settings are locked", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Enter your 4-digit PIN to open Settings.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
            OutlinedTextField(
                value = pin,
                onValueChange = { value -> pin = value.filter { it.isDigit() }.take(4); error = null },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(14.dp),
            )
            if (error != null) {
                Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (store.pinMatches(pin)) onUnlocked() else error = "Wrong PIN. Try again."
                    },
                    enabled = pin.length == 4,
                ) { Text("Unlock") }
                TextButton(onClick = onCancel) { Text("Cancel") }
            }
        }
    }
}

private fun summaryFor(store: ChannelStore, section: SettingsSection, updateAvailable: String? = null): String? = when (section) {
    SettingsSection.GENERAL -> when (store.language) {
        null -> "TV's language"
        "en" -> "English"
        "ml" -> "Malayalam"
        else -> store.language
    }
    SettingsSection.CHANNELS -> if (store.hiddenChannels.isEmpty()) null else "${store.hiddenChannels.size} hidden"
    SettingsSection.APPEARANCE -> ACCENTS[store.accentIndex.mod(ACCENTS.size)].name
    SettingsSection.PLAYBACK -> BUFFER_NAMES[store.bufferPreset.coerceIn(0, 3)]
    SettingsSection.SYNC -> "Sync between devices"
    SettingsSection.OTHER -> "Backup and restore"
    SettingsSection.ABOUT -> if (updateAvailable != null) "Update $updateAvailable available" else BuildConfig.VERSION_NAME
    else -> null
}

/** One setting the search box finds. [words] holds extra search words, for example other names for the setting. */
private data class SettingEntry(val title: String, val section: SettingsSection, val words: String = "")

private val SETTINGS_INDEX = listOf(
    // General
    SettingEntry("Language", SettingsSection.GENERAL, "malayalam tamil telugu hindi bengali kannada marathi gujarati punjabi assamese bhojpuri urdu english"),
    SettingEntry("Open last channel full screen on start", SettingsSection.GENERAL, "fullscreen start"),
    SettingEntry("Play the last channel when the app opens", SettingsSection.GENERAL, "resume start"),
    SettingEntry("Start the app when the TV turns on", SettingsSection.GENERAL, "boot autostart"),
    SettingEntry("Confirm exit with a second Back", SettingsSection.GENERAL, "close"),
    SettingEntry("Keep the channel playing in Settings", SettingsSection.GENERAL, "background small player"),
    SettingEntry("Default User-Agent", SettingsSection.GENERAL, "agent header"),
    SettingEntry("UDP proxy (optional)", SettingsSection.GENERAL, "udp rtp multicast udpxy"),
    // Playlists
    SettingEntry("Use this playlist", SettingsSection.PLAYLISTS, "enable disable on off playlist"),
    SettingEntry("Playlist link", SettingsSection.PLAYLISTS, "url m3u edit link"),
    SettingEntry("Update now", SettingsSection.PLAYLISTS, "refresh reload playlists"),
    SettingEntry("Names editor", SettingsSection.PLAYLISTS, "rename channel names"),
    SettingEntry("M3U link", SettingsSection.PLAYLISTS, "add playlist url"),
    SettingEntry("Xtream Codes", SettingsSection.PLAYLISTS, "add playlist server username password"),
    SettingEntry("Stalker portal", SettingsSection.PLAYLISTS, "add playlist mac"),
    SettingEntry("Local file", SettingsSection.PLAYLISTS, "add playlist m3u file on device"),
    SettingEntry("Tidier channel names", SettingsSection.PLAYLISTS, "clean names symbols"),
    SettingEntry("Sort channels", SettingsSection.PLAYLISTS, "order a-z group"),
    SettingEntry("Number every group 1, 2, 3…", SettingsSection.PLAYLISTS, "channel numbers"),
    SettingEntry("Give a channel's repeats one number", SettingsSection.PLAYLISTS, "channel numbers repeats"),
    SettingEntry("Open a playlist on", SettingsSection.PLAYLISTS, "favorites all channels start"),
    SettingEntry("Sort favorites", SettingsSection.PLAYLISTS, "order a-z"),
    SettingEntry("Number favorites 1, 2, 3…", SettingsSection.PLAYLISTS, "favorite numbers"),
    SettingEntry("Update playlists", SettingsSection.PLAYLISTS, "every day week month start timer"),
    SettingEntry("Refresh playlists once a day", SettingsSection.PLAYLISTS, "daily background alarm update"),
    SettingEntry("Refresh hour", SettingsSection.PLAYLISTS, "daily time update"),
    // Channels
    SettingEntry("Hidden channels", SettingsSection.CHANNELS, "hide unhide show channels"),
    SettingEntry("Rearrange channels", SettingsSection.CHANNELS, "order move channels"),
    SettingEntry("Hide channels that do not play", SettingsSection.CHANNELS, "dead links test offline channels"),
    // Appearance
    SettingEntry("Accent colour", SettingsSection.APPEARANCE, "color theme"),
    SettingEntry("Background", SettingsSection.APPEARANCE, "wallpaper theme"),
    SettingEntry("Font size", SettingsSection.APPEARANCE, "text size"),
    SettingEntry("Panel transparency", SettingsSection.APPEARANCE, "glass see-through"),
    SettingEntry("Solid black info bar", SettingsSection.APPEARANCE, "bar"),
    SettingEntry("Loading spinner", SettingsSection.APPEARANCE, "buffering wheel"),
    SettingEntry("Bigger channel logos", SettingsSection.APPEARANCE, "logo"),
    SettingEntry("Logo style", SettingsSection.APPEARANCE, "rounded square circle logo"),
    SettingEntry("Two-line channel names", SettingsSection.APPEARANCE, "names list"),
    SettingEntry("Show channel numbers", SettingsSection.APPEARANCE, "numbers list"),
    SettingEntry("Show \"All channels\"", SettingsSection.APPEARANCE, "group button"),
    SettingEntry("Show \"Favorites\"", SettingsSection.APPEARANCE, "group button"),
    SettingEntry("Show \"Recent\"", SettingsSection.APPEARANCE, "group button"),
    SettingEntry("Channel counts beside the groups", SettingsSection.APPEARANCE, "group count"),
    SettingEntry("Show Favorites only", SettingsSection.APPEARANCE, "group button"),
    SettingEntry("Channel list with a small video window", SettingsSection.APPEARANCE, "phone inline small player"),
    SettingEntry("Favorites first in search", SettingsSection.APPEARANCE, "search order"),
    SettingEntry("Remember recent searches", SettingsSection.APPEARANCE, "search history"),
    SettingEntry("Show video and sound details", SettingsSection.APPEARANCE, "badges resolution quality info bar"),
    SettingEntry("Show playlist and group name in the info bar", SettingsSection.APPEARANCE, "info bar source"),
    SettingEntry("Info bar stays for", SettingsSection.APPEARANCE, "banner timeout seconds"),
    SettingEntry("Show clock", SettingsSection.APPEARANCE, "time info bar"),
    // Playback
    SettingEntry("Buffer size", SettingsSection.PLAYBACK, "buffer"),
    SettingEntry("Always highest quality", SettingsSection.PLAYBACK, "resolution bitrate"),
    SettingEntry("Black screen while switching channels", SettingsSection.PLAYBACK, "channel change"),
    SettingEntry("Restart a channel stuck loading after", SettingsSection.PLAYBACK, "stuck timeout reload"),
    SettingEntry("Match TV refresh rate to video", SettingsSection.PLAYBACK, "fps judder"),
    SettingEntry("Prefer surround sound (5.1/7.1) when a channel has it", SettingsSection.PLAYBACK, "audio sound"),
    SettingEntry("Prefer software video decoder", SettingsSection.PLAYBACK, "green broken picture codec"),
    SettingEntry("Subtitle style", SettingsSection.PLAYBACK, "captions"),
    SettingEntry("Play from another playlist when a channel can't play", SettingsSection.PLAYBACK, "failover backup"),
    SettingEntry("Go to the next channel when a channel can't play", SettingsSection.PLAYBACK, "auto next skip recover retry"),
    SettingEntry("Picture-in-picture when Home is pressed", SettingsSection.PLAYBACK, "pip small window"),
    SettingEntry("Brightness and volume gestures", SettingsSection.PLAYBACK, "swipe touch screen"),
    SettingEntry("Turn with the device, even with auto-rotate off", SettingsSection.PLAYBACK, "rotation tilt"),
    SettingEntry("Audio language", SettingsSection.PLAYBACK, "sound track language"),
    SettingEntry("Subtitles on", SettingsSection.PLAYBACK, "captions"),
    SettingEntry("Subtitles on for English channels", SettingsSection.PLAYBACK, "captions"),
    SettingEntry("Display mode", SettingsSection.PLAYBACK, "aspect fit fill zoom picture"),
    SettingEntry("Zoom", SettingsSection.PLAYBACK, "picture size"),
    // Remote control
    SettingEntry("Up / Down while watching", SettingsSection.REMOTE, "remote keys channel"),
    SettingEntry("Swap channel up and down", SettingsSection.REMOTE, "remote keys invert"),
    SettingEntry("Left / Right change channel", SettingsSection.REMOTE, "remote keys zap"),
    SettingEntry("OK opens the channel list", SettingsSection.REMOTE, "remote keys"),
    SettingEntry("OK shows the info bar", SettingsSection.REMOTE, "remote keys"),
    SettingEntry("Loop lists", SettingsSection.REMOTE, "wrap end"),
    SettingEntry("Media buttons change channel", SettingsSection.REMOTE, "play pause remote"),
    SettingEntry("Option cards (show, hide, order)", SettingsSection.REMOTE, "player controls cards"),
    SettingEntry("Remote buttons", SettingsSection.REMOTE, "keys key mapping"),
    // Sync
    SettingEntry("Sync between devices", SettingsSection.SYNC, "wifi phone copy settings"),
    SettingEntry("Way to sync", SettingsSection.SYNC, "wifi off"),
    // Other
    SettingEntry("Channels to keep", SettingsSection.OTHER, "recent history count"),
    SettingEntry("Clear history", SettingsSection.OTHER, "recent list"),
    SettingEntry("Export settings", SettingsSection.OTHER, "backup save json file"),
    SettingEntry("Import settings", SettingsSection.OTHER, "restore backup json file"),
    // About
    SettingEntry("Check for updates", SettingsSection.ABOUT, "update github version new release"),
    SettingEntry("Version", SettingsSection.ABOUT, "app details build package device android"),
)

@Composable
private fun SettingsGrid(
    store: ChannelStore,
    updateAvailable: String?,
    search: String,
    onSearchChange: (String) -> Unit,
    onOpen: (SettingsSection) -> Unit,
) {
    val accent = LocalAppearance.current.accent
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 900.dp) 3 else 2
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Settings", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            OutlinedTextField(
                value = search,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        TextButton(onClick = { onSearchChange("") }) { Text("Clear") }
                    }
                },
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                    focusedContainerColor = Color.White.copy(alpha = 0.08f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                    cursorColor = accent,
                    focusedLeadingIconColor = accent,
                    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
            val q = search.trim().lowercase()
            val matches = if (q.isEmpty()) emptyList() else SETTINGS_INDEX.filter { entry ->
                entry.title.lowercase().contains(q) ||
                    entry.words.lowercase().contains(q) ||
                    entry.section.title.lowercase().contains(q)
            }
            if (q.isNotEmpty()) {
                if (matches.isEmpty()) {
                    Caption("No setting matches \"${search.trim()}\".")
                }
                matches.forEach { entry ->
                    ActionRow(title = entry.title, caption = entry.section.title) { onOpen(entry.section) }
                }
            } else {
                SettingsSection.entries.chunked(columns).forEach { items ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items.forEach { section ->
                            SectionTile(
                                section = section,
                                summary = summaryFor(store, section, updateAvailable),
                                accent = accent,
                                summaryAccent = section == SettingsSection.ABOUT && updateAvailable != null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(112.dp),
                                onClick = { onOpen(section) },
                            )
                        }
                        repeat(columns - items.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionTile(
    section: SettingsSection,
    summary: String?,
    accent: Color,
    summaryAccent: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .glass(shape)
            .then(if (focused) Modifier.border(2.dp, accent, shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (focused) accent else accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = section.icon,
                contentDescription = null,
                tint = if (focused) Color(0xFF04121A) else accent,
                modifier = Modifier.size(21.dp),
            )
        }
        Column {
            Text(
                text = section.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    color = if (summaryAccent) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = if (summaryAccent) FontWeight.Bold else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SettingsPage(
    section: SettingsSection,
    store: ChannelStore,
    onBack: () -> Unit,
    onOpenExtra: (SettingsExtra) -> Unit,
    onPlaylistsChanged: () -> Unit,
    onRefresh: () -> Unit,
    onAppearanceChanged: () -> Unit,
    onDefaultAspectChanged: (Int) -> Unit,
    allChannels: List<Channel>,
    onChannelPrefsChanged: () -> Unit,
    refreshing: Boolean,
    updateChecking: Boolean,
    updateMessage: String?,
    onCheckForUpdates: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val backFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) { runCatching { backFocus.requestFocus() } }
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to settings",
                modifier = Modifier.focusRequester(backFocus),
                onClick = onBack,
            )
            Spacer(Modifier.width(10.dp))
            Text(section.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        val scroll = rememberScrollState()
        val viewport = remember { mutableStateOf(IntRange(0, Int.MAX_VALUE)) }
        Column(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val top = coords.positionInWindow().y.toInt()
                    viewport.value = IntRange(top, top + coords.size.height)
                }
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (section) {
                SettingsSection.GENERAL -> GeneralSection(store)
                SettingsSection.PLAYLISTS -> PlaylistsSection(store, onPlaylistsChanged, onRefresh, onChannelPrefsChanged, refreshing)
                SettingsSection.CHANNELS -> ChannelsSection(store, allChannels, onChannelPrefsChanged, scroll, viewport)
                SettingsSection.APPEARANCE -> AppearanceSection(store, onAppearanceChanged)
                SettingsSection.PLAYBACK -> PlaybackSection(store, onDefaultAspectChanged)
                SettingsSection.REMOTE -> RemoteSection(store, onOpenExtra)
                SettingsSection.SYNC -> SyncSection(store)
                SettingsSection.OTHER -> OtherSection(store)
                SettingsSection.ABOUT -> AboutSection(updateChecking, updateMessage, onCheckForUpdates)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Shared glass rows
// ---------------------------------------------------------------------------

@Composable
private fun Heading(text: String) {
    Text(
        text = text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

@Composable
private fun Caption(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    caption: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val accent = LocalAppearance.current.accent
    GlassRow(onClick = { onChange(!checked) }) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (caption != null) {
                    Text(
                        text = caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF04121A),
                    checkedTrackColor = accent,
                ),
            )
        }
    }
}

@Composable
private fun ValueRow(
    title: String,
    value: String,
    caption: String? = null,
    onClick: () -> Unit,
) {
    val accent = LocalAppearance.current.accent
    GlassRow(onClick = onClick) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (caption != null) {
                    Text(
                        text = caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 150.dp),
            )
        }
    }
}

@Composable
private fun ActionRow(title: String, caption: String? = null, onClick: () -> Unit) {
    val accent = LocalAppearance.current.accent
    GlassRow(onClick = onClick) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (caption != null) {
                    Text(
                        text = caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoPanel(content: @Composable () -> Unit) {
    GlassRow(onClick = null) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
fun LanguageMultiDialog(
    selected: List<String>,
    onDone: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = LocalAppearance.current.accent
    var picked by remember { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Languages") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Tap to select one or more. The first one you select is the main list. The others are added after it.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                LANGUAGES.forEach { option ->
                    val order = picked.indexOf(option.name)
                    TextButton(
                        onClick = {
                            picked = if (order >= 0) picked - option.name else picked + option.name
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = (if (order >= 0) "${order + 1}.  " else "      ") + option.name,
                            color = if (order >= 0) accent else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (order >= 0) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = picked.isNotEmpty(), onClick = { onDone(picked) }) { Text("Done") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = LocalAppearance.current.accent
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEachIndexed { index, label ->
                    TextButton(
                        onClick = { onSelect(index) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = (if (index == selectedIndex) "✓  " else "    ") + label,
                            color = if (index == selectedIndex) accent else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (index == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    extraButton: (@Composable () -> Unit)? = null,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(label) },
                    shape = RoundedCornerShape(14.dp),
                )
                extraButton?.invoke()
            }
        },
        confirmButton = {
            TextButton(enabled = value.isNotBlank(), onClick = { onSave(value.trim()) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun shortUrl(url: String): String {
    val text = url.removePrefix("https://").removePrefix("http://")
    return if (text.length > 34) text.take(32) + "…" else text
}

// ---------------------------------------------------------------------------
// Sections
// ---------------------------------------------------------------------------

@Composable
private fun GeneralSection(store: ChannelStore) {
    var language by remember { mutableStateOf(store.language) }
    val context = LocalContext.current
    var startFullscreen by remember { mutableStateOf(store.startFullscreen) }
    var resume by remember { mutableStateOf(store.resumeLastChannel) }
    var autoStart by remember { mutableStateOf(store.autoStartOnBoot) }
    var confirmExit by remember { mutableStateOf(store.confirmExit) }
    var keepPlaying by remember { mutableStateOf(store.keepPlayingInSettings) }
    var showLanguage by remember { mutableStateOf(false) }
    var editUa by remember { mutableStateOf(false) }
    var editProxy by remember { mutableStateOf(false) }
    val languageLabel = when (language) {
        null -> "TV's language"
        "en" -> "English"
        "ml" -> "Malayalam"
        else -> language.orEmpty()
    }
    ValueRow("Language", languageLabel) { showLanguage = true }
    Caption("The app text stays in English in this version.")
    Heading("When the app starts")
    ToggleRow(
        title = "Open last channel full screen on start",
        caption = "When on, the last channel opens full screen. When off, it plays in the small player on phones and tablets.",
        checked = startFullscreen,
        onChange = {
            startFullscreen = it
            store.startFullscreen = it
        },
    )
    ToggleRow(
        title = "Play the last channel when the app opens",
        caption = "The app plays the channel you watched last when it opens.",
        checked = resume,
        onChange = {
            resume = it
            store.resumeLastChannel = it
        },
    )
    ToggleRow(
        title = "Start the app when the TV turns on",
        caption = "On Android 10 and newer, allow \"Display over other apps\" when asked. Your TV must also allow apps to start at start-up.",
        checked = autoStart,
        onChange = {
            autoStart = it
            store.autoStartOnBoot = it
            if (it) AutoStart.askPermissionIfNeeded(context)
        },
    )
    Heading("Back")
    ToggleRow(
        title = "Confirm exit with a second Back",
        caption = "Press Back twice on the Live screen to leave the app.",
        checked = confirmExit,
        onChange = {
            confirmExit = it
            store.confirmExit = it
        },
    )
    ToggleRow(
        title = "Keep the channel playing in Settings",
        caption = "The channel keeps playing in the small player while Settings is open.",
        checked = keepPlaying,
        onChange = {
            keepPlaying = it
            store.keepPlayingInSettings = it
        },
    )
    Heading("Connection")
    ValueRow(
        title = "Default User-Agent",
        value = store.defaultUserAgent?.let { if (it.length > 22) it.take(20) + "…" else it } ?: "Not set",
        caption = "Used for channels that have no User-Agent of their own. Leave it empty to use the app's own.",
    ) { editUa = true }
    ValueRow(
        title = "UDP proxy (optional)",
        value = store.udpProxy ?: "Not set",
        caption = "For udp:// and rtp:// multicast channels: the address of a udpxy proxy on your network, for example 192.168.1.1:4022.",
    ) { editProxy = true }

    if (showLanguage) {
        val options = listOf("TV's language", "English", "Malayalam")
        val selected = when (language) { null -> 0; "en" -> 1; "ml" -> 2; else -> 0 }
        ChoiceDialog(
            title = "Language",
            options = options,
            selectedIndex = selected,
            onSelect = { index ->
                language = when (index) { 1 -> "en"; 2 -> "ml"; else -> null }
                store.language = language
                showLanguage = false
            },
            onDismiss = { showLanguage = false },
        )
    }
    if (editUa) {
        TextInputDialog(
            title = "Default User-Agent",
            label = "User-Agent",
            initial = store.defaultUserAgent.orEmpty(),
            onSave = {
                store.defaultUserAgent = it
                editUa = false
            },
            onDismiss = { editUa = false },
            extraButton = {
                TextButton(onClick = {
                    store.defaultUserAgent = null
                    editUa = false
                }) { Text("Use the app's own") }
            },
        )
    }
    if (editProxy) {
        TextInputDialog(
            title = "UDP proxy (optional)",
            label = "Address",
            initial = store.udpProxy.orEmpty(),
            onSave = {
                store.udpProxy = it
                editProxy = false
            },
            onDismiss = { editProxy = false },
            extraButton = {
                TextButton(onClick = {
                    store.udpProxy = null
                    editProxy = false
                }) { Text("Remove proxy") }
            },
        )
    }
}

private val UPDATE_DAY_OPTIONS = listOf(0, 1, 7, 30)
private val UPDATE_DAY_LABELS = listOf("When the app starts", "Every day", "Every week", "Every month")
private val CHANNEL_SORT_LABELS = listOf("Playlist order", "Name A–Z", "Name Z–A", "Group A–Z", "Popular first")
private val FAVORITES_SORT_LABELS = listOf("My order", "Name A–Z")

private fun formatUpdated(at: Long): String =
    if (at <= 0L) "Not updated yet"
    else java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(at))

@Composable
private fun PlaylistsSection(
    store: ChannelStore,
    onPlaylistsChanged: () -> Unit,
    onRefresh: () -> Unit,
    onChannelPrefsChanged: () -> Unit,
    refreshing: Boolean,
) {
    var malayalamUrl by remember { mutableStateOf(store.playlistUrl) }
    var chosenLanguage by remember { mutableStateOf(store.chosenLanguage) }
    var chosenLanguages by remember { mutableStateOf(store.chosenLanguages) }
    var mainOn by remember { mutableStateOf(store.mainPlaylistEnabled) }
    var languageDialog by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf(store.customPlaylists()) }
    var editDefault by remember { mutableStateOf(false) }
    var editCustom by remember { mutableStateOf<Playlist?>(null) }
    var addType by remember { mutableStateOf<String?>(null) }
    var namesFor by remember { mutableStateOf<Playlist?>(null) }
    val context = LocalContext.current
    val accent = LocalAppearance.current.accent

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                Toast.makeText(context, "Could not read the file.", Toast.LENGTH_SHORT).show()
            } else {
                val fileName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
                    ?.takeIf { it.isNotBlank() }
                store.addLocalPlaylist(fileName ?: "Local playlist", text)
                custom = store.customPlaylists()
                onPlaylistsChanged()
            }
        }
    }

    val namesTarget = namesFor
    if (namesTarget != null) {
        BackHandler { namesFor = null }
        NamesEditor(store = store, playlist = namesTarget, onChanged = onChannelPrefsChanged, onBack = { namesFor = null })
        return
    }

    Heading("Playlists")
    ValueRow(
        title = "Languages",
        value = chosenLanguages.joinToString(", "),
        caption = "The first language is the main list. Add more languages to show their channels after it. For example, Malayalam + English Movies shows both lists, and the Movies group shows movie channels from both.",
    ) { languageDialog = true }
    PlaylistHeader(
        name = chosenLanguages.joinToString(" + "),
        url = shortUrl(malayalamUrl),
        count = store.playlistCount("malayalam"),
        updatedAt = store.playlistUpdatedAt("malayalam"),
        enabled = mainOn,
    )
    ToggleRow(
        title = "Use this playlist",
        caption = "Off hides its channels from the list and stops its updates. The playlist stays saved.",
        checked = mainOn,
        onChange = {
            mainOn = it
            store.setPlaylistEnabled("malayalam", it)
            onPlaylistsChanged()
        },
    )
    IconActionRow(
        title = if (refreshing) "Updating playlists…" else "Update now",
        icon = Icons.Rounded.Sync,
        tint = accent,
        loading = refreshing,
        onClick = onRefresh,
    )
    IconActionRow("Edit", Icons.Rounded.Edit, accent) { editDefault = true }
    IconActionRow("Names editor", Icons.Rounded.Tune, accent) { namesFor = Playlist("malayalam", chosenLanguage, malayalamUrl, movieOnly = store.chosenLanguages.firstOrNull()?.let { name -> LANGUAGES.firstOrNull { it.name == name }?.movieOnly } == true) }

    custom.forEach { playlist ->
        Spacer(Modifier.height(2.dp))
        PlaylistHeader(
            name = playlist.name,
            url = if (playlist.local) "File on this device" else shortUrl(playlist.url),
            count = store.playlistCount(playlist.id),
            updatedAt = store.playlistUpdatedAt(playlist.id),
            enabled = playlist.enabled,
        )
        ToggleRow(
            title = "Use this playlist",
            caption = "Off hides its channels from the list and stops its updates. The playlist stays saved.",
            checked = playlist.enabled,
            onChange = {
                store.setPlaylistEnabled(playlist.id, it)
                custom = store.customPlaylists()
                onPlaylistsChanged()
            },
        )
        IconActionRow(
            title = if (refreshing) "Updating playlists…" else "Update now",
            icon = Icons.Rounded.Sync,
            tint = accent,
            loading = refreshing,
            onClick = onRefresh,
        )
        IconActionRow("Edit", Icons.Rounded.Edit, accent) { editCustom = playlist }
        IconActionRow("Names editor", Icons.Rounded.Tune, accent) { namesFor = playlist }
        IconActionRow("Delete", Icons.Rounded.Delete, MaterialTheme.colorScheme.error) {
            store.removeCustomPlaylist(playlist.id)
            custom = store.customPlaylists()
            onPlaylistsChanged()
        }
    }
    if (!mainOn && custom.none { it.enabled }) {
        Caption("All playlists are off. Turn on at least one playlist to see its channels.")
    }

    Heading("Add another playlist")
    AddOptionRow(Icons.Rounded.Link, "M3U link", "Paste a playlist web address") { addType = "m3u" }
    AddOptionRow(Icons.Rounded.Dns, "Xtream Codes", "Server, username and password") { addType = "xtream" }
    AddOptionRow(Icons.Rounded.Router, "Stalker portal", "Portal address and MAC") { addType = "stalker" }
    AddOptionRow(Icons.Rounded.FolderOpen, "Local file", "An .m3u file on this device") { filePicker.launch(arrayOf("*/*")) }
    AddOptionRow(Icons.Rounded.PhoneAndroid, "Organize from your phone", "Hide, rename and move channels from a phone on the same Wi-Fi") { addType = "organize" }

    Heading("Channels")
    var tidy by remember { mutableStateOf(store.tidyNames) }
    ToggleRow(
        title = "Tidier channel names",
        caption = "Styled letters such as ⓋⒾⓅ become plain, symbols go, and rows like \"##### SPORTS #####\" that only separate the list are hidden.",
        checked = tidy,
        onChange = {
            tidy = it
            store.tidyNames = it
            onChannelPrefsChanged()
        },
    )
    var sort by remember { mutableStateOf(store.channelSort.coerceIn(0, CHANNEL_SORT_LABELS.lastIndex)) }
    ValueRow(
        title = "Sort channels",
        value = CHANNEL_SORT_LABELS[sort],
        caption = "Playlist order uses your own order from Channels → Rearrange channels when you set one. Popular first puts well-known Malayalam and English movie channels first. English Movies picks Popular first by itself.",
    ) {
        sort = (sort + 1) % CHANNEL_SORT_LABELS.size
        store.channelSort = sort
        onChannelPrefsChanged()
    }
    var numberGroups by remember { mutableStateOf(store.numberEveryGroup) }
    ToggleRow(
        title = "Number every group 1, 2, 3…",
        caption = "Each group counts its channels from 1, and the numbers show beside the channel names.",
        checked = numberGroups,
        onChange = {
            numberGroups = it
            store.numberEveryGroup = it
            onChannelPrefsChanged()
        },
    )
    var oneNumber by remember { mutableStateOf(store.oneNumberForRepeats) }
    ToggleRow(
        title = "Give a channel's repeats one number",
        caption = "A channel listed more than once keeps one number.",
        checked = oneNumber,
        onChange = {
            oneNumber = it
            store.oneNumberForRepeats = it
            onChannelPrefsChanged()
        },
    )
    var openOnFav by remember { mutableStateOf(store.openOnFavorites) }
    ValueRow(
        title = "Open a playlist on",
        value = if (openOnFav) "Favorites" else "All channels",
    ) {
        openOnFav = !openOnFav
        store.openOnFavorites = openOnFav
    }

    Heading("Favorites")
    var favSort by remember { mutableStateOf(store.favoritesSort.coerceIn(0, 1)) }
    ValueRow(
        title = "Sort favorites",
        value = FAVORITES_SORT_LABELS[favSort],
    ) {
        favSort = (favSort + 1) % FAVORITES_SORT_LABELS.size
        store.favoritesSort = favSort
        onChannelPrefsChanged()
    }
    var numberFav by remember { mutableStateOf(store.numberFavorites) }
    ToggleRow(
        title = "Number favorites 1, 2, 3…",
        caption = "In Favorites the list counts from 1.",
        checked = numberFav,
        onChange = {
            numberFav = it
            store.numberFavorites = it
            onChannelPrefsChanged()
        },
    )

    Heading("Updates")
    var updateDays by remember { mutableStateOf(store.updateDays) }
    val updateIndex = UPDATE_DAY_OPTIONS.indexOf(updateDays).coerceAtLeast(0)
    ValueRow(
        title = "Update playlists",
        value = UPDATE_DAY_LABELS[updateIndex],
        caption = "The app refreshes the playlists every time it opens. This sets the extra refresh timer while the app runs.",
    ) {
        updateDays = UPDATE_DAY_OPTIONS[(updateIndex + 1) % UPDATE_DAY_OPTIONS.size]
        store.updateDays = updateDays
    }
    var dailyOn by remember { mutableStateOf(store.dailyRefreshOn) }
    var hourDialog by remember { mutableStateOf(false) }
    ToggleRow(
        title = "Refresh playlists once a day",
        caption = "Refreshes all playlists at the hour you choose. It also runs when the app is closed.",
        checked = dailyOn,
        onChange = {
            dailyOn = it
            store.dailyRefreshOn = it
            DailyRefresh.schedule(context, store)
        },
    )
    if (dailyOn) {
        ValueRow(
            title = "Refresh hour",
            value = String.format(java.util.Locale.US, "%02d:00", store.dailyRefreshHour),
            caption = "The TV may start the refresh a little after this hour.",
        ) { hourDialog = true }
    }

    if (hourDialog) {
        ChoiceDialog(
            title = "Refresh hour",
            options = (0..23).map { String.format(java.util.Locale.US, "%02d:00", it) },
            selectedIndex = store.dailyRefreshHour,
            onSelect = { index ->
                store.dailyRefreshHour = index
                hourDialog = false
                DailyRefresh.schedule(context, store)
            },
            onDismiss = { hourDialog = false },
        )
    }
    if (languageDialog) {
        LanguageMultiDialog(
            selected = chosenLanguages,
            onDone = { names ->
                store.pickLanguages(names)
                chosenLanguages = store.chosenLanguages
                chosenLanguage = store.chosenLanguage
                sort = store.channelSort.coerceIn(0, CHANNEL_SORT_LABELS.lastIndex)
                malayalamUrl = store.playlistUrl
                mainOn = store.mainPlaylistEnabled
                languageDialog = false
                onPlaylistsChanged()
            },
            onDismiss = { languageDialog = false },
        )
    }
    if (editDefault) {
        TextInputDialog(
            title = "Playlist link",
            label = "Playlist URL",
            initial = malayalamUrl,
            onSave = {
                store.playlistUrl = it
                malayalamUrl = store.playlistUrl
                editDefault = false
                onPlaylistsChanged()
            },
            onDismiss = { editDefault = false },
            extraButton = {
                TextButton(onClick = {
                    store.playlistUrl = store.urlForChosenLanguage()
                    malayalamUrl = store.playlistUrl
                    editDefault = false
                    onPlaylistsChanged()
                }) { Text("Use the $chosenLanguage link") }
            },
        )
    }
    editCustom?.let { playlist ->
        EditPlaylistDialog(
            initialName = playlist.name,
            initialUrl = playlist.url,
            onSave = { name, url ->
                store.updateCustomPlaylist(playlist.id, name, url)
                custom = store.customPlaylists()
                editCustom = null
                onPlaylistsChanged()
            },
            onDismiss = { editCustom = null },
        )
    }
    when (addType) {
        "m3u" -> AddPlaylistDialog(
            onAdd = { name, url ->
                store.addCustomPlaylist(name, url)
                custom = store.customPlaylists()
                addType = null
                onPlaylistsChanged()
            },
            onDismiss = { addType = null },
        )
        "xtream" -> XtreamDialog(
            onAdd = { name, url ->
                store.addCustomPlaylist(name, url)
                custom = store.customPlaylists()
                addType = null
                onPlaylistsChanged()
            },
            onDismiss = { addType = null },
        )
        "stalker" -> NoticeDialog(
            title = "Stalker portal",
            text = "Stalker portals are not ready in this version. You can add an M3U link or an Xtream Codes login now.",
            onDismiss = { addType = null },
        )
        "organize" -> NoticeDialog(
            title = "Organize from your phone",
            text = "Organizing channels from a phone is not ready in this version. Use Settings → Channels → Rearrange channels and Names editor for now.",
            onDismiss = { addType = null },
        )
    }
}

@Composable
private fun NoticeDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun PlaylistHeader(name: String, url: String, count: Int?, updatedAt: Long, enabled: Boolean) {
    val accent = LocalAppearance.current.accent
    val badgeColor = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant
    GlassRow(onClick = null) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = Color(0xFF04121A), modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = name,
                        color = if (enabled) Color.White else Color.White.copy(alpha = 0.55f),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = url,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = if (enabled) "Active" else "Off",
                    color = badgeColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = count?.toString() ?: "—",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = formatUpdated(updatedAt),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun IconActionRow(
    title: String,
    icon: ImageVector,
    tint: Color,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    GlassRow(onClick = if (loading) null else onClick) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    color = tint,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(19.dp),
                )
            } else {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(title, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AddOptionRow(icon: ImageVector, title: String, caption: String, onClick: () -> Unit) {
    val accent = LocalAppearance.current.accent
    GlassRow(onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(caption, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun NamesEditor(
    store: ChannelStore,
    playlist: Playlist,
    onChanged: () -> Unit,
    onBack: () -> Unit,
) {
    val accent = LocalAppearance.current.accent
    val raw = remember(playlist.id) { store.channelsOfPlaylist(playlist) }
    var renames by remember { mutableStateOf(store.channelRenames()) }
    var editing by remember { mutableStateOf<Channel?>(null) }

    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back to playlists",
            onClick = onBack,
        )
        Spacer(Modifier.width(10.dp))
        Text("Names editor", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
    }
    Caption("Press the edit button on a channel to give it a new name. The app keeps your names every time it opens.")
    val renamedCount = raw.count { channelKey(it) in renames }
    if (renamedCount > 0) {
        ActionRow("Reset all names", "$renamedCount renamed") {
            store.clearRenames()
            renames = store.channelRenames()
            onChanged()
        }
    }
    if (raw.isEmpty()) {
        Caption("This playlist has no channels yet. Refresh the playlists first.")
    }
    raw.forEach { channel ->
        val key = channelKey(channel)
        val ownName = renames[key]
        GlassRow(onClick = null) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = ownName ?: channel.name,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (ownName != null) {
                        Text(
                            text = "Playlist name: ${channel.name}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                GlassIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = "Rename channel",
                    tint = accent,
                    onClick = { editing = channel },
                )
            }
        }
    }
    editing?.let { channel ->
        val key = channelKey(channel)
        TextInputDialog(
            title = "Rename channel",
            label = "New name",
            initial = renames[key] ?: channel.name,
            onSave = { newName ->
                store.renameChannel(key, newName)
                renames = store.channelRenames()
                editing = null
                onChanged()
            },
            onDismiss = { editing = null },
            extraButton = {
                if (key in renames) {
                    TextButton(onClick = {
                        store.renameChannel(key, null)
                        renames = store.channelRenames()
                        editing = null
                        onChanged()
                    }) { Text("Use the playlist name") }
                }
            },
        )
    }
}

@Composable
private fun EditPlaylistDialog(
    initialName: String,
    initialUrl: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var url by remember { mutableStateOf(initialUrl) }
    val valid = name.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Name") },
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("M3U link") },
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(name.trim(), url.trim()) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun XtreamDialog(onAdd: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    val valid = (server.trim().startsWith("http://") || server.trim().startsWith("https://")) &&
        user.isNotBlank() && pass.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Xtream Codes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Name (optional)") },
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Server (http://host:port)") },
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Username") },
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val base = server.trim().trimEnd('/')
                val url = "$base/get.php?username=${java.net.URLEncoder.encode(user.trim(), "UTF-8")}" +
                    "&password=${java.net.URLEncoder.encode(pass, "UTF-8")}&type=m3u_plus&output=ts"
                val label = name.trim().ifBlank {
                    server.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
                }.ifBlank { "Xtream" }
                onAdd(label, url)
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AddPlaylistDialog(onAdd: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val valid = name.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Name") },
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("M3U link") },
                    shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onAdd(name.trim(), url.trim()) }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ChannelsSection(
    store: ChannelStore,
    allChannels: List<Channel>,
    onChannelPrefsChanged: () -> Unit,
    scroll: ScrollState,
    viewport: State<IntRange>,
) {
    var mode by remember { mutableStateOf("main") }
    var hidden by remember { mutableStateOf(store.hiddenChannels) }
    var hideDead by remember { mutableStateOf(store.hideDeadChannels) }
    // Bumped when a dead channel becomes visible again, so its red icon goes away.
    var deadTick by remember { mutableIntStateOf(0) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var ordered by remember(allChannels) { mutableStateOf(store.visibleChannels(allChannels)) }
    val accent = LocalAppearance.current.accent
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    when (mode) {
        "order" -> {
            BackHandler { mode = "main" }
            val density = LocalDensity.current
            // One row is 64.dp high, plus the 10.dp gap between rows.
            val pitch = with(density) { 74.dp.toPx() }
            var draggedKey by remember { mutableStateOf<String?>(null) }
            var dragFrom by remember { mutableIntStateOf(-1) }
            var dragOffset by remember { mutableFloatStateOf(0f) }
            var pointerY by remember { mutableFloatStateOf(0f) }
            val dragTarget = if (draggedKey == null) {
                -1
            } else {
                (dragFrom + (dragOffset / pitch).roundToInt()).coerceIn(0, ordered.lastIndex)
            }

            fun endDrag(save: Boolean) {
                if (draggedKey == null) return
                // Read the latest positions here. Do not use dragTarget from the last draw: it can be old.
                val from = dragFrom.coerceIn(0, ordered.lastIndex)
                val to = (from + (dragOffset / pitch).roundToInt()).coerceIn(0, ordered.lastIndex)
                if (save && to != from) {
                    ordered = ordered.toMutableList().apply { add(to, removeAt(from)) }
                }
                draggedKey = null
                dragFrom = -1
                dragOffset = 0f
                if (save) {
                    store.setChannelOrder(ordered.map { channelKey(it) })
                    onChannelPrefsChanged()
                }
            }

            // Scroll the list when the finger is near the top or bottom edge of the screen.
            LaunchedEffect(draggedKey) {
                if (draggedKey == null) return@LaunchedEffect
                val edge = with(density) { 110.dp.toPx() }
                val step = with(density) { 10.dp.toPx() }
                while (true) {
                    delay(16)
                    val bounds = viewport.value
                    val speed = when {
                        pointerY < bounds.first + edge -> -step
                        pointerY > bounds.last - edge -> step
                        else -> 0f
                    }
                    if (speed != 0f) {
                        val consumed = scroll.scrollBy(speed)
                        if (consumed != 0f) dragOffset += consumed
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to channels",
                    onClick = { mode = "main" },
                )
                Spacer(Modifier.width(10.dp))
                Text("Rearrange channels", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
            Caption("On a touchscreen, drag the handle up or down. On a TV remote, use the arrows. The app keeps this order every time it opens.")
            ordered.forEachIndexed { index, channel ->
                val ck = channelKey(channel)
                key(ck) {
                    val dragging = draggedKey == ck
                    val shift = when {
                        draggedKey == null -> 0f
                        dragging -> dragOffset
                        dragFrom < dragTarget && index in (dragFrom + 1)..dragTarget -> -pitch
                        dragTarget in 0 until dragFrom && index in dragTarget until dragFrom -> pitch
                        else -> 0f
                    }
                    var handleTop by remember { mutableFloatStateOf(0f) }
                    GlassRow(
                        modifier = Modifier
                            .zIndex(if (dragging) 1f else 0f)
                            .graphicsLayer { translationY = shift },
                        onClick = null,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(64.dp).padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${index + 1}",
                                color = accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(26.dp),
                            )
                            Box(
                                Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.07f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!channel.logo.isNullOrBlank()) {
                                    AsyncImage(
                                        model = channel.logo,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize().padding(3.dp),
                                        contentScale = ContentScale.Fit,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.LiveTv,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = channel.name,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (channel.group.isNotBlank()) {
                                    Text(
                                        text = channel.group,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            GlassIconButton(
                                icon = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Move up",
                                enabled = index > 0,
                                onClick = {
                                    if (index > 0) {
                                        ordered = ordered.toMutableList().apply { add(index - 1, removeAt(index)) }
                                        store.setChannelOrder(ordered.map { channelKey(it) })
                                        onChannelPrefsChanged()
                                    }
                                },
                            )
                            Spacer(Modifier.width(6.dp))
                            GlassIconButton(
                                icon = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Move down",
                                enabled = index < ordered.lastIndex,
                                onClick = {
                                    if (index < ordered.lastIndex) {
                                        ordered = ordered.toMutableList().apply { add(index + 1, removeAt(index)) }
                                        store.setChannelOrder(ordered.map { channelKey(it) })
                                        onChannelPrefsChanged()
                                    }
                                },
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (dragging) accent else Color.White.copy(alpha = 0.08f))
                                    .onGloballyPositioned { handleTop = it.positionInWindow().y }
                                    .pointerInput(ck) {
                                        detectDragGestures(
                                            onDragStart = { offset ->
                                                val at = ordered.indexOfFirst { channelKey(it) == ck }
                                                if (at >= 0) {
                                                    draggedKey = ck
                                                    dragFrom = at
                                                    dragOffset = 0f
                                                    pointerY = handleTop + offset.y
                                                }
                                            },
                                            onDragEnd = { endDrag(true) },
                                            onDragCancel = { endDrag(false) },
                                            onDrag = { change, amount ->
                                                if (draggedKey != null) {
                                                    change.consume()
                                                    pointerY += amount.y
                                                    dragOffset += amount.y
                                                }
                                            },
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Drag to move this channel",
                                    tint = if (dragging) Color(0xFF04121A) else accent,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }
            ActionRow("Reset to the playlist order", "Removes your own channel order.") {
                store.clearChannelOrder()
                ordered = store.visibleChannels(allChannels)
                onChannelPrefsChanged()
            }
        }

        "hidden" -> {
            BackHandler { mode = "main" }
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to channels",
                    onClick = { mode = "main" },
                )
                Spacer(Modifier.width(10.dp))
                Text("Hidden channels", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
            val deadUrls = remember(hidden, hideDead, deadTick) {
                if (hideDead) store.deadChannelUrls() else emptySet()
            }
            // Dead channels from the link test show here too, so the viewer can see why they are hidden.
            val hiddenList = allChannels.filter { channelKey(it) in hidden || (hideDead && it.url in deadUrls) }
            if (hiddenList.isEmpty()) {
                Caption("No hidden channels. Press and hold OK on a channel, or press the eye button, to hide it. Channels whose link is down show here too.")
            } else {
                ActionRow("Show all channels", "Brings back every hidden channel.") {
                    store.showAllChannels()
                    store.markDeadChannelsWorking()
                    hidden = store.hiddenChannels
                    deadTick++
                    onChannelPrefsChanged()
                }
                hiddenList.forEach { channel ->
                    val dead = hideDead && channel.url in deadUrls
                    GlassRow(onClick = null) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (dead) {
                                        Icon(
                                            imageVector = Icons.Rounded.LinkOff,
                                            contentDescription = "Link is down",
                                            tint = Color(0xFFFF5252),
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = channel.name,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (channel.group.isNotBlank()) {
                                    Text(
                                        text = channel.group,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (dead) {
                                    Text(
                                        text = "Link is down.",
                                        color = Color(0xFFFF5252),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            GlassIconButton(
                                icon = Icons.Rounded.Visibility,
                                contentDescription = "Show channel",
                                tint = accent,
                                onClick = {
                                    store.showChannel(channelKey(channel))
                                    hidden = store.hiddenChannels
                                    if (dead) {
                                        // Test the channel's links again. Another link may work while this one is down.
                                        store.markChannelWorking(channel.url)
                                        scope.launch {
                                            store.retestChannelLinks(channel)
                                            deadTick++
                                            onChannelPrefsChanged()
                                        }
                                    }
                                    deadTick++
                                    onChannelPrefsChanged()
                                },
                            )
                        }
                    }
                }
            }
        }

        else -> {
            Heading("Channel list")
            val deadCount = if (hideDead) {
                val deadUrls = store.deadChannelUrls()
                allChannels.count { it.url in deadUrls && channelKey(it) !in hidden }
            } else 0
            ValueRow(
                title = "Hidden channels",
                value = if (hidden.isEmpty() && deadCount == 0) "None" else "${hidden.size + deadCount}",
                caption = "Hold OK on a channel in the Live list (or press Menu), then choose Hide this channel. The eye button does the same. Hidden channels do not show in Live or Search. Channels whose link is down also show here, with a red icon.",
            ) { mode = "hidden" }
            ActionRow(
                title = "Rearrange channels",
                caption = "Change the channel order. The app keeps this order every time it opens.",
            ) { mode = "order" }
            ActionRow(
                title = if (testing) "Testing all channels…" else "Test all channels",
                caption = testResult ?: "Check every channel link now and hide the dead ones. ${store.checkedAgoText()}",
            ) {
                if (!testing) {
                    testing = true
                    testResult = null
                    scope.launch {
                        val (working, dead) = store.testAllChannels()
                        testResult = "$working channels work, $dead did not answer. ${store.checkedAgoText()}"
                        testing = false
                        onChannelPrefsChanged()
                    }
                }
            }
            ToggleRow(
                title = "Hide channels that do not play",
                caption = "The app tests the channel links when the playlist refreshes, and a channel that fails to play is hidden at once. On: channels that do not work are hidden, and they show in Hidden channels with a red icon. Off: all channels stay in the list, even when a link is down for now. On by default.",
                checked = hideDead,
                onChange = {
                    hideDead = it
                    store.hideDeadChannels = it
                    DailyRefresh.schedule(context, store)
                    onChannelPrefsChanged()
                },
            )
        }
    }
}

@Composable
private fun StaticValueRow(title: String, value: String, caption: String? = null) {
    val accent = LocalAppearance.current.accent
    GlassRow(onClick = null) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (caption != null) {
                    Text(
                        text = caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(text = value, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private val FONT_SIZE_NAMES = listOf("Small", "Medium", "Large", "Extra large")
private val LOGO_STYLE_NAMES = listOf("Rounded", "Square", "Circle")
private val BANNER_SECONDS = listOf(3, 4, 5, 6, 8)
private val RESTART_SECONDS = listOf(0, 10, 20, 30)
private val ZOOM_PERCENTS = listOf(100, 110, 125, 150)
private val AUDIO_LANGUAGES = listOf(
    "Not set" to null,
    "Malayalam" to "ml",
    "English" to "en",
    "Hindi" to "hi",
    "Tamil" to "ta",
    "Telugu" to "te",
    "Kannada" to "kn",
    "Marathi" to "mr",
)

@Composable
private fun AppearanceSection(store: ChannelStore, onAppearanceChanged: () -> Unit) {
    var accentIndex by remember { mutableStateOf(store.accentIndex) }
    var backgroundIndex by remember { mutableStateOf(store.backgroundIndex) }
    var transparency by remember { mutableStateOf(store.panelTransparency) }
    var fontSize by remember { mutableStateOf(store.fontSize) }
    var bigLogos by remember { mutableStateOf(store.bigLogos) }
    var logoStyle by remember { mutableStateOf(store.logoStyle) }
    var twoLine by remember { mutableStateOf(store.twoLineNames) }
    var numbers by remember { mutableStateOf(store.showChannelNumbers) }
    var solidBar by remember { mutableStateOf(store.solidInfoBar) }
    var spinner by remember { mutableStateOf(store.loadingSpinner) }
    var showAll by remember { mutableStateOf(store.showAllChannels) }
    var showFav by remember { mutableStateOf(store.showFavoritesGroup) }
    var showRecent by remember { mutableStateOf(store.showRecentGroup) }
    var counts by remember { mutableStateOf(store.groupCounts) }
    var favoritesOnly by remember { mutableStateOf(store.favoritesOnly) }
    var smallVideo by remember { mutableStateOf(store.smallVideoWindow) }
    var favFirst by remember { mutableStateOf(store.searchFavoritesFirst) }
    var searchHistory by remember { mutableStateOf(store.searchHistoryOn) }
    var showSource by remember { mutableStateOf(store.showPlaylistAndGroup) }
    var badges by remember { mutableStateOf(store.showStreamBadges) }
    var showClock by remember { mutableStateOf(store.showClock) }
    var bannerSec by remember { mutableStateOf(store.bannerTimeoutSeconds) }
    var cacheCleared by remember { mutableStateOf(false) }
    val accent = LocalAppearance.current.accent
    val context = LocalContext.current

    ValueRow("Accent colour", ACCENTS[accentIndex.mod(ACCENTS.size)].name) {
        accentIndex = (accentIndex + 1) % ACCENTS.size
        store.accentIndex = accentIndex
        onAppearanceChanged()
    }
    val currentAccent = ACCENTS[accentIndex.mod(ACCENTS.size)].name
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ACCENTS.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { choice ->
                    Box(
                        Modifier
                            .size(if (choice.name == currentAccent) 26.dp else 20.dp)
                            .clip(RoundedCornerShape(50))
                            .background(choice.color)
                            .then(if (choice.name == currentAccent) Modifier.border(2.dp, Color.White, RoundedCornerShape(50)) else Modifier),
                    )
                }
            }
        }
    }
    ValueRow("Background", BACKGROUNDS[backgroundIndex.mod(BACKGROUNDS.size)].name) {
        backgroundIndex = (backgroundIndex + 1) % BACKGROUNDS.size
        store.backgroundIndex = backgroundIndex
        onAppearanceChanged()
    }
    val currentBg = BACKGROUNDS[backgroundIndex.mod(BACKGROUNDS.size)].name
    Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BACKGROUNDS.chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { choice ->
                    val selected = choice.name == currentBg
                    Box(
                        Modifier
                            .size(width = if (selected) 52.dp else 44.dp, height = 28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(choice.glowA.copy(alpha = 0.85f), choice.middle, choice.bottom),
                                ),
                            )
                            .background(
                                Brush.radialGradient(
                                    listOf(choice.glowB.copy(alpha = 0.75f), Color.Transparent),
                                    center = androidx.compose.ui.geometry.Offset(0f, 0f),
                                    radius = 90f,
                                ),
                            )
                            .then(if (selected) Modifier.border(2.dp, Color.White, RoundedCornerShape(9.dp)) else Modifier),
                    )
                }
            }
        }
    }
    ValueRow("Font size", FONT_SIZE_NAMES[fontSize.coerceIn(0, FONT_SIZE_NAMES.lastIndex)]) {
        fontSize = (fontSize + 1) % FONT_SIZE_NAMES.size
        store.fontSize = fontSize
        onAppearanceChanged()
    }
    ValueRow("Panel transparency", "$transparency %", "The glass panels stay see-through. 0 % is the most solid.") {
        transparency = listOf(0, 20, 40, 60).let { list ->
            list[(list.indexOf(transparency).coerceAtLeast(0) + 1) % list.size]
        }
        store.panelTransparency = transparency
        onAppearanceChanged()
    }
    ToggleRow(
        title = "Solid black info bar",
        caption = "The player's top and bottom bars are solid black instead of see-through.",
        checked = solidBar,
        onChange = {
            solidBar = it
            store.solidInfoBar = it
            onAppearanceChanged()
        },
    )
    ToggleRow(
        title = "Loading spinner",
        caption = "The spinning wheel while a channel opens or changes.",
        checked = spinner,
        onChange = {
            spinner = it
            store.loadingSpinner = it
            onAppearanceChanged()
        },
    )
    Heading("Channels")
    ToggleRow(
        title = "Bigger channel logos",
        caption = "Shows larger channel logos in the channel list.",
        checked = bigLogos,
        onChange = {
            bigLogos = it
            store.bigLogos = it
            onAppearanceChanged()
        },
    )
    ValueRow("Logo style", LOGO_STYLE_NAMES[logoStyle.coerceIn(0, LOGO_STYLE_NAMES.lastIndex)]) {
        logoStyle = (logoStyle + 1) % LOGO_STYLE_NAMES.size
        store.logoStyle = logoStyle
        onAppearanceChanged()
    }
    ToggleRow(
        title = "Two-line channel names",
        caption = "Long channel names use two lines in the list.",
        checked = twoLine,
        onChange = {
            twoLine = it
            store.twoLineNames = it
            onAppearanceChanged()
        },
    )
    ToggleRow(
        title = "Show channel numbers",
        caption = "Numbers show beside channels in the list. Turn numbering on in Playlists.",
        checked = numbers,
        onChange = {
            numbers = it
            store.showChannelNumbers = it
            onAppearanceChanged()
        },
    )
    ActionRow(
        title = if (cacheCleared) "Picture cache cleared" else "Clear picture cache",
        caption = "Channel logos load again from the playlist.",
    ) {
        runCatching {
            coil3.SingletonImageLoader.get(context).let {
                it.memoryCache?.clear()
                it.diskCache?.clear()
            }
        }
        cacheCleared = true
    }
    Heading("Groups list")
    ToggleRow(
        title = "Show \"All channels\"",
        checked = showAll,
        onChange = {
            showAll = it
            store.showAllChannels = it
            onAppearanceChanged()
        },
    )
    ToggleRow(
        title = "Show \"Favorites\"",
        checked = showFav,
        onChange = {
            showFav = it
            store.showFavoritesGroup = it
            onAppearanceChanged()
        },
    )
    ToggleRow(
        title = "Show \"Recent\"",
        checked = showRecent,
        onChange = {
            showRecent = it
            store.showRecentGroup = it
            onAppearanceChanged()
        },
    )
    ToggleRow(
        title = "Channel counts beside the groups",
        checked = counts,
        onChange = {
            counts = it
            store.groupCounts = it
            onAppearanceChanged()
        },
    )
    ToggleRow(
        title = "Show Favorites only",
        caption = "The groups list offers only your favorites, and the channel list opens on them.",
        checked = favoritesOnly,
        onChange = {
            favoritesOnly = it
            store.favoritesOnly = it
            onAppearanceChanged()
        },
    )
    Heading("Screens")
    ToggleRow(
        title = "Channel list with a small video window",
        caption = "Phones and tablets: a tapped channel plays in a small window above the list. Off: it opens full screen.",
        checked = smallVideo,
        onChange = {
            smallVideo = it
            store.smallVideoWindow = it
            onAppearanceChanged()
        },
    )
    Heading("Search")
    ToggleRow(
        title = "Favorites first in search",
        checked = favFirst,
        onChange = {
            favFirst = it
            store.searchFavoritesFirst = it
            onAppearanceChanged()
        },
    )
    ToggleRow(
        title = "Remember recent searches",
        caption = "Your last search words show under the search field.",
        checked = searchHistory,
        onChange = {
            searchHistory = it
            store.searchHistoryOn = it
            if (!it) store.clearRecentSearches()
            onAppearanceChanged()
        },
    )
    Heading("Info bar")
    ToggleRow(
        title = "Show video and sound details",
        caption = "The picture resolution and the selected quality beside the channel's name.",
        checked = badges,
        onChange = {
            badges = it
            store.showStreamBadges = it
            onAppearanceChanged()
        },
    )
    ToggleRow(
        title = "Show playlist and group name in the info bar",
        checked = showSource,
        onChange = {
            showSource = it
            store.showPlaylistAndGroup = it
            onAppearanceChanged()
        },
    )
    ValueRow("Info bar stays for", "$bannerSec s") {
        bannerSec = BANNER_SECONDS[(BANNER_SECONDS.indexOf(bannerSec).coerceAtLeast(0) + 1) % BANNER_SECONDS.size]
        store.bannerTimeoutSeconds = bannerSec
        onAppearanceChanged()
    }
    ToggleRow(
        title = "Show clock",
        caption = "The time shows in the player's info bar.",
        checked = showClock,
        onChange = {
            showClock = it
            store.showClock = it
            onAppearanceChanged()
        },
    )
    Caption("The colours below the accent are $accent on the glass panels.")
}

@Composable
private fun PlaybackSection(store: ChannelStore, onDefaultAspectChanged: (Int) -> Unit) {
    var buffer by remember { mutableStateOf(store.bufferPreset) }
    var aspect by remember { mutableStateOf(store.defaultAspect) }
    var highest by remember { mutableStateOf(store.alwaysHighestQuality) }
    var softwareVideo by remember { mutableStateOf(store.preferSoftwareVideo) }
    var blackSwitch by remember { mutableStateOf(store.blackOnSwitch) }
    var restartSec by remember { mutableStateOf(store.restartStuckSeconds) }
    var matchRefresh by remember { mutableStateOf(store.matchRefreshRate) }
    var surround by remember { mutableStateOf(store.preferSurround) }
    var failover by remember { mutableStateOf(store.failoverToOtherPlaylists) }
    var autoNext by remember { mutableStateOf(store.autoNextOnFailure) }
    var pipHome by remember { mutableStateOf(store.pipOnHome) }
    var sideGestures by remember { mutableStateOf(store.touchSideGestures) }
    var followTilt by remember { mutableStateOf(store.followTilt) }
    var audioLang by remember { mutableStateOf(store.preferredAudioLanguage) }
    var subsAll by remember { mutableStateOf(store.subtitlesForAll) }
    var englishSubs by remember { mutableStateOf(store.englishSubtitles) }
    var zoom by remember { mutableStateOf(store.zoomPercent) }
    var audioDialog by remember { mutableStateOf(false) }

    ValueRow(
        title = "Buffer size",
        value = BUFFER_NAMES[buffer.coerceIn(0, 3)],
        caption = "A bigger buffer helps when channels pause to load. A smaller buffer changes channels faster on a good connection.",
    ) {
        buffer = (buffer + 1) % BUFFER_NAMES.size
        store.bufferPreset = buffer
    }
    ToggleRow(
        title = "Always highest quality",
        caption = "Off: automatic — the quality follows your connection.",
        checked = highest,
        onChange = {
            highest = it
            store.alwaysHighestQuality = it
        },
    )
    ToggleRow(
        title = "Black screen while switching channels",
        caption = "Off: the last picture stays on screen while the next channel loads.",
        checked = blackSwitch,
        onChange = {
            blackSwitch = it
            store.blackOnSwitch = it
        },
    )
    ValueRow(
        title = "Restart a channel stuck loading after",
        value = if (restartSec == 0) "Off" else "$restartSec s",
    ) {
        restartSec = RESTART_SECONDS[(RESTART_SECONDS.indexOf(restartSec).coerceAtLeast(0) + 1) % RESTART_SECONDS.size]
        store.restartStuckSeconds = restartSec
    }
    Heading("Picture and sound")
    ToggleRow(
        title = "Match TV refresh rate to video",
        caption = "Removes judder on 25/50 fps channels. The screen may blink when it switches.",
        checked = matchRefresh,
        onChange = {
            matchRefresh = it
            store.matchRefreshRate = it
        },
    )
    ToggleRow(
        title = "Prefer surround sound (5.1/7.1) when a channel has it",
        caption = "On: the player picks the sound track with the most channels.",
        checked = surround,
        onChange = {
            surround = it
            store.preferSurround = it
        },
    )
    ToggleRow(
        title = "Prefer software video decoder",
        caption = "Turn on if a channel shows a green or broken picture.",
        checked = softwareVideo,
        onChange = {
            softwareVideo = it
            store.preferSoftwareVideo = it
        },
    )
    StaticValueRow(
        title = "Subtitle style",
        value = "TV settings",
        caption = "Subtitles use the device's caption style. Change it in the device's Accessibility settings.",
    )
    Heading("Live TV")
    ToggleRow(
        title = "Play from another playlist when a channel can't play",
        caption = "The app tries the same channel name from your other playlists.",
        checked = failover,
        onChange = {
            failover = it
            store.failoverToOtherPlaylists = it
        },
    )
    ToggleRow(
        title = "Go to the next channel when a channel can't play",
        caption = "The app tries the channel again once. If it still fails, it moves to the next channel in the list. Off: the error stays on screen.",
        checked = autoNext,
        onChange = {
            autoNext = it
            store.autoNextOnFailure = it
        },
    )
    Heading("More")
    ToggleRow(
        title = "Picture-in-picture when Home is pressed",
        caption = "Android 8 and later: the channel keeps playing in a small window.",
        checked = pipHome,
        onChange = {
            pipHome = it
            store.pipOnHome = it
        },
    )
    ToggleRow(
        title = "Brightness and volume gestures",
        caption = "Phones and tablets: while watching, swipe up or down on the left half of the picture to change brightness, and on the right half to change volume.",
        checked = sideGestures,
        onChange = {
            sideGestures = it
            store.touchSideGestures = it
        },
    )
    ToggleRow(
        title = "Turn with the device, even with auto-rotate off",
        caption = "Phones and tablets: the screen turns with the device on every screen.",
        checked = followTilt,
        onChange = {
            followTilt = it
            store.followTilt = it
        },
    )
    Heading("For all channels")
    ValueRow(
        title = "Audio language",
        value = AUDIO_LANGUAGES.firstOrNull { it.second == audioLang }?.first ?: "Not set",
        caption = "Pick the sound language when a channel has more than one. The channel's own choice in the player still wins.",
    ) { audioDialog = true }
    ToggleRow(
        title = "Subtitles on",
        caption = "Subtitles start on for every channel that has a subtitle stream.",
        checked = subsAll,
        onChange = {
            subsAll = it
            store.subtitlesForAll = it
        },
    )
    ToggleRow(
        title = "Subtitles on for English channels",
        caption = "Subtitles start on when the channel's sound is English.",
        checked = englishSubs,
        onChange = {
            englishSubs = it
            store.englishSubtitles = it
        },
    )
    ValueRow(
        title = "Display mode",
        value = ASPECT_NAMES[aspect.coerceIn(0, 2)],
        caption = "Fit, Fill or Zoom for all channels. Set a channel's own mode in the player; \"Apply to all channels\" there also changes this.",
    ) {
        aspect = (aspect + 1) % ASPECT_NAMES.size
        store.defaultAspect = aspect
        onDefaultAspectChanged(aspect)
    }
    ValueRow(
        title = "Zoom",
        value = "$zoom %",
        caption = "Makes the picture bigger on every channel.",
    ) {
        zoom = ZOOM_PERCENTS[(ZOOM_PERCENTS.indexOf(zoom).coerceAtLeast(0) + 1) % ZOOM_PERCENTS.size]
        store.zoomPercent = zoom
    }
    Caption("Buffer and decoder changes apply the next time a channel starts.")
    Caption("Options from the original app that need the TV guide, archive, films and series, multi-view or recording are not in this app yet.")

    if (audioDialog) {
        ChoiceDialog(
            title = "Audio language",
            options = AUDIO_LANGUAGES.map { it.first },
            selectedIndex = AUDIO_LANGUAGES.indexOfFirst { it.second == audioLang }.coerceAtLeast(0),
            onSelect = { index ->
                audioLang = AUDIO_LANGUAGES[index].second
                store.preferredAudioLanguage = audioLang
                audioDialog = false
            },
            onDismiss = { audioDialog = false },
        )
    }
}

@Composable
private fun RemoteSection(store: ChannelStore, onOpenExtra: (SettingsExtra) -> Unit) {
    var upDownZap by remember { mutableStateOf(store.upDownZap) }
    var invert by remember { mutableStateOf(store.invertChannelKeys) }
    var leftRight by remember { mutableStateOf(store.leftRightZap) }
    var okList by remember { mutableStateOf(store.okOpensChannelList) }
    var okInfo by remember { mutableStateOf(store.okShowsInfo) }
    var wrap by remember { mutableStateOf(store.wrapLists) }
    var media by remember { mutableStateOf(store.mediaButtons) }

    ValueRow(
        title = "Up / Down while watching",
        value = if (upDownZap) "Up and Down: change channel" else "Up: next channel · Down: options",
        caption = "Menu or a long press of OK always opens the options. CH+ and CH− always change channel.",
    ) {
        upDownZap = !upDownZap
        store.upDownZap = upDownZap
    }
    ToggleRow(
        title = "Swap channel up and down",
        caption = "Up and CH+ go to the previous channel, Down and CH− to the next.",
        checked = invert,
        onChange = {
            invert = it
            store.invertChannelKeys = it
        },
    )
    ToggleRow(
        title = "Left / Right change channel",
        caption = "When on, Left goes to the previous channel and Right to the next while watching.",
        checked = leftRight,
        onChange = {
            leftRight = it
            store.leftRightZap = it
        },
    )
    ToggleRow(
        title = "OK opens the channel list",
        caption = "OK over the playing channel opens the channel list. Hold OK or press Menu for the player options.",
        checked = okList,
        onChange = {
            okList = it
            store.okOpensChannelList = it
            if (it) {
                okInfo = false
                store.okShowsInfo = false
            }
        },
    )
    ToggleRow(
        title = "OK shows the info bar",
        caption = "Hold OK or press Menu for the player options.",
        checked = okInfo,
        onChange = {
            okInfo = it
            store.okShowsInfo = it
            if (it) {
                okList = false
                store.okOpensChannelList = false
            }
        },
    )
    ToggleRow(
        title = "Loop lists",
        caption = "Down on the last channel goes back to the first. The channel list and the option cards also go round the other way.",
        checked = wrap,
        onChange = {
            wrap = it
            store.wrapLists = it
        },
    )
    ToggleRow(
        title = "Media buttons change channel",
        caption = "Next and Previous on headphones, Bluetooth remotes and car steering wheels switch channels, and Play/Pause pauses.",
        checked = media,
        onChange = {
            media = it
            store.mediaButtons = it
        },
    )
    ActionRow(
        title = "Option cards (show, hide, order)",
        caption = "Choose which cards show in the player and in what order.",
    ) { onOpenExtra(SettingsExtra.OPTION_CARDS) }
    ActionRow(
        title = "Remote buttons",
        caption = "Give the remote's buttons your own action in the player.",
    ) { onOpenExtra(SettingsExtra.REMOTE_BUTTONS) }
    Heading("Player controls")
    Caption("The player keeps every control in one row: Aspect, Quality, Audio, Subtitles, Sleep, More, Previous, Play/Pause and Next.")
}

@Composable
private fun SettingsExtraPage(extra: SettingsExtra, store: ChannelStore, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val backFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) { runCatching { backFocus.requestFocus() } }
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to remote control",
                modifier = Modifier.focusRequester(backFocus),
                onClick = onBack,
            )
            Spacer(Modifier.width(10.dp))
            Text(extra.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (extra) {
                SettingsExtra.OPTION_CARDS -> OptionCardsPage(store)
                SettingsExtra.REMOTE_BUTTONS -> RemoteButtonsPage(store)
            }
        }
    }
}

private val OPTION_CARD_TITLES = mapOf(
    "previous" to "Previous channel",
    "playpause" to "Play / Pause",
    "next" to "Next channel",
    "aspect" to "Aspect ratio",
    "quality" to "Quality",
    "audio" to "Audio",
    "subtitles" to "Subtitles",
    "sleep" to "Sleep timer",
    "more" to "More",
)

/** Settings → Remote control → Option cards: which cards show in the player, and their order. */
@Composable
private fun OptionCardsPage(store: ChannelStore) {
    var cards by remember { mutableStateOf(store.optionCards()) }
    var hidden by remember { mutableStateOf(store.hiddenOptionCards) }
    var reorder by remember { mutableStateOf(false) }
    Caption(
        if (reorder) "Move a card with the arrows beside it. The cards are in the new order right away."
        else "OK shows or hides a card in the player. Use \"Change the order\" to move the cards."
    )
    ActionRow(if (reorder) "Show or hide cards" else "Change the order") { reorder = !reorder }
    cards.forEachIndexed { index, id ->
        val title = OPTION_CARD_TITLES[id] ?: id
        if (reorder) {
            GlassRow(onClick = null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (index > 0) {
                        GlassIconButton(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Move $title up",
                            size = 40.dp,
                            modifier = Modifier.padding(start = 8.dp),
                        ) {
                            cards = cards.toMutableList().also { list -> val item = list[index]; list[index] = list[index - 1]; list[index - 1] = item }
                            store.setOptionCards(cards)
                        }
                    }
                    if (index < cards.lastIndex) {
                        GlassIconButton(
                            icon = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Move $title down",
                            size = 40.dp,
                            modifier = Modifier.padding(start = 8.dp),
                        ) {
                            cards = cards.toMutableList().also { list -> val item = list[index]; list[index] = list[index + 1]; list[index + 1] = item }
                            store.setOptionCards(cards)
                        }
                    }
                }
            }
        } else {
            val isHidden = id in hidden
            ValueRow(title = title, value = if (isHidden) "Hidden" else "Shown") {
                hidden = if (isHidden) hidden - id else hidden + id
                store.hiddenOptionCards = hidden
            }
        }
    }
}

/** Settings → Remote control → Remote buttons: the remote's buttons, each given an action in the player. */
@Composable
private fun RemoteButtonsPage(store: ChannelStore) {
    var actions by remember { mutableStateOf(store.remoteButtonActions()) }
    var pick by remember { mutableStateOf<Int?>(null) }
    Caption("Give the remote's buttons your own action in the player. A button without a choice keeps its normal job.")
    RemoteButtons.KEYS.forEach { (code, label) ->
        val current = actions[code]
        ValueRow(title = label, value = RemoteButtons.label(current)) { pick = code }
    }
    if (actions.isNotEmpty()) {
        ActionRow("Restore defaults", "All buttons keep their normal job again.") {
            actions = emptyMap()
            store.setRemoteButtonActions(emptyMap())
        }
    }
    val key = pick
    if (key != null) {
        ChoiceDialog(
            title = RemoteButtons.keyLabel(key),
            options = listOf("Default") + RemoteButtons.ACTIONS.map { it.second },
            selectedIndex = actions[key]?.let { action -> 1 + RemoteButtons.ACTIONS.indexOfFirst { it.first == action } } ?: 0,
            onSelect = { index ->
                val next = actions.toMutableMap()
                if (index == 0) next.remove(key) else next[key] = RemoteButtons.ACTIONS[index - 1].first
                actions = next
                store.setRemoteButtonActions(next)
                pick = null
            },
            onDismiss = { pick = null },
        )
    }
}

@Composable
private fun SyncSection(store: ChannelStore) {
    val context = LocalContext.current
    val accent = LocalAppearance.current.accent
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(store.syncMode) }
    var modeDialog by remember { mutableStateOf(false) }
    val host = remember { LanSyncHost(context.applicationContext, store) }
    var hosting by remember { mutableStateOf(false) }
    DisposableEffect(host, mode) {
        hosting = if (mode == "wifi") host.start() else false
        onDispose { host.stop() }
    }
    val code by host.code.collectAsState()
    val peers by remember(mode) {
        if (mode == "wifi") discoverSyncPeers(context.applicationContext, host.name) else flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    var picked by remember { mutableStateOf<SyncPeer?>(null) }
    var askingCode by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf<SyncPeer?>(null) }
    var choosingCode by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    fun failText(outcome: SyncOutcome): String = when (outcome.problem) {
        SyncProblem.WRONG_CODE -> "Sync failed: wrong code. Type the code the other device shows."
        SyncProblem.UNREACHABLE -> "Sync failed: the other device did not answer. Open Settings → Sync on it, on the same Wi-Fi."
        else -> "Sync failed: " + (outcome.detail?.takeIf { it.isNotBlank() } ?: "check the connection.")
    }

    fun run(peer: SyncPeer, codeText: String, direction: String = "AUTO") {
        if (busy) return
        busy = true
        choosing = null
        status = "Syncing…"
        scope.launch {
            val outcome = SyncClient.sync(store, peer, codeText, direction)
            busy = false
            val text = when (outcome.result) {
                SyncResult.IN_SYNC -> "In sync"
                SyncResult.SENT -> "This device's setup was sent"
                SyncResult.RECEIVED -> "The other setup was taken"
                SyncResult.MERGED -> "Changes from both devices were kept"
                SyncResult.CHOOSE -> "Both devices have a setup: choose which to keep."
                SyncResult.FAILED -> failText(outcome)
            }
            status = text
            when (outcome.result) {
                SyncResult.CHOOSE -> {
                    choosing = peer
                    choosingCode = codeText
                }
                SyncResult.RECEIVED, SyncResult.MERGED -> {
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                    context.findActivity()?.recreate()
                }
                else -> Unit
            }
        }
    }

    Heading("Sync between devices")
    Caption("Keeps your playlists, favorites, recent channels and settings the same on your devices, without an account. When both devices changed since the last sync, the one you sync from wins.")
    val panelInteraction = remember { MutableInteractionSource() }
    val panelFocused by panelInteraction.collectIsFocusedAsState()
    GlassRow(onClick = null) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (panelFocused) accent.copy(alpha = 0.14f) else Color.Transparent)
                    .clickable(interactionSource = panelInteraction, indication = null) { modeDialog = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "Way to sync",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (mode == "wifi") "Same Wi-Fi" else "Off",
                    color = accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.18f))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(horizontal = 16.dp))
            if (mode == "wifi") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "This device (${host.name}), code:",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Open Settings → Sync on the other device too, on the same Wi-Fi.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    if (hosting) {
                        Text(
                            text = code,
                            color = accent,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 4.sp,
                        )
                    } else {
                        Text(
                            text = "No network",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(horizontal = 16.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (peers.isEmpty()) {
                        Text(
                            text = "Looking for other devices…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    } else {
                        peers.forEach { peer ->
                            val interaction = remember { MutableInteractionSource() }
                            val focused by interaction.collectIsFocusedAsState()
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (focused) accent.copy(alpha = 0.18f) else Color.Transparent)
                                    .clickable(interactionSource = interaction, indication = null, enabled = !busy) {
                                        picked = peer
                                        askingCode = true
                                        choosing = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Sync with ${peer.name}",
                                    color = if (focused) accent else Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("Sync", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    val line = status
                    if (line != null) {
                        Text(
                            text = line,
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    val choice = choosing
                    if (choice != null && !busy) {
                        Caption("This device and the other one were both set up before their first sync. Which setup should both keep?")
                        ActionRow("Keep this device's setup") { run(choice, choosingCode, "SEND") }
                        ActionRow("Use the other setup") { run(choice, choosingCode, "TAKE") }
                    }
                }
            }
        }
    }

    val peerToAsk = picked
    if (askingCode && peerToAsk != null) {
        TextInputDialog(
            title = "Sync with ${peerToAsk.name}",
            label = "Code shown on the other device",
            initial = "",
            onSave = { value ->
                val digits = value.filter { it.isDigit() }.take(4)
                askingCode = false
                if (digits.length == 4) run(peerToAsk, digits)
            },
            onDismiss = { askingCode = false },
        )
    }
    if (modeDialog) {
        ChoiceDialog(
            title = "Way to sync",
            options = listOf("Same Wi-Fi", "Off"),
            selectedIndex = if (mode == "wifi") 0 else 1,
            onSelect = { index ->
                mode = if (index == 0) "wifi" else "off"
                store.syncMode = mode
                status = null
                choosing = null
                modeDialog = false
            },
            onDismiss = { modeDialog = false },
        )
    }
}

@Composable
private fun OtherSection(store: ChannelStore) {
    var recentCount by remember { mutableStateOf(store.recentCount) }
    var cleared by remember { mutableStateOf(false) }
    Heading("Recent channels")
    ValueRow("Channels to keep", recentCount.toString()) {
        recentCount = listOf(20, 50, 100).let { list ->
            list[(list.indexOf(recentCount).coerceAtLeast(0) + 1) % list.size]
        }
        store.recentCount = recentCount
    }
    ActionRow(if (cleared) "History cleared" else "Clear history", "Removes the Recent list.") {
        store.clearHistory()
        cleared = true
    }
    Heading("Backup and restore")
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(store.exportSettings()) }
                    ?: error("no stream")
            }.isSuccess
            Toast.makeText(
                context,
                if (ok) "Settings exported." else "Could not save the file.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                Toast.makeText(context, "Could not read the file.", Toast.LENGTH_SHORT).show()
            } else {
                val problem = store.importSettings(text)
                if (problem == null) {
                    Toast.makeText(context, "Settings imported.", Toast.LENGTH_SHORT).show()
                    context.findActivity()?.recreate()
                } else {
                    Toast.makeText(context, problem, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    ActionRow(
        title = "Export settings",
        caption = "Saves all settings, playlists, favorites and channel lists to a file.",
    ) { exportLauncher.launch("neotv-settings.json") }
    ActionRow(
        title = "Import settings",
        caption = "Restores settings from an exported NeoTV file. This replaces the current settings.",
    ) { importLauncher.launch(arrayOf("application/json", "*/*")) }
    Caption("The file holds your PIN and API key too. Do not share it.")
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier.width(110.dp),
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AboutSection(
    updateChecking: Boolean = false,
    updateMessage: String? = null,
    onCheckForUpdates: () -> Unit = {},
) {
    val accent = LocalAppearance.current.accent
    val context = LocalContext.current
    val buildNumber = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        }.getOrDefault(0L).toString()
    }
    val maker = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
    val device = listOf(maker, Build.MODEL.orEmpty()).filter { it.isNotBlank() }.joinToString(" ")
    // The adaptive launcher icon (XML) can not load as a painter, so use the plain logo image.
    InfoPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(app.malayalamtv.R.mipmap.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(72.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text("NeoTV", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("Version ${BuildConfig.VERSION_NAME}", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Developed by Aby", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        Text(
            text = "An IPTV player for channels in many Indian languages. It plays only the playlists you give it and provides no channels itself.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
    }
    Heading("Updates")
    ActionRow(
        title = if (updateChecking) "Checking for updates…" else "Check for updates",
        caption = updateMessage ?: "The app checks GitHub for a new version each time it opens. You can update or skip the new version.",
    ) { if (!updateChecking) onCheckForUpdates() }
    Heading("App details")
    InfoPanel {
        AboutRow("Developer", "Aby")
        AboutRow("Version", BuildConfig.VERSION_NAME)
        AboutRow("Build", buildNumber)
        AboutRow("Package", BuildConfig.APPLICATION_ID)
        AboutRow("Device", device.ifBlank { "Unknown" })
        AboutRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    }
    Heading("What it does")
    InfoPanel {
        Text("Live channels in groups, plus Favorites and Recent lists", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
        Text("Search with saved recent searches", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
        Text("Playlists: M3U link, Xtream Codes, Stalker portal and local M3U files", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
        Text("Rearrange, hide and rename channels, and test channel links", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
        Text("Liquid glass theme, 12 languages, PIN lock and remote control options", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
        Text("Sync settings between devices on the same Wi-Fi, and export or import settings as JSON", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
    }
    Heading("Legal")
    InfoPanel {
        Text(
            text = "NeoTV is a player only. It does not provide, host or store any channels, playlists or streams.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Text(
            text = "No accounts, no ads and no tracking. Your playlists and settings stay on this device.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Text("Licence: GNU GPL v3.0", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(
            text = "Open-source components: AndroidX Media3 (ExoPlayer), Jetpack Compose, OkHttp, Coil.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
    }
}
