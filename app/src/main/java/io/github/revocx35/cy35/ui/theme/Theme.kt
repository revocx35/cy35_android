package io.github.revocx35.cy35.ui.theme

import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.revocx35.cy35.R

/**
 * Design tokens of CY35's web UI (`static/style.css`): a near-black stage, liquid-glass panels
 * (`rgba(255,255,255,.16) → .05` fill, `.22` hairline), the brand red `#e8192c` and the Orbitron wordmark.
 * Dark only, exactly like the page — the cockpit is a night-time radio.
 */
@Immutable
data class Cy35Colors(
    val bg: Color,
    val glass: Color,
    val glassTop: Color,
    val panel: Color,
    val panel2: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val text2: Color,
    val muted: Color,
    val red: Color,
    val redDeep: Color,
    val onRed: Color,
    val ok: Color,
    val warn: Color,
    val run: Color,
)

val Cy35Dark = Cy35Colors(
    bg = Color(0xFF05060A),
    glass = Color(0x14FFFFFF),
    glassTop = Color(0x29FFFFFF),
    panel = Color(0x1AFFFFFF),
    panel2 = Color(0x0AFFFFFF),
    border = Color(0x38FFFFFF),
    borderStrong = Color(0x73FFFFFF),
    text = Color(0xFFEEF2F6),
    text2 = Color(0xFFC6CFD9),
    muted = Color(0x9EFFFFFF),
    red = Color(0xFFE8192C),
    redDeep = Color(0xFF7A0A1A),
    onRed = Color(0xFFFFFFFF),
    ok = Color(0xFF34D399),
    warn = Color(0xFFFCD34D),
    run = Color(0xFF93C5FD),
)

val LocalCy35Colors = staticCompositionLocalOf { Cy35Dark }

val Orbitron = FontFamily(Font(R.font.orbitron_black, FontWeight.Black))

object Cy35Type {
    val base = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontFamily = FontFamily.SansSerif)
    val small = TextStyle(fontSize = 13.sp, lineHeight = 17.sp)
    val tiny = TextStyle(fontSize = 11.sp, lineHeight = 14.sp)
    val micro = TextStyle(fontSize = 9.5.sp, lineHeight = 13.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
    val label = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
    val title = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
    val wordmark = TextStyle(fontSize = 40.sp, lineHeight = 46.sp, fontFamily = Orbitron, fontWeight = FontWeight.Black)
    val readout = TextStyle(fontSize = 34.sp, lineHeight = 38.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    val mono = TextStyle(fontFamily = FontFamily.Monospace)
}

object Cy35 {
    val colors: Cy35Colors
        @Composable get() = LocalCy35Colors.current
}

@Composable
fun Cy35Theme(content: @Composable () -> Unit) {
    val c = Cy35Dark
    val scheme = darkColorScheme(
        primary = c.red,
        onPrimary = c.onRed,
        secondary = c.red,
        background = c.bg,
        onBackground = c.text,
        surface = c.bg,
        onSurface = c.text,
        surfaceVariant = c.panel2,
        onSurfaceVariant = c.text2,
        outline = c.border,
        error = c.red,
        surfaceContainerHigh = c.panel,
        surfaceContainerHighest = c.panel2,
        surfaceContainer = c.panel,
    )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalCy35Colors provides c,
            androidx.compose.foundation.text.selection.LocalTextSelectionColors provides TextSelectionColors(c.red, c.red.copy(alpha = 0.3f)),
            androidx.compose.material3.LocalTextStyle provides Cy35Type.base.copy(color = c.text),
            androidx.compose.material3.LocalContentColor provides c.text,
            content = content,
        )
    }
}
