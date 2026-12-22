package app.malayalamtv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.coroutines.resume

/** What one sync did. */
enum class SyncResult { IN_SYNC, SENT, RECEIVED, MERGED, CHOOSE, FAILED }

/** Why a sync failed, in words the viewer can act on. */
enum class SyncProblem { WRONG_CODE, UNREACHABLE, OTHER }

data class SyncOutcome(val result: SyncResult, val problem: SyncProblem? = null, val detail: String? = null)

/** Another device on the same Wi-Fi that shows Settings → Sync. */
data class SyncPeer(val name: String, val address: String)

/**
 * Sync between devices: compares each setting with what it was after the last sync. A setting only one side
 * changed goes the other way. A setting both sides changed keeps the value of the device you sync from.
 */
object SyncEngine {
    /** Each setting and a short fingerprint of its value, by its key. */
    fun parts(json: String): Map<String, String> {
        val items = runCatching { JSONObject(json).optJSONObject("prefs") }.getOrNull() ?: return emptyMap()
        val out = sortedMapOf<String, String>()
        val keys = items.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            out[key] = sha256(canonical(items.opt(key))).take(16)
        }
        return out
    }

    /** The setup's fingerprint: the same values in any key order give the same fingerprint. */
    fun fingerprint(json: String): String =
        sha256(parts(json).entries.joinToString("\n") { it.key + "=" + it.value })

    /** [local] with the [taken] settings as [remote] has them (or removed, where the other device removed them). */
    fun merge(local: String, remote: String, taken: Set<String>): String {
        val out = runCatching { JSONObject(local) }.getOrDefault(JSONObject())
        val items = out.optJSONObject("prefs") ?: JSONObject().also { out.put("prefs", it) }
        val theirs = runCatching { JSONObject(remote).optJSONObject("prefs") }.getOrNull() ?: JSONObject()
        for (key in taken) {
            val item = theirs.opt(key)
            if (item != null && item != JSONObject.NULL) items.put(key, item) else items.remove(key)
        }
        return out.toString()
    }

    private fun canonical(v: Any?): String = when (v) {
        is JSONObject -> v.keys().asSequence().sorted().joinToString(",", "{", "}") { JSONObject.quote(it) + ":" + canonical(v.opt(it)) }
        is org.json.JSONArray -> (0 until v.length()).joinToString(",", "[", "]") { canonical(v.opt(it)) }
        is String -> JSONObject.quote(v)
        null, JSONObject.NULL -> "null"
        else -> v.toString()
    }

    private fun sha256(text: String) =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}

/**
 * While Settings → Sync shows "Same Wi-Fi": this device listens on the home network (ports 8765–8775) and
 * answers another device that knows the 4-digit code it shows. The other device's setup comes and goes as JSON.
 */
class LanSyncHost(private val context: Context, private val store: ChannelStore) {
    private val random = SecureRandom()
    private val _code = MutableStateFlow(newCode())
    val code: StateFlow<String> = _code
    val name: String = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android TV"
    @Volatile private var port = 0
    @Volatile private var server: ServerSocket? = null
    private val wrong = AtomicInteger()
    private var registration: NsdManager.RegistrationListener? = null

    private fun newCode() = "%04d".format(random.nextInt(10_000))

    /** Starts listening and tells other devices on the Wi-Fi that this one is here. False when no port is free. */
    fun start(): Boolean {
        if (server != null) return true
        val ss = (8765..8775).firstNotNullOfOrNull { p -> runCatching { ServerSocket(p) }.getOrNull() } ?: return false
        server = ss
        port = ss.localPort
        thread(name = "neotv-sync-host", isDaemon = true) {
            while (!ss.isClosed) {
                val socket = runCatching { ss.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { socket.use { handle(it) } } }
            }
        }
        register()
        return true
    }

    fun stop() {
        registration?.let { r -> runCatching { (context.getSystemService(Context.NSD_SERVICE) as NsdManager).unregisterService(r) } }
        registration = null
        runCatching { server?.close() }
        server = null
    }

    private fun register() {
        val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        val info = NsdServiceInfo().apply {
            serviceName = name
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        registration = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, error: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, error: Int) {}
        }.also { runCatching { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, it) } }
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = 20_000
        val input = BufferedInputStream(socket.getInputStream())
        val out = socket.getOutputStream()
        val request = readLine(input)?.split(' ') ?: return
        val method = request.getOrNull(0).orEmpty()
        val path = request.getOrNull(1).orEmpty().substringBefore('?')
        var length = 0
        while (true) {
            val line = readLine(input) ?: return
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon > 0 && line.substring(0, colon).trim().equals("Content-Length", ignoreCase = true)) {
                length = line.substring(colon + 1).trim().toIntOrNull() ?: 0
            }
        }
        if (method != "POST" || path != "/api" || length !in 0..MAX_BODY) return respond(out, 404, """{"ok":false}""")
        val body = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(body, read, length - read)
            if (n < 0) break
            read += n
        }
        val fields = parseForm(String(body, 0, read, Charsets.UTF_8))
        if (!MessageDigest.isEqual(fields["code"].orEmpty().trim().toByteArray(), code.value.toByteArray())) {
            if (wrong.incrementAndGet() >= MAX_WRONG) {
                wrong.set(0)
                _code.value = newCode()
            }
            return respond(out, 403, """{"ok":false}""")
        }
        wrong.set(0)
        val answer = when (fields["action"]) {
            "sync_get" -> store.syncSnapshot()
            "sync_put" -> {
                val problem = store.applySync(fields["data"].orEmpty())
                JSONObject().put("ok", problem == null).put("error", problem.orEmpty()).toString()
            }
            else -> """{"ok":false}"""
        }
        respond(out, 200, answer)
    }

    private fun readLine(input: InputStream): String? {
        val sb = StringBuilder()
        while (sb.length < 8_192) {
            val c = input.read()
            if (c < 0) return if (sb.isEmpty()) null else sb.toString()
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(c.toChar())
        }
        return null
    }

    private fun respond(out: OutputStream, status: Int, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val reason = if (status == 200) "OK" else if (status == 403) "Forbidden" else "Not Found"
        out.write("HTTP/1.1 $status $reason\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n".toByteArray())
        out.write(bytes)
        out.flush()
    }

    companion object {
        const val SERVICE_TYPE = "_neotv-sync._tcp"
        private const val MAX_BODY = 8 * 1024 * 1024
        private const val MAX_WRONG = 5

        fun parseForm(body: String): Map<String, String> = body.split('&').filter { it.isNotEmpty() }.associate { pair ->
            val i = pair.indexOf('=')
            val key = if (i < 0) pair else pair.substring(0, i)
            val value = if (i < 0) "" else pair.substring(i + 1)
            runCatching { URLDecoder.decode(key, "UTF-8") to URLDecoder.decode(value, "UTF-8") }
                .getOrElse { key to value }
        }
    }
}

/** Finds the other devices on the Wi-Fi that show Settings → Sync, as they come. */
@Suppress("DEPRECATION")
fun discoverSyncPeers(context: Context, ownName: String): Flow<List<SyncPeer>> = callbackFlow {
    val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    if (nsd == null) {
        trySend(emptyList())
        awaitClose { }
        return@callbackFlow
    }
    val found = LinkedHashMap<String, SyncPeer>()
    val resolving = Mutex()
    val listener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(type: String) {}
        override fun onDiscoveryStopped(type: String) {}
        override fun onStartDiscoveryFailed(type: String, error: Int) {}
        override fun onStopDiscoveryFailed(type: String, error: Int) {}
        override fun onServiceLost(info: NsdServiceInfo) {
            found.remove(info.serviceName)
            trySend(found.values.toList())
        }
        override fun onServiceFound(info: NsdServiceInfo) {
            if (info.serviceName == ownName) return
            // One resolve at a time: Android refuses a second while one runs.
            launch {
                resolving.withLock {
                    suspendCancellableCoroutine<Unit> { done ->
                        nsd.resolveService(info, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(i: NsdServiceInfo, error: Int) {
                                if (done.isActive) done.resume(Unit)
                            }
                            override fun onServiceResolved(i: NsdServiceInfo) {
                                val addresses = if (Build.VERSION.SDK_INT >= 34) i.hostAddresses else listOfNotNull(i.host)
                                val url = peerUrl(addresses, i.port)
                                if (url != null) {
                                    found[i.serviceName] = SyncPeer(i.serviceName, url)
                                    trySend(found.values.toList())
                                }
                                if (done.isActive) done.resume(Unit)
                            }
                        })
                    }
                }
            }
        }
    }
    runCatching { nsd.discoverServices(LanSyncHost.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
    trySend(emptyList())
    awaitClose { runCatching { nsd.stopServiceDiscovery(listener) } }
}

/** The other device's address for a request: IPv4 when it has one, else IPv6 in brackets. */
fun peerUrl(addresses: List<InetAddress>, port: Int): String? {
    val address = addresses.firstOrNull { it is java.net.Inet4Address } ?: addresses.firstOrNull() ?: return null
    val host = address.hostAddress?.substringBefore('%') ?: return null
    return if (address is Inet6Address) "http://[$host]:$port" else "http://$host:$port"
}

/** Talks to another device that shows Settings → Sync. */
object SyncClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .build()

    /** Sends a setup to the other device and throws when the other device did not take it. */
    private fun put(address: String, code: String, data: String) {
        val reply = call(address, code, "sync_put", data)
        val ok = runCatching { JSONObject(reply).optBoolean("ok", false) }.getOrDefault(false)
        if (!ok) {
            val detail = runCatching { JSONObject(reply).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
            throw SyncProblemException(SyncProblem.OTHER, detail ?: "the other device did not take the setup")
        }
    }

    private fun call(address: String, code: String, action: String, data: String = ""): String {
        val form = FormBody.Builder().add("code", code).add("action", action)
        if (data.isNotEmpty()) form.add("data", data)
        val request = Request.Builder().url(address.trimEnd('/') + "/api").post(form.build()).build()
        http.newCall(request).execute().use { response ->
            if (response.code == 403) throw SyncProblemException(SyncProblem.WRONG_CODE, "wrong code")
            if (!response.isSuccessful) throw SyncProblemException(SyncProblem.OTHER, "the other device replied HTTP ${response.code}")
            return response.body?.string().orEmpty()
        }
    }

    /**
     * Syncs this device with [peer]. [direction]: "AUTO" by what changed since the last sync, "SEND" keeps this
     * device's setup on both, "TAKE" takes the other device's setup.
     */
    suspend fun sync(store: ChannelStore, peer: SyncPeer, code: String, direction: String = "AUTO"): SyncOutcome =
        withContext(Dispatchers.IO) {
            val storeId = "lan:" + peer.address
            try {
                val local = store.syncSnapshot()
                val remote = call(peer.address, code, "sync_get")
                fun done(newLocal: String, newRemote: String, result: SyncResult): SyncOutcome {
                    store.setSyncBase(storeId, SyncEngine.parts(newLocal), SyncEngine.parts(newRemote))
                    store.syncLastAt = System.currentTimeMillis()
                    store.syncLastResult = result.name
                    return SyncOutcome(result)
                }
                if (direction == "SEND") {
                    put(peer.address, code, local)
                    return@withContext done(local, local, SyncResult.SENT)
                }
                if (direction == "TAKE") {
                    val problem = store.applySync(remote)
                    if (problem != null) return@withContext fail(store, SyncProblem.OTHER, problem)
                    return@withContext done(store.syncSnapshot(), remote, SyncResult.RECEIVED)
                }
                if (SyncEngine.fingerprint(local) == SyncEngine.fingerprint(remote)) {
                    return@withContext done(local, remote, SyncResult.IN_SYNC)
                }
                val base = store.syncBase(storeId)
                    ?: return@withContext SyncOutcome(SyncResult.CHOOSE).also {
                        store.syncLastAt = System.currentTimeMillis()
                        store.syncLastResult = SyncResult.CHOOSE.name
                    }
                val localParts = SyncEngine.parts(local)
                val remoteParts = SyncEngine.parts(remote)
                val (baseLocal, baseRemote) = base
                val all = localParts.keys + remoteParts.keys
                // Settings only the other device changed come here; settings neither side changed stay as they are.
                val take = all.filter {
                    localParts[it] == baseLocal[it] && remoteParts[it] != baseRemote[it] && localParts[it] != remoteParts[it]
                }.toSet()
                // Settings this device changed go there. When both changed the same setting, this device's value wins.
                val send = all.any { localParts[it] != baseLocal[it] && localParts[it] != remoteParts[it] }
                val merged = if (take.isEmpty()) local else SyncEngine.merge(local, remote, take)
                val result = when {
                    take.isEmpty() && !send -> SyncResult.IN_SYNC
                    take.isEmpty() -> SyncResult.SENT
                    !send -> SyncResult.RECEIVED
                    else -> SyncResult.MERGED
                }
                if (take.isNotEmpty()) {
                    val problem = store.applySync(merged)
                    if (problem != null) return@withContext fail(store, SyncProblem.OTHER, problem)
                }
                if (send) {
                    put(peer.address, code, merged)
                    done(merged, merged, result)
                } else {
                    done(merged, remote, result)
                }
            } catch (e: SyncProblemException) {
                fail(store, e.problem, e.message.orEmpty())
            } catch (e: SocketTimeoutException) {
                fail(store, SyncProblem.UNREACHABLE, e.message.orEmpty())
            } catch (e: java.net.ConnectException) {
                fail(store, SyncProblem.UNREACHABLE, e.message.orEmpty())
            } catch (e: java.io.IOException) {
                fail(store, SyncProblem.UNREACHABLE, e.message.orEmpty())
            } catch (e: Exception) {
                fail(store, SyncProblem.OTHER, e.message ?: e.javaClass.simpleName)
            }
        }

    private fun fail(store: ChannelStore, problem: SyncProblem, detail: String): SyncOutcome {
        store.syncLastResult = SyncResult.FAILED.name
        return SyncOutcome(SyncResult.FAILED, problem, detail)
    }
}

class SyncProblemException(val problem: SyncProblem, message: String) : Exception(message)
