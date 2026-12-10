package pl.iskri.pocketlock

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class PasscodeActivity : Activity() {

    private val entry = mutableListOf<Int>()
    private var firstEntry: List<Int>? = null
    private lateinit var statusText: TextView
    private lateinit var stepText: TextView
    private lateinit var entryText: TextView
    private lateinit var nextButton: Button
    private lateinit var removeButton: Button
    private val input = ButtonInput { keyCode, _ -> onButton(keyCode) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_passcode)
        statusText = findViewById(R.id.tvPasscodeStatus)
        stepText = findViewById(R.id.tvPasscodeStep)
        entryText = findViewById(R.id.tvPasscodeEntry)
        nextButton = findViewById(R.id.btnPasscodeNext)
        removeButton = findViewById(R.id.btnPasscodeRemove)
        findViewById<TextView>(R.id.tvPasscodeHint).text =
            getString(R.string.passcode_hint, MIN_LENGTH, MAX_LENGTH)

        findViewById<Button>(R.id.btnPasscodeClear).setOnClickListener {
            entry.clear()
            render()
        }
        nextButton.setOnClickListener { confirmFirstEntry() }
        removeButton.setOnClickListener {
            Prefs.setPasscode(this, emptyList())
            Toast.makeText(this, R.string.passcode_removed, Toast.LENGTH_SHORT).show()
            restart()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            findViewById<ScrollView>(R.id.passcode_content).setOnApplyWindowInsetsListener { view, insets ->
                val gestureBottom = insets.getInsets(WindowInsets.Type.systemGestures()).bottom
                view.setPadding(view.paddingLeft, view.paddingTop, view.paddingRight, dp(72) + gestureBottom)
                insets
            }
        }
        // focus a plain view so the first D-pad press isn't eaten leaving touch mode
        entryText.requestFocus()
        render()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!ButtonMap.isCodeKey(event.keyCode)) return super.dispatchKeyEvent(event)
        input.onKey(event)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            return super.dispatchGenericMotionEvent(event)
        }
        input.onMotion(event)
        return true
    }

    private fun onButton(keyCode: Int) {
        if (!ButtonMap.isCodeKey(keyCode) || entry.size >= MAX_LENGTH) return
        entry += keyCode
        render()
        val first = firstEntry ?: return
        if (entry.size < first.size) return
        if (ButtonMap.codeMatches(entry, first)) {
            Prefs.setPasscode(this, first)
            Toast.makeText(this, R.string.passcode_saved, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, R.string.passcode_mismatch, Toast.LENGTH_SHORT).show()
        }
        restart()
    }

    private fun confirmFirstEntry() {
        if (entry.size < MIN_LENGTH) return
        firstEntry = entry.toList()
        entry.clear()
        render()
    }

    private fun restart() {
        firstEntry = null
        entry.clear()
        render()
    }

    private fun render() {
        val saved = Prefs.passcode(this)
        statusText.text = if (saved.isEmpty()) {
            getString(R.string.passcode_status_none)
        } else {
            getString(R.string.passcode_status_set, saved.size)
        }
        val confirming = firstEntry != null
        stepText.setText(if (confirming) R.string.passcode_step_confirm else R.string.passcode_step_record)
        entryText.text = if (entry.isEmpty()) {
            getString(R.string.passcode_empty)
        } else {
            entry.joinToString("  ") { ButtonMap.shortName(it) }
        }
        nextButton.visibility = if (confirming) View.INVISIBLE else View.VISIBLE
        nextButton.isEnabled = entry.size >= MIN_LENGTH
        removeButton.isEnabled = saved.isNotEmpty()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val MIN_LENGTH = 3
        const val MAX_LENGTH = 10
    }
}
