package pl.iskri.pocketlock

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView

object OptionPicker {

    private const val MIN_WIDTH_DP = 340
    private const val CHROME_DP = 2 * 16 + 2 * 4 + 2 * 8 + 8

    fun show(row: View, spinner: Spinner) {
        val adapter = spinner.adapter ?: return
        show(row, (0 until adapter.count).map { adapter.getItem(it).toString() }, spinner.selectedItemPosition) { i ->
            if (i != spinner.selectedItemPosition) spinner.setSelection(i)
        }
    }

    fun show(row: View, labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
        val context = row.context
        val inflater = LayoutInflater.from(context)
        val body = inflater.inflate(R.layout.picker_popup, null)
        val list = body.findViewById<LinearLayout>(R.id.picker_list)
        val current = selected.coerceAtLeast(0)
        val items = labels.mapIndexed { i, label ->
            (inflater.inflate(R.layout.picker_item, list, false) as TextView).apply {
                text = label
                if (i == current) {
                    setTextColor(context.getColor(R.color.accent))
                    setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_check, 0)
                }
                list.addView(this)
            }
        }
        val dialog = Modal.open(
            anchor = row,
            title = SettingsRows.title(row) ?: "",
            body = body,
            hints = listOf(
                HintBarView.hint(ControllerButton.A, context.getString(R.string.hint_pick)),
                HintBarView.hint(ControllerButton.B, context.getString(R.string.hint_cancel))
            ),
            widthDp = widthDp(items),
            initialFocus = items.getOrNull(current)
        )
        items.forEachIndexed { i, item ->
            item.setOnClickListener {
                dialog.dismiss()
                onPick(i)
            }
        }
    }

    private fun widthDp(items: List<TextView>): Int {
        val density = items.firstOrNull()?.resources?.displayMetrics?.density ?: return MIN_WIDTH_DP
        val check = items.first().context.getDrawable(R.drawable.ic_check)?.intrinsicWidth ?: 0
        val text = items.maxOf { it.paint.measureText(it.text.toString()) }
        return maxOf(MIN_WIDTH_DP, ((text + check) / density).toInt() + CHROME_DP + 1)
    }
}
