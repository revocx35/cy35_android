package io.github.revocx35.cy35.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * An API failure whose [message] is the server's own text (`{"err": "…"}`), written for the user.
 */
class ApiException(
    val status: Int,
    val code: String,
    override val message: String,
    cause: Throwable? = null,
) : IOException(message, cause) {
    val userMessage: String get() = message

    companion object {
        const val NETWORK = "network"
        const val TLS_UNTRUSTED = "tls_untrusted"
        const val TLS = "tls"
        const val REDIRECT = "redirect"
        const val NOT_CY35 = "not_cy35"
        const val UNAUTHORIZED = "unauthorized"
    }
}

fun Throwable.userMessage(): String = (this as? ApiException)?.userMessage ?: "Something went wrong."

/** The origin a browser would send: CY35's CSRF guard compares it with the Host header on every POST. */
fun HttpUrl.originString(): String {
    val defaultPort = HttpUrl.defaultPort(scheme)
    val host = if (host.contains(':')) "[$host]" else host
    return if (port == defaultPort) "$scheme://$host" else "$scheme://$host:$port"
}

/**
 * Normalizes what the owner typed into a site root URL, or null when it is not usable. A missing scheme means
 * http: CY35 is a LAN appliance on its own guest AP, plain HTTP by design (ARCHITECTURE.md § trade-off).
 */
fun parseServerUrl(input: String): HttpUrl? {
    val raw = input.trim()
    if (raw.isEmpty() || raw.any { it.isWhitespace() }) return null
    val withScheme = if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(raw)) raw else "http://$raw"
    val url = withScheme.toHttpUrlOrNull() ?: return null
    if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
    return url.newBuilder().encodedPath("/").query(null).fragment(null).build()
}

fun isLocalHost(host: String): Boolean {
    val h = host.lowercase().trim('[', ']')
    if (h == "localhost" || h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".home.arpa") || h.endsWith(".internal")) return true
    val v4 = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$").matchEntire(h)
    if (v4 != null) {
        val (a, b) = v4.destructured.let { it.component1().toInt() to it.component2().toInt() }
        return a == 10 || a == 127 || (a == 172 && (b in 16..31 || b == 35)) || (a == 192 && b == 168) || (a == 100 && b in 64..127) || (a == 169 && b == 254)
    }
    if (h.contains(':')) return h == "::1" || h.startsWith("fd") || h.startsWith("fc") || h.startsWith("fe80")
    return false
}

private val JSON_TYPE = "application/json".toMediaType()

suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { runCatching { cancel() } }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (!cont.isCancelled) cont.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            cont.resume(response) { _, _, _ -> response.close() }
        }
    })
}

fun mapTransportError(e: Throwable): ApiException = when {
    e is ApiException -> e
    e.isUntrustedCertificate() -> ApiException(0, ApiException.TLS_UNTRUSTED, "The server's certificate is not trusted.", cause = e)
    e is SSLException -> ApiException(0, ApiException.TLS, "Secure connection failed.", cause = e)
    else -> ApiException(0, ApiException.NETWORK, "Cannot reach the radio. Is the CY35 network joined?", cause = e)
}

private fun Throwable.isUntrustedCertificate(): Boolean {
    var t: Throwable? = this
    while (t != null) {
        if (t is CertPathValidatorException || t is CertificateException || t is SSLPeerUnverifiedException) return true
        if (t is SSLHandshakeException && t.message?.contains("Trust anchor", ignoreCase = true) == true) return true
        t = t.cause
    }
    return false
}

/**
 * HTTP client for the CY35 API: JSON bodies, the browser-equivalent `Origin` header the server's CSRF guard
 * demands, and no redirect following (a redirect means the address is wrong).
 */
class ApiClient(baseClient: OkHttpClient, val baseUrl: HttpUrl) {
    val origin: String = baseUrl.originString()

    /** Called on 401 for a request that needed the session (never for the login form). */
    @Volatile var onUnauthorized: (() -> Unit)? = null

    val http: OkHttpClient = baseClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .addInterceptor { chain ->
            val req = chain.request()
            if (req.url.host == baseUrl.host && req.url.port == baseUrl.port) {
                chain.proceed(req.newBuilder().header("Origin", origin).build())
            } else {
                chain.proceed(req)
            }
        }
        .build()

    fun url(path: String): HttpUrl = baseUrl.resolve(path) ?: throw IllegalArgumentException("bad path")

    private suspend fun exchange(method: String, path: String, jsonBody: String?): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url(path)).header("Accept", "application/json").header("Cache-Control", "no-store")
        if (method == "GET") builder.get() else builder.method(method, (jsonBody ?: "{}").toRequestBody(JSON_TYPE))
        val response = try {
            http.newCall(builder.build()).await()
        } catch (e: IOException) {
            throw mapTransportError(e)
        }
        response.use { res ->
            val text = try {
                res.body.string()
            } catch (e: IOException) {
                throw mapTransportError(e)
            }
            if (!res.isSuccessful) {
                if (res.isRedirect) {
                    throw ApiException(res.code, ApiException.REDIRECT, "The server redirected (to ${res.header("Location") ?: "another address"}). Use that address instead.")
                }
                val message = runCatching { ApiJson.decodeFromString(ApiErrorBody.serializer(), text).err }.getOrNull()
                if (res.code == 401 && sessionPath(path)) onUnauthorized?.invoke()
                throw ApiException(res.code, if (res.code == 401) ApiException.UNAUTHORIZED else "http_error",
                    message?.takeIf { it.isNotBlank() } ?: "Request failed (${res.code}).")
            }
            text
        }
    }

    private suspend fun <T> decode(path: String, out: KSerializer<T>, text: String): T = try {
        ApiJson.decodeFromString(out, text.ifEmpty { "null" })
    } catch (e: Exception) {
        throw ApiException(200, ApiException.NOT_CY35, "Unexpected answer from /${path.trimStart('/')}. Is this a CY35 receiver?", cause = e)
    }

    private suspend fun <T> request(method: String, path: String, jsonBody: String?, out: KSerializer<T>): T =
        decode(path, out, exchange(method, path, jsonBody))

    private suspend inline fun <reified T> get(path: String): T = request("GET", path, null, serializer<T>())

    @Suppress("UNCHECKED_CAST")
    private suspend inline fun <reified B : Any, reified T> send(method: String, path: String, body: B): T =
        request(method, path, ApiJson.encodeToString(serializer<B>() as KSerializer<Any>, body), serializer<T>())

    private suspend fun postIgnoring(path: String) {
        exchange("POST", path, null)
    }

    /* ------------------------------------------------------------------ public */

    /** `GET /api/me` — also the "is the session still good" probe. */
    suspend fun probe(): MeResponse {
        val me = get<MeResponse>("/api/me")
        if (me.user.isEmpty()) throw ApiException(200, ApiException.NOT_CY35, "That address answers, but it is not a CY35 receiver.")
        return me
    }

    suspend fun login(username: String, password: String): MeResponse = send("POST", "/api/login", Credentials(username, password))

    suspend fun logout() = postIgnoring("/api/logout")

    suspend fun me(): MeResponse = get("/api/me")

    /* ---------------------------------------------------------------- receiver */

    suspend fun rad(): RadState = get("/api/rad")

    suspend fun settings(): SettingsInfo = get("/api/settings")

    suspend fun setWifi(ssid: String, password: String): Ok = send("POST", "/api/settings", WifiRequest(ssid = ssid, password = password))

    suspend fun setAccount(current: String, newUser: String, newPass: String): Ok =
        send("POST", "/api/settings", AccountRequest(current_password = current, new_username = newUser, new_password = newPass))

    /* ------------------------------------------------------------------- radars */

    suspend fun ols(): ContactState = get("/api/ols")

    suspend fun olsPause(paused: Boolean): ContactState = send("POST", "/api/ols", PauseRequest(paused))

    suspend fun deauth(): DeauthState = get("/api/ols/deauth")

    suspend fun attack(bssids: List<String>, mode: String): DeauthState = send("POST", "/api/ols/deauth", RunRequest(bssids = bssids, mode = mode))

    suspend fun stopAttack(): DeauthState = send("POST", "/api/ols/deauth", RunRequest(stop = true))

    suspend fun bt(): BtState = get("/api/bt")

    suspend fun btPause(paused: Boolean): BtState = send("POST", "/api/bt", PauseRequest(paused))

    suspend fun btAttack(addr: String): AttackState = send("POST", "/api/bt/attack", AddrRequest(addr = addr))

    suspend fun btAttackState(): AttackState = get("/api/bt/attack")

    suspend fun btStopAttack(): AttackState = send("POST", "/api/bt/attack", AddrRequest(stop = true))

    suspend fun spam(): SpamState = get("/api/bt/spam")

    /** `POST /api/bt/spam {collections:[…]}` — one run over one or more lists. */
    suspend fun startSpam(collections: List<String>, payloads: List<String> = emptyList()): SpamState =
        send("POST", "/api/bt/spam", SpamRequest(collections = collections, payloads = payloads,
            collection = collections.firstOrNull().orEmpty()))

    suspend fun stopSpam(): SpamState = send("POST", "/api/bt/spam", SpamRequest(stop = true))

    suspend fun media(): MediaState = get("/api/bt/media")

    suspend fun play(name: String): PlayerState = send("POST", "/api/bt/media", PlayRequest(name = name))

    suspend fun stopPlayback(): PlayerState = send("POST", "/api/bt/media", PlayRequest(stop = true))

    /** `POST /api/bt/upload?addr=&volume=` — multipart, plays on the target when it lands. */
    suspend fun upload(addr: String, volume: Int, file: File, type: String): MediaState = withContext(Dispatchers.IO) {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", file.name, file.asRequestBody(type.toMediaType()))
            .build()
        val req = Request.Builder().url(url("/api/bt/upload?addr=$addr&volume=$volume"))
            .header("Origin", origin)
            .post(body)
            .build()
        val res = try {
            http.newCall(req).await()
        } catch (e: IOException) {
            throw mapTransportError(e)
        }
        res.use { r ->
            val text = r.body.string()
            if (!r.isSuccessful) {
                val message = runCatching { ApiJson.decodeFromString(ApiErrorBody.serializer(), text).err }.getOrNull()
                throw ApiException(r.code, "http_error", message?.takeIf { it.isNotBlank() } ?: "Upload failed (${r.code}).")
            }
            decode("/api/bt/upload", MediaState.serializer(), text)
        }
    }

    companion object {
        private fun sessionPath(path: String): Boolean = !path.startsWith("/api/login")
    }
}
