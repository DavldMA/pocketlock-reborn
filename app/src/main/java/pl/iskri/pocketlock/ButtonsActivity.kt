package pl.iskri.pocketlock

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class ButtonsActivity : Activity() {

    private lateinit var list: LinearLayout
    private lateinit var prompt: TextView
    private lateinit var addButton: Button
    private lateinit var removeAll: Button
    private lateinit var count: TextView
    private lateinit var hintBar: HintBarView
    private var listening = false
    private var lastHatKey = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_buttons)

        list = findViewById(R.id.buttons_list)
        prompt = findViewById(R.id.tvCapturePrompt)
        addButton = findViewById(R.id.btnAddButton)
        removeAll = findViewById(R.id.btnRemoveAll)
        count = findViewById(R.id.tvButtonsCount)

        addButton.setOnClickListener { setListening(!listening) }
        removeAll.setOnClickListener { confirmRemoveAll() }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val content = findViewById<ScrollView>(R.id.buttons_content)
            content.setOnApplyWindowInsetsListener { view, insets ->
                val gestureBottom = insets.getInsets(WindowInsets.Type.systemGestures()).bottom
                view.setPadding(
                    view.paddingLeft,
                    view.paddingTop,
                    view.paddingRight,
                    dp(24) + gestureBottom
                )
                insets
            }
        }

        rebuildList()
        hintBar = HintBarView.attach(this, listOf(
            HintBarView.hint(ControllerButton.A, getString(R.string.hint_select)),
            HintBarView.hint(ControllerButton.B, getString(R.string.hint_back)),
            HintBarView.hint(ControllerButton.X, getString(R.string.hint_add_button)),
            HintBarView.hint(ControllerButton.Y, getString(R.string.hint_remove_all))
        ))
        hintBar.followFocus(window.decorView, getString(R.string.hint_select), SettingsRows::actionLabel)
        Dpad.install(this, addButton)
    }

    override fun onResume() {
        super.onResume()
        rebuildList()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (listening && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                setListening(false)
                return true
            }
            addKey(event.keyCode)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_X -> setListening(true)
            KeyEvent.KEYCODE_BUTTON_Y -> confirmRemoveAll()
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (listening) {
            val keyCode = ButtonMap.hatKey(
                event.getAxisValue(MotionEvent.AXIS_HAT_X),
                event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            )
            if (keyCode != null) {
                if (keyCode != lastHatKey) {
                    lastHatKey = keyCode
                    addKey(keyCode)
                    return true
                }
            } else {
                lastHatKey = 0
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    private fun addKey(keyCode: Int) {
        Prefs.captureButton(this, keyCode)
        Prefs.restoreButton(this, keyCode)
        setListening(false)
        rebuildList()
        Toast.makeText(
            this,
            getString(R.string.button_added, ButtonMap.label(keyCode)),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun visibleKeys(): List<Int> =
        (Prefs.capturedButtons(this) - Prefs.removedButtons(this)).sorted()

    private fun rebuildList() {
        val focusedRow = list.indexOfChild(list.focusedChild)
        list.removeAllViews()
        val keys = visibleKeys()
        if (keys.isEmpty()) {
            list.addView(infoText(getString(R.string.buttons_empty)))
        } else {
            for (keyCode in keys) {
                list.addView(buttonRow(keyCode))
            }
            SettingsRows.bind(list)
        }
        count.text = getString(R.string.buttons_count, keys.size)
        removeAll.isEnabled = keys.isNotEmpty()
        if (focusedRow >= 0 && list.getChildAt(focusedRow.coerceAtMost(list.childCount - 1))?.requestFocus() != true) {
            addButton.requestFocus()
        }
    }

    private fun buttonRow(keyCode: Int): View {
        val row = layoutInflater.inflate(R.layout.item_button_row, list, false)
        row.findViewById<TextView>(R.id.button_label).text = ButtonMap.name(keyCode)
        row.findViewById<TextView>(R.id.button_code).text = getString(R.string.key_code, keyCode)
        row.findViewById<View>(R.id.button_remove).apply {
            setOnClickListener {
                Prefs.removeButton(this@ButtonsActivity, keyCode)
                rebuildList()
            }
        }
        ButtonMap.badge(keyCode)?.let { part ->
            row.findViewById<FrameLayout>(R.id.badge_slot).addView(BadgeView(this, part, 2.2f), FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL
            ))
        }
        return row
    }

    private fun confirmRemoveAll() {
        if (visibleKeys().isEmpty()) return
        Modal.confirm(
            anchor = removeAll,
            title = getString(R.string.remove_all_confirm_title),
            message = getString(R.string.remove_all_confirm_message),
            confirmLabel = getString(R.string.btn_remove_all)
        ) {
            Prefs.removeAllButtons(this)
            rebuildList()
        }
    }

    private fun setListening(value: Boolean) {
        listening = value
        lastHatKey = 0
        addButton.setText(
            if (value) R.string.btn_assign_cancel else R.string.btn_add_button
        )
        prompt.visibility = if (value) View.VISIBLE else View.GONE
        prompt.text = getString(R.string.buttons_capture_prompt)
    }

    private fun infoText(text: String): TextView = TextView(this).apply {
        setTextAppearance(R.style.TextAppearance_Pocket_Secondary)
        setPadding(dp(16), dp(16), dp(16), dp(16))
        this.text = text
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
