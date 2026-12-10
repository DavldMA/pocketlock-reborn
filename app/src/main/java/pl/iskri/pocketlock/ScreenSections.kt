package pl.iskri.pocketlock

import android.content.Context
import kotlin.math.roundToInt

object ScreenSections {

    fun background(context: Context, panel: ThemePanel, pick: () -> Unit, changed: (rebuild: Boolean) -> Unit) {
        val s: (Int) -> String = { context.getString(it) }
        val hasMedia = Prefs.isBackgroundEnabled(context)
        if (!panel.section("screen.background", s(R.string.te_background), true, if (hasMedia) s(R.string.te_on) else s(R.string.te_off))) return
        panel.note(s(R.string.te_background_note))
        panel.buttons(
            *listOfNotNull(
                s(R.string.appearance_choose_image) to pick,
                if (hasMedia) s(R.string.appearance_black_background) to {
                    BackgroundMedia.remove(context)
                    changed(true)
                } else null
            ).toTypedArray()
        )
        if (!hasMedia) return
        panel.note(s(R.string.te_background_move_note))
        panel.slider(s(R.string.appearance_bg_zoom), 0.5f, 3f, Prefs.backgroundScale(context), ::decimal) {
            Prefs.setBackgroundScale(context, it)
            changed(false)
        }
        panel.slider(s(R.string.appearance_bg_x), -1f, 1f, Prefs.backgroundOffsetX(context), ::decimal) {
            Prefs.setBackgroundOffset(context, it, Prefs.backgroundOffsetY(context))
            changed(false)
        }
        panel.slider(s(R.string.appearance_bg_y), -1f, 1f, Prefs.backgroundOffsetY(context), ::decimal) {
            Prefs.setBackgroundOffset(context, Prefs.backgroundOffsetX(context), it)
            changed(false)
        }
        panel.buttons(s(R.string.appearance_reset_section) to {
            Prefs.resetBackgroundTransform(context)
            changed(true)
        })
    }

    fun topBar(context: Context, panel: ThemePanel, changed: (rebuild: Boolean) -> Unit) {
        val s: (Int) -> String = { context.getString(it) }
        val enabled = Prefs.isTopBarEnabled(context)
        if (!panel.section("screen.topbar", s(R.string.appearance_tab_topbar), summary = if (enabled) s(R.string.te_on) else s(R.string.te_off))) return
        panel.note(s(R.string.appearance_hint_topbar))
        panel.checkbox(s(R.string.appearance_topbar_enable), Prefs.isTopBarEnabled(context)) {
            Prefs.setTopBarEnabled(context, it)
            changed(true)
        }
        if (!Prefs.isTopBarEnabled(context)) return
        panel.checkbox(s(R.string.appearance_topbar_clock_enable), Prefs.isTopBarClockEnabled(context)) {
            Prefs.setTopBarClockEnabled(context, it)
            changed(true)
        }
        if (Prefs.isTopBarClockEnabled(context)) {
            val formats = listOf(
                Prefs.CLOCK_FORMAT_SYSTEM to R.string.appearance_topbar_clock_system,
                Prefs.CLOCK_FORMAT_24 to R.string.appearance_topbar_clock_24,
                Prefs.CLOCK_FORMAT_12 to R.string.appearance_topbar_clock_12
            )
            panel.spinner(
                s(R.string.appearance_topbar_clock_format),
                formats.map { s(it.second) },
                formats.indexOfFirst { it.first == Prefs.topBarClockFormat(context) }.coerceAtLeast(0)
            ) {
                Prefs.setTopBarClockFormat(context, formats[it].first)
                changed(false)
            }
        }
        panel.slider(s(R.string.appearance_topbar_size), 1f, 2f, (Prefs.topBarScale(context) + 0.5f).coerceIn(1f, 2f), ::decimal) {
            Prefs.setTopBarScale(context, it - 0.5f)
            changed(false)
        }
        val dp: (Float) -> String = { "${it.roundToInt()} dp" }
        panel.slider(s(R.string.appearance_topbar_margin_top), 0f, 200f, Prefs.topBarMarginTop(context), dp) {
            Prefs.setTopBarMarginTop(context, it)
            changed(false)
        }
        panel.slider(s(R.string.appearance_topbar_margin_left), 0f, 200f, Prefs.topBarMarginLeft(context), dp) {
            Prefs.setTopBarMarginLeft(context, it)
            changed(false)
        }
        panel.slider(s(R.string.appearance_topbar_margin_right), 0f, 200f, Prefs.topBarMarginRight(context), dp) {
            Prefs.setTopBarMarginRight(context, it)
            changed(false)
        }
        panel.header(s(R.string.appearance_topbar_background))
        panel.swatches(Prefs.topBarBackgroundColor(context)) {
            Prefs.setTopBarBackgroundColor(context, it)
            changed(false)
        }
        panel.header(s(R.string.appearance_topbar_text))
        panel.swatches(Prefs.topBarTextColor(context)) {
            Prefs.setTopBarTextColor(context, it)
            changed(false)
        }
        panel.buttons(s(R.string.appearance_reset_section) to {
            Prefs.resetTopBar(context)
            changed(true)
        })
    }

    private fun decimal(value: Float) = "%.2f".format(value)
}
