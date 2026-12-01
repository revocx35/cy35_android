package io.github.revocx35.cy35.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow

/*
 * Radio and radar helpers: presets, frequency formatting and the scope geometry both radars share with the web UI
 * (`olsBearing`, the ring ladders, `dist_of`). Pure functions, so they are unit-tested rather than eyeballed.
 */

/** Band presets of the web cockpit. */
data class Band(val label: String, val start: Long, val stop: Long, val step: Long, val mode: String)

val BANDS: List<Band> = listOf(
    Band("FM", 87_500_000, 108_000_000, 100_000, "WBFM"),
    Band("AIR", 118_000_000, 137_000_000, 25_000, "AM"),
    Band("VHF", 137_000_000, 174_000_000, 12_500, "NFM"),
    Band("UHF", 400_000_000, 470_000_000, 12_500, "NFM"),
    Band("PMR", 446_000_000, 446_200_000, 6_250, "NFM"),
    Band("ISM", 433_000_000, 435_000_000, 12_500, "NFM"),
)

/** dBFS floor/ceiling of the spectrum and waterfall. */
const val FLOOR_DB = -120f
const val CEIL_DB = -20f

fun formatHz(hz: Long): String {
    val mhz = hz / 1_000_000.0
    return if (hz % 1_000_000L == 0L) "${hz / 1_000_000}" else String.format("%.3f", mhz)
}

fun formatKHz(hz: Long): String = if (abs(hz) >= 1_000_000) "${hz / 1_000_000}.${abs(hz / 100_000) % 10} MHz" else "${hz / 1000} kHz"

fun formatFreqPair(hz: Long): Pair<String, String> = formatHz(hz) to "MHz"

/** Clamps a tuned frequency into the tuner's range. */
fun clampFreq(hz: Long, min: Long, max: Long): Long = hz.coerceIn(min, max)

/**
 * Stable synthetic bearing for a BSSID/device address: the same FNV-1a hash the web UI uses, so an access point
 * sits at the same angle in both UIs (with a small split for colliders).
 */
fun bearingOf(id: String, index: Int): Double {
    var h = 2166136261u
    for (ch in id) {
        h = (h xor ch.code.toUInt()) * 16777619u
    }
    return ((h % 360u).toDouble() / 180.0) * PI + (index % 5) * 0.06
}

/** Ring ladders: metres for the Wi-Fi radar, a short ladder for BLE ranges. */
val OLS_RANGES = listOf(10, 20, 40, 60, 80, 120)
val BT_RANGES = listOf(3, 8, 20, 50)

/** Fraction of the radius a distance lands at (0 = centre, 1 = outer ring). */
fun radiusFraction(distMetres: Double?, rangeMetres: Double): Double {
    if (distMetres == null || distMetres <= 0) return 0.98
    return (distMetres / rangeMetres).coerceIn(0.02, 1.0)
}

/** Auto range: the smallest ladder step that holds every shown distance, else the largest. */
fun autoRange(distances: List<Double>, ladder: List<Int>): Int {
    val far = distances.maxOrNull() ?: 0.0
    return ladder.firstOrNull { it >= far } ?: ladder.last()
}

/** Blip hit radius in dp. */
const val HIT_RADIUS = 18f

/** RSSI → distance: the log-distance model the server's `dist_of` uses (n = 2.2, -59 dBm at 1 m). */
fun distOf(rssi: Double?): Double? {
    if (rssi == null) return null
    return 10.0.pow((-59.0 - rssi) / 22.0).coerceIn(0.3, 200.0)
}

/** The passband width actually drawn on the scope, clamped to what the mode allows. */
fun passbandWidth(bw: Long, range: List<Long>): Long = bw.coerceIn(range.first(), range.last())

/** Human label for a radar distance. */
fun distLabel(m: Double?): String = if (m == null) "—" else String.format("%.1f m", m)

/** Run labels of the attack buttons. */
fun runLabel(mode: String): String = if (mode == "auth") "R77-1 AUTH FLOOD" else "R37M DEAUTH"
