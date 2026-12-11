package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup

class FlowLayout(context: Context) : ViewGroup(context) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxWidth = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var lineHeight = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0)
            val lp = child.layoutParams as MarginLayoutParams
            val w = child.measuredWidth + lp.leftMargin + lp.rightMargin
            val h = child.measuredHeight + lp.topMargin + lp.bottomMargin
            if (x > 0 && x + w > maxWidth) {
                x = 0
                y += lineHeight
                lineHeight = 0
            }
            x += w
            lineHeight = maxOf(lineHeight, h)
        }
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), y + lineHeight + paddingTop + paddingBottom)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxWidth = r - l - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var lineHeight = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val lp = child.layoutParams as MarginLayoutParams
            val w = child.measuredWidth + lp.leftMargin + lp.rightMargin
            val h = child.measuredHeight + lp.topMargin + lp.bottomMargin
            if (x > 0 && x + w > maxWidth) {
                x = 0
                y += lineHeight
                lineHeight = 0
            }
            val left = paddingLeft + x + lp.leftMargin
            val top = paddingTop + y + lp.topMargin
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
            x += w
            lineHeight = maxOf(lineHeight, h)
        }
    }

    override fun generateDefaultLayoutParams() = MarginLayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
    override fun generateLayoutParams(p: LayoutParams) = MarginLayoutParams(p)
    override fun checkLayoutParams(p: LayoutParams) = p is MarginLayoutParams
}

fun tileBackground(context: Context, selected: Boolean) = GradientDrawable().apply {
    val density = context.resources.displayMetrics.density
    cornerRadius = 10 * density
    setColor(context.getColor(if (selected) R.color.accent_tint_strong else R.color.surface_raised))
    setStroke(((if (selected) 2 else 1) * density).toInt(), context.getColor(if (selected) R.color.accent else R.color.outline))
}

class ShapeButton(context: Context, private val shape: String, selected: Boolean) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isFocusable = true
        contentDescription = shape
        background = tileBackground(context, selected)
    }

    override fun onDraw(canvas: Canvas) {
        val r = minOf(width, height) * 0.3f
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        paint.color = Color.WHITE
        paint.style = if (ThemeShapes.isStroked(shape)) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = r * 0.28f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawPath(ThemeShapes.path(shape, r), paint)
        canvas.restore()
    }
}
