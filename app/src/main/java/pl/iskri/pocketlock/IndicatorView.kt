package pl.iskri.pocketlock

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

class IndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var theme = IndicatorTheme()
    private var activeColor = 0xFFFFFFFF.toInt()
    private var inactiveColor = 0x55FFFFFF
    private var itemSize = 0f
    private var margin = 0f
    private var filled = 0
    private var pressStarts = LongArray(theme.count)
    private var positions = FloatArray(0)
    private var layoutW = 1f
    private var layoutH = 1f
    private var idlePhase = 0f
    private var idleAnimator: ValueAnimator? = null
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bitmaps = HashMap<String, Bitmap?>()
    private val bounds = RectF()
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val slots get() = if (theme.single) 1 else theme.count

    var countOverride: Int? = null

    val iconSize: Float get() = itemSize

    fun configure(base: IndicatorTheme, active: Int, inactive: Int, sizePx: Float, marginPx: Float) {
        val theme = countOverride?.let { base.copy(count = it) } ?: base
        val resized = theme.count != this.theme.count || theme.layout != this.theme.layout || theme.single != this.theme.single ||
            sizePx != itemSize || marginPx != margin
        if (theme != this.theme) bitmaps.clear()
        this.theme = theme
        activeColor = active
        inactiveColor = inactive
        itemSize = sizePx
        margin = marginPx
        if (pressStarts.size != theme.count) pressStarts = LongArray(theme.count)
        filled = filled.coerceAtMost(theme.count)
        computePositions()
        updateIdleAnimation()
        if (resized) requestLayout()
        invalidate()
    }

    fun setFilled(count: Int, animate: Boolean) {
        val target = count.coerceIn(0, theme.count)
        if (animate && target > filled) {
            val now = System.currentTimeMillis()
            for (i in filled until target) pressStarts[i] = now
        }
        filled = target
        invalidate()
    }

    fun centerOf(index: Int): Pair<Float, Float> {
        val i = index.coerceIn(0, slots - 1)
        if (positions.size < 2 * (i + 1)) return x + width / 2f to y + height / 2f
        return x + positions[2 * i] to y + positions[2 * i + 1]
    }

    private fun computePositions() {
        val n = slots
        val cell = itemSize + 2 * margin
        val raw = FloatArray(2 * n)
        for (i in 0 until n) {
            var px: Float
            var py: Float
            when (theme.layout) {
                IndicatorTheme.LAYOUT_COLUMN -> {
                    px = 0f
                    py = i * cell
                }
                IndicatorTheme.LAYOUT_GRID -> {
                    val columns = ceil(sqrt(n.toDouble())).toInt().coerceAtLeast(1)
                    px = (i % columns) * cell
                    py = (i / columns) * cell
                }
                IndicatorTheme.LAYOUT_ARC -> {
                    if (n == 1) {
                        px = 0f
                        py = 0f
                    } else {
                        val span = PI * 0.75
                        val radius = (n - 1) * cell / span
                        val angle = -span / 2 + i * span / (n - 1)
                        px = (radius * sin(angle)).toFloat()
                        py = (radius * (1 - cos(angle))).toFloat()
                    }
                }
                IndicatorTheme.LAYOUT_CIRCLE -> {
                    if (n == 1) {
                        px = 0f
                        py = 0f
                    } else {
                        val radius = maxOf(cell * n / (2 * PI), cell * 0.75)
                        val angle = 2 * PI * i / n - PI / 2
                        px = (radius * cos(angle)).toFloat()
                        py = (radius * sin(angle)).toFloat()
                    }
                }
                else -> {
                    px = i * cell
                    py = 0f
                }
            }
            raw[2 * i] = px
            raw[2 * i + 1] = py
        }
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (i in 0 until n) {
            minX = minOf(minX, raw[2 * i]); maxX = maxOf(maxX, raw[2 * i])
            minY = minOf(minY, raw[2 * i + 1]); maxY = maxOf(maxY, raw[2 * i + 1])
        }
        val pad = maxOf(cell / 2f, itemSize * if (theme.single) SINGLE_HEADROOM else HEADROOM)
        for (i in 0 until n) {
            raw[2 * i] += pad - minX
            raw[2 * i + 1] += pad - minY
        }
        positions = raw
        layoutW = (maxX - minX) + 2 * pad
        layoutH = (maxY - minY) + 2 * pad
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(layoutW.toInt().coerceAtLeast(1), layoutH.toInt().coerceAtLeast(1))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateIdleAnimation()
    }

    override fun onDetachedFromWindow() {
        idleAnimator?.cancel()
        idleAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateIdleAnimation()
    }

    private fun updateIdleAnimation() {
        val wanted = theme.idleAnimation != IndicatorTheme.IDLE_NONE && isAttachedToWindow && isShown
        if (!wanted) {
            idleAnimator?.cancel()
            idleAnimator = null
            idlePhase = 0f
            return
        }
        if (idleAnimator != null) return
        idleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = IDLE_PERIOD_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                idlePhase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (itemSize <= 0f || positions.size < 2 * slots) return
        if (theme.single) {
            drawSingle(canvas)
            return
        }
        val now = System.currentTimeMillis()
        val pressMs = pressDuration(theme.pressAnimation)
        var animating = false
        val complete = filled >= theme.count
        for (i in 0 until theme.count) {
            val active = i < filled
            val icon = when {
                complete -> theme.doneIcon(i)
                active -> theme.pressedIcon(i)
                else -> theme.idleIcon(i)
            }
            val progress = ((now - pressStarts[i]) / pressMs.toFloat()).coerceIn(0f, 1f)
            val pressing = active && progress < 1f
            if (pressing) animating = true
            canvas.save()
            canvas.translate(positions[2 * i], positions[2 * i + 1])
            var alpha = applyIdle(canvas, i)
            if (pressing) alpha *= applyPress(canvas, progress)
            val base = if (active) 1f else INACTIVE_SCALE
            canvas.scale(base, base)
            val color = if (active) activeColor else inactiveColor
            drawIcon(canvas, icon, color, alpha)
            drawLabel(canvas, alpha)
            if (pressing && theme.pressAnimation == IndicatorTheme.PRESS_RING) drawRing(canvas, progress, color)
            canvas.restore()
        }
        if (animating) postInvalidateOnAnimation()
    }

    private fun drawSingle(canvas: Canvas) {
        val now = System.currentTimeMillis()
        val pressMs = pressDuration(theme.pressAnimation)
        val complete = filled >= theme.count
        val last = (0 until filled).maxOfOrNull { pressStarts[it] } ?: 0L
        val progress = ((now - last) / pressMs.toFloat()).coerceIn(0f, 1f)
        val pressing = filled > 0 && progress < 1f
        val icon = when {
            complete -> theme.doneIcon(filled - 1)
            filled > 0 -> theme.pressedIcon(filled - 1)
            else -> theme.idleIcon(0)
        }
        canvas.save()
        canvas.translate(positions[0], positions[1])
        val r = itemSize / 2f * RING_RADIUS
        stroke.strokeWidth = itemSize * 0.07f
        stroke.color = withAlpha(inactiveColor, ((inactiveColor ushr 24) * TRACK_ALPHA).toInt())
        bounds.set(-r, -r, r, r)
        canvas.drawArc(bounds, 0f, 360f, false, stroke)
        if (filled > 0) {
            stroke.color = activeColor
            val shown = if (pressing) (filled - 1 + easeOut(progress)) else filled.toFloat()
            canvas.drawArc(bounds, -90f, 360f * shown / theme.count, false, stroke)
        }
        var alpha = applyIdle(canvas, 0)
        if (pressing) alpha *= applyPress(canvas, progress)
        val color = if (filled > 0) activeColor else inactiveColor
        drawIcon(canvas, icon, color, alpha)
        drawLabel(canvas, alpha)
        if (pressing && theme.pressAnimation == IndicatorTheme.PRESS_RING) drawRing(canvas, progress, color)
        canvas.restore()
        if (pressing) postInvalidateOnAnimation()
    }

    private fun drawLabel(canvas: Canvas, alpha: Float) {
        val label = theme.label
        if (label.isEmpty()) return
        val r = itemSize / 2f
        labelPaint.textSize = r * (if (label.length == 1) 1.1f else 0.8f)
        labelPaint.color = withAlpha(theme.labelColor, ((theme.labelColor ushr 24) * alpha).toInt())
        val metrics = labelPaint.fontMetrics
        canvas.drawText(label, 0f, -(metrics.ascent + metrics.descent) / 2f, labelPaint)
    }

    private fun applyIdle(canvas: Canvas, index: Int): Float {
        val t = idlePhase * 2 * PI
        when (theme.idleAnimation) {
            IndicatorTheme.IDLE_BREATHE -> {
                val s = 1f + 0.08f * sin(t).toFloat()
                canvas.scale(s, s)
            }
            IndicatorTheme.IDLE_WAVE -> canvas.translate(0f, -itemSize * 0.15f * sin(t - index * PI / 3).toFloat())
            IndicatorTheme.IDLE_FLOAT -> canvas.translate(0f, -itemSize * 0.12f * sin(t).toFloat())
            IndicatorTheme.IDLE_SPIN -> canvas.rotate(idlePhase * 360f)
            IndicatorTheme.IDLE_SWING -> canvas.rotate(15f * sin(t - index * 0.5).toFloat())
            IndicatorTheme.IDLE_PULSE -> return 0.55f + 0.45f * (0.5f + 0.5f * cos(t).toFloat())
            IndicatorTheme.IDLE_SHIMMER -> {
                val distance = abs(idlePhase * (theme.count + 2) - index - 1)
                val glow = (1f - distance).coerceAtLeast(0f)
                val s = 1f + 0.15f * glow
                canvas.scale(s, s)
                return 0.6f + 0.4f * glow
            }
            IndicatorTheme.IDLE_JIGGLE -> {
                val window = (idlePhase - index * 0.04f) / 0.2f
                if (window in 0f..1f) canvas.rotate(12f * sin(window * PI * 4).toFloat() * (1f - window))
            }
        }
        return 1f
    }

    private fun applyPress(canvas: Canvas, p: Float): Float {
        when (theme.pressAnimation) {
            IndicatorTheme.PRESS_POP -> {
                val s = 1f + 0.45f * sin(p * PI).toFloat()
                canvas.scale(s, s)
            }
            IndicatorTheme.PRESS_POP_BOUNCE -> {
                val s = 1f + 0.7f * exp(-4f * p) * sin(p * PI * 3.5).toFloat()
                canvas.scale(s, s)
            }
            IndicatorTheme.PRESS_BOUNCE -> {
                val hop = abs(sin(p * PI * 2)).toFloat() * (1f - p)
                canvas.translate(0f, -itemSize * 0.35f * hop)
            }
            IndicatorTheme.PRESS_JELLY -> {
                val d = 0.35f * exp(-3f * p) * sin(p * PI * 4).toFloat()
                canvas.scale(1f + d, 1f - d)
            }
            IndicatorTheme.PRESS_SHAKE -> canvas.translate(itemSize * 0.25f * exp(-3f * p) * sin(p * PI * 8).toFloat(), 0f)
            IndicatorTheme.PRESS_DROP -> canvas.translate(0f, -itemSize * 0.9f * (1f - bounceOut(p)))
            IndicatorTheme.PRESS_ZOOM -> {
                val s = easeOutBack(p).coerceAtLeast(0.01f)
                canvas.scale(s, s)
            }
            IndicatorTheme.PRESS_SPIN -> canvas.rotate(360f * easeOut(p))
            IndicatorTheme.PRESS_FLIP -> canvas.scale(cos(easeOut(p) * PI * 2).toFloat().let { if (abs(it) < 0.05f) 0.05f else it }, 1f)
            IndicatorTheme.PRESS_TADA -> {
                val s = 1f + 0.25f * sin(p * PI).toFloat()
                canvas.scale(s, s)
                canvas.rotate(12f * sin(p * PI * 6).toFloat() * (1f - p))
            }
            IndicatorTheme.PRESS_HEARTBEAT -> {
                val s = 1f + 0.3f * (beat(p, 0f) + beat(p, 0.35f))
                canvas.scale(s, s)
            }
            IndicatorTheme.PRESS_FADE -> return easeOut(p)
        }
        return 1f
    }

    private fun beat(p: Float, start: Float): Float {
        val local = (p - start) / 0.3f
        return if (local in 0f..1f) sin(local * PI).toFloat() else 0f
    }

    private fun drawRing(canvas: Canvas, p: Float, color: Int) {
        val r = itemSize / 2f
        stroke.color = withAlpha(color, ((color ushr 24) * (1f - p)).toInt())
        stroke.strokeWidth = r * 0.15f
        canvas.drawCircle(0f, 0f, r * (1.1f + 0.9f * easeOut(p)), stroke)
    }

    private fun pressDuration(animation: String) = when (animation) {
        IndicatorTheme.PRESS_POP_BOUNCE, IndicatorTheme.PRESS_JELLY, IndicatorTheme.PRESS_TADA,
        IndicatorTheme.PRESS_HEARTBEAT, IndicatorTheme.PRESS_RING -> 700L
        IndicatorTheme.PRESS_DROP, IndicatorTheme.PRESS_SHAKE -> 550L
        else -> PRESS_MS
    }

    private fun easeOut(p: Float) = 1f - (1f - p) * (1f - p)

    private fun easeOutBack(p: Float): Float {
        val c1 = 1.70158f
        val q = p - 1f
        return 1f + (c1 + 1f) * q * q * q + c1 * q * q
    }

    private fun bounceOut(p: Float): Float = when {
        p < 1f / 2.75f -> 7.5625f * p * p
        p < 2f / 2.75f -> (p - 1.5f / 2.75f).let { 7.5625f * it * it + 0.75f }
        p < 2.5f / 2.75f -> (p - 2.25f / 2.75f).let { 7.5625f * it * it + 0.9375f }
        else -> (p - 2.625f / 2.75f).let { 7.5625f * it * it + 0.984375f }
    }

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    private fun drawIcon(canvas: Canvas, icon: ThemeIcon, color: Int, alpha: Float) {
        val r = itemSize / 2f
        val faded = withAlpha(color, ((color ushr 24) * alpha).toInt())
        val file = icon.imageFile
        if (file != null) {
            val bitmap = bitmap(file)
            if (bitmap != null) {
                bounds.set(-r, -r, r, r)
                fitInto(bounds, bitmap.width, bitmap.height)
                bitmapPaint.colorFilter = if (icon.tint) PorterDuffColorFilter(faded, PorterDuff.Mode.SRC_IN) else null
                bitmapPaint.alpha = if (icon.tint) (255 * alpha).toInt() else (faded ushr 24)
                canvas.drawBitmap(bitmap, null, bounds, bitmapPaint)
                return
            }
        }
        val shape = icon.source
        val path = ThemeShapes.path(shape, r)
        if (ThemeShapes.isStroked(shape)) {
            stroke.color = faded
            stroke.strokeWidth = r * 0.28f
            canvas.drawPath(path, stroke)
        } else {
            fill.color = faded
            canvas.drawPath(path, fill)
        }
    }

    private fun fitInto(box: RectF, w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val scale = minOf(box.width() / w, box.height() / h)
        val dw = w * scale / 2f
        val dh = h * scale / 2f
        box.set(-dw, -dh, dw, dh)
    }

    private fun bitmap(name: String): Bitmap? = bitmaps.getOrPut(name) {
        ThemeImages.decode(LockTheme.assetFile(context, name), (itemSize * 2).toInt().coerceAtLeast(64))
    }

    companion object {
        private const val HEADROOM = 1.1f
        private const val SINGLE_HEADROOM = 1.5f
        private const val RING_RADIUS = 1.3f
        private const val TRACK_ALPHA = 0.3f
        private const val INACTIVE_SCALE = 0.8f
        private const val PRESS_MS = 420L
        private const val IDLE_PERIOD_MS = 2400L
    }
}
