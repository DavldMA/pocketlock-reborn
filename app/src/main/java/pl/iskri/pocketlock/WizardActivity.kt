package pl.iskri.pocketlock

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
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
    private lateinit var required: View
    private lateinit var stepList: LinearLayout
    private lateinit var back: Button
    private lateinit var action: Button
    private lateinit var next: Button
    private lateinit var hintBar: HintBarView
    private lateinit var motif: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_wizard)
        stepLabel = findViewById(R.id.tvWizardStep)
        title = findViewById(R.id.tvWizardTitle)
        text = findViewById(R.id.tvWizardText)
        status = findViewById(R.id.tvWizardStatus)
        required = findViewById(R.id.tvWizardRequired)
        stepList = findViewById(R.id.wizard_steps)
        val inflater = LayoutInflater.from(this)
        steps.forEach { step ->
            val item = inflater.inflate(R.layout.item_wizard_step, stepList, false)
            item.findViewById<TextView>(R.id.step_label).setText(stepLabelRes(step))
            stepList.addView(item)
        }
        back = findViewById(R.id.btnWizardBack)
        action = findViewById(R.id.btnWizardAction)
        next = findViewById(R.id.btnWizardNext)
        findViewById<View>(R.id.wizard_scroll).isFocusable = false
        findViewById<View>(R.id.wizard_steps_scroll).isFocusable = false
        motif = findViewById(R.id.wizard_motif)
        buildMotif(findViewById(R.id.wizard_motif_dots))

        index = savedInstanceState?.getInt(KEY_STEP) ?: 0
        back.setOnClickListener { go(index - 1) }
        next.setOnClickListener { go(index + 1) }
        action.setOnClickListener { onAction() }

        hintBar = HintBarView.attach(this, listOf(
            HintBarView.hint(ControllerButton.A, getString(R.string.hint_select)),
            HintBarView.hint(ControllerButton.B, getString(R.string.hint_back)),
            HintBarView.hint(ControllerButton.Y, getString(R.string.btn_permissions))
        ))
        hintBar.followFocus(window.decorView, getString(R.string.hint_select)) { (it as? Button)?.text?.toString() }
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

    private fun buildMotif(dots: LinearLayout) {
        val size = (MOTIF_DOT_DP * resources.displayMetrics.density).toInt()
        val colors = listOf(Prefs.dotActiveColor(this), Prefs.dotActiveColor(this), Prefs.dotInactiveColor(this))
        colors.forEachIndexed { i, color ->
            dots.addView(View(this).apply {
                background = getDrawable(R.drawable.dot)?.mutate()?.apply { setTint(color) }
            }, LinearLayout.LayoutParams(size, size).apply { if (i > 0) marginStart = size * 2 / 3 })
        }
    }

    private fun show() {
        val step = steps[index]
        stepLabel.text = getString(R.string.wizard_step, index + 1, steps.size)
        back.visibility = if (index == 0) View.INVISIBLE else View.VISIBLE
        status.visibility = View.GONE
        required.visibility = View.GONE
        motif.visibility = if (step == Step.Welcome) View.VISIBLE else View.GONE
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
                required.visibility = if (step.permission.required) View.VISIBLE else View.GONE
                status.visibility = View.VISIBLE
                status.setText(if (granted) R.string.wizard_granted else R.string.wizard_not_granted)
                status.setTextColor(getColor(if (granted) R.color.accent else R.color.warning))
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
                val lock = SystemScreenLock.state(this)
                status.visibility = View.VISIBLE
                status.setText(lock.textRes)
                status.setTextColor(getColor(lock.colorRes))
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
        ButtonLook.TONAL.applyTo(back)
        ButtonLook.TONAL.applyTo(next)
        ButtonLook.TONAL.applyTo(action)
        ButtonLook.PRIMARY.applyTo(primary as Button)
        showSteps()
        primary.post {
            primary.requestFocusFromTouch()
            hintBar.setLabel(ControllerButton.A, (primary as Button).text.toString())
        }
    }

    private fun showSteps() {
        steps.forEachIndexed { i, step ->
            val item = stepList.getChildAt(i)
            val indicator = item.findViewById<TextView>(R.id.step_indicator)
            val label = item.findViewById<TextView>(R.id.step_label)
            val missing = step is Step.Grant && !step.permission.isGranted(this)
            val done = !missing && (i < index || step is Step.Grant)
            indicator.text = if (done && i != index) "✓" else (i + 1).toString()
            indicator.setBackgroundResource(
                when {
                    i == index -> R.drawable.bg_step_current
                    done -> R.drawable.bg_step_done
                    missing && i < index -> R.drawable.bg_step_missing
                    else -> R.drawable.bg_step_todo
                }
            )
            indicator.setTextColor(getColor(
                when {
                    i == index -> R.color.accent
                    done -> R.color.on_accent
                    missing && i < index -> R.color.warning
                    else -> R.color.text_tertiary
                }
            ))
            label.setTextColor(getColor(
                when {
                    i == index -> R.color.text_primary
                    i < index || done -> R.color.text_secondary
                    else -> R.color.text_tertiary
                }
            ))
            label.typeface = Typeface.create(if (i == index) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        }
        val current = stepList.getChildAt(index)
        val scroll = findViewById<View>(R.id.wizard_steps_scroll)
        scroll.post { scroll.scrollTo(0, current.top - (scroll.height - current.height) / 2) }
    }

    private fun stepLabelRes(step: Step): Int = when (step) {
        Step.Welcome -> R.string.wizard_step_welcome
        is Step.Grant -> step.permission.titleRes
        Step.ScreenLock -> R.string.wizard_screen_lock_title
        Step.Done -> R.string.wizard_step_done
    }

    companion object {
        private const val KEY_STEP = "step"
        private const val MOTIF_DOT_DP = 40
    }
}
