package app.malayalamtv

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** A newer app version found on GitHub Releases. */
data class UpdateInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val pageUrl: String,
)

/**
 * Checks GitHub Releases for a newer NeoTV version and opens the APK download in the browser.
 * Play Protect flags apps that install other apps, so NeoTV does not install updates itself.
 * To publish an update, make a GitHub Release with a tag like "v1.0.1" and attach the signed APK.
 * The repository must be public, because the app reads it without a login.
 */
object Updates {
    const val OWNER = "abrahamabin"
    const val REPO = "neo-tv"
    private const val LATEST_URL = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val USER_AGENT = "NeoTV/${BuildConfig.VERSION_NAME}"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /** Returns the newer version, or null when this app already has the latest version. */
    suspend fun check(): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(LATEST_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", USER_AGENT)
                .build()
            val json = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("GitHub replied with HTTP ${response.code}")
                JSONObject(response.body?.string().orEmpty())
            }
            val tag = json.optString("tag_name").trim()
            val version = versionName(tag).ifBlank { versionName(json.optString("name")) }
            if (version.isBlank() || compareVersions(version, BuildConfig.VERSION_NAME) <= 0) {
                return@runCatching null
            }
            val assets = json.optJSONArray("assets") ?: JSONArray()
            var apkUrl = ""
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            if (apkUrl.isBlank()) error("The latest release has no APK file.")
            UpdateInfo(
                version = version,
                notes = json.optString("body").trim(),
                apkUrl = apkUrl,
                pageUrl = json.optString("html_url"),
            )
        }
    }

    /** Takes the version number out of a tag: "v1.0.0" gives "1.0.0". */
    private fun versionName(text: String): String {
        val match = Regex("""(\d+(?:\.\d+)+)""").find(text) ?: return ""
        return match.groupValues[1]
    }

    /** Compares dotted versions: 1.0.1 is newer than 1.0.0. */
    fun compareVersions(a: String, b: String): Int {
        val pa = a.split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    /** Opens the APK download link in the browser. Returns false when no browser can open it. */
    fun openDownload(context: Context, info: UpdateInfo): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
