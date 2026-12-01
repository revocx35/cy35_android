package io.github.revocx35.cy35

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.lifecycleScope
import io.github.revocx35.cy35.ui.AppRoot
import io.github.revocx35.cy35.ui.theme.Cy35Theme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val graph = (application as Cy35App).graph
        // The cockpit is a dark stage: no screenshots / recordings / app-switcher previews unless the owner opts out.
        applySecure(graph.prefs.secureScreen.value)
        lifecycleScope.launch { graph.prefs.secureScreen.collect { applySecure(it) } }
        super.onCreate(savedInstanceState)
        setContent {
            LaunchedEffect(Unit) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                )
            }
            Cy35Theme { AppRoot(graph) }
        }
    }

    private fun applySecure(on: Boolean) {
        if (on) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
