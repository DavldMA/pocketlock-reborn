package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.ceil

class BadgeView(context: Context, private val part: HintPart, scale: Float) : View(context) {

    private val painter = BadgePainter(resources.displayMetrics.density).apply { this.scale = scale }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        painter.style = Prefs.buttonStyle(context)
        setMeasuredDimension(
            ceil(painter.measureLine(listOf(part), text)).toInt(),
            ceil(painter.lineHeight(listOf(part))).toInt()
        )
    }

    override fun onDraw(canvas: Canvas) {
        painter.style = Prefs.buttonStyle(context)
        painter.drawLine(canvas, listOf(part), 0f, height / 2f, text)
    }
}
