package pl.iskri.pocketlock

import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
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
    private val permissionButtons = listOf(
        R.id.btnOverlay to Permission.OVERLAY,
        R.id.btnUsage to Permission.USAGE,
        R.id.btnNotification to Permission.NOTIFICATIONS,
        R.id.btnBattery to Permission.BATTERY,
        R.id.btnAdmin to Permission.ADMIN
    )
    private lateinit var hintBar: HintBarView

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
        window.decorView.postDelayed({ updateStatus() }, 300)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.applyTopBarDefaultsAfterUpdate(this)
        setContentView(R.layout.activity_setup)

        findViewById<ImageButton>(R.id.btnInfo).setOnClickListener { showInstructions() }

        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }
        }

        findViewById<Button>(R.id.btnUsage).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } catch (_: Exception) {
            }
        }

        findViewById<Button>(R.id.btnSystemLock).setOnClickListener {
            Prefs.clearSystemKeyguardSeen(this)
            Toast.makeText(this, R.string.system_lock_how, Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }

        findViewById<Button>(R.id.btnNotification).setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }

        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
        findViewById<Button>(R.id.btnScreenLock).setOnClickListener { SystemScreenLock.open(this) }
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

        val styleSpinner = findViewById<Spinner>(R.id.spButtonStyle)
        val styles = ButtonStyle.entries
        styleSpinner.adapter =
            ArrayAdapter(this, R.layout.spinner_item, styles.map { it.label }).apply {
                setDropDownViewResource(R.layout.spinner_dropdown_item)
            }
        styleSpinner.setSelection(styles.indexOf(Prefs.buttonStyle(this)))
        styleSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                Prefs.setButtonStyle(this@SetupActivity, styles[position])
                hintBar.invalidate()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }

        hintBar = HintBarView.attach(this, listOf(
            HintBarView.hint(ControllerButton.A, getString(R.string.hint_select)),
            HintBarView.hint(ControllerButton.B, getString(R.string.hint_exit)),
            HintBarView.hint(ControllerButton.X, getString(R.string.hint_lock_toggle)),
            HintBarView.hint(ControllerButton.Y, getString(R.string.btn_permissions))
        ))
        Dpad.install(this, findViewById(R.id.swEnabled))

        val openPermissions = intent.getBooleanExtra(EXTRA_PERMISSIONS, false)
        if (openPermissions) showPermissions(true)

        if (savedInstanceState == null && !openPermissions && !Prefs.isWizardDone(this)) {
            if (Permission.missingRequired(this)) openWizard() else Prefs.setWizardDone(this, true)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_PERMISSIONS, false)) showPermissions(true)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_X -> findViewById<Switch>(R.id.swEnabled).toggle()
            KeyEvent.KEYCODE_BUTTON_Y -> showPermissions(!showingPermissions)
            else -> return super.onKeyDown(keyCode, event)
        }
        return true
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
        val overlay = Settings.canDrawOverlays(this)
        val notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        val battery = power.isIgnoringBatteryOptimizations(packageName)

        findViewById<TextView>(R.id.tvOverlayStatus).text =
            getString(R.string.status_overlay) + ": " + yesNo(overlay)
        findViewById<TextView>(R.id.tvSystemLockStatus).text =
            getString(R.string.status_system_lock) + ": " + systemLockStatus()
        findViewById<TextView>(R.id.tvUsageStatus).text =
            getString(R.string.status_usage_access) + ": " + yesNo(hasUsageAccess())
        findViewById<TextView>(R.id.tvNotificationStatus).text =
            getString(R.string.status_notifications) + ": " + yesNo(notifications)
        findViewById<TextView>(R.id.tvBatteryStatus).text =
            getString(R.string.status_battery) + ": " + yesNo(battery)

        findViewById<TextView>(R.id.tvAdminStatus).text =
            getString(R.string.status_device_admin) + ": " +
            yesNo(ScreenTimeout.isAdminActive(this))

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

    // Android has no public API telling "None" from others, so this relies on what LockService saw on the last wake
    private fun systemLockStatus(): String {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (km.isDeviceSecure) return getString(R.string.no)
        val seen = Prefs.systemKeyguardSeen(this) ?: return getString(R.string.system_lock_unknown)
        return yesNo(!seen)
    }

    private fun yesNo(value: Boolean): String =
        if (value) getString(R.string.yes) else getString(R.string.no)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val EXTRA_PERMISSIONS = "permissions"

        fun permissionsIntent(context: Context): Intent =
            Intent(context, SetupActivity::class.java)
                .putExtra(EXTRA_PERMISSIONS, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
