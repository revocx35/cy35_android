package io.github.revocx35.cy35.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import io.github.revocx35.cy35.core.CEIL_DB
import io.github.revocx35.cy35.core.FLOOR_DB
import io.github.revocx35.cy35.core.RadState
import io.github.revocx35.cy35.ui.theme.Cy35
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val WF_ROWS = 132

/** dBFS → waterfall colour: floor is near-black, then crimson, red, amber, white. */
private fun heat(db: Float): Int {
    val t = ((db - FLOOR_DB) / (CEIL_DB - FLOOR_DB)).coerceIn(0f, 1f)
    val r = (255 * (t * 1.35f).coerceAtMost(1f)).toInt()
    val g = (255 * ((t - 0.45f) / 0.55f).coerceIn(0f, 1f)).toInt()
    val b = (255 * ((t - 0.78f) / 0.22f).coerceIn(0f, 1f)).toInt()
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

/**
 * The İRBİS-E scope: spectrum over a scrolling waterfall, the axis, the passband around the VFO.
 *
 * Tap or drag tunes: an x maps through the same span the frame was taken with, so a zoomed or dragged view still
 * lands where the finger is. Colours are the web cockpit's (red on near-black), not a stock SDR palette.
 */
@Composable
fun SpectrumScope(
    spectrum: FloatArray?,
    state: RadState,
    modifier: Modifier = Modifier,
    onTune: (Long) -> Unit,
) {
    val c = Cy35.colors
    val waterfall = remember { Bitmap.createBitmap(512, WF_ROWS, Bitmap.Config.ARGB_8888) }
    val wfImage = remember { waterfall.asImageBitmap() }
    var seq by remember { mutableLongStateOf(0L) }
    var size by remember { mutableStateOf(Size.Zero) }
    val paint = remember { Paint().apply { isFilterBitmap = true } }

    LaunchedEffect(spectrum) {
        val frame = spectrum ?: return@LaunchedEffect
        val bmpCanvas = android.graphics.Canvas(waterfall)
        // scroll the history down one row, then write the newest row on top
        bmpCanvas.drawBitmap(waterfall, android.graphics.Rect(0, 0, 512, WF_ROWS - 1), android.graphics.Rect(0, 1, 512, WF_ROWS), paint)
        val row = IntArray(512) { i -> heat(frame.getOrElse(i) { FLOOR_DB }) }
        waterfall.setPixels(row, 0, 512, 0, 0, 512, 1)
        seq++
    }

    Canvas(
        modifier.pointerInput(state.freq, state.span) {
            detectTapGestures(onTap = { o ->
                if (size.width > 0f) onTune(xToFreq(o.x, size.width, state))
            })
        },
    ) {
        size = this.size
        drawRect(Color(0xFF08090D))
        val wfH = this.size.height * 0.52f
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawBitmap(
                waterfall,
                android.graphics.Rect(0, 0, 512, WF_ROWS),
                android.graphics.RectF(0f, this.size.height - wfH, this.size.width, this.size.height),
                paint,
            )
        }
        seq.let { }

        // spectrum trace
        val frame = spectrum
        val cw = this.size.width
        val ch = this.size.height
        if (frame != null && frame.size > 1) {
            val path = Path()
            val step = cw / (frame.size - 1)
            for (i in frame.indices) {
                val y = dbToY(frame[i], ch, wfH)
                if (i == 0) path.moveTo(0f, y) else path.lineTo(i * step, y)
            }
            drawPath(path, c.red, style = Stroke(width = 1.6f))
            val fill = Path()
            fill.addPath(path)
            fill.lineTo(cw, ch - wfH + 1f)
            fill.lineTo(0f, ch - wfH + 1f)
            fill.close()
            drawPath(fill, Color(0x33E8192C))
        }

        // axis + passband + VFO
        val vfoX = freqToX(state.freq, this.size.width, state)
        val halfBw = (state.bw / 2.0 / state.span * this.size.width).toFloat().coerceAtLeast(3f)
        drawRect(
            color = Color(0x2EE8192C),
            topLeft = Offset(vfoX - halfBw, 0f),
            size = Size(halfBw * 2, this.size.height - wfH),
        )
        drawLine(c.borderStrong, Offset(vfoX - halfBw, 0f), Offset(vfoX - halfBw, this.size.height - wfH), 1.5f)
        drawLine(c.borderStrong, Offset(vfoX + halfBw, 0f), Offset(vfoX + halfBw, this.size.height - wfH), 1.5f)
        drawLine(c.red, Offset(vfoX, 0f), Offset(vfoX, this.size.height), 1.5f)

        drawAxis(state, c.border)
    }
}

private fun dbToY(db: Float, height: Float, wfH: Float): Float {
    val t = ((db - FLOOR_DB) / (CEIL_DB - FLOOR_DB)).coerceIn(0f, 1f)
    return (height - wfH) * (1f - t)
}

private fun xToFreq(x: Float, width: Float, state: RadState): Long {
    val center = state.freq - state.tunedOffset()
    val hz = center - state.span / 2 + (x / width) * state.span
    return hz.toLong()
}

private fun freqToX(hz: Long, width: Float, state: RadState): Float {
    val center = state.freq - state.tunedOffset()
    return ((hz - (center - state.span / 2)).toDouble() / state.span * width).toFloat()
}

private fun RadState.tunedOffset(): Long = io.github.revocx35.cy35.core.loOffset(mode)

private fun DrawScope.drawAxis(state: RadState, tick: Color) {
    val steps = 8
    for (i in 0..steps) {
        val x = size.width / steps * i
        val hz = (state.freq - state.tunedOffset()) - state.span / 2 + (x / size.width * state.span).toLong()
        drawLine(tick, Offset(x, size.height - 18f), Offset(x, size.height), 1f)
        val label = String.format("%.2f", hz / 1_000_000.0)
        drawIntoCanvas {
            val p = Paint().apply { color = 0x99FFFFFF.toInt(); textSize = 22f; textAlign = Paint.Align.CENTER }
            it.nativeCanvas.drawText(label, x, size.height - 24f, p)
        }
    }
}

/**
 * A polar radar scope, shared by OLS-35 and KHİBİNY-M: range rings, ring labels, the sweep, the blips and the
 * attack beam (a filled narrow cone, never a hairline).
 */
@Composable
fun RadarScope(
    blips: List<Blip>,
    range: Int,
    ladder: List<Int>,
    accent: Color,
    modifier: Modifier = Modifier,
    beams: List<Double> = emptyList(),
    onTap: (Offset, Size) -> Unit = { _, _ -> },
) {
    val c = Cy35.colors
    val sweep = rememberInfiniteTransition(label = "sweep").animateFloat(
        initialValue = -90f,
        targetValue = 270f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
        label = "angle",
    )
    val beamStep = rememberInfiniteTransition(label = "beam").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600, easing = LinearEasing), RepeatMode.Restart),
        label = "hop",
    )

    Canvas(modifier.pointerInput(Unit) { detectTapGestures { o -> onTap(o, Size(this.size.width.toFloat(), this.size.height.toFloat())) } }) {
        val w = size.width
        val h = size.height
        val cx = w / 2
        val cy = h / 2
        val r = minOf(w, h) / 2 - 10f

        drawRect(Color(0xFF08090D))
        for (i in 1..4) {
            val rr = r * i / 4f
            drawCircle(c.border, rr, Offset(cx, cy), style = Stroke(width = 1f))
        }
        drawLine(c.border, Offset(cx, 0f), Offset(cx, h), 1f)
        drawLine(c.border, Offset(0f, cy), Offset(w, cy), 1f)

        // ring labels (skip any that would collide with the previous one)
        var lastY = -100f
        for (m in ladder) {
            val rr = r * (m.toFloat() / range).coerceIn(0.05f, 1f)
            if (abs(cy - (cy - rr)) < 14f || lastY < 0f || abs((cy - rr) - lastY) >= 14f) {
                lastY = cy - rr
                drawIntoCanvas {
                    val p = Paint().apply { color = 0x77FFFFFF.toInt(); textSize = 20f }
                    it.nativeCanvas.drawText("$m", cx + 4f, cy - rr - 4f, p)
                }
            }
        }

        // attack beams under the blips
        if (beams.isNotEmpty()) {
            val target = beams[(beamStep.value * beams.size).toInt().coerceIn(0, beams.size - 1)]
            drawCone(cx, cy, r, target, accent)
        }

        // sweep
        val a = sweep.value * PI.toFloat() / 180f
        drawLine(Color(0x88E8192C), Offset(cx, cy), Offset(cx + cos(a) * r, cy + sin(a) * r), 1.4f)

        for (b in blips) {
            val px = cx + (cos(b.bearing.toFloat()) * r * b.fraction)
            val py = cy + (sin(b.bearing.toFloat()) * r * b.fraction)
            val dot = if (b.own) c.text else accent
            drawCircle(Color(0x33000000), 9f, Offset(px, py))
            drawCircle(if (b.selected) Color.White else dot, if (b.selected) 5.5f else 4f, Offset(px, py))
            if (b.selected) {
                drawLine(Color.White, Offset(px - 11f, py), Offset(px - 5f, py), 2f)
                drawLine(Color.White, Offset(px + 5f, py), Offset(px + 11f, py), 2f)
            }
            if (b.faint) drawCircle(dot.copy(alpha = 0.35f), 3f, Offset(px, py))
        }
    }
}

private fun DrawScope.drawCone(cx: Float, cy: Float, r: Float, bearing: Double, colour: Color) {
    val half = (8.6 * PI / 180).toFloat()
    val a = bearing.toFloat()
    val path = Path().apply {
        moveTo(cx, cy)
        arcTo(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r), (a - half) * 180f / PI.toFloat(), (half * 2) * 180f / PI.toFloat(), false)
        close()
    }
    drawPath(path, colour.copy(alpha = 0.16f))
    val skirt = Path().apply {
        moveTo(cx, cy)
        arcTo(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r), (a - half * 1.9f) * 180f / PI.toFloat(), (half * 3.8f) * 180f / PI.toFloat(), false)
        close()
    }
    drawPath(skirt, colour.copy(alpha = 0.07f))
}

/** One radar blip: bearing (radians), fraction of the radius, selection/own flags. */
data class Blip(
    val id: String,
    val bearing: Double,
    val fraction: Float,
    val selected: Boolean = false,
    val own: Boolean = false,
    val faint: Boolean = false,
)

private fun abs(f: Float) = kotlin.math.abs(f)
