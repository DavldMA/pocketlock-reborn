package pl.iskri.pocketlock

import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.max

// drops a press echoed from the other source (key + axis) since handhelds often report both
class ButtonInput(private val onButton: (keyCode: Int, fromAxis: Boolean) -> Unit) {

    private var hatKey = 0
    private var leftDown = false
    private var rightDown = false
    private var lastCode = 0
    private var lastFromAxis = false
    private var lastAt = 0L

    fun onKey(event: KeyEvent) {
        if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount != 0) return
        emit(event.keyCode, fromAxis = false)
    }

    fun onMotion(event: MotionEvent) {
        val hat = ButtonMap.hatKey(
            event.getAxisValue(MotionEvent.AXIS_HAT_X),
            event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        )
        if (hat == null) {
            hatKey = 0
        } else if (hat != hatKey) {
            hatKey = hat
            emit(hat, fromAxis = true)
        }
        val left = max(
            abs(event.getAxisValue(MotionEvent.AXIS_LTRIGGER)),
            abs(event.getAxisValue(MotionEvent.AXIS_BRAKE))
        )
        val right = max(
            abs(event.getAxisValue(MotionEvent.AXIS_RTRIGGER)),
            abs(event.getAxisValue(MotionEvent.AXIS_GAS))
        )
        leftDown = latch(left, leftDown, KeyEvent.KEYCODE_BUTTON_L2)
        rightDown = latch(right, rightDown, KeyEvent.KEYCODE_BUTTON_R2)
    }

    private fun latch(value: Float, down: Boolean, keyCode: Int): Boolean = when {
        value > PRESS_THRESHOLD && !down -> {
            emit(keyCode, fromAxis = true)
            true
        }
        value < RELEASE_THRESHOLD -> false
        else -> down
    }

    private fun emit(keyCode: Int, fromAxis: Boolean) {
        val now = SystemClock.uptimeMillis()
        val echo = keyCode == lastCode && fromAxis != lastFromAxis && now - lastAt < ECHO_MS
        lastCode = keyCode
        lastFromAxis = fromAxis
        lastAt = now
        if (!echo) onButton(keyCode, fromAxis)
    }

    private companion object {
        const val PRESS_THRESHOLD = 0.6f
        const val RELEASE_THRESHOLD = 0.3f
        const val ECHO_MS = 150L
    }
}
