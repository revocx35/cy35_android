package io.github.revocx35.cy35.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.revocx35.cy35.core.userMessage
import io.github.revocx35.cy35.data.AppController
import io.github.revocx35.cy35.data.rememberLocalNetworkGate
import io.github.revocx35.cy35.ui.components.BrandMark
import io.github.revocx35.cy35.ui.components.ErrorLine
import io.github.revocx35.cy35.ui.components.GButton
import io.github.revocx35.cy35.ui.components.GlassField
import io.github.revocx35.cy35.ui.components.Micro
import io.github.revocx35.cy35.ui.components.Tone
import io.github.revocx35.cy35.ui.theme.Cy35
import io.github.revocx35.cy35.ui.theme.Cy35Type
import kotlinx.coroutines.launch

/**
 * First screen on a phone that has no receiver yet: the address of the box.
 * The web UI is reached by typing `http://cy35` on the guest network — this is the same field, in the app.
 */
@Composable
fun ServerScreen(controller: AppController) {
    val c = Cy35.colors
    var address by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val gate = rememberLocalNetworkGate { granted ->
        if (!granted) {
            error = "Android blocked local network access. Allow it in the app's settings."
        } else {
            scope.launch {
                if (!controller.connect(address, allowHttp = true)) {
                    error = controller.error.value?.userMessage
                }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandMark(size = 64.dp)
        Spacer(Modifier.height(6.dp))
        Micro("RECEIVER ADDRESS")
        Spacer(Modifier.height(28.dp))
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassField(
                label = "ADDRESS",
                value = address,
                onChange = { address = it; error = null },
                hint = "172.35.0.1",
                imeAction = ImeAction.Go,
            )
            Text(
                "The address shown on the receiver, or http://cy35 while you are on its CY35 Wi-Fi network.",
                style = Cy35Type.tiny,
                color = c.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            GButton(
                "CONNECT",
                onClick = { gate() },
                modifier = Modifier.fillMaxWidth(),
                tone = Tone.Primary,
                enabled = address.isNotBlank(),
            )
            ErrorLine(error)
        }
        Spacer(Modifier.height(26.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Micro("NO CLOUD · NO THIRD PARTY · YOUR OWN BOX")
        }
    }
}

/** Sign-in: the receiver's own account (user name + password, `POST /api/login`). */
@Composable
fun LoginScreen(controller: AppController, onChangeServer: () -> Unit) {
    val c = Cy35.colors
    val suggestedPref by controller.usernamePref.collectAsState()
    val serverUrl by controller.serverUrl.collectAsState()
    val suggested = suggestedPref.orEmpty()
    var user by remember { mutableStateOf(suggested) }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            if (!controller.login(user.trim(), pass)) {
                error = controller.error.value?.userMessage ?: "Login failed."
            } else {
                pass = ""
            }
            busy = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandMark(size = 76.dp)
        Spacer(Modifier.height(4.dp))
        Micro("LOG IN")
        Spacer(Modifier.height(30.dp))
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassField("USERNAME", user, { user = it; error = null })
            GlassField(
                "PASSWORD",
                pass,
                { pass = it; error = null },
                password = true,
                imeAction = ImeAction.Go,
            )
            GButton(
                if (busy) "CHECKING…" else "LOG IN",
                onClick = { submit() },
                modifier = Modifier.fillMaxWidth(),
                tone = Tone.Primary,
                enabled = !busy && user.isNotBlank() && pass.isNotEmpty(),
            )
            ErrorLine(error)
        }
        Spacer(Modifier.height(22.dp))
        Text(
            serverUrl.orEmpty(),
            style = Cy35Type.tiny.copy(fontFamily = Cy35Type.mono.fontFamily),
            color = c.muted,
        )
        Spacer(Modifier.height(10.dp))
        GButton("CHANGE RECEIVER", onClick = onChangeServer, tone = Tone.Quiet)
    }
}
