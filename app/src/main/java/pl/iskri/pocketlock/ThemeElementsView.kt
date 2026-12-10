package pl.iskri.pocketlock

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PorterDuff
import android.graphics.Rect
import android.os.BatteryManager
import android.text.format.DateFormat
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.TextView
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ThemeElementsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private var elements: List<ThemeElement> = emptyList()
    private var animator: ValueAnimator? = null
    private val ticker = object : Runnable {
        override fun run() {
            refreshTexts()
            postDelayed(this, TICK_MS)
        }
    }

    init {
        isClickable = false
        isFocusable = false
    }

    fun configure(elements: List<ThemeElement>) {
        if (elements == this.elements) return
        this.elements = elements
        removeAllViews()
        for (element in elements) addView(if (element.isImage) imageView(element) else textView(element))
        refreshTexts()
        applyMotion(0f)
        updateAnimator()
    }

    private fun textView(element: ThemeElement) = TextView(context).apply {
        tag = element.id
        includeFontPadding = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, element.size)
        setTextColor(element.color)
        typeface = ThemeFonts.typeface(context, element.font, element.bold)
        if (element.shadow) setShadowLayer(dp(4f), 0f, dp(1f), SHADOW)
    }

    private fun imageView(element: ThemeElement) = ImageView(context).apply {
        tag = element.id
        scaleType = ImageView.ScaleType.FIT_CENTER
        adjustViewBounds = true
        val heightPx = dp(element.size).toInt().coerceAtLeast(1)
        val bitmap = element.image.takeIf { it.isNotEmpty() }
            ?.let { ThemeImages.decode(LockTheme.assetFile(context, it), heightPx) }
        if (bitmap != null) setImageBitmap(bitmap) else setImageResource(R.drawable.ic_launcher_foreground)
        if (element.tint) setColorFilter(element.color, PorterDuff.Mode.SRC_IN)
        if (element.shadow) elevation = dp(4f)
    }

    fun elementAt(x: Float, y: Float): Long? {
        val hit = Rect()
        for (i in childCount - 1 downTo 0) {
            val child = getChildAt(i)
            child.getHitRect(hit)
            hit.inset(-dp(12f).toInt(), -dp(12f).toInt())
            if (hit.contains(x.toInt(), y.toInt())) return child.tag as Long
        }
        return null
    }

    fun boundsOf(id: Long): Rect? {
        val child = childFor(id) ?: return null
        return Rect(child.left, child.top, child.right, child.bottom)
    }

    private fun childFor(id: Long): View? = (0 until childCount).map { getChildAt(it) }.firstOrNull { it.tag == id }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(ticker)
        post(ticker)
        updateAnimator()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    private fun updateAnimator() {
        val wanted = isAttachedToWindow && elements.any { it.animation != ThemeElement.ANIM_NONE }
        if (!wanted) {
            animator?.cancel()
            animator = null
            return
        }
        if (animator != null) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = MOTION_PERIOD_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { applyMotion(it.animatedValue as Float) }
            start()
        }
    }

    private fun applyMotion(phase: Float) {
        val t = phase * 2 * PI
        elements.forEachIndexed { index, element ->
            val view = getChildAt(index) ?: return@forEachIndexed
            var rotation = element.rotation
            var alpha = element.alpha
            var scale = 1f
            var dx = 0f
            var dy = 0f
            when (element.animation) {
                ThemeElement.ANIM_FLOAT -> dy = -dp(8f) * sin(t).toFloat()
                ThemeElement.ANIM_PULSE -> scale = 1f + 0.06f * sin(t).toFloat()
                ThemeElement.ANIM_FADE -> alpha *= 0.35f + 0.65f * (0.5f + 0.5f * cos(t).toFloat())
                ThemeElement.ANIM_SPIN -> rotation += phase * 360f
                ThemeElement.ANIM_SWING -> rotation += 10f * sin(t).toFloat()
                ThemeElement.ANIM_SHAKE -> {
                    val window = phase / 0.15f
                    if (window <= 1f) dx = dp(6f) * sin(window * PI * 6).toFloat() * (1f - window)
                }
            }
            view.rotation = rotation
            view.alpha = alpha
            view.scaleX = scale
            view.scaleY = scale
            view.translationX = dx
            view.translationY = dy
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val unbounded = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        elements.forEachIndexed { index, element ->
            val child = getChildAt(index) ?: return@forEachIndexed
            if (element.isImage) {
                val h = dp(element.size).toInt().coerceAtLeast(1)
                val drawable = (child as ImageView).drawable
                val ratio = drawable?.let { if (it.intrinsicHeight > 0) it.intrinsicWidth / it.intrinsicHeight.toFloat() else 1f } ?: 1f
                child.measure(
                    MeasureSpec.makeMeasureSpec((h * ratio).toInt().coerceAtLeast(1), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
                )
            } else {
                child.measure(unbounded, unbounded)
            }
        }
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val h = b - t
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val element = elements.getOrNull(i) ?: continue
            val left = (element.x * w).toInt() - child.measuredWidth / 2
            val top = (element.y * h).toInt() - child.measuredHeight / 2
            child.layout(left, top, left + child.measuredWidth, top + child.measuredHeight)
        }
    }

    private fun refreshTexts() {
        val now = Date()
        var battery: Pair<Int, Boolean>? = null
        elements.forEachIndexed { index, element ->
            val view = getChildAt(index) as? TextView ?: return@forEachIndexed
            val text = when (element.type) {
                ThemeElement.TYPE_CLOCK -> DateFormat.format(element.format.ifBlank { defaultClockFormat() }, now)
                ThemeElement.TYPE_DATE -> DateFormat.format(element.format.ifBlank { DEFAULT_DATE }, now)
                ThemeElement.TYPE_BATTERY -> {
                    val (level, charging) = battery ?: batteryState().also { battery = it }
                    element.format.ifBlank { DEFAULT_BATTERY }
                        .replace("{level}", level.toString())
                        .replace("{charging}", if (charging) "⚡" else "")
                }
                else -> element.text.ifBlank { context.getString(R.string.theme_text_placeholder) }
            }.toString()
            if (view.text.toString() != text) view.text = text
        }
    }

    private fun defaultClockFormat() =
        when (Prefs.topBarClockFormat(context)) {
            Prefs.CLOCK_FORMAT_24 -> "HH:mm"
            Prefs.CLOCK_FORMAT_12 -> "h:mm"
            else -> if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        }

    private fun batteryState(): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return 0 to false
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, 0)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return (level * 100 / scale) to charging
    }

    private fun dp(value: Float) = value * resources.displayMetrics.density

    companion object {
        private const val TICK_MS = 1000L
        private const val MOTION_PERIOD_MS = 3000L
        private const val SHADOW = 0x99000000.toInt()
        private val DEFAULT_DATE = if (Locale.getDefault().language == "en") "EEEE, MMMM d" else "EEEE, d MMMM"
        private const val DEFAULT_BATTERY = "{charging}{level}%"
    }
}
