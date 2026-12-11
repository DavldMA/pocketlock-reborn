package pl.iskri.pocketlock

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout

class SecondaryCovers(
    private val context: Context,
    private val onKey: (KeyEvent) -> Unit,
    private val onMotion: (MotionEvent) -> Unit,
    private val onTap: () -> Unit
) : LockOverlayView.Mirror {

    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val covers = HashMap<Int, Pair<WindowManager, Cover>>()
    private val mains = mutableListOf<LockOverlayView>()
    private var active = false
    private var mode = SecondScreenMode.OFF
    private var promptScreen = PromptScreen.MAIN
    private var lastFilled = 0
    private val handler = Handler(Looper.getMainLooper())
    private var pendingHide: Runnable? = null

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            displayManager.getDisplay(displayId)?.let(::cover)
            updateMains()
        }

        override fun onDisplayRemoved(displayId: Int) {
            covers.remove(displayId)?.let { (wm, view) -> remove(wm, view) }
            updateMains()
        }

        override fun onDisplayChanged(displayId: Int) {}
    }

    fun show() {
        if (pendingHide != null) hide()
        if (active) return
        active = true
        mode = DualScreen.secondMode(context)
        promptScreen = DualScreen.promptScreen(context)
        lastFilled = 0
        displayManager.displays.forEach(::cover)
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
    }

    fun exitAndHide() {
        if (!active || pendingHide != null) return
        val duration = Prefs.animationDuration(context).toLong()
        playExit()
        covers.values.forEach { (_, cover) -> if (cover.lockView == null) cover.animate().alpha(0f).setDuration(duration) }
        pendingHide = Runnable { hide() }.also { handler.postDelayed(it, duration + EXIT_SLACK_MS) }
    }

    fun hide() {
        pendingHide?.let(handler::removeCallbacks)
        pendingHide = null
        if (!active) return
        active = false
        displayManager.unregisterDisplayListener(listener)
        covers.values.forEach { (wm, view) -> remove(wm, view) }
        covers.clear()
        mains.forEach { it.mirror = null }
        mains.clear()
    }

    fun attachMain(view: LockOverlayView) {
        if (!active || view in mains) return
        mains += view
        view.mirror = this
        updateMains()
    }

    fun detachMain(view: LockOverlayView) {
        if (mains.remove(view)) view.mirror = null
    }

    fun playExit() {
        followers().forEach { it.playExitAnimation {} }
    }

    private fun followers(): List<LockOverlayView> = covers.values.mapNotNull { it.second.lockView }

    private fun updateMains() {
        val promptElsewhere = promptScreen == PromptScreen.SECOND && followers().isNotEmpty()
        mains.forEach { it.showsPrompt = !promptElsewhere }
    }

    override fun followFilled(filled: Int) {
        lastFilled = filled
        followers().forEach { it.followFilled(filled) }
    }

    override fun followPress() = followers().forEach { it.followRipple() }

    override fun followLeaveHome() = followers().forEach { it.followLeaveHome() }

    override fun followShake() = followers().forEach { it.followShake() }

    override fun followReset() = followers().forEach { it.resetPresses() }

    private fun cover(display: Display) {
        if (!active || display.displayId == Display.DEFAULT_DISPLAY || display.displayId in covers) return
        if (display.flags and Display.FLAG_PRIVATE != 0) return
        try {
            val displayContext = context.createDisplayContext(display)
            val windowContext = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                displayContext.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            } else {
                displayContext
            }
            val wm = windowContext.getSystemService(WindowManager::class.java)
            val viewContext = DualScreen.mainScaled(windowContext, display)
            val lockView = themedView(viewContext)
            val view = Cover(viewContext, lockView, onKey, onMotion, onTap)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    or WindowManager.LayoutParams.FLAG_FULLSCREEN,
                if (lockView == null) PixelFormat.OPAQUE else PixelFormat.TRANSLUCENT
            ).apply {
                setTitle("PocketLock cover")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) setFitInsetsTypes(0)
            }
            wm.addView(view, params)
            covers[display.displayId] = wm to view
            Log.i(TAG, "covered display ${display.displayId}")
        } catch (t: Throwable) {
            Log.w(TAG, "could not cover display ${display.displayId}", t)
        }
    }

    private fun themedView(viewContext: Context): LockOverlayView? {
        val screen = when (mode) {
            SecondScreenMode.OFF -> return null
            SecondScreenMode.SAME -> ThemeScreen.MAIN
            SecondScreenMode.OWN -> ThemeScreen.SECOND
        }
        val themed = ScreenContext(viewContext, screen)
        val view = LayoutInflater.from(themed).inflate(R.layout.activity_lock, null) as LockOverlayView
        view.interactive = false
        view.following = true
        view.showsPrompt = promptScreen != PromptScreen.MAIN
        view.applyAppearance()
        view.followFilled(lastFilled)
        return view
    }

    private fun remove(wm: WindowManager, view: View) {
        try {
            wm.removeView(view)
        } catch (_: Exception) {
        }
    }

    // The second screen can hold the input focus, so its cover must take the keys the lock needs
    private class Cover(
        context: Context,
        val lockView: LockOverlayView?,
        private val onKey: (KeyEvent) -> Unit,
        private val onMotion: (MotionEvent) -> Unit,
        private val onTap: () -> Unit
    ) : FrameLayout(context) {
        init {
            if (lockView == null) setBackgroundColor(Color.BLACK)
            else addView(lockView, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            descendantFocusability = FOCUS_BLOCK_DESCENDANTS
            isFocusable = true
            isFocusableInTouchMode = true
            // Holding focus would make the framework paint its focus highlight over the whole screen
            defaultFocusHighlightEnabled = false
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            requestFocus()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) windowInsetsController?.let {
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                it.hide(WindowInsets.Type.systemBars())
            }
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            onKey(event)
            return true
        }

        override fun onGenericMotionEvent(event: MotionEvent): Boolean {
            onMotion(event)
            return true
        }

        override fun onInterceptTouchEvent(event: MotionEvent): Boolean = true

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (lockView != null && event.actionMasked == MotionEvent.ACTION_DOWN) onTap()
            return true
        }
    }

    companion object {
        private const val TAG = "PocketLock"
        private const val EXIT_SLACK_MS = 100L
    }
}
