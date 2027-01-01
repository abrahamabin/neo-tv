package app.malayalamtv

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File

/** A channel from the remote channel list, with the language it belongs to. */
data class RemoteEntry(val language: String, val rows: List<Channel>)

/** The remote channel list: its version and all entries. */
data class RemoteList(val version: String, val entries: List<RemoteEntry>) {
    /** The rows for one language, in the order of the JSON list. */
    fun rowsFor(language: String): List<Channel> {
        val wanted = normalizeLanguage(language)
        return entries.filter { it.language == wanted }.flatMap { it.rows }
    }
}

/** The remote list of extra channels. New channels go here, so they need no app update. */
const val CHANNELS_URL = "https://raw.githubusercontent.com/abrahamabin/neo-tv/main/channels.json"

/**
 * Reads and saves the remote channel list: {"version":1,"channels":[{"name","url","group","language",
 * "logo","userAgent","referrer","links":[...]}]}. Each channel can carry extra links, which the app
 * tries as fallbacks when the first link fails.
 */
object RemoteChannels {
    private const val FILE_NAME = "channels.json"

    fun parse(json: String): RemoteList {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return RemoteList("", emptyList())
        val version = root.optString("version").trim()
        val array = root.optJSONArray("channels") ?: return RemoteList(version, emptyList())
        val out = ArrayList<RemoteEntry>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            val language = normalizeLanguage(o.optString("language").trim().ifEmpty { "English Movies" })
            val group = o.optString("group").trim().ifEmpty { "Movies" }
            val logo = o.optString("logo").trim().takeIf { it.isNotEmpty() }
            val agent = o.optString("userAgent").trim().takeIf { it.isNotEmpty() }
            val referrer = o.optString("referrer").trim().takeIf { it.isNotEmpty() }
            val fastCheck = language == "English Movies"
            val urls = ArrayList<String>()
            val links = o.optJSONArray("links")
            if (links != null) {
                for (j in 0 until links.length()) {
                    val link = links.optString(j).trim()
                    if (link.startsWith("http://") || link.startsWith("https://")) urls.add(link)
                }
            }
            val primary = o.optString("url").trim()
            if (primary.startsWith("http://") || primary.startsWith("https://")) urls.add(0, primary)
            val distinct = urls.distinct()
            if (distinct.isEmpty()) continue
            // Each link becomes its own row with the same name, so the merge keeps one and
            // altLinksFor can try the others when the first link fails.
            val rows = distinct.map { Channel(name, it, group, logo, agent, referrer = referrer, fastCheck = fastCheck) }
            out.add(RemoteEntry(language, rows))
        }
        return RemoteList(version, out)
    }

    private fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    fun cached(context: Context): RemoteList = runCatching {
        val f = file(context)
        if (f.exists()) parse(f.readText()) else RemoteList("", emptyList())
    }.getOrDefault(RemoteList("", emptyList()))

    /** Downloads the channel list and saves it. Returns the list version on success, or null on failure. */
    suspend fun update(context: Context, client: OkHttpClient): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(CHANNELS_URL)
                .header("User-Agent", ChannelStore.USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val body = response.body?.string().orEmpty()
                val list = parse(body)
                if (list.entries.isEmpty()) return@runCatching null
                file(context).writeText(body)
                list.version.ifBlank { "1" }
            }
        }.getOrNull()
    }
}
