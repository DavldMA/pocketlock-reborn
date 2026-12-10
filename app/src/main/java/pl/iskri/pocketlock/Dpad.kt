package pl.iskri.pocketlock

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView

object Dpad {

    fun install(activity: Activity, initialFocus: View? = null) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val density = activity.resources.displayMetrics.density
        root.viewTreeObserver.addOnGlobalLayoutListener { addRings(root, density) }
        addRings(root, density)
        root.post {
            if (activity.currentFocus == null) {
                (initialFocus ?: firstFocusable(root))?.requestFocusFromTouch()
            }
        }
    }

    private fun addRings(view: View, density: Float) {
        if (view.isFocusable && view !is ScrollView && view.getTag(R.id.dpad_ring) == null) {
            view.setTag(R.id.dpad_ring, true)
            view.foreground = ring(density)
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) addRings(view.getChildAt(i), density)
    }

    private fun ring(density: Float): StateListDrawable {
        val focused = GradientDrawable().apply {
            cornerRadius = 8 * density
            setColor(0x1FFFFFFF)
            setStroke((2.5f * density).toInt(), 0xFFFFFFFF.toInt())
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(), null)
        }
    }

    private fun firstFocusable(view: View): View? {
        if (view.visibility != View.VISIBLE) return null
        if (view.isFocusable && view.isEnabled && view !is ScrollView) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) {
            firstFocusable(view.getChildAt(i))?.let { return it }
        }
        return null
    }
}
