package io.github.revocx35.cy35.data

import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * `ACCESS_LOCAL_NETWORK` (target SDK 37): without it a request to 192.168.x.x / 172.35.0.1 fails with a generic
 * network error. Asked for from the server screen, never silently.
 */
object LocalNetwork {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

    fun needed(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) != PackageManager.PERMISSION_GRANTED
}

/**
 * Wraps [action] in the local-network request: asks first when needed, then calls [action] with `true`, or with
 * `false` when the owner refused.
 */
@Composable
fun rememberLocalNetworkGate(action: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val next = pending
        pending = null
        if (!granted) action(false) else next?.invoke() ?: action(true)
    }
    return remember(context) {
        {
            if (LocalNetwork.needed(context)) {
                pending = { action(true) }
                launcher.launch(LocalNetwork.PERMISSION)
            } else {
                action(true)
            }
        }
    }
}
