package io.github.revocx35.cy35.data

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.revocx35.cy35.core.ApiClient
import io.github.revocx35.cy35.core.ApiException
import io.github.revocx35.cy35.core.ContactState
import io.github.revocx35.cy35.core.DeauthState
import io.github.revocx35.cy35.core.AttackState
import io.github.revocx35.cy35.core.BtState
import io.github.revocx35.cy35.core.MediaState
import io.github.revocx35.cy35.core.PlayerState
import io.github.revocx35.cy35.core.RadState
import io.github.revocx35.cy35.core.SpecFrame
import io.github.revocx35.cy35.core.SpamState
import io.github.revocx35.cy35.core.StreamClient
import io.github.revocx35.cy35.core.originString
import io.github.revocx35.cy35.core.parseServerUrl
import io.github.revocx35.cy35.core.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl

/**
 * App state and the receiver session, mirroring the web client's boot → sign-in → cockpit flow:
 *
 *  - server address → `GET /api/me` decides between the login screen and the cockpit,
 *  - the cockpit's state is the WebSocket's own `state` frames (so the UI shows the device's truth, not a guess),
 *  - spectrum frames land in [spectrum] for the scope; PCM lands in the audio sink.
 *
 * One stream for the whole app: the server sends nothing while nobody is connected, so it opens when the app is
 * in the foreground and listening, and closes when the owner leaves.
 */
class AppController(private val graph: AppGraph) {

    private var api: ApiClient? = null
    private var base: HttpUrl? = null
    private var stream: StreamClient? = null

    /** Exposed for sign-out; null before a receiver is known. */
    val apiOrNull: ApiClient? get() = api

    private val _authed = MutableStateFlow<Boolean?>(null)   // null = still probing
    val authed: StateFlow<Boolean?> = _authed.asStateFlow()

    private val _user = MutableStateFlow("")
    val user: StateFlow<String> = _user.asStateFlow()

    private val _error = MutableStateFlow<ApiException?>(null)
    val error: StateFlow<ApiException?> = _error.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _state = MutableStateFlow(RadState())
    val state: StateFlow<RadState> = _state.asStateFlow()

    private val _spectrum = MutableStateFlow<FloatArray?>(null)
    /** Newest 512-bin dBFS frame (left→right across the tuner span). */
    val spectrum: StateFlow<FloatArray?> = _spectrum.asStateFlow()

    private val _sig = MutableStateFlow(-140.0)
    /** Level at the tuned channel, dBFS (the squelch compares against it). */
    val sig: StateFlow<Double> = _sig.asStateFlow()

    private val _audio = MutableStateFlow(false)
    /** The audio sink is open and the owner asked to listen. */
    val audioOn: StateFlow<Boolean> = _audio.asStateFlow()

    private val _streamError = MutableStateFlow<String?>(null)
    val streamError: StateFlow<String?> = _streamError.asStateFlow()

    val serverUrl: StateFlow<String?> get() = graph.prefs.serverUrl

    /** Listening level (0..1), persisted. */
    val volume: StateFlow<Float> get() = graph.prefs.volume

    fun setVolume(v: Float) = graph.noteVolume(v)

    /** Audio buffered by the sink, for the status line. */
    fun bufferedMs(): Int = graph.audio.bufferedMs()
    val usernamePref: StateFlow<String?> get() = graph.prefs.username

    /** The transmitter-side runs the radar screens mirror. */
    private val _deauth = MutableStateFlow(DeauthState())
    val deauth: StateFlow<DeauthState> = _deauth.asStateFlow()

    private val _attack = MutableStateFlow(AttackState())
    /** The R74M Fast Pair attack state (WhisperPair). */
    val attack: StateFlow<AttackState> = _attack.asStateFlow()

    private val _spam = MutableStateFlow(SpamState())
    val spam: StateFlow<SpamState> = _spam.asStateFlow()

    private val _player = MutableStateFlow(PlayerState())
    val player: StateFlow<PlayerState> = _player.asStateFlow()

    private var foreground = false

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                foreground = true
                if (_authed.value == true) openStream()
            }

            override fun onStop(owner: LifecycleOwner) {
                foreground = false
                closeStream()
            }
        })
    }

    /* ------------------------------------------------------------------ boot */

    suspend fun boot() {
        val url = serverUrl.value
        if (url == null) {
            _authed.value = false
            return
        }
        val parsed = parseServerUrl(url) ?: run {
            _authed.value = false
            return
        }
        attach(parsed)
        probe()
    }

    private fun attach(url: HttpUrl) {
        base = url
        graph.trust.serverHost = url.host
        api = graph.api(url).also { it.onUnauthorized = { onUnauthorized() } }
        stream?.close()
        stream = null
        _authed.value = null
        _error.value = null
        _spectrum.value = null
    }

    private fun onUnauthorized() {
        closeStream()
        _authed.value = false
    }

    /** `GET /api/me`: signed in (cockpit) or login screen. */
    suspend fun probe() {
        val client = api ?: return
        _loading.value = true
        try {
            val me = withContext(Dispatchers.IO) { client.probe() }
            _user.value = me.user
            graph.prefs.setUsername(me.user)
            _authed.value = true
            _error.value = null
        } catch (e: ApiException) {
            if (e.code == ApiException.UNAUTHORIZED) {
                _authed.value = false
                _error.value = null
            } else {
                _authed.value = false
                _error.value = e
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            _loading.value = false
        }
    }

    /** Saves an owner-typed address and probes it. */
    suspend fun connect(input: String, allowHttp: Boolean): Boolean {
        val url = parseServerUrl(input) ?: run {
            _error.value = ApiException(0, "bad_url", "That is not a usable address.")
            return false
        }
        _loading.value = true
        try {
            attach(url)
            probe()
            // A 401 means "that box is a CY35, it just wants a sign-in": keep the address.
            if (_error.value == null) {
                graph.prefs.setServer(url.originString(), allowHttp)
                return _authed.value == true
            }
            api = null
            return false
        } catch (e: CancellationException) {
            throw e
        } finally {
            _loading.value = false
        }
    }

    suspend fun login(user: String, password: String): Boolean {
        val client = api ?: return false
        _loading.value = true
        try {
            val me = withContext(Dispatchers.IO) { client.login(user, password) }
            _user.value = me.user
            graph.prefs.setUsername(user)
            _authed.value = true
            _error.value = null
            return true
        } catch (e: ApiException) {
            _error.value = e
            return false
        } catch (e: CancellationException) {
            throw e
        } finally {
            _loading.value = false
        }
    }

    /** Forget the receiver (server screen again); secrets go with it. */
    fun changeServer() {
        closeStream()
        graph.forgetServer()
        graph.prefs.setServer(null, graph.prefs.allowHttp.value)
        api = null
        base = null
        _authed.value = false
        _state.value = RadState()
        _spectrum.value = null
        _error.value = null
    }

    /** After a sign-out: keep the receiver known (login screen), drop everything session-scoped. */
    fun afterSignOut() {
        closeStream()
        val url = serverUrl.value?.let { parseServerUrl(it) }
        if (url != null) attach(url)
        _authed.value = false
        _state.value = RadState()
        _spectrum.value = null
        _error.value = null
    }

    fun reset() {
        closeStream()
        api = null
        base = null
        _authed.value = false
        _user.value = ""
        _state.value = RadState()
        _spectrum.value = null
        _error.value = null
    }

    /* ---------------------------------------------------------------- stream */

    fun openStream() {
        val client = api ?: return
        if (stream != null) return
        val s = StreamClient(graph.http, client.baseUrl)
        stream = s
        s.connect(object : StreamClient.Listener {
            override fun onOpen() {
                _streamError.value = null
                s.start()
                if (_audio.value) graph.audio.start()
            }

            override fun onState(state: RadState) {
                _state.value = state
                if (state.rtl) _sig.value = _sig.value
            }

            override fun onSpec(frame: SpecFrame) {
                if (frame.data.isEmpty()) return
                _spectrum.value = FloatArray(frame.data.size) { i -> frame.data[i].toFloat() }
                _sig.value = frame.sig
            }

            override fun onAudio(pcm: ByteArray) {
                graph.audio.feed(pcm)
            }

            override fun onClosed(reason: String) {
                _streamError.value = reason
            }
        })
    }

    fun closeStream() {
        stream?.close()
        stream = null
        graph.audio.stop()
    }

    /* ------------------------------------------------------------ receiver */

    fun listen(on: Boolean) {
        val s = stream ?: return
        if (on) {
            if (graph.audio.start()) {
                _audio.value = true
                s.start()
            } else {
                _streamError.value = "audio device busy"
            }
        } else {
            _audio.value = false
            s.stop()
            graph.audio.stop()
        }
    }

    /** The DSP's own run flag (`start`/`stop`) — demodulation on the Pi, independent of the phone's sink. */
    fun setRunning(on: Boolean) {
        _state.value = _state.value.copy(running = on)
        if (on) stream?.start() else stream?.stop()
    }

    fun tune(hz: Long) {
        val st = _state.value
        val f = hz.coerceIn(st.min, st.max)
        _state.value = st.copy(freq = f)
        stream?.tune(f)
    }

    fun setMode(mode: String) {
        _state.value = _state.value.copy(mode = mode)
        stream?.mode(mode)
    }

    fun setGain(g: Double) {
        _state.value = _state.value.copy(gain = g.coerceIn(0.0, 49.6))
        stream?.gain(g)
    }

    fun setAgc(on: Boolean) {
        _state.value = _state.value.copy(agc = on)
        stream?.agc(on)
    }

    fun setBandwidth(bw: Long) {
        val st = _state.value
        val clamped = bw.coerceIn(st.bw_range.firstOrNull() ?: 3000, st.bw_range.lastOrNull() ?: 20000)
        _state.value = st.copy(bw = clamped)
        stream?.bandwidth(clamped)
    }

    fun setSquelch(s: Double) {
        _state.value = _state.value.copy(squelch = s.coerceIn(-100.0, 0.0))
        stream?.squelch(s)
    }

    /* --------------------------------------------------------------- radars */

    suspend fun ols(): ContactState = withContext(Dispatchers.IO) { mustApi().ols() }

    suspend fun olsPause(paused: Boolean): ContactState = withContext(Dispatchers.IO) { mustApi().olsPause(paused) }

    suspend fun deauth(): DeauthState = withContext(Dispatchers.IO) { mustApi().deauth().also { _deauth.value = it } }

    suspend fun attack(bssids: List<String>, mode: String): DeauthState =
        withContext(Dispatchers.IO) { mustApi().attack(bssids, mode).also { _deauth.value = it } }

    suspend fun stopAttack(): DeauthState = withContext(Dispatchers.IO) { mustApi().stopAttack().also { _deauth.value = it } }

    suspend fun bt(): BtState = withContext(Dispatchers.IO) { mustApi().bt() }

    suspend fun btPause(paused: Boolean): BtState = withContext(Dispatchers.IO) { mustApi().btPause(paused) }

    suspend fun btAttack(addr: String): AttackState = withContext(Dispatchers.IO) { mustApi().btAttack(addr).also { _attack.value = it } }

    suspend fun btAttackState(): AttackState = withContext(Dispatchers.IO) { mustApi().btAttackState().also { _attack.value = it } }

    suspend fun btStopAttack(): AttackState = withContext(Dispatchers.IO) { mustApi().btStopAttack().also { _attack.value = it } }

    suspend fun spam(): SpamState = withContext(Dispatchers.IO) { mustApi().spam().also { _spam.value = it } }

    suspend fun startSpam(collections: List<String>, payloads: List<String> = emptyList()): SpamState =
        withContext(Dispatchers.IO) { mustApi().startSpam(collections, payloads).also { _spam.value = it } }

    suspend fun stopSpam(): SpamState = withContext(Dispatchers.IO) { mustApi().stopSpam().also { _spam.value = it } }

    suspend fun media(): MediaState = withContext(Dispatchers.IO) { mustApi().media() }

    suspend fun play(name: String): PlayerState = withContext(Dispatchers.IO) { mustApi().play(name).also { _player.value = it } }

    suspend fun stopPlayback(): PlayerState = withContext(Dispatchers.IO) { mustApi().stopPlayback().also { _player.value = it } }

    suspend fun upload(addr: String, volume: Int, file: java.io.File): MediaState =
        withContext(Dispatchers.IO) { mustApi().upload(addr, volume, file, "application/octet-stream") }

    suspend fun setWifi(ssid: String, password: String): io.github.revocx35.cy35.core.Ok =
        withContext(Dispatchers.IO) { mustApi().setWifi(ssid, password) }

    suspend fun setAccount(current: String, newUser: String, newPass: String): io.github.revocx35.cy35.core.Ok =
        withContext(Dispatchers.IO) { mustApi().setAccount(current, newUser, newPass) }

    private fun mustApi(): ApiClient = api ?: throw ApiException(0, ApiException.NETWORK, "Not connected to a receiver.")

    /** Runs [block] and turns any failure into the shared [error] text (screens show it as a toast line). */
    fun launchCatching(block: suspend () -> Unit) {
        graph.scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                _streamError.value = e.userMessage()
            }
        }
    }
}

/** Marker so `BANDS` can be read without importing the core package in every screen. */
typealias BandsHolder = io.github.revocx35.cy35.core.Band
