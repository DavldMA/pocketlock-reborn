package pl.iskri.pocketlock

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.text.format.DateFormat
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import android.widget.TextView
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ThemeElementsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    private var elements: List<ThemeElement> = emptyList()
    private var hidden = BooleanArray(0)
    private var animator: ValueAnimator? = null
    private var phase = 0f
    private var presses = 0
    private var required = 0
    private var homeEnabled = false
    private val bitmaps = HashMap<String, Bitmap?>()
    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            postDelayed(this, TICK_MS)
        }
    }

    var stage: Float = 1f
        set(value) {
            field = value.coerceIn(0f, 1f)
            applyMotion()
        }

    init {
        isClickable = false
        isFocusable = false
    }

    fun configure(elements: List<ThemeElement>, home: Boolean) {
        homeEnabled = home
        if (elements == this.elements) {
            applyMotion()
            return
        }
        val files = elements.flatMap { it.images }.toSet()
        bitmaps.keys.retainAll(files)
        this.elements = elements
        hidden = BooleanArray(elements.size)
        removeAllViews()
        for (element in elements) addView(createView(element))
        refresh()
        updateAnimator()
    }

    fun setPresses(count: Int, total: Int) {
        if (count == presses && total == required) return
        presses = count
        required = total
        refresh()
    }

    private fun createView(element: ThemeElement): View = when {
        element.type == ThemeElement.TYPE_PROGRESS -> ProgressView(context).apply {
            configure(element.style, dp(element.size), dp(element.thickness), element.color, element.color2)
        }
        element.type == ThemeElement.TYPE_CLOCK && element.style == ThemeElement.CLOCK_ANALOG -> AnalogClockView(context).apply {
            configure(dp(element.size), element.color, element.color2, element.shadow)
        }
        element.isImage || element.type == ThemeElement.TYPE_SHORTCUT -> ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            if (element.tint) setColorFilter(element.color, PorterDuff.Mode.SRC_IN)
            if (element.shadow) elevation = dp(4f)
            if (element.type == ThemeElement.TYPE_SHORTCUT) setImageDrawable(appIcon(element.app))
        }
        ThemeFonts.isGlyph(element.font) -> GlyphTextView(context).apply {
            configure(element.font, sp(element.size) * GLYPH_HEIGHT, element.color, element.bold, element.shadow)
        }
        else -> TextView(context).apply {
            includeFontPadding = false
            gravity = android.view.Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, element.size)
            setTextColor(element.color)
            typeface = ThemeFonts.typeface(context, element.font, element.bold)
            if (element.shadow) setShadowLayer(dp(4f), 0f, dp(1f), SHADOW)
        }
    }.apply { tag = element.id }

    private fun appIcon(app: String) = try {
        context.packageManager.getApplicationIcon(app)
    } catch (_: Exception) {
        context.getDrawable(R.drawable.ic_launcher_foreground)
    }

    fun isShownNow(index: Int): Boolean {
        val element = elements.getOrNull(index) ?: return false
        return !hidden[index] && visibility(element) > 0f
    }

    fun elementAt(x: Float, y: Float): Long? {
        for (i in childCount - 1 downTo 0) {
            if (!isShownNow(i)) continue
            val rect = placedBounds(i) ?: continue
            rect.inset(-dp(12f), -dp(12f))
            if (rect.contains(x, y)) return elements[i].id
        }
        return null
    }

    fun appAt(x: Float, y: Float): String? {
        for (i in childCount - 1 downTo 0) {
            val element = elements[i]
            if (element.app.isEmpty() || !isShownNow(i)) continue
            val rect = placedBounds(i) ?: continue
            rect.inset(-dp(8f), -dp(8f))
            if (rect.contains(x, y)) return element.app
        }
        return null
    }

    fun boundsOf(id: Long): Rect? {
        val index = elements.indexOfFirst { it.id == id }
        val rect = placedBounds(index) ?: return null
        return Rect(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
    }

    private fun placedBounds(index: Int): RectF? {
        val child = getChildAt(index) ?: return null
        val element = elements[index]
        val (dx, dy, scale) = placement(element, child)
        val cx = (child.left + child.right) / 2f + dx
        val cy = (child.top + child.bottom) / 2f + dy
        val hw = child.width * scale / 2f
        val hh = child.height * scale / 2f
        return RectF(cx - hw, cy - hh, cx + hw, cy + hh)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        removeCallbacks(ticker)
        post(ticker)
        updateAnimator()
    }

    override fun onScreenStateChanged(screenState: Int) {
        super.onScreenStateChanged(screenState)
        removeCallbacks(ticker)
        if (screenState == SCREEN_STATE_ON) {
            post(ticker)
            animator?.resume()
        } else {
            animator?.pause()
        }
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
            phase = 0f
            applyMotion()
            return
        }
        if (animator != null) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = MOTION_PERIOD_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                applyMotion()
            }
            start()
        }
    }

    private fun visibility(element: ThemeElement): Float {
        if (!homeEnabled) return if (element.onLock) 1f else 0f
        return when (element.screen) {
            ThemeElement.SCREEN_HOME -> 1f - stage
            ThemeElement.SCREEN_LOCK -> stage
            else -> 1f
        }
    }

    private data class Placement(val dx: Float, val dy: Float, val scale: Float)

    private fun placement(element: ThemeElement, child: View): Placement {
        if (!homeEnabled || element.screen != ThemeElement.SCREEN_BOTH) return Placement(0f, 0f, 1f)
        val s = ease(stage)
        val dx = ((element.homeX ?: element.x) - element.x) * width * (1f - s)
        val dy = ((element.homeY ?: element.y) - element.y) * height * (1f - s)
        val ratio = (element.homeSize ?: element.size) / element.size
        return Placement(dx, dy, ratio + (1f - ratio) * s)
    }

    private fun applyMotion() {
        val t = phase * 2 * PI
        elements.forEachIndexed { index, element ->
            val view = getChildAt(index) ?: return@forEachIndexed
            val (px, py, pScale) = placement(element, view)
            var rotation = element.rotation
            var alpha = element.alpha
            var scale = pScale
            var dx = px
            var dy = py
            when (element.animation) {
                ThemeElement.ANIM_FLOAT -> dy -= dp(8f) * sin(t).toFloat()
                ThemeElement.ANIM_PULSE -> scale *= 1f + 0.06f * sin(t).toFloat()
                ThemeElement.ANIM_FADE -> alpha *= 0.35f + 0.65f * (0.5f + 0.5f * cos(t).toFloat())
                ThemeElement.ANIM_SPIN -> rotation += phase * 360f
                ThemeElement.ANIM_SWING -> rotation += 10f * sin(t).toFloat()
                ThemeElement.ANIM_SHAKE -> {
                    val window = phase / 0.15f
                    if (window <= 1f) dx += dp(6f) * sin(window * PI * 6).toFloat() * (1f - window)
                }
            }
            val shown = visibility(element)
            if (shown < 1f && element.screen != ThemeElement.SCREEN_BOTH) {
                val e = ease(shown)
                when (element.enter) {
                    ThemeElement.ENTER_RISE -> dy += (1f - e) * (height - view.top)
                    ThemeElement.ENTER_DROP -> dy -= (1f - e) * view.bottom
                    ThemeElement.ENTER_LEFT -> dx -= (1f - e) * view.right
                    ThemeElement.ENTER_RIGHT -> dx += (1f - e) * (width - view.left)
                    ThemeElement.ENTER_ZOOM -> {
                        scale *= e
                        alpha *= e
                    }
                    ThemeElement.ENTER_NONE -> if (shown < 0.5f) alpha = 0f
                    else -> alpha *= e
                }
                if (shown <= 0f) alpha = 0f
            }
            if (hidden.getOrElse(index) { false }) alpha = 0f
            view.rotation = rotation
            view.alpha = alpha
            view.scaleX = scale
            view.scaleY = scale
            view.translationX = dx
            view.translationY = dy
            view.visibility = if (alpha <= 0f) View.INVISIBLE else View.VISIBLE
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val unbounded = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        elements.forEachIndexed { index, element ->
            val child = getChildAt(index) ?: return@forEachIndexed
            if (child is ImageView) {
                val h = dp(element.size).toInt().coerceAtLeast(1)
                val drawable = child.drawable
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
        applyMotion()
    }

    private fun refresh() {
        if (elements.isEmpty()) return
        val live = ThemeLive.snapshot(context, presses, required, defaultClockFormat(), DEFAULT_DATE)
        val variables = if (elements.any { it.script.isNotBlank() }) live.variables() else emptyMap()
        var hiddenChanged = false
        elements.forEachIndexed { index, element ->
            val view = getChildAt(index) ?: return@forEachIndexed
            val result = element.script.takeIf { it.isNotBlank() }?.let { ThemeScript.evaluate(it, variables) }
            val hide = result.equals(ThemeScript.HIDE, ignoreCase = true)
            if (hidden[index] != hide) {
                hidden[index] = hide
                hiddenChanged = true
            }
            when (view) {
                is ProgressView -> view.setValue(live.progress(element.source))
                is AnalogClockView -> view.setTime(live.now)
                is ImageView -> if (element.isImage) showImage(view, element, result, live)
                is GlyphTextView -> view.text = text(element, result, live)
                is TextView -> text(element, result, live).let { if (view.text.toString() != it) view.text = it }
            }
        }
        if (hiddenChanged) applyMotion()
    }

    private fun text(element: ThemeElement, script: String?, live: LiveState): String {
        if (script != null && !script.equals(ThemeScript.HIDE, ignoreCase = true)) return live.format(script)
        return when (element.type) {
            ThemeElement.TYPE_CLOCK -> DateFormat.format(element.format.ifBlank { clockFormat(element) }, live.now).toString()
            ThemeElement.TYPE_DATE -> DateFormat.format(element.format.ifBlank { DEFAULT_DATE }, live.now).toString()
            ThemeElement.TYPE_BATTERY -> live.format(element.format.ifBlank { DEFAULT_BATTERY })
            else -> live.format(element.text.ifBlank { context.getString(R.string.theme_text_placeholder) })
        }
    }

    private fun clockFormat(element: ThemeElement): String {
        val base = defaultClockFormat()
        return if (element.style == ThemeElement.CLOCK_STACKED) base.replace(":", "\n") else base
    }

    private fun showImage(view: ImageView, element: ThemeElement, script: String?, live: LiveState) {
        val bitmap = if (element.source == ThemeElement.IMAGE_ALBUM_ART) {
            live.media?.art
        } else {
            val images = element.images
            val index = script?.let { result ->
                result.toIntOrNull()?.minus(1) ?: images.indexOfFirst { it.equals(result, ignoreCase = true) }.takeIf { it >= 0 }
            } ?: if (element.cycle && images.isNotEmpty()) presses % images.size else 0
            images.getOrNull(index.coerceIn(0, (images.size - 1).coerceAtLeast(0)))?.let(::bitmap)
        }
        if (view.tag2 === bitmap && view.drawable != null) return
        view.tag2 = bitmap
        if (bitmap != null) view.setImageBitmap(bitmap) else view.setImageResource(R.drawable.ic_launcher_foreground)
        requestLayout()
    }

    private var ImageView.tag2: Any?
        get() = getTag(R.id.theme_elements)
        set(value) = setTag(R.id.theme_elements, value)

    private fun bitmap(name: String): Bitmap? = bitmaps.getOrPut(name) {
        ThemeImages.decode(LockTheme.assetFile(context, name), dp(ThemeElement.MAX_SIZE).toInt() / 2)
    }

    private fun defaultClockFormat() =
        when (Prefs.topBarClockFormat(context)) {
            Prefs.CLOCK_FORMAT_24 -> "HH:mm"
            Prefs.CLOCK_FORMAT_12 -> "h:mm"
            else -> if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        }

    private fun ease(p: Float): Float = if (p < 0.5f) 4 * p * p * p else 1 - (-2 * p + 2).let { it * it * it } / 2

    private fun dp(value: Float) = value * resources.displayMetrics.density

    private fun sp(value: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    companion object {
        private const val TICK_MS = 1000L
        private const val MOTION_PERIOD_MS = 3000L
        private const val GLYPH_HEIGHT = 0.8f
        private const val SHADOW = 0x99000000.toInt()
        private val DEFAULT_DATE = if (Locale.getDefault().language == "en") "EEEE, MMMM d" else "EEEE, d MMMM"
        private const val DEFAULT_BATTERY = "{charging}{level}%"
    }
}
