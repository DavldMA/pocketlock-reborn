package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.View

class ThemeGuideOverlay(context: Context, private val state: State) : View(context) {

    interface State {
        val previewLeft: Float
        val previewTop: Float
        val previewScale: Float
        val screenW: Int
        val screenH: Int
        val grid: Int
        val guideX: Float?
        val guideY: Float?
        fun selection(): Rect?
    }

    private val density = resources.displayMetrics.density
    private val selection = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * density
        color = context.getColor(R.color.accent)
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }
    private val gridPaint = Paint().apply {
        strokeWidth = density
        color = 0x33FFFFFF
    }
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1.5f * density
        color = context.getColor(R.color.warning)
    }

    override fun onDraw(canvas: Canvas) {
        val left = state.previewLeft
        val top = state.previewTop
        val scale = state.previewScale
        val w = state.screenW * scale
        val h = state.screenH * scale
        val grid = state.grid
        if (grid > 0) {
            for (k in 1 until grid) {
                canvas.drawLine(left + w * k / grid, top, left + w * k / grid, top + h, gridPaint)
                canvas.drawLine(left, top + h * k / grid, left + w, top + h * k / grid, gridPaint)
            }
        }
        state.guideX?.let { canvas.drawLine(left + w * it, top, left + w * it, top + h, guidePaint) }
        state.guideY?.let { canvas.drawLine(left, top + h * it, left + w, top + h * it, guidePaint) }
        val rect = state.selection() ?: return
        val pad = 6 * density
        canvas.drawRoundRect(
            RectF(rect.left * scale + left - pad, rect.top * scale + top - pad, rect.right * scale + left + pad, rect.bottom * scale + top + pad),
            pad, pad, selection
        )
    }
}
