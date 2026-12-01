package io.github.revocx35.cy35.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Non-secret app settings: the one receiver this phone talks to, the last user name, the audio level, the
 * screenshot-protection switch and certificates the owner chose to trust for that host. The session cookie is the
 * secret and lives encrypted in [SecureCookieJar]. The web UI keeps no client state, so the names are this app's own.
 */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("cy35_prefs", Context.MODE_PRIVATE)

    private val _secureScreen = MutableStateFlow(sp.getBoolean(KEY_SECURE_SCREEN, true))
    /** FLAG_SECURE: no screenshots, recordings or app-switcher previews. On by default. */
    val secureScreen: StateFlow<Boolean> = _secureScreen.asStateFlow()

    private val _serverUrl = MutableStateFlow(sp.getString(KEY_SERVER_URL, null))
    /** The receiver address (site root), or null on first run. */
    val serverUrl: StateFlow<String?> = _serverUrl.asStateFlow()

    private val _allowHttp = MutableStateFlow(sp.getBoolean(KEY_ALLOW_HTTP, true))
    val allowHttp: StateFlow<Boolean> = _allowHttp.asStateFlow()

    private val _username = MutableStateFlow(sp.getString(KEY_USERNAME, null))
    val username: StateFlow<String?> = _username.asStateFlow()

    private val _volume = MutableStateFlow(sp.getFloat(KEY_VOLUME, 0.8f))
    /** Listening level, 0..1 (audio.js keeps the same value in localStorage). */
    val volume: StateFlow<Float> = _volume.asStateFlow()

    fun setServer(url: String?, allowHttp: Boolean) {
        sp.edit().putString(KEY_SERVER_URL, url).putBoolean(KEY_ALLOW_HTTP, allowHttp).apply()
        _serverUrl.value = url
        _allowHttp.value = allowHttp
    }

    fun setUsername(name: String?) {
        sp.edit().putString(KEY_USERNAME, name).apply()
        _username.value = name
    }

    fun setSecureScreen(on: Boolean) {
        sp.edit().putBoolean(KEY_SECURE_SCREEN, on).apply()
        _secureScreen.value = on
    }

    fun setVolume(v: Float) {
        val clamped = v.coerceIn(0f, 1f)
        sp.edit().putFloat(KEY_VOLUME, clamped).apply()
        _volume.value = clamped
    }

    /** DER-encoded certificates trusted (in addition to Android's) for [host]. */
    fun trustedCerts(host: String?): List<ByteArray> {
        if (host.isNullOrBlank()) return emptyList()
        return sp.getStringSet(certKey(host), emptySet()).orEmpty().mapNotNull { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
    }

    fun setTrustedCerts(host: String, certs: List<ByteArray>) {
        val edit = sp.edit()
        if (certs.isEmpty()) edit.remove(certKey(host))
        else edit.putStringSet(certKey(host), certs.map { Base64.encodeToString(it, Base64.NO_WRAP) }.toSet())
        edit.apply()
    }

    fun certHosts(): Set<String> = sp.all.keys.filter { it.startsWith(CERT_PREFIX) }.map { it.removePrefix(CERT_PREFIX) }.toSet()

    private fun certKey(host: String) = "$CERT_PREFIX$host"

    private companion object {
        const val KEY_SERVER_URL = "server_url"
        const val KEY_ALLOW_HTTP = "allow_http"
        const val KEY_USERNAME = "username"
        const val KEY_SECURE_SCREEN = "secure_screen"
        const val KEY_VOLUME = "volume"
        const val CERT_PREFIX = "certs:"
    }
}
