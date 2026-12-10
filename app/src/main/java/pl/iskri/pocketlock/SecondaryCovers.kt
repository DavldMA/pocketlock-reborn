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
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

class SecondaryCovers(
    private val context: Context,
    private val onKey: (KeyEvent) -> Unit,
    private val onMotion: (MotionEvent) -> Unit
) {

    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private val covers = HashMap<Int, Pair<WindowManager, View>>()
    private var active = false

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            displayManager.getDisplay(displayId)?.let(::cover)
        }

        override fun onDisplayRemoved(displayId: Int) {
            covers.remove(displayId)?.let { (wm, view) -> remove(wm, view) }
        }

        override fun onDisplayChanged(displayId: Int) {}
    }

    fun show() {
        if (active) return
        active = true
        displayManager.displays.forEach(::cover)
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
    }

    fun hide() {
        if (!active) return
        active = false
        displayManager.unregisterDisplayListener(listener)
        covers.values.forEach { (wm, view) -> remove(wm, view) }
        covers.clear()
    }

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
            val view = Cover(windowContext, onKey, onMotion)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    or WindowManager.LayoutParams.FLAG_FULLSCREEN,
                PixelFormat.OPAQUE
            ).apply { setTitle("PocketLock cover") }
            wm.addView(view, params)
            covers[display.displayId] = wm to view
            Log.i(TAG, "covered display ${display.displayId}")
        } catch (t: Throwable) {
            Log.w(TAG, "could not cover display ${display.displayId}", t)
        }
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
        private val onKey: (KeyEvent) -> Unit,
        private val onMotion: (MotionEvent) -> Unit
    ) : View(context) {
        init {
            setBackgroundColor(Color.BLACK)
            isFocusable = true
            isFocusableInTouchMode = true
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            requestFocus()
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            onKey(event)
            return true
        }

        override fun onGenericMotionEvent(event: MotionEvent): Boolean {
            onMotion(event)
            return true
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean = true
    }

    companion object {
        private const val TAG = "PocketLock"
    }
}
