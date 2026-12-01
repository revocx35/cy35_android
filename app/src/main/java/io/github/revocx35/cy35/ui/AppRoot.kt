package io.github.revocx35.cy35.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.revocx35.cy35.data.AppGraph
import io.github.revocx35.cy35.ui.components.LoadingScreen
import io.github.revocx35.cy35.ui.screens.LoginScreen
import io.github.revocx35.cy35.ui.screens.ServerScreen

/**
 * Which screen the owner belongs on, mirroring the web client's boot sequence: receiver address → sign-in →
 * cockpit. `GET /api/me` decides between the last two.
 */
@Composable
fun AppRoot(graph: AppGraph) {
    val ctrl = graph.controller
    val serverUrl by ctrl.serverUrl.collectAsState()
    val authed by ctrl.authed.collectAsState()
    val loading by ctrl.loading.collectAsState()

    LaunchedEffect(Unit) { ctrl.boot() }

    when {
        serverUrl == null || (authed == false && ctrl.apiOrNull == null) -> ServerScreen(ctrl)
        authed == null -> LoadingScreen(if (loading) "SIGNING IN" else "CONNECTING")
        authed == true -> MainShell(graph)
        else -> LoginScreen(ctrl, onChangeServer = { ctrl.changeServer() })
    }
}
