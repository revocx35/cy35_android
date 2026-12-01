package io.github.revocx35.cy35.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.revocx35.cy35.data.AppGraph
import io.github.revocx35.cy35.ui.components.BrandMark
import io.github.revocx35.cy35.ui.components.Dot
import io.github.revocx35.cy35.ui.components.Micro
import io.github.revocx35.cy35.ui.screens.BtScreen
import io.github.revocx35.cy35.ui.screens.OlsScreen
import io.github.revocx35.cy35.ui.screens.RadioScreen
import io.github.revocx35.cy35.ui.screens.SettingsScreen
import io.github.revocx35.cy35.ui.theme.Cy35
import io.github.revocx35.cy35.ui.theme.Cy35Icons
import io.github.revocx35.cy35.ui.theme.Cy35Type

private enum class Tab(val label: String, val icon: ImageVector) {
    Radio("İRBİS-E", Cy35Icons.radio),
    Ols("OLS-35", Cy35Icons.wifi),
    Bt("KHİBİNY-M", Cy35Icons.bluetooth),
    Settings("SETTINGS", Cy35Icons.gear),
}

/**
 * The signed-in shell: the web UI's rail (brand, four views, sign-out) as a top bar plus a bottom tab row, with
 * the receiver stream kept open for as long as the app is in the foreground.
 */
@Composable
fun MainShell(graph: AppGraph) {
    val c = Cy35.colors
    val ctrl = graph.controller
    var tab by rememberSaveable { mutableStateOf(Tab.Radio) }
    val st by ctrl.state.collectAsState()
    val user by ctrl.user.collectAsState()

    LaunchedEffect(Unit) { ctrl.openStream() }

    Column(Modifier.fillMaxSize().background(c.bg).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            BrandMark(size = 34.dp)
            Column(Modifier.weight(1f)) {
                Micro("RECEIVER")
                Text(user.ifBlank { "—" }, style = Cy35Type.tiny, color = c.text2)
            }
            Dot(st.rtl)
            Micro(if (st.rtl) "SDR LIVE" else "NO DEVICE", color = if (st.rtl) c.text2 else c.red)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))

        Box(Modifier.weight(1f)) {
            when (tab) {
                Tab.Radio -> RadioScreen(ctrl)
                Tab.Ols -> OlsScreen(ctrl)
                Tab.Bt -> BtScreen(ctrl)
                Tab.Settings -> SettingsScreen(graph)
            }
        }

        Row(Modifier.fillMaxWidth().background(c.bg).height(58.dp), verticalAlignment = Alignment.CenterVertically) {
            for (t in Tab.entries) {
                val active = t == tab
                Column(
                    Modifier.weight(1f).fillMaxSize().clickable { tab = t }.padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(t.icon, t.label, tint = if (active) c.red else c.muted, modifier = Modifier.size(20.dp))
                    Text(t.label, style = Cy35Type.micro.copy(fontSize = 9.sp), color = if (active) c.text else c.muted)
                }
            }
        }
    }
}
