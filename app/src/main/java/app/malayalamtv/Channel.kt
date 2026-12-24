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
)

const val GROUP_ALL = "All"
const val GROUP_FAVORITES = "★ Favorites"
const val GROUP_RECENT = "Recent"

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
