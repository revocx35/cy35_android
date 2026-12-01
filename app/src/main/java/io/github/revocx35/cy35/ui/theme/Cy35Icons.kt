package io.github.revocx35.cy35.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** The four rail glyphs of the app (the web UI's menu is text; these mirror its four views). */
object Cy35Icons {
    private fun v(name: String, build: androidx.compose.ui.graphics.vector.ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

    /** İRBİS-E — a receiver: antenna mast with radiating arcs. */
    val radio: ImageVector by lazy {
        v("radio") {
            path(fill = SolidColor(Color.White)) {
                moveTo(11f, 14f); lineTo(13f, 14f); lineTo(13f, 22f); lineTo(11f, 22f); close()
                moveTo(7f, 10f); lineTo(9f, 10f); lineTo(9f, 13f); lineTo(7f, 13f); close()
                moveTo(15f, 10f); lineTo(17f, 10f); lineTo(17f, 13f); lineTo(15f, 13f); close()
                moveTo(4f, 6f); lineTo(6f, 6f); lineTo(6f, 11f); lineTo(4f, 11f); close()
                moveTo(18f, 6f); lineTo(20f, 6f); lineTo(20f, 11f); lineTo(18f, 11f); close()
            }
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.8f) {
                moveTo(12f, 2f); lineTo(12f, 13f)
                moveTo(9f, 15f); lineTo(15f, 15f)
            }
        }
    }

    /** OLS-35 — a Wi-Fi radar: dot with three arcs. */
    val wifi: ImageVector by lazy {
        v("wifi") {
            path(fill = SolidColor(Color.White)) {
                moveTo(10.5f, 17f); lineTo(13.5f, 17f); lineTo(13.5f, 20f); lineTo(10.5f, 20f); close()
            }
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f) {
                moveTo(5f, 12f); quadTo(12f, 6f, 19f, 12f)
                moveTo(7.5f, 15f); quadTo(12f, 11.5f, 16.5f, 15f)
            }
        }
    }

    /** KHİBİNY-M — the Bluetooth rune. */
    val bluetooth: ImageVector by lazy {
        v("bt") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.9f) {
                moveTo(12f, 2f); lineTo(12f, 22f); lineTo(18.5f, 17f); lineTo(6f, 7f)
                moveTo(12f, 2f); lineTo(18.5f, 7f); lineTo(6f, 17f)
            }
        }
    }

    val gear: ImageVector by lazy {
        v("gear") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 1.8f) {
                moveTo(12f, 3.5f); lineTo(12f, 20.5f)
                moveTo(3.5f, 12f); lineTo(20.5f, 12f)
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
                moveTo(9f, 9f); lineTo(15f, 9f); lineTo(15f, 15f); lineTo(9f, 15f); close()
            }
        }
    }

    val power: ImageVector by lazy {
        v("power") {
            path(stroke = SolidColor(Color.White), strokeLineWidth = 2.0f) {
                moveTo(12f, 2.5f); lineTo(12f, 10f)
                moveTo(6f, 6f); quadTo(3f, 12f, 7f, 17f); quadTo(12f, 22f, 17f, 17f); quadTo(21f, 12f, 18f, 6f)
            }
        }
    }
}
