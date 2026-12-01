package io.github.revocx35.cy35.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.revocx35.cy35.core.Contact
import io.github.revocx35.cy35.core.ContactState
import io.github.revocx35.cy35.core.DeauthState
import io.github.revocx35.cy35.core.HIT_RADIUS
import io.github.revocx35.cy35.core.OLS_RANGES
import io.github.revocx35.cy35.core.autoRange
import io.github.revocx35.cy35.core.bearingOf
import io.github.revocx35.cy35.core.distLabel
import io.github.revocx35.cy35.core.radiusFraction
import io.github.revocx35.cy35.core.runLabel
import io.github.revocx35.cy35.core.userMessage
import io.github.revocx35.cy35.data.AppController
import io.github.revocx35.cy35.ui.components.ArmedButton
import io.github.revocx35.cy35.ui.components.Blip
import io.github.revocx35.cy35.ui.components.Dot
import io.github.revocx35.cy35.ui.components.GButton
import io.github.revocx35.cy35.ui.components.GlassField
import io.github.revocx35.cy35.ui.components.GlassPanel
import io.github.revocx35.cy35.ui.components.Micro
import io.github.revocx35.cy35.ui.components.RadarScope
import io.github.revocx35.cy35.ui.components.Tone
import io.github.revocx35.cy35.ui.theme.Cy35
import io.github.revocx35.cy35.ui.theme.Cy35Type
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.hypot

/**
 * OLS-35, the Wi-Fi radar: the adapter sweeps passively, the app polls its cache (1.5 s like the web client) and
 * marks networks either by tapping a row or its blip. Selection is a *set* — one R37M run deauthenticates all of
 * them — and R77-1 floods the join path instead.
 */
@Composable
fun OlsScreen(controller: AppController, modifier: Modifier = Modifier) {
    val c = Cy35.colors
    var state by remember { mutableStateOf(ContactState()) }
    var error by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var manualRange by remember { mutableStateOf(0) }
    val atk by controller.deauth.collectAsState()
    var blipHits by remember { mutableStateOf<List<Pair<String, Offset>>>(emptyList()) }
    val shown = state.contacts.filter { filter.isBlank() || it.ssid.contains(filter, true) }
    val range = if (manualRange > 0) manualRange else autoRange(shown.map { it.dist }, OLS_RANGES)
    val running = atk.running

    suspend fun poll() {
        try {
            state = controller.ols()
            error = null
        } catch (e: Exception) {
            error = e.userMessage()
        }
        runCatching { controller.deauth() }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            poll()
            delay(1500)
        }
    }

    fun toggle(bssid: String) {
        selected = if (bssid in selected) selected - bssid else selected + bssid
    }

    Column(modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("OLS-35", style = Cy35Type.title)
                Dot(state.ok)
                Text(
                    "AERIAL ${state.iface.uppercase().ifBlank { "WLAN1" }}: " + when {
                        running -> "${runLabel(atk.mode)} ${atk.rounds}/3"
                        state.err.isNotBlank() -> state.err.uppercase()
                        state.paused -> "PAUSED"
                        (state.age ?: 0.0) > 12 -> "STALE"
                        state.contacts.isEmpty() && state.sweeps == 0 -> "SWEEPING"
                        else -> "LIVE"
                    },
                    style = Cy35Type.micro,
                    color = c.text2,
                )
                Spacer(Modifier.weight(1f))
                Text("${state.contacts.size}", style = Cy35Type.title, color = c.red)
            }
            if (state.sweeps > 0) Micro("${state.sweeps} SWEEPS")
        }

        RadarScope(
            blips = shown.mapIndexed { i, ct ->
                Blip(
                    id = ct.bssid,
                    bearing = bearingOf(ct.bssid, i),
                    fraction = radiusFraction(ct.dist, range.toDouble()).toFloat(),
                    selected = ct.bssid in selected,
                    own = ct.own,
                )
            },
            range = range,
            ladder = OLS_RANGES,
            accent = c.red,
            modifier = Modifier.fillMaxWidth().height(250.dp),
            beams = if (running) atk.targets.mapIndexed { i, t ->
                bearingOf(t.bssid, state.contacts.indexOfFirst { it.bssid == t.bssid }.coerceAtLeast(i))
            } else emptyList(),
            onTap = { o, size ->
                // the blip positions of this frame, so the tap is tested against what is on screen
                val cx = size.width / 2
                val cy = size.height / 2
                val r = minOf(size.width, size.height) / 2 - 10f
                blipHits = shown.mapIndexed { i, ct ->
                    val b = bearingOf(ct.bssid, i)
                    val f = radiusFraction(ct.dist, range.toDouble())
                    ct.bssid to Offset(cx + (kotlin.math.cos(b) * r * f).toFloat(), cy + (kotlin.math.sin(b) * r * f).toFloat())
                }
                val hit = blipHits.minByOrNull { (_, p) -> hypot(p.x - o.x, p.y - o.y) }
                if (hit != null && hypot(hit.second.x - o.x, hit.second.y - o.y) <= HIT_RADIUS * 2.2f) toggle(hit.first)
            },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            GButton(
                if (state.paused) "RESUME" else "PAUSE",
                { controller.launchCatching { state = controller.olsPause(!state.paused) } },
                tone = if (state.paused) Tone.Primary else Tone.Quiet,
                enabled = !running,
            )
            GButton("RANGE ${if (manualRange == 0) "AUTO" else "$range m"}", {
                manualRange = if (manualRange == 0) OLS_RANGES[3] else 0
            }, tone = Tone.Quiet)
            GButton("CLEAR", { selected = emptySet() }, tone = Tone.Quiet, enabled = selected.isNotEmpty())
        }

        GlassField("FILTER SSID", filter, { filter = it }, hint = "search")

        if (selected.isNotEmpty()) {
            GlassPanel(Modifier.fillMaxWidth()) {
                Micro("${selected.size} NETWORK(S) SELECTED")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("R37M DEAUTH", { controller.launchCatching { controller.attack(selected.toList(), "deauth") } }, tone = Tone.Primary, enabled = !running)
                    GButton("R77-1 AUTH", { controller.launchCatching { controller.attack(selected.toList(), "auth") } }, tone = Tone.Danger, enabled = !running)
                    if (running) GButton("ABORT", { controller.launchCatching { controller.stopAttack() } }, tone = Tone.Danger)
                }
                val pmfRequired = selected.any { id -> state.contacts.firstOrNull { it.bssid == id }?.pmf == "required" }
                Text(
                    if (pmfRequired) {
                        "A selected network requires PMF: 802.11w clients ignore an unprotected deauth, so R37M may not visibly kick them — R77-1 still jams the join path."
                    } else {
                        "A deauth kicks the APs' clients off; auth floods the join path (WPA3 does not stop it)."
                    },
                    style = Cy35Type.tiny,
                    color = if (pmfRequired) c.warn else c.muted,
                )
            }
        }

        if (atk.state != "idle") {
            RunStrip(atk)
        }

        error?.let { Text(it, style = Cy35Type.tiny, color = c.red) }

        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shown, key = { it.bssid }) { ct -> WifiRow(ct, ct.bssid in selected) { toggle(ct.bssid) } }
            if (shown.isEmpty()) item { Box(Modifier.fillMaxWidth(), Alignment.Center) { Micro(if (filter.isBlank()) "NO NETWORKS YET — THE FIRST SWEEP TAKES ~25 s" else "NOTHING MATCHES") } }
        }
    }
}

/** One network row, mirroring `.ols-row`: two red bracket lines while selected. */
@Composable
private fun WifiRow(ct: Contact, selected: Boolean, onToggle: () -> Unit) {
    val c = Cy35.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .background(if (selected) c.glass else c.panel2)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                ct.ssid.ifBlank { "(hidden)" },
                style = Cy35Type.small,
                color = if (selected) androidx.compose.ui.graphics.Color.White else c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (ct.own) Micro(" THIS UNIT", color = c.red)
            Text(distLabel(ct.dist), style = Cy35Type.tiny, color = c.text2)
            Spacer(Modifier.width(8.dp))
            Text("${ct.rssi.toInt()} dBm", style = Cy35Type.tiny, color = c.text2)
        }
        Micro(
            "${ct.band} · CH ${ct.chan} · ${ct.sec.ifBlank { "—" }}" +
                if (ct.pmf.isNotBlank()) " · " + if (ct.pmf == "required") "PMF REQUIRED" else "PMF" else "",
            color = if (ct.pmf == "required") c.warn else c.muted,
        )
        if (selected) {
            Row(Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(1f).height(2.dp).background(c.red))
                Box(Modifier.weight(1f).height(2.dp).background(c.red))
            }
        }
    }
}

/** A running/failed run: mode, rounds, frames sent and the AP's answers (the only honest proof for auth floods). */
@Composable
internal fun RunStrip(atk: DeauthState) {
    val c = Cy35.colors
    GlassPanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Micro(runLabel(atk.mode), color = c.red)
            Spacer(Modifier.weight(1f))
            Micro("ROUND ${atk.rounds}/3 · SENT ${atk.sent} · REPLIES ${atk.replies} · DROPS ${atk.drops}")
        }
        for (e in atk.log.takeLast(4)) {
            Text(e.msg, style = Cy35Type.tiny, color = if (e.level == "err") c.red else c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (atk.err.isNotBlank()) Text(atk.err, style = Cy35Type.tiny, color = c.red)
    }
}
