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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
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
import io.github.revocx35.cy35.BuildConfig
import io.github.revocx35.cy35.core.userMessage
import io.github.revocx35.cy35.data.AppGraph
import io.github.revocx35.cy35.ui.components.ArmedButton
import io.github.revocx35.cy35.ui.components.ErrorLine
import io.github.revocx35.cy35.ui.components.GButton
import io.github.revocx35.cy35.ui.components.GlassField
import io.github.revocx35.cy35.ui.components.GlassPanel
import io.github.revocx35.cy35.ui.components.Micro
import io.github.revocx35.cy35.ui.components.Tone
import io.github.revocx35.cy35.ui.theme.Cy35
import io.github.revocx35.cy35.ui.theme.Cy35Type

/** Settings, mirroring the web UI's SETTINGS view: guest Wi-Fi, the account, screen privacy, sign out. */
@Composable
fun SettingsScreen(graph: AppGraph, modifier: Modifier = Modifier) {
    val c = Cy35.colors
    val ctrl = graph.controller
    val user by ctrl.user.collectAsState()
    val serverUrl by ctrl.serverUrl.collectAsState()
    var ssid by remember { mutableStateOf("") }
    var apPass by remember { mutableStateOf("") }
    var curPass by remember { mutableStateOf("") }
    var newUser by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val secure by graph.prefs.secureScreen.collectAsState()

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassPanel(Modifier.fillMaxWidth()) {
            Text("SETTINGS", style = Cy35Type.title)
            Micro("SIGNED IN AS ${user.uppercase()} · ${serverUrl.orEmpty()}")
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Micro("GUEST WI-FI (CY35 ACCESS POINT)")
            GlassField("SSID", ssid, { ssid = it }, hint = "CY35")
            Spacer(Modifier.height(8.dp))
            GlassField("PASSWORD (8–63 CHARS)", apPass, { apPass = it }, password = true, hint = "cyxon35x")
            Spacer(Modifier.height(8.dp))
            Text(
                "Changing this restarts hostapd: every device on the CY35 network is kicked and has to rejoin with the new name/password.",
                style = Cy35Type.tiny,
                color = c.muted,
            )
            Spacer(Modifier.height(8.dp))
            ArmedButton(
                "APPLY WI-FI",
                "TAP AGAIN TO APPLY",
                {
                    error = null
                    note = null
                    ctrl.launchCatching {
                        try {
                            val ok = ctrl.setWifi(ssid.trim(), apPass)
                            note = (ok.note.ifBlank { "Applied." } + " " + ok.warn).trim()
                        } catch (e: Exception) {
                            error = e.userMessage()
                        }
                    }
                },
                enabled = ssid.isNotBlank() && apPass.length in 8..63,
            )
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Micro("ACCOUNT")
            GlassField("CURRENT PASSWORD", curPass, { curPass = it }, password = true)
            Spacer(Modifier.height(8.dp))
            GlassField("NEW USERNAME (OPTIONAL)", newUser, { newUser = it })
            Spacer(Modifier.height(8.dp))
            GlassField("NEW PASSWORD (OPTIONAL, 4+)", newPass, { newPass = it }, password = true)
            Spacer(Modifier.height(8.dp))
            ArmedButton(
                "APPLY ACCOUNT",
                "TAP AGAIN TO APPLY",
                {
                    error = null
                    note = null
                    ctrl.launchCatching {
                        try {
                            ctrl.setAccount(curPass, newUser.trim(), newPass)
                            note = "Account updated." 
                            curPass = ""
                            newPass = ""
                        } catch (e: Exception) {
                            error = e.userMessage()
                        }
                    }
                },
                enabled = curPass.isNotEmpty() && (newUser.isNotBlank() || newPass.length >= 4),
            )
        }

        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Micro("SCREEN PRIVACY")
                    Text("Block screenshots and recordings", style = Cy35Type.tiny, color = c.text2)
                }
                Switch(checked = secure, onCheckedChange = { graph.prefs.setSecureScreen(it) })
            }
        }

        note?.let { Text(it, style = Cy35Type.tiny, color = c.ok) }
        ErrorLine(error)

        GlassPanel(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GButton("CHANGE RECEIVER", { ctrl.changeServer() }, tone = Tone.Quiet)
                GButton("LOG OUT", { graph.signOut() }, tone = Tone.Danger)
            }
        }

        Micro("CY35 ANDROID ${BuildConfig.VERSION_NAME} · native client of the CY35 receiver · plain HTTP on the guest network")
        Spacer(Modifier.height(6.dp))
    }
}
