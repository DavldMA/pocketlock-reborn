package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Typeface

object ThemeFonts {

    const val DEFAULT = "default"
    val BUILT_IN = linkedMapOf(
        DEFAULT to "sans-serif",
        "light" to "sans-serif-light",
        "thin" to "sans-serif-thin",
        "medium" to "sans-serif-medium",
        "condensed" to "sans-serif-condensed",
        "serif" to "serif",
        "mono" to "monospace",
        "casual" to "casual",
        "cursive" to "cursive",
        "smallcaps" to "sans-serif-smallcaps"
    )

    private val files = HashMap<String, Typeface?>()

    fun typeface(context: Context, font: String, bold: Boolean): Typeface {
        val style = if (bold) Typeface.BOLD else Typeface.NORMAL
        if (font.startsWith(ThemeIcon.FILE_PREFIX)) {
            val name = font.removePrefix(ThemeIcon.FILE_PREFIX)
            val base = files.getOrPut(name) {
                val file = LockTheme.assetFile(context, name)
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
