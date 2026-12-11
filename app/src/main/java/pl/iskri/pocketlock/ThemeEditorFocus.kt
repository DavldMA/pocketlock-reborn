package pl.iskri.pocketlock

import android.app.Activity
import android.view.View

class ThemeEditorFocus(
    private val activity: Activity,
    private val preview: View,
    private val panel: ThemePanel,
    private val panelRoot: View,
    private val resizes: () -> Boolean,
    private val editable: () -> Boolean
) {
    private val bar = HintBarView.attach(activity, panelChips(null))
    private var panelPath: List<Int>? = null

    init {
        activity.window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener { _, focused -> onFocus(focused) }
    }

    fun refresh() = onFocus(activity.currentFocus)

    fun returnToPanel(): Boolean {
        panel.restoreFocus(panelPath)
        if (!isInside(activity.currentFocus, panelRoot)) panel.firstFocusable()?.requestFocus()
        return true
    }

    private fun onFocus(focused: View?) {
        if (isInside(focused, panelRoot)) panelPath = panel.focusPath()
        bar.setChips(if (focused === preview) previewChips() else panelChips(focused))
    }

    private fun isInside(view: View?, ancestor: View): Boolean {
        var current = view?.parent
        while (current is View) {
            if (current === ancestor) return true
            current = current.parent
        }
        return false
    }

    private fun text(res: Int) = HintPart.Text(activity.getString(res))

    private fun sizeChip() = listOf(HintPart.Badge(ControllerButton.L2), HintPart.Badge(ControllerButton.R2), text(R.string.te_hint_size))

    private fun previewChips(): List<List<HintPart>> = listOfNotNull(
        listOf(HintPart.Dpad(DpadDir.LEFT), HintPart.Dpad(DpadDir.RIGHT), text(R.string.hint_move_preview)),
        if (resizes()) sizeChip() else null,
        listOf(HintPart.Badge(ControllerButton.A), HintPart.Badge(ControllerButton.B), text(R.string.hint_done))
    )

    private fun panelChips(focused: View?): List<List<HintPart>> {
        val primary = if (focused?.getTag(R.id.te_slider) == true) {
            listOf(HintPart.Dpad(DpadDir.LEFT), HintPart.Dpad(DpadDir.RIGHT), text(R.string.hint_adjust))
        } else {
            val label = focused?.getTag(R.id.te_hint) as? String
                ?: focused?.let(SettingsRows::actionLabel)
                ?: activity.getString(R.string.hint_select)
            HintBarView.hint(ControllerButton.A, label)
        }
        return listOfNotNull(
            primary,
            listOf(HintPart.Badge(ControllerButton.L1), HintPart.Badge(ControllerButton.R1), text(R.string.te_hint_tabs)),
            if (resizes()) sizeChip() else null,
            if (editable()) HintBarView.hint(ControllerButton.Y, activity.getString(R.string.te_hint_next_item)) else null,
            if (editable()) HintBarView.hint(ControllerButton.X, activity.getString(R.string.te_hint_test)) else null,
            HintBarView.hint(ControllerButton.B, activity.getString(R.string.hint_back))
        )
    }
}
