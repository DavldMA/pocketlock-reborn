package pl.iskri.pocketlock

import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

enum class ButtonStyle(val label: String) {
    XBOX("Xbox"),
    PLAYSTATION("PlayStation"),
    SWITCH("Switch")
}

enum class ControllerButton { A, B, X, Y, L1, R1, L2, R2, SELECT, START, L3, R3;
    val isStick get() = this == L3 || this == R3
}

object BadgeDesign {
    const val STROKE_BADGE = 1.3f
    const val STROKE_HAIRLINE = 1f
    const val BADGE_GAP = 3f
    const val BADGE_TEXT_GAP = 6f
    const val BADGE_DPAD_REST = 0x52
    const val ALPHA_INK_STRONG = 210

    val INK_LIGHT: Int = Color.parseColor("#F2F3F5")
    val BADGE_PLATE: Int = Color.parseColor("#F20A0A0D")
    val BADGE_EDGE: Int = Color.parseColor("#4DFFFFFF")
    val BADGE_INK: Int = Color.WHITE
    val ACCENT_DEFAULT: Int = Color.parseColor("#72D6E8")

    val FACE_XBOX = mapOf(
        "A" to Color.parseColor("#6CC24A"), "B" to Color.parseColor("#F0503C"),
        "X" to Color.parseColor("#3E9BFF"), "Y" to Color.parseColor("#F5C518")
    )
    val FACE_PLAYSTATION = mapOf(
        "A" to Color.parseColor("#8FB4FF"), "B" to Color.parseColor("#FF6B6B"),
        "X" to Color.parseColor("#F59BD5"), "Y" to Color.parseColor("#4DD6B5")
    )
}

object Contrast {
    fun ratio(a: Int, b: Int): Double {
        val la = Color.luminance(a) + 0.05
        val lb = Color.luminance(b) + 0.05
        return max(la, lb) / min(la, lb)
    }

    fun over(foreground: Int, background: Int): Int {
        val a = Color.alpha(foreground) / 255f
        return Color.rgb(
            (Color.red(foreground) * a + Color.red(background) * (1 - a)).toInt(),
            (Color.green(foreground) * a + Color.green(background) * (1 - a)).toInt(),
            (Color.blue(foreground) * a + Color.blue(background) * (1 - a)).toInt()
        )
    }

    fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha shl 24)

    fun accentText(accent: Int, background: Int, min: Double = 4.5): Int {
        var c = accent
        var step = 0
        while (ratio(c, background) < min && step < 20) {
            step++
            c = over(withAlpha(Color.WHITE, step * 255 / 20), accent)
        }
        return c
    }
}
