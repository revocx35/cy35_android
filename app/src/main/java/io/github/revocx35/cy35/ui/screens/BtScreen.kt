package io.github.revocx35.cy35.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.revocx35.cy35.core.AttackState
import io.github.revocx35.cy35.core.BT_RANGES
import io.github.revocx35.cy35.core.BtDevice
import io.github.revocx35.cy35.core.BtState
import io.github.revocx35.cy35.core.Collection
import io.github.revocx35.cy35.core.HIT_RADIUS
import io.github.revocx35.cy35.core.MediaItem
import io.github.revocx35.cy35.core.PlayerState
import io.github.revocx35.cy35.core.SpamState
import io.github.revocx35.cy35.core.autoRange
import io.github.revocx35.cy35.core.bearingOf
import io.github.revocx35.cy35.core.distLabel
import io.github.revocx35.cy35.core.radiusFraction
import io.github.revocx35.cy35.core.userMessage
import io.github.revocx35.cy35.data.AppController
import io.github.revocx35.cy35.ui.components.Blip
import io.github.revocx35.cy35.ui.components.Dot
import io.github.revocx35.cy35.ui.components.GButton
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
 * KHİBİNY-M, the Bluetooth radar on the Pi's own adapter: passive BLE/classic discovery rendered on the same polar
 * scope as OLS-35, in the same red. The three runs are SAP-158 (advertisement spam), R74M (Fast Pair takeover) and
 * playback on the target through the box's BlueALSA sink.
 */
@Composable
fun BtScreen(controller: AppController, modifier: Modifier = Modifier) {
    val c = Cy35.colors
    var state by remember { mutableStateOf(BtState()) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedAddr by remember { mutableStateOf<String?>(null) }
    var manualRange by remember { mutableStateOf(0) }
    var showSpam by remember { mutableStateOf(false) }
    var showMedia by remember { mutableStateOf(false) }
    var blipHits by remember { mutableStateOf<List<Pair<String, Offset>>>(emptyList()) }
    val atk by controller.attack.collectAsState()
    val selected = state.devices.firstOrNull { it.addr == selectedAddr }
    val range = if (manualRange > 0) manualRange else autoRange(state.devices.mapNotNull { it.dist }, BT_RANGES)

    suspend fun poll() {
        try {
            state = controller.bt()
            error = null
        } catch (e: Exception) {
            error = e.userMessage()
        }
        runCatching { controller.btAttackState() }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            poll()
            delay(2000)
        }
    }

    Column(modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("KHİBİNY-M", style = Cy35Type.title)
                Dot(state.ok)
                Text(
                    "HCI0: " + when {
                        atk.running -> "R74M ATTACK"
                        state.err.isNotBlank() -> state.err.uppercase()
                        state.paused -> "PAUSED"
                        (state.age ?: 0.0) > 20 -> "STALE"
                        else -> "LIVE"
                    },
                    style = Cy35Type.micro,
                    color = c.text2,
                )
                Spacer(Modifier.weight(1f))
                Text("${state.devices.size}", style = Cy35Type.title, color = c.red)
            }
            Micro("PASSIVE — NOTHING IS PAIRED · WINDOW ${state.window} s")
        }

        RadarScope(
            blips = state.devices.mapIndexed { i, d ->
                Blip(
                    id = d.addr,
                    bearing = bearingOf(d.addr, i),
                    fraction = radiusFraction(d.dist, range.toDouble()).toFloat(),
                    selected = d.addr == selectedAddr,
                    own = d.own,
                    faint = d.rssi == null,
                )
            },
            range = range,
            ladder = BT_RANGES,
            accent = c.red,
            modifier = Modifier.fillMaxWidth().height(240.dp),
            onTap = { o, size ->
                val cx = size.width / 2
                val cy = size.height / 2
                val r = minOf(size.width, size.height) / 2 - 10f
                blipHits = state.devices.mapIndexed { i, d ->
                    val b = bearingOf(d.addr, i)
                    val f = radiusFraction(d.dist, range.toDouble())
                    d.addr to Offset(cx + (kotlin.math.cos(b) * r * f).toFloat(), cy + (kotlin.math.sin(b) * r * f).toFloat())
                }
                val hit = blipHits.minByOrNull { (_, p) -> hypot(p.x - o.x, p.y - o.y) }
                if (hit != null && hypot(hit.second.x - o.x, hit.second.y - o.y) <= HIT_RADIUS * 2.2f) {
                    selectedAddr = if (selectedAddr == hit.first) null else hit.first
                }
            },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GButton(
                if (state.paused) "RESUME" else "PAUSE",
                { controller.launchCatching { state = controller.btPause(!state.paused) } },
                tone = if (state.paused) Tone.Primary else Tone.Quiet,
                enabled = !atk.running,
            )
            GButton("RANGE ${if (manualRange == 0) "AUTO" else "$range m"}", {
                manualRange = if (manualRange == 0) BT_RANGES[2] else 0
            }, tone = Tone.Quiet)
            GButton("SAP-158", { showSpam = true }, tone = Tone.Danger)
        }

        if (selected != null) {
            DeviceSheet(
                device = selected,
                attack = atk,
                onAttack = { controller.launchCatching { controller.btAttack(selected.addr) } },
                onStop = { controller.launchCatching { controller.btStopAttack() } },
                onMedia = { showMedia = true },
                onClose = { selectedAddr = null },
            )
        }

        error?.let { Text(it, style = Cy35Type.tiny, color = c.red) }

        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(state.devices, key = { it.addr }) { d ->
                BtRow(d, d.addr == selectedAddr) { selectedAddr = if (selectedAddr == d.addr) null else d.addr }
            }
            if (state.devices.isEmpty()) item {
                Box(Modifier.fillMaxWidth(), Alignment.Center) { Micro("NOTHING AROUND — A FRESHLY RESTARTED BOX NEEDS TWO WINDOWS") }
            }
        }
    }

    if (showSpam) SpamDialog(controller) { showSpam = false }
    val target = selected
    if (showMedia && target != null) MediaDialog(controller, target.addr) { showMedia = false }
}

@Composable
private fun BtRow(d: BtDevice, selected: Boolean, onToggle: () -> Unit) {
    val c = Cy35.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .background(if (selected) c.glass else c.panel2)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                d.name.ifBlank { d.addr },
                style = Cy35Type.small,
                color = if (selected) androidx.compose.ui.graphics.Color.White else c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (d.fp) Micro(" FAST PAIR ", color = c.red)
            Text(d.kind, style = Cy35Type.tiny, color = c.muted)
            Spacer(Modifier.width(8.dp))
            Text(if (d.rssi == null) "—" else "${d.rssi} dBm", style = Cy35Type.tiny, color = c.text2)
            Spacer(Modifier.width(8.dp))
            Text(distLabel(d.dist), style = Cy35Type.tiny, color = c.text2)
        }
        if (selected) {
            Row(Modifier.fillMaxWidth().padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(1f).height(2.dp).background(c.red))
                Box(Modifier.weight(1f).height(2.dp).background(c.red))
            }
        }
    }
}

/** The detail sheet: R74M (only for Fast Pair advertisers) plus the media button. */
@Composable
private fun DeviceSheet(
    device: BtDevice,
    attack: AttackState,
    onAttack: () -> Unit,
    onStop: () -> Unit,
    onMedia: () -> Unit,
    onClose: () -> Unit,
) {
    val c = Cy35.colors
    GlassPanel(Modifier.fillMaxWidth(), filled = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(device.name.ifBlank { "(no name)" }, style = Cy35Type.small, color = c.text)
                Micro("${device.addr} · ${device.kind}" + if (device.model.isNotBlank()) " · MODEL ${device.model}" else "")
            }
            GButton("CLOSE", onClose, tone = Tone.Quiet)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GButton(
                "R74M WHISPERPAIR",
                onAttack,
                tone = Tone.Primary,
                enabled = device.fp && !attack.running,
            )
            if (attack.running) GButton("ABORT", onStop, tone = Tone.Danger)
            GButton("PLAY SOUND", onMedia, tone = Tone.Quiet)
        }
        if (!device.fp) Micro("R74M NEEDS A FAST PAIR ADVERTISER (FE2C SERVICE DATA)", color = c.muted)
        for (e in attack.log.takeLast(3)) {
            Text(e.msg, style = Cy35Type.tiny, color = if (e.level == "err") c.red else c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("An attack takes the device off the owner's phone — that is the point.", style = Cy35Type.tiny, color = c.muted)
    }
}

/**
 * SAP-158, the BLE Spam app's shape: a collection list, then one screen per collection with its device lists
 * (each with an ALL/NONE toggle) and a checkbox per payload, with START/STOP at the bottom.
 *
 * START/STOP follows the *run*, not the selection: a stopped run with a remembered selection must still offer
 * START.
 */
@Composable
private fun SpamDialog(controller: AppController, onClose: () -> Unit) {
    val c = Cy35.colors
    var state by remember { mutableStateOf(SpamState()) }
    var collections by remember { mutableStateOf<List<Collection>>(emptyList()) }
    var openId by remember { mutableStateOf<String?>(null) }
    val picked = remember { mutableStateListOf<String>() }
    val running = state.running
    val col = collections.firstOrNull { it.id == openId }

    LaunchedEffect(Unit) {
        while (isActive) {
            runCatching { controller.spam() }.onSuccess {
                state = it
                if (it.collections.isNotEmpty()) collections = it.collections
            }
            delay(1000)
        }
    }

    fun start(collection: String?) {
        val id = collection ?: return
        controller.launchCatching { state = controller.startSpam(listOf(id), picked.toList()) }
    }

    Dialog(onDismissRequest = onClose) {
        GlassPanel(Modifier.fillMaxWidth(), filled = true, corner = 20.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (col != null) {
                    GButton("‹", { openId = null; picked.clear() }, tone = Tone.Quiet)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    if (col != null) col.name.uppercase() else "SAP-158",
                    style = Cy35Type.title,
                    modifier = Modifier.weight(1f),
                )
                GButton("CLOSE", onClose, tone = Tone.Quiet)
            }
            Micro(
                if (col != null) "${col.payloads} payloads in ${col.lists.size} lists · ${col.target} · ${col.distance}"
                else "BLE AD SPAM · ${state.state.uppercase()} · ${state.adverts} adverts",
            )

            Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (col == null) {
                    for (item in collections) {
                        Column(
                            Modifier.fillMaxWidth().clickable(enabled = !running) {
                                openId = item.id; picked.clear()
                            }.padding(vertical = 8.dp),
                        ) {
                            Text(item.name, style = Cy35Type.small, color = c.text)
                            Micro("${item.target} · ${item.distance} · ${item.payloads} payloads")
                        }
                    }
                } else {
                    for (list in col.lists) {
                        val ids = list.items.map { it.id }
                        val on = ids.count { it in picked }
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                list.name.uppercase() + " (${list.payloads})",
                                style = Cy35Type.micro,
                                color = if (on > 0) c.warn else c.muted,
                                modifier = Modifier.weight(1f),
                            )
                            if (on > 0) Text("$on", style = Cy35Type.tiny, color = c.warn)
                            Spacer(Modifier.width(6.dp))
                            GButton(
                                if (on == ids.size) "NONE" else "ALL",
                                {
                                    if (on == ids.size) picked.removeAll(ids.toSet())
                                    else picked.addAll(ids.filter { it !in picked })
                                },
                                tone = Tone.Quiet,
                                enabled = !running,
                            )
                        }
                        for (item in list.items) {
                            val isPicked = item.id in picked
                            val live = running && state.payload_counts.containsKey(item.id)
                            Row(
                                Modifier.fillMaxWidth()
                                    .background(if (live) Color(0x33E8192C) else Color.Transparent)
                                    .clickable(enabled = !running) {
                                        if (isPicked) picked.remove(item.id) else picked.add(item.id)
                                    }
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    (if (isPicked) "▣ " else "▢ ") + item.name,
                                    style = Cy35Type.tiny,
                                    color = c.text,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${state.payload_counts[item.id] ?: 0}",
                                    style = Cy35Type.tiny.copy(fontFamily = Cy35Type.mono.fontFamily),
                                    color = c.warn,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (running) {
                    GButton("STOP", { controller.launchCatching { state = controller.stopSpam() } }, tone = Tone.Danger)
                } else if (col != null) {
                    GButton(
                        if (picked.isEmpty()) "START ALL" else "START ${picked.size} PAYLOAD(S)",
                        { start(col.id) },
                        tone = Tone.Primary,
                    )
                }
            }
            if (state.err.isNotBlank()) Text(state.err, style = Cy35Type.tiny, color = c.red)
        }
    }
}

/** Playback on the target: the box's own clip library plus a file upload from this phone. */
@Composable
private fun MediaDialog(controller: AppController, addr: String, onClose: () -> Unit) {
    val c = Cy35.colors
    val context = LocalContext.current
    var media by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var player by remember { mutableStateOf(PlayerState()) }
    var ready by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun refresh() {
        runCatching { controller.media() }.onSuccess {
            media = it.media
            player = it.player
            ready = it.ready
        }
    }
    LaunchedEffect(addr) {
        refresh()
        while (isActive) {
            refresh()
            delay(1000)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        error = null
        controller.launchCatching {
            try {
                val name = "upload-${System.currentTimeMillis()}.bin"
                val tmp = java.io.File(context.cacheDir, name)
                context.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                controller.upload(addr, 100, tmp)
                refresh()
            } catch (e: Exception) {
                error = e.userMessage()
            } finally {
                busy = false
            }
        }
    }

    Dialog(onDismissRequest = onClose) {
        GlassPanel(Modifier.fillMaxWidth(), filled = true, corner = 20.dp) {
            Text("PLAY ON DEVICE", style = Cy35Type.title)
            Micro("${player.state.uppercase()} · ${player.name.ifBlank { "—" }} · ${player.pos.toInt()} s")
            if (!ready) Text("bluealsa is not available on the box (playback off)", style = Cy35Type.tiny, color = c.red)
            for (m in media) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.name, style = Cy35Type.tiny, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    GButton("PLAY", { controller.launchCatching { player = controller.play(m.name) } }, tone = Tone.Primary)
                }
            }
            if (media.isEmpty()) Micro("NO CLIPS ON THE BOX YET")
            error?.let { Text(it, style = Cy35Type.tiny, color = c.red) }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GButton(if (busy) "UPLOADING…" else "UPLOAD FILE", { picker.launch("*/*") }, tone = Tone.Normal, enabled = !busy)
                if (player.state == "playing") GButton("STOP", { controller.launchCatching { player = controller.stopPlayback() } }, tone = Tone.Danger)
                GButton("CLOSE", onClose, tone = Tone.Quiet)
            }
        }
    }
}
