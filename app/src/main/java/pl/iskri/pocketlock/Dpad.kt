package pl.iskri.pocketlock

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ScrollView
import kotlin.math.min

object Dpad {

    private const val FOCUS_GROW_DP = 3f
    private const val MAX_FOCUS_SCALE = 1.05f
    private const val SCROLL_MARGIN_DP = 56f

    fun install(activity: Activity, initialFocus: View? = null) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val density = activity.resources.displayMetrics.density
        root.viewTreeObserver.addOnGlobalLayoutListener { decorate(root, density) }
        root.viewTreeObserver.addOnGlobalFocusChangeListener { old, new ->
            old?.let { scaleTo(it, 1f) }
            new?.takeIf { it !is ScrollView && it.width > 0 }?.let {
                scaleTo(it, 1f + min(MAX_FOCUS_SCALE - 1f, 2 * FOCUS_GROW_DP * density / it.width))
            }
        }
        decorate(root, density)
        root.post {
            if (activity.currentFocus == null) {
                (initialFocus ?: firstFocusable(root))?.requestFocusFromTouch()
            }
        }
    }

    private fun scaleTo(view: View, scale: Float) {
        view.animate().scaleX(scale).scaleY(scale).setDuration(120)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    private fun decorate(view: View, density: Float) {
        if (view.getTag(R.id.dpad_ring) == null) {
            if (view is ScrollView) {
                view.setTag(R.id.dpad_ring, true)
                // ScrollView keeps the focused child this far from the edges only while a
                // vertical fading edge is enabled, so the fade doubles as the scroll margin.
                view.isVerticalFadingEdgeEnabled = true
                view.setFadingEdgeLength((SCROLL_MARGIN_DP * density).toInt())
            } else if (view.isFocusable) {
                view.setTag(R.id.dpad_ring, true)
                if (view.foreground == null) view.foreground = view.context.getDrawable(R.drawable.focus_ring)
            }
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) decorate(view.getChildAt(i), density)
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
