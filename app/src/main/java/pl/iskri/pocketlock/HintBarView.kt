package pl.iskri.pocketlock

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import kotlin.math.ceil

class HintBarView(context: Context, private var chips: List<List<HintPart>>) : View(context) {

    private val density = resources.displayMetrics.density
    private val painter = BadgePainter(density).apply {
        scale = 1.6f
        gapBadgeToText = 5f
    }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xE6FFFFFF.toInt()
        textSize = 15 * resources.displayMetrics.scaledDensity
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.LEFT
    }
    private val area = RectF()

    init {
        setBackgroundColor(0xF20C1014.toInt())
    }

    fun setChips(updated: List<List<HintPart>>) {
        if (updated != chips) {
            chips = updated
            invalidate()
        }
    }

    fun setLabel(button: ControllerButton, label: String) {
        val updated = chips.map { parts ->
            if (parts.firstOrNull() == HintPart.Badge(button)) hint(button, label) else parts
        }
        if (updated != chips) {
            chips = updated
            invalidate()
        }
    }

    fun followFocus(root: View, fallback: String, label: (View) -> String?) {
        root.viewTreeObserver.addOnGlobalFocusChangeListener { _, focused ->
            setLabel(ControllerButton.A, focused?.let(label) ?: fallback)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = ceil(painter.chipHeight + 16 * density).toInt()
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), height)
    }

    override fun onDraw(canvas: Canvas) {
        painter.style = Prefs.buttonStyle(context)
        area.set(0f, 0f, width.toFloat(), height.toFloat())
        painter.drawChipRow(canvas, chips, area, text, 0x14FFFFFF, 0x2EFFFFFF)
    }

    companion object {
        fun attach(activity: Activity, chips: List<List<HintPart>>): HintBarView {
            val content = activity.findViewById<FrameLayout>(android.R.id.content)
            val page = content.getChildAt(0)
            val bar = HintBarView(activity, chips)
            content.addView(bar, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ))
            val basePadding = page.paddingBottom
            bar.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
                if (bottom - top != oldBottom - oldTop) {
                    page.setPadding(page.paddingLeft, page.paddingTop, page.paddingRight, basePadding + bottom - top)
                }
            }
            return bar
        }

        fun hint(button: ControllerButton, text: String): List<HintPart> =
            listOf(HintPart.Badge(button), HintPart.Text(text))
    }
}
