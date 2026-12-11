package pl.iskri.pocketlock

import android.app.Activity
import android.app.Presentation
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout

class EditorStage(
    private val activity: Activity,
    private val inline: FrameLayout,
    private val onTouch: View.OnTouchListener,
    private val onChanged: () -> Unit
) {

    private val displayManager = activity.getSystemService(DisplayManager::class.java)
    private var stage: Stage? = null
    private var started = false
    private var content: List<View> = emptyList()

    val host: FrameLayout get() = stage?.host ?: inline
    val presented: Boolean get() = stage != null

    private val listener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = update()
        override fun onDisplayRemoved(displayId: Int) = update()
        override fun onDisplayChanged(displayId: Int) {}
    }

    fun secondDisplay(): Display? = DualScreen.extraDisplays(activity).let { displays ->
        displays.firstOrNull { it.flags and Display.FLAG_PRESENTATION != 0 } ?: displays.firstOrNull()
    }

    fun setContent(views: List<View>) {
        content = views
        mount(host)
    }

    fun start() {
        if (started) return
        started = true
        displayManager.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        update()
    }

    fun stop() {
        if (!started) return
        started = false
        displayManager.unregisterDisplayListener(listener)
        update()
    }

    private fun update() {
        val display = secondDisplay()?.takeIf { started }
        if (display?.displayId == stage?.display?.displayId) return
        stage?.let {
            stage = null
            mount(inline)
            it.dismiss()
        }
        if (display != null) {
            val next = Stage(display)
            try {
                next.show()
                stage = next
                mount(next.host)
            } catch (e: WindowManager.InvalidDisplayException) {
                Log.w(TAG, "no presentation on display ${display.displayId}", e)
            }
        }
        if (!activity.isFinishing) onChanged()
    }

    private fun mount(target: FrameLayout) {
        for (view in content) {
            (view.parent as? ViewGroup)?.removeView(view)
            target.addView(view)
        }
    }

    private inner class Stage(display: Display) : Presentation(activity, display) {

        val host = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            setOnTouchListener(onTouch)
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            setContentView(host)
            window?.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window?.setDecorFitsSystemWindows(false)
                window?.insetsController?.hide(WindowInsets.Type.systemBars())
            }
        }

        // The top screen can take the input focus; the editor's controls live on the main screen
        override fun dispatchKeyEvent(event: KeyEvent): Boolean = activity.dispatchKeyEvent(event)

        override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean = activity.dispatchGenericMotionEvent(event)
    }

    companion object {
        private const val TAG = "PocketLock"
    }
}
