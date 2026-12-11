package pl.iskri.pocketlock

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner

class SetupScreens(private val activity: Activity) {

    private val section = activity.findViewById<View>(R.id.screens_section)
    private val lastStyleRow = activity.findViewById<View>(R.id.rowButtonStyle)
    private val modeRow = activity.findViewById<View>(R.id.rowSecondScreen)
    private val promptRow = activity.findViewById<View>(R.id.rowPromptScreen)
    private val modeSpinner = activity.findViewById<Spinner>(R.id.spSecondScreen)
    private val promptSpinner = activity.findViewById<Spinner>(R.id.spPromptScreen)
    private val displayManager = activity.getSystemService(DisplayManager::class.java)

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = refresh()
        override fun onDisplayRemoved(displayId: Int) = refresh()
        override fun onDisplayChanged(displayId: Int) {}
    }

    init {
        bind(modeSpinner, SecondScreenMode.entries.map { it.labelRes }, DualScreen.secondMode(activity).ordinal) {
            if (SecondScreenMode.entries[it] == DualScreen.secondMode(activity)) return@bind
            DualScreen.setSecondMode(activity, SecondScreenMode.entries[it])
            refresh()
        }
        bind(promptSpinner, PromptScreen.entries.map { it.labelRes }, DualScreen.promptScreen(activity).ordinal) {
            DualScreen.setPromptScreen(activity, PromptScreen.entries[it])
        }
    }

    fun start() {
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        refresh()
    }

    fun stop() {
        displayManager.unregisterDisplayListener(listener)
    }

    private fun refresh() {
        modeSpinner.setSelection(DualScreen.secondMode(activity).ordinal, false)
        promptSpinner.setSelection(DualScreen.promptScreen(activity).ordinal, false)
        val shown = DualScreen.extraDisplays(activity).isNotEmpty() || DualScreen.hasCustomSettings(activity)
        if (!shown && section.hasFocus()) lastStyleRow.requestFocus()
        section.visibility = if (shown) View.VISIBLE else View.GONE
        lastStyleRow.nextFocusDownId = if (shown) R.id.rowSecondScreen else R.id.rowButtonStyle
        val themed = DualScreen.secondMode(activity) != SecondScreenMode.OFF
        if (!themed && promptRow.hasFocus()) modeRow.requestFocus()
        promptRow.visibility = if (themed) View.VISIBLE else View.GONE
        modeRow.nextFocusDownId = if (themed) R.id.rowPromptScreen else R.id.rowSecondScreen
    }

    private fun bind(spinner: Spinner, labels: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
        spinner.adapter = ArrayAdapter(activity, R.layout.spinner_item, labels.map(activity::getString)).apply {
            setDropDownViewResource(R.layout.spinner_dropdown_item)
        }
        spinner.setSelection(selected, false)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = onSelect(position)
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }
}
