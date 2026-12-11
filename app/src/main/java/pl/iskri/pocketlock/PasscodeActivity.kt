package pl.iskri.pocketlock

import android.app.Activity
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class PasscodeActivity : Activity() {

    private enum class Step { IDLE, RECORD, CONFIRM }

    private val entry = mutableListOf<Int>()
    private var firstEntry: List<Int> = emptyList()
    private var step = Step.IDLE
    private lateinit var card: View
    private lateinit var stepText: TextView
    private lateinit var statusText: TextView
    private lateinit var slots: LinearLayout
    private lateinit var recordButton: Button
    private lateinit var removeButton: Button
    private lateinit var recordingText: TextView
    private lateinit var cancelButton: Button
    private lateinit var hintBar: HintBarView
    private val input = ButtonInput { keyCode, _ -> onButton(keyCode) }
    private val heldCancels = HashMap<Int, Runnable>()
    private val finishRecording = Runnable { if (step == Step.RECORD) startConfirm() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_passcode)
        card = findViewById(R.id.passcode_card)
        stepText = findViewById(R.id.tvPasscodeStep)
        statusText = findViewById(R.id.tvPasscodeStatus)
        slots = findViewById(R.id.passcode_slots)
        recordButton = findViewById(R.id.btnPasscodeRecord)
        removeButton = findViewById(R.id.btnPasscodeRemove)
        recordingText = findViewById(R.id.tvPasscodeRecording)
        cancelButton = findViewById(R.id.btnPasscodeCancel)
        findViewById<View>(R.id.passcode_nav).isFocusable = false
        findViewById<View>(R.id.passcode_content).isFocusable = false
        findViewById<TextView>(R.id.tvPasscodeHint).text = getString(R.string.passcode_hint, MIN_LENGTH, MAX_LENGTH)

        recordButton.setOnClickListener { startRecording() }
        removeButton.setOnClickListener { confirmRemove() }
        cancelButton.setOnClickListener { stopCapture() }
        ButtonLook.WARNING.applyTo(removeButton)

        hintBar = HintBarView.attach(this, idleHints())
        hintBar.followFocus(window.decorView, getString(R.string.hint_select)) { (it as? Button)?.text?.toString() }
        render()
        Dpad.install(this, recordButton)
    }

    override fun onPause() {
        super.onPause()
        if (step != Step.IDLE) stopCapture()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (step == Step.IDLE) return super.dispatchKeyEvent(event)
        if (!ButtonMap.isCodeKey(event.keyCode)) {
            if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) stopCapture()
            return event.keyCode == KeyEvent.KEYCODE_BACK || super.dispatchKeyEvent(event)
        }
        when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) {
                val cancel = Runnable { stopCapture() }
                heldCancels.put(event.keyCode, cancel)?.let(card::removeCallbacks)
                card.postDelayed(cancel, HOLD_TO_CANCEL_MS)
            }
            KeyEvent.ACTION_UP -> heldCancels.remove(event.keyCode)?.let(card::removeCallbacks)
        }
        input.onKey(event)
        return true
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (step == Step.IDLE || !event.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            return super.dispatchGenericMotionEvent(event)
        }
        input.onMotion(event)
        return true
    }

    private fun onButton(keyCode: Int) {
        if (step == Step.IDLE || !ButtonMap.isCodeKey(keyCode) || entry.size >= MAX_LENGTH) return
        entry += keyCode
        card.removeCallbacks(finishRecording)
        if (step == Step.RECORD) {
            if (entry.size >= MAX_LENGTH) startConfirm()
            else if (entry.size >= MIN_LENGTH) card.postDelayed(finishRecording, PAUSE_TO_CONTINUE_MS)
            render()
            return
        }
        render()
        if (entry.size < firstEntry.size) return
        if (ButtonMap.codeMatches(entry, firstEntry)) {
            Prefs.setPasscode(this, firstEntry)
            Toast.makeText(this, R.string.passcode_saved, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, R.string.passcode_mismatch, Toast.LENGTH_SHORT).show()
        }
        stopCapture()
    }

    private fun startRecording() {
        entry.clear()
        firstEntry = emptyList()
        step = Step.RECORD
        hintBar.setChips(captureHints())
        render()
    }

    private fun startConfirm() {
        card.removeCallbacks(finishRecording)
        firstEntry = entry.toList()
        entry.clear()
        step = Step.CONFIRM
        render()
    }

    private fun stopCapture() {
        card.removeCallbacks(finishRecording)
        heldCancels.values.forEach(card::removeCallbacks)
        heldCancels.clear()
        entry.clear()
        firstEntry = emptyList()
        step = Step.IDLE
        hintBar.setChips(idleHints())
        render()
        recordButton.requestFocus()
    }

    private fun confirmRemove() {
        Modal.confirm(removeButton, getString(R.string.btn_passcode_remove), getString(R.string.passcode_remove_confirm), getString(R.string.btn_passcode_remove)) {
            Prefs.setPasscode(this, emptyList())
            Toast.makeText(this, R.string.passcode_removed, Toast.LENGTH_SHORT).show()
            render()
            recordButton.requestFocus()
        }
    }

    private fun idleHints() = listOf(
        HintBarView.hint(ControllerButton.A, getString(R.string.hint_select)),
        HintBarView.hint(ControllerButton.B, getString(R.string.hint_back))
    )

    private fun captureHints() = listOf(
        listOf(HintPart.Text(getString(R.string.passcode_hint_press))),
        listOf(HintPart.HeldKey(getString(R.string.passcode_hint_any)), HintPart.Text(getString(R.string.hint_cancel)))
    )

    private fun render() {
        val saved = Prefs.passcode(this)
        val capturing = step != Step.IDLE
        card.setBackgroundResource(if (capturing) R.drawable.bg_card_listening else R.drawable.bg_card)
        stepText.text = getString(when (step) {
            Step.RECORD -> R.string.passcode_step_record
            Step.CONFIRM -> R.string.passcode_step_confirm
            Step.IDLE -> if (saved.isEmpty()) R.string.passcode_step_idle_none else R.string.passcode_step_idle_set
        })
        stepText.setTextColor(getColor(if (capturing) R.color.accent else R.color.text_primary))
        statusText.text = when (step) {
            Step.RECORD -> getString(R.string.passcode_record_help)
            Step.CONFIRM -> getString(R.string.passcode_confirm_help)
            Step.IDLE -> if (saved.isEmpty()) getString(R.string.passcode_idle_none)
                else getString(R.string.passcode_status_set, saved.size) + ". " + getString(R.string.passcode_idle_set)
        }
        renderSlots(saved.size)
        cancelButton.visibility = if (capturing) View.VISIBLE else View.GONE
        recordButton.setText(if (saved.isEmpty()) R.string.btn_passcode_record else R.string.btn_passcode_change)
        recordButton.visibility = if (capturing) View.GONE else View.VISIBLE
        removeButton.visibility = if (saved.isEmpty() || capturing) View.GONE else View.VISIBLE
        recordingText.visibility = if (capturing) View.VISIBLE else View.GONE
        if (capturing) recordingText.setText(if (step == Step.RECORD) R.string.passcode_state_record else R.string.passcode_state_confirm)
    }

    private fun renderSlots(savedLength: Int) {
        slots.removeAllViews()
        val total = when (step) {
            Step.RECORD -> maxOf(MIN_LENGTH, entry.size + 1).coerceAtMost(MAX_LENGTH)
            Step.CONFIRM -> firstEntry.size
            Step.IDLE -> savedLength
        }
        slots.visibility = if (total == 0) View.GONE else View.VISIBLE
        for (i in 0 until total) {
            val code = entry.getOrNull(i)
            val view = when {
                step == Step.IDLE -> View(this).apply { setBackgroundResource(R.drawable.bg_slot_hidden) }
                code != null -> BadgeView(this, ButtonMap.badge(code) ?: HintPart.HeldKey(ButtonMap.shortName(code)), BADGE_SCALE)
                else -> View(this).apply { setBackgroundResource(R.drawable.bg_slot_empty) }
            }
            val size = if (step == Step.IDLE) dp(14) else dp(SLOT_DP)
            val params = if (code != null) LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            else LinearLayout.LayoutParams(size, size)
            slots.addView(view, params.apply { marginEnd = dp(12) })
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val MIN_LENGTH = 3
        const val MAX_LENGTH = 10
        const val SLOT_DP = 44
        const val BADGE_SCALE = 2.6f
        const val HOLD_TO_CANCEL_MS = 1000L
        const val PAUSE_TO_CONTINUE_MS = 2000L
    }
}
