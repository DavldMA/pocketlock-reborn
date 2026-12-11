package pl.iskri.pocketlock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import java.util.Calendar

class AnalogClockView(context: Context) : View(context) {

    private var sizePx = 200f
    private var time: Calendar = Calendar.getInstance()
    private val hand = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val face = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    fun configure(sizePx: Float, color: Int, faceColor: Int, shadow: Boolean) {
        this.sizePx = sizePx.coerceAtLeast(8f)
        hand.color = color
        face.color = faceColor
        accent.color = 0xFFFF5A4F.toInt()
        if (shadow) hand.setShadowLayer(sizePx * 0.02f, 0f, sizePx * 0.01f, 0x99000000.toInt()) else hand.clearShadowLayer()
        requestLayout()
        invalidate()
    }

    fun setTime(now: Calendar) {
        time = now
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(sizePx.toInt(), sizePx.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val r = sizePx / 2f
        canvas.translate(r, r)
        canvas.drawCircle(0f, 0f, r * 0.98f, face)
        for (i in 0 until 60) {
            val major = i % 5 == 0
            hand.strokeWidth = r * (if (major) 0.045f else 0.018f)
            canvas.drawLine(0f, -r * 0.92f, 0f, -r * (if (major) 0.78f else 0.86f), hand)
            canvas.rotate(6f)
        }
        val second = time.get(Calendar.SECOND)
        val minute = time.get(Calendar.MINUTE) + second / 60f
        val hour = time.get(Calendar.HOUR) + minute / 60f
        drawHand(canvas, hour * 30f, r * 0.5f, r * 0.08f, hand)
        drawHand(canvas, minute * 6f, r * 0.74f, r * 0.055f, hand)
        drawHand(canvas, second * 6f, r * 0.82f, r * 0.02f, accent)
        canvas.drawCircle(0f, 0f, r * 0.06f, accent)
    }

    private fun drawHand(canvas: Canvas, degrees: Float, length: Float, width: Float, paint: Paint) {
        paint.strokeWidth = width
        canvas.save()
        canvas.rotate(degrees)
        canvas.drawLine(0f, length * 0.15f, 0f, -length, paint)
        canvas.restore()
    }
}

class ProgressView(context: Context) : View(context) {

    private var style = ThemeElement.BAR_LINE
    private var lengthPx = 200f
    private var thicknessPx = 20f
    private var value = 0f
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val track = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    fun configure(style: String, lengthPx: Float, thicknessPx: Float, color: Int, trackColor: Int) {
        this.style = style
        this.lengthPx = lengthPx.coerceAtLeast(8f)
        this.thicknessPx = thicknessPx.coerceAtLeast(1f)
        fill.color = color
        track.color = trackColor
        requestLayout()
        invalidate()
    }

    fun setValue(progress: Float) {
        val next = progress.coerceIn(0f, 1f)
        if (next == value) return
        value = next
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        when (style) {
            ThemeElement.BAR_RING -> setMeasuredDimension(lengthPx.toInt(), lengthPx.toInt())
            ThemeElement.BAR_CELLS -> setMeasuredDimension((lengthPx + thicknessPx * 0.6f).toInt(), (thicknessPx * 2f).toInt())
            else -> setMeasuredDimension(lengthPx.toInt(), thicknessPx.toInt().coerceAtLeast(1))
        }
    }

    override fun onDraw(canvas: Canvas) {
        when (style) {
            ThemeElement.BAR_RING -> drawRing(canvas)
            ThemeElement.BAR_CELLS -> drawCells(canvas)
            ThemeElement.BAR_DOTS -> drawDots(canvas)
            else -> drawLine(canvas)
        }
    }

    private fun drawLine(canvas: Canvas) {
        val r = thicknessPx / 2f
        box.set(0f, 0f, lengthPx, thicknessPx)
        canvas.drawRoundRect(box, r, r, track)
        if (value <= 0f) return
        box.right = (lengthPx * value).coerceAtLeast(thicknessPx)
        canvas.drawRoundRect(box, r, r, fill)
    }

    private fun drawRing(canvas: Canvas) {
        val stroke = thicknessPx.coerceAtMost(lengthPx / 3f)
        val inset = stroke / 2f
        box.set(inset, inset, lengthPx - inset, lengthPx - inset)
        for (paint in listOf(track, fill)) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            paint.strokeCap = Paint.Cap.ROUND
        }
        canvas.drawArc(box, 0f, 360f, false, track)
        if (value > 0f) canvas.drawArc(box, -90f, 360f * value, false, fill)
        track.style = Paint.Style.FILL
        fill.style = Paint.Style.FILL
    }

    private fun drawCells(canvas: Canvas) {
        val h = thicknessPx * 2f
        val border = (thicknessPx * 0.18f).coerceAtLeast(1.5f)
        val body = lengthPx
        track.style = Paint.Style.STROKE
        track.strokeWidth = border
        box.set(border / 2f, border / 2f, body - border / 2f, h - border / 2f)
        canvas.drawRoundRect(box, border * 2, border * 2, track)
        track.style = Paint.Style.FILL
        canvas.drawRect(body, h * 0.3f, body + thicknessPx * 0.6f, h * 0.7f, track)
        val gap = border * 1.5f
        val cellW = (body - 2 * border - gap * (CELLS + 1)) / CELLS
        val lit = (value * CELLS + 0.0001f).toInt().let { if (value > 0f) it.coerceAtLeast(1) else 0 }
        for (i in 0 until lit) {
            val left = border + gap + i * (cellW + gap)
            canvas.drawRect(left, border + gap, left + cellW, h - border - gap, fill)
        }
    }

    private fun drawDots(canvas: Canvas) {
        val spacing = lengthPx / CELLS
        val r = (thicknessPx / 2f).coerceAtMost(spacing * 0.45f)
        val lit = (value * CELLS + 0.5f).toInt()
        for (i in 0 until CELLS) canvas.drawCircle(spacing * (i + 0.5f), thicknessPx / 2f, r, if (i < lit) fill else track)
    }

    companion object {
        private const val CELLS = 10
    }
}
