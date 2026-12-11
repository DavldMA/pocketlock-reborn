package pl.iskri.pocketlock

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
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
    private class PermissionRow(val row: Int, val status: Int, val button: Int, val permission: Permission)

    private val permissionRows = listOf(
        PermissionRow(R.id.rowOverlay, R.id.tvOverlayStatus, R.id.btnOverlay, Permission.OVERLAY),
        PermissionRow(R.id.rowUsage, R.id.tvUsageStatus, R.id.btnUsage, Permission.USAGE),
        PermissionRow(R.id.rowNotification, R.id.tvNotificationStatus, R.id.btnNotification, Permission.NOTIFICATIONS),
        PermissionRow(R.id.rowBattery, R.id.tvBatteryStatus, R.id.btnBattery, Permission.BATTERY),
        PermissionRow(R.id.rowAdmin, R.id.tvAdminStatus, R.id.btnAdmin, Permission.ADMIN)
    )
    private val navItems = intArrayOf(R.id.btnThemeEditor, R.id.btnButtons, R.id.btnPasscode, R.id.btnPermissions)
    private var lastNavFocus: View? = null
    private var lastContentFocus: View? = null
    private lateinit var screens: SetupScreens
    private lateinit var hintBar: HintBarView

    // Values of the "Screen off after" spinner, in seconds; 0 means "never".
    private val screenTimeoutValues = intArrayOf(5, 10, 15, 30, 60, 120, 0)
    private val lockDelayValues = intArrayOf(0, 5, 15, 30, 60, 120, 300, 600)

    private val animationValues = ExitAnimations.ALL.map { it.first }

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

        for (item in permissionRows) {
            findViewById<Button>(item.button).setOnClickListener {
                item.permission.open(this)
                it.postDelayed({ updateStatus() }, 300)
            }
        }
        findViewById<Button>(R.id.btnScreenLock).setOnClickListener { SystemScreenLock.open(this) }
        findViewById<Button>(R.id.btnRunWizard).setOnClickListener { openWizard() }
        findViewById<Button>(R.id.btnOpenWizard).setOnClickListener { openWizard() }
        findViewById<Button>(R.id.btnPermissions).setOnClickListener { showPermissions(true) }

        findViewById<Switch>(R.id.swEnabled).setOnCheckedChangeListener(enabledListener)

        findViewById<Button>(R.id.btnThemeEditor).setOnClickListener {
            startActivity(Intent(this, ThemeEditorActivity::class.java))
        }

        findViewById<Button>(R.id.btnButtons).setOnClickListener {
            startActivity(Intent(this, ButtonsActivity::class.java))
        }

        findViewById<Button>(R.id.btnPasscode).setOnClickListener {
            startActivity(Intent(this, PasscodeActivity::class.java))
        }

        val cbSound = findViewById<CompoundButton>(R.id.cbSound)
        cbSound.isChecked = Prefs.isSoundEnabled(this)
        cbSound.setOnCheckedChangeListener { _, checked -> Prefs.setSoundEnabled(this, checked) }

        val cbVibration = findViewById<CompoundButton>(R.id.cbVibration)
        cbVibration.isChecked = Prefs.isVibrationEnabled(this)
        cbVibration.setOnCheckedChangeListener { _, checked ->
            Prefs.setVibrationEnabled(this, checked)
        }

        val cbTouch = findViewById<CompoundButton>(R.id.cbTouch)
        cbTouch.isChecked = Prefs.isTouchEnabled(this)
        cbTouch.setOnCheckedChangeListener { _, checked ->
            Prefs.setTouchEnabled(this, checked)
        }

        val cbTriggers = findViewById<CompoundButton>(R.id.cbTriggers)
        cbTriggers.isChecked = Prefs.isTriggersEnabled(this)
        cbTriggers.setOnCheckedChangeListener { _, checked ->
            Prefs.setTriggersEnabled(this, checked)
        }

        val cbRememberPresses = findViewById<CompoundButton>(R.id.cbRememberPresses)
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

        val lockDelaySpinner = findViewById<Spinner>(R.id.spLockDelay)
        lockDelaySpinner.adapter = ArrayAdapter(
            this,
            R.layout.spinner_item,
            lockDelayValues.map { seconds ->
                when {
                    seconds <= 0 -> getString(R.string.lock_delay_immediately)
                    seconds < 60 -> getString(R.string.screen_timeout_seconds, seconds)
                    else -> getString(R.string.screen_timeout_minutes, seconds / 60)
                }
            }
        ).apply { setDropDownViewResource(R.layout.spinner_dropdown_item) }
        lockDelaySpinner.setSelection(lockDelayValues.indexOf(Prefs.lockDelaySeconds(this)).coerceAtLeast(0))
        lockDelaySpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                Prefs.setLockDelaySeconds(this@SetupActivity, lockDelayValues[position])
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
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
        val animationLabels = ExitAnimations.ALL.map { getString(it.second) }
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
        var shownDuration = if (durationIndex >= 0) durationIndex else animationDurationValues.indexOf(350)
        durationSpinner.setSelection(shownDuration)
        durationSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (position == shownDuration) return
                shownDuration = position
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
                    dp(24) + gestureBottom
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
        hintBar.followFocus(window.decorView, getString(R.string.hint_select)) { view ->
            if (view.id in navItems) getString(R.string.hint_open) else SettingsRows.actionLabel(view)
        }
        window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener { _, focused ->
            when {
                focused == null -> Unit
                isInside(focused, R.id.setup_scroll) -> lastContentFocus = focused
                isInside(focused, R.id.nav_scroll) -> lastNavFocus = focused
            }
        }
        screens = SetupScreens(this)
        SettingsRows.bind(findViewById(android.R.id.content))
        Dpad.install(this, findViewById(R.id.rowEnabled))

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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val focused = currentFocus
            val target = when {
                focused == null -> null
                event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && isInside(focused, R.id.nav_scroll) ->
                    lastContentFocus
                event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT && isInside(focused, R.id.setup_scroll) ->
                    lastNavFocus
                else -> null
            }
            if (target != null && target.isShown && target.requestFocus()) return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun isInside(view: View, ancestorId: Int): Boolean {
        var parent = view.parent
        while (parent is View) {
            if (parent.id == ancestorId) return true
            parent = parent.parent
        }
        return false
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

    override fun onStart() {
        super.onStart()
        screens.start()
    }

    override fun onStop() {
        screens.stop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
        window.decorView.postDelayed({ updateStatus() }, 500)
    }

    private fun showPermissions(show: Boolean) {
        showingPermissions = show
        findViewById<View>(R.id.tab_permissions).visibility = if (show) View.VISIBLE else View.GONE
        findViewById<View>(R.id.tab_options).visibility = if (show) View.GONE else View.VISIBLE
        findViewById<ScrollView>(R.id.setup_scroll).scrollTo(0, 0)
        findViewById<View>(R.id.btnPermissions).isActivated = show
        hintBar.setLabel(ControllerButton.B, getString(if (show) R.string.hint_back else R.string.hint_exit))
        hintBar.setLabel(ControllerButton.Y, getString(if (show) R.string.hint_settings else R.string.btn_permissions))
        findViewById<View>(if (show) R.id.rowOverlay else R.id.btnPermissions).requestFocus()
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
        permissionRows.forEach(::showStatus)
        val lock = SystemScreenLock.state(this)
        findViewById<TextView>(R.id.tvScreenLockStatus).apply {
            setText(lock.textRes)
            setTextColor(getColor(lock.colorRes))
        }
        val missing = Permission.missingRequired(this)
        findViewById<View>(R.id.missing_permissions).visibility = if (missing) View.VISIBLE else View.GONE
        findViewById<View>(R.id.rowTouch).nextFocusUpId = if (missing) R.id.btnOpenWizard else R.id.rowTouch

        findViewById<Button>(R.id.btnPasscode).text = navWithStatus(
            R.string.btn_passcode,
            if (Prefs.hasPasscode(this)) R.string.passcode_setup_status_on else R.string.passcode_setup_status_off
        )

        val enabled = Prefs.isEnabled(this)
        findViewById<TextView>(R.id.tvServiceStatus).setText(
            when {
                !enabled -> R.string.service_off
                LockService.isRunning -> R.string.service_active
                else -> R.string.service_not_running
            }
        )
        findViewById<View>(R.id.rowEnabled).isActivated = enabled

        val sw = findViewById<Switch>(R.id.swEnabled)
        if (sw.isChecked != enabled) {
            sw.setOnCheckedChangeListener(null)
            sw.isChecked = enabled
            sw.setOnCheckedChangeListener(enabledListener)
        }
    }

    private fun showStatus(item: PermissionRow) {
        val granted = item.permission.isGranted(this)
        findViewById<View>(item.row).isActivated = !granted
        findViewById<TextView>(item.status).apply {
            setText(if (granted) R.string.wizard_granted else R.string.wizard_not_granted)
            setTextColor(getColor(if (granted) R.color.accent else R.color.warning))
        }
        findViewById<Button>(item.button).apply {
            setText(item.permission.actionLabel(this@SetupActivity))
            (if (granted) ButtonLook.TONAL else ButtonLook.WARNING).applyTo(this)
        }
    }

    private fun navWithStatus(label: Int, status: Int): CharSequence {
        val title = getString(label)
        return SpannableString("$title  ${getString(status)}").apply {
            setSpan(ForegroundColorSpan(getColor(R.color.text_tertiary)), title.length, length, 0)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    companion object {
        private const val EXTRA_PERMISSIONS = "permissions"

        fun permissionsIntent(context: Context): Intent =
            Intent(context, SetupActivity::class.java)
                .putExtra(EXTRA_PERMISSIONS, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
