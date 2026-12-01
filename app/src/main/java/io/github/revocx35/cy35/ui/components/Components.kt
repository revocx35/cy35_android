package io.github.revocx35.cy35.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.revocx35.cy35.ui.theme.Cy35
import io.github.revocx35.cy35.ui.theme.Cy35Type

/* The web UI's glass primitives (.glass, .btn, .mini, .micro, .field) as composables. */

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    corner: Dp = 16.dp,
    filled: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Cy35.colors
    Column(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(if (filled) Brush.verticalGradient(listOf(c.glassTop, c.glass)) else SolidColor(c.panel))
            .border(1.dp, c.border, RoundedCornerShape(corner))
            .padding(12.dp),
        content = content,
    )
}

/** The brand wordmark: the red Orbitron `CY35` of the login screen and the rail. */
@Composable
fun BrandMark(size: Dp = 26.dp, modifier: Modifier = Modifier) {
    Text(
        "CY35",
        style = Cy35Type.wordmark.copy(fontSize = size.value.sp * 0.6f, lineHeight = size.value.sp * 0.8f),
        color = Cy35.colors.red,
        modifier = modifier,
    )
}

@Composable
fun Micro(text: String, modifier: Modifier = Modifier, color: Color = Cy35.colors.muted) {
    Text(text, style = Cy35Type.micro, color = color, modifier = modifier)
}

/** A glass button (`.btn`); [tone] switches it to the red action or a quiet mini style. */
@Composable
fun GButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: Tone = Tone.Normal,
    icon: ImageVector? = null,
) {
    val c = Cy35.colors
    val (fill, ink, bd) = when (tone) {
        Tone.Primary -> Triple(c.red, c.onRed, c.red)
        Tone.Quiet -> Triple(c.panel2, c.text, c.border)
        Tone.Danger -> Triple(Color(0x33E8192C), c.text, c.red)
        Tone.Normal -> Triple(c.panel, c.text, c.border)
    }
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(fill)
            .border(1.dp, bd, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = ink, modifier = Modifier.size(17.dp))
        Text(text, style = Cy35Type.label, color = ink, maxLines = 1)
    }
}

enum class Tone { Normal, Primary, Quiet, Danger }

@Composable
fun IconBtn(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true, tint: Color = Cy35.colors.text2) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Cy35.colors.panel2)
            .border(1.dp, Cy35.colors.border, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(18.dp)) }
}

/** A labelled glass field (`.field`): uppercase micro label over a borderless input. */
@Composable
fun GlassField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    numeric: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    hint: String = "",
) {
    val c = Cy35.colors
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.panel)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Micro(label)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = Cy35Type.base.copy(color = c.text),
            cursorBrush = SolidColor(c.red),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
                imeAction = imeAction,
            ),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty() && hint.isNotEmpty()) Text(hint, style = Cy35Type.base, color = c.muted.copy(alpha = 0.6f))
                    inner()
                }
            },
        )
    }
}

/** A labelled slider row: micro label + value on the right, track below. */
@Composable
fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    display: String,
    enabled: Boolean = true,
    steps: Int = 0,
) {
    val c = Cy35.colors
    Column(modifier.alpha(if (enabled) 1f else 0.45f)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Micro(label)
            Text(display, style = Cy35Type.tiny.copy(fontFamily = Cy35Type.mono.fontFamily), color = c.text2)
        }
        androidx.compose.material3.Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            enabled = enabled,
        )
    }
}

/** A state dot badge (`.dot on/off`). */
@Composable
fun Dot(on: Boolean) {
    Box(
        Modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(if (on) Cy35.colors.red else Cy35.colors.muted),
    )
}

/**
 * A button that arms for [rearmMs] and only fires on the second tap — for the runs that hit the air (attacks,
 * Wi-Fi credential changes).
 */
@Composable
fun ArmedButton(
    text: String,
    armedText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: Tone = Tone.Primary,
) {
    var armed by remember { mutableStateOf(false) }
    GButton(
        text = if (armed) armedText else text,
        onClick = {
            if (armed) {
                armed = false
                onClick()
            } else {
                armed = true
            }
        },
        modifier = modifier,
        enabled = enabled,
        tone = if (armed) Tone.Danger else tone,
    )
}

@Composable
fun LoadingScreen(text: String = "CONNECTING") {
    val c = Cy35.colors
    Column(
        Modifier.fillMaxSize().background(c.bg),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = c.red, modifier = Modifier.size(30.dp))
        Text(text, style = Cy35Type.micro, color = c.muted, modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
fun ErrorLine(text: String?, modifier: Modifier = Modifier) {
    if (text.isNullOrBlank()) return
    Text(
        text,
        style = Cy35Type.small,
        color = Color(0xFFFFB1B9),
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Height helper for the rail so the pane starts below it on any font scale. */
@Composable
fun SpacerH(dp: Dp) = Box(Modifier.height(dp).fillMaxWidth())
