package pl.iskri.pocketlock

import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.Spinner
import android.widget.TextView

object SettingsRows {

    fun bind(view: View) {
        if (isRow(view)) {
            view.setOnClickListener { row ->
                when (val control = control(row)) {
                    is CompoundButton -> control.toggle()
                    is Spinner -> OptionPicker.show(row, control)
                    else -> control?.performClick()
                }
            }
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) bind(view.getChildAt(i))
    }

    fun actionLabel(view: View): String? {
        if (!isRow(view)) return null
        return when (val control = control(view)) {
            is CompoundButton -> view.context.getString(R.string.hint_toggle)
            is Spinner -> view.context.getString(R.string.hint_choose)
            is Button -> control.text.toString()
            else -> control?.contentDescription?.toString()
        }
    }

    fun title(row: View): CharSequence? {
        if (row is TextView) return row.text
        if (row is ViewGroup) for (i in 0 until row.childCount) {
            title(row.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun isRow(view: View): Boolean =
        view is ViewGroup && view.childCount > 0 &&
            view.tag == view.context.getString(R.string.tag_settings_row)

    private fun control(row: View): View? =
        (row as? ViewGroup)?.let { it.getChildAt(it.childCount - 1) }
}
