package app.malayalamtv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/** A language the viewer can pick, with the playlist link for it. */
data class LanguageOption(val name: String, val url: String)

/** The languages offered on the first open and in Settings → Playlists. */
val LANGUAGES = listOf(
    LanguageOption("Malayalam", "https://iptv-org.github.io/iptv/languages/mal.m3u"),
    LanguageOption("Tamil", "https://iptv-org.github.io/iptv/languages/tam.m3u"),
    LanguageOption("Telugu", "https://iptv-org.github.io/iptv/languages/tel.m3u"),
    LanguageOption("Hindi", "https://iptv-org.github.io/iptv/languages/hin.m3u"),
    LanguageOption("Bengali", "https://iptv-org.github.io/iptv/languages/ben.m3u"),
    LanguageOption("Kannada", "https://iptv-org.github.io/iptv/languages/kan.m3u"),
    LanguageOption("Marathi", "https://iptv-org.github.io/iptv/languages/mar.m3u"),
    LanguageOption("Gujarati", "https://iptv-org.github.io/iptv/languages/guj.m3u"),
    LanguageOption("Punjabi", "https://iptv-org.github.io/iptv/languages/pan.m3u"),
    LanguageOption("Assamese", "https://iptv-org.github.io/iptv/languages/asm.m3u"),
    LanguageOption("Bhojpuri", "https://iptv-org.github.io/iptv/languages/bho.m3u"),
    LanguageOption("Urdu", "https://iptv-org.github.io/iptv/languages/urd.m3u"),
    LanguageOption("Odia", "https://iptv-org.github.io/iptv/languages/ori.m3u"),
    LanguageOption("Nepali", "https://iptv-org.github.io/iptv/languages/nep.m3u"),
    LanguageOption("Maithili", "https://iptv-org.github.io/iptv/languages/mai.m3u"),
)

/**
 * One extra public list for a language. It loads with the main playlist and merges into one list.
 * [language] keeps only the rows with that tvg-language, for a list with many languages.
 * [knownOnly] keeps only rows whose channel is also in the main list, for a list that only adds links.
 */
data class ExtraSource(
    val name: String,
    val url: String,
    val language: String? = null,
    val knownOnly: Boolean = false,
)

/**
 * Extra public Malayalam lists. They load with the Malayalam main playlist and merge into one list:
 * the same channel shows once, with its best picture quality.
 */
val MALAYALAM_EXTRA_SOURCES = listOf(
    ExtraSource("binief/iptv-url", "https://raw.githubusercontent.com/binief/iptv-url/main/malayalam.m3u"),
    ExtraSource("nexonic-iptv", "https://raw.githubusercontent.com/nexonic-technologies/nexonic-iptv/main/playlists/languages/ml.m3u"),
)

/** The India Free TV Hub list. It has all Indian languages, so each language keeps only its own rows. */
private const val INDIA_FREE_TV_URL = "https://raw.githubusercontent.com/salmankaran24-ship-it/india-free-tv-hub/main/playlist.m3u"

/**
 * Extra public lists for Hindi, Tamil and Telugu. They load with the main playlist and merge as in Malayalam:
 * one row per channel. The nexonic list has the same channels as the main list with other links.
 * The India Free TV Hub list has official free-to-air channels, with other links and a few more channels.
 */
val LANGUAGE_EXTRA_SOURCES: Map<String, List<ExtraSource>> = mapOf(
    "Hindi" to listOf(
        ExtraSource("nexonic-iptv", "https://raw.githubusercontent.com/nexonic-technologies/nexonic-iptv/main/playlists/languages/hi.m3u", knownOnly = true),
        ExtraSource("India Free TV Hub", INDIA_FREE_TV_URL, language = "Hindi"),
    ),
    "Tamil" to listOf(
        ExtraSource("nexonic-iptv", "https://raw.githubusercontent.com/nexonic-technologies/nexonic-iptv/main/playlists/languages/ta.m3u", knownOnly = true),
        ExtraSource("India Free TV Hub", INDIA_FREE_TV_URL, language = "Tamil"),
    ),
    "Telugu" to listOf(
        ExtraSource("nexonic-iptv", "https://raw.githubusercontent.com/nexonic-technologies/nexonic-iptv/main/playlists/languages/te.m3u", knownOnly = true),
        ExtraSource("India Free TV Hub", INDIA_FREE_TV_URL, language = "Telugu"),
    ),
)

/** The extra lists for one language: the Malayalam lists, or the lists in [LANGUAGE_EXTRA_SOURCES]. */
fun extraSourcesFor(language: String): List<ExtraSource> =
    if (language == "Malayalam") MALAYALAM_EXTRA_SOURCES else LANGUAGE_EXTRA_SOURCES[language].orEmpty()

/** English-language groups in the extra Malayalam lists (HBO, NDTV 24x7 and so on) stay out of the merged list. */
private val ENGLISH_GROUP = Regex("""\benglish\b""", RegexOption.IGNORE_CASE)

/** True for a channel in an English-language group, such as "English Movies" or "English News". */
fun isEnglishLanguageChannel(channel: Channel): Boolean = ENGLISH_GROUP.containsMatchIn(channel.group)

/** Channels kept out of the Malayalam list, also when a playlist has them. */
val MALAYALAM_HIDDEN = listOf("Janam TV", "meWATCH LIVE 1")
private val MALAYALAM_HIDDEN_KEYS = MALAYALAM_HIDDEN.map { channelMatchKey(it) }.toSet()

/** True for a channel in [MALAYALAM_HIDDEN], in any spelling: "Janam TV (576p)", "meWATCH LIVE 1 (1080p)". */
fun isHiddenInMalayalam(name: String): Boolean = channelMatchKey(name) in MALAYALAM_HIDDEN_KEYS

/**
 * The default channel order for the Malayalam language. These channels come first in this order.
 * All other channels stay after them in playlist order, also when a dead channel comes back.
 */
val MALAYALAM_ORDER = listOf(
    "Asianet News",
    "Manorama News",
    "Reporter TV",
    "24 News",
    "Mathrubhumi News",
    "News18 Kerala",
    "Big TV 24x7",
    "News Malayalam 24x7",
    "Raj News Malayalam",
    "Media One",
    "Asianet Cinema",
    "Asianet Movies",
    "Asianet Middle East",
    "Kerala Vision",
    "Mazhavil Manorama HD",
    "Mazhavil Manorama",
    "Mazhavil Manorama International",
    "Asianet HD",
    "Sun Surya HD",
    "Flowers TV USA",
    "Kairali Arabia",
    "Kairali TV",
    "Kairali We",
    "Amrita TV",
    "Kappa TV",
    "Wayanad Vision Movies",
    "Wayanad Vision Plus",
    "UTV HD 24x7",
    "Kerala Today TV",
    "UTV Palakkad",
    "NTV UAE HD",
    "Safari TV",
    "Malabar Channel Live",
    "Vision",
    "Pulari TV",
    "Raj Musix Malayalam",
    "Jeevan TV",
    "Janam TV",
    "City Vision Kannur",
    "KCN Kasargod",
    "Shalom",
    "Shalom Global",
    "Goodness TV",
    "Harvest TV",
    "Harvest TV Keralam",
    "Pravasi Channel",
    "C Malayalam TV",
    "City Channel HD",
    "South Vision",
    "MTA7 Asia",
    "AJ Net News",
    "CCV",
    "Swantham",
    "Potta-Divine TV USA",
)

/** One playlist the app loads. [forceGroup] puts every channel into that category. [local] is a file on the device. [enabled] false hides its channels and stops its updates. [extra] marks the extra lists that merge with the main list. */
data class Playlist(
    val id: String,
    val name: String,
    val url: String,
    val forceGroup: String? = null,
    val local: Boolean = false,
    val enabled: Boolean = true,
    val extra: Boolean = false,
    val language: String? = null,
    val knownOnly: Boolean = false,
)

/** Loads playlists from the internet, keeps copies on the device, and stores favorites and settings. */
class ChannelStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("malayalam_tv", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
    private val aliveCheckLock = Mutex()

    init {
        // Link test results from an older app version can hide working channels. Test them again.
        val version = BuildConfig.VERSION_CODE
        if (prefs.getInt(KEY_LINK_CHECK_VERSION, 0) != version) {
            prefs.edit().remove(KEY_CHANNEL_STATUS).putInt(KEY_LINK_CHECK_VERSION, version).apply()
        }
    }

    var playlistUrl: String
        get() = prefs.getString(KEY_URL, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_URL
        set(value) {
            prefs.edit().putString(KEY_URL, value.trim()).apply()
        }

    /** True after the viewer picked a language on the first open. */
    var languageChosen: Boolean
        get() = prefs.getBoolean(KEY_LANGUAGE_CHOSEN, LANGUAGE_CHOSEN_DEFAULT)
        set(value) {
            prefs.edit().putBoolean(KEY_LANGUAGE_CHOSEN, value).apply()
        }

    /** The language the viewer picked for the main playlist. */
    var chosenLanguage: String
        get() = prefs.getString(KEY_CHOSEN_LANGUAGE, null)?.takeIf { it.isNotBlank() } ?: LANGUAGES[0].name
        set(value) {
            prefs.edit().putString(KEY_CHOSEN_LANGUAGE, value).apply()
        }

    /** Sets the main playlist to the picked language and clears the old channel copy. */
    fun chooseLanguage(option: LanguageOption) {
        val changed = !languageChosen || playlistUrl != option.url
        chosenLanguage = option.name
        playlistUrl = option.url
        languageChosen = true
        // The viewer picked a language, so the main playlist must be on to show its channels.
        mainPlaylistEnabled = true
        if (changed) {
            cacheFile("malayalam").delete()
            prefs.edit().remove(KEY_LAST_CHANNEL).remove(KEY_LAST_REFRESH).apply()
            lastGroup = GROUP_ALL
        }
    }

    /** The playlist link of the picked language. */
    fun urlForChosenLanguage(): String =
        LANGUAGES.firstOrNull { it.name == chosenLanguage }?.url ?: DEFAULT_URL

    var favorites: Set<String>
        get() = prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_FAVORITES, value).apply()
        }

    var lastGroup: String
        get() = prefs.getString(KEY_GROUP, null) ?: GROUP_ALL
        set(value) {
            prefs.edit().putString(KEY_GROUP, value).apply()
        }

    var lastChannelUrl: String?
        get() = prefs.getString(KEY_LAST_CHANNEL, null)
        set(value) {
            prefs.edit().putString(KEY_LAST_CHANNEL, value).apply()
        }

    /** 0 = Fit, 1 = Fill, 2 = Zoom. */
    var defaultAspect: Int
        get() = prefs.getInt(KEY_ASPECT, 1)
        set(value) {
            prefs.edit().putInt(KEY_ASPECT, value).apply()
        }

    var resumeLastChannel: Boolean
        get() = prefs.getBoolean(KEY_RESUME, true)
        set(value) {
            prefs.edit().putBoolean(KEY_RESUME, value).apply()
        }

    /** null = follow the TV's language. */
    var language: String?
        get() = prefs.getString(KEY_LANGUAGE, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_LANGUAGE, value).apply()
        }

    var confirmExit: Boolean
        get() = prefs.getBoolean(KEY_CONFIRM_EXIT, false)
        set(value) {
            prefs.edit().putBoolean(KEY_CONFIRM_EXIT, value).apply()
        }

    /** Optional User-Agent for every channel that has none of its own. */
    var defaultUserAgent: String?
        get() = prefs.getString(KEY_DEFAULT_UA, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_DEFAULT_UA, value?.trim()?.takeIf { it.isNotBlank() }).apply()
        }

    var accentIndex: Int
        get() = prefs.getInt(KEY_ACCENT, 6)
        set(value) {
            prefs.edit().putInt(KEY_ACCENT, value).apply()
        }

    var backgroundIndex: Int
        get() = prefs.getInt(KEY_BACKGROUND, 9)
        set(value) {
            prefs.edit().putInt(KEY_BACKGROUND, value).apply()
        }

    /** 0, 20, 40 or 60 percent. */
    var panelTransparency: Int
        get() = prefs.getInt(KEY_TRANSPARENCY, 20)
        set(value) {
            prefs.edit().putInt(KEY_TRANSPARENCY, value).apply()
        }

    var bigLogos: Boolean
        get() = prefs.getBoolean(KEY_BIG_LOGOS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_BIG_LOGOS, value).apply()
        }

    /** 0 = Small, 1 = Medium, 2 = Large, 3 = Very large. */
    var bufferPreset: Int
        get() = prefs.getInt(KEY_BUFFER, 0)
        set(value) {
            prefs.edit().putInt(KEY_BUFFER, value).apply()
        }

    /** True after the app measured the network speed once and picked a buffer size for it. */
    var bufferAutoSetDone: Boolean
        get() = prefs.getBoolean(KEY_BUFFER_AUTO_SET, true)
        set(value) {
            prefs.edit().putBoolean(KEY_BUFFER_AUTO_SET, value).apply()
        }

    var alwaysHighestQuality: Boolean
        get() = prefs.getBoolean(KEY_HIGHEST, false)
        set(value) {
            prefs.edit().putBoolean(KEY_HIGHEST, value).apply()
        }

    /** Last measured network speed in kilobits per second. 0 = not measured yet. */
    var networkKbps: Long
        get() = prefs.getLong(KEY_NETWORK_KBPS, 0L)
        set(value) {
            prefs.edit().putLong(KEY_NETWORK_KBPS, value.coerceAtLeast(0L)).apply()
        }

    /** The link quality the measured network speed can carry: low, medium (720p) or high (1080p). */
    val networkQualityTier: Int
        get() = qualityTierForSpeed(networkKbps)

    var preferSoftwareVideo: Boolean
        get() = prefs.getBoolean(KEY_SOFTWARE_VIDEO, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SOFTWARE_VIDEO, value).apply()
        }

    /** Touch devices: swipe up or down on the left half for brightness and the right half for volume while watching. */
    var touchSideGestures: Boolean
        get() = prefs.getBoolean(KEY_TOUCH_GESTURES, true)
        set(value) {
            prefs.edit().putBoolean(KEY_TOUCH_GESTURES, value).apply()
        }

    /** True: Up and Down change channel while watching. False: Up goes to the next channel and Down opens the options. */
    var upDownZap: Boolean
        get() = prefs.getBoolean(KEY_UPDOWN_ZAP, false)
        set(value) {
            prefs.edit().putBoolean(KEY_UPDOWN_ZAP, value).apply()
        }

    var invertChannelKeys: Boolean
        get() = prefs.getBoolean(KEY_INVERT_KEYS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_INVERT_KEYS, value).apply()
        }

    var leftRightZap: Boolean
        get() = prefs.getBoolean(KEY_LEFT_RIGHT_ZAP, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LEFT_RIGHT_ZAP, value).apply()
        }

    var mediaButtons: Boolean
        get() = prefs.getBoolean(KEY_MEDIA_BUTTONS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MEDIA_BUTTONS, value).apply()
        }

    /** True: OK opens the channel list over the playing channel. */
    var okOpensChannelList: Boolean
        get() = prefs.getBoolean(KEY_OK_LIST, false)
        set(value) {
            prefs.edit().putBoolean(KEY_OK_LIST, value).apply()
        }

    /** True: OK shows the info bar and it hides by itself. */
    var okShowsInfo: Boolean
        get() = prefs.getBoolean(KEY_OK_INFO, false)
        set(value) {
            prefs.edit().putBoolean(KEY_OK_INFO, value).apply()
        }

    /** True: Next at the end of the list and Left/Right at the ends of the player cards go round to the other end. */
    var wrapLists: Boolean
        get() = prefs.getBoolean(KEY_WRAP_LISTS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_WRAP_LISTS, value).apply()
        }

    /** The player's control cards, in the viewer's order. */
    fun optionCards(): List<String> {
        val saved = prefs.getString(KEY_OPTION_CARDS, null)?.split(',')?.filter { it.isNotBlank() }.orEmpty()
        val known = saved.filter { it in DEFAULT_OPTION_CARDS }
        val out = known.toMutableList()
        DEFAULT_OPTION_CARDS.forEachIndexed { index, card -> if (card !in out) out.add(index.coerceAtMost(out.size), card) }
        return out
    }

    fun setOptionCards(cards: List<String>) {
        prefs.edit().putString(KEY_OPTION_CARDS, cards.joinToString(",")).apply()
    }

    /** Player cards the viewer hid in Settings → Remote control → Option cards. */
    var hiddenOptionCards: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN_CARDS, emptySet())?.toSet() ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_HIDDEN_CARDS, value).apply()
        }

    /** Remote buttons given their own action in the player: key code → action. */
    fun remoteButtonActions(): Map<Int, String> {
        val raw = prefs.getStringSet(KEY_REMOTE_ACTIONS, emptySet()).orEmpty()
        return raw.mapNotNull { entry ->
            val code = entry.substringBefore('=').toIntOrNull() ?: return@mapNotNull null
            val action = entry.substringAfter('=', "").takeIf { a -> RemoteButtons.ACTIONS.any { it.first == a } } ?: return@mapNotNull null
            code to action
        }.toMap()
    }

    fun setRemoteButtonActions(actions: Map<Int, String>) {
        prefs.edit().putStringSet(KEY_REMOTE_ACTIONS, actions.map { (code, action) -> "$code=$action" }.toSet()).apply()
    }

    // --- Sync between devices (Settings → Sync) ---

    /** "wifi" = Same Wi-Fi, "off" = Off. */
    var syncMode: String
        get() = prefs.getString(KEY_SYNC_MODE, null) ?: "wifi"
        set(value) {
            prefs.edit().putString(KEY_SYNC_MODE, value).apply()
        }

    /** What this device and each synced device had after the last sync, as JSON. */
    private var syncBasesJson: String
        get() = prefs.getString(KEY_SYNC_BASES, null) ?: "{}"
        set(value) {
            prefs.edit().putString(KEY_SYNC_BASES, value).apply()
        }

    fun syncBase(storeId: String): Pair<Map<String, String>, Map<String, String>>? {
        val base = runCatching { JSONObject(syncBasesJson).optJSONObject(storeId) }.getOrNull() ?: return null
        fun read(name: String): Map<String, String> {
            val o = base.optJSONObject(name) ?: return emptyMap()
            return o.keys().asSequence().associateWith { o.optString(it) }
        }
        return read("local") to read("remote")
    }

    fun setSyncBase(storeId: String, local: Map<String, String>, remote: Map<String, String>) {
        val root = runCatching { JSONObject(syncBasesJson) }.getOrDefault(JSONObject())
        root.put(storeId, JSONObject().put("local", JSONObject(local as Map<*, *>)).put("remote", JSONObject(remote as Map<*, *>)))
        syncBasesJson = root.toString()
    }

    var syncLastAt: Long
        get() = prefs.getLong(KEY_SYNC_LAST_AT, 0L)
        set(value) {
            prefs.edit().putLong(KEY_SYNC_LAST_AT, value).apply()
        }

    var syncLastResult: String?
        get() = prefs.getString(KEY_SYNC_LAST_RESULT, null)
        set(value) {
            prefs.edit().putString(KEY_SYNC_LAST_RESULT, value).apply()
        }

    /** Parental PIN, stored as a hash. Null: no PIN. */
    var pinHash: String?
        get() = prefs.getString(KEY_PIN_HASH, null)
        set(value) {
            prefs.edit().putString(KEY_PIN_HASH, value).apply()
        }

    var lockSettings: Boolean
        get() = prefs.getBoolean(KEY_LOCK_SETTINGS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LOCK_SETTINGS, value).apply()
        }

    var profilesEnabled: Boolean
        get() = prefs.getBoolean(KEY_PROFILES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_PROFILES, value).apply()
        }

    var recentCount: Int
        get() = prefs.getInt(KEY_RECENT_COUNT, MAX_RECENT)
        set(value) {
            prefs.edit().putInt(KEY_RECENT_COUNT, value).apply()
        }

    var tmdbKey: String?
        get() = prefs.getString(KEY_TMDB, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_TMDB, value?.trim()?.takeIf { it.isNotBlank() }).apply()
        }

    /** True: the last channel also opens full screen on start on phones and tablets. */
    var startFullscreen: Boolean
        get() = prefs.getBoolean(KEY_START_FULLSCREEN, false)
        set(value) {
            prefs.edit().putBoolean(KEY_START_FULLSCREEN, value).apply()
        }

    /** The version name the viewer skipped in the update prompt. The prompt stays hidden for that version. */
    var skippedUpdateVersion: String?
        get() = prefs.getString(KEY_SKIPPED_UPDATE, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_SKIPPED_UPDATE, value).apply()
        }

    /** True: open the app when the TV turns on. */
    var autoStartOnBoot: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_START, value).apply()
        }

    /** True: the channel keeps playing in the small player while Settings is open. */
    var keepPlayingInSettings: Boolean
        get() = prefs.getBoolean(KEY_PLAY_IN_SETTINGS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_PLAY_IN_SETTINGS, value).apply()
        }

    /** udpxy address for udp:// and rtp:// channels, for example 192.168.1.1:4022. */
    var udpProxy: String?
        get() = prefs.getString(KEY_UDP_PROXY, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_UDP_PROXY, value?.trim()?.takeIf { it.isNotBlank() }).apply()
        }

    /** True: styled letters become plain and separator rows are hidden. */
    var tidyNames: Boolean
        get() = prefs.getBoolean(KEY_TIDY_NAMES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_TIDY_NAMES, value).apply()
        }

    /** 0 = playlist order, 1 = name A–Z, 2 = name Z–A, 3 = group then name. */
    var channelSort: Int
        get() = prefs.getInt(KEY_CHANNEL_SORT, 0)
        set(value) {
            prefs.edit().putInt(KEY_CHANNEL_SORT, value).apply()
        }

    var numberEveryGroup: Boolean
        get() = prefs.getBoolean(KEY_NUMBER_GROUP, false)
        set(value) {
            prefs.edit().putBoolean(KEY_NUMBER_GROUP, value).apply()
        }

    var oneNumberForRepeats: Boolean
        get() = prefs.getBoolean(KEY_ONE_NUMBER, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ONE_NUMBER, value).apply()
        }

    /** 0 = my order, 1 = name A–Z. */
    var favoritesSort: Int
        get() = prefs.getInt(KEY_FAVORITES_SORT, 0)
        set(value) {
            prefs.edit().putInt(KEY_FAVORITES_SORT, value).apply()
        }

    var numberFavorites: Boolean
        get() = prefs.getBoolean(KEY_NUMBER_FAVORITES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_NUMBER_FAVORITES, value).apply()
        }

    /** True: the channel list opens on Favorites. */
    var openOnFavorites: Boolean
        get() = prefs.getBoolean(KEY_OPEN_FAVORITES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_OPEN_FAVORITES, value).apply()
        }

    // --- Playback: picture and sound ---

    /** True: the picture is black while a new channel loads. */
    var blackOnSwitch: Boolean
        get() = prefs.getBoolean(KEY_BLACK_ON_SWITCH, false)
        set(value) {
            prefs.edit().putBoolean(KEY_BLACK_ON_SWITCH, value).apply()
        }

    /** Seconds a channel may stay loading before the player restarts it. 0 = off. */
    var restartStuckSeconds: Int
        get() = prefs.getInt(KEY_RESTART_STUCK, 20)
        set(value) {
            prefs.edit().putInt(KEY_RESTART_STUCK, value).apply()
        }

    /** True: the screen switches its refresh rate to match the video. */
    var matchRefreshRate: Boolean
        get() = prefs.getBoolean(KEY_MATCH_REFRESH, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MATCH_REFRESH, value).apply()
        }

    /** True: the player picks the 5.1 or 7.1 sound track when the channel has one. */
    var preferSurround: Boolean
        get() = prefs.getBoolean(KEY_PREFER_SURROUND, false)
        set(value) {
            prefs.edit().putBoolean(KEY_PREFER_SURROUND, value).apply()
        }

    /** True: a channel that can't play is tried from the same name in the other playlists. */
    var failoverToOtherPlaylists: Boolean
        get() = prefs.getBoolean(KEY_FAILOVER, true)
        set(value) {
            prefs.edit().putBoolean(KEY_FAILOVER, value).apply()
        }

    /** True: a channel that still can't play after one more try moves on to the next channel in the list. */
    var autoNextOnFailure: Boolean
        get() = prefs.getBoolean(KEY_AUTO_NEXT, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_NEXT, value).apply()
        }

    /** True: Home sends the playing channel to the small picture-in-picture window. */
    var pipOnHome: Boolean
        get() = prefs.getBoolean(KEY_PIP_ON_HOME, false)
        set(value) {
            prefs.edit().putBoolean(KEY_PIP_ON_HOME, value).apply()
        }

    /** True: the screen turns with the device even when auto-rotate is off. */
    var followTilt: Boolean
        get() = prefs.getBoolean(KEY_FOLLOW_TILT, false)
        set(value) {
            prefs.edit().putBoolean(KEY_FOLLOW_TILT, value).apply()
        }

    /** Audio language code (for example "ml" or "en") to prefer for all channels. Null = not set. */
    var preferredAudioLanguage: String?
        get() = prefs.getString(KEY_AUDIO_LANG, null)?.takeIf { it.isNotBlank() }
        set(value) {
            prefs.edit().putString(KEY_AUDIO_LANG, value?.takeIf { it.isNotBlank() }).apply()
        }

    /** True: subtitles start on for every channel that has them. */
    var subtitlesForAll: Boolean
        get() = prefs.getBoolean(KEY_SUBS_FOR_ALL, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SUBS_FOR_ALL, value).apply()
        }

    /** True: subtitles start on when the channel's sound is English. */
    var englishSubtitles: Boolean
        get() = prefs.getBoolean(KEY_ENGLISH_SUBS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ENGLISH_SUBS, value).apply()
        }

    /** Picture zoom in percent: 100, 110, 125 or 150. */
    var zoomPercent: Int
        get() = prefs.getInt(KEY_ZOOM, 100)
        set(value) {
            prefs.edit().putInt(KEY_ZOOM, value).apply()
        }

    // --- Appearance ---

    /** 0 = Small, 1 = Medium, 2 = Large, 3 = Extra large. */
    var fontSize: Int
        get() = prefs.getInt(KEY_FONT_SIZE, 1)
        set(value) {
            prefs.edit().putInt(KEY_FONT_SIZE, value).apply()
        }

    /** True: the spinning wheel shows while a channel loads. */
    var loadingSpinner: Boolean
        get() = prefs.getBoolean(KEY_LOADING_SPINNER, true)
        set(value) {
            prefs.edit().putBoolean(KEY_LOADING_SPINNER, value).apply()
        }

    /** 0 = Rounded, 1 = Square, 2 = Circle. */
    var logoStyle: Int
        get() = prefs.getInt(KEY_LOGO_STYLE, 0)
        set(value) {
            prefs.edit().putInt(KEY_LOGO_STYLE, value).apply()
        }

    /** True: channel names can use two lines in the list. */
    var twoLineNames: Boolean
        get() = prefs.getBoolean(KEY_TWO_LINE_NAMES, false)
        set(value) {
            prefs.edit().putBoolean(KEY_TWO_LINE_NAMES, value).apply()
        }

    /** True: channel numbers show in the channel list. */
    var showChannelNumbers: Boolean
        get() = prefs.getBoolean(KEY_SHOW_NUMBERS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_NUMBERS, value).apply()
        }

    /** Group buttons in the channel list. */
    var showAllChannels: Boolean
        get() = prefs.getBoolean(KEY_SHOW_ALL, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_ALL, value).apply()
        }

    var showFavoritesGroup: Boolean
        get() = prefs.getBoolean(KEY_SHOW_FAVORITES, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_FAVORITES, value).apply()
        }

    var showRecentGroup: Boolean
        get() = prefs.getBoolean(KEY_SHOW_RECENT, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_RECENT, value).apply()
        }

    /** True: each group button shows how many channels it has. */
    var groupCounts: Boolean
        get() = prefs.getBoolean(KEY_GROUP_COUNTS, true)
        set(value) {
            prefs.edit().putBoolean(KEY_GROUP_COUNTS, value).apply()
        }

    /** True: the groups list offers only Favorites. */
    var favoritesOnly: Boolean
        get() = prefs.getBoolean(KEY_FAVORITES_ONLY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_FAVORITES_ONLY, value).apply()
        }

    /** Phones and tablets: a tapped channel plays in a small window above the channel list. */
    var smallVideoWindow: Boolean
        get() = prefs.getBoolean(KEY_SMALL_VIDEO, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SMALL_VIDEO, value).apply()
        }

    /** Search: favorite channels show above the others. */
    var searchFavoritesFirst: Boolean
        get() = prefs.getBoolean(KEY_SEARCH_FAVORITES_FIRST, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SEARCH_FAVORITES_FIRST, value).apply()
        }

    /** Search: keep the last search words. */
    var searchHistoryOn: Boolean
        get() = prefs.getBoolean(KEY_SEARCH_HISTORY_ON, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SEARCH_HISTORY_ON, value).apply()
        }

    /** Last search words, newest first. */
    fun recentSearches(): List<String> {
        val raw = prefs.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return raw.split('\u001f').filter { it.isNotBlank() }
    }

    fun addRecentSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val next = (listOf(q) + recentSearches().filterNot { it.equals(q, ignoreCase = true) }).take(8)
        prefs.edit().putString(KEY_RECENT_SEARCHES, next.joinToString("\u001f")).apply()
    }

    fun clearRecentSearches() {
        prefs.edit().remove(KEY_RECENT_SEARCHES).apply()
    }

    /** Info bar in the player: show the group name, the stream details and the clock. */
    var showPlaylistAndGroup: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SOURCE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_SOURCE, value).apply()
        }

    var showStreamBadges: Boolean
        get() = prefs.getBoolean(KEY_STREAM_BADGES, true)
        set(value) {
            prefs.edit().putBoolean(KEY_STREAM_BADGES, value).apply()
        }

    var showClock: Boolean
        get() = prefs.getBoolean(KEY_SHOW_CLOCK, true)
        set(value) {
            prefs.edit().putBoolean(KEY_SHOW_CLOCK, value).apply()
        }

    /** Seconds the player controls stay before they hide. */
    var bannerTimeoutSeconds: Int
        get() = prefs.getInt(KEY_BANNER_TIMEOUT, 3)
        set(value) {
            prefs.edit().putInt(KEY_BANNER_TIMEOUT, value).apply()
        }

    /** True: the player's top and bottom bars are solid black instead of see-through. */
    var solidInfoBar: Boolean
        get() = prefs.getBoolean(KEY_SOLID_INFO_BAR, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SOLID_INFO_BAR, value).apply()
        }

    /** 0 = when the app starts, 1 = every day, 7 = every week, 30 = every month. */
    var updateDays: Int
        get() = when {
            prefs.contains(KEY_UPDATE_DAYS) -> prefs.getInt(KEY_UPDATE_DAYS, 1)
            prefs.contains(KEY_AUTO_DAILY) -> if (prefs.getBoolean(KEY_AUTO_DAILY, true)) 1 else 0
            else -> 1
        }
        set(value) {
            prefs.edit().putInt(KEY_UPDATE_DAYS, value).putBoolean(KEY_AUTO_DAILY, value > 0).apply()
        }

    /** True: refresh all playlists once a day at [dailyRefreshHour], even when the app is closed. */
    var dailyRefreshOn: Boolean
        get() = prefs.getBoolean(KEY_DAILY_REFRESH_ON, true)
        set(value) {
            prefs.edit().putBoolean(KEY_DAILY_REFRESH_ON, value).apply()
        }

    /** Hour of the day (0–23) for the daily refresh. */
    var dailyRefreshHour: Int
        get() = prefs.getInt(KEY_DAILY_REFRESH_HOUR, 3).coerceIn(0, 23)
        set(value) {
            prefs.edit().putInt(KEY_DAILY_REFRESH_HOUR, value.coerceIn(0, 23)).apply()
        }

    /** True when a timed refresh is due. "When the app starts" (0) has no timer. */
    fun refreshDue(): Boolean {
        val days = updateDays
        return days > 0 && System.currentTimeMillis() - lastRefreshAt >= days * DAY_MS
    }

    /** Time of the last playlist refresh, in milliseconds since 1970. */
    var lastRefreshAt: Long
        get() = prefs.getLong(KEY_LAST_REFRESH, 0L)
        set(value) {
            prefs.edit().putLong(KEY_LAST_REFRESH, value).apply()
        }

    /** Channel keys the viewer chose to hide. */
    var hiddenChannels: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN_CHANNELS, emptySet())?.toSet() ?: emptySet()
        set(value) {
            prefs.edit().putStringSet(KEY_HIDDEN_CHANNELS, value).apply()
        }

    fun hideChannel(key: String) {
        hiddenChannels = hiddenChannels + key
    }

    fun showChannel(key: String) {
        hiddenChannels = hiddenChannels - key
    }

    fun showAllChannels() {
        hiddenChannels = emptySet()
    }

    /** True: channels whose link does not answer are removed from the list. On by default. */
    var hideDeadChannels: Boolean
        get() = prefs.getBoolean(KEY_HIDE_DEAD, true)
        set(value) {
            prefs.edit().putBoolean(KEY_HIDE_DEAD, value).apply()
        }

    /** Links that failed the last link test. */
    fun deadChannelUrls(): Set<String> {
        val status = statusJson()
        return status.keys().asSequence().filter { url ->
            val o = status.optJSONObject(url)
            o != null && !o.optBoolean("ok", true)
        }.toSet()
    }

    private fun setChannelStatus(url: String, ok: Boolean) {
        val status = statusJson()
        status.put(url, JSONObject().put("ok", ok).put("at", System.currentTimeMillis()))
        prefs.edit().putString(KEY_CHANNEL_STATUS, status.toString()).apply()
    }

    /** Marks one channel link as dead after playback failed. The list hides it, and the daily test tries it again. */
    fun markChannelDead(url: String) = setChannelStatus(url, false)

    /** Marks one dead channel as working, so it shows again until the next link test. */
    fun markChannelWorking(url: String) = setChannelStatus(url, true)

    /** Marks every dead channel as working again, so all of them show until the next link test. */
    fun markDeadChannelsWorking() {
        val status = statusJson()
        val now = System.currentTimeMillis()
        var changed = false
        status.keys().forEach { url ->
            val o = status.optJSONObject(url)
            if (o != null && !o.optBoolean("ok", true)) {
                status.put(url, JSONObject().put("ok", true).put("at", now))
                changed = true
            }
        }
        if (changed) prefs.edit().putString(KEY_CHANNEL_STATUS, status.toString()).apply()
    }

    /** Channel keys in the order the viewer set. Empty: playlist order. */
    fun channelOrder(): List<String> {
        val raw = prefs.getString(KEY_CHANNEL_ORDER, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun setChannelOrder(keys: List<String>) {
        // A manual order needs playlist-order sort, or the name sort would hide the viewer's order.
        prefs.edit()
            .putString(KEY_CHANNEL_ORDER, JSONArray(keys).toString())
            .putInt(KEY_CHANNEL_SORT, 0)
            .apply()
    }

    fun clearChannelOrder() {
        prefs.edit().remove(KEY_CHANNEL_ORDER).apply()
    }

    /** Channel names the viewer set, keyed by [channelKey]. */
    fun channelRenames(): Map<String, String> {
        val raw = prefs.getString(KEY_CHANNEL_RENAMES, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            obj.keys().asSequence().associateWith { key -> obj.optString(key) }
        }.getOrDefault(emptyMap())
    }

    /** Gives one channel a new name. Null removes the viewer's name. */
    fun renameChannel(key: String, newName: String?) {
        val obj = runCatching {
            JSONObject(prefs.getString(KEY_CHANNEL_RENAMES, null) ?: "{}")
        }.getOrDefault(JSONObject())
        val clean = newName?.trim()?.takeIf { it.isNotEmpty() }
        if (clean == null) obj.remove(key) else obj.put(key, clean)
        prefs.edit().putString(KEY_CHANNEL_RENAMES, obj.toString()).apply()
    }

    fun clearRenames() {
        prefs.edit().remove(KEY_CHANNEL_RENAMES).apply()
    }

    /**
     * Applies the viewer's settings to a loaded playlist: removes hidden channels and dead channels,
     * tidies or renames names, and uses the viewer's own order or sort.
     */
    fun visibleChannels(all: List<Channel>): List<Channel> {
        val hidden = hiddenChannels
        val hideDead = hideDeadChannels
        val status = statusJson()
        val renames = channelRenames()
        val tidy = tidyNames
        val shown = ArrayList<Pair<String, Channel>>()
        for (ch in all) {
            val key = channelKey(ch)
            if (isPartTimeChannel(ch.name)) continue
            if (key in hidden) continue
            if (hideDead) {
                val o = runCatching { status.getJSONObject(ch.url) }.getOrNull()
                if (o != null && !o.optBoolean("ok", true)) continue
            }
            if (tidy && isSeparatorName(ch.name)) continue
            val tidyName = if (tidy) plainChannelName(ch.name) else ch.name
            val name = renames[key]?.takeIf { it.isNotBlank() } ?: tidyName
            val out = if (name == ch.name) ch else ch.copy(name = name, originalName = ch.originalName ?: ch.name)
            shown.add(key to out)
        }
        val sort = channelSort
        val order = channelOrder()
        val sorted = when {
            sort == 1 -> shown.sortedBy { it.second.name.lowercase() }
            sort == 2 -> shown.sortedByDescending { it.second.name.lowercase() }
            sort == 3 -> shown.sortedWith(compareBy({ it.second.group.lowercase() }, { it.second.name.lowercase() }))
            order.isNotEmpty() -> {
                val pos = order.withIndex().associate { it.value to it.index }
                shown.sortedBy { pos[it.first] ?: Int.MAX_VALUE }
            }
            chosenLanguage == "Malayalam" -> {
                // Malayalam has its own order. The sort is stable, so other channels keep playlist order.
                val rank = MALAYALAM_ORDER.withIndex().associate { (index, name) -> name.lowercase() to index }
                shown.sortedBy { entry ->
                    val name = entry.second.originalName ?: entry.second.name
                    rank[baseChannelName(name)] ?: Int.MAX_VALUE
                }
            }
            else -> {
                // Other languages: movies first, then entertainment, then news, and religious last.
                // The sort is stable, so the other groups keep playlist order between news and religious.
                shown.sortedBy { categoryRank(it.second.group) }
            }
        }
        return sorted.map { it.second }
    }

    /** The aspect ratio saved for one channel, or null when the channel uses the default. */
    fun channelAspect(url: String): Int? {
        val raw = prefs.getString(KEY_CHANNEL_ASPECTS, null) ?: return null
        return runCatching {
            JSONObject(raw).optInt(url, -1).takeIf { it in 0..2 }
        }.getOrNull()
    }

    /** Saves an aspect ratio for one channel. Null removes the channel's own value. */
    fun setChannelAspect(url: String, value: Int?) {
        val obj = runCatching {
            JSONObject(prefs.getString(KEY_CHANNEL_ASPECTS, null) ?: "{}")
        }.getOrDefault(JSONObject())
        if (value == null) obj.remove(url) else obj.put(url, value)
        prefs.edit().putString(KEY_CHANNEL_ASPECTS, obj.toString()).apply()
    }

    /** Makes one aspect ratio the default for every channel and removes all per-channel values. */
    fun applyAspectToAll(value: Int) {
        defaultAspect = value.coerceIn(0, 2)
        prefs.edit().remove(KEY_CHANNEL_ASPECTS).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_RECENT).apply()
    }

    /**
     * All settings, playlists, favorites, recent channels and channel lists as JSON text.
     * Each value keeps its type, so an import sets the same values again.
     */
    fun exportSettings(): String {
        val root = JSONObject()
        root.put("app", "NeoTV")
        root.put("format", 1)
        root.put("version", BuildConfig.VERSION_NAME)
        val items = JSONObject()
        for ((key, value) in prefs.all) {
            if (key == null || value == null) continue
            if (key.startsWith(SYNC_KEY_PREFIX)) continue
            val item = JSONObject()
            when (value) {
                is Boolean -> item.put("t", "b").put("v", value)
                is Int -> item.put("t", "i").put("v", value)
                is Long -> item.put("t", "l").put("v", value)
                is Float -> item.put("t", "f").put("v", value.toDouble())
                is String -> item.put("t", "s").put("v", value)
                is Set<*> -> {
                    val list = JSONArray()
                    value.forEach { if (it != null) list.put(it.toString()) }
                    item.put("t", "set").put("v", list)
                }
                else -> continue
            }
            items.put(key, item)
        }
        root.put("prefs", items)
        return root.toString(2)
    }

    /**
     * Restores the settings from [text] made by [exportSettings].
     * Returns null on success, or a message for the viewer when the file is not valid.
     */
    fun importSettings(text: String): String? {
        val root = runCatching { JSONObject(text) }.getOrNull()
            ?: return "This file is not a NeoTV settings file."
        val items = root.optJSONObject("prefs") ?: return "This file is not a NeoTV settings file."
        if (root.optString("app") != "NeoTV") return "This file is not a NeoTV settings file."
        return try {
            val editor = prefs.edit()
            editor.clear()
            val keys = items.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val item = items.optJSONObject(key) ?: continue
                when (item.optString("t")) {
                    "b" -> editor.putBoolean(key, item.optBoolean("v"))
                    "i" -> editor.putInt(key, item.optInt("v"))
                    "l" -> editor.putLong(key, item.optLong("v"))
                    "f" -> editor.putFloat(key, item.optDouble("v").toFloat())
                    "s" -> editor.putString(key, item.optString("v"))
                    "set" -> {
                        val set = HashSet<String>()
                        val array = item.optJSONArray("v")
                        if (array != null) {
                            for (i in 0 until array.length()) set.add(array.optString(i))
                        }
                        editor.putStringSet(key, set)
                    }
                }
            }
            // The channel copy on this device belongs to the old settings. The next refresh loads the imported playlist.
            cacheFile("malayalam").delete()
            editor.remove(KEY_LAST_REFRESH).remove(KEY_LAST_CHANNEL)
            editor.commit()
            null
        } catch (e: Exception) {
            "Could not read the settings file."
        }
    }

    /**
     * This device's setup for Sync: all settings, playlists, favorites, groups and channel lists as JSON.
     * Sync's own settings, the PIN and the device's own state (last channel, recent list, dead checks) stay out.
     */
    fun syncSnapshot(): String {
        val root = JSONObject()
        root.put("app", "NeoTV")
        root.put("format", 1)
        val items = JSONObject()
        for ((key, value) in prefs.all) {
            if (key == null || value == null) continue
            if (key.startsWith(SYNC_KEY_PREFIX) || key in SYNC_SKIP_KEYS) continue
            val item = JSONObject()
            when (value) {
                is Boolean -> item.put("t", "b").put("v", value)
                is Int -> item.put("t", "i").put("v", value)
                is Long -> item.put("t", "l").put("v", value)
                is Float -> item.put("t", "f").put("v", value.toDouble())
                is String -> item.put("t", "s").put("v", value)
                is Set<*> -> {
                    val list = JSONArray()
                    value.forEach { if (it != null) list.put(it.toString()) }
                    item.put("t", "set").put("v", list)
                }
                else -> continue
            }
            items.put(key, item)
        }
        root.put("prefs", items)
        return root.toString()
    }

    /**
     * Takes the setup [syncSnapshot] made on another device. Only the keys in it change; this device's own
     * state, PIN and Sync settings stay as they are. Returns null on success, or a message for the viewer.
     */
    fun applySync(text: String): String? {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return "The other device sent a setup this app could not read."
        val items = root.optJSONObject("prefs") ?: return "The other device sent a setup this app could not read."
        if (root.optString("app") != "NeoTV") return "The other device sent a setup this app could not read."
        return try {
            val editor = prefs.edit()
            val keys = items.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key.startsWith(SYNC_KEY_PREFIX) || key in SYNC_SKIP_KEYS) continue
                val item = items.optJSONObject(key) ?: continue
                when (item.optString("t")) {
                    "b" -> editor.putBoolean(key, item.optBoolean("v"))
                    "i" -> editor.putInt(key, item.optInt("v"))
                    "l" -> editor.putLong(key, item.optLong("v"))
                    "f" -> editor.putFloat(key, item.optDouble("v").toFloat())
                    "s" -> editor.putString(key, item.optString("v"))
                    "set" -> {
                        val set = HashSet<String>()
                        val array = item.optJSONArray("v")
                        if (array != null) for (i in 0 until array.length()) set.add(array.optString(i))
                        editor.putStringSet(key, set)
                    }
                }
            }
            // The channel copy belongs to the old setup. The next refresh loads the new playlist.
            cacheFile("malayalam").delete()
            editor.remove(KEY_LAST_REFRESH).remove(KEY_LAST_CHANNEL).remove(KEY_GROUP)
            editor.commit()
            null
        } catch (e: Exception) {
            "This device could not take the other device's setup."
        }
    }

    fun setPin(pin: String) {
        pinHash = hashPin(pin)
    }

    fun pinMatches(pin: String): Boolean = pinHash != null && pinHash == hashPin(pin)

    private fun hashPin(pin: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest(("malayalamtv:" + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun toggleFavorite(url: String): Set<String> {
        val next = favorites.toMutableSet()
        if (!next.add(url)) next.remove(url)
        favorites = next
        return next
    }

    /** Recently played channels, newest first. */
    fun recentUrls(): List<String> {
        val raw = prefs.getString(KEY_RECENT, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun addRecent(url: String) {
        val next = (listOf(url) + recentUrls().filter { it != url }).take(recentCount.coerceIn(5, 100))
        prefs.edit().putString(KEY_RECENT, JSONArray(next).toString()).apply()
    }

    /** True: the main playlist (the picked language) is on. */
    var mainPlaylistEnabled: Boolean
        get() = prefs.getBoolean(KEY_MAIN_ENABLED, true)
        set(value) {
            prefs.edit().putBoolean(KEY_MAIN_ENABLED, value).apply()
        }

    /** Turns one playlist on or off. The main playlist has the id "malayalam". */
    fun setPlaylistEnabled(id: String, enabled: Boolean) {
        if (id == "malayalam") {
            mainPlaylistEnabled = enabled
        } else {
            saveCustom(customPlaylists().map { if (it.id == id) it.copy(enabled = enabled) else it })
        }
    }

    /** Extra playlists the viewer added. */
    fun customPlaylists(): List<Playlist> {
        val raw = prefs.getString(KEY_CUSTOM, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                Playlist(
                    o.getString("id"),
                    o.getString("name"),
                    o.optString("url", ""),
                    local = o.optBoolean("local", false),
                    enabled = o.optBoolean("enabled", true),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun addCustomPlaylist(name: String, url: String) {
        val list = customPlaylists().toMutableList()
        list.add(Playlist("custom-" + UUID.randomUUID().toString().take(8), name, url))
        saveCustom(list)
    }

    fun removeCustomPlaylist(id: String) {
        saveCustom(customPlaylists().filter { it.id != id })
        cacheFile(id).delete()
    }

    fun updateCustomPlaylist(id: String, name: String, url: String) {
        saveCustom(customPlaylists().map { if (it.id == id) it.copy(name = name, url = url) else it })
    }

    /** Adds a playlist from an .m3u file the viewer picked on this device. */
    fun addLocalPlaylist(name: String, content: String) {
        val id = "local-" + UUID.randomUUID().toString().take(8)
        val file = cacheFile(id)
        file.parentFile?.mkdirs()
        file.writeText(content)
        val list = customPlaylists().toMutableList()
        list.add(Playlist(id, name.ifBlank { "Local playlist" }, "", local = true))
        saveCustom(list)
    }

    /** The channels saved for one playlist. The main playlist includes its extra lists, merged. */
    fun channelsOfPlaylist(playlist: Playlist): List<Channel> {
        if (playlist.id != "malayalam") return readCache(cacheFile(playlist.id))
        if (chosenLanguage == "Malayalam") {
            val rows = listOf(playlist).plus(extraPlaylists()).flatMap { readCache(cacheFile(it.id)) }
            return mergeMalayalamChannels(rows)
        }
        val mainRows = readCache(cacheFile(playlist.id))
        val extraRows = extraRowsForMerge({ readCache(cacheFile(it.id)) }, mainRows)
        return mergedLanguageChannels(mainRows, extraRows)
    }

    /** How many channels the playlist had at its last update. */
    fun playlistCount(id: String): Int? = runCatching {
        metaJson().getJSONObject(id).optInt("count", -1).takeIf { it >= 0 }
    }.getOrNull()

    /** When the playlist was last updated, in milliseconds since 1970. */
    fun playlistUpdatedAt(id: String): Long = runCatching {
        metaJson().getJSONObject(id).optLong("at", 0L)
    }.getOrDefault(0L)

    private fun metaJson(): JSONObject = runCatching {
        JSONObject(prefs.getString(KEY_PLAYLIST_META, null) ?: "{}")
    }.getOrDefault(JSONObject())

    private fun saveCustom(list: List<Playlist>) {
        val array = JSONArray()
        list.forEach { p ->
            array.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("url", p.url)
                    .put("local", p.local)
                    .put("enabled", p.enabled),
            )
        }
        prefs.edit().putString(KEY_CUSTOM, array.toString()).apply()
    }

    /** The extra lists for the picked language. They are on when the main playlist is on. */
    private fun extraPlaylists(): List<Playlist> = extraSourcesFor(chosenLanguage).mapIndexed { index, source ->
        Playlist(
            id = extraId(chosenLanguage, index),
            name = source.name,
            url = source.url,
            enabled = mainPlaylistEnabled,
            extra = true,
            language = source.language,
            knownOnly = source.knownOnly,
        )
    }

    /** True when the merged Malayalam list is in use: Malayalam picked and the main playlist on. */
    private fun mergeMalayalam(): Boolean = chosenLanguage == "Malayalam" && mainPlaylistEnabled

    /** True when a language other than Malayalam is picked and the main playlist is on. */
    private fun pickedLanguageMainOn(): Boolean = chosenLanguage != "Malayalam" && mainPlaylistEnabled

    /** The rows from the extra lists of the picked language, ready to merge with [mainRows]. */
    private fun extraRowsForMerge(rowsOf: (Playlist) -> List<Channel>, mainRows: List<Channel>): List<Channel> =
        extraPlaylists().flatMap { playlist ->
            val rows = rowsOf(playlist)
            if (playlist.knownOnly) keepKnownChannels(rows, mainRows) else rows
        }

    /**
     * One row per channel in the picked language playlist for the measured network speed, as in Malayalam.
     * The main list and its extra lists are merged. For example, "DD Tamil (576p)" and "DD Tamil HD (1080p)"
     * become one row, and a dead main link loses to a working extra link. Custom playlists keep their rows.
     */
    private fun mergedLanguageChannels(mainRows: List<Channel>, extraRows: List<Channel>): List<Channel> {
        val dead = deadChannelUrls()
        return mergeLanguageChannels(mainRows, extraRows, isDead = { it in dead }, qualityTier = networkQualityTier)
    }

    /**
     * One row per Malayalam channel from all its lists. English-language channels and the set-aside
     * channels [MALAYALAM_HIDDEN] are left out. A link that failed the link test loses to a working one.
     */
    private fun mergeMalayalamChannels(channels: List<Channel>): List<Channel> {
        val dead = deadChannelUrls()
        val rows = channels.filterNot { isEnglishLanguageChannel(it) || isHiddenInMalayalam(it.name) }
        // A good network gets the 1080p links. A slow network gets a lower version of the same channel.
        return mergeChannels(rows, isDead = { it in dead }, qualityTier = networkQualityTier)
    }

    /** Every saved channel row from the playlists that are on, before merging. */
    private fun savedRows(): List<Channel> = enabledPlaylists().flatMap { readCache(cacheFile(it.id)) }

    /** The main playlist for the picked language, then its extra lists, then every custom playlist. */
    fun allPlaylists(): List<Playlist> = buildList {
        add(Playlist("malayalam", chosenLanguage, playlistUrl, enabled = mainPlaylistEnabled))
        addAll(extraPlaylists())
        addAll(customPlaylists())
    }

    /** The playlists the viewer turned on. Only these load channels and get updates. */
    fun enabledPlaylists(): List<Playlist> = allPlaylists().filter { it.enabled }

    /** Channels saved from the last successful load. Empty when the app has no copy yet. */
    suspend fun cachedAll(): List<Channel> = withContext(Dispatchers.IO) {
        when {
            mergeMalayalam() -> mergeMalayalamChannels(savedRows())
            pickedLanguageMainOn() -> {
                val mainRows = readCache(cacheFile("malayalam"))
                val enabled = enabledPlaylists()
                val extraRows = extraRowsForMerge({ readCache(cacheFile(it.id)) }, mainRows)
                val otherRows = enabled.filter { it.id != "malayalam" && !it.extra }
                    .flatMap { readCache(cacheFile(it.id)) }
                mergedLanguageChannels(mainRows, extraRows) + otherRows
            }
            else -> savedRows()
        }
    }

    /**
     * Downloads every playlist that is on. A playlist that fails keeps its last saved copy, and its problem is
     * returned in the second value of the pair. Link testing is separate (see [checkAliveSaved]) so the list
     * shows at once. Playlists that are off keep their saved copies and are skipped.
     */
    suspend fun refreshAll(): Pair<List<Channel>, List<String>> = withContext(Dispatchers.IO) {
        val problems = ArrayList<String>()
        val mainRows = ArrayList<Channel>()
        val extraRows = HashMap<String, List<Channel>>()
        val otherRows = ArrayList<Channel>()
        val meta = metaJson()
        val now = System.currentTimeMillis()
        for (playlist in enabledPlaylists()) {
            val result = fetch(playlist)
            val rows = result.getOrNull() ?: run {
                problems.add("${playlist.name}: ${result.exceptionOrNull()?.message ?: "could not load the playlist"}")
                val saved = readCache(cacheFile(playlist.id))
                if (saved.isNotEmpty() && !playlist.local) {
                    meta.put(playlist.id, JSONObject().put("count", saved.size).put("at", now))
                }
                saved
            }
            if (result.isSuccess) meta.put(playlist.id, JSONObject().put("count", rows.size).put("at", now))
            when {
                playlist.id == "malayalam" -> mainRows.addAll(rows)
                playlist.extra -> extraRows[playlist.id] = rows
                else -> otherRows.addAll(rows)
            }
        }
        val extraMerged = extraRowsForMerge({ extraRows[it.id].orEmpty() }, mainRows)
        val mergedMain: List<Channel>?
        val merged: List<Channel>
        when {
            // Malayalam merges every row, custom playlists included, as one list.
            mergeMalayalam() -> {
                mergedMain = mergeMalayalamChannels(mainRows + extraMerged + otherRows)
                merged = mergedMain
            }
            pickedLanguageMainOn() -> {
                mergedMain = mergedLanguageChannels(mainRows, extraMerged)
                merged = mergedMain + otherRows
            }
            else -> {
                mergedMain = null
                merged = mainRows + extraMerged + otherRows
            }
        }
        if (mergedMain != null) meta.put("malayalam", JSONObject().put("count", mergedMain.size).put("at", now))
        prefs.edit().putString(KEY_PLAYLIST_META, meta.toString()).apply()
        lastRefreshAt = now
        merged to problems
    }

    /**
     * Tests the links of the saved channels and saves which ones answer. This can take many seconds,
     * so the app runs it after the channel list is on screen. Links checked in the last day are skipped unless [force].
     */
    suspend fun checkAliveSaved(force: Boolean = false) = withContext(Dispatchers.IO) {
        if (!aliveCheckLock.tryLock()) return@withContext
        try {
            val channels = cachedAll()
            if (channels.isNotEmpty()) runCatching { checkAlive(channels, force) }
            if (!mergeMalayalam() && !pickedLanguageMainOn()) return@withContext
            // When a chosen link fails, the merge picks another link for that channel.
            // Test the new picks too, so the list shows a working link when one exists.
            val extraPasses = maxOf(1, extraSourcesFor(chosenLanguage).size)
            for (pass in 0..extraPasses) {
                val untested = cachedAll().filter { statusTime(it.url) == 0L }
                if (untested.isEmpty()) break
                runCatching { checkAlive(untested, force = false) }
            }
        } finally {
            aliveCheckLock.unlock()
        }
    }

    /**
     * Tests only the channels marked dead. A link that answers again is marked working, so the channel
     * shows in the list again at its place. Hidden channels chosen by the viewer stay hidden.
     */
    suspend fun checkDeadSaved() = withContext(Dispatchers.IO) {
        if (!aliveCheckLock.tryLock()) return@withContext
        try {
            val dead = deadChannelUrls()
            if (dead.isEmpty()) return@withContext
            // Test dead links from every list, also the links the merged list does not pick now.
            val all = if (mergeMalayalam() || pickedLanguageMainOn()) savedRows() else cachedAll()
            val channels = all.filter { it.url in dead }
            if (channels.isEmpty()) {
                // These dead links are not in the playlists any more, so they need no more tests.
                if (all.isNotEmpty()) markDeadChannelsWorking()
                return@withContext
            }
            runCatching { checkAlive(channels, force = true) }
        } finally {
            aliveCheckLock.unlock()
        }
    }

    /**
     * Measures the network speed on app open and saves it, so the next merge picks links for it.
     * Returns the speed in kilobits per second. Null when the test fails.
     */
    suspend fun updateNetworkSpeed(): Long? {
        val kbps = measureSpeedKbps() ?: return null
        networkKbps = kbps
        return kbps
    }

    /**
     * Downloads a small test file and returns the network speed in kilobits per second.
     * The app calls this on each open to pick the link quality and the buffer size. Null when the test fails.
     */
    suspend fun measureSpeedKbps(): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(SPEED_TEST_URL)
                .header("User-Agent", USER_AGENT)
                .header("Cache-Control", "no-cache")
                .build()
            val testClient = client.newBuilder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .callTimeout(15, TimeUnit.SECONDS)
                .build()
            val start = System.currentTimeMillis()
            var total = 0L
            testClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                response.body.byteStream().use { stream ->
                    val buffer = ByteArray(16 * 1024)
                    while (total < SPEED_TEST_BYTES) {
                        val read = stream.read(buffer)
                        if (read == -1) break
                        total += read
                        if (System.currentTimeMillis() - start > SPEED_TEST_MS) break
                    }
                }
            }
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            if (total < 32 * 1024) null else total * 8 / elapsed
        }.getOrNull()
    }

    private fun statusJson(): JSONObject = runCatching {
        JSONObject(prefs.getString(KEY_CHANNEL_STATUS, null) ?: "{}")
    }.getOrDefault(JSONObject())

    /** Time of the last link test of [url], or 0 when the link was never tested. */
    private fun statusTime(url: String): Long =
        runCatching { statusJson().getJSONObject(url).getLong("at") }.getOrDefault(0L)

    /** True when the channel link answers with an HTTP success or redirect to the player's user agents. */
    private fun probe(client: OkHttpClient, channel: Channel): Boolean {
        var url = channel.url
        val scheme = url.substringBefore("://", "").lowercase()
        if (scheme == "udp" || scheme == "rtp") {
            val proxied = rewriteUdpUrl(url, udpProxy)
            // Without a proxy the link cannot be checked with HTTP, so keep it visible.
            if (proxied == url) return true
            url = proxied
        }
        return probeHttp(client, channel, url, playbackAgents(channel.userAgent, defaultUserAgent))
    }

    /** Checks the channel links and saves which ones answer. Links checked in the last day are skipped unless [force]. */
    private suspend fun checkAlive(channels: List<Channel>, force: Boolean) = withContext(Dispatchers.IO) {
        val status = statusJson()
        val now = System.currentTimeMillis()
        val byUrl = LinkedHashMap<String, Channel>()
        channels.forEach { if (it.url !in byUrl) byUrl[it.url] = it }
        val toCheck = byUrl.values.filter { ch ->
            if (force) true else {
                val at = runCatching { status.getJSONObject(ch.url).getLong("at") }.getOrDefault(0L)
                at < now - DAY_MS
            }
        }
        if (toCheck.isEmpty()) return@withContext
        // Same user agents and headers as the player, with enough time for slow streams.
        val probeClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
        val gate = Semaphore(8)
        toCheck.map { ch ->
            async {
                gate.withPermit {
                    val ok = probe(probeClient, ch)
                    synchronized(status) {
                        status.put(ch.url, JSONObject().put("ok", ok).put("at", now))
                    }
                }
            }
        }.awaitAll()
        prefs.edit().putString(KEY_CHANNEL_STATUS, status.toString()).apply()
    }

    private fun cacheFile(id: String): File = when (id) {
        "malayalam" -> File(appContext.filesDir, "playlist.m3u")
        else -> File(appContext.filesDir, "playlist_$id.m3u")
    }

    private fun readCache(file: File): List<Channel> =
        runCatching { if (file.exists()) M3uParser.parse(file.readText()) else emptyList() }
            .getOrDefault(emptyList())

    private fun fetch(playlist: Playlist): Result<List<Channel>> = runCatching {
        if (playlist.local) {
            val saved = readCache(cacheFile(playlist.id))
            if (saved.isEmpty()) error("the file has no channels")
            return@runCatching saved
        }
        val request = Request.Builder()
            .url(playlist.url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("the server replied with HTTP ${response.code}")
            var body = response.body?.string().orEmpty()
            if (playlist.language != null) body = M3uParser.filterByLanguage(body, playlist.language)
            var channels = M3uParser.parse(body)
            if (channels.isEmpty()) error("no channels were found in the playlist")
            channels = when {
                playlist.forceGroup != null -> channels.map { it.copy(group = playlist.forceGroup) }
                else -> channels.map { if (it.group.isBlank()) it.copy(group = playlist.name) else it }
            }
            val file = cacheFile(playlist.id)
            file.parentFile?.mkdirs()
            file.writeText(body)
            channels
        }
    }

    companion object {
        /** The id and cache name of an extra list: "hindi-extra-1", "malayalam-extra-2". */
        fun extraId(language: String, index: Int): String {
            val slug = language.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
            return "$slug-extra-${index + 1}"
        }

        const val DEFAULT_URL = "https://iptv-org.github.io/iptv/languages/mal.m3u"
        /** False on first install, so the language screen shows before any playlist loads. */
        const val LANGUAGE_CHOSEN_DEFAULT = false
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 13; Mobile) NeoTV/1.0"
        const val DAY_MS = 24 * 60 * 60 * 1000L
        const val SPEED_TEST_URL = "https://speed.cloudflare.com/__down?bytes=1000000"
        private const val SPEED_TEST_BYTES = 512 * 1024L
        private const val SPEED_TEST_MS = 4_000L

        /** The buffer preset for a measured speed: slow links get a bigger buffer, fast links a smaller one. */
        fun bufferPresetForSpeed(kbps: Long): Int = when {
            kbps < 1_000 -> 3
            kbps < 3_000 -> 2
            kbps < 10_000 -> 1
            else -> 0
        }
        private const val MAX_RECENT = 20

        /** The player's control cards, in their default order. */
        val DEFAULT_OPTION_CARDS = listOf("previous", "playpause", "next", "aspect", "quality", "audio", "subtitles", "sleep", "more")
        private const val SYNC_KEY_PREFIX = "sync_"
        /** Settings that stay on this device in Sync: its own state, its PIN and its keys. */
        private val SYNC_SKIP_KEYS = setOf(
            "last_channel", "last_refresh_at", "last_group", "channel_status", "recent_channels", "playlist_meta",
            "recent_searches", "buffer_auto_set", "language_chosen", "pin_hash", "lock_settings", "tmdb_key",
            "update_skipped_version", "network_kbps", "link_check_version",
        )
        private const val KEY_URL = "playlist_url"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_GROUP = "last_group"
        private const val KEY_LAST_CHANNEL = "last_channel"
        private const val KEY_RECENT = "recent_channels"
        private const val KEY_CUSTOM = "custom_playlists"
        private const val KEY_MAIN_ENABLED = "main_playlist_enabled"
        private const val KEY_ASPECT = "default_aspect"
        private const val KEY_CHANNEL_ASPECTS = "channel_aspects"
        private const val KEY_RESUME = "resume_last_channel"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_CONFIRM_EXIT = "confirm_exit"
        private const val KEY_DEFAULT_UA = "default_user_agent"
        private const val KEY_ACCENT = "accent_index"
        private const val KEY_BACKGROUND = "background_index"
        private const val KEY_TRANSPARENCY = "panel_transparency"
        private const val KEY_BIG_LOGOS = "big_logos"
        private const val KEY_BUFFER = "buffer_preset"
        private const val KEY_BUFFER_AUTO_SET = "buffer_auto_set"
        private const val KEY_HIGHEST = "always_highest_quality"
        private const val KEY_NETWORK_KBPS = "network_kbps"
        private const val KEY_SOFTWARE_VIDEO = "prefer_software_video"
        private const val KEY_TOUCH_GESTURES = "touch_side_gestures"
        private const val KEY_UPDOWN_ZAP = "updown_zap"
        private const val KEY_INVERT_KEYS = "invert_channel_keys"
        private const val KEY_LEFT_RIGHT_ZAP = "left_right_zap"
        private const val KEY_MEDIA_BUTTONS = "media_buttons"
        private const val KEY_OK_LIST = "ok_opens_channel_list"
        private const val KEY_OK_INFO = "ok_shows_info"
        private const val KEY_WRAP_LISTS = "wrap_lists"
        private const val KEY_OPTION_CARDS = "option_cards"
        private const val KEY_HIDDEN_CARDS = "hidden_option_cards"
        private const val KEY_REMOTE_ACTIONS = "remote_button_actions"
        private const val KEY_SYNC_MODE = "sync_mode"
        private const val KEY_SYNC_BASES = "sync_bases"
        private const val KEY_SYNC_LAST_AT = "sync_last_at"
        private const val KEY_SYNC_LAST_RESULT = "sync_last_result"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_LOCK_SETTINGS = "lock_settings"
        private const val KEY_PROFILES = "profiles_enabled"
        private const val KEY_RECENT_COUNT = "recent_count"
        private const val KEY_TMDB = "tmdb_key"
        private const val KEY_AUTO_DAILY = "auto_refresh_daily"
        private const val KEY_LAST_REFRESH = "last_refresh_at"
        private const val KEY_HIDDEN_CHANNELS = "hidden_channels"
        private const val KEY_HIDE_DEAD = "hide_dead_channels"
        private const val KEY_CHANNEL_ORDER = "channel_order"
        private const val KEY_CHANNEL_STATUS = "channel_status"
        private const val KEY_LINK_CHECK_VERSION = "link_check_version"
        private const val KEY_CHANNEL_RENAMES = "channel_renames"
        private const val KEY_PLAYLIST_META = "playlist_meta"
        private const val KEY_START_FULLSCREEN = "start_fullscreen"
        private const val KEY_AUTO_START = "auto_start_on_boot"
        private const val KEY_SKIPPED_UPDATE = "update_skipped_version"
        private const val KEY_PLAY_IN_SETTINGS = "play_in_settings"
        private const val KEY_UDP_PROXY = "udp_proxy"
        private const val KEY_TIDY_NAMES = "tidy_channel_names"
        private const val KEY_CHANNEL_SORT = "channel_sort"
        private const val KEY_NUMBER_GROUP = "number_every_group"
        private const val KEY_ONE_NUMBER = "one_number_for_repeats"
        private const val KEY_FAVORITES_SORT = "favorites_sort"
        private const val KEY_NUMBER_FAVORITES = "number_favorites"
        private const val KEY_OPEN_FAVORITES = "open_on_favorites"
        private const val KEY_UPDATE_DAYS = "update_days"
        private const val KEY_DAILY_REFRESH_ON = "daily_refresh_on"
        private const val KEY_DAILY_REFRESH_HOUR = "daily_refresh_hour"
        private const val KEY_BLACK_ON_SWITCH = "black_on_switch"
        private const val KEY_RESTART_STUCK = "restart_stuck_seconds"
        private const val KEY_MATCH_REFRESH = "match_refresh_rate"
        private const val KEY_PREFER_SURROUND = "prefer_surround"
        private const val KEY_FAILOVER = "failover_other_playlists"
        private const val KEY_AUTO_NEXT = "auto_next_on_failure"
        private const val KEY_PIP_ON_HOME = "pip_on_home"
        private const val KEY_FOLLOW_TILT = "follow_tilt"
        private const val KEY_AUDIO_LANG = "preferred_audio_language"
        private const val KEY_SUBS_FOR_ALL = "subtitles_for_all"
        private const val KEY_ENGLISH_SUBS = "english_subtitles"
        private const val KEY_ZOOM = "zoom_percent"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_LOADING_SPINNER = "loading_spinner"
        private const val KEY_LOGO_STYLE = "logo_style"
        private const val KEY_TWO_LINE_NAMES = "two_line_names"
        private const val KEY_SHOW_NUMBERS = "show_channel_numbers"
        private const val KEY_SHOW_ALL = "show_all_channels"
        private const val KEY_SHOW_FAVORITES = "show_favorites_group"
        private const val KEY_SHOW_RECENT = "show_recent_group"
        private const val KEY_GROUP_COUNTS = "group_counts"
        private const val KEY_FAVORITES_ONLY = "favorites_only"
        private const val KEY_SMALL_VIDEO = "small_video_window"
        private const val KEY_SEARCH_FAVORITES_FIRST = "search_favorites_first"
        private const val KEY_SEARCH_HISTORY_ON = "search_history_on"
        private const val KEY_RECENT_SEARCHES = "recent_searches"
        private const val KEY_SHOW_SOURCE = "show_playlist_group"
        private const val KEY_STREAM_BADGES = "show_stream_badges"
        private const val KEY_SHOW_CLOCK = "show_clock"
        private const val KEY_BANNER_TIMEOUT = "banner_timeout_seconds"
        private const val KEY_SOLID_INFO_BAR = "solid_info_bar"
        private const val KEY_LANGUAGE_CHOSEN = "language_chosen"
        private const val KEY_CHOSEN_LANGUAGE = "chosen_language"
    }
}

/**
 * Tests a link the way the player opens it: a plain GET with the channel headers and each player user agent.
 * A 400, 404 or 410 reply will not change with another user agent, so it stops at once.
 */
internal fun probeHttp(client: OkHttpClient, channel: Channel, url: String, agents: List<String>): Boolean {
    fun attempt(agent: String): Pair<Boolean, Int?> {
        val builder = Request.Builder().url(url).header("User-Agent", agent)
        // Send the channel's own headers too (Origin, Cookie and so on), as playback does.
        channel.headers.forEach { (k, v) ->
            if (!k.equals("User-Agent", ignoreCase = true) && !k.equals("Referer", ignoreCase = true) && !k.equals("Range", ignoreCase = true)) {
                builder.header(k, v)
            }
        }
        if (!channel.referrer.isNullOrBlank()) builder.header("Referer", channel.referrer)
        return try {
            client.newCall(builder.build()).execute().use { response ->
                if (response.code in 200..399) true to response.code else false to response.code
            }
        } catch (e: Exception) {
            false to null
        }
    }
    for (agent in agents) {
        val (ok, code) = attempt(agent)
        if (ok) return true
        if (code == 400 || code == 404 || code == 410) return false
    }
    return false
}
