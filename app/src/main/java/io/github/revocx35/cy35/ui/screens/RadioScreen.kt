package io.github.revocx35.cy35.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.revocx35.cy35.core.BANDS
import io.github.revocx35.cy35.core.CEIL_DB
import io.github.revocx35.cy35.core.formatFreqPair
import io.github.revocx35.cy35.core.formatKHz
import io.github.revocx35.cy35.data.AppController
import io.github.revocx35.cy35.ui.components.Dot
import io.github.revocx35.cy35.ui.components.GButton
import io.github.revocx35.cy35.ui.components.GlassPanel
import io.github.revocx35.cy35.ui.components.Micro
import io.github.revocx35.cy35.ui.components.SliderRow
import io.github.revocx35.cy35.ui.components.SpectrumScope
import io.github.revocx35.cy35.ui.components.Tone
import io.github.revocx35.cy35.ui.theme.Cy35
import io.github.revocx35.cy35.ui.theme.Cy35Type
import io.github.revocx35.cy35.ui.theme.Cy35Icons

/**
 * İRBİS-E, the receiver cockpit: the SDR++-shaped dock (scope over waterfall, big readout with step buttons,
 * mode, gain, squelch, bandwidth, listen) in CY35's own red-on-glass theme.
 */
@Composable
fun RadioScreen(controller: AppController, modifier: Modifier = Modifier) {
    val c = Cy35.colors
    val st by controller.state.collectAsState()
    val spec by controller.spectrum.collectAsState()
    val sig by controller.sig.collectAsState()
    val audioOn by controller.audioOn.collectAsState()
    val volume by controller.volume.collectAsState()
    val streamError by controller.streamError.collectAsState()
    var step by remember { mutableStateOf(100_000L) }

    val status = when {
        !st.rtl -> "NO DEVICE"
        audioOn -> if (sig > st.squelch) "LISTENING" else "OPEN (SQUELCHED)"
        st.running -> "RX ON"
        else -> "READY — TAP LISTEN"
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // head
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("İRBİS-E", style = Cy35Type.title, color = c.text)
                Spacer(Modifier.width(8.dp))
                Dot(st.rtl)
                Text("  SDR: $status", style = Cy35Type.micro, color = if (st.rtl) c.text2 else c.red)
            }
            Micro("TAP OR DRAG THE SCOPE TO TUNE · ± BUTTONS STEP ${formatKHz(step).uppercase()}")
        }

        // scope
        SpectrumScope(
            spectrum = spec,
            state = st,
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(c.bg),
            onTune = { controller.tune(it) },
        )

        // readout
        GlassPanel(Modifier.fillMaxWidth(), filled = true) {
            val (f, unit) = formatFreqPair(st.freq)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(f, style = Cy35Type.readout, color = c.text)
                    Micro(unit)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GButton("+", { controller.tune(st.freq + step) }, tone = Tone.Quiet)
                        GButton("−", { controller.tune(st.freq - step) }, tone = Tone.Quiet)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (s in listOf(1_000L, 25_000L, 100_000L, 1_000_000L)) {
                            GButton(
                                when (s) {
                                    1_000L -> "1k"
                                    25_000L -> "25k"
                                    100_000L -> "100k"
                                    else -> "1M"
                                },
                                { step = s },
                                tone = if (step == s) Tone.Primary else Tone.Quiet,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Micro("BAND")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (b in BANDS) {
                    GButton(
                        b.label,
                        {
                            controller.setMode(b.mode)
                            controller.tune(b.start)
                        },
                        tone = if (st.freq in b.start..b.stop) Tone.Danger else Tone.Quiet,
                    )
                }
            }
        }

        // listen / volume
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GButton(
                    if (audioOn) "STOP AUDIO" else "LISTEN",
                    { controller.listen(!audioOn) },
                    modifier = Modifier.weight(1f),
                    tone = if (audioOn) Tone.Danger else Tone.Primary,
                    icon = Cy35Icons.power,
                    enabled = st.rtl,
                )
                GButton(
                    if (st.running) "HOLD" else "RX",
                    { controller.listen(false); controller.setRunning(!st.running) },
                    tone = Tone.Quiet,
                    enabled = st.rtl,
                )
            }
            Spacer(Modifier.height(6.dp))
            SliderRow(
                "VOLUME",
                volume,
                0f..1f,
                { controller.setVolume(it) },
                display = "${(volume * 100).toInt()}%",
            )
            Text(
                "audio ${controller.bufferedMs()} ms buffered · signal ${"%.0f".format(sig)} dBFS · squelch ${"%.0f".format(st.squelch)}",
                style = Cy35Type.tiny,
                color = c.muted,
            )
        }

        // radio / gain
        GlassPanel(Modifier.fillMaxWidth()) {
            Micro("MODE")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (m in st.modes) {
                    GButton(m, { controller.setMode(m) }, tone = if (st.mode == m) Tone.Primary else Tone.Quiet)
                }
            }
            Spacer(Modifier.height(10.dp))
            SliderRow(
                "GAIN",
                st.gain.toFloat(),
                0f..49.6f,
                { controller.setGain(it.toDouble()) },
                display = String.format("%.1f dB", st.gain),
                enabled = !st.agc,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GButton(
                    if (st.agc) "AGC ON" else "AGC OFF",
                    { controller.setAgc(!st.agc) },
                    tone = if (st.agc) Tone.Primary else Tone.Quiet,
                )
                Micro("AGC OVERRIDES THE SLIDER", color = c.muted)
            }
            Spacer(Modifier.height(10.dp))
            SliderRow(
                "SQUELCH",
                st.squelch.toFloat(),
                -100f..0f,
                { controller.setSquelch(it.toDouble()) },
                display = "${st.squelch.toInt()} dBFS",
            )
            SliderRow(
                "BANDWIDTH",
                st.bw.toFloat(),
                (st.bw_range.firstOrNull() ?: 3000L).toFloat()..(st.bw_range.lastOrNull() ?: 20000L).toFloat(),
                { controller.setBandwidth(it.toLong()) },
                display = formatKHz(st.bw),
            )
        }

        streamError?.let {
            Text(it, style = Cy35Type.tiny, color = c.red)
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** Level meter helper for the log line: dBFS ceiling of the scope. */
internal val SIG_TOP = CEIL_DB
