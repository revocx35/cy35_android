package io.github.revocx35.cy35.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

/** The radio/radar maths the cockpit and the two scopes are built on. */
class RadioTest {

    @Test
    fun parseServerUrlDefaultsToPlainHttp() {
        val url = parseServerUrl("172.35.0.1")
        assertEquals("http", url?.scheme)
        assertEquals("172.35.0.1", url?.host)
        assertEquals("/", url?.encodedPath)
    }

    @Test
    fun parseServerUrlKeepsExplicitSchemeAndDropsPath() {
        val url = parseServerUrl("https://radio.lan:8443/static/index.html?v=3")
        assertEquals("https", url?.scheme)
        assertEquals(8443, url?.port)
        assertEquals("/", url?.encodedPath)
    }

    @Test
    fun parseServerUrlRejectsJunk() {
        assertNull(parseServerUrl(""))
        assertNull(parseServerUrl("two words"))
        assertNull(parseServerUrl("http://user:pw@host/"))
    }

    @Test
    fun localHostsAreRecognised() {
        assertTrue(isLocalHost("192.168.68.220"))
        assertTrue(isLocalHost("172.35.0.1"))
        assertTrue(isLocalHost("cy35.local"))
        assertFalse(isLocalHost("radio.example.com"))
        assertFalse(isLocalHost("8.8.8.8"))
    }

    @Test
    fun frequencyFormatting() {
        assertEquals("98", formatHz(98_000_000))
        assertEquals("98.500", formatHz(98_500_000))
        assertEquals("100", formatHz(100_000_000))
        assertEquals("250 kHz", formatKHz(250_000))
        assertEquals(25_000L, loOffset("AM"))
        assertEquals(250_000L, loOffset("WBFM"))
    }

    @Test
    fun bearingIsStableAndInsideTheCircle() {
        val a = bearingOf("aa:bb:cc:dd:ee:ff", 0)
        val b = bearingOf("aa:bb:cc:dd:ee:ff", 0)
        assertEquals(a, b, 0.0)
        assertTrue(a >= 0.0 && a < 2 * PI + 1)
        assertTrue(bearingOf("aa:bb:cc:dd:ee:ff", 4) > a)
    }

    @Test
    fun radiusFractionClamps() {
        assertEquals(0.5, radiusFraction(20.0, 40.0), 1e-6)
        assertEquals(0.02, radiusFraction(0.1, 40.0), 1e-6)
        assertEquals(1.0, radiusFraction(500.0, 40.0), 1e-6)
        assertEquals(0.98, radiusFraction(null, 40.0), 1e-6)
    }

    @Test
    fun autoRangePicksTheNextLadderStep() {
        assertEquals(20, autoRange(listOf(3.0, 12.0), OLS_RANGES))
        assertEquals(120, autoRange(listOf(300.0), OLS_RANGES))
        assertEquals(3, autoRange(emptyList<Double>(), BT_RANGES))
    }

    @Test
    fun distanceFallsOffWithSignal() {
        val near = distOf(-50.0)!!
        val far = distOf(-85.0)!!
        assertTrue(near < far)
        assertNull(distOf(null))
    }

    @Test
    fun passbandWidthIsClampedPerMode() {
        assertEquals(6_000L, passbandWidth(1_000, listOf(6_000, 20_000)))
        assertEquals(20_000L, passbandWidth(99_000, listOf(6_000, 20_000)))
        assertEquals(15_000L, passbandWidth(15_000, listOf(6_000, 20_000)))
    }

    @Test
    fun runLabelNamesTheMode() {
        assertEquals("R37M DEAUTH", runLabel("deauth"))
        assertEquals("R77-1 AUTH FLOOD", runLabel("auth"))
    }
}
