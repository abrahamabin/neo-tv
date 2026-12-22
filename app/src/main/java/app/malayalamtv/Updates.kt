package app.malayalamtv

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/** A newer app version found on GitHub Releases. */
data class UpdateInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val pageUrl: String,
)

/**
 * Checks GitHub Releases for a newer NeoTV version, downloads the APK and opens the system installer.
 * To publish an update, make a GitHub Release with a tag like "v1.7.18" and attach the signed APK.
 * The repository must be public, because the app reads it without a login.
 */
object Updates {
    const val OWNER = "abrahamabin"
    const val REPO = "MalayalamTV"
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

    /** Takes the version number out of a tag: "v1.7.18" gives "1.7.18". */
    private fun versionName(text: String): String {
        val match = Regex("""(\d+(?:\.\d+)+)""").find(text) ?: return ""
        return match.groupValues[1]
    }

    /** Compares dotted versions: 1.7.18 is newer than 1.7.17. */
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

    /** Downloads the APK into the app's cache folder. [onProgress] gets 0 to 100. */
    suspend fun download(context: Context, info: UpdateInfo, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val file = File(dir, "NeoTV-${info.version}.apk")
            val temp = File(dir, "NeoTV-${info.version}.apk.part")
            temp.delete()
            val request = Request.Builder().url(info.apkUrl).header("User-Agent", USER_AGENT).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("The server replied with HTTP ${response.code}")
                val body = response.body ?: error("The server sent an empty file.")
                val total = body.contentLength()
                var done = 0L
                var lastPercent = -1
                temp.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            done += read
                            val percent = if (total > 0) ((done * 100) / total).toInt() else 0
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
                if (total > 0 && done != total) error("The download stopped early.")
                // A file that is not an APK for this app must not be installed.
                val archive = context.packageManager.getPackageArchiveInfo(temp.absolutePath, 0)
                    ?: error("The downloaded file is not a valid app.")
                if (archive.packageName != context.packageName) {
                    error("The downloaded file is for a different app.")
                }
            }
            file.delete()
            if (!temp.renameTo(file)) error("Could not save the update.")
            onProgress(100)
            file
        }

    /** True when this app may open the system installer. Always true before Android 8. */
    fun canInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Opens the system setting that lets this app install updates. */
    fun openInstallPermission(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .recoverCatching {
                context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
    }

    /** Opens the system installer for the downloaded APK. */
    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
