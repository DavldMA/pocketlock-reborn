package pl.iskri.pocketlock

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

class SetupActivity : Activity() {

    private var showingPermissions = false

    // Values of the "Screen off after" spinner, in seconds; 0 means "never".
    private val screenTimeoutValues = intArrayOf(5, 10, 15, 30, 60, 120, 0)

    // Values of the "Unlock animation" spinner.
    private val animationValues = arrayOf(
        Prefs.ANIMATION_SLIDE_DOWN,
        Prefs.ANIMATION_SLIDE_UP,
        Prefs.ANIMATION_FADE,
        Prefs.ANIMATION_ZOOM_OUT,
        Prefs.ANIMATION_ZOOM_IN,
        Prefs.ANIMATION_FADE_SLIDE
    )

    // Values of the "Animation duration" spinner, in milliseconds.
    private val animationDurationValues = intArrayOf(150, 250, 350, 500, 750)

    private val enabledListener = CompoundButton.OnCheckedChangeListener { _, checked ->
        Prefs.setEnabled(this, checked)
        if (checked) LockService.start(this) else LockService.stop(this)
        updateStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.applyTopBarDefaultsAfterUpdate(this)
        setContentView(R.layout.activity_setup)

        findViewById<ImageButton>(R.id.btnInfo).setOnClickListener { showInstructions() }

        findViewById<Button>(R.id.btnOverlay).setOnClickListener { Permission.OVERLAY.request(this) }
        findViewById<Button>(R.id.btnUsage).setOnClickListener { Permission.USAGE.request(this) }
        findViewById<Button>(R.id.btnNotification).setOnClickListener { Permission.NOTIFICATIONS.request(this) }
        findViewById<Button>(R.id.btnBattery).setOnClickListener { Permission.BATTERY.request(this) }
        findViewById<Button>(R.id.btnAdmin).setOnClickListener { Permission.ADMIN.request(this) }
        findViewById<Button>(R.id.btnRunWizard).setOnClickListener { openWizard() }
        findViewById<Button>(R.id.btnOpenWizard).setOnClickListener { openWizard() }
        findViewById<Button>(R.id.btnPermissions).setOnClickListener { showPermissions(true) }

        findViewById<Switch>(R.id.swEnabled).setOnCheckedChangeListener(enabledListener)

        findViewById<Button>(R.id.btnAppearance).setOnClickListener {
            startActivity(Intent(this, AppearanceActivity::class.java))
        }

        findViewById<Button>(R.id.btnButtons).setOnClickListener {
            startActivity(Intent(this, ButtonsActivity::class.java))
        }

        val cbSound = findViewById<CheckBox>(R.id.cbSound)
        cbSound.isChecked = Prefs.isSoundEnabled(this)
        cbSound.setOnCheckedChangeListener { _, checked -> Prefs.setSoundEnabled(this, checked) }

        val cbVibration = findViewById<CheckBox>(R.id.cbVibration)
        cbVibration.isChecked = Prefs.isVibrationEnabled(this)
        cbVibration.setOnCheckedChangeListener { _, checked ->
            Prefs.setVibrationEnabled(this, checked)
        }

        val cbTouch = findViewById<CheckBox>(R.id.cbTouch)
        cbTouch.isChecked = Prefs.isTouchEnabled(this)
        cbTouch.setOnCheckedChangeListener { _, checked ->
            Prefs.setTouchEnabled(this, checked)
        }

        val cbTriggers = findViewById<CheckBox>(R.id.cbTriggers)
        cbTriggers.isChecked = Prefs.isTriggersEnabled(this)
        cbTriggers.setOnCheckedChangeListener { _, checked ->
            Prefs.setTriggersEnabled(this, checked)
        }

        val cbRememberPresses = findViewById<CheckBox>(R.id.cbRememberPresses)
        cbRememberPresses.isChecked = Prefs.rememberPresses(this)
        cbRememberPresses.setOnCheckedChangeListener { _, checked ->
            Prefs.setRememberPresses(this, checked)
            if (!checked) {
                Prefs.setPressCount(this, 0)
            }
        }

        val cbNotification = findViewById<CheckBox>(R.id.cbNotification)
        cbNotification.isChecked = Prefs.isNotificationEnabled(this)
        cbNotification.setOnCheckedChangeListener { _, checked ->
            Prefs.setNotificationEnabled(this, checked)
            if (Prefs.isEnabled(this)) {
                LockService.start(this)
            }
        }

        val timeoutSpinner = findViewById<Spinner>(R.id.spScreenTimeout)
        val timeoutLabels = screenTimeoutValues.map { seconds ->
            when {
                seconds <= 0 -> getString(R.string.screen_timeout_never)
                seconds < 60 -> getString(R.string.screen_timeout_seconds, seconds)
                else -> getString(R.string.screen_timeout_minutes, seconds / 60)
            }
        }
        timeoutSpinner.adapter =
            ArrayAdapter(this, R.layout.spinner_item, timeoutLabels).apply {
                setDropDownViewResource(R.layout.spinner_dropdown_item)
            }
        val timeoutIndex = screenTimeoutValues.indexOf(Prefs.screenOffSeconds(this))
        timeoutSpinner.setSelection(
            if (timeoutIndex >= 0) timeoutIndex else screenTimeoutValues.lastIndex
        )
        timeoutSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                val seconds = screenTimeoutValues[position]
                if (Prefs.screenOffSeconds(this@SetupActivity) == seconds) return
                Prefs.setScreenOffSeconds(this@SetupActivity, seconds)
                if (seconds > 0 && !ScreenTimeout.isAdminActive(this@SetupActivity)) {
                    Toast.makeText(
                        this@SetupActivity,
                        R.string.screen_timeout_admin_needed,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }

        val animationSpinner = findViewById<Spinner>(R.id.spAnimation)
        val animationLabels = animationValues.map { value ->
            when (value) {
                Prefs.ANIMATION_SLIDE_UP -> getString(R.string.animation_slide_up)
                Prefs.ANIMATION_FADE -> getString(R.string.animation_fade)
                Prefs.ANIMATION_ZOOM_OUT -> getString(R.string.animation_zoom_out)
                Prefs.ANIMATION_ZOOM_IN -> getString(R.string.animation_zoom_in)
                Prefs.ANIMATION_FADE_SLIDE -> getString(R.string.animation_fade_slide)
                else -> getString(R.string.animation_slide_down)
            }
        }
        animationSpinner.adapter =
            ArrayAdapter(this, R.layout.spinner_item, animationLabels).apply {
                setDropDownViewResource(R.layout.spinner_dropdown_item)
            }
        val animationIndex = animationValues.indexOf(Prefs.animationType(this))
        animationSpinner.setSelection(if (animationIndex >= 0) animationIndex else 0)
        animationSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                Prefs.setAnimationType(this@SetupActivity, animationValues[position])
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }

        val durationSpinner = findViewById<Spinner>(R.id.spAnimationDuration)
        val durationLabels = animationDurationValues.map { ms ->
            getString(R.string.animation_duration_ms, ms)
        }
        durationSpinner.adapter =
            ArrayAdapter(this, R.layout.spinner_item, durationLabels).apply {
                setDropDownViewResource(R.layout.spinner_dropdown_item)
            }
        val durationIndex = animationDurationValues.indexOf(Prefs.animationDuration(this))
        durationSpinner.setSelection(
            if (durationIndex >= 0) durationIndex else animationDurationValues.indexOf(350)
        )
        durationSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                Prefs.setAnimationDuration(this@SetupActivity, animationDurationValues[position])
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }

        if (Prefs.isEnabled(this)) {
            LockService.start(this)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val content = findViewById<FrameLayout>(R.id.setup_content)
            content.setOnApplyWindowInsetsListener { view, insets ->
                val gestureBottom = insets.getInsets(WindowInsets.Type.systemGestures()).bottom
                view.setPadding(
                    view.paddingLeft,
                    view.paddingTop,
                    view.paddingRight,
                    dp(72) + gestureBottom
                )
                insets
            }
        }

        Dpad.install(this, findViewById(R.id.swEnabled))

        if (savedInstanceState == null && !Prefs.isWizardDone(this)) {
            if (Permission.missingRequired(this)) openWizard() else Prefs.setWizardDone(this, true)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (showingPermissions) showPermissions(false) else super.onBackPressed()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        updateStatus()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun showPermissions(show: Boolean) {
        showingPermissions = show
        findViewById<View>(R.id.tab_permissions).visibility = if (show) View.VISIBLE else View.GONE
        findViewById<View>(R.id.tab_options).visibility = if (show) View.GONE else View.VISIBLE
        findViewById<ScrollView>(R.id.setup_scroll).scrollTo(0, 0)
        findViewById<View>(if (show) R.id.btnOverlay else R.id.btnPermissions).requestFocus()
    }

    private fun openWizard() {
        startActivity(Intent(this, WizardActivity::class.java))
    }

    private fun showInstructions() {
        AlertDialog.Builder(this)
            .setTitle(R.string.instructions_title)
            .setMessage(R.string.instructions)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun updateStatus() {
        findViewById<TextView>(R.id.tvOverlayStatus).text = statusText(Permission.OVERLAY)
        findViewById<TextView>(R.id.tvUsageStatus).text = statusText(Permission.USAGE)
        findViewById<TextView>(R.id.tvNotificationStatus).text = statusText(Permission.NOTIFICATIONS)
        findViewById<TextView>(R.id.tvBatteryStatus).text = statusText(Permission.BATTERY)
        findViewById<TextView>(R.id.tvAdminStatus).text = statusText(Permission.ADMIN)
        findViewById<View>(R.id.missing_permissions).visibility =
            if (Permission.missingRequired(this)) View.VISIBLE else View.GONE

        findViewById<TextView>(R.id.tvServiceStatus).text =
            getString(R.string.status_service) + ": " +
            if (LockService.isRunning) getString(R.string.yes) else getString(R.string.no)

        val sw = findViewById<Switch>(R.id.swEnabled)
        val enabled = Prefs.isEnabled(this)
        if (sw.isChecked != enabled) {
            sw.setOnCheckedChangeListener(null)
            sw.isChecked = enabled
            sw.setOnCheckedChangeListener(enabledListener)
        }
    }

    private fun statusText(permission: Permission): String =
        getString(if (permission.isGranted(this)) R.string.wizard_granted else R.string.wizard_not_granted)

    private fun yesNo(value: Boolean): String =
        if (value) getString(R.string.yes) else getString(R.string.no)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
