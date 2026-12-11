package pl.iskri.pocketlock

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow

object ExitAnimations {

    val ALL: List<Pair<String, Int>> = listOf(
        Prefs.ANIMATION_SLIDE_DOWN to R.string.animation_slide_down,
        Prefs.ANIMATION_SLIDE_UP to R.string.animation_slide_up,
        Prefs.ANIMATION_FADE to R.string.animation_fade,
        Prefs.ANIMATION_ZOOM_OUT to R.string.animation_zoom_out,
        Prefs.ANIMATION_ZOOM_IN to R.string.animation_zoom_in,
        Prefs.ANIMATION_FADE_SLIDE to R.string.animation_fade_slide,
        Prefs.ANIMATION_IRIS to R.string.animation_iris,
        Prefs.ANIMATION_SPLIT to R.string.animation_split,
        Prefs.ANIMATION_CRT to R.string.animation_crt,
        Prefs.ANIMATION_SHRINK to R.string.animation_shrink
    )

    private const val CRT_SQUASH = 0.55f
    private val clip = Path()
    private val flash = Paint()
    val BACKDROP = Paint().apply { color = Color.BLACK }

    fun alpha(style: String, progress: Float): Float = when (style) {
        Prefs.ANIMATION_FADE, Prefs.ANIMATION_FADE_SLIDE, Prefs.ANIMATION_ZOOM_OUT, Prefs.ANIMATION_ZOOM_IN -> 1f - progress
        Prefs.ANIMATION_SLIDE_DOWN, Prefs.ANIMATION_SLIDE_UP -> fadeTail(progress, 1f / 3f)
        Prefs.ANIMATION_SHRINK -> fadeTail(progress, 0.5f)
        Prefs.ANIMATION_CRT -> fadeTail(progress, 0.15f)
        else -> 1f
    }

    fun draw(canvas: Canvas, style: String, progress: Float, w: Float, h: Float, cx: Float, cy: Float, content: (Canvas) -> Unit) {
        val eased = progress.pow(1.7f)
        val fall = progress.pow(3.4f)
        canvas.save()
        when (style) {
            Prefs.ANIMATION_SLIDE_UP -> canvas.translate(0f, -h * fall)
            Prefs.ANIMATION_SLIDE_DOWN, Prefs.ANIMATION_FADE_SLIDE -> canvas.translate(0f, h * fall)
            Prefs.ANIMATION_ZOOM_OUT -> scale(canvas, 1f - 0.15f * progress.pow(2.4f), w / 2, h / 2)
            Prefs.ANIMATION_ZOOM_IN -> scale(canvas, 1f + 0.15f * progress.pow(2.4f), w / 2, h / 2)
            Prefs.ANIMATION_SHRINK -> scale(canvas, 1f - eased, cx, cy)
            Prefs.ANIMATION_IRIS -> {
                val far = max(max(hypot(cx, cy), hypot(w - cx, cy)), max(hypot(cx, h - cy), hypot(w - cx, h - cy)))
                clip.rewind()
                clip.addCircle(cx, cy, far * (1f - eased), Path.Direction.CW)
                canvas.clipPath(clip)
            }
            Prefs.ANIMATION_SPLIT -> {
                val shift = w / 2 * eased
                canvas.save()
                canvas.translate(-shift, 0f)
                canvas.clipRect(0f, 0f, w / 2, h)
                content(canvas)
                canvas.restore()
                canvas.translate(shift, 0f)
                canvas.clipRect(w / 2, 0f, w, h)
            }
            Prefs.ANIMATION_CRT -> {
                val squash = (progress / CRT_SQUASH).coerceAtMost(1f)
                val narrow = ((progress - CRT_SQUASH) / (1f - CRT_SQUASH)).coerceIn(0f, 1f)
                canvas.scale(1f - narrow, max(1f - squash.pow(2f), 0.004f), w / 2, h / 2)
            }
        }
        content(canvas)
        if (style == Prefs.ANIMATION_CRT) {
            flash.color = Color.argb((255 * (progress / CRT_SQUASH).coerceAtMost(1f)).toInt(), 255, 255, 255)
            canvas.drawRect(0f, 0f, w, h, flash)
        }
        canvas.restore()
    }

    private fun scale(canvas: Canvas, s: Float, px: Float, py: Float) = canvas.scale(s, s, px, py)

    private fun fadeTail(progress: Float, tail: Float): Float = ((1f - progress) / tail).coerceIn(0f, 1f)
}
