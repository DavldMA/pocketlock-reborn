package pl.iskri.pocketlock

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.TextView

class WizardActivity : Activity() {

    private sealed class Step {
        object Welcome : Step()
        class Grant(val permission: Permission) : Step()
        object ScreenLock : Step()
        object Done : Step()
    }

    private val steps: List<Step> =
        listOf(Step.Welcome) + Permission.entries.map { Step.Grant(it) } + listOf(Step.ScreenLock, Step.Done)

    private var index = 0

    private lateinit var stepLabel: TextView
    private lateinit var title: TextView
    private lateinit var text: TextView
    private lateinit var status: TextView
    private lateinit var back: Button
    private lateinit var action: Button
    private lateinit var next: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wizard)
        stepLabel = findViewById(R.id.tvWizardStep)
        title = findViewById(R.id.tvWizardTitle)
        text = findViewById(R.id.tvWizardText)
        status = findViewById(R.id.tvWizardStatus)
        back = findViewById(R.id.btnWizardBack)
        action = findViewById(R.id.btnWizardAction)
        next = findViewById(R.id.btnWizardNext)
        findViewById<View>(R.id.wizard_scroll).isFocusable = false

        index = savedInstanceState?.getInt(KEY_STEP) ?: 0
        back.setOnClickListener { go(index - 1) }
        next.setOnClickListener { go(index + 1) }
        action.setOnClickListener { onAction() }

        HintBarView.attach(this, listOf(
            HintBarView.hint(ControllerButton.A, getString(R.string.hint_select)),
            HintBarView.hint(ControllerButton.B, getString(R.string.hint_back)),
            HintBarView.hint(ControllerButton.Y, getString(R.string.btn_permissions))
        ))
        Dpad.install(this)
        show()
    }

    override fun onResume() {
        super.onResume()
        show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_STEP, index)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        show()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode != KeyEvent.KEYCODE_BUTTON_Y) return super.onKeyDown(keyCode, event)
        startActivity(SetupActivity.permissionsIntent(this))
        finish()
        return true
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (index > 0) go(index - 1) else super.onBackPressed()
    }

    private fun go(newIndex: Int) {
        if (newIndex < 0) return finish()
        index = newIndex.coerceAtMost(steps.lastIndex)
        show()
    }

    private fun onAction() {
        when (val step = steps[index]) {
            is Step.Grant -> {
                step.permission.open(this)
                action.postDelayed({ show() }, 300)
            }
            Step.ScreenLock -> SystemScreenLock.open(this)
            Step.Done -> {
                Prefs.setWizardDone(this, true)
                Prefs.setEnabled(this, true)
                LockService.start(this)
                finish()
            }
            else -> Unit
        }
    }

    private fun show() {
        val step = steps[index]
        stepLabel.text = getString(R.string.wizard_step, index + 1, steps.size)
        back.visibility = if (index == 0) View.INVISIBLE else View.VISIBLE
        status.visibility = View.GONE
        action.visibility = View.GONE
        next.visibility = View.VISIBLE
        next.isEnabled = true
        next.setText(R.string.wizard_next)
        var primary: View = next

        when (step) {
            Step.Welcome -> {
                title.setText(R.string.wizard_welcome_title)
                text.setText(R.string.wizard_welcome_text)
                next.setText(R.string.wizard_start)
            }
            is Step.Grant -> {
                val granted = step.permission.isGranted(this)
                title.setText(step.permission.titleRes)
                text.setText(step.permission.descriptionRes)
                status.visibility = View.VISIBLE
                status.setText(if (granted) R.string.wizard_granted else R.string.wizard_not_granted)
                status.setTextColor(if (granted) 0xFF7CE38B.toInt() else 0xFFFFB74D.toInt())
                action.visibility = View.VISIBLE
                action.setText(step.permission.actionLabel(this))
                when {
                    granted -> Unit
                    step.permission.required -> next.isEnabled = false
                    else -> next.setText(R.string.wizard_skip)
                }
                if (!granted) primary = action
            }
            Step.ScreenLock -> {
                title.setText(R.string.wizard_screen_lock_title)
                text.setText(R.string.wizard_screen_lock_text)
                val secure = SystemScreenLock.hasSecureLock(this)
                status.visibility = View.VISIBLE
                status.setText(if (secure) R.string.screen_lock_secure else R.string.screen_lock_ok)
                status.setTextColor(if (secure) 0xFFFFB74D.toInt() else 0xFF7CE38B.toInt())
                action.visibility = View.VISIBLE
                action.setText(R.string.btn_manage)
            }
            Step.Done -> {
                title.setText(R.string.wizard_done_title)
                text.setText(R.string.wizard_done_text)
                next.visibility = View.GONE
                action.visibility = View.VISIBLE
                action.setText(R.string.wizard_finish)
                primary = action
            }
        }
        primary.post { primary.requestFocusFromTouch() }
    }

    companion object {
        private const val KEY_STEP = "step"
    }
}
