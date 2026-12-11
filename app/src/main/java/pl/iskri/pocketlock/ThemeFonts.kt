package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Typeface

object ThemeFonts {

    const val DEFAULT = "default"
    const val GLYPH_PIXEL = "pixel"
    const val GLYPH_DOTS = "dots"
    const val GLYPH_LED = "led"
    const val GLYPH_SEGMENT = "segment"
    val GLYPHS = listOf(GLYPH_PIXEL, GLYPH_DOTS, GLYPH_LED, GLYPH_SEGMENT)

    fun isGlyph(font: String) = font in GLYPHS

    val BUILT_IN = linkedMapOf(
        DEFAULT to "sans-serif",
        "light" to "sans-serif-light",
        "thin" to "sans-serif-thin",
        "medium" to "sans-serif-medium",
        "black" to "sans-serif-black",
        "condensed" to "sans-serif-condensed",
        "condensed-light" to "sans-serif-condensed-light",
        "serif" to "serif",
        "mono" to "monospace",
        "serif-mono" to "serif-monospace",
        "casual" to "casual",
        "cursive" to "cursive",
        "smallcaps" to "sans-serif-smallcaps"
    )

    private val files = HashMap<String, Typeface?>()

    fun typeface(context: Context, font: String, bold: Boolean): Typeface {
        val style = if (bold) Typeface.BOLD else Typeface.NORMAL
        if (font.startsWith(ThemeIcon.FILE_PREFIX)) {
            val name = font.removePrefix(ThemeIcon.FILE_PREFIX)
            val file = LockTheme.assetFile(context, name)
            val base = files.getOrPut(file.path) {
                try {
                    if (file.exists()) Typeface.createFromFile(file) else null
                } catch (_: Exception) {
                    null
                }
            }
            if (base != null) return Typeface.create(base, style)
        }
        return Typeface.create(BUILT_IN[font] ?: "sans-serif", style)
    }
}
