package io.github.revocx35.cy35.core

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

/** The API contract as `app.py` implements it: bodies, the Origin CSRF guard, the error text. */
class ApiClientTest {
    private lateinit var server: MockWebServer
    private lateinit var api: ApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = ApiClient(OkHttpClient(), parseServerUrl(server.url("/").toString())!!)
    }

    @After
    fun tearDown() = server.close()

    private fun json(body: String, code: Int = 200) =
        MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build()

    @Test
    fun probeReadsUserAndIgnoresUnknownFields() = runBlocking {
        server.enqueue(json("""{"ok":true,"user":"Revocx","extra":1}"""))
        val me = api.probe()
        assertEquals("Revocx", me.user)
        assertEquals("/api/me", server.takeRequest().target)
    }

    @Test
    fun probeRejectsAForeignServer() = runBlocking {
        server.enqueue(json("""{"hello":"world"}"""))
        try {
            api.probe()
            fail("expected NOT_CY35")
        } catch (e: ApiException) {
            assertEquals(ApiException.NOT_CY35, e.code)
        }
    }

    @Test
    fun loginPostsJsonWithOrigin() = runBlocking {
        server.enqueue(json("""{"ok":true,"user":"Revocx"}"""))
        api.login("Revocx", "secret")
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/api/login", req.target)
        assertTrue(req.headers["Origin"]!!.startsWith("http://"))
        assertEquals("Revocx", Json.parseToJsonElement(req.body!!.utf8()).jsonObject["username"]!!.jsonPrimitive.content)
    }

    @Test
    fun wrongPasswordSurfacesTheServersText() = runBlocking {
        server.enqueue(json("""{"err":"Wrong username or password."}""", 401))
        try {
            api.login("Revocx", "nope")
            fail("expected 401")
        } catch (e: ApiException) {
            assertEquals(401, e.status)
            assertEquals("Wrong username or password.", e.userMessage)
        }
    }

    @Test
    fun a401OnAProtectedRouteCallsTheUnauthorizedHook() = runBlocking {
        var fired = false
        api.onUnauthorized = { fired = true }
        server.enqueue(json("""{"err":"not authed"}""", 401))
        runCatching { api.ols() }
        assertTrue(fired)
    }

    @Test
    fun olsParsesContacts() = runBlocking {
        server.enqueue(
            json(
                """{"iface":"wlan1","ok":true,"err":"","paused":false,"age":1.2,"sweeps":4,
                "contacts":[{"bssid":"aa:bb:cc:dd:ee:ff","ssid":"Misafir","rssi":-61.0,"freq":2437000,"band":"2.4G",
                "chan":6,"sec":"WPA2","pmf":"required","dist":2.4,"own":false,"windows":3}]}""",
            ),
        )
        val st = api.ols()
        assertEquals(1, st.contacts.size)
        assertEquals("Misafir", st.contacts[0].ssid)
        assertEquals(6, st.contacts[0].chan)
        assertEquals("required", st.contacts[0].pmf)
        assertEquals(4, st.sweeps)
    }

    @Test
    fun attackPostsTheSelectedBssidsAndMode() = runBlocking {
        server.enqueue(json("""{"state":"running","mode":"deauth","rounds":1,"sent":12}"""))
        api.attack(listOf("aa:bb:cc:dd:ee:ff", "11:22:33:44:55:66"), "deauth")
        val body = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
        assertEquals("deauth", body["mode"]!!.jsonPrimitive.content)
        assertEquals(2, body["bssids"]!!.jsonArray.size)
    }

    @Test
    fun stopAttackSendsTheStopFlag() = runBlocking {
        server.enqueue(json("""{"state":"done"}"""))
        api.stopAttack()
        val body = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
        assertTrue(body["stop"]!!.jsonPrimitive.content.toBoolean())
    }

    @Test
    fun btStateKeepsDevicesWithoutRssi() = runBlocking {
        server.enqueue(
            json("""{"iface":"hci0","ok":true,"err":"","paused":false,"sweeps":2,"own":"2c:cf:67:4d:68:a2","window":8,
            "devices":[{"addr":"40:11:22:33:44:55","name":"","rssi":null,"fp":true,"le":true,"kind":"LE","dist":null}]}"""),
        )
        val st = api.bt()
        assertEquals(1, st.devices.size)
        assertNull(st.devices[0].rssi)
        assertTrue(st.devices[0].fp)
    }

    @Test
    fun spamCatalogueAndStart() = runBlocking {
        server.enqueue(json("""{"state":"idle","collections":[{"id":"fast_pair","name":"Fast Pair","target":"Android","distance":"close","payloads":2,
        "items":[{"id":"fast_pair","name":"New Fast Pair device"}]}]}"""))
        val st = api.spam()
        assertEquals("fast_pair", st.collections[0].id)
        assertEquals("New Fast Pair device", st.collections[0].items[0].name)
        server.takeRequest()
        server.enqueue(json("""{"state":"running","adverts":0,"selected":["fast_pair"],"counts":{"fast_pair":3}}"""))
        val run = api.startSpam(listOf("fast_pair"), listOf("fast_pair"))
        assertEquals(3, run.counts["fast_pair"])
        val body = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
        assertEquals("fast_pair", body["collections"]!!.jsonArray[0].jsonPrimitive.content)
        assertEquals("fast_pair", body["payloads"]!!.jsonArray[0].jsonPrimitive.content)
        assertEquals(listOf("fast_pair"), run.selected)
    }

    @Test
    fun mediaAndPlayerParse() = runBlocking {
        server.enqueue(
            json("""{"media":[{"name":"clip.mp3","size":2048,"secs":3.4}],"player":{"state":"idle","addr":"","name":"","err":"","pos":0.0,"duration":0.0,"volume":0.0,"ready":true},"ready":true}"""),
        )
        val st = api.media()
        assertEquals("clip.mp3", st.media[0].name)
        assertTrue(st.player.ready)
    }

    @Test
    fun streamUrlUsesTheWebSocketScheme() {
        val http = parseServerUrl(server.url("/").toString())!!
        assertEquals(http.toString().replaceFirst("http://", "ws://").trimEnd('/') + "/ws", StreamClient(OkHttpClient(), http).wsUrl)
    }

    @Test
    fun settingsAcceptAndReportTheServersWarning() = runBlocking {
        server.enqueue(json("""{"ok":true,"note":"Radio adapter restarted","warn":"Devices will reconnect"}"""))
        val ok = api.setWifi("CY35", "cyxon35x")
        assertTrue(ok.ok)
        assertFalse(ok.warn.isBlank())
        val body = Json.parseToJsonElement(server.takeRequest().body!!.utf8()).jsonObject
        assertEquals("wifi", body["kind"]!!.jsonPrimitive.content)
    }
}
