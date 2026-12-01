package io.github.revocx35.cy35.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * The CY35 API contract, field for field from `app.py` (`state_msg`, `wifiscan.state`, `btscan.state`,
 * `deauth.status`, `btpair.status`, `blespam.status`, `btplay.status`). The server is the owner's own Pi;
 * everything here is read from it and nothing is invented client-side.
 */

/** Lenient on purpose: the server may grow fields, and old builds must keep working. */
val ApiJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
    coerceInputValues = true
}

/* ------------------------------------------------------------------ radio */

/** `state_msg()` on the WebSocket and `GET /api/rad`. */
@Serializable
data class RadState(
    val t: String = "state",
    val rtl: Boolean = false,
    val running: Boolean = false,
    val freq: Long = 98_000_000,
    val mode: String = "WBFM",
    val gain: Double = 26.0,
    val agc: Boolean = false,
    val squelch: Double = -60.0,
    val bw: Long = 15_000,
    val bw_range: List<Long> = listOf(6_000, 20_000),
    val rate: Long = 2_400_000,
    val span: Long = 2_400_000,
    val min: Long = 24_000_000,
    val max: Long = 1_766_000_000,
    val modes: List<String> = listOf("WBFM", "NFM", "AM"),
)

/** `{t:"spec"}` — 512 dBFS bins left→right across [span] centred on [center]. */
@Serializable
data class SpecFrame(
    val data: List<Int> = emptyList(),
    val center: Long = 0,
    val span: Long = 2_400_000,
    val bin_hz: Long = 4_687,
    val sig: Double = -140.0,
    val tuned: Long = 0,
    val tuned_offset: Long = 0,
)

/** The LO offset of the tuned channel per mode (`sdr.MODES`), used before the first state arrives. */
fun loOffset(mode: String): Long = when (mode) {
    "WBFM" -> 250_000L
    else -> 25_000L
}

/* ------------------------------------------------------------------- auth */

@Serializable
data class Credentials(val username: String, val password: String)

@Serializable
data class MeResponse(val ok: Boolean = false, val user: String = "")

@Serializable
data class ApiErrorBody(val err: String = "")

@Serializable
data class Ok(val ok: Boolean = true, val note: String = "", val warn: String = "")

@Serializable
data class SettingsInfo(val ap_ssid: String = "", val user: String = "")

@Serializable
data class WifiRequest(val kind: String = "wifi", val ssid: String, val password: String)

@Serializable
data class AccountRequest(
    val kind: String = "account",
    val current_password: String,
    val new_username: String = "",
    val new_password: String = "",
)

/* -------------------------------------------------------------- OLS-35 Wi-Fi */

@Serializable
data class Contact(
    val bssid: String = "",
    val ssid: String = "",
    val rssi: Double = -100.0,
    val freq: Long = 0,
    val band: String = "",
    val chan: Int = 0,
    val sec: String = "",
    /** 802.11w: "required" / "capable" / "" — see `wifiscan._pmf`. */
    val pmf: String = "",
    val dist: Double = 0.0,
    val own: Boolean = false,
    val windows: Int = 1,
)

@Serializable
data class ContactState(
    val iface: String = "",
    val ok: Boolean = false,
    val err: String = "",
    val paused: Boolean = false,
    val age: Double? = null,
    val sweeps: Int = 0,
    val contacts: List<Contact> = emptyList(),
)

@Serializable
data class PauseRequest(val paused: Boolean)

@Serializable
data class RunRequest(val bssids: List<String> = emptyList(), val mode: String = "deauth", val stop: Boolean = false)

@Serializable
data class RunTarget(val bssid: String = "", val ssid: String = "", val chan: Int = 0, val band: String = "")

@Serializable
data class RunLogEntry(val t: Double = 0.0, val level: String = "", val msg: String = "")

/** `deauth.status()` — one R37M deauth or R77-1 auth-flood run. */
@Serializable
data class DeauthState(
    val state: String = "idle",
    val targets: List<RunTarget> = emptyList(),
    val log: List<RunLogEntry> = emptyList(),
    val err: String = "",
    val mode: String = "deauth",
    val sent: Int = 0,
    val replies: Int = 0,
    val drops: Int = 0,
    val clients: Int = 0,
    val rounds: Int = 0,
    val age: Double? = null,
) {
    val running: Boolean get() = state == "running"
}

/* ---------------------------------------------------------- KHİBİNY-M Bluetooth */

@Serializable
data class BtDevice(
    val addr: String = "",
    val name: String = "",
    val rssi: Int? = null,
    val txpower: Int? = null,
    val fp: Boolean = false,
    val model: String = "",
    val le: Boolean = false,
    val kind: String = "BT",
    val dist: Double? = null,
    val windows: Int = 1,
    val own: Boolean = false,
)

@Serializable
data class BtState(
    val iface: String = "",
    val ok: Boolean = false,
    val err: String = "",
    val paused: Boolean = false,
    val age: Double? = null,
    val sweeps: Int = 0,
    val own: String = "",
    val window: Int = 8,
    val devices: List<BtDevice> = emptyList(),
)

@Serializable
data class AddrRequest(val addr: String = "", val stop: Boolean = false)

@Serializable
data class AttackState(
    val state: String = "idle",
    val addr: String = "",
    val running: Boolean = false,
    val log: List<RunLogEntry> = emptyList(),
) 

@Serializable
data class PayloadItem(val id: String = "", val name: String = "")

/** One device list of a collection (a payload family). */
@Serializable
data class PayloadList(
    val id: String = "",
    val name: String = "",
    val payloads: Int = 0,
    val items: List<PayloadItem> = emptyList(),
)

@Serializable
data class Collection(
    val id: String = "",
    val name: String = "",
    val target: String = "",
    val distance: String = "",
    /** How many payload shapes the list carries. */
    val payloads: Int = 0,
    /** The shapes themselves, each individually selectable. */
    val items: List<PayloadItem> = emptyList(),
    /** The device lists those shapes are grouped into. */
    val lists: List<PayloadList> = emptyList(),
)

@Serializable
data class SpamState(
    val state: String = "idle",
    val collection: String = "",
    /** The lists this run advertises (one or more). */
    val selected: List<String> = emptyList(),
    /** Adverts per list id, for the per-row counters. */
    val counts: Map<String, Int> = emptyMap(),
    /** Adverts per payload id, for the drill-down counters. */
    val payload_counts: Map<String, Int> = emptyMap(),
    val adverts: Int = 0,
    val err: String = "",
    val log: List<RunLogEntry> = emptyList(),
    val age: Double? = null,
    val collections: List<Collection> = emptyList(),
) {
    val running: Boolean get() = state == "running"
}

@Serializable
data class SpamRequest(
    val collections: List<String> = emptyList(),
    /** Narrows the run to these payload ids; empty means every payload of the list. */
    val payloads: List<String> = emptyList(),
    /** First list, so a box that predates `collections` still starts one. */
    val collection: String = "",
    val stop: Boolean = false,
)

@Serializable
data class MediaItem(val name: String = "", val size: Long = 0, val secs: Double = 0.0)

@Serializable
data class PlayerState(
    val state: String = "idle",
    val addr: String = "",
    val name: String = "",
    val err: String = "",
    val pos: Double = 0.0,
    val duration: Double = 0.0,
    val volume: Double = 0.0,
    val ready: Boolean = false,
)

@Serializable
data class MediaState(
    val media: List<MediaItem> = emptyList(),
    val player: PlayerState = PlayerState(),
    val ready: Boolean = false,
)

@Serializable
data class PlayRequest(val name: String = "", val stop: Boolean = false)
