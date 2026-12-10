package pl.iskri.pocketlock

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.PowerManager
import android.os.SystemClock
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import kotlin.math.PI
import kotlin.math.sin

class ConsolePromptView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var style = LockStyle.WII
    private var codeLength = 0
    private var entered = 0
    private var centerX = 0.5f
    private var centerY = 0.5f
    private var scale = 1f
    private var shakeOffset = 0f
    private var screenOn = true

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyphTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }
    private val pipPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun configure(style: LockStyle, codeLength: Int) {
        this.style = style
        this.codeLength = codeLength
        centerX = Prefs.dotCenterX(context)
        centerY = Prefs.dotCenterY(context)
        scale = Prefs.dotScale(context) / DEFAULT_DOT_SCALE
        val retro = style == LockStyle.ARCADE || style == LockStyle.GAMEBOY
        textPaint.typeface = when {
            retro -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            style == LockStyle.WII -> Typeface.create("sans-serif", Typeface.NORMAL)
            else -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        textPaint.letterSpacing = if (retro) 0.12f else 0.01f
        textPaint.textSize = dp(if (retro) 30f else 24f) * scale
        textPaint.color = textColor()
        textPaint.setShadowLayer(dp(6f), 0f, dp(1f), 0x99000000.toInt())
        visibility = if (style.isPrompt) VISIBLE else GONE
        invalidate()
    }

    fun setEntered(count: Int) {
        entered = count
        invalidate()
    }

    fun shake() {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SHAKE_MS
            addUpdateListener {
                shakeOffset = shakeOffset(it.animatedFraction, dp(14f))
                invalidate()
            }
        }.start()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        screenOn = (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
    }

    override fun onScreenStateChanged(screenState: Int) {
        super.onScreenStateChanged(screenState)
        screenOn = screenState == SCREEN_STATE_ON
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (!style.isPrompt) return
        val cx = centerX * width + shakeOffset
        val cy = centerY * height
        if (codeLength > 0) {
            drawCodeEntry(canvas, cx, cy)
            return
        }
        val period = periodMs()
        val phase = (SystemClock.uptimeMillis() % period).toFloat() / period
        when (style) {
            LockStyle.WII -> {
                textPaint.alpha = (255 * (0.4f + 0.6f * breathe(phase))).toInt()
                drawInline(canvas, cx, cy, R.string.prompt_to_continue) { gx, r ->
                    glyphPaint.style = Paint.Style.STROKE
                    glyphPaint.strokeWidth = r * 0.14f
                    glyphPaint.color = WHITE
                    glyphPaint.alpha = textPaint.alpha
                    canvas.drawCircle(gx, cy, r, glyphPaint)
                    drawLetter(canvas, "A", gx, cy, r, WHITE, textPaint.alpha)
                }
            }
            LockStyle.XBOX -> {
                textPaint.alpha = 255
                drawInline(canvas, cx, cy, R.string.prompt_to_start) { gx, r ->
                    glyphPaint.style = Paint.Style.STROKE
                    glyphPaint.strokeWidth = r * 0.1f
                    glyphPaint.color = XBOX_GREEN
                    glyphPaint.alpha = (110 * (1f - phase)).toInt()
                    canvas.drawCircle(gx, cy, r * (1f + 0.7f * phase), glyphPaint)
                    glyphPaint.style = Paint.Style.FILL
                    glyphPaint.alpha = 255
                    canvas.drawCircle(gx, cy, r, glyphPaint)
                    drawLetter(canvas, "A", gx, cy, r, XBOX_INK, 255)
                }
            }
            LockStyle.PLAYSTATION -> {
                textPaint.alpha = (255 * (0.55f + 0.45f * breathe(phase))).toInt()
                drawInline(canvas, cx, cy, R.string.prompt_to_continue) { gx, r ->
                    glyphPaint.style = Paint.Style.FILL
                    glyphPaint.color = PS_BODY
                    canvas.drawCircle(gx, cy, r, glyphPaint)
                    glyphPaint.style = Paint.Style.STROKE
                    glyphPaint.strokeWidth = r * 0.08f
                    glyphPaint.color = PS_RIM
                    canvas.drawCircle(gx, cy, r, glyphPaint)
                    glyphPaint.color = PS_CROSS
                    glyphPaint.strokeWidth = r * 0.17f
                    glyphPaint.strokeCap = Paint.Cap.ROUND
                    val arm = r * 0.42f
                    canvas.drawLine(gx - arm, cy - arm, gx + arm, cy + arm, glyphPaint)
                    canvas.drawLine(gx - arm, cy + arm, gx + arm, cy - arm, glyphPaint)
                }
            }
            LockStyle.ARCADE, LockStyle.GAMEBOY -> {
                if (phase < BLINK_VISIBLE_FRACTION) {
                    drawRetroText(canvas, context.getString(R.string.prompt_press_start), cx, cy)
                }
            }
            LockStyle.DOTS -> Unit
        }
        scheduleFrame(period, phase)
    }

    private fun scheduleFrame(period: Long, phase: Float) {
        if (!screenOn || !isShown) return
        if (style == LockStyle.ARCADE || style == LockStyle.GAMEBOY) {
            val toggleAt = if (phase < BLINK_VISIBLE_FRACTION) BLINK_VISIBLE_FRACTION else 1f
            postInvalidateDelayed(((toggleAt - phase) * period).toLong().coerceAtLeast(16L))
        } else {
            postInvalidateOnAnimation()
        }
    }

    private fun drawInline(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        suffixRes: Int,
        glyph: (centerX: Float, radius: Float) -> Unit
    ) {
        val prefix = context.getString(R.string.prompt_press)
        val suffix = context.getString(suffixRes)
        val radius = textPaint.textSize * 0.66f
        val gap = textPaint.textSize * 0.38f
        val prefixW = textPaint.measureText(prefix)
        val total = prefixW + gap * 2 + radius * 2 + textPaint.measureText(suffix)
        val left = cx - total / 2f
        val baseline = baselineFor(cy)
        canvas.drawText(prefix, left, baseline, textPaint)
        glyph(left + prefixW + gap + radius, radius)
        canvas.drawText(suffix, left + prefixW + gap * 2 + radius * 2, baseline, textPaint)
    }

    private fun drawLetter(
        canvas: Canvas,
        letter: String,
        x: Float,
        cy: Float,
        radius: Float,
        color: Int,
        alpha: Int
    ) {
        glyphTextPaint.color = color
        glyphTextPaint.alpha = alpha
        glyphTextPaint.textSize = radius * 1.2f
        val metrics = glyphTextPaint.fontMetrics
        canvas.drawText(letter, x, cy - (metrics.ascent + metrics.descent) / 2f, glyphTextPaint)
    }

    private fun drawRetroText(canvas: Canvas, text: String, cx: Float, cy: Float) {
        val width = textPaint.measureText(text)
        val baseline = baselineFor(cy)
        val shadow = if (style == LockStyle.GAMEBOY) GB_DARK else ARCADE_SHADOW
        val offset = dp(3f) * scale
        textPaint.alpha = 255
        textPaint.color = shadow
        canvas.drawText(text, cx - width / 2f + offset, baseline + offset, textPaint)
        textPaint.color = textColor()
        canvas.drawText(text, cx - width / 2f, baseline, textPaint)
    }

    private fun drawCodeEntry(canvas: Canvas, cx: Float, cy: Float) {
        val retro = style == LockStyle.ARCADE || style == LockStyle.GAMEBOY
        val label = context.getString(
            if (retro) R.string.prompt_enter_code_retro else R.string.prompt_enter_code
        )
        if (retro) {
            drawRetroText(canvas, label, cx, cy)
        } else {
            textPaint.alpha = 255
            val width = textPaint.measureText(label)
            canvas.drawText(label, cx - width / 2f, baselineFor(cy), textPaint)
        }
        val pipRadius = dp(5f) * scale
        val step = dp(18f) * scale
        val y = cy + textPaint.textSize * 1.3f
        val start = cx - step * (codeLength - 1) / 2f
        pipPaint.color = textColor()
        pipPaint.strokeWidth = dp(1.5f) * scale
        for (i in 0 until codeLength) {
            val filled = i < entered
            pipPaint.style = if (filled) Paint.Style.FILL else Paint.Style.STROKE
            pipPaint.alpha = if (filled) 255 else 140
            canvas.drawCircle(start + step * i, y, pipRadius, pipPaint)
        }
    }

    private fun baselineFor(cy: Float): Float {
        val metrics = textPaint.fontMetrics
        return cy - (metrics.ascent + metrics.descent) / 2f
    }

    private fun breathe(phase: Float): Float = (1f - kotlin.math.cos(phase * 2f * PI.toFloat())) / 2f

    private fun periodMs(): Long = when (style) {
        LockStyle.WII -> 2400L
        LockStyle.XBOX -> 2000L
        LockStyle.PLAYSTATION -> 3000L
        LockStyle.GAMEBOY -> 1300L
        else -> 1000L
    }

    private fun textColor(): Int = when (style) {
        LockStyle.ARCADE -> ARCADE_YELLOW
        LockStyle.GAMEBOY -> GB_LIGHT
        else -> WHITE
    }

    private fun dp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    companion object {
        const val SHAKE_MS = 380L

        fun shakeOffset(fraction: Float, amplitude: Float): Float =
            sin(fraction * PI.toFloat() * 6f) * (1f - fraction) * amplitude

        private const val DEFAULT_DOT_SCALE = 1.2f
        private const val BLINK_VISIBLE_FRACTION = 0.62f
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val XBOX_GREEN = 0xFF5DC21E.toInt()
        private const val XBOX_INK = 0xFF0E1A0B.toInt()
        private const val PS_BODY = 0xFF1C1E24.toInt()
        private const val PS_RIM = 0xFF8E97A6.toInt()
        private const val PS_CROSS = 0xFF7FB3F0.toInt()
        private const val ARCADE_YELLOW = 0xFFFFD23F.toInt()
        private const val ARCADE_SHADOW = 0xFFE4002B.toInt()
        private const val GB_LIGHT = 0xFF9BBC0F.toInt()
        private const val GB_DARK = 0xFF306230.toInt()
    }
}
