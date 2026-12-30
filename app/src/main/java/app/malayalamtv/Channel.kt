package app.malayalamtv

import org.json.JSONObject
import java.net.URLDecoder

data class Channel(
    val name: String,
    val url: String,
    val group: String,
    val logo: String?,
    val userAgent: String?,
    val tvgId: String? = null,
    val referrer: String? = null,
    val headers: Map<String, String> = emptyMap(),
    /** The name in the playlist before the viewer's rename or the tidier names. Keeps keys stable. */
    val originalName: String? = null,
    /** True for an English movie channel: the link test also checks speed, picture size and language. */
    val fastCheck: Boolean = false,
)

const val GROUP_ALL = "All"
const val GROUP_FAVORITES = "★ Favorites"
const val GROUP_RECENT = "Recent"

/** User agents the player tries, in order. Some servers reject one agent and accept another. */
const val FALLBACK_PLAYER_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
const val TV_PLAYER_UA =
    "Mozilla/5.0 (Linux; Android 13; SmartTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
const val VLC_PLAYER_UA = "VLC/3.0.20 LibVLC/3.0.20"

/** The user agents to try for a channel: its own or the default first, then the player fallbacks. */
fun playbackAgents(channelUserAgent: String?, defaultUserAgent: String?): List<String> =
    buildList {
        (channelUserAgent?.takeIf { it.isNotBlank() } ?: defaultUserAgent?.takeIf { it.isNotBlank() })?.let { add(it) }
        add(FALLBACK_PLAYER_UA)
        add(TV_PLAYER_UA)
        add(VLC_PLAYER_UA)
    }.distinct()

/**
 * Parses an M3U/M3U8 playlist. Reads the name, group, logo, tvg-id, per-channel User-Agent, Referer and
 * other request headers from #EXTINF attributes, #EXTVLCOPT, #EXTHTTP and link parameters after "|".
 */
object M3uParser {
    fun parse(text: String): List<Channel> {
        val out = ArrayList<Channel>()
        var pendingName: String? = null
        var pendingGroup = ""
        var pendingLogo: String? = null
        var pendingId: String? = null
        var pendingAgent: String? = null
        var pendingReferrer: String? = null
        val pendingHeaders = LinkedHashMap<String, String>()

        fun reset() {
            pendingName = null
            pendingGroup = ""
            pendingLogo = null
            pendingId = null
            pendingAgent = null
            pendingReferrer = null
            pendingHeaders.clear()
        }

        for (raw in text.lineSequence()) {
            val line = raw.trim().removePrefix("\uFEFF")
            if (line.isEmpty() || line.startsWith("#EXTM3U", ignoreCase = true)) continue

            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                reset()
                val comma = commaOutsideQuotes(line)
                val attrs = if (comma >= 0) line.substring(0, comma) else line
                pendingName = if (comma >= 0) line.substring(comma + 1).trim().ifEmpty { null } else null
                val map = parseAttrs(attrs)
                pendingGroup = map["group-title"]?.trim().orEmpty()
                pendingLogo = map["tvg-logo"]?.trim()?.takeIf { it.isNotEmpty() }
                pendingId = map["tvg-id"]?.trim()?.takeIf { it.isNotEmpty() }
                pendingAgent = cleanAgent(map["http-user-agent"] ?: map["user-agent"])
                pendingReferrer = (map["http-referrer"] ?: map["referrer"] ?: map["referer"])
                    ?.trim()?.takeIf { it.isNotEmpty() }
                continue
            }

            if (line.startsWith("#EXTVLCOPT", ignoreCase = true)) {
                val opt = line.substringAfter(':', "").trim()
                val eq = opt.indexOf('=')
                if (eq > 0) {
                    val key = opt.substring(0, eq).trim().lowercase()
                    val value = opt.substring(eq + 1).trim()
                    when (key) {
                        "http-user-agent" -> cleanAgent(value)?.let { pendingAgent = it }
                        "http-referrer", "http-referer" -> value.takeIf { it.isNotEmpty() }?.let { pendingReferrer = it }
                    }
                }
                continue
            }

            if (line.startsWith("#EXTHTTP:", ignoreCase = true)) {
                val json = line.substringAfter(':').trim()
                runCatching {
                    val obj = JSONObject(json)
                    obj.keys().forEach { k ->
                        val v = obj.optString(k).trim()
                        if (k.isNotBlank() && v.isNotEmpty()) pendingHeaders[canonicalHeader(k)] = v
                    }
                }
                continue
            }

            if (line.startsWith("#EXTGRP:", ignoreCase = true)) {
                val g = line.substringAfter(':').trim()
                if (g.isNotEmpty() && pendingGroup.isEmpty()) pendingGroup = g
                continue
            }

            if (line.startsWith("#")) continue

            // A link can carry its own headers after a pipe: url|User-Agent=...&Referer=...
            val pipe = line.indexOf('|')
            val rawUrl = (if (pipe >= 0) line.substring(0, pipe) else line).trim()
            if (!rawUrl.startsWith("http://", ignoreCase = true) &&
                !rawUrl.startsWith("https://", ignoreCase = true)
            ) {
                reset()
                continue
            }
            val headers = LinkedHashMap<String, String>()
            headers.putAll(pendingHeaders)
            if (pipe >= 0) parsePipeParams(line.substring(pipe + 1), headers)

            val agent = pendingAgent ?: headerValue(headers, "User-Agent")
            val referrer = pendingReferrer ?: headerValue(headers, "Referer")
            val name = pendingName ?: rawUrl.substringAfterLast('/').substringBefore('?').ifEmpty { "Channel" }
            out.add(Channel(name, rawUrl, pendingGroup, pendingLogo, agent, pendingId, referrer, headers))
            reset()
        }
        return out
    }

    /**
     * Keeps only the entries whose #EXTINF tvg-language is [language], for a list with many languages.
     * "Hindi;English" counts as Hindi. The header line and every other line stay as they are.
     */
    fun filterByLanguage(text: String, language: String): String {
        val wanted = language.trim()
        if (wanted.isEmpty()) return text
        return filterBlocks(text) { attrs, _ ->
            attrs["tvg-language"]?.split(';')?.any { it.trim().equals(wanted, ignoreCase = true) } == true
        }
    }

    /**
     * Keeps only English movie channels: a movie group title, no old-movie name (70s, 80s, classic),
     * not a very low picture quality and not a channel in another language.
     */
    fun filterMovies(text: String): String = filterBlocks(text) { attrs, name ->
        isMovieGroup(attrs["group-title"].orEmpty()) && isEnglishMovie(name, attrs["tvg-id"].orEmpty())
    }

    /** Keeps the #EXTINF blocks whose attributes and name pass [keepAttrs]. The header line stays. */
    private fun filterBlocks(text: String, keepAttrs: (Map<String, String>, String) -> Boolean): String {
        val out = StringBuilder()
        val block = StringBuilder()
        var keep = false
        fun flush() {
            if (keep) out.append(block)
            block.setLength(0)
        }
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXTM3U", ignoreCase = true)) {
                flush()
                keep = false
                out.append(raw).append('\n')
                continue
            }
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                flush()
                val comma = commaOutsideQuotes(line)
                val attrs = parseAttrs(if (comma >= 0) line.substring(0, comma) else line)
                val name = if (comma >= 0) line.substring(comma + 1).trim() else ""
                keep = keepAttrs(attrs, name)
                block.append(raw).append('\n')
                continue
            }
            if (block.isNotEmpty()) block.append(raw).append('\n')
        }
        flush()
        return out.toString()
    }

    /** The comma between #EXTINF attributes and the channel name, skipping commas inside quoted values. */
    private fun commaOutsideQuotes(line: String): Int {
        var inQuotes = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) return i
            }
        }
        return -1
    }

    /** Removes doubled prefixes such as "#EXTVLCOPT:http-user-agent=http-user-agent=..." seen in some playlists. */
    private fun cleanAgent(value: String?): String? {
        var v = value?.trim()?.trim('"')?.trim() ?: return null
        while (v.isNotEmpty()) {
            val lower = v.lowercase()
            val cut = when {
                lower.startsWith("#extvlcopt:http-user-agent=") -> "#extvlcopt:http-user-agent=".length
                lower.startsWith("http-user-agent=") -> "http-user-agent=".length
                lower.startsWith("#extvlcopt:") -> "#extvlcopt:".length
                else -> 0
            }
            if (cut == 0) break
            v = v.substring(cut).trim()
        }
        return v.takeIf { it.isNotEmpty() }
    }

    private fun parseAttrs(attrs: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        Regex("""([A-Za-z0-9_-]+)\s*=\s*"([^"]*)"""").findAll(attrs).forEach { m ->
            map[m.groupValues[1].lowercase()] = m.groupValues[2]
        }
        return map
    }

    private fun parsePipeParams(params: String, headers: MutableMap<String, String>) {
        params.split('&').forEach { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) return@forEach
            val key = part.substring(0, eq).trim()
            val raw = part.substring(eq + 1).trim()
            val value = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            if (key.isNotEmpty() && value.isNotEmpty()) headers[canonicalHeader(key)] = value
        }
    }

    private fun canonicalHeader(key: String): String {
        val k = key.trim()
        return when (k.lowercase()) {
            "user-agent" -> "User-Agent"
            "referer", "referrer" -> "Referer"
            "origin" -> "Origin"
            "cookie" -> "Cookie"
            else -> k
        }
    }

    private fun headerValue(headers: Map<String, String>, name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
            ?.trim()?.takeIf { it.isNotEmpty() }
}

/** The channels the list currently shows: group, favorites, recent list and search applied. */
fun List<Channel>.filterChannels(
    group: String,
    query: String,
    favorites: Set<String>,
    recent: List<String> = emptyList(),
    favoritesSort: Int = 0,
): List<Channel> {
    val q = query.trim().lowercase()
    val inGroup = when (group) {
        GROUP_ALL -> this
        GROUP_FAVORITES -> {
            val fav = filter { it.url in favorites }
            if (favoritesSort == 1) fav.sortedBy { it.name.lowercase() } else fav
        }
        GROUP_RECENT -> recent.mapNotNull { url -> firstOrNull { it.url == url } }.distinctBy { it.url }
        else -> filter { it.group.equals(group, ignoreCase = true) }
    }
    if (q.isEmpty()) return inGroup
    return inGroup.filter { it.name.lowercase().contains(q) || it.group.lowercase().contains(q) }
}

fun List<Channel>.groups(): List<String> =
    map { it.group }.filter { it.isNotBlank() }.distinct().sorted()

/** The stable name of one channel, used for hidden channels, renames and the channel order. */
fun channelKey(channel: Channel): String = channel.url + "|" + (channel.originalName ?: channel.name)

private val NAME_SYMBOLS = Regex("""[\p{So}\x{FE0F}]""")
private val NAME_SPACES = Regex("""\s+""")
private const val NAME_DECOR = "#=*~_|•●◉★☆▬═━─-"

/** Tidier names: styled letters (ⓋⒾⓅ, ＲＡＷ) become plain and symbols go. */
fun plainChannelName(name: String): String {
    val plain = NAME_SPACES.replace(
        NAME_SYMBOLS.replace(java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFKC), " "),
        " ",
    ).trim()
    return plain.ifEmpty { name.trim() }
}

/**
 * A "not 24/7" tag in any spelling: "[Not 24/7]", "(Not 24/7)", "Not 24x7", "NOT 24-7".
 * A plain "24/7" or "24x7" name is a full-time channel and does not match.
 */
private val PART_TIME_TAG = Regex("""[\[(]?\s*\bnot[\s_-]*24\s*[/x×*-]\s*7\b\s*[\])]?""", RegexOption.IGNORE_CASE)

/** True for channels marked "Not 24/7" in any spelling: they do not play all day, so they stay hidden. */
fun isPartTimeChannel(name: String): Boolean = PART_TIME_TAG.containsMatchIn(name)

private val QUALITY_TAG = Regex("""\s*\([^)]*\)\s*$""")

/** The channel name without the quality tag: "Asianet News (1080p)" gives "asianet news". */
fun baseChannelName(name: String): String {
    var plain = plainChannelName(name)
    plain = PART_TIME_TAG.replace(plain, "").trim()
    plain = QUALITY_TAG.replace(plain, "").trim()
    return plain.lowercase()
}

private val BRACKET_TAG = Regex("""\[[^\]]*]""")
private val QUALITY_PAREN = Regex("""\(\s*\d{3,4}\s*[pi]\b[^)]*\)""", RegexOption.IGNORE_CASE)
private val HD_PAREN = Regex("""\(\s*(?:hd|sd|fhd|uhd|4k)\s*\)""", RegexOption.IGNORE_CASE)
private val PLACE_PAREN = Regex("""\(\s*(?:united kingdom|canada|india|palakkad|mcv|uk|usa)\s*\)""", RegexOption.IGNORE_CASE)
private val LANGUAGE_PAREN = Regex(
    """\(\s*(?:hindi|tamil|telugu|malayalam|kannada|bengali|marathi|gujarati|punjabi|assamese|bhojpuri|urdu|odia|nepali|maithili|english)\s*\)""",
    RegexOption.IGNORE_CASE,
)
private val MOVIE_GROUP = Regex("""\b(?:movie|movies|cinema|film|films)\b""", RegexOption.IGNORE_CASE)

/** True for a channel group with movie channels, such as "Movies", "Movies;Series" or "Classic;Movies". */
fun isMovieGroup(group: String): Boolean = MOVIE_GROUP.containsMatchIn(group)

/** Old-movie names: "70s Cinema", "80s Rewind", "1970s Movies", "Classic Movies", "Movie Classics". */
private val OLD_MOVIE_NAME = Regex("""\b(?:classic|classics)\b|\b(?:19)?[2-9]0s\b""", RegexOption.IGNORE_CASE)

/** Name words that mark a channel in another language, such as "Cine Mexicano" or "FILMBOX+ Romania". */
private val NON_ENGLISH_NAME = Regex(
    """\b(?:hindi|tamil|telugu|malayalam|kannada|bengali|marathi|gujarati|punjabi|urdu|arabic|spanish|espanol|español|portuguese|french|german|italian|turkish|polish|romania|romanian|hungary|hungarian|czech|bulgaria|bulgarian|ukraine|ukrainian|russian|vietnam|vietnamese|indonesia|indonesian|pakistan|pakistani|mexico|mexicano|mexicana|romantico|latin|latina|brazil|brazilian|adria|balkan|bollywood|filipino|thai)\b""",
    RegexOption.IGNORE_CASE,
)

/** Feed names in the tvg-id, such as "@Romania" or "@Vietnam", for a channel feed in another language. */
private val NON_ENGLISH_FEED = Regex(
    """@(?:Romania|Hungary|CzechRepublic|Slovakia|Bulgaria|Ukraine|Russia|Vietnam|Indonesia|Mexico|Brazil|Pakistan|Israel|Turkey|Poland|Adria|Balkan|India|Arabia|MiddleEast)\b""",
    RegexOption.IGNORE_CASE,
)

/** True for an old-movie channel name: 70s, 80s, 90s, 1970s or classic movies. */
fun isOldMovieChannel(name: String): Boolean = OLD_MOVIE_NAME.containsMatchIn(name)

/** True when the channel name has a picture quality tag below 480p, such as (360p) or (240p). */
fun isVeryLowQuality(name: String): Boolean {
    val score = channelQualityScore(name)
    return score in 1 until (480 * 2 + 1)
}

/** True for a channel name or tvg-id feed that is clearly in another language. */
fun isNonEnglishChannel(name: String, tvgId: String = ""): Boolean =
    NON_ENGLISH_NAME.containsMatchIn(name) || NON_ENGLISH_FEED.containsMatchIn(tvgId)

/** True for a channel marked "[Geo-blocked]": it only plays in its own country. */
private val GEO_BLOCKED_TAG = Regex("""\[\s*geo[-\s]*(?:blocked|locked)\s*]""", RegexOption.IGNORE_CASE)
fun isGeoBlockedChannel(name: String): Boolean = GEO_BLOCKED_TAG.containsMatchIn(name)

/** True for an English movie channel that is not old, not very low quality, not geo-blocked and not in another language. */
fun isEnglishMovie(name: String, tvgId: String = ""): Boolean =
    !isOldMovieChannel(name) && !isVeryLowQuality(name) && !isGeoBlockedChannel(name) && !isNonEnglishChannel(name, tvgId)
private val TRAILING_HD = Regex("""\s+hd$""", RegexOption.IGNORE_CASE)
private val NON_NAME_CHARS = Regex("""[^a-z0-9]+""")
private val QUALITY_HEIGHT = Regex("""(\d{3,4})\s*([pi])\b""", RegexOption.IGNORE_CASE)

/**
 * The key that finds the same channel in other playlists. Quality tags, "HD", bracket notes like
 * "[Geo-locked]" and place notes like "(India)" do not count: "Asianet HD (1080p)" and "Asianet" give "asianet".
 */
fun channelMatchKey(name: String): String {
    var s = plainChannelName(name).lowercase()
    s = BRACKET_TAG.replace(s, " ")
    s = QUALITY_PAREN.replace(s, " ")
    s = HD_PAREN.replace(s, " ")
    s = PLACE_PAREN.replace(s, " ")
    s = LANGUAGE_PAREN.replace(s, " ")
    s = NON_NAME_CHARS.replace(s, " ")
    s = NAME_SPACES.replace(s.trim(), " ")
    return TRAILING_HD.replace(s, "").trim()
}

/** Picture quality of a channel name: "1080p" is 2161, "1080i" is 2160, "720p" is 1441, and no tag is 0. */
fun channelQualityScore(name: String): Int {
    val m = QUALITY_HEIGHT.find(name) ?: return 0
    val height = m.groupValues[1].toIntOrNull() ?: return 0
    val progressive = m.groupValues[2].equals("p", ignoreCase = true)
    return height * 2 + if (progressive) 1 else 0
}

/** Link quality for a slow network: pick the lower version, not 1080p. */
const val QUALITY_LOW = 0
/** Link quality for a medium network: 720p. */
const val QUALITY_MEDIUM = 1
/** Link quality for a good network: Full HD 1080p. */
const val QUALITY_HIGH = 2

/** The quality tier for a measured network speed in kilobits per second. 0 = not measured: Full HD. */
fun qualityTierForSpeed(kbps: Long): Int = when {
    kbps <= 0 -> QUALITY_HIGH
    kbps < 2_000 -> QUALITY_LOW
    kbps < 8_000 -> QUALITY_MEDIUM
    else -> QUALITY_HIGH
}

/**
 * True when [newScore] is a better picture quality than [oldScore] for [tier].
 * Full HD picks the highest quality. Medium picks up to 720p. Low picks up to 576p.
 * When every choice is above the limit, the lowest one wins, so a slow network gets the lightest link.
 */
fun betterQualityForTier(tier: Int, newScore: Int, oldScore: Int): Boolean {
    val cap = when (tier) {
        QUALITY_LOW -> 1153 // 576p
        QUALITY_MEDIUM -> 1441 // 720p
        else -> return newScore > oldScore
    }
    val newFits = newScore <= cap
    val oldFits = oldScore <= cap
    return when {
        newFits && oldFits -> newScore > oldScore
        newFits -> true
        oldFits -> false
        else -> newScore < oldScore
    }
}

/**
 * Combines playlists into one list without duplicate channels. Rows of the same channel become one row:
 * a working link wins over a link that failed the link test ([isDead]), then the picture quality for the
 * measured network speed ([qualityTier]) wins: Full HD for a good network, a lower version for a slow one.
 * The earlier row wins a tie. Each channel keeps the place of its first row, so the order of the first playlist stays.
 */
fun mergeChannels(
    rows: List<Channel>,
    isDead: (String) -> Boolean = { false },
    qualityTier: Int = QUALITY_HIGH,
): List<Channel> = mergeRows(rows, extraFrom = rows.size, isDead = isDead, qualityTier = qualityTier)

/**
 * Merges the main list with extra link rows. It works as [mergeChannels], but an extra row never
 * changes the name, group or logo of a channel from the main list; it only gives the link.
 * A channel that is only in the extra rows keeps its own name, group and logo.
 */
fun mergeLanguageChannels(
    mainRows: List<Channel>,
    extraRows: List<Channel>,
    isDead: (String) -> Boolean = { false },
    qualityTier: Int = QUALITY_HIGH,
): List<Channel> = mergeRows(mainRows + extraRows, extraFrom = mainRows.size, isDead = isDead, qualityTier = qualityTier)

private fun mergeRows(
    rows: List<Channel>,
    extraFrom: Int,
    isDead: (String) -> Boolean,
    qualityTier: Int,
): List<Channel> {
    class Pick(val index: Int, var channel: Channel, var dead: Boolean, var score: Int)
    val picks = LinkedHashMap<String, Pick>()
    rows.forEachIndexed { index, channel ->
        val key = channelMatchKey(channel.name).ifEmpty { channel.url }
        val dead = isDead(channel.url)
        val score = channelQualityScore(channel.name)
        val old = picks[key]
        if (old == null) {
            picks[key] = Pick(index, channel, dead, score)
            return@forEachIndexed
        }
        // A working link beats a dead link, also when the dead link has a better picture quality.
        val take = if (dead == old.dead) betterQualityForTier(qualityTier, score, old.score) else !dead
        if (!take) return@forEachIndexed
        // An extra link for a main channel keeps the main row's name, group and logo.
        old.channel = if (index >= extraFrom && old.index < extraFrom) {
            old.channel.copy(
                url = channel.url,
                userAgent = channel.userAgent?.takeIf { it.isNotBlank() } ?: old.channel.userAgent,
                referrer = channel.referrer?.takeIf { it.isNotBlank() } ?: old.channel.referrer,
                headers = old.channel.headers + channel.headers,
                fastCheck = old.channel.fastCheck || channel.fastCheck,
            )
        } else {
            channel
        }
        old.dead = dead
        old.score = score
    }
    return picks.values.sortedBy { it.index }.map { it.channel }
}

/**
 * Keeps only the rows whose channel is also in [mainRows]. Extra lists that only add links use this,
 * so they never bring in channels from another language or a new group.
 */
fun keepKnownChannels(rows: List<Channel>, mainRows: List<Channel>): List<Channel> {
    val keys = mainRows.map { channelMatchKey(it.name) }.toSet()
    return rows.filter { channelMatchKey(it.name) in keys }
}

/**
 * The place of a channel group in the default order for languages other than Malayalam:
 * 0 = movies, 1 = entertainment, 2 = news, 3 = other groups, 4 = religious (last).
 * A group with more than one tag, such as "Culture;Religious" or "Classic;Movies", takes the strongest match.
 */
fun categoryRank(group: String): Int {
    val words = group.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
    fun has(vararg keys: String) = words.any { it in keys }
    return when {
        has("religious", "devotional", "spiritual") -> 4
        has("movies", "movie") -> 0
        has("entertainment") -> 1
        has("news") -> 2
        else -> 3
    }
}

/** A row that only separates the list ("##### SPORTS #####", "------"), not a channel. */
fun isSeparatorName(name: String): Boolean {
    val t = name.trim()
    if (t.none(Char::isLetterOrDigit)) return t.length >= 3
    val lead = t.takeWhile { it in NAME_DECOR || it == ' ' }.count { it in NAME_DECOR }
    val trail = t.takeLastWhile { it in NAME_DECOR || it == ' ' }.count { it in NAME_DECOR }
    return lead >= 2 && trail >= 2
}

/** Sends a udp:// or rtp:// multicast link through a udpxy proxy: udp://@239.1.1.1:1234 → http://192.168.1.1:4022/udp/239.1.1.1:1234. */
fun rewriteUdpUrl(url: String, proxy: String?): String {
    val base = proxy?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
        ?.let { if ("://" in it) it else "http://$it" } ?: return url
    val scheme = url.substringBefore("://", "").lowercase()
    if (scheme != "udp" && scheme != "rtp") return url
    return "$base/$scheme/${url.substringAfter("://").removePrefix("@")}"
}

/** The number shown beside each channel in the list. Keyed by [channelKey]. */
fun numberChannels(
    shown: List<Channel>,
    group: String,
    numberEveryGroup: Boolean,
    oneNumberForRepeats: Boolean,
    numberFavorites: Boolean,
): Map<String, Int> {
    val numbers = LinkedHashMap<String, Int>()
    if (group == GROUP_FAVORITES && numberFavorites) {
        shown.forEachIndexed { index, channel -> numbers[channelKey(channel)] = index + 1 }
        return numbers
    }
    if (!numberEveryGroup) {
        shown.forEachIndexed { index, channel -> numbers[channelKey(channel)] = index + 1 }
        return numbers
    }
    val counters = HashMap<String, Int>()
    val byName = HashMap<String, Int>()
    shown.forEach { channel ->
        val groupKey = channel.group.lowercase()
        val nameKey = groupKey + "\u0000" + channel.name.lowercase()
        val existing = if (oneNumberForRepeats) byName[nameKey] else null
        if (existing != null) {
            numbers[channelKey(channel)] = existing
            return@forEach
        }
        val next = (counters[groupKey] ?: 0) + 1
        counters[groupKey] = next
        byName[nameKey] = next
        numbers[channelKey(channel)] = next
    }
    return numbers
}
