package pl.iskri.pocketlock

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Animatable
import android.os.Build
import android.os.PowerManager
import android.util.AttributeSet
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.ImageView

class LockOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private lateinit var indicator: IndicatorView
    private lateinit var prompt: ConsolePromptView
    private lateinit var ripple: RippleView
    private lateinit var elements: ThemeElementsView
    private var homeShowing = false
    private var stageAnimator: ValueAnimator? = null
    private var previewStage: Float? = null
    private var theme = LockTheme()
    private var style = LockStyle.DOTS
    private var code: List<Int> = emptyList()
    private val entered = mutableListOf<Int>()
    private var presses = 0
    private var previewFilled: Int? = null
    private var followedFilled: Int? = null
    private var rejecting = false
    private var unlocked = false
    private var pendingApp: String? = null
    private var exitStarted = false
    private var exitFinished = false
    private var exitStyle: String? = null
    private var exitProgress = 0f
    private var exitCenter = 0f to 0f
    private var exitAnimator: ValueAnimator? = null
    private var exitBackground: android.graphics.drawable.Drawable? = null
    private var screenOn = true
    private val sounds = ThemeSounds(context)
    private val buttonInput = ButtonInput { keyCode, fromAxis -> onButton(keyCode, fromAxis) }

    var interactive: Boolean = true
    var following: Boolean = false
    var mirror: Mirror? = null
    var onUnlocked: (() -> Unit)? = null
    var onPress: (() -> Unit)? = null
    var showsPrompt: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            applyAppearance()
        }

    interface Mirror {
        fun followFilled(filled: Int)
        fun followPress()
        fun followLeaveHome()
        fun followShake()
        fun followReset()
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        indicator = findViewById(R.id.dots_container)
        prompt = findViewById(R.id.console_prompt)
        ripple = findViewById(R.id.ripple)
        elements = findViewById(R.id.theme_elements)
        isFocusable = true
        isFocusableInTouchMode = true
        defaultFocusHighlightEnabled = false
        applyAppearance()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        LockAppearance.apply(this, context)
        applyStage()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        screenOn = isScreenOn()
        updateBackgroundAnimation()
        if (!interactive) return
        if (Prefs.rememberPresses(context) && code.isEmpty()) {
            presses = Prefs.pressCount(context).coerceIn(0, requiredPresses())
            updateDots()
        }
        requestFocus()
        hideSystemBars()
        initSound()
    }

    override fun onDetachedFromWindow() {
        sounds.release()
        super.onDetachedFromWindow()
        updateBackgroundAnimation()
    }

    override fun onScreenStateChanged(screenState: Int) {
        super.onScreenStateChanged(screenState)
        screenOn = screenState == SCREEN_STATE_ON
        updateBackgroundAnimation()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateBackgroundAnimation()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (interactive && hasWindowFocus) {
            requestFocus()
            hideSystemBars()
        }
    }

    fun applyAppearance() {
        style = Prefs.lockStyle(context)
        theme = LockTheme.load(context)
        code = if (!interactive || hasGamepad()) Prefs.passcode(context) else emptyList()
        indicator.countOverride = code.size.takeIf { it > 0 }
        indicator.visibility = if (!showsPrompt || style.isPrompt || (!theme.indicator.visible && code.isEmpty())) View.GONE else View.VISIBLE
        prompt.configure(style, code.size)
        if (!showsPrompt) prompt.visibility = View.GONE
        if ((interactive || following) && stageAnimator == null && presses == 0 && entered.isEmpty()) homeShowing = theme.home.enabled
        LockAppearance.apply(this, context)
        updateDots()
        applyStage()
        updateBackgroundAnimation()
    }

    fun setPreviewStage(stage: Float?) {
        previewStage = stage
        applyStage()
    }

    private fun currentStage(): Float = previewStage ?: when {
        !theme.home.enabled -> 1f
        homeShowing -> 0f
        else -> stageAnimator?.animatedValue as? Float ?: 1f
    }

    private fun applyStage() {
        val stage = currentStage()
        elements.stage = stage
        val shown = if (theme.home.enabled) stage else 1f
        indicator.alpha = shown
        indicator.scaleX = 0.85f + 0.15f * shown
        indicator.scaleY = 0.85f + 0.15f * shown
        prompt.alpha = shown
        if (shown >= 1f) {
            post { updateAmbient() }
        } else {
            ripple.clear()
            ripple.stopAmbient()
        }
    }

    private fun updateAmbient() {
        val onHome = theme.home.enabled && currentStage() < 1f
        if (!theme.ripple.ambient || indicator.visibility != View.VISIBLE || onHome) {
            ripple.stopAmbient()
            return
        }
        if (indicator.width == 0) {
            indicator.addOnLayoutChangeListener(object : OnLayoutChangeListener {
                override fun onLayoutChange(v: View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
                    v.removeOnLayoutChangeListener(this)
                    updateAmbient()
                }
            })
            return
        }
        ripple.setAmbient(indicator.x + indicator.width / 2f, indicator.y + indicator.height / 2f, indicator.iconSize * AMBIENT_SCALE)
    }

    private fun leaveHome() {
        mirror?.followLeaveHome()
        homeShowing = false
        stageAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = theme.home.durationMs.toLong()
            addUpdateListener { applyStage() }
            start()
        }
    }

    private fun updateBackgroundAnimation() {
        val animatable = findViewById<ImageView>(R.id.bg_image)?.drawable as? Animatable ?: return
        if (isAttachedToWindow && screenOn && isShown) animatable.start() else animatable.stop()
    }

    fun setPreviewState(count: Int) {
        previewFilled = count
        updateDots()
    }

    fun resetPresses() {
        mirror?.followReset()
        followedFilled = followedFilled?.let { 0 }
        pendingApp = null
        presses = 0
        entered.clear()
        Prefs.setPressCount(context, 0)
        ripple.clear()
        if (theme.home.enabled && !unlocked) {
            stageAnimator?.cancel()
            stageAnimator = null
            homeShowing = true
            applyStage()
        }
        updateDots()
    }

    private fun requiredPresses() = if (code.isNotEmpty()) code.size else theme.indicator.count

    private fun hasGamepad(): Boolean = InputDevice.getDeviceIds().any { id ->
        val sources = InputDevice.getDevice(id)?.sources ?: 0
        sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
    }

    fun showSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowInsetsController?.let {
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_DEFAULT
                it.show(WindowInsets.Type.systemBars())
            }
        }
        @Suppress("DEPRECATION")
        systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
    }

    fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowInsetsController?.let {
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                it.hide(WindowInsets.Type.systemBars())
            }
        }
        @Suppress("DEPRECATION")
        systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!interactive) return super.dispatchKeyEvent(event)
        handleKeyEvent(event)
        return true
    }

    fun handleKeyEvent(event: KeyEvent) {
        if (!interactive || !isScreenOn()) return
        buttonInput.onKey(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (!interactive) return super.onGenericMotionEvent(event)
        if (isScreenOn()) buttonInput.onMotion(event)
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!interactive) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN && isScreenOn()) {
            Prefs.setLastKey(context, "screen touch")
            val touchUnlocks = Prefs.isTouchEnabled(context) || !Prefs.hasUnlockMethod(context)
            pendingApp = if (code.isEmpty() && !unlocked && touchUnlocks) elements.appAt(event.x, event.y) else null
            onTap(event.x, event.y)
        }
        return true
    }

    private fun onButton(keyCode: Int, fromAxis: Boolean) {
        pendingApp = null
        val trigger = fromAxis &&
            (keyCode == KeyEvent.KEYCODE_BUTTON_L2 || keyCode == KeyEvent.KEYCODE_BUTTON_R2)
        if (trigger) {
            Prefs.setLastKey(context, "trigger ${ButtonMap.shortName(keyCode)}")
        } else {
            Prefs.setLastKey(context, "keyCode=$keyCode (${KeyEvent.keyCodeToString(keyCode)})")
            Prefs.captureButton(context, keyCode)
        }
        if (homeShowing) {
            leaveHome()
            pressFeedback(null)
            return
        }
        when {
            code.isNotEmpty() -> enterCodeKey(keyCode)
            style.isPrompt -> when {
                keyCode in style.unlockKeys -> registerPress(unlockNow = true)
                ButtonMap.isCodeKey(keyCode) -> prompt.shake()
            }
            trigger -> if (Prefs.isTriggersEnabled(context) || !Prefs.hasUnlockMethod(context)) {
                registerPress()
            }
            Prefs.isButtonAllowed(context, keyCode) -> registerPress()
        }
    }

    private fun onTap(x: Float, y: Float) {
        if (homeShowing) {
            leaveHome()
            pressFeedback(x to y)
            return
        }
        when {
            code.isNotEmpty() -> shake()
            style.isPrompt -> if (Prefs.isTouchEnabled(context) || !hasGamepad()) {
                registerPress(unlockNow = true, touch = x to y)
            }
            Prefs.isTouchEnabled(context) || !Prefs.hasUnlockMethod(context) -> registerPress(touch = x to y)
        }
    }

    private fun enterCodeKey(keyCode: Int) {
        if (rejecting || unlocked || !ButtonMap.isCodeKey(keyCode)) return
        entered += keyCode
        updateDots()
        pressFeedback(null)
        if (entered.size < code.size) return
        if (ButtonMap.codeMatches(entered, code)) {
            unlock()
        } else {
            rejectCode()
        }
    }

    private fun rejectCode() {
        rejecting = true
        if (Prefs.isVibrationEnabled(context)) {
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
        if (Prefs.isSoundEnabled(context)) ThemeSounds.playOnce(context, theme.sounds.wrong)
        shake()
        postDelayed({
            entered.clear()
            rejecting = false
            updateDots()
        }, REJECT_RESET_MS)
    }

    private fun shake() {
        mirror?.followShake()
        if (style.isPrompt) {
            prompt.shake()
            return
        }
        val base = indicator.translationX
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ConsolePromptView.SHAKE_MS
            addUpdateListener {
                indicator.translationX =
                    base + ConsolePromptView.shakeOffset(it.animatedFraction, dp(14f))
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    indicator.translationX = base
                }
            })
        }.start()
    }

    private fun isScreenOn(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isInteractive
    }

    fun playExitAnimation(onEnd: () -> Unit) {
        if (exitStarted) return
        exitStarted = true
        if (DISABLE_EXIT_ANIMATION) {
            // TEST BUILD: no animation - the overlay disappears instantly.
            alpha = 0f
            finishExit(onEnd)
            return
        }
        // Fallback in case an animator's end action is never delivered (e.g. the window is
        // removed mid-animation).
        val duration = Prefs.animationDuration(context).toLong()
        postDelayed({ finishExit(onEnd) }, duration + FALLBACK_EXTRA_MS)
        runExit(Prefs.animationType(context), duration) {
            alpha = 0f
            // Let the final (invisible) frame be drawn before the window is removed.
            postOnAnimation { finishExit(onEnd) }
        }
    }

    fun previewExit() {
        if (exitStyle != null) return
        runExit(Prefs.animationType(context), Prefs.animationDuration(context).toLong()) {
            postDelayed(::resetExit, PREVIEW_HOLD_MS)
        }
    }

    private fun runExit(style: String, duration: Long, done: () -> Unit) {
        exitBackground = background
        background = null
        exitCenter = exitOrigin()
        exitStyle = style
        exitAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            this.duration = duration
            addUpdateListener {
                exitProgress = it.animatedValue as Float
                alpha = ExitAnimations.alpha(style, exitProgress)
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (exitStyle != null) done()
                }
            })
            start()
        }
    }

    private fun resetExit() {
        exitAnimator?.cancel()
        exitAnimator = null
        exitStyle = null
        exitProgress = 0f
        alpha = 1f
        background = exitBackground
        invalidate()
    }

    private fun exitOrigin(): Pair<Float, Float> =
        if (indicator.visibility == View.VISIBLE && indicator.width > 0) {
            indicator.x + indicator.width / 2f to indicator.y + indicator.height / 2f
        } else {
            Prefs.dotCenterX(context) * width to Prefs.dotCenterY(context) * height
        }

    override fun dispatchDraw(canvas: Canvas) {
        val style = exitStyle ?: return super.dispatchDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        ExitAnimations.draw(canvas, style, exitProgress, w, h, exitCenter.first, exitCenter.second) {
            if (exitBackground != null) it.drawRect(0f, 0f, w, h, ExitAnimations.BACKDROP)
            super.dispatchDraw(it)
        }
    }

    private fun finishExit(onEnd: () -> Unit) {
        if (exitFinished) return
        exitFinished = true
        onEnd()
    }

    private fun registerPress(unlockNow: Boolean = false, touch: Pair<Float, Float>? = null) {
        if (!interactive || unlocked) return
        val required = requiredPresses()
        if (presses < required) presses++
        if (Prefs.rememberPresses(context)) {
            Prefs.setPressCount(context, presses)
        }
        updateDots()
        pressFeedback(touch)
        if (unlockNow || presses >= required) unlock()
    }

    private fun pressFeedback(touch: Pair<Float, Float>?) {
        onPress?.invoke()
        mirror?.followPress()
        if (Prefs.isVibrationEnabled(context)) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (Prefs.isSoundEnabled(context)) sounds.playPress()
        rippleFrom(touch)
    }

    fun rippleFrom(touch: Pair<Float, Float>?) {
        val filled = (previewFilled ?: followedFilled ?: if (code.isNotEmpty()) entered.size else presses).coerceAtLeast(1)
        val (x, y) = when (theme.ripple.origin) {
            RippleTheme.ORIGIN_BOTTOM -> width / 2f to height * BOTTOM_ORIGIN
            RippleTheme.ORIGIN_CENTER -> width / 2f to height / 2f
            RippleTheme.ORIGIN_PRESS -> touch ?: indicatorOrigin(filled - 1)
            else -> indicatorOrigin(filled - 1)
        }
        ripple.ripple(x, y)
    }

    private fun indicatorOrigin(index: Int): Pair<Float, Float> = when {
        style.isPrompt -> width / 2f to height / 2f
        indicator.visibility != View.VISIBLE -> Prefs.dotCenterX(context) * width to Prefs.dotCenterY(context) * height
        else -> indicator.centerOf(index)
    }

    private fun openApp(app: String) {
        val launch = context.packageManager.getLaunchIntentForPackage(app) ?: return
        try {
            context.startActivity(launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    private fun unlock() {
        unlocked = true
        if (Prefs.isSoundEnabled(context)) ThemeSounds.playOnce(context, theme.sounds.unlock)
        onUnlocked?.invoke()
        pendingApp?.let(::openApp)
        pendingApp = null
    }

    private fun initSound() {
        sounds.load(theme.sounds.press)
    }

    fun followFilled(filled: Int) {
        followedFilled = filled
        updateDots()
    }

    fun followLeaveHome() {
        if (homeShowing) leaveHome()
    }

    fun followRipple() = rippleFrom(null)

    fun followShake() = shake()

    fun tapFromOtherScreen() {
        if (!interactive || !isScreenOn()) return
        Prefs.setLastKey(context, "second screen touch")
        pendingApp = null
        onTap(width / 2f, height / 2f)
    }

    private fun updateDots() {
        val filled = previewFilled ?: followedFilled ?: if (code.isNotEmpty()) entered.size else presses
        mirror?.followFilled(filled)
        prompt.setEntered(filled)
        indicator.setFilled(filled, previewFilled == null)
        elements.setPresses(filled, requiredPresses())
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    companion object {
        private const val BOTTOM_ORIGIN = 0.9f
        private const val AMBIENT_SCALE = 1.5f
        private const val PREVIEW_HOLD_MS = 450L
        private const val FALLBACK_EXTRA_MS = 200L
        private const val REJECT_RESET_MS = 420L

        // TEST BUILD switch: when true, the unlock has no slide animation at all.
        const val DISABLE_EXIT_ANIMATION = false
    }
}
