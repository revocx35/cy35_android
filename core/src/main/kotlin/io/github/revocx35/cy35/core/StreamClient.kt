package io.github.revocx35.cy35.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/**
 * The receiver stream: the server's `/ws` bridge (JSON state + spectrum frames, int16 PCM audio as binary
 * frames). Commands go out as the server's own small JSON objects — `sdr.DSP.cmd` keys, not a new protocol.
 *
 * One connection per listening session; the server sends nothing while nobody is connected, so the socket is
 * opened when the app is in the foreground and closed when it is not.
 */
class StreamClient(private val http: OkHttpClient, baseUrl: HttpUrl) {

    interface Listener {
        fun onOpen()
        fun onState(state: RadState)
        fun onSpec(frame: SpecFrame)
        fun onAudio(pcm: ByteArray)
        fun onClosed(reason: String)
    }

    /** `ws(s)://host[:port]/ws` — HttpUrl cannot hold a ws scheme, so the string is built from the HTTP one. */
    internal val wsUrl: String = baseUrl.toString()
        .replaceFirst("https://", "wss://")
        .replaceFirst("http://", "ws://")
        .trimEnd('/') + "/ws"

    @Volatile private var socket: WebSocket? = null
    @Volatile private var closedByUs = false

    val connected: Boolean get() = socket != null

    fun connect(listener: Listener) {
        closedByUs = false
        val req = Request.Builder().url(wsUrl).build()
        socket = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                // newWebSocket can fire onOpen before its return value is assigned: adopt the socket here.
                socket = webSocket
                listener.onOpen()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val obj = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
                when (obj["t"]?.jsonPrimitive?.contentOrNullSafe()) {
                    "state" -> runCatching { ApiJson.decodeFromJsonElement(RadState.serializer(), obj) }.getOrNull()?.let(listener::onState)
                    "spec" -> runCatching { ApiJson.decodeFromJsonElement(SpecFrame.serializer(), obj) }.getOrNull()?.let(listener::onSpec)
                }
            }

            override fun onMessage(webSocket: WebSocket, bytes: okio.ByteString) {
                listener.onAudio(bytes.toByteArray())
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                socket = null
                if (!closedByUs) listener.onClosed(reason.ifBlank { "closed" })
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                socket = null
                if (!closedByUs) listener.onClosed(t.message ?: "connection failed")
            }
        })
    }

    private fun send(json: String) {
        socket?.send(json)
    }

    fun start() = send("""{"t":"start"}""")

    fun stop() = send("""{"t":"stop"}""")

    fun tune(freq: Long) = send("""{"t":"freq","f":$freq}""")

    fun mode(mode: String) = send("""{"t":"mode","m":"$mode"}""")

    fun gain(gain: Double) = send("""{"t":"gain","g":$gain}""")

    fun agc(on: Boolean) = send("""{"t":"agc","on":$on}""")

    fun bandwidth(bw: Long) = send("""{"t":"bw","bw":$bw}""")

    fun squelch(s: Double) = send("""{"t":"squelch","s":$s}""")

    fun close() {
        closedByUs = true
        socket?.close(1000, "bye")
        socket = null
    }

    private fun kotlinx.serialization.json.JsonPrimitive.contentOrNullSafe(): String? = content
}
