package pl.iskri.pocketlock

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Animatable
import android.media.AudioAttributes
import android.media.SoundPool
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
import android.view.animation.AccelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

class LockOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private lateinit var dotsContainer: LinearLayout
    private lateinit var prompt: ConsolePromptView
    private var dots: List<ImageView> = emptyList()
    private var style = LockStyle.DOTS
    private var code: List<Int> = emptyList()
    private val entered = mutableListOf<Int>()
    private var presses = 0
    private var previewFilled: Int? = null
    private var rejecting = false
    private var unlocked = false
    private var exitStarted = false
    private var exitFinished = false
    private var screenOn = true
    private var soundPool: SoundPool? = null
    private var pressSoundId = 0
    private var soundLoaded = false
    private val buttonInput = ButtonInput { keyCode, fromAxis -> onButton(keyCode, fromAxis) }

    var interactive: Boolean = true
    var onUnlocked: (() -> Unit)? = null
    var onPress: (() -> Unit)? = null

    override fun onFinishInflate() {
        super.onFinishInflate()
        dotsContainer = findViewById(R.id.dots_container)
        prompt = findViewById(R.id.console_prompt)
        isFocusable = true
        isFocusableInTouchMode = true
        defaultFocusHighlightEnabled = false
        applyAppearance()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        LockAppearance.apply(this, context)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        screenOn = isScreenOn()
        updateBackgroundAnimation()
        if (!interactive) return
        if (Prefs.rememberPresses(context) && code.isEmpty()) {
            presses = Prefs.pressCount(context).coerceIn(0, REQUIRED_PRESSES)
            updateDots()
        }
        requestFocus()
        hideSystemBars()
        initSound()
    }

    override fun onDetachedFromWindow() {
        soundPool?.release()
        soundPool = null
        pressSoundId = 0
        soundLoaded = false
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
        code = if (!interactive || hasGamepad()) Prefs.passcode(context) else emptyList()
        ensureDotCount(if (code.isNotEmpty()) code.size else REQUIRED_PRESSES)
        dotsContainer.visibility = if (style.isPrompt) View.GONE else View.VISIBLE
        prompt.configure(style, code.size)
        LockAppearance.apply(this, context)
        updateDots()
        updateBackgroundAnimation()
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
        presses = 0
        entered.clear()
        Prefs.setPressCount(context, 0)
        updateDots()
    }

    private fun ensureDotCount(count: Int) {
        if (dotsContainer.childCount == count) {
            dots = (0 until count).map { dotsContainer.getChildAt(it) as ImageView }
            return
        }
        dotsContainer.removeAllViews()
        dots = List(count) {
            ImageView(context).apply {
                setImageResource(R.drawable.dot)
                contentDescription = null
                dotsContainer.addView(this, LinearLayout.LayoutParams(0, 0))
            }
        }
    }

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
            onTap()
        }
        return true
    }

    private fun onButton(keyCode: Int, fromAxis: Boolean) {
        val trigger = fromAxis &&
            (keyCode == KeyEvent.KEYCODE_BUTTON_L2 || keyCode == KeyEvent.KEYCODE_BUTTON_R2)
        if (trigger) {
            Prefs.setLastKey(context, "trigger ${ButtonMap.shortName(keyCode)}")
        } else {
            Prefs.setLastKey(context, "keyCode=$keyCode (${KeyEvent.keyCodeToString(keyCode)})")
            Prefs.captureButton(context, keyCode)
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

    private fun onTap() {
        when {
            code.isNotEmpty() -> shake()
            style.isPrompt -> if (Prefs.isTouchEnabled(context) || !hasGamepad()) {
                registerPress(unlockNow = true)
            }
            Prefs.isTouchEnabled(context) || !Prefs.hasUnlockMethod(context) -> registerPress()
        }
    }

    private fun enterCodeKey(keyCode: Int) {
        if (rejecting || unlocked || !ButtonMap.isCodeKey(keyCode)) return
        entered += keyCode
        updateDots()
        pressFeedback()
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
        shake()
        postDelayed({
            entered.clear()
            rejecting = false
            updateDots()
        }, REJECT_RESET_MS)
    }

    private fun shake() {
        if (style.isPrompt) {
            prompt.shake()
            return
        }
        val base = dotsContainer.translationX
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ConsolePromptView.SHAKE_MS
            addUpdateListener {
                dotsContainer.translationX =
                    base + ConsolePromptView.shakeOffset(it.animatedFraction, dp(14f))
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    dotsContainer.translationX = base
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
        when (Prefs.animationType(context)) {
            Prefs.ANIMATION_FADE -> playFadeExit(onEnd, duration)
            Prefs.ANIMATION_ZOOM_OUT -> playZoomExit(onEnd, ZOOM_OUT_SCALE, duration)
            Prefs.ANIMATION_ZOOM_IN -> playZoomExit(onEnd, ZOOM_IN_SCALE, duration)
            Prefs.ANIMATION_FADE_SLIDE -> playFadeSlideExit(onEnd, duration)
            Prefs.ANIMATION_SLIDE_UP -> playSlideExit(onEnd, up = true, duration = duration)
            else -> playSlideExit(onEnd, up = false, duration = duration)
        }
    }

    private fun exitDistance(): Float =
        if (height > 0) height.toFloat() else resources.displayMetrics.heightPixels.toFloat()

    private fun playSlideExit(onEnd: () -> Unit, up: Boolean, duration: Long) {
        val distance = exitDistance()
        // Fade out during the last part of the slide, so that even if a final frame is drawn
        // late (busy device) it is fully transparent.
        val fadeDuration = (duration / 3).coerceAtLeast(1L)
        ObjectAnimator.ofFloat(this, "alpha", 1f, 0f).apply {
            startDelay = duration - fadeDuration
            this.duration = fadeDuration
        }.start()
        animate()
            .translationY(if (up) -distance else distance)
            .setDuration(duration)
            .setInterpolator(AccelerateInterpolator(1.7f))
            .withEndAction {
                alpha = 0f
                // Let the final (invisible) frame be drawn before the window is removed.
                postOnAnimation { finishExit(onEnd) }
            }
            .start()
    }

    private fun playFadeSlideExit(onEnd: () -> Unit, duration: Long) {
        // Fade over the whole slide instead of only its last part.
        ObjectAnimator.ofFloat(this, "alpha", 1f, 0f).apply {
            this.duration = duration
        }.start()
        animate()
            .translationY(exitDistance())
            .setDuration(duration)
            .setInterpolator(AccelerateInterpolator(1.7f))
            .withEndAction {
                alpha = 0f
                postOnAnimation { finishExit(onEnd) }
            }
            .start()
    }

    private fun playFadeExit(onEnd: () -> Unit, duration: Long) {
        animate()
            .alpha(0f)
            .setDuration(duration)
            .withEndAction { postOnAnimation { finishExit(onEnd) } }
            .start()
    }

    private fun playZoomExit(onEnd: () -> Unit, targetScale: Float, duration: Long) {
        animate()
            .scaleX(targetScale)
            .scaleY(targetScale)
            .alpha(0f)
            .setDuration(duration)
            .setInterpolator(AccelerateInterpolator(1.2f))
            .withEndAction {
                alpha = 0f
                postOnAnimation { finishExit(onEnd) }
            }
            .start()
    }

    private fun finishExit(onEnd: () -> Unit) {
        if (exitFinished) return
        exitFinished = true
        onEnd()
    }

    private fun registerPress(unlockNow: Boolean = false) {
        if (!interactive || unlocked) return
        if (presses < REQUIRED_PRESSES) presses++
        if (Prefs.rememberPresses(context)) {
            Prefs.setPressCount(context, presses)
        }
        updateDots()
        pressFeedback()
        if (unlockNow || presses >= REQUIRED_PRESSES) unlock()
    }

    private fun pressFeedback() {
        onPress?.invoke()
        if (Prefs.isVibrationEnabled(context)) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (Prefs.isSoundEnabled(context)) {
            playPressSound()
        }
    }

    private fun unlock() {
        unlocked = true
        onUnlocked?.invoke()
    }

    private fun initSound() {
        if (soundPool != null) return
        // System stream (not media): the media stream is muted while the lock is up, and the
        // press feedback must stay audible.
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val pool = SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(attributes)
            .build()
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            soundLoaded = status == 0
            Prefs.setSoundStatus(context, "status=$status sample=$sampleId")
        }
        pressSoundId = pool.load(context, R.raw.press_click, 1)
        soundPool = pool
    }

    private fun playPressSound() {
        if (!soundLoaded) return
        soundPool?.play(pressSoundId, 1f, 1f, 1, 0, 1f)
    }

    private fun updateDots() {
        val filled = previewFilled ?: if (code.isNotEmpty()) entered.size else presses
        prompt.setEntered(filled)
        val activeColor = Prefs.dotActiveColor(context)
        val inactiveColor = Prefs.dotInactiveColor(context)
        dots.forEachIndexed { index, dot ->
            val active = index < filled
            dot.imageTintList = ColorStateList.valueOf(if (active) activeColor else inactiveColor)
            dot.animate()
                .scaleX(if (active) 1f else 0.8f)
                .scaleY(if (active) 1f else 0.8f)
                .setDuration(120)
                .start()
        }
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    companion object {
        const val REQUIRED_PRESSES = 3
        private const val ZOOM_OUT_SCALE = 0.85f
        private const val ZOOM_IN_SCALE = 1.15f
        private const val FALLBACK_EXTRA_MS = 200L
        private const val REJECT_RESET_MS = 420L

        // TEST BUILD switch: when true, the unlock has no slide animation at all.
        const val DISABLE_EXIT_ANIMATION = false
    }
}
