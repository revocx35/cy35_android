package io.github.revocx35.cy35.data

import android.content.Context
import android.os.Build
import io.github.revocx35.cy35.BuildConfig
import io.github.revocx35.cy35.core.ApiClient
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * App-wide singletons (created once in [io.github.revocx35.cy35.Cy35App]): settings, TLS trust, the encrypted
 * session cookie jar, the HTTP client, the receiver stream/audio and the controller.
 *
 * One receiver per phone, so one cookie jar and one stream — changing the receiver clears both.
 */
class AppGraph(val context: Context) {
    val prefs = Prefs(context)
    val trust = ServerTrust(prefs)

    val errors = CoroutineExceptionHandler { _, e -> android.util.Log.w("cy35", "background failure", e) }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + errors)

    private val userAgent = "cy35-android/${BuildConfig.VERSION_NAME} (Android ${Build.VERSION.RELEASE}; ${Build.MANUFACTURER} ${Build.MODEL})"

    val cookies = SecureCookieJar(context)

    /** Everything that talks to the receiver: scoped TLS trust, the encrypted cookie jar, a browser-like UA. */
    val http: OkHttpClient = OkHttpClient.Builder()
        .sslSocketFactory(trust.socketFactory, trust)
        .cookieJar(cookies)
        .addNetworkInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent).build()) }
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    fun api(baseUrl: HttpUrl): ApiClient = ApiClient(http, baseUrl)

    /** Forgets everything secret that belonged to the previous receiver. Trusted certificates stay per host. */
    fun forgetServer() {
        cookies.clear()
        trust.serverHost = null
    }

    val audio = io.github.revocx35.cy35.audio.AudioOut(prefs.volume.value)
    val controller = AppController(this)

    fun noteVolume(v: Float) {
        prefs.setVolume(v)
        audio.setLevel(v)
    }

    /** Signs out for good: drops the session cookie and the controller's state. */
    fun signOut() {
        scope.launch(Dispatchers.IO) {
            runCatching { controller.apiOrNull?.logout() }
            cookies.clear()
            controller.afterSignOut()
        }
    }
}
